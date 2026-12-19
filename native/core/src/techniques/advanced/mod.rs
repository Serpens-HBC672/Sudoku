//! Cell sets use bits 0..80, digit masks retain the board's d-1 convention.
//! These finders never inspect the answer. The dispatcher verifies uniqueness.
use super::*;
mod chains;
mod geometry;
mod intersections;
#[cfg(test)]
mod tests;
mod uniqueness;
mod wings;

pub(super) use chains::{broken, x_chain, xy_chain};
pub(super) use geometry::{empty, finned};
pub(super) use intersections::{fireworks, sue};
pub(super) use uniqueness::{bug, extended, oddagon, rectangle, unique_loop};
pub(super) use wings::{eri, w_wing, wxyz, xy, xyz, xyz_ring};

const ALL_CELLS: u128 = (1 << 81) - 1;
const fn at(i: usize) -> u128 {
    1 << i
}

const fn houses() -> [u128; 27] {
    let mut h = [0; 27];
    let mut i = 0;
    while i < 81 {
        h[i / 9] |= at(i);
        h[9 + i % 9] |= at(i);
        h[18 + i / 27 * 3 + i % 9 / 3] |= at(i);
        i += 1;
    }
    h
}

const HOUSE: [u128; 27] = houses();
const PEER: [u128; 81] = {
    let mut p = [0; 81];
    let mut i = 0;
    while i < 81 {
        p[i] = (HOUSE[i / 9] | HOUSE[9 + i % 9] | HOUSE[18 + i / 27 * 3 + i % 9 / 3]) ^ at(i);
        i += 1;
    }
    p
};

fn members(mut set: u128) -> impl Iterator<Item = usize> {
    std::iter::from_fn(move || {
        if set == 0 {
            return None;
        }
        let cell = set.trailing_zeros() as usize;
        set &= set - 1;
        Some(cell)
    })
}

fn subsets(set: u128) -> impl Iterator<Item = u128> {
    // Ascending nonempty submasks. Used only on small sets.
    std::iter::successors(Some(0_u128), move |&s| {
        (s != set).then(|| s.wrapping_sub(set) & set)
    })
    .skip(1)
}

fn common(set: u128) -> u128 {
    members(set).fold(ALL_CELLS, |acc, i| acc & PEER[i])
}

fn union(b: &Board, set: u128) -> u16 {
    members(set).fold(0, |mask, i| mask | b.masks[i])
}

fn places(b: &Board, mask: u16) -> u128 {
    (0..81)
        .filter(|&i| b.masks[i] & mask != 0)
        .fold(0, |s, i| s | at(i))
}

fn facts(set: u128, digit: u8) -> Vec<Fact> {
    members(set).map(|cell| Fact { cell, digit }).collect()
}

fn remove(b: &Board, set: u128, mask: u16) -> Vec<Fact> {
    members(set)
        .flat_map(|cell| digits(b.masks[cell] & mask).map(move |digit| Fact { cell, digit }))
        .collect()
}

fn step(
    kind: &'static str,
    pattern: u128,
    mask: u16,
    eliminations: Vec<Fact>,
) -> Option<Deduction> {
    if eliminations.is_empty() {
        return None;
    }
    Some(Deduction {
        fill: None,
        eliminations,
        pattern: members(pattern).collect(),
        digits: digits(mask).collect(),
        unit: None,
        target: None,
        symmetry: None,
        kind: Some(kind),
    })
}

fn pairs(mask: u16) -> impl Iterator<Item = u16> {
    digits(mask).flat_map(move |a| {
        digits(mask)
            .filter(move |&b| b > a)
            .map(move |b| bit(a) | bit(b))
    })
}
