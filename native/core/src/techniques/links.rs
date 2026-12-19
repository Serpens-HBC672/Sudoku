//! A strong link is a row or column with exactly two places for one digit.
//! The near ends cannot both be true, so at least one far end must be true.
use super::lines::{finding, indices, Axis};
use super::*;

fn links(board: &Board, digit: u8, axis: Axis) -> impl Iterator<Item = [usize; 2]> {
    axis.positions(board, digit)
        .into_iter()
        .enumerate()
        .filter_map(move |(line, mask)| {
            if mask.count_ones() != 2 {
                return None;
            }
            let mut places = indices(mask).map(|p| axis.cell(line, p));
            Some([places.next()?, places.next()?])
        })
}

pub(super) fn skyscraper(board: &Board) -> Option<Deduction> {
    for axis in [Axis::Row, Axis::Column] {
        for digit in 1..=9 {
            let mut pairs = [[0; 2]; 9];
            let mut n = 0;
            for pair in links(board, digit, axis) {
                pairs[n] = pair;
                n += 1;
            }
            for i in 0..n {
                for &other in &pairs[i + 1..n] {
                    if let Some(step) = combine(board, digit, Some(axis), pairs[i], other) {
                        return Some(step);
                    }
                }
            }
        }
    }
    None
}

pub(super) fn kite(board: &Board) -> Option<Deduction> {
    for digit in 1..=9 {
        let mut cols = [[0; 2]; 9];
        let mut n = 0;
        for pair in links(board, digit, Axis::Column) {
            cols[n] = pair;
            n += 1;
        }
        if n == 0 {
            continue;
        }
        for row in links(board, digit, Axis::Row) {
            for &col in &cols[..n] {
                if let Some(step) = combine(board, digit, None, row, col) {
                    return Some(step);
                }
            }
        }
    }
    None
}

fn sees(a: usize, b: usize) -> bool {
    a / 9 == b / 9 || a % 9 == b % 9 || units(a)[2] == units(b)[2]
}

fn combine(
    board: &Board,
    digit: u8,
    axis: Option<Axis>,
    a: [usize; 2],
    b: [usize; 2],
) -> Option<Deduction> {
    let shared = match axis {
        Some(Axis::Row) => 1,
        Some(Axis::Column) => 0,
        None => 2,
    };
    for i in 0..2 {
        for j in 0..2 {
            let (x, y, p, q) = (a[i], b[j], a[1 - i], b[1 - j]);
            if x == y || p == q || units(x)[shared] != units(y)[shared] {
                continue;
            }
            let mut eliminations = vec![];
            for (cell, mask) in board.masks.iter().enumerate() {
                if mask & bit(digit) == 0 || cell == p || cell == q {
                    continue;
                }
                // A kite never eliminates one of its near ends. For a skyscraper
                // a base candidate can itself see both roofs (as in the oracle).
                if axis.is_none() && (cell == x || cell == y) {
                    continue;
                }
                if sees(cell, p) && sees(cell, q) {
                    eliminations.push(Fact { cell, digit });
                }
            }
            if !eliminations.is_empty() {
                return finding(axis, digit, vec![x, y, p, q], eliminations);
            }
        }
    }
    None
}
