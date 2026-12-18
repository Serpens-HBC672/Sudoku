//! Subsets are duals. For naked subsets combine cells, for hidden subsets
//! combine digits. Both sets and their unions fit in nine bits.
use super::*;

pub(super) fn naked<const N: u32>(board: &Board) -> Option<Deduction> {
    find::<N>(board, false)
}
pub(super) fn hidden<const N: u32>(board: &Board) -> Option<Deduction> {
    find::<N>(board, true)
}

fn find<const N: u32>(board: &Board, hidden: bool) -> Option<Deduction> {
    for unit in 0..27 {
        let group = cells(unit);
        let mut sets = [0u16; 9];
        for (i, cell) in group.iter().enumerate() {
            let mask = board.masks[*cell];
            if hidden {
                for d in digits(mask) {
                    sets[d as usize - 1] |= 1 << i;
                }
            } else {
                sets[i] = mask;
            }
        }
        let eligible = sets.iter().enumerate().fold(0, |mask, (i, set)| {
            if (2..=N).contains(&set.count_ones()) {
                mask | (1u16 << i)
            } else {
                mask
            }
        });
        if eligible.count_ones() < N {
            continue;
        }
        let result = combinations::<N>(eligible, 0, 0, &sets, &|chosen, union| {
            let (positions, values) = if hidden {
                (union, chosen)
            } else {
                (chosen, union)
            };
            // Preserve the original first-seen order for hidden pattern cells.
            let mut ordered = [0; 9];
            let mut len = 0;
            let mut seen = 0;
            for d in digits(chosen) {
                let mask = if hidden { sets[d as usize - 1] } else { bit(d) };
                for pos in digits(mask & !seen) {
                    ordered[len] = group[pos as usize - 1];
                    len += 1;
                }
                seen |= mask;
            }
            let pattern = &ordered[..len];
            let mut elim = vec![];
            let mut remove = |cell: usize, mask| {
                elim.extend(digits(board.masks[cell] & mask).map(|digit| Fact { cell, digit }));
            };
            if hidden {
                for &cell in pattern {
                    remove(cell, !values);
                }
            } else {
                for (i, cell) in group.iter().enumerate() {
                    if positions & (1 << i) == 0 {
                        remove(*cell, values);
                    }
                }
            }
            if elim.is_empty() {
                return None;
            }
            Deduction::eliminate(unit, None, pattern.to_vec(), digits(values).collect(), elim)
        });
        if result.is_some() {
            return result;
        }
    }
    None
}

// Enumerate lexicographically without materializing a list of combinations.
// A branch whose union already exceeds N can never shrink back to N.
fn combinations<const N: u32>(
    mut rest: u16,
    chosen: u16,
    union: u16,
    sets: &[u16; 9],
    visit: &impl Fn(u16, u16) -> Option<Deduction>,
) -> Option<Deduction> {
    let needed = N - chosen.count_ones();
    if needed == 0 {
        return if union.count_ones() == N {
            visit(chosen, union)
        } else {
            None
        };
    }
    while rest.count_ones() >= needed {
        let i = rest.trailing_zeros() as usize;
        rest &= rest - 1;
        let next = union | sets[i];
        if next.count_ones() <= N {
            if let Some(step) = combinations::<N>(rest, chosen | (1 << i), next, sets, visit) {
                return Some(step);
            }
        }
    }
    None
}
