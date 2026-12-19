//! X-Wing and Swordfish. N base lines must place the digit in N cover lines.
use super::lines::{finding, indices, Axis};
use super::*;

pub(super) fn find<const N: u32>(board: &Board) -> Option<Deduction> {
    for digit in 1..=9 {
        for axis in [Axis::Row, Axis::Column] {
            let positions = axis.positions(board, digit);
            let mut eligible = 0;
            for (line, mask) in positions.iter().enumerate() {
                if (2..=N).contains(&mask.count_ones()) {
                    eligible |= 1 << line;
                }
            }
            // The same union-size pruning also works for cell/digit subsets.
            let step = combinations::<N>(eligible, 0, 0, &positions, &|base, _| {
                let mut covered = 0;
                let mut pattern = vec![];
                let mut removals = vec![];
                for line in indices(base) {
                    for pos in indices(positions[line]) {
                        pattern.push(axis.cell(line, pos));
                        // The original Set preserves first discovery, not sorted cover order.
                        if covered & (1 << pos) != 0 {
                            continue;
                        }
                        covered |= 1 << pos;
                        for other in indices(crate::board::ALL & !base) {
                            if positions[other] & (1 << pos) != 0 {
                                removals.push(Fact {
                                    cell: axis.cell(other, pos),
                                    digit,
                                });
                            }
                        }
                    }
                }
                finding(Some(axis), digit, pattern, removals)
            });
            if step.is_some() {
                return step;
            }
        }
    }
    None
}
