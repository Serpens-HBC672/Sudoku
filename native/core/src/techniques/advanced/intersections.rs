use super::*;
use crate::board::ALL;

// A digit may occur on one flank and in the intersection, never on
// both flanks. Equality of union size and cell count then locks all
// the digits, including those present only in an auxiliary set.
pub(in crate::techniques) fn sue(b: &Board) -> Option<Deduction> {
    let open = (0..81)
        .filter(|&i| b.masks[i].count_ones() >= 2)
        .fold(0, |s, i| s | at(i));
    for (u, &region) in HOUSE.iter().enumerate().skip(18) {
        for (v, &line) in HOUSE.iter().enumerate().take(18) {
            let overlap = line & region & open;
            if overlap.count_ones() < 2 {
                continue;
            }
            for middle in subsets(overlap).filter(|s| s.count_ones() >= 2) {
                let m = union(b, middle);
                if m.count_ones() < middle.count_ones() + 2 {
                    continue;
                }
                let flank = |zone| {
                    subsets(zone)
                        .filter_map(|s| {
                            let mask = union(b, s);
                            (mask.count_ones() > s.count_ones() && (mask & m).count_ones() >= 2)
                                .then_some((s, mask))
                        })
                        .collect::<Vec<_>>()
                };
                let side = flank(region & open & !line);
                for (a, x) in flank(line & open & !region) {
                    for &(c, y) in &side {
                        let group = middle | a | c;
                        let mask = x | y | m;
                        if x & y != 0 || group.count_ones() != mask.count_ones() {
                            continue;
                        }
                        let mut out = vec![];
                        for d in digits(mask) {
                            let p = places(b, bit(d));
                            out.extend(facts(p & !group & common(p & group), d));
                        }
                        if let Some(mut s) = step("sueDeCoq", group, mask, out) {
                            s.unit = Some(v);
                            s.target = Some(u);
                            return Some(s);
                        }
                    }
                }
            }
        }
    }
    None
}

// For each digit the row and column either use the stem or occupy
// distinct, non-attacking cells. At least one outside leaf must be
// used in the latter case because the two inside arms share a box.
fn supports(p: u128, stem: usize) -> Vec<u128> {
    let [r, c, _] = units(stem);
    let mut out = vec![];
    for i in members(p & HOUSE[r]) {
        for j in members(p & HOUSE[c] & !PEER[i]) {
            out.push(at(i) | at(j));
        }
    }
    out
}

pub(in crate::techniques) fn fireworks(b: &Board) -> Option<Deduction> {
    let open = places(b, ALL);
    for stem in members(open) {
        let [r, c, region] = units(stem);
        let row = HOUSE[r] & !HOUSE[region];
        let col = HOUSE[c] & !HOUSE[region];
        for mask in subsets(b.masks[stem].into()).filter(|m| (2..=3).contains(&m.count_ones())) {
            let mask = mask as u16;
            let p = places(b, mask);
            if (p & row).count_ones() != 1 || (p & col).count_ones() != 1 {
                continue;
            }
            let group = at(stem) | (p & (row | col));
            if mask.count_ones() == 3 {
                if let Some(s) = step("triple", group, mask, remove(b, group, !mask)) {
                    return Some(s);
                }
                continue;
            }
            // Dual fireworks: intersect the exclusions of every
            // compatible pair of row/column placements.
            let mut ds = digits(mask);
            let (d, e) = (ds.next()?, ds.next()?);
            let (x, y) = (places(b, bit(d)), places(b, bit(e)));
            let (left, right) = (supports(x, stem), supports(y, stem));
            let (mut vx, mut vy) = (x, y);
            let mut possible = false;
            for &a in &left {
                for &z in &right {
                    if a & z != 0 {
                        continue;
                    }
                    possible = true;
                    vx &= members(a).fold(z, |s, i| s | PEER[i]);
                    vy &= members(z).fold(a, |s, i| s | PEER[i]);
                }
            }
            if possible {
                let mut out = facts(vx, d);
                out.extend(facts(vy, e));
                if let Some(mut s) = step("dual", group, mask, out) {
                    s.unit = Some(r);
                    s.target = Some(c);
                    return Some(s);
                }
            }
        }
    }
    None
}
