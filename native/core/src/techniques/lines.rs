//! Nine positions per line, indexed in the order used by the archived solver.
use super::*;

#[derive(Clone, Copy, PartialEq, Eq)]
pub(super) enum Axis {
    Row,
    Column,
}

impl Axis {
    pub fn name(self) -> &'static str {
        match self {
            Self::Row => "row",
            Self::Column => "col",
        }
    }
    pub fn cell(self, line: usize, position: usize) -> usize {
        match self {
            Self::Row => line * 9 + position,
            Self::Column => position * 9 + line,
        }
    }
    pub fn positions(self, board: &Board, digit: u8) -> [u16; 9] {
        let flag = bit(digit);
        std::array::from_fn(|line| {
            (0..9).fold(0, |mask, pos| {
                mask | (u16::from(board.masks[self.cell(line, pos)] & flag != 0) << pos)
            })
        })
    }
}

/// Iterate bits in ascending position order. Only called for nine-bit sets.
pub(super) fn indices(mask: u16) -> impl Iterator<Item = usize> {
    digits(mask).map(|d| d as usize - 1)
}

pub(super) fn finding(
    axis: Option<Axis>,
    digit: u8,
    pattern: Vec<usize>,
    eliminations: Vec<Fact>,
) -> Option<Deduction> {
    if eliminations.is_empty() {
        return None;
    }
    Some(Deduction {
        fill: None,
        eliminations,
        pattern,
        digits: vec![digit],
        unit: None,
        target: None,
        symmetry: None,
        kind: axis.map(Axis::name),
    })
}
