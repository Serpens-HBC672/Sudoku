use serde_json::{json, Value};
use sudoku_core::{
    check, count_solutions, generate, techniques, Board, Check, Difficulty, Error, Grid,
};

fn corpus() -> Vec<(Grid, Grid)> {
    let mut corpus = vec![];
    for block in include_str!("../../../fixtures/benchmark.txt")
        .split("\n#")
        .skip(1)
    {
        let digits: String = block
            .lines()
            .filter(|l| l.len() == 9 && l.bytes().all(|b| b.is_ascii_digit()))
            .collect();
        assert_eq!(digits.len(), 162);
        corpus.push((
            Grid::parse(&digits[..81]).unwrap(),
            Grid::parse(&digits[81..]).unwrap(),
        ));
    }
    assert_eq!(corpus.len(), 57);
    corpus
}

fn order() -> Vec<String> {
    techniques::keys().map(str::to_owned).collect()
}

#[test]
fn all_reference_solutions() {
    for (index, (puzzle, solution)) in corpus().into_iter().enumerate() {
        assert_eq!(
            check(&puzzle),
            Ok(Check::Unique(solution)),
            "case {}",
            index + 1
        );
    }
}

#[test]
fn five_finders_match_baseline_including_misses() {
    let expected: Vec<Value> =
        serde_json::from_str(include_str!("../../../fixtures/first-findings.json")).unwrap();
    assert_eq!(expected.len(), 57);
    // Freeze this subset so registering a new finder does not invalidate old fixtures.
    let keys = [
        "nakedSingle",
        "hiddenSingle",
        "lockedCandidate",
        "nakedPair",
        "hiddenPair",
    ]
    .map(str::to_owned);
    for (index, (grid, _)) in corpus().into_iter().enumerate() {
        let steps = techniques::suggest(&Board::new(grid), &keys).unwrap();
        let actual: Vec<_> = steps.iter().map(|(f, _)| f).collect();
        assert_eq!(json!(actual), expected[index], "case {}", index + 1);
    }
}

#[test]
fn replay_until_stalled_preserves_givens_and_answer() {
    for (grid, answer) in corpus() {
        let mut board = Board::new(grid);
        let mut moves = 0;
        while let Some((_, next)) = techniques::suggest(&board, &order())
            .unwrap()
            .into_iter()
            .next()
        {
            assert_eq!(next.givens(), &grid);
            assert!(board.grid() != next.grid() || board.masks() != next.masks());
            for (i, &d) in next.grid().values().iter().enumerate() {
                if d == 0 {
                    assert_ne!(next.masks()[i] & (1 << (answer.values()[i] - 1)), 0);
                } else {
                    assert_eq!(d, answer.values()[i]);
                }
            }
            moves += 1;
            assert!(moves <= 729);
            board = next;
        }
    }
}

#[test]
fn registry_respects_filter_and_order() {
    let board = Board::new(corpus()[0].0);
    let keys = vec!["hiddenPair".to_owned(), "hiddenSingle".to_owned()];
    let steps = techniques::suggest(&board, &keys).unwrap();
    assert_eq!(steps[0].0.technique, "hiddenPair");
    assert_eq!(steps[1].0.technique, "hiddenSingle");
    assert!(techniques::suggest(&board, &[]).unwrap().is_empty());
    assert_eq!(
        techniques::suggest(&board, &["unknown".into()]).unwrap_err(),
        Error::UnknownTechnique
    );
}

#[test]
fn generated_boards_are_unique_by_both_algorithms() {
    for level in [Difficulty::Easy, Difficulty::Medium, Difficulty::Hard] {
        for seed in [0, 42, 1234, 2026] {
            let grid = generate(level, seed).unwrap();
            assert_eq!(grid, generate(level, seed).unwrap());
            assert_eq!(count_solutions(&grid), Ok(1));
            assert!(matches!(check(&grid), Ok(Check::Unique(_))));
            assert!(grid.values().iter().filter(|&&d| d == 0).count() >= 40);
        }
    }
}

#[test]
fn input_and_error_boundaries() {
    assert_eq!(Grid::parse(&".........\n".repeat(9)), Ok(Grid::EMPTY));
    for text in [".".repeat(80), "0".repeat(82), "X".repeat(81)] {
        assert_eq!(Grid::parse(&text), Err(Error::InvalidGrid));
    }
    assert_eq!(check(&Grid::EMPTY), Ok(Check::Multiple));
    assert_eq!(count_solutions(&Grid::EMPTY), Ok(2));
    let conflict = Board::new(Grid::EMPTY)
        .enter(0, 1)
        .unwrap()
        .enter(2, 1)
        .unwrap();
    assert_eq!(check(conflict.grid()), Err(Error::Conflict));
    assert_eq!(conflict.snapshot().conflicts, vec![0, 2]);
    let (puzzle, answer) = corpus()[0];
    let board = Board::new(puzzle);
    assert_eq!(board.enter(2, 1).unwrap_err(), Error::GivenChanged);
    assert_eq!(board.enter(81, 0).unwrap_err(), Error::InvalidMove);
    assert_eq!(
        Board::restore(puzzle, Grid::EMPTY, &[0; 81]).unwrap_err(),
        Error::GivenChanged
    );
    assert_eq!(
        Board::restore(puzzle, puzzle, &[512; 81]).unwrap_err(),
        Error::InvalidMasks
    );
    let wrong = board.candidate(0, answer.values()[0], true).unwrap();
    assert_eq!(
        techniques::suggest(&wrong, &order()).unwrap_err(),
        Error::WrongExclusion
    );
    let digit = (1..=9)
        .find(|&d| board.masks()[0] & (1 << (d - 1)) != 0 && d != answer.values()[0])
        .unwrap();
    let wrong = board.enter(0, digit).unwrap();
    assert_eq!(check(wrong.grid()), Ok(Check::NoSolution));
    assert_eq!(
        techniques::suggest(&wrong, &order()).unwrap_err(),
        Error::WrongEntry
    );
}

#[test]
fn five_more_finders_match_archived_oracle() {
    let expected: Vec<Value> =
        serde_json::from_str(include_str!("../../../fixtures/subset-findings.json")).unwrap();
    let keys = [
        "gsp",
        "nakedTriple",
        "hiddenTriple",
        "nakedQuad",
        "hiddenQuad",
    ]
    .map(str::to_owned);
    assert_eq!(expected.len(), 57);
    for (index, (grid, _)) in corpus().into_iter().enumerate() {
        let steps = techniques::suggest(&Board::new(grid), &keys).unwrap();
        let actual: Vec<_> = steps.iter().map(|(f, _)| f).collect();
        assert_eq!(json!(actual), expected[index], "case {}", index + 1);
    }
}

#[test]
fn custom_counts_and_advanced_order() {
    for clues in [17, 21, 22, 30, 45] {
        let grid = sudoku_core::custom(clues, 42).unwrap();
        assert_eq!(grid.values().iter().filter(|&&d| d != 0).count(), clues);
        assert_eq!(count_solutions(&grid), Ok(1));
    }
    assert_eq!(sudoku_core::custom(16, 1), Err(Error::InvalidMove));
    assert_eq!(techniques::android_catalog().1.first(), Some(&"hiddenQuad"));
    assert_eq!(techniques::advanced_order().first(), Some(&"fireworks"));
    assert_eq!(techniques::advanced_order().last(), Some(&"hiddenSingle"));
    let (_, differences) = sudoku_core::inspect(&Grid::EMPTY).unwrap();
    assert!(!differences.is_empty());
    for (puzzle, _) in corpus() {
        let report = json!(techniques::assess(puzzle).unwrap());
        assert!(report["steps"].as_u64().unwrap() <= 729);
    }
}

#[test]
fn line_finders_match_archived_oracle_including_order() {
    let expected: Vec<Value> =
        serde_json::from_str(include_str!("../../../fixtures/line-findings.json")).unwrap();
    let keys = ["xWing", "swordfish", "skyscraper", "twoStringKite"].map(str::to_owned);
    assert_eq!(expected.len(), 57);
    assert_eq!(&order()[10..14], &keys);
    for (index, (grid, answer)) in corpus().into_iter().enumerate() {
        let steps = techniques::suggest(&Board::new(grid), &keys).unwrap();
        let actual: Vec<_> = steps.iter().map(|(f, _)| f).collect();
        assert_eq!(json!(actual), expected[index], "case {}", index + 1);
        for (f, next) in steps {
            for action in f.step.eliminations {
                assert_ne!(answer.values()[action.cell], action.digit);
                assert_eq!(next.masks()[action.cell] & (1 << (action.digit - 1)), 0);
            }
        }
    }
}

#[test]
fn pencil_eraser_and_fill_preserve_the_right_origins() {
    let board = Board::new(Grid::EMPTY)
        .candidate(1, 3, true)
        .unwrap()
        .candidate(1, 4, true)
        .unwrap()
        .candidate(2, 3, false)
        .unwrap()
        .candidate(80, 3, true)
        .unwrap();
    let filled = board.enter(0, 3).unwrap();
    assert!(filled.snapshot().manual.is_empty());
    assert_eq!(filled.snapshot().excluded[1], 1 << 3);
    let restored = filled.enter(0, 0).unwrap();
    assert_ne!(restored.masks()[1] & (1 << 2), 0);
    assert_eq!(restored.masks()[1] & (1 << 3), 0);
    assert_eq!(restored.masks()[80] & (1 << 2), 0);
    let written = restored.candidate(1, 4, false).unwrap();
    assert_eq!(written.snapshot().manual[1], 1 << 3);
    assert_eq!(written.snapshot().excluded[1], 0);
    let conflict = filled.candidate(2, 3, false).unwrap();
    assert_eq!(conflict.snapshot().manual[2], 1 << 2);
    assert_eq!(conflict.masks(), filled.masks());
    assert!(conflict
        .candidate(2, 3, true)
        .unwrap()
        .snapshot()
        .manual
        .is_empty());
}

#[test]
fn reveal_is_not_a_technique_and_respects_erased_candidates() {
    let (puzzle, answer) = corpus()[0];
    let mut board = Board::new(puzzle);
    let target = (0..81)
        .rev()
        .find(|&i| board.masks()[i].count_ones() > 1)
        .unwrap();
    for d in 1..=9 {
        if d != answer.values()[target] && board.masks()[target] & (1 << (d - 1)) != 0 {
            board = board.candidate(target, d, true).unwrap();
        }
    }
    let first = (0..81)
        .find(|&i| board.masks()[i].count_ones() == 1)
        .unwrap();
    assert!(techniques::hint(&board, &[], true).unwrap().is_empty());
    assert!(techniques::search(&board, &[], false).unwrap().is_empty());
    let steps = techniques::hint(&board, &[], false).unwrap();
    assert_eq!(steps[0].0.technique, "advanced");
    assert_eq!(steps[0].0.step.fill.unwrap().cell, first);
    assert_eq!(board.grid(), &puzzle);
}

#[test]
fn interactive_corrections_only_touch_the_next_deduction() {
    let (puzzle, answer) = corpus()[0];
    let chain = order();
    let later_wrong = Board::new(puzzle).enter(0, 6).unwrap();
    let steps = techniques::hint(&later_wrong, &chain, false).unwrap();
    assert_eq!(steps[0].0.step.fill.unwrap().cell, 64);
    assert_eq!(steps[0].1.grid().values()[0], 6);
    let both = later_wrong.enter(64, 1).unwrap();
    let fixes = techniques::hint(&both, &chain, false).unwrap();
    let (fix, next) = &fixes[0];
    assert_eq!(fix.technique, "fix");
    assert_eq!(fix.step.fill.unwrap().cell, 64);
    assert_eq!(next.grid().values()[64], answer.values()[64]);
    assert_eq!(next.grid().values()[0], 6);
    assert_eq!(both.grid().values()[64], 1);

    // In case 11 the first three line patterns all eliminate a 3 at cell 80.
    let board = Board::new(corpus()[10].0).enter(80, 3).unwrap();
    let list = techniques::hint(&board, &chain[10..14], true).unwrap();
    assert_eq!(list.len(), 2);
    assert_eq!(list[0].0.technique, "fix");
    assert_eq!(list[0].0.step.fill.unwrap().cell, 80);
    assert_eq!(list[1].0.technique, "twoStringKite");
    assert_eq!(list[1].1.grid().values()[80], 3);
}

#[test]
fn advanced_finders_preserve_all_reference_answers() {
    let keys = order();
    assert_eq!(keys.len(), 34);
    assert_eq!(techniques::android_catalog().0, keys[..14]);
    let mut hits = 0;
    for (grid, answer) in corpus() {
        let b = Board::new(grid);
        let steps = techniques::suggest(&b, &keys[14..]).unwrap();
        for (finding, next) in &steps {
            hits += 1;
            let s = &finding.step;
            assert!(!s.pattern.is_empty());
            if let Some(f) = s.fill {
                assert_eq!(answer.values()[f.cell], f.digit);
            }
            for f in &s.eliminations {
                assert_ne!(answer.values()[f.cell], f.digit);
                assert_eq!(next.masks()[f.cell] & (1 << (f.digit - 1)), 0);
            }
            for (i, &mask) in next.masks().iter().enumerate() {
                if next.grid().values()[i] == 0 {
                    assert_ne!(mask & (1 << (answer.values()[i] - 1)), 0);
                }
            }
        }
        if steps.len() >= 2 {
            let last = steps.last().unwrap().0.technique;
            let reverse = [last.to_owned(), steps[0].0.technique.to_owned()];
            let first = techniques::search(&b, &reverse, false).unwrap();
            assert_eq!(first.len(), 1);
            assert_eq!(first[0].0.technique, last);
        }
    }
    assert!(hits > 0);
}
