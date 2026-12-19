use super::*;

fn twins(b: &Board) -> impl Iterator<Item = (usize, usize, u16)> + '_ {
    (0..81)
        .filter(|&i| b.masks[i].count_ones() == 2)
        .flat_map(move |i| {
            (i + 1..81)
                .filter(move |&j| b.masks[i] == b.masks[j] && PEER[i] & at(j) == 0)
                .map(move |j| (i, j, b.masks[i]))
        })
}

pub(in crate::techniques) fn w_wing(b: &Board) -> Option<Deduction> {
    for (a, c, pair) in twins(b) {
        let ends = at(a) | at(c);
        for d in digits(pair) {
            let z = digits(pair ^ bit(d)).next()?;
            let victims = places(b, bit(z)) & common(ends);
            if victims == 0 {
                continue;
            }
            let p = places(b, bit(d));
            for (u, &house) in HOUSE.iter().enumerate() {
                let bridge = house & p;
                if house & ends != 0
                    || bridge & !(PEER[a] | PEER[c]) != 0
                    || bridge & !PEER[a] == 0
                    || bridge & !PEER[c] == 0
                {
                    continue;
                }
                // Any placement in this house forces one end to be z.
                let kind = if bridge.count_ones() == 2 {
                    "w"
                } else {
                    "grouped"
                };
                let mut s = step(kind, ends | bridge, pair, facts(victims, z))?;
                s.unit = Some(u);
                s.pattern = vec![a, c];
                s.pattern.extend(members(bridge));
                return Some(s);
            }
        }
    }
    None
}

// Two identical bivalue ends cannot take the same digit: that would
// empty the box for that digit. Each end also locks the opposite arm.
pub(in crate::techniques) fn eri(b: &Board) -> Option<Deduction> {
    for (a, c, pair) in twins(b) {
        let ends = at(a) | at(c);
        for (u, &region) in HOUSE.iter().enumerate().skip(18) {
            let arms = region & places(b, pair);
            if digits(pair).any(|d| region & places(b, bit(d)) == 0)
                || region & ends != 0
                || arms & !(PEER[a] | PEER[c]) != 0
                || arms & PEER[a] & PEER[c] == 0
                || arms & !PEER[a] == 0
                || arms & !PEER[c] == 0
            {
                continue;
            }
            let mut out = vec![];
            for d in digits(pair) {
                let p = places(b, bit(d));
                let local = p & region;
                let targets = common(ends)
                    | common(at(a) | (local & !PEER[c]))
                    | common(at(c) | (local & !PEER[a]));
                out.extend(facts(targets & p & !ends, d));
            }
            if let Some(mut s) = step("eri", arms | ends, pair, out) {
                s.unit = Some(u);
                s.pattern = vec![a, c];
                s.pattern.extend(members(arms));
                return Some(s);
            }
        }
    }
    None
}

pub(in crate::techniques) fn xy(b: &Board) -> Option<Deduction> {
    hinge(b, 2, false)
}
pub(in crate::techniques) fn xyz(b: &Board) -> Option<Deduction> {
    hinge(b, 3, false)
}
pub(in crate::techniques) fn xyz_ring(b: &Board) -> Option<Deduction> {
    hinge(b, 3, true)
}

fn hinge(b: &Board, size: u32, ring: bool) -> Option<Deduction> {
    for (pivot, &mask) in b.masks.iter().enumerate() {
        if mask.count_ones() != size {
            continue;
        }
        let wings = members(PEER[pivot])
            .filter(|&i| b.masks[i].count_ones() == 2)
            .fold(0, |s, i| s | at(i));
        for a in members(wings) {
            for c in members(wings & !PEER[a]).filter(|&c| c > a) {
                let pair = b.masks[a] | b.masks[c];
                let z = b.masks[a] & b.masks[c];
                if pair.count_ones() != 3 || mask | pair != pair || (size == 2 && mask & z != 0) {
                    continue;
                }
                let pattern = at(a) | at(c) | at(pivot);
                let d = digits(z).next()?;
                let p = places(b, z);
                if ring {
                    if let Some(s) = close_ring(b, [pivot, a, c], pair, d, p) {
                        return Some(s);
                    }
                } else {
                    let need = if size == 2 { at(a) | at(c) } else { pattern };
                    if let Some(mut s) =
                        step("wing", pattern, pair, facts(p & common(need) & !pattern, d))
                    {
                        s.pattern = vec![pivot, a, c];
                        return Some(s);
                    }
                }
            }
        }
    }
    None
}

fn close_ring(b: &Board, trio: [usize; 3], mask: u16, z: u8, p: u128) -> Option<Deduction> {
    let [pivot, a, c] = trio;
    let shape = at(pivot) | at(a) | at(c);
    for (u, &house) in HOUSE.iter().enumerate() {
        let bridge = p & house;
        if house & shape != 0
            || bridge & !(PEER[a] | PEER[c]) != 0
            || bridge & !PEER[a] == 0
            || bridge & !PEER[c] == 0
        {
            continue;
        }
        // The bridge forbids both wings being z, so all three digits
        // occur once. For each bridge position also test the possible
        // location of z in the trio, including the pivot.
        let mut out = vec![];
        for d in digits(mask ^ bit(z)) {
            let q = places(b, bit(d));
            out.extend(facts(q & !shape & common(q & shape), d));
        }
        let mut victims = p;
        let mut possible = false;
        for link in members(bridge) {
            for loc in members(shape & !PEER[link]) {
                possible = true;
                victims &= PEER[link] | PEER[loc];
            }
        }
        if possible {
            out.extend(facts(victims, z));
            if let Some(mut s) = step("complete", shape | bridge, mask, out) {
                s.unit = Some(u);
                s.pattern = trio.to_vec();
                s.pattern.extend(members(bridge));
                return Some(s);
            }
        }
    }
    None
}

// Four cells, four digits. Three digits can each occur at most once,
// so the remaining (non-restricted) digit must occur at least once.
pub(in crate::techniques) fn wxyz(b: &Board) -> Option<Deduction> {
    for (i, &mask) in b.masks.iter().enumerate() {
        if !(2..=4).contains(&mask.count_ones()) {
            continue;
        }
        let mut rest = members(PEER[i])
            .filter(|&j| b.masks[j].count_ones() >= 2 && (b.masks[j] | mask).count_ones() <= 4)
            .fold(0, |s, j| s | at(j));
        while rest != 0 {
            let a = rest.trailing_zeros() as usize;
            rest &= rest - 1;
            for c in members(rest) {
                let partial = mask | b.masks[a] | b.masks[c];
                if partial.count_ones() > 4 {
                    continue;
                }
                for e in members(rest).filter(|&e| e > c) {
                    let all = partial | b.masks[e];
                    if all.count_ones() != 4 {
                        continue;
                    }
                    let group = at(i) | at(a) | at(c) | at(e);
                    let mut free = digits(all).filter_map(|d| {
                        let loc = members(group)
                            .filter(|&j| b.masks[j] & bit(d) != 0)
                            .fold(0, |s, j| s | at(j));
                        let restricted = members(loc).all(|j| loc & !(PEER[j] | at(j)) == 0);
                        (!restricted).then_some((d, loc))
                    });
                    if let Some((d, loc)) = free.next() {
                        if free.next().is_none() {
                            let targets = common(loc) & places(b, bit(d)) & !group;
                            if let Some(mut s) = step("wxyz", group, all, facts(targets, d)) {
                                s.pattern = vec![i, a, c, e];
                                return Some(s);
                            }
                        }
                    }
                }
            }
        }
    }
    None
}
