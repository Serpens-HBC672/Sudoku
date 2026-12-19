use super::*;
use std::collections::VecDeque;

// A node is a candidate asserted true or false. Visit each literal
// once per start, retaining its predecessor for a shortest proof.
pub(in crate::techniques) fn x_chain(b: &Board) -> Option<Deduction> {
    for d in 1..=9 {
        let p = places(b, bit(d));
        let mut strong = [0; 81];
        for house in HOUSE {
            let pair = house & p;
            if pair.count_ones() == 2 {
                for i in members(pair) {
                    strong[i] |= pair ^ at(i);
                }
            }
        }
        for start in members(p) {
            for assume in [false, true] {
                let root = start * 2 + usize::from(assume);
                let mut parent = [usize::MAX; 162];
                parent[root] = root;
                let mut queue = VecDeque::from([root]);
                while let Some(node) = queue.pop_front() {
                    let i = node / 2;
                    let truth = node % 2 == 1;
                    let next = if truth { PEER[i] & p } else { strong[i] };
                    for j in members(next) {
                        let n = 2 * j + usize::from(!truth);
                        if parent[n] != usize::MAX {
                            continue;
                        }
                        parent[n] = node;
                        queue.push_back(n);
                        if truth != assume || (assume && j != start) {
                            continue;
                        }
                        let victims = if j == start {
                            at(j)
                        } else {
                            common(at(start) | at(j)) & p
                        };
                        if victims == 0 || node == root {
                            continue;
                        }
                        let mut path = vec![j];
                        let mut cur = node;
                        while cur != root {
                            path.push(cur / 2);
                            cur = parent[cur];
                        }
                        path.push(start);
                        path.reverse();
                        let mut s = if j == start && !assume {
                            Deduction::fill(start, d, None)
                        } else {
                            step("chain", 0, bit(d), facts(victims, d))?
                        };
                        s.kind = Some(if j != start {
                            "open"
                        } else if assume {
                            "weakLoop"
                        } else {
                            "strongLoop"
                        });
                        s.pattern = path;
                        return Some(s);
                    }
                }
            }
        }
    }
    None
}

// Assuming the first z false forces the other digit in that cell.
// Each hop excludes that digit from the next bivalue cell.
pub(in crate::techniques) fn xy_chain(b: &Board) -> Option<Deduction> {
    let bi = (0..81)
        .filter(|&i| b.masks[i].count_ones() == 2)
        .fold(0, |s, i| s | at(i));
    for start in members(bi) {
        for z in digits(b.masks[start]) {
            let other = b.masks[start] ^ bit(z);
            let targets = PEER[start] & places(b, bit(z));
            let mut seen = [0; 81];
            seen[start] = b.masks[start];
            let mut queue = VecDeque::from([(vec![start], vec![z], other)]);
            while let Some((path, links, forced)) = queue.pop_front() {
                let end = *path.last()?;
                for i in members(PEER[end] & bi) {
                    if b.masks[i] & forced == 0 || path.contains(&i) {
                        continue;
                    }
                    let next = b.masks[i] ^ forced;
                    if seen[i] & next != 0 {
                        continue;
                    }
                    seen[i] |= next;
                    let mut chain = path.clone();
                    let mut labels = links.clone();
                    chain.push(i);
                    labels.push(digits(forced).next()?);
                    if next == bit(z) && chain.len() >= 3 {
                        let cells = chain.iter().fold(0, |s, &j| s | at(j));
                        let mut out = facts(targets & PEER[i] & !cells, z);
                        let closed = PEER[i] & at(start) != 0;
                        if closed {
                            // Every weak link in a continuous loop is exact.
                            for (edge, &d) in chain.windows(2).zip(&labels[1..]) {
                                let v =
                                    common(at(edge[0]) | at(edge[1])) & !cells & places(b, bit(d));
                                for f in facts(v, d) {
                                    if !out.contains(&f) {
                                        out.push(f);
                                    }
                                }
                            }
                        }
                        if let Some(mut s) = step(
                            if closed { "continuous" } else { "open" },
                            cells,
                            bit(z),
                            out,
                        ) {
                            s.pattern = chain;
                            s.digits = labels;
                            s.digits.push(z);
                            return Some(s);
                        }
                    }
                    queue.push_back((chain, labels, next));
                }
            }
        }
    }
    None
}

pub(in crate::techniques) fn broken(b: &Board) -> Option<Deduction> {
    for d in 1..=9 {
        let p = places(b, bit(d));
        let mut budget = 4096;
        for i in members(p) {
            if let Some(s) = guardian_cycle(p, d, &mut vec![i], 0, p, &mut budget) {
                return Some(s);
            }
            if budget == 0 {
                break;
            }
        }
    }
    None
}

// With all other candidates of the chosen houses (guardians) false,
// each edge is a conjugate pair. An odd cycle cannot alternate.
fn guardian_cycle(
    p: u128,
    d: u8,
    path: &mut Vec<usize>,
    guards: u128,
    targets: u128,
    budget: &mut usize,
) -> Option<Deduction> {
    let end = *path.last()?;
    for u in units(end) {
        let others = (HOUSE[u] & p) ^ at(end);
        for j in members(others) {
            let close = j == path[0];
            if close {
                if path.len() < 5 || path.len() & 1 == 0 {
                    continue;
                }
            } else if j < path[0] || path.contains(&j) || path.len() >= 11 {
                continue;
            }
            let extra = others ^ at(j);
            // A guardian is outside the ring. Reusing the same house
            // for adjacent edges would put a ring vertex in the guard set.
            if guards & at(j) != 0 || path.iter().any(|&i| extra & at(i) != 0) {
                continue;
            }
            let victims = targets & common(extra);
            if victims == 0 {
                continue;
            }
            let all = guards | extra;
            if close {
                if all != 0 {
                    let mut s = step("guardians", all, bit(d), facts(victims, d))?;
                    s.pattern = path.clone();
                    s.pattern.push(path[0]);
                    s.pattern.extend(members(all));
                    return Some(s);
                }
                continue;
            }
            *budget = budget.checked_sub(1)?;
            path.push(j);
            let result = guardian_cycle(p, d, path, all, victims, budget);
            path.pop();
            if result.is_some() {
                return result;
            }
        }
    }
    None
}
