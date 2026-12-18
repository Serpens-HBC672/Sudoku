use super::*;

// Pointing (box -> line) precedes claiming (line -> box) as in the original chain.
pub(super) fn find(board: &Board) -> Option<Deduction> {
    for source in (18..27).chain(0..18) {
        for d in 1..=9 {
            let pattern = spots(board, source, d);
            if pattern.len() < 2 {
                continue;
            }
            let axes: &[usize] = if source >= 18 { &[0, 1] } else { &[2] };
            for &axis in axes {
                let target = units(pattern[0])[axis];
                if pattern.iter().any(|&i| units(i)[axis] != target) {
                    continue;
                }
                let eliminations = spots(board, target, d)
                    .into_iter()
                    .filter(|i| !pattern.contains(i))
                    .map(|cell| Fact { cell, digit: d })
                    .collect();
                if let Some(step) = Deduction::eliminate(
                    source,
                    Some(target),
                    pattern.clone(),
                    vec![d],
                    eliminations,
                ) {
                    return Some(step);
                }
            }
        }
    }
    None
}
