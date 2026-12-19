//! One synchronous, stateless call. No native handle, borrowed pointer or JVM
//! reference survives the call. Android schedules this on a background dispatcher.
use jni::{
    objects::{JObject, JString},
    sys::jstring,
    JNIEnv,
};
use serde::Deserialize;
use serde_json::{json, Value};
use sudoku_core::{generate, techniques, Board, Check, Difficulty, Error, Grid};

#[derive(Deserialize)]
struct Position {
    givens: String,
    grid: String,
    excluded: Vec<u16>,
    #[serde(default)]
    manual: Vec<u16>,
}
impl Position {
    fn board(&self) -> Result<Board, Error> {
        Board::restore(
            Grid::parse(&self.givens)?,
            Grid::parse(&self.grid)?,
            &self.excluded,
        )?
        .with_manual(&self.manual)
    }
}

#[derive(Deserialize)]
#[serde(tag = "op", rename_all = "camelCase")]
enum Command {
    Catalog,
    Custom {
        clues: usize,
        seed: u64,
    },
    Assess {
        grid: String,
    },
    Generate {
        level: Difficulty,
        seed: u64,
    },
    Load {
        grid: String,
        draft: bool,
    },
    Restore {
        position: Position,
    },
    Enter {
        position: Position,
        cell: usize,
        digit: u8,
    },
    Candidate {
        position: Position,
        cell: usize,
        digit: u8,
        remove: bool,
    },
    Check {
        grid: String,
    },
    Hint {
        position: Position,
        order: Vec<String>,
        all: bool,
    },
}

fn execute(command: Command) -> Result<Value, Error> {
    let board = match command {
        Command::Catalog => {
            return Ok(
                json!({"keys":techniques::keys().collect::<Vec<_>>(),"advanced":techniques::advanced_order()}),
            )
        }
        Command::Custom { clues, seed } => Board::new(sudoku_core::custom(clues, seed)?),
        Command::Assess { grid } => {
            return match techniques::evaluate(Grid::parse(&grid)?)? {
                techniques::Evaluation::Rated(report) => Ok(json!({"assessment":report})),
                techniques::Evaluation::Multiple(differences) => {
                    Ok(json!({"error":"multiple","differences":differences}))
                }
            };
        }
        Command::Generate { level, seed } => Board::new(generate(level, seed)?),
        Command::Load { grid, draft } => {
            let grid = Grid::parse(&grid)?;
            if draft {
                Board::restore(Grid::EMPTY, grid, &[0; 81])?
            } else {
                Board::new(grid)
            }
        }
        Command::Restore { position } => position.board()?,
        Command::Enter {
            position,
            cell,
            digit,
        } => position.board()?.enter(cell, digit)?,
        Command::Candidate {
            position,
            cell,
            digit,
            remove,
        } => position.board()?.candidate(cell, digit, remove)?,
        Command::Check { grid } => {
            let (result, diffs) = sudoku_core::inspect(&Grid::parse(&grid)?)?;
            return match result {
                Check::NoSolution => Err(Error::NoSolution),
                Check::Multiple => Ok(json!({"error":"multiple","differences":diffs})),
                Check::Unique(solution) => Ok(json!({"solution":solution.encode()})),
            };
        }
        Command::Hint {
            position,
            order,
            all,
        } => {
            let suggestions = techniques::hint(&position.board()?, &order, all)?
                .into_iter()
                .map(|(finding, next)| json!({"finding":finding,"after":next.snapshot()}))
                .collect::<Vec<_>>();
            return Ok(json!({"suggestions":suggestions}));
        }
    };
    Ok(json!({"board":board.snapshot()}))
}

fn dispatch(input: &str) -> String {
    let Ok(command) = serde_json::from_str(input) else {
        return r#"{"error":"badRequest"}"#.into();
    };
    execute(command)
        .unwrap_or_else(|error| json!({"error":error}))
        .to_string()
}

#[no_mangle]
pub extern "system" fn Java_io_github_serpenshbc672_engine_NativeBridge_exchange(
    mut env: JNIEnv,
    _receiver: JObject,
    request: JString,
) -> jstring {
    let Ok(input) = env.get_string(&request) else {
        return std::ptr::null_mut();
    };
    let input: String = input.into();
    let reply = std::panic::catch_unwind(|| dispatch(&input))
        .unwrap_or_else(|_| r#"{"error":"internal"}"#.into());
    env.new_string(reply)
        .map(JString::into_raw)
        .unwrap_or(std::ptr::null_mut())
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn rejects_bad_requests() {
        for request in [
            "",
            "null",
            r#"{"op":"invalid"}"#,
            r#"{"op":"generate","level":"expert","seed":0}"#,
        ] {
            assert_eq!(dispatch(request), r#"{"error":"badRequest"}"#);
        }
    }
}
