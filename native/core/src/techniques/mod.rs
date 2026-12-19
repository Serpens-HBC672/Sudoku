//! Read-only finders share a registry. Only the dispatcher can commit a deduction.
mod advanced;
mod combinations;
mod fish;
mod gsp;
mod lines;
mod links;
mod locked;
mod singles;
mod subsets;
use combinations::combinations;
pub use gsp::Symmetry;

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
    Technique {
        key: "xWing",
        weight: 32,
        find: fish::find::<2>,
    },
    Technique {
        key: "swordfish",
        weight: 38,
        find: fish::find::<3>,
    },
    Technique {
        key: "skyscraper",
        weight: 40,
        find: links::skyscraper,
    },
    Technique {
        key: "twoStringKite",
        weight: 40,
        find: links::kite,
    },
    Technique {
        key: "emptyRectangle",
        weight: 40,
        find: advanced::empty,
    },
    Technique {
        key: "eriPair",
        weight: 43,
        find: advanced::eri,
    },
    Technique {
        key: "wWing",
        weight: 44,
        find: advanced::w_wing,
    },
    Technique {
        key: "xyWing",
        weight: 42,
        find: advanced::xy,
    },
    Technique {
        key: "xyzWing",
        weight: 43,
        find: advanced::xyz,
    },
    Technique {
        key: "xyzRing",
        weight: 47,
        find: advanced::xyz_ring,
    },
    Technique {
        key: "bugPlusN",
        weight: 50,
        find: advanced::bug,
    },
    Technique {
        key: "bivalueOddagon",
        weight: 51,
        find: advanced::oddagon,
    },
    Technique {
        key: "wxyzWing",
        weight: 46,
        find: advanced::wxyz,
    },
    Technique {
        key: "uniqueRectangle",
        weight: 45,
        find: advanced::rectangle,
    },
    Technique {
        key: "uniqueLoop",
        weight: 50,
        find: advanced::unique_loop,
    },
    Technique {
        key: "extendedRectangle",
        weight: 52,
        find: advanced::extended,
    },
    Technique {
        key: "finnedXWing",
        weight: 43,
        find: advanced::finned::<2>,
    },
    Technique {
        key: "finnedSwordfish",
        weight: 45,
        find: advanced::finned::<3>,
    },
    Technique {
        key: "finnedJellyfish",
        weight: 47,
        find: advanced::finned::<4>,
    },
    Technique {
        key: "sueDeCoq",
        weight: 55,
        find: advanced::sue,
    },
    Technique {
        key: "fireworks",
        weight: 57,
        find: advanced::fireworks,
    },
    Technique {
        key: "brokenWing",
        weight: 53,
        find: advanced::broken,
    },
    Technique {
        key: "xChain",
        weight: 50,
        find: advanced::x_chain,
    },
    Technique {
        key: "xyChain",
        weight: 52,
        find: advanced::xy_chain,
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
        let valid = |Fact { cell, digit }: Fact| {
            cell < 81 && (1..=9).contains(&digit) && board.masks[cell] & bit(digit) != 0
        };
        if let Some(f) = self.fill {
            if !valid(f) || answer.0[f.cell] != f.digit || !self.eliminations.is_empty() {
                return Err(Error::BadFill);
            }
        } else {
            if self.eliminations.is_empty() {
                return Err(Error::BadElimination);
            }
            for &f in &self.eliminations {
                if !valid(f) || answer.0[f.cell] == f.digit {
                    return Err(Error::BadElimination);
                }
            }
        }
        let next = self.commit(board)?;
        if (0..81).any(|i| next.grid.0[i] == 0 && next.masks[i] == 0) {
            return Err(Error::ZeroCandidates);
        }
        Ok(next)
    }

    fn commit(&self, board: &Board) -> Result<Board, Error> {
        if let Some(f) = self.fill {
            return board.enter(f.cell, f.digit);
        }
        let mut next = board.clone();
        for f in &self.eliminations {
            next.erase(f.cell, f.digit);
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
    scan(board, order, all, false)
}

/// Explicit opt-in for interactive hints only. Never count an answer reveal
/// as a technique, include one in a list, or use one during assessment.
pub fn hint(board: &Board, order: &[String], all: bool) -> Result<Vec<(Finding, Board)>, Error> {
    scan(board, order, all, true)
}

fn scan(
    original: &Board,
    order: &[String],
    all: bool,
    interactive: bool,
) -> Result<Vec<(Finding, Board)>, Error> {
    if !interactive && !original.conflicts.is_empty() {
        return Err(Error::Conflict);
    }
    let answer = match check(&original.givens)? {
        Check::Unique(answer) => answer,
        Check::NoSolution => return Err(Error::NoSolution),
        Check::Multiple => return Err(Error::Multiple),
    };
    let view = original.without_wrong_entries(&answer);
    if !interactive && view.is_some() {
        return Err(Error::WrongEntry);
    }
    let board = view.as_ref().unwrap_or(original);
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
    if interactive && !all && result.is_empty() {
        // min_by_key returns the first minimum in row-major order.
        if let Some(cell) = (0..81)
            .filter(|&i| board.grid.0[i] == 0)
            .min_by_key(|&i| board.masks[i].count_ones())
        {
            let step = Deduction::fill(cell, answer.0[cell], None);
            let next = step.apply(board, &answer)?;
            result.push((
                Finding {
                    technique: "advanced",
                    step,
                },
                next,
            ));
        }
    }
    if view.is_some() {
        return reconcile_entries(original, &answer, result);
    }
    Ok(result)
}

/// Check the natural deduction first. Offer a correction only when its fill
/// or first relevant elimination actually reaches a wrong cell. Preserve all
/// other guesses on the real board and deduplicate fixes in list mode.
fn reconcile_entries(
    original: &Board,
    answer: &Grid,
    steps: Vec<(Finding, Board)>,
) -> Result<Vec<(Finding, Board)>, Error> {
    let mut seen = [false; 81];
    let mut suggestions = Vec::with_capacity(steps.len());
    for (finding, _) in steps {
        let touched = finding
            .step
            .fill
            .iter()
            .chain(&finding.step.eliminations)
            .map(|fact| fact.cell)
            .find(|&cell| original.grid.0[cell] != 0 && original.grid.0[cell] != answer.0[cell]);
        let proposal = if let Some(cell) = touched {
            if seen[cell] {
                continue;
            }
            seen[cell] = true;
            Finding {
                technique: "fix",
                step: Deduction::fill(cell, answer.0[cell], None),
            }
        } else {
            finding
        };
        let next = proposal.step.commit(original)?;
        suggestions.push((proposal, next));
    }
    Ok(suggestions)
}

pub fn advanced_order() -> Vec<&'static str> {
    by_weight(REGISTRY)
}

// Until Kotlin has labels and explanations, keep the Android contract
// stable while Rust callers can use the complete registry.
const ANDROID_COUNT: usize = 14;
pub fn android_catalog() -> (Vec<&'static str>, Vec<&'static str>) {
    let supported = &REGISTRY[..ANDROID_COUNT];
    (
        supported.iter().map(|t| t.key).collect(),
        by_weight(supported),
    )
}

fn by_weight(registry: &[Technique]) -> Vec<&'static str> {
    let mut chain = registry.iter().collect::<Vec<_>>();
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

/// Preserve differing cells for the editor without solving the grid twice.
pub enum Evaluation {
    Rated(Assessment),
    Multiple(Vec<usize>),
}

pub fn assess(grid: Grid) -> Result<Assessment, Error> {
    match evaluate(grid)? {
        Evaluation::Rated(report) => Ok(report),
        Evaluation::Multiple(_) => Err(Error::Multiple),
    }
}

/// Always start from original clues, independent of hint preferences.
/// Weights are tenths of a point. An incomplete trace is not a final rating.
pub fn evaluate(grid: Grid) -> Result<Evaluation, Error> {
    evaluate_with(grid, REGISTRY)
}

pub fn evaluate_android(grid: Grid) -> Result<Evaluation, Error> {
    evaluate_with(grid, &REGISTRY[..ANDROID_COUNT])
}

fn evaluate_with(grid: Grid, registry: &[Technique]) -> Result<Evaluation, Error> {
    let (result, differences) = crate::inspect(&grid)?;
    let answer = match result {
        Check::Unique(solution) => solution,
        Check::NoSolution => return Err(Error::NoSolution),
        Check::Multiple => return Ok(Evaluation::Multiple(differences)),
    };
    let mut board = Board::new(grid);
    let mut report = Assessment::default();
    while board.grid != answer {
        let Some((tech, step)) = registry
            .iter()
            .find_map(|t| (t.find)(&board).map(|s| (t, s)))
        else {
            return Ok(Evaluation::Rated(report));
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
    Ok(Evaluation::Rated(report))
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
