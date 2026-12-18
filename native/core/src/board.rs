use crate::Error;
use serde::Serialize;

pub(crate) const ALL: u16 = 0x1ff;
pub(crate) fn bit(digit: u8) -> u16 {
    1 << (digit - 1)
}
pub(crate) fn digits(mask: u16) -> impl Iterator<Item = u8> {
    (1..=9).filter(move |&d| mask & bit(d) != 0)
}

// Unit IDs 0..8 = rows, 9..17 = columns, 18..26 = boxes.
pub fn units(cell: usize) -> [usize; 3] {
    [cell / 9, 9 + cell % 9, 18 + cell / 27 * 3 + cell % 9 / 3]
}

pub fn cells(unit: usize) -> [usize; 9] {
    std::array::from_fn(|i| match unit {
        0..=8 => unit * 9 + i,
        9..=17 => i * 9 + unit - 9,
        _ => (unit - 18) / 3 * 27 + unit % 3 * 3 + i / 3 * 9 + i % 3,
    })
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Grid(pub(crate) [u8; 81]);

impl Grid {
    pub const EMPTY: Grid = Grid([0; 81]);

    pub fn parse(text: &str) -> Result<Self, Error> {
        let mut grid = Self::EMPTY;
        let mut iter = text.chars().filter(|c| !c.is_whitespace());
        for d in &mut grid.0 {
            *d = match iter.next() {
                Some('.') => 0,
                Some(c @ '0'..='9') => c as u8 - b'0',
                _ => return Err(Error::InvalidGrid),
            };
        }
        if iter.next().is_some() {
            return Err(Error::InvalidGrid);
        }
        Ok(grid)
    }

    pub fn encode(&self) -> String {
        self.0.iter().map(|d| (b'0' + d) as char).collect()
    }
    pub fn values(&self) -> &[u8; 81] {
        &self.0
    }

    pub(crate) fn constraints(&self) -> ([u16; 27], Vec<usize>) {
        let mut used = [0; 27];
        let mut repeated = [0; 27];
        for (i, &d) in self.0.iter().enumerate().filter(|(_, d)| **d != 0) {
            for u in units(i) {
                repeated[u] |= used[u] & bit(d);
                used[u] |= bit(d);
            }
        }
        let conflicts = (0..81)
            .filter(|&i| {
                self.0[i] != 0 && units(i).iter().any(|&u| repeated[u] & bit(self.0[i]) != 0)
            })
            .collect();
        (used, conflicts)
    }
}

#[derive(Clone, Debug)]
pub struct Board {
    pub(crate) givens: Grid,
    pub(crate) grid: Grid,
    pub(crate) excluded: [u16; 81],
    pub(crate) masks: [u16; 81],
    pub(crate) conflicts: Vec<usize>,
}

#[derive(Serialize)]
pub struct Snapshot {
    pub givens: String,
    pub grid: String,
    pub excluded: Vec<u16>,
    pub masks: Vec<u16>,
    pub conflicts: Vec<usize>,
    pub complete: bool,
}

impl Board {
    pub fn new(givens: Grid) -> Self {
        Self::build(givens, givens, [0; 81])
    }

    pub fn restore(givens: Grid, grid: Grid, excluded: &[u16]) -> Result<Self, Error> {
        let excluded: [u16; 81] = excluded.try_into().map_err(|_| Error::InvalidMasks)?;
        for (i, &mask) in excluded.iter().enumerate() {
            if givens.0[i] != 0 && givens.0[i] != grid.0[i] {
                return Err(Error::GivenChanged);
            }
            if mask > ALL || (grid.0[i] != 0 && mask != 0) {
                return Err(Error::InvalidMasks);
            }
        }
        Ok(Self::build(givens, grid, excluded))
    }

    pub(crate) fn build(givens: Grid, grid: Grid, excluded: [u16; 81]) -> Self {
        let (used, conflicts) = grid.constraints();
        let masks = std::array::from_fn(|i| {
            if grid.0[i] != 0 {
                return 0;
            }
            let [row, col, bx] = units(i);
            ALL & !(used[row] | used[col] | used[bx] | excluded[i])
        });
        Self {
            givens,
            grid,
            excluded,
            masks,
            conflicts,
        }
    }

    pub fn snapshot(&self) -> Snapshot {
        Snapshot {
            givens: self.givens.encode(),
            grid: self.grid.encode(),
            excluded: self.excluded.to_vec(),
            masks: self.masks.to_vec(),
            conflicts: self.conflicts.clone(),
            complete: self.conflicts.is_empty() && !self.grid.0.contains(&0),
        }
    }

    pub fn givens(&self) -> &Grid {
        &self.givens
    }
    pub fn grid(&self) -> &Grid {
        &self.grid
    }
    pub fn masks(&self) -> &[u16; 81] {
        &self.masks
    }

    pub fn enter(&self, cell: usize, digit: u8) -> Result<Self, Error> {
        if cell >= 81 || digit > 9 {
            return Err(Error::InvalidMove);
        }
        if self.givens.0[cell] != 0 {
            return Err(Error::GivenChanged);
        }
        if self.grid.0[cell] == digit && digit != 0 {
            return Ok(self.clone());
        }
        let mut grid = self.grid;
        // A replacement invalidates deductions made under the old assumption.
        let mut excluded = if grid.0[cell] == 0 {
            self.excluded
        } else {
            [0; 81]
        };
        excluded[cell] = 0;
        grid.0[cell] = digit;
        Ok(Self::build(self.givens, grid, excluded))
    }

    pub fn candidate(&self, cell: usize, digit: u8, remove: bool) -> Result<Self, Error> {
        if cell >= 81 || !(1..=9).contains(&digit) || self.grid.0[cell] != 0 {
            return Err(Error::InvalidMove);
        }
        let mut excluded = self.excluded;
        if remove {
            if self.masks[cell] & bit(digit) == 0 {
                return Err(Error::InvalidMove);
            }
            excluded[cell] |= bit(digit);
        } else {
            excluded[cell] &= !bit(digit);
        }
        let next = Self::build(self.givens, self.grid, excluded);
        if next.masks[cell] == 0 {
            return Err(Error::ZeroCandidates);
        }
        if !remove && next.masks[cell] & bit(digit) == 0 {
            return Err(Error::InvalidMove);
        }
        Ok(next)
    }
}
