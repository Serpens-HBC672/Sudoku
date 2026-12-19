//! Sparse candidate diagrams isolate the local premises. Real unique
//! puzzles and intermediate states are exercised in regression.rs.
use super::*;

fn diagram(entries: &[(usize, &str)]) -> Board {
    let mut b = Board::new(Grid::EMPTY);
    b.masks.fill(0);
    for &(i, ds) in entries {
        b.masks[i] = ds.bytes().fold(0, |m, d| m | bit(d - b'0'));
    }
    b
}

fn check_case(key: &str, b: &Board, cell: usize, digit: u8) {
    let find = REGISTRY.iter().find(|t| t.key == key).unwrap().find;
    let s = find(b).unwrap_or_else(|| panic!("missing {key}"));
    assert!(!s.pattern.is_empty());
    assert!(
        s.eliminations.contains(&Fact { cell, digit }),
        "{key} {s:?}"
    );
    assert!(find(&diagram(&[])).is_none(), "{key}");
}

#[test]
fn arms_and_wings() {
    let b = diagram(&[(1, "1"), (9, "1"), (27, "1"), (30, "1"), (3, "1")]);
    check_case("emptyRectangle", &b, 3, 1);
    let b = diagram(&[(3, "12"), (27, "12"), (0, "123"), (1, "124"), (9, "125")]);
    check_case("eriPair", &b, 0, 1);
    let b = diagram(&[
        (0, "12"),
        (12, "12"),
        (18, "13"),
        (19, "14"),
        (21, "15"),
        (3, "26"),
    ]);
    check_case("wWing", &b, 3, 2);
    let b = diagram(&[(0, "12"), (3, "13"), (9, "23"), (12, "34")]);
    check_case("xyWing", &b, 12, 3);
    let b = diagram(&[(0, "123"), (3, "13"), (9, "23"), (1, "34")]);
    check_case("xyzWing", &b, 1, 3);
    let b = diagram(&[
        (0, "123"),
        (3, "13"),
        (9, "23"),
        (18, "34"),
        (21, "35"),
        (2, "14"),
    ]);
    check_case("xyzRing", &b, 2, 1);
    let b = diagram(&[(0, "12"), (1, "13"), (3, "24"), (9, "34"), (12, "45")]);
    check_case("wxyzWing", &b, 12, 4);
}

#[test]
fn deadly_patterns_and_odd_cycles() {
    let b = diagram(&[(0, "12"), (3, "12"), (30, "12"), (28, "12"), (10, "123")]);
    check_case("bivalueOddagon", &b, 10, 1);
    let b = diagram(&[(0, "12"), (3, "12"), (9, "12"), (12, "123")]);
    check_case("uniqueRectangle", &b, 12, 2);
    let b = diagram(&[
        (0, "12"),
        (3, "12"),
        (12, "12"),
        (15, "12"),
        (24, "12"),
        (18, "123"),
    ]);
    check_case("uniqueLoop", &b, 18, 2);
    let b = diagram(&[
        (0, "123"),
        (3, "123"),
        (6, "123"),
        (9, "123"),
        (12, "123"),
        (15, "1234"),
    ]);
    check_case("extendedRectangle", &b, 15, 2);
}

#[test]
fn fins_intersections_and_chains() {
    let b = diagram(&[(0, "1"), (1, "1"), (3, "1"), (27, "1"), (30, "1"), (9, "1")]);
    check_case("finnedXWing", &b, 9, 1);
    let b = diagram(&[
        (0, "1"),
        (1, "1"),
        (3, "1"),
        (30, "1"),
        (33, "1"),
        (54, "1"),
        (60, "1"),
        (9, "1"),
    ]);
    check_case("finnedSwordfish", &b, 9, 1);
    let b = diagram(&[
        (0, "1"),
        (1, "1"),
        (3, "1"),
        (30, "1"),
        (33, "1"),
        (60, "1"),
        (61, "1"),
        (72, "1"),
        (79, "1"),
        (9, "1"),
    ]);
    check_case("finnedJellyfish", &b, 9, 1);
    let b = diagram(&[(0, "1234"), (1, "1234"), (3, "12"), (9, "34"), (4, "15")]);
    check_case("sueDeCoq", &b, 4, 1);
    let b = diagram(&[(0, "1234"), (3, "123"), (27, "123")]);
    check_case("fireworks", &b, 0, 4);
    let b = diagram(&[
        (0, "1"),
        (3, "1"),
        (30, "1"),
        (28, "1"),
        (10, "1"),
        (4, "1"),
        (13, "1"),
    ]);
    check_case("brokenWing", &b, 13, 1);
    let ring = broken(&b).unwrap().pattern;
    assert_eq!(ring, [0, 3, 30, 28, 10, 0, 4]);
    let b = diagram(&[(0, "1"), (3, "1"), (30, "1"), (28, "1"), (10, "1")]);
    check_case("xChain", &b, 10, 1);
    let b = diagram(&[(0, "12"), (3, "13"), (9, "23"), (12, "345")]);
    check_case("xyChain", &b, 12, 3);
}

#[test]
fn bug_requires_a_complete_bivalue_remainder() {
    let mut b = Board::new(Grid::EMPTY);
    for (i, m) in b.masks.iter_mut().enumerate() {
        let n = ((i / 9 * 3 + i / 27 + i % 9) % 9) as u8;
        *m = bit(n + 1) | bit((n + 1) % 9 + 1);
    }
    b.masks[0] |= bit(5);
    b.masks[1] |= bit(5);
    check_case("bugPlusN", &b, 4, 5);
    b.masks[80] = bit(9);
    assert!(bug(&b).is_none());
}

#[test]
fn almost_patterns_do_not_justify_deletions() {
    let mut b = diagram(&[(0, "123"), (3, "13"), (9, "23"), (12, "34")]);
    assert!(xyz(&b).is_none()); // victim cannot see pivot
    assert!(xyz_ring(&b).is_none()); // no external closing link
    b.masks[0] = bit(1) | bit(2);
    assert!(xy(&b).is_some());
    let b = diagram(&[(0, "12"), (3, "12"), (27, "12"), (30, "123")]);
    assert!(rectangle(&b).is_none()); // spans four boxes
    let b = diagram(&[(0, "1"), (3, "1"), (27, "1"), (30, "1"), (9, "1")]);
    assert!(finned::<2>(&b).is_none()); // plain fish, no fins
}
