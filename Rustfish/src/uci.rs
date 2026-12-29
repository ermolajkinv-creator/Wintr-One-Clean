use std::io::{self, BufRead, Write};

use crate::{Board, divide, game::Game, search};

/// Commit a position only if the entire command, including the move list, is valid.
fn position(args: &str) -> Result<Game, &'static str> {
    let mut words = args.split_whitespace();
    let board = match words.next() {
        Some("startpos") => Board::startpos(),
        Some("fen") => {
            let fields: Vec<_> = words.by_ref().take(6).collect();
            Board::from_fen(&fields.join(" "))?
        }
        _ => return Err("expected startpos or fen"),
    };
    let mut game = Game::new(board);
    match words.next() {
        None => return Ok(game),
        Some("moves") => {}
        _ => return Err("expected moves"),
    }
    for text in words {
        game.play(text)?;
    }
    Ok(game)
}

fn go(game: &Game, args: &str, skill: Option<u8>, out: &mut impl Write) -> io::Result<()> {
    if args.is_empty() && skill.is_some() || args.starts_with("level ") {
        let n = if args.is_empty() {
            skill
        } else {
            args[6..].trim().parse().ok()
        };
        let Some(n @ 1..=8) = n else {
            return writeln!(out, "info string Skill Level must be 1..8");
        };
        let seed = std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap_or_default()
            .as_nanos() as u64;
        let r = search::level(&game.board, n, &game.previous, seed);
        if let Some(score) = r.score {
            let info = if score.abs() > 29900 {
                format!("mate {}", score.signum() * ((30001 - score.abs()) / 2))
            } else {
                format!("cp {score}")
            };
            writeln!(
                out,
                "info depth {} nodes {} score {}",
                r.depth, r.nodes, info
            )?;
        } else {
            writeln!(out, "info depth {} nodes {}", r.depth, r.nodes)?;
        }
        return writeln!(
            out,
            "bestmove {}",
            r.best.map_or_else(|| "0000".to_string(), |m| m.to_string())
        );
    }
    let mut args = args.split_whitespace();
    let board = &game.board;
    match args.next() {
        Some("perft") => {}
        Some("depth") | None => {
            let depth = match args.next().unwrap_or("3").parse::<u8>() {
                Ok(n @ 1..=4) => n,
                _ => return writeln!(out, "info string depth must be 1..4"),
            };
            let best = search::search(board, depth, &game.previous)
                .map_or_else(|| "0000".to_owned(), |m| m.to_string());
            return writeln!(out, "bestmove {best}");
        }
        _ => return writeln!(out, "info string use go depth or go perft"),
    }
    let Some(depth) = args
        .next()
        .and_then(|d| d.parse::<u8>().ok())
        .filter(|_| args.next().is_none())
    else {
        return writeln!(out, "info string expected go perft <depth>");
    };
    let mut nodes = u64::from(depth == 0);
    for (m, count) in divide(board, depth) {
        writeln!(out, "{m}: {count}")?;
        nodes += count;
    }
    writeln!(out, "Nodes searched: {nodes}")
}

pub fn run(input: impl BufRead, mut out: impl Write) -> io::Result<()> {
    let mut game = Game::new(Board::startpos());
    let mut skill = Some(5);
    for line in input.lines() {
        let line = line?;
        let text = line.trim();
        let (command, args) = text.split_once(char::is_whitespace).unwrap_or((text, ""));
        match command {
            "uci" => {
                writeln!(out, "id name rustfish {}", env!("CARGO_PKG_VERSION"))?;
                writeln!(out, "id author Rustfish contributors")?;
                writeln!(
                    out,
                    "option name Skill Level type spin default 5 min 1 max 8"
                )?;
                writeln!(out, "uciok")?;
            }
            "isready" => writeln!(out, "readyok")?,
            "ucinewgame" => game = Game::new(Board::startpos()),
            "position" => match position(args) {
                Ok(new) => game = new,
                Err(err) => writeln!(out, "info string invalid position: {err}")?,
            },
            "setoption" => {
                if let Some(n @ 1..=8) = args
                    .strip_prefix("name Skill Level value ")
                    .and_then(|v| v.parse().ok())
                {
                    skill = Some(n)
                } else {
                    writeln!(
                        out,
                        "info string expected setoption name Skill Level value 1..8"
                    )?;
                }
            }
            "review" => crate::review::write_report(args, &mut out)?,
            "go" => go(&game, args, skill, &mut out)?,
            "d" => writeln!(out, "Fen: {}", game.board.to_fen())?,
            "snapshot" => {
                let moves = game
                    .moves
                    .iter()
                    .map(ToString::to_string)
                    .collect::<Vec<_>>()
                    .join(" ");
                writeln!(
                    out,
                    "state|{}|{}|{}|{}",
                    game.board.to_fen(),
                    game.status(),
                    moves,
                    game.notation.join(" ")
                )?;
            }
            "quit" => break,
            _ => continue,
        }
        out.flush()?;
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn session(input: &str) -> String {
        let mut out = Vec::new();
        run(input.as_bytes(), &mut out).unwrap();
        String::from_utf8(out).unwrap()
    }

    #[test]
    fn skill_option_and_overrides() {
        let out = session("uci\nsetoption name Skill Level value 1\ngo\ngo level 9\ngo level 2\n");
        assert!(out.contains("Skill Level type spin"));
        assert!(out.contains("info depth 0 nodes 1"));
        assert!(out.contains("must be 1..8"));
        assert_eq!(out.matches("bestmove ").count(), 2);
    }
    #[test]
    fn handshake_position_newgame_and_quit() {
        let out = session(
            "uci\r\nisready\nposition startpos moves e2e4 e7e5\ngo perft 1\nucinewgame\ngo perft 2\nquit\nisready\n",
        );
        assert!(out.starts_with("id name rustfish "));
        assert!(out.contains("uciok\nreadyok\n"));
        assert!(out.contains("Nodes searched: 29\n"));
        assert!(out.ends_with("Nodes searched: 400\n"));
    }

    #[test]
    fn fen_with_moves_and_depth_zero() {
        let command = "fen 8/8/8/5pPK/8/8/8/k7 w - f6 0 1 moves g5f6";
        assert_eq!(
            position(command).unwrap().board,
            Board::from_fen("8/8/5P2/7K/8/8/8/k7 b - - 0 1").unwrap()
        );
        let out = session(&format!("position {command}\ngo perft 0\ngo perft 1\n"));
        assert!(out.starts_with("Nodes searched: 1\n"));
        assert!(out.ends_with("Nodes searched: 3\n"));
    }

    #[test]
    fn invalid_command_keeps_previous_position() {
        let out = session(
            "position startpos moves e2e4\nposition startpos moves e2e3 e2e5\nposition fen bad\ngo perft -1\ngo perft 2\nisready\n",
        );
        assert_eq!(out.matches("info string invalid position").count(), 2);
        assert!(out.contains("info string expected go perft"));
        assert!(out.ends_with("Nodes searched: 600\nreadyok\n"));
    }
}
