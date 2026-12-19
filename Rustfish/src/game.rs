//! Presentation and history for UCI and the Android board.
use crate::{Board, Color, Move, Piece, generate_legal_moves, search};

#[derive(Clone)]
pub(crate) struct Game {
    pub board: Board,
    pub previous: Vec<u64>,
    pub moves: Vec<Move>,
    pub notation: Vec<String>,
}

fn symbol(piece: Piece) -> char {
    b"PNBRQK"[piece as usize] as char
}

fn square(sq: u8) -> String {
    format!("{}{}", (b'a' + sq % 8) as char, 1 + sq / 8)
}

impl Board {
    pub fn to_fen(&self) -> String {
        let mut placement = String::new();
        for rank in (0..8).rev() {
            if rank != 7 {
                placement.push('/');
            }
            let mut empty = 0;
            for file in 0..8 {
                let sq = rank * 8 + file;
                if !self.occupied().contains(sq) {
                    empty += 1;
                    continue;
                }
                if empty > 0 {
                    placement.push((b'0' + empty) as char);
                    empty = 0;
                }
                let white = self.occupancy(Color::White).contains(sq);
                let side = if white { Color::White } else { Color::Black };
                let kind = Piece::ALL
                    .into_iter()
                    .find(|&p| self.pieces(side, p).contains(sq))
                    .unwrap();
                placement.push(if white {
                    symbol(kind)
                } else {
                    symbol(kind).to_ascii_lowercase()
                });
            }
            if empty > 0 {
                placement.push((b'0' + empty) as char);
            }
        }
        let side = if self.side_to_move() == Color::White {
            'w'
        } else {
            'b'
        };
        let mut rights = String::new();
        for (i, c) in "KQkq".chars().enumerate() {
            if self.castling_rights() & (1 << i) != 0 {
                rights.push(c);
            }
        }
        if rights.is_empty() {
            rights.push('-');
        }
        let ep = self.en_passant().map_or_else(|| "-".to_owned(), square);
        format!(
            "{placement} {side} {rights} {ep} {} {}",
            self.halfmove_clock(),
            self.fullmove_number()
        )
    }
}

impl Game {
    pub fn new(board: Board) -> Self {
        Self {
            board,
            previous: Vec::new(),
            moves: generate_legal_moves(&board),
            notation: Vec::new(),
        }
    }

    pub(crate) fn san(&self, m: Move) -> String {
        if m.is_castle() {
            return if m.from() < m.to() { "O-O" } else { "O-O-O" }.to_owned();
        }
        let us = self.board.side_to_move();
        let kind = Piece::ALL
            .into_iter()
            .find(|&p| self.board.pieces(us, p).contains(m.from()))
            .unwrap();
        let mut result = String::new();
        let file = (b'a' + m.from() % 8) as char;
        if kind != Piece::Pawn {
            result.push(symbol(kind));
            let others = self.moves.iter().filter(|other| {
                other.to() == m.to()
                    && other.from() != m.from()
                    && self.board.pieces(us, kind).contains(other.from())
            });
            if others.clone().next().is_some() {
                let same_file = others.clone().any(|other| other.from() % 8 == m.from() % 8);
                let same_rank = others.clone().any(|other| other.from() / 8 == m.from() / 8);
                if !same_file || same_rank {
                    result.push(file);
                }
                if same_file {
                    result.push((b'1' + m.from() / 8) as char);
                }
            }
        } else if m.is_capture() {
            result.push(file);
        }
        if m.is_capture() {
            result.push('x');
        }
        result.push_str(&square(m.to()));
        if let Some(p) = m.promotion() {
            result.push('=');
            result.push(symbol(p));
        }
        result
    }

    pub fn play(&mut self, text: &str) -> Result<(), &'static str> {
        let m = self
            .moves
            .iter()
            .copied()
            .find(|m| m.to_string() == text)
            .ok_or("illegal move")?;
        let next = self.board.make_move(m).ok_or("illegal move")?;
        let mut name = self.san(m);
        self.previous
            .push(search::repetition_key(&self.board, &self.moves));
        self.board = next;
        self.moves = generate_legal_moves(&next);
        if next.in_check(next.side_to_move()) {
            name.push(if self.moves.is_empty() { '#' } else { '+' });
        }
        self.notation.push(name);
        Ok(())
    }

    pub fn status(&self) -> &'static str {
        let check = self.board.in_check(self.board.side_to_move());
        if self.moves.is_empty() {
            return if check { "mate" } else { "stalemate" };
        }
        if self.board.halfmove_clock() >= 100 {
            return "fifty";
        }
        if search::insufficient(&self.board) {
            return "material";
        }
        let key = search::repetition_key(&self.board, &self.moves);
        if self.previous.iter().filter(|&&k| k == key).count() >= 2 {
            return "repetition";
        }
        if check { "check" } else { "playing" }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn fen_and_notation() {
        let mut game = Game::new(Board::startpos());
        for text in ["f2f3", "e7e5", "g2g4", "d8h4"] {
            game.play(text).unwrap();
            assert_eq!(Board::from_fen(&game.board.to_fen()).unwrap(), game.board);
        }
        assert_eq!(game.notation.join(" "), "f3 e5 g4 Qh4#");
        assert_eq!(game.status(), "mate");
    }
    #[test]
    fn repetition_after_uncapturable_double_push() {
        let mut game = Game::new(Board::startpos());
        game.play("e2e4").unwrap();
        for _ in 0..2 {
            for m in ["g8f6", "g1f3", "f6g8", "f3g1"] {
                game.play(m).unwrap();
            }
        }
        assert_eq!(game.status(), "repetition");
    }
}
