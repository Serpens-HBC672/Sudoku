//! Repeatable single-thread latency sample. Includes the original-grid DLX
//! check and validated next board, excludes parsing, JNI and rendering.
use std::{hint::black_box, time::Instant};
use sudoku_core::{techniques, Board, Grid};

fn main() {
    const ROUNDS: usize = 100;
    let order: Vec<_> = techniques::keys().map(str::to_owned).collect();
    let boards: Vec<_> = include_str!("../../../fixtures/benchmark.txt")
        .split("\n#")
        .skip(1)
        .map(|case| {
            let grid: String = case
                .lines()
                .filter(|s| s.len() == 9 && s.bytes().all(|b| b.is_ascii_digit()))
                .take(9)
                .collect();
            Board::new(Grid::parse(&grid).expect("benchmark grid"))
        })
        .collect();
    assert_eq!(boards.len(), 57);
    for (mode, all) in [("first hint", false), ("list all", true)] {
        let run = |board| techniques::hint(black_box(board), &order, all).unwrap();
        for board in &boards {
            black_box(run(board));
        }
        let mut samples = Vec::with_capacity(ROUNDS * boards.len());
        for _ in 0..ROUNDS {
            for board in &boards {
                let start = Instant::now();
                black_box(run(board));
                samples.push(start.elapsed());
            }
        }
        samples.sort_unstable();
        let n = samples.len();
        println!(
            "{mode}, n={n}, p50={:?}, p95={:?}",
            samples[n.div_ceil(2) - 1],
            samples[(95 * n).div_ceil(100) - 1]
        );
    }
}
