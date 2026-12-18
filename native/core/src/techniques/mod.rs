//! Read-only finders share a registry. Only the dispatcher can commit a deduction.
mod gsp;
mod locked;
mod subsets;
pub use gsp::Symmetry;
mod singles;

use crate::board::{bit, cells, digits, units};
use crate::{check, Board, Check, Error, Grid};
use serde::Serialize;

struct Technique {
    weight: u16,
    key: &'static str,
    find: fn(&Board) -> Option<Deduction>,
}
const REGISTRY: &[Technique] = &[
    Technique {
        key: "nakedSingle",
        weight: 23,
        find: singles::naked,
    },
    Technique {
        key: "hiddenSingle",
        weight: 15,
        find: singles::hidden,
    },
    Technique {
        key: "lockedCandidate",
        weight: 26,
        find: locked::find,
    },
    Technique {
        key: "gsp",
        weight: 28,
        find: gsp::find,
    },
    Technique {
        key: "nakedPair",
        weight: 30,
        find: subsets::naked::<2>,
    },
    Technique {
        key: "hiddenPair",
        weight: 34,
        find: subsets::hidden::<2>,
    },
    Technique {
        key: "nakedTriple",
        weight: 36,
        find: subsets::naked::<3>,
    },
    Technique {
        key: "hiddenTriple",
        weight: 40,
        find: subsets::hidden::<3>,
    },
    Technique {
        key: "nakedQuad",
        weight: 50,
        find: subsets::naked::<4>,
    },
    Technique {
        key: "hiddenQuad",
        weight: 54,
        find: subsets::hidden::<4>,
    },
];

pub fn keys() -> impl Iterator<Item = &'static str> {
    REGISTRY.iter().map(|t| t.key)
}

#[derive(Debug, Serialize, Clone, Copy, PartialEq, Eq)]
pub struct Fact {
    pub cell: usize,
    pub digit: u8,
}

#[derive(Debug, Serialize)]
pub struct Finding {
    pub technique: &'static str,
    #[serde(flatten)]
    pub step: Deduction,
}

#[derive(Debug, Serialize)]
pub struct Deduction {
    pub fill: Option<Fact>,
    pub eliminations: Vec<Fact>,
    pub pattern: Vec<usize>,
    pub digits: Vec<u8>,
    pub unit: Option<usize>,
    pub target: Option<usize>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub symmetry: Option<Symmetry>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub kind: Option<&'static str>,
}

impl Deduction {
    fn fill(cell: usize, digit: u8, unit: Option<usize>) -> Self {
        Self {
            fill: Some(Fact { cell, digit }),
            eliminations: vec![],
            pattern: vec![],
            digits: vec![digit],
            unit,
            target: None,
            symmetry: None,
            kind: None,
        }
    }
    fn eliminate(
        unit: usize,
        target: Option<usize>,
        pattern: Vec<usize>,
        digits: Vec<u8>,
        eliminations: Vec<Fact>,
    ) -> Option<Self> {
        if eliminations.is_empty() {
            return None;
        }
        Some(Self {
            fill: None,
            eliminations,
            pattern,
            digits,
            unit: Some(unit),
            target,
            symmetry: None,
            kind: None,
        })
    }

    fn apply(&self, board: &Board, answer: &Grid) -> Result<Board, Error> {
        let mut grid = board.grid;
        let mut excluded = board.excluded;
        let valid = |Fact { cell, digit }: Fact| {
            cell < 81 && (1..=9).contains(&digit) && board.masks[cell] & bit(digit) != 0
        };
        if let Some(f) = self.fill {
            if !valid(f) || answer.0[f.cell] != f.digit || !self.eliminations.is_empty() {
                return Err(Error::BadFill);
            }
            grid.0[f.cell] = f.digit;
            excluded[f.cell] = 0;
        } else {
            if self.eliminations.is_empty() {
                return Err(Error::BadElimination);
            }
            for &f in &self.eliminations {
                if !valid(f) || answer.0[f.cell] == f.digit {
                    return Err(Error::BadElimination);
                }
                excluded[f.cell] |= bit(f.digit);
            }
        }
        let next = Board::build(board.givens, grid, excluded);
        if (0..81).any(|i| grid.0[i] == 0 && next.masks[i] == 0) {
            return Err(Error::ZeroCandidates);
        }
        Ok(next)
    }
}

fn spots(board: &Board, unit: usize, digit: u8) -> Vec<usize> {
    cells(unit)
        .into_iter()
        .filter(|&i| board.masks[i] & bit(digit) != 0)
        .collect()
}

/// The original givens determine the reference answer even after many edits.
pub fn suggest(board: &Board, order: &[String]) -> Result<Vec<(Finding, Board)>, Error> {
    search(board, order, true)
}

/// Stop on the first match for hints and automatic play. Only a technique list
/// should pay the cost of running every finder.
pub fn search(board: &Board, order: &[String], all: bool) -> Result<Vec<(Finding, Board)>, Error> {
    if !board.conflicts.is_empty() {
        return Err(Error::Conflict);
    }
    let answer = match check(&board.givens)? {
        Check::Unique(answer) => answer,
        Check::NoSolution => return Err(Error::NoSolution),
        Check::Multiple => return Err(Error::Multiple),
    };
    for (i, &d) in board.grid.0.iter().enumerate() {
        if d != 0 && d != answer.0[i] {
            return Err(Error::WrongEntry);
        }
    }
    for (i, &mask) in board.excluded.iter().enumerate() {
        if mask & bit(answer.0[i]) != 0 {
            return Err(Error::WrongExclusion);
        }
    }
    let mut chain = Vec::with_capacity(REGISTRY.len());
    for (index, key) in order.iter().enumerate() {
        let technique = REGISTRY
            .iter()
            .find(|t| t.key == key)
            .ok_or(Error::UnknownTechnique)?;
        if order[..index].contains(key) {
            return Err(Error::UnknownTechnique);
        }
        chain.push(technique);
    }
    let mut result = vec![];
    for technique in chain {
        if let Some(step) = (technique.find)(board) {
            let next = step.apply(board, &answer)?;
            result.push((
                Finding {
                    technique: technique.key,
                    step,
                },
                next,
            ));
            if !all {
                break;
            }
        }
    }
    Ok(result)
}

pub fn advanced_order() -> Vec<&'static str> {
    let mut chain = REGISTRY.iter().collect::<Vec<_>>();
    chain.sort_by_key(|t| std::cmp::Reverse(t.weight));
    chain.into_iter().map(|t| t.key).collect()
}

#[derive(Serialize, Debug, Default)]
pub struct Assessment {
    steps: usize,
    peak: u16,
    sum: u32,
    hardest: Option<&'static str>,
    solved: bool,
}

/// Always start from original clues, independent of hint preferences.
/// Weights are tenths of a point. An incomplete trace is not a final rating.
pub fn assess(grid: Grid) -> Result<Assessment, Error> {
    let answer = match check(&grid)? {
        Check::Unique(solution) => solution,
        Check::NoSolution => return Err(Error::NoSolution),
        Check::Multiple => return Err(Error::Multiple),
    };
    let mut board = Board::new(grid);
    let mut report = Assessment::default();
    while board.grid != answer {
        let Some((tech, step)) = REGISTRY
            .iter()
            .find_map(|t| (t.find)(&board).map(|s| (t, s)))
        else {
            return Ok(report);
        };
        board = step.apply(&board, &answer)?;
        report.steps += 1;
        report.sum += u32::from(tech.weight);
        if tech.weight > report.peak {
            report.peak = tech.weight;
            report.hardest = Some(tech.key);
        }
    }
    report.solved = true;
    Ok(report)
}
#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn invalid_finder_results_do_not_mutate_board() {
        let mut solution = Grid::EMPTY;
        solution.0[0] = 1;
        let original = Board::new(Grid::EMPTY);
        let bad = Deduction::fill(0, 2, None);
        assert_eq!(bad.apply(&original, &solution).unwrap_err(), Error::BadFill);
        let erase =
            Deduction::eliminate(0, None, vec![], vec![1], vec![Fact { cell: 0, digit: 1 }])
                .unwrap();
        assert_eq!(
            erase.apply(&original, &solution).unwrap_err(),
            Error::BadElimination
        );
        let mut excluded = [0; 81];
        excluded[1] = 511 ^ bit(1);
        let limited = Board::restore(Grid::EMPTY, Grid::EMPTY, &excluded).unwrap();
        assert_eq!(
            Deduction::fill(0, 1, None)
                .apply(&limited, &solution)
                .unwrap_err(),
            Error::ZeroCandidates
        );
        assert_eq!(original.grid(), &Grid::EMPTY);
        assert_eq!(original.masks(), &[511; 81]);
    }
}
