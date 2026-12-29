use crate::bitboard::{
    Bitboard, KING_ATTACKS, KNIGHT_ATTACKS, PAWN_ATTACKS, bishop_attacks, rook_attacks,
};
use crate::movegen::{self, Move};
use crate::zobrist;

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
#[repr(u8)]
pub enum Color {
    White,
    Black,
}

impl Color {
    pub const fn opposite(self) -> Self {
        match self {
            Self::White => Self::Black,
            Self::Black => Self::White,
        }
    }

    pub(crate) const fn back_rank_start(self) -> u8 {
        match self {
            Self::White => 0,
            Self::Black => 56,
        }
    }

    const fn castle_mask(self, kingside: bool) -> u8 {
        let side = if kingside { 1 } else { 2 };
        side << (2 * self as u8)
    }
}

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
#[repr(u8)]
pub enum Piece {
    Pawn,
    Knight,
    Bishop,
    Rook,
    Queen,
    King,
}

impl Piece {
    pub(crate) const ALL: [Piece; 6] = [
        Self::Pawn,
        Self::Knight,
        Self::Bishop,
        Self::Rook,
        Self::Queen,
        Self::King,
    ];

    fn from_fen(c: u8) -> Option<Self> {
        Some(match c.to_ascii_lowercase() {
            b'p' => Self::Pawn,
            b'n' => Self::Knight,
            b'b' => Self::Bishop,
            b'r' => Self::Rook,
            b'q' => Self::Queen,
            b'k' => Self::King,
            _ => return None,
        })
    }
}

/// A complete position. Only move application and FEN parsing can modify its
/// redundant occupancy masks and incremental position key.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Board {
    pieces: [[Bitboard; 6]; 2],
    occupancy: [Bitboard; 2],
    side_to_move: Color,
    castling_rights: u8,
    en_passant: Option<u8>,
    halfmove_clock: u32,
    fullmove_number: u32,
    hash: u64,
}

pub(crate) fn parse_square(text: &[u8]) -> Option<u8> {
    match *text {
        [file @ b'a'..=b'h', rank @ b'1'..=b'8'] => Some((rank - b'1') * 8 + file - b'a'),
        _ => None,
    }
}

impl Board {
    pub fn startpos() -> Self {
        Self::from_fen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
            .expect("valid initial position")
    }

    /// Parse all six standard FEN fields. A castling flag by itself is never
    /// sufficient to castle. The king and rook must also be on their home squares.
    pub fn from_fen(fen: &str) -> Result<Self, &'static str> {
        let mut fields = fen.split_whitespace();
        let placement = fields.next().ok_or("missing piece placement")?;
        let side_to_move = match fields.next() {
            Some("w") => Color::White,
            Some("b") => Color::Black,
            _ => return Err("invalid side to move"),
        };
        let rights = fields.next().ok_or("missing castling rights")?;
        let mut castling_rights = 0;
        if rights != "-" {
            for c in rights.bytes() {
                let bit = match c {
                    b'K' => 1,
                    b'Q' => 2,
                    b'k' => 4,
                    b'q' => 8,
                    _ => return Err("invalid castling rights"),
                };
                if castling_rights & bit != 0 {
                    return Err("duplicate castling right");
                }
                castling_rights |= bit;
            }
        }
        let en_passant = match fields.next() {
            Some("-") => None,
            Some(text) => {
                let sq = parse_square(text.as_bytes()).ok_or("invalid en passant square")?;
                let rank = if side_to_move == Color::White { 5 } else { 2 };
                if sq / 8 != rank {
                    return Err("wrong en passant rank");
                }
                Some(sq)
            }
            None => return Err("missing en passant field"),
        };
        let halfmove_clock = fields
            .next()
            .and_then(|v| v.parse().ok())
            .ok_or("invalid halfmove clock")?;
        let fullmove_number = fields
            .next()
            .and_then(|v| v.parse().ok())
            .filter(|&v| v > 0)
            .ok_or("invalid fullmove number")?;
        if fields.next().is_some() {
            return Err("too many FEN fields");
        }

        let mut board = Self {
            pieces: [[Bitboard::EMPTY; 6]; 2],
            occupancy: [Bitboard::EMPTY; 2],
            side_to_move,
            castling_rights,
            en_passant,
            halfmove_clock,
            fullmove_number,
            hash: zobrist::state(side_to_move, castling_rights, en_passant),
        };

        let mut rows = placement.split('/');
        for rank in (0..8).rev() {
            let row = rows.next().ok_or("too few ranks")?;
            let mut file = 0;
            let mut previous_digit = false;
            for c in row.bytes() {
                if file >= 8 {
                    return Err("rank too long");
                }
                if (b'1'..=b'8').contains(&c) {
                    if previous_digit {
                        return Err("adjacent empty counts");
                    }
                    file += c - b'0';
                    previous_digit = true;
                } else {
                    let piece = Piece::from_fen(c).ok_or("invalid piece")?;
                    if piece == Piece::Pawn && (rank == 0 || rank == 7) {
                        return Err("pawn on back rank");
                    }
                    let color = if c.is_ascii_uppercase() {
                        Color::White
                    } else {
                        Color::Black
                    };
                    board.toggle_piece(color, piece, rank * 8 + file);
                    file += 1;
                    previous_digit = false;
                }
            }
            if file != 8 {
                return Err("rank must span eight files");
            }
        }
        if rows.next().is_some() {
            return Err("too many ranks");
        }
        for color in [Color::White, Color::Black] {
            if board.pieces(color, Piece::King).count_bits() != 1 {
                return Err("expected one king per side");
            }
        }
        if let Some(sq) = en_passant
            && (board.occupied().contains(sq)
                || !board
                    .pieces(side_to_move.opposite(), Piece::Pawn)
                    .contains(sq ^ 8))
        {
            return Err("inconsistent en passant target");
        }
        Ok(board)
    }

    pub fn pieces(&self, color: Color, piece: Piece) -> Bitboard {
        self.pieces[color as usize][piece as usize]
    }

    pub fn occupancy(&self, color: Color) -> Bitboard {
        self.occupancy[color as usize]
    }

    pub fn occupied(&self) -> Bitboard {
        self.occupancy[0] | self.occupancy[1]
    }

    pub fn side_to_move(&self) -> Color {
        self.side_to_move
    }

    /// Bits 0 through 3 are K, Q, k, q respectively.
    pub fn castling_rights(&self) -> u8 {
        self.castling_rights
    }

    pub fn en_passant(&self) -> Option<u8> {
        self.en_passant
    }

    pub fn halfmove_clock(&self) -> u32 {
        self.halfmove_clock
    }

    pub fn fullmove_number(&self) -> u32 {
        self.fullmove_number
    }

    pub fn hash(&self) -> u64 {
        self.hash
    }

    fn piece_on(&self, side: Color, square: u8) -> Option<Piece> {
        Piece::ALL
            .into_iter()
            .find(|&kind| self.pieces(side, kind).contains(square))
    }

    pub fn is_square_attacked(&self, square: u8, by: Color) -> bool {
        self.attacked_with(square, by, self.occupied())
    }

    fn attacked_with(&self, square: u8, by: Color, occupied: Bitboard) -> bool {
        let i = square as usize;
        let has = |attacks: Bitboard, pieces: Bitboard| (attacks & pieces) != Bitboard::EMPTY;
        let queens = self.pieces(by, Piece::Queen);
        // Trace the reverse pawn direction from the target.
        has(
            PAWN_ATTACKS[by.opposite() as usize][i],
            self.pieces(by, Piece::Pawn),
        ) || has(KNIGHT_ATTACKS[i], self.pieces(by, Piece::Knight))
            || has(KING_ATTACKS[i], self.pieces(by, Piece::King))
            || has(
                bishop_attacks(square, occupied),
                self.pieces(by, Piece::Bishop) | queens,
            )
            || has(
                rook_attacks(square, occupied),
                self.pieces(by, Piece::Rook) | queens,
            )
    }

    pub fn in_check(&self, side: Color) -> bool {
        let king = self.pieces(side, Piece::King).0.trailing_zeros() as u8;
        self.is_square_attacked(king, side.opposite())
    }

    pub(crate) fn can_castle(&self, kingside: bool) -> bool {
        let us = self.side_to_move;
        let home = us.back_rank_start();
        let king = home + 4;
        let rook = home + if kingside { 7 } else { 0 };
        let transit = home + if kingside { 5 } else { 3 };
        let between = Bitboard((if kingside { 0x60 } else { 0x0e }) << home);
        self.castling_rights & us.castle_mask(kingside) != 0
            && self.pieces(us, Piece::King).contains(king)
            && self.pieces(us, Piece::Rook).contains(rook)
            && self.occupied() & between == Bitboard::EMPTY
            && !self.in_check(us)
            && !self.attacked_with(
                transit,
                us.opposite(),
                self.occupied() ^ Bitboard::single(king),
            )
        // The destination is checked on the final board, as for every other move.
    }

    fn toggle_piece(&mut self, color: Color, kind: Piece, square: u8) {
        let mask = Bitboard::single(square);
        self.pieces[color as usize][kind as usize] ^= mask;
        self.occupancy[color as usize] ^= mask;
        self.hash ^= zobrist::piece(color, kind, square);
    }

    fn clear_rook_right(&mut self, side: Color, square: u8) {
        let home = side.back_rank_start();
        if square == home {
            self.castling_rights &= !side.castle_mask(false);
        } else if square == home + 7 {
            self.castling_rights &= !side.castle_mask(true);
        }
    }

    /// Reject malformed or illegal moves, including incorrect special-move flags.
    pub fn make_move(&self, m: Move) -> Option<Board> {
        let kind = self.piece_on(self.side_to_move, m.from())?;
        let mut valid = false;
        movegen::candidates(self, kind, m.from(), |candidate| valid |= candidate == m);
        if !valid {
            return None;
        }
        self.apply_candidate(m, kind)
    }

    /// Move generation has already checked geometry, ownership and flags.
    pub(crate) fn apply_candidate(&self, m: Move, kind: Piece) -> Option<Board> {
        let mut next = *self;
        let us = self.side_to_move;
        let them = us.opposite();
        let (from, to) = (m.from(), m.to());

        next.hash ^= zobrist::state(us, self.castling_rights, self.en_passant);
        next.toggle_piece(us, kind, from);
        if m.is_capture() {
            // The en passant victim is one rank behind the empty target.
            let victim_sq = if m.is_en_passant() { to ^ 8 } else { to };
            let victim = self.piece_on(them, victim_sq)?;
            next.toggle_piece(them, victim, victim_sq);
            if victim == Piece::Rook {
                next.clear_rook_right(them, victim_sq);
            }
        }
        next.toggle_piece(us, m.promotion().unwrap_or(kind), to);

        if m.is_castle() {
            let (rook_from, rook_to) = if to > from {
                (from + 3, from + 1)
            } else {
                (from - 4, from - 1)
            };
            next.toggle_piece(us, Piece::Rook, rook_from);
            next.toggle_piece(us, Piece::Rook, rook_to);
        }
        if next.in_check(us) {
            return None;
        }
        match kind {
            Piece::King => next.castling_rights &= !(us.castle_mask(true) | us.castle_mask(false)),
            Piece::Rook => next.clear_rook_right(us, from),
            _ => {}
        }

        next.en_passant = m.is_double_push().then_some((from + to) / 2);
        next.halfmove_clock = if kind == Piece::Pawn || m.is_capture() {
            0
        } else {
            self.halfmove_clock.saturating_add(1)
        };
        if us == Color::Black {
            next.fullmove_number = self.fullmove_number.saturating_add(1);
        }
        next.side_to_move = them;
        next.hash ^= zobrist::state(them, next.castling_rights, next.en_passant);
        Some(next)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::movegen::{for_each_legal, generate_legal_moves};

    fn play(b: Board, text: &str) -> Board {
        let m = Move::from_uci(&b, text).unwrap();
        b.make_move(m).unwrap()
    }

    fn verify_tree(board: Board, depth: u8) {
        let mut key = zobrist::state(board.side_to_move, board.castling_rights, board.en_passant);
        let mut occupied = Bitboard::EMPTY;
        for side in [Color::White, Color::Black] {
            let mut mask = Bitboard::EMPTY;
            for kind in Piece::ALL {
                let pieces = board.pieces(side, kind);
                assert_eq!(pieces & occupied, Bitboard::EMPTY);
                occupied |= pieces;
                mask |= pieces;
                for sq in pieces {
                    key ^= zobrist::piece(side, kind, sq);
                }
            }
            assert_eq!(board.occupancy(side), mask);
        }
        assert_eq!(board.hash(), key);
        if depth > 0 {
            for_each_legal(&board, |m, next| {
                assert_eq!(board.make_move(m), Some(next));
                assert!(!next.in_check(board.side_to_move()));
                verify_tree(next, depth - 1);
            });
        }
    }

    #[test]
    fn incremental_hash_and_occupancy_match_reconstruction() {
        verify_tree(Board::startpos(), 3);
        // Includes both kinds of castling, rook captures, en passant and promotion.
        for fen in [
            "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1",
            "4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1",
            "1r5k/P7/8/8/8/8/8/7K w - - 0 1",
        ] {
            verify_tree(Board::from_fen(fen).unwrap(), 3);
        }
    }

    #[test]
    fn castling_and_rook_captures_clear_the_rights() {
        let initial = Board::from_fen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 6 10").unwrap();
        let short = play(initial, "e1g1");
        assert_eq!(
            short,
            Board::from_fen("r3k2r/8/8/8/8/8/8/R4RK1 b kq - 7 10").unwrap()
        );
        assert_eq!(
            play(short, "e8c8"),
            Board::from_fen("2kr3r/8/8/8/8/8/8/R4RK1 w - - 8 11").unwrap()
        );
        assert_eq!(
            play(initial, "a1a8"),
            Board::from_fen("R3k2r/8/8/8/8/8/8/4K2R b Kk - 0 10").unwrap()
        );
        assert_eq!(initial.castling_rights(), 15);
    }

    #[test]
    fn copy_make_clocks_ep_and_transpositions() {
        let start = Board::startpos();
        let e4 = play(start, "e2e4");
        assert_eq!(e4.en_passant(), Some(20));
        let nf6 = play(e4, "g8f6");
        assert_eq!(nf6.en_passant(), None);
        assert_eq!((nf6.halfmove_clock(), nf6.fullmove_number()), (1, 2));
        let round_trip = ["g1f3", "g8f6", "f3g1", "f6g8"]
            .into_iter()
            .fold(start, play);
        assert_eq!(round_trip.hash(), start.hash());
        assert_eq!(
            (round_trip.halfmove_clock(), round_trip.fullmove_number()),
            (4, 3)
        );
        assert_eq!(start, Board::startpos());
        let d5 = play(e4, "d7d5");
        assert_eq!(d5.en_passant(), Some(43));
        assert_eq!(play(d5, "e4d5").halfmove_clock(), 0);
    }

    #[test]
    fn reject_malformed_moves_including_wrong_flags() {
        let b = Board::startpos();
        assert_eq!(std::mem::size_of::<Move>(), 2);
        // Check the entire public 16-bit input space at the initial position.
        let accepted: Vec<_> = (0..=u16::MAX)
            .map(Move)
            .filter(|&m| b.make_move(m).is_some())
            .collect();
        let legal = generate_legal_moves(&b);
        assert_eq!(accepted.len(), legal.len());
        assert!(legal.iter().all(|m| accepted.contains(m)));
        for text in ["", "e2", "e2e9", "e2e4q", "éé", "e1g1", "b1b1", "e7e5"] {
            assert!(Move::from_uci(&b, text).is_none());
        }
    }

    #[test]
    fn reject_bad_fen_without_panicking() {
        for fen in [
            "",
            "8/8/8/8/8/8/8/8 w - - 0 1",
            "4k3/8/8/8/8/8/8/4KK2 w - - 0 1",
            "4k3/8/8/8/8/8/8/4K4 w - - 0 1",
            "4k3/8/8/8/8/8/8/4K3 x - - 0 1",
            "4k3/8/8/8/8/8/8/4K3 w KK - 0 1",
            "4k3/8/8/8/8/8/8/4K3 b - e6 0 1",
            "4k3/8/8/8/8/8/8/4K3 w - e6 0 1",
            "4k3/8/8/8/8/8/8/4K3 w - - 0 0",
            "4k3/8/8/8/8/8/8/4K3 w - - -1 1",
            "4k3/8/8/8/8/8/8/4K3 w - - 0 1 extra",
        ] {
            assert!(Board::from_fen(fen).is_err(), "{fen}");
        }
    }
}
