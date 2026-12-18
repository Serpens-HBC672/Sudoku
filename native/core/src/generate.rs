//! Seeded randomized MRV backtracking, independent from exact-cover validation.
use crate::board::{bit, units, Grid, ALL};
use crate::Error;
use rand::{rngs::StdRng, seq::SliceRandom, SeedableRng};
use serde::Deserialize;

#[derive(Clone, Copy, Deserialize)]
#[serde(rename_all = "camelCase")]
pub enum Difficulty {
    Easy,
    Medium,
    Hard,
}

pub fn generate(level: Difficulty, seed: u64) -> Result<Grid, Error> {
    let target = match level {
        Difficulty::Easy => 40,
        Difficulty::Medium => 51,
        Difficulty::Hard => 57,
    };
    let mut rng = StdRng::seed_from_u64(seed);
    let mut puzzle = Grid::EMPTY;
    let mut order = std::array::from_fn(|i| i as u8 + 1);
    order.shuffle(&mut rng);
    // Randomize tie-breaking and digit order for the complete grid.
    let mut positions: [usize; 81] = std::array::from_fn(|i| i);
    positions.shuffle(&mut rng);
    let mut solver = Search::new(&puzzle, order, positions);
    solver.visit(1);
    puzzle = solver.first.ok_or(Error::SearchLimit)?;
    positions.shuffle(&mut rng);
    let mut removed = 0;
    for cell in positions {
        let d = puzzle.0[cell];
        puzzle.0[cell] = 0;
        if count_solutions(&puzzle) == Ok(1) {
            removed += 1;
            if removed == target {
                break;
            }
        } else {
            puzzle.0[cell] = d;
        }
    }
    Ok(puzzle)
}

/// Returns 0, 1 or 2 (at least two). A budget exhaustion never implies uniqueness.
pub fn count_solutions(grid: &Grid) -> Result<u8, Error> {
    if !grid.constraints().1.is_empty() {
        return Err(Error::Conflict);
    }
    let mut search = Search::new(
        grid,
        [1, 2, 3, 4, 5, 6, 7, 8, 9],
        std::array::from_fn(|i| i),
    );
    search.visit(2);
    if search.budget == 0 {
        return Err(Error::SearchLimit);
    }
    Ok(search.found)
}

struct Search {
    grid: Grid,
    used: [u16; 27],
    order: [u8; 9],
    positions: [usize; 81],
    first: Option<Grid>,
    found: u8,
    budget: usize,
}
impl Search {
    fn new(grid: &Grid, order: [u8; 9], positions: [usize; 81]) -> Self {
        Self {
            grid: *grid,
            used: grid.constraints().0,
            order,
            positions,
            first: None,
            found: 0,
            budget: 500_000,
        }
    }
    fn visit(&mut self, limit: u8) {
        if self.budget == 0 {
            return;
        }
        self.budget -= 1;
        let mut best = None;
        let mut min = 10;
        for &i in &self.positions {
            if self.grid.0[i] != 0 {
                continue;
            }
            let [r, c, b] = units(i);
            let options = ALL & !(self.used[r] | self.used[c] | self.used[b]);
            let count = options.count_ones();
            if count == 0 {
                return;
            }
            if count < min {
                best = Some((i, options));
                min = count;
                if min == 1 {
                    break;
                }
            }
        }
        let Some((i, options)) = best else {
            self.found += 1;
            self.first.get_or_insert(self.grid);
            return;
        };
        for d in self.order {
            if options & bit(d) == 0 {
                continue;
            }
            self.grid.0[i] = d;
            for u in units(i) {
                self.used[u] |= bit(d);
            }
            self.visit(limit);
            for u in units(i) {
                self.used[u] &= !bit(d);
            }
            self.grid.0[i] = 0;
            if self.found >= limit || self.budget == 0 {
                break;
            }
        }
    }
}
