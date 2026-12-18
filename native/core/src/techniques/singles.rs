use super::*;

pub(super) fn naked(board: &Board) -> Option<Deduction> {
    board
        .masks
        .iter()
        .enumerate()
        .find(|(_, m)| m.count_ones() == 1)
        .map(|(i, m)| Deduction::fill(i, m.trailing_zeros() as u8 + 1, None))
}

pub(super) fn hidden(board: &Board) -> Option<Deduction> {
    for unit in 0..27 {
        for d in 1..=9 {
            if let [i] = spots(board, unit, d).as_slice() {
                return Some(Deduction::fill(*i, d, Some(unit)));
            }
        }
    }
    None
}
