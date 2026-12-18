//! Platform-independent Sudoku model. Indices are row-major and zero based.
mod board;
mod dlx;
mod generate;
pub mod techniques;

pub use board::{Board, Grid, Snapshot};
pub use dlx::{check, inspect, Check};
pub use generate::{count_solutions, custom, generate, Difficulty};
use serde::Serialize;

#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub enum Error {
    InvalidGrid,
    InvalidMasks,
    InvalidMove,
    GivenChanged,
    Conflict,
    NoSolution,
    Multiple,
    SearchLimit,
    WrongEntry,
    WrongExclusion,
    UnknownTechnique,
    BadFill,
    BadElimination,
    ZeroCandidates,
}
