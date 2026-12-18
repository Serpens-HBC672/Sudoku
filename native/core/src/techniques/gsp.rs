//! Gurth's symmetrical placement. search() verifies uniqueness before entry.
//! Only the original givens establish a permutation, never a user entry.
use super::*;

#[derive(Clone, Copy, Debug, Serialize)]
#[serde(rename_all = "lowercase")]
pub enum Symmetry {
    Central,
    Diagonal,
    Antidiagonal,
}

impl Symmetry {
    fn mirror(self, i: usize) -> usize {
        let transposed = i % 9 * 9 + i / 9;
        match self {
            Self::Central => 80 - i,
            Self::Diagonal => transposed,
            Self::Antidiagonal => 80 - transposed,
        }
    }

    fn pairs(self, givens: &Grid) -> Option<[u8; 10]> {
        let mut pairs = [0; 10];
        for (i, &v) in givens.values().iter().enumerate() {
            let partner = givens.0[self.mirror(i)];
            let slot = &mut pairs[v as usize];
            if (v == 0) != (partner == 0) || (*slot != 0 && *slot != partner) {
                return None;
            }
            *slot = partner;
        }
        // Each symmetry is an involution and both directions were checked.
        (pairs != [0; 10]).then_some(pairs)
    }
}

pub(super) fn find(board: &Board) -> Option<Deduction> {
    for symmetry in [
        Symmetry::Central,
        Symmetry::Diagonal,
        Symmetry::Antidiagonal,
    ] {
        let Some(pairs) = symmetry.pairs(&board.givens) else {
            continue;
        };
        for cell in 0..81 {
            if board.grid.0[cell] != 0 {
                continue;
            }
            let source = symmetry.mirror(cell);
            let digit = pairs[board.grid.0[source] as usize];
            if digit != 0 && board.masks[cell] & bit(digit) != 0 {
                let mut step = Deduction::fill(cell, digit, None);
                step.symmetry = Some(symmetry);
                step.kind = Some("pair");
                step.pattern.push(source);
                return Some(step);
            }
        }
        // Collect all removals of the same kind. Unmapped digits stay possible.
        for fixed in [true, false] {
            let mut eliminations = vec![];
            for cell in 0..81 {
                let other = symmetry.mirror(cell);
                if (other == cell) != fixed {
                    continue;
                }
                let mirror_mask = match board.grid.0[other] {
                    0 => board.masks[other],
                    v => bit(v),
                };
                for digit in digits(board.masks[cell]) {
                    let mate = pairs[digit as usize];
                    if mate != 0
                        && (if fixed {
                            mate != digit
                        } else {
                            mirror_mask & bit(mate) == 0
                        })
                    {
                        eliminations.push(Fact { cell, digit });
                    }
                }
            }
            if !eliminations.is_empty() {
                return Some(Deduction {
                    fill: None,
                    eliminations,
                    pattern: vec![],
                    digits: vec![],
                    unit: None,
                    target: None,
                    symmetry: Some(symmetry),
                    kind: Some(if fixed { "axis" } else { "mirror" }),
                });
            }
        }
    }
    None
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn fill_and_mirror_depend_on_givens_only() {
        let mut g = Grid::EMPTY;
        g.0[0] = 1;
        g.0[80] = 2;
        let board = Board::new(g);
        let moved = board.enter(4, 2).unwrap();
        let step = find(&moved).unwrap();
        assert_eq!(step.fill, Some(Fact { cell: 76, digit: 1 }));
        assert_eq!(step.pattern, vec![4]);
        let edited = board
            .candidate(40, 1, true)
            .unwrap()
            .candidate(40, 2, true)
            .unwrap()
            .candidate(4, 2, true)
            .unwrap();
        let step = find(&edited).unwrap();
        assert_eq!(step.kind, Some("mirror"));
        assert!(step.eliminations.contains(&Fact { cell: 76, digit: 1 }));
        assert!(find(&Board::new(Grid::EMPTY)).is_none());
        assert_eq!(Symmetry::Antidiagonal.mirror(1), 71);
    }
}
