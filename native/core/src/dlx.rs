//! Algorithm X with dancing links. Each row encodes (cell, digit) and covers
//! one cell constraint and three unit/digit constraints. Stop at two solutions.
use crate::board::{bit, units, Grid};
use crate::Error;

#[derive(Debug, PartialEq, Eq)]
pub enum Check {
    NoSolution,
    Unique(Grid),
    Multiple,
}

pub fn check(grid: &Grid) -> Result<Check, Error> {
    inspect(grid).map(|(result, _)| result)
}

/// Retain only the differing cell indices, not both solutions.
pub fn inspect(grid: &Grid) -> Result<(Check, Vec<usize>), Error> {
    let (used, conflicts) = grid.constraints();
    if !conflicts.is_empty() {
        return Err(Error::Conflict);
    }
    let mut search = Cover::new();
    for (cell, &given) in grid.0.iter().enumerate() {
        let [r, c, b] = units(cell);
        for d in 1..=9 {
            let allowed = if given != 0 {
                d == given
            } else {
                (used[r] | used[c] | used[b]) & bit(d) == 0
            };
            if allowed {
                let column = |u| 82 + 9 * u + usize::from(d - 1);
                search.add_row(cell, d, [1 + cell, column(r), column(c), column(b)]);
            }
        }
    }
    let mut path = Grid::EMPTY;
    search.visit(&mut path)?;
    Ok((search.result, search.differences))
}

const COLS: usize = 324;

#[derive(Clone, Copy)]
struct Node {
    l: usize,
    r: usize,
    u: usize,
    d: usize,
    col: usize,
    cell: usize,
    digit: u8,
}

struct Cover {
    nodes: Vec<Node>,
    size: [usize; COLS + 1],
    result: Check,
    differences: Vec<usize>,
    remaining: usize,
}

impl Cover {
    fn new() -> Self {
        let mut nodes = Vec::with_capacity(COLS + 1 + 729 * 4);
        for i in 0..=COLS {
            nodes.push(Node {
                l: (i + COLS) % (COLS + 1),
                r: (i + 1) % (COLS + 1),
                u: i,
                d: i,
                col: i,
                cell: 0,
                digit: 0,
            });
        }
        Self {
            nodes,
            size: [0; COLS + 1],
            result: Check::NoSolution,
            differences: vec![],
            remaining: 2_000_000,
        }
    }

    fn add_row(&mut self, cell: usize, digit: u8, cols: [usize; 4]) {
        let start = self.nodes.len();
        for (offset, col) in cols.into_iter().enumerate() {
            let i = start + offset;
            let u = self.nodes[col].u;
            self.nodes.push(Node {
                l: start + (offset + 3) % 4,
                r: start + (offset + 1) % 4,
                u,
                d: col,
                col,
                cell,
                digit,
            });
            self.nodes[u].d = i;
            self.nodes[col].u = i;
            self.size[col] += 1;
        }
    }

    fn cover(&mut self, col: usize) {
        let head = self.nodes[col];
        self.nodes[head.l].r = head.r;
        self.nodes[head.r].l = head.l;
        let mut i = head.d;
        while i != col {
            let mut j = self.nodes[i].r;
            while j != i {
                let n = self.nodes[j];
                self.nodes[n.u].d = n.d;
                self.nodes[n.d].u = n.u;
                self.size[n.col] -= 1;
                j = n.r;
            }
            i = self.nodes[i].d;
        }
    }

    // Reverse both traversals to relink exactly the nodes removed by cover.
    fn uncover(&mut self, col: usize) {
        let head = self.nodes[col];
        let mut i = head.u;
        while i != col {
            let mut j = self.nodes[i].l;
            while j != i {
                let n = self.nodes[j];
                self.nodes[n.u].d = j;
                self.nodes[n.d].u = j;
                self.size[n.col] += 1;
                j = n.l;
            }
            i = self.nodes[i].u;
        }
        self.nodes[head.l].r = col;
        self.nodes[head.r].l = col;
    }

    fn visit(&mut self, path: &mut Grid) -> Result<(), Error> {
        self.remaining = self.remaining.checked_sub(1).ok_or(Error::SearchLimit)?;
        let mut col = self.nodes[0].r;
        if col == 0 {
            self.result = match self.result {
                Check::NoSolution => Check::Unique(*path),
                Check::Unique(first) => {
                    self.differences = (0..81).filter(|&i| first.0[i] != path.0[i]).collect();
                    Check::Multiple
                }
                Check::Multiple => Check::Multiple,
            };
            return Ok(());
        }
        let mut c = self.nodes[col].r;
        while c != 0 {
            if self.size[c] < self.size[col] {
                col = c;
            }
            c = self.nodes[c].r;
        }
        self.cover(col);
        let mut i = self.nodes[col].d;
        while i != col {
            let row = self.nodes[i];
            path.0[row.cell] = row.digit;
            let mut j = row.r;
            while j != i {
                self.cover(self.nodes[j].col);
                j = self.nodes[j].r;
            }
            self.visit(path)?;
            if self.result == Check::Multiple {
                return Ok(());
            }
            j = row.l;
            while j != i {
                self.uncover(self.nodes[j].col);
                j = self.nodes[j].l;
            }
            i = row.d;
        }
        self.uncover(col);
        Ok(())
    }
}
