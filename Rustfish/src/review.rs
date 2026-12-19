//! Streaming game report. Centipawn scores always use the mover's point of view.
use crate::{Board, Color, Move, Piece, game::Game, search};
use std::io::{self, Write};

fn value(b: &Board, c: Color, sq: u8) -> i32 {
    Piece::ALL
        .into_iter()
        .find(|&p| b.pieces(c, p).contains(sq))
        .map(|p| [100, 320, 335, 510, 935, 0][p as usize])
        .unwrap_or(0)
}

// Heuristic only. Require a legal lower-value recapture of the offered piece,
// not just an attacked destination (a pinned defender may not move).
fn offers_material(b: &Board, m: Move, after: &Game) -> bool {
    let us = b.side_to_move();
    let offered = value(b, us, m.from());
    let gained = value(b, us.opposite(), m.to());
    offered >= 320
        && offered - gained >= 200
        && after.moves.iter().any(|r| {
            r.to() == m.to()
                && r.is_capture()
                && value(&after.board, us.opposite(), r.from()) + gained + 150 <= offered
        })
}
fn grade(c: &search::Comparison, played: Move, forced: bool, offer: bool) -> &'static str {
    let loss = (c.before - c.played).max(0);
    if forced {
        return "forced";
    }
    if c.before > 29900 && c.played > 29900 {
        return "best";
    }
    if c.before < -29900 && c.played < -29900 {
        return if loss == 0 { "best" } else { "good" };
    }
    match loss {
        201.. => "blunder",
        91.. => "mistake",
        41.. => "inaccuracy",
        0..=10 if c.depth >= 3 && offer && c.played >= 0 && played == c.best => "brilliant",
        0 if played == c.best => "best",
        _ => "good",
    }
}

pub(crate) fn write_report(args: &str, out: &mut impl Write) -> io::Result<()> {
    with_search(args, out, |game, m, depth| {
        Ok(search::compare(&game.board, m, &game.previous, depth))
    })
}

// External engines supply scores only. Legality, SAN, grading and the output
// format stay identical for the built-in engine and for all UCI engines.
pub(crate) fn with_search(
    args: &str,
    out: &mut impl Write,
    mut compare: impl FnMut(&Game, Move, i32) -> io::Result<Option<search::Comparison>>,
) -> io::Result<()> {
    let mut words = args.split_whitespace();
    let Some(depth @ 2..=4) = words.next().and_then(|v| v.parse::<i32>().ok()) else {
        return writeln!(out, "error|depth");
    };
    let mut game = Game::new(Board::startpos());
    for text in words {
        if !matches!(game.status(), "playing" | "check") {
            return writeln!(out, "error|finished");
        }
        let Some(m) = game.moves.iter().copied().find(|m| m.to_string() == text) else {
            return writeln!(out, "error|illegal");
        };
        let b = game.board;
        let forced = game.moves.len() == 1;
        let Some(c) = compare(&game, m, depth)? else {
            return writeln!(out, "error|budget");
        };
        let best = game.san(c.best);
        game.play(text).expect("validated legal move");
        let label = grade(&c, m, forced, offers_material(&b, m, &game));
        let reply = c.response.map(|r| game.san(r)).unwrap_or_default();
        writeln!(
            out,
            "ply|{}|{}|{}|{}|{}|{}|{}|{}|{}|{}",
            game.notation.len(),
            game.notation.last().unwrap(),
            label,
            c.before,
            c.played,
            c.best,
            best,
            reply,
            c.depth,
            game.board.to_fen()
        )?;
        out.flush()?;
    }
    writeln!(out, "done|{}", game.notation.len())
}

#[cfg(test)]
mod tests {
    use super::*;
    fn report(args: &str) -> String {
        let mut v = vec![];
        write_report(args, &mut v).unwrap();
        String::from_utf8(v).unwrap()
    }
    #[test]
    fn scholar_and_defence() {
        let r = report("3 e2e4 c7c5 f1c4 e7e5 d1f3 b7b5 f3f7");
        assert!(r.contains("ply|6|b5|blunder|"), "{r}");
        assert!(r.contains("ply|7|Qxf7#|best|29999|29999|"), "{r}");
        assert!(r.ends_with("done|7\n"));
        assert!(!report("3 e2e4 c7c5 f1c4 e7e5 d1f3 g8f6").contains("Nf6|blunder|"));
    }
    #[test]
    fn illegal_history_is_not_analyzed() {
        assert_eq!(report("3 e2e5"), "error|illegal\n");
        assert_eq!(report("8"), "error|depth\n");
        assert!(report("2 f2f3 e7e5 g2g4 d8h4 e2e4").ends_with("error|finished\n"));
    }
}
