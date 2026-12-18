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
    assert_eq!(techniques::advanced_order().first(), Some(&"hiddenQuad"));
    assert_eq!(techniques::advanced_order().last(), Some(&"hiddenSingle"));
    let (_, differences) = sudoku_core::inspect(&Grid::EMPTY).unwrap();
    assert!(!differences.is_empty());
    for (puzzle, _) in corpus() {
        let report = json!(techniques::assess(puzzle).unwrap());
        assert!(report["steps"].as_u64().unwrap() <= 729);
    }
}
