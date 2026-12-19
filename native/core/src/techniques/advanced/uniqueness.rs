//! In a unique puzzle a swappable pattern cannot be completed entirely
//! with its base digits. An odd cycle needs an escape even without uniqueness.
use super::*;
use crate::board::ALL;

fn escapes(b: &Board, group: u128, base: u16) -> Option<Deduction> {
    let roofs = members(group)
        .filter(|&i| b.masks[i] & !base != 0)
        .fold(0, |s, i| s | at(i));
    if roofs == 0 {
        return None;
    }
    if roofs.count_ones() == 1 {
        return step("type1", group, base, remove(b, roofs, base));
    }
    let extra = union(b, roofs) & !base;
    if extra.count_ones() == 1 {
        return step(
            "type2",
            group,
            base,
            remove(b, common(roofs) & !group, extra),
        );
    }
    // The extra digits collectively occupy at least one slot in a
    // shared house. Treat them as one virtual cell in a naked subset.
    for u in units(roofs.trailing_zeros() as usize) {
        if roofs & !HOUSE[u] != 0 {
            continue;
        }
        let rest = HOUSE[u] & !group & places(b, ALL);
        for aux in subsets(rest) {
            let locked = extra | union(b, aux);
            if locked.count_ones() != aux.count_ones() + 1 {
                continue;
            }
            let out = remove(b, rest & !aux, locked);
            if let Some(mut s) = step("type3", group, base, out) {
                s.pattern.extend(members(aux));
                s.unit = Some(u);
                return Some(s);
            }
        }
    }
    None
}

pub(in crate::techniques) fn rectangle(b: &Board) -> Option<Deduction> {
    for (floor, &pair) in b.masks.iter().enumerate() {
        if pair.count_ones() != 2 {
            continue;
        }
        for target in members(ALL_CELLS & !(PEER[floor] | at(floor))) {
            let x = floor / 9 * 9 + target % 9;
            let y = target / 9 * 9 + floor % 9;
            if units(x)[2] != units(floor)[2] && units(y)[2] != units(floor)[2] {
                continue;
            }
            if b.masks[x] & b.masks[y] & b.masks[target] & pair != pair {
                continue;
            }
            let group = at(floor) | at(x) | at(y) | at(target);
            if let Some(s) = escapes(b, group, pair) {
                return Some(s);
            }
            for d in digits(pair) {
                let q = places(b, bit(d)) & !group;
                let [r, c, _] = units(target);
                if q & (HOUSE[r] | HOUSE[c]) == 0 {
                    let out = remove(b, at(target), pair ^ bit(d));
                    return step("hidden", group, pair, out);
                }
                // Type 4: the two roofs must use d once. Using the
                // other base digit as well would complete the rectangle.
                for (u, partner, other) in [(r, y, x), (c, x, y)] {
                    if b.masks[other] == pair && q & HOUSE[u] == 0 {
                        let out = remove(b, at(partner) | at(target), pair ^ bit(d));
                        return step("type4", group, pair, out);
                    }
                }
            }
        }
    }
    None
}

// Select N matching positions on parallel lines. If all use the same N
// digits on each side, swapping both sides preserves lines and boxes.
// Across different bands/stacks each affected box must be saturated too.
pub(in crate::techniques) fn extended(b: &Board) -> Option<Deduction> {
    for axis in [lines::Axis::Row, lines::Axis::Column] {
        for a in 0..8 {
            for c in a + 1..9 {
                let mut eligible = 0;
                for i in 0..9 {
                    let shared = b.masks[axis.cell(a, i)] & b.masks[axis.cell(c, i)];
                    if shared.count_ones() >= 2 {
                        eligible |= at(i);
                    }
                }
                for positions in subsets(eligible) {
                    let n = positions.count_ones();
                    if !(3..=8).contains(&n) {
                        continue;
                    }
                    let mut group = 0;
                    let mut shared = 0;
                    for i in members(positions) {
                        let (x, y) = (axis.cell(a, i), axis.cell(c, i));
                        group |= at(x) | at(y);
                        shared |= b.masks[x] & b.masks[y];
                    }
                    if shared.count_ones() < n || (union(b, group) & !shared).count_ones() > 3 {
                        continue;
                    }
                    for mask in subsets(shared.into()).filter(|s| s.count_ones() == n) {
                        let mask = mask as u16;
                        if members(group).any(|i| (b.masks[i] & mask).count_ones() < 2) {
                            continue;
                        }
                        if a / 3 != c / 3
                            && (0..3).any(|k| {
                                let chunk = positions & (7 << (3 * k));
                                let mut block = 0;
                                for i in members(chunk) {
                                    block |= at(axis.cell(a, i)) | at(axis.cell(c, i));
                                }
                                (union(b, block) & mask).count_ones() != chunk.count_ones()
                            })
                        {
                            continue;
                        }
                        if let Some(mut s) = escapes(b, group, mask) {
                            s.unit = Some(
                                units(axis.cell(a, 0))[usize::from(axis == lines::Axis::Column)],
                            );
                            s.target = Some(
                                units(axis.cell(c, 0))[usize::from(axis == lines::Axis::Column)],
                            );
                            return Some(s);
                        }
                    }
                }
            }
        }
    }
    None
}

pub(in crate::techniques) fn unique_loop(b: &Board) -> Option<Deduction> {
    cycles(b, false)
}

pub(in crate::techniques) fn oddagon(b: &Board) -> Option<Deduction> {
    cycles(b, true)
}

fn cycles(b: &Board, odd: bool) -> Option<Deduction> {
    let mut budget = 12000;
    for pair in pairs(ALL) {
        let mut nodes = 0;
        let mut pure = 0;
        for (i, &mask) in b.masks.iter().enumerate() {
            if mask & pair == pair {
                nodes |= at(i);
                if mask == pair {
                    pure |= at(i);
                }
            }
        }
        if pure.count_ones() < 2 || pure == nodes {
            continue;
        }
        let graph = Cycle {
            b,
            nodes,
            pure,
            pair,
            odd,
        };
        for start in members(pure) {
            if let Some(s) = graph.walk(&mut vec![start], at(start), &mut budget) {
                return Some(s);
            }
            if budget == 0 {
                return None;
            }
        }
    }
    None
}

struct Cycle<'a> {
    b: &'a Board,
    nodes: u128,
    pure: u128,
    pair: u16,
    odd: bool,
}

impl Cycle<'_> {
    fn walk(&self, path: &mut Vec<usize>, used: u128, budget: &mut usize) -> Option<Deduction> {
        *budget = budget.checked_sub(1)?;
        let end = *path.last()?;
        let n = path.len();
        let edges = if self.odd {
            PEER[end]
        } else {
            HOUSE[units(end)[(n - 1) % 2]]
        };
        if n >= 5 && (n % 2 == 1) == self.odd && edges & at(path[0]) != 0 {
            let even = path.iter().step_by(2).fold(0, |s, &i| s | at(i));
            if self.odd
                || HOUSE.iter().all(|&h| {
                    let count = (used & h).count_ones();
                    count == 0 || (count == 2 && (even & h).count_ones() == 1)
                })
            {
                if let Some(mut s) = escapes(self.b, used, self.pair) {
                    s.pattern[..n].copy_from_slice(path);
                    return Some(s);
                }
            }
        }
        if n >= 12 {
            return None;
        }
        for j in members(edges & self.nodes & !used) {
            if (self.pure & at(j) != 0 && j < path[0])
                || ((used | at(j)) & !self.pure).count_ones() > 3
            {
                continue;
            }
            if !self.odd
                && units(j)
                    .iter()
                    .any(|&u| (HOUSE[u] & used).count_ones() >= 2)
            {
                continue;
            }
            path.push(j);
            let result = self.walk(path, used | at(j), budget);
            path.pop();
            if result.is_some() || *budget == 0 {
                return result;
            }
        }
        None
    }
}

#[derive(Default, Clone)]
struct Counts {
    once: [u16; 27],
    twice: [u16; 27],
}

impl Counts {
    fn add(&mut self, i: usize, pair: u16) -> bool {
        for u in units(i) {
            if self.twice[u] & pair != 0 {
                return false;
            }
            self.twice[u] |= self.once[u] & pair;
            self.once[u] ^= pair;
        }
        true
    }
}

pub(in crate::techniques) fn bug(b: &Board) -> Option<Deduction> {
    let mut counts = Counts::default();
    let mut multi = vec![];
    let mut extra = 0;
    for (i, &mask) in b.masks.iter().enumerate() {
        if b.grid.0[i] != 0 {
            continue;
        }
        match mask.count_ones() {
            0 | 1 => return None,
            2 => {
                if !counts.add(i, mask) {
                    return None;
                }
            }
            n => {
                extra += n - 2;
                multi.push(i);
            }
        }
    }
    if extra < 2 || multi.len() > 5 {
        return None;
    }
    choose_pairs(b, &multi, counts, &mut vec![], &mut 16384)
}

fn choose_pairs(
    b: &Board,
    multi: &[usize],
    counts: Counts,
    extras: &mut Vec<Fact>,
    budget: &mut usize,
) -> Option<Deduction> {
    *budget = budget.checked_sub(1)?;
    if let Some((&i, rest)) = multi.split_first() {
        for pair in pairs(b.masks[i]) {
            let mut next = counts.clone();
            if next.add(i, pair) {
                let len = extras.len();
                extras.extend(remove(b, at(i), !pair));
                let s = choose_pairs(b, rest, next, extras, budget);
                extras.truncate(len);
                if s.is_some() || *budget == 0 {
                    return s;
                }
            }
        }
        return None;
    }
    if counts.once != [0; 27] {
        return None;
    }
    // Without an extra, flipping every bivalue cell gives a second solution.
    let mut out = vec![];
    for (cell, &mask) in b.masks.iter().enumerate() {
        for digit in digits(mask) {
            if extras.iter().all(|f| {
                if cell == f.cell {
                    digit != f.digit
                } else {
                    digit == f.digit && PEER[cell] & at(f.cell) != 0
                }
            }) {
                out.push(Fact { cell, digit });
            }
        }
    }
    let mut s = step("bug+n", 0, 0, out)?;
    s.pattern = extras.iter().map(|f| f.cell).collect();
    s.digits = extras.iter().map(|f| f.digit).collect();
    Some(s)
}
