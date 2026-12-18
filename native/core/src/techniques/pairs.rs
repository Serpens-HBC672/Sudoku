use super::*;

fn removals(board: &Board, cells: impl Iterator<Item = usize>, mask: u16) -> Vec<Fact> {
    cells
        .flat_map(|cell| digits(board.masks[cell] & mask).map(move |digit| Fact { cell, digit }))
        .collect()
}

pub(super) fn naked(board: &Board) -> Option<Deduction> {
    for unit in 0..27 {
        let group = cells(unit);
        for (idx, &a) in group.iter().enumerate() {
            let mask = board.masks[a];
            if mask.count_ones() != 2 {
                continue;
            }
            for &b in &group[idx + 1..] {
                if board.masks[b] != mask {
                    continue;
                }
                let others = group.into_iter().filter(|&i| i != a && i != b);
                let elim = removals(board, others, mask);
                if let Some(step) =
                    Deduction::eliminate(unit, None, vec![a, b], digits(mask).collect(), elim)
                {
                    return Some(step);
                }
            }
        }
    }
    None
}

pub(super) fn hidden(board: &Board) -> Option<Deduction> {
    for unit in 0..27 {
        for a in 1..=8 {
            let pattern = spots(board, unit, a);
            if pattern.len() != 2 {
                continue;
            }
            for b in a + 1..=9 {
                if spots(board, unit, b) != pattern {
                    continue;
                }
                let elim = removals(board, pattern.iter().copied(), !(bit(a) | bit(b)));
                if let Some(step) =
                    Deduction::eliminate(unit, None, pattern.clone(), vec![a, b], elim)
                {
                    return Some(step);
                }
            }
        }
    }
    None
}
