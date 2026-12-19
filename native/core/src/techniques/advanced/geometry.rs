use super::lines::{indices, Axis};
use super::*;

// The box either uses the first arm or blocks the near end of the
// conjugate pair. The target sees the first arm and the far end.
pub(in crate::techniques) fn empty(b: &Board) -> Option<Deduction> {
    for d in 1..=9 {
        let p = places(b, bit(d));
        for (box_id, &region) in HOUSE.iter().enumerate().skip(18) {
            let inside = p & region;
            if inside.count_ones() < 2 {
                continue;
            }
            for cross in members(region) {
                let [r, c, _] = units(cross);
                if inside & !(HOUSE[r] | HOUSE[c]) != 0
                    || inside & HOUSE[r] & !at(cross) == 0
                    || inside & HOUSE[c] & !at(cross) == 0
                {
                    continue;
                }
                for (arm, link) in [(r, c), (c, r)] {
                    for near in members(p & HOUSE[link] & !region) {
                        let line = units(near)[usize::from(link < 9)];
                        let other = p & HOUSE[line] & !at(near);
                        if other.count_ones() != 1 {
                            continue;
                        }
                        let victims = p & HOUSE[arm] & !region & common(other);
                        if let Some(mut s) = step(
                            "empty",
                            inside | at(near) | other,
                            bit(d),
                            facts(victims, d),
                        ) {
                            s.unit = Some(box_id);
                            s.target = Some(line);
                            return Some(s);
                        }
                    }
                }
            }
        }
    }
    None
}

// All excess positions must be in one box. If any fin is true the
// target is blocked directly, otherwise the N covers are occupied.
pub(in crate::techniques) fn finned<const N: u32>(b: &Board) -> Option<Deduction> {
    for d in 1..=9 {
        for axis in [Axis::Row, Axis::Column] {
            let positions = axis.positions(b, d);
            let mut eligible = 0_u16;
            for (i, line) in positions.iter().enumerate() {
                if (2..=N + 3).contains(&line.count_ones()) {
                    eligible |= 1 << i;
                }
            }
            for base in subsets(eligible.into()).filter(|x| x.count_ones() == N) {
                let base = base as u16;
                let full = indices(base).fold(0, |s, i| s | positions[i]);
                if !(N + 1..=N + 3).contains(&full.count_ones()) {
                    continue;
                }
                for cover in subsets(full.into()).filter(|x| x.count_ones() == N) {
                    let cover = cover as u16;
                    let mut fins = 0;
                    let mut body = 0;
                    for i in indices(base) {
                        if positions[i] & cover == 0 {
                            body = 0;
                            break;
                        }
                        for j in indices(positions[i]) {
                            let cell = at(axis.cell(i, j));
                            if cover & (1 << j) == 0 {
                                fins |= cell;
                            } else {
                                body |= cell;
                            }
                        }
                    }
                    if body == 0
                        || fins == 0
                        || fins & !HOUSE[units(fins.trailing_zeros() as usize)[2]] != 0
                    {
                        continue;
                    }
                    let mut victims = 0;
                    for i in indices(!base) {
                        for j in indices(positions[i] & cover) {
                            victims |= at(axis.cell(i, j));
                        }
                    }
                    victims &= common(fins);
                    if victims != 0 {
                        let pattern = members(body).chain(members(fins)).collect();
                        return lines::finding(Some(axis), d, pattern, facts(victims, d));
                    }
                }
            }
        }
    }
    None
}
