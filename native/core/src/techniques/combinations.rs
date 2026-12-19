use super::Deduction;

// Enumerate lexicographically without materializing a list of combinations.
// A branch whose union already exceeds N can never shrink back to N.
pub(super) fn combinations<const N: u32>(
    mut rest: u16,
    chosen: u16,
    union: u16,
    sets: &[u16; 9],
    visit: &impl Fn(u16, u16) -> Option<Deduction>,
) -> Option<Deduction> {
    let needed = N - chosen.count_ones();
    if needed == 0 {
        return if union.count_ones() == N {
            visit(chosen, union)
        } else {
            None
        };
    }
    while rest.count_ones() >= needed {
        let i = rest.trailing_zeros() as usize;
        rest &= rest - 1;
        let next = union | sets[i];
        if next.count_ones() <= N {
            if let Some(step) = combinations::<N>(rest, chosen | (1 << i), next, sets, visit) {
                return Some(step);
            }
        }
    }
    None
}
