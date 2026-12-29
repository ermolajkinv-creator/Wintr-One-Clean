use crate::bitboard::{
    Bitboard, KING_ATTACKS, KNIGHT_ATTACKS, PAWN_ATTACKS, bishop_attacks, rook_attacks,
};
use crate::board::{Board, Color, Piece, parse_square};
use std::fmt;

// The high nibble uses bit 2 for captures, bit 3 for promotion. With promotion
// set, the low two bits select N/B/R/Q. Codes 6 and 7 are unused.
const QUIET: u16 = 0;
const DOUBLE_PUSH: u16 = 1;
const KING_CASTLE: u16 = 2;
const QUEEN_CASTLE: u16 = 3;
const CAPTURE: u16 = 4;
const EN_PASSANT: u16 = 5;
const PROMOTION: u16 = 8;
const PROMOTIONS: [Piece; 4] = [Piece::Knight, Piece::Bishop, Piece::Rook, Piece::Queen];

/// Bits 0..6 hold the origin, 6..12 the destination, 12..16 the move kind.
#[derive(Clone, Copy, PartialEq, Eq, Debug, Hash)]
#[repr(transparent)]
pub struct Move(pub u16);

impl Move {
    fn new(from: u8, to: u8, flags: u16) -> Self {
        Self(u16::from(from) | (u16::from(to) << 6) | (flags << 12))
    }

    pub const fn from(self) -> u8 {
        (self.0 & 63) as u8
    }

    pub const fn to(self) -> u8 {
        ((self.0 >> 6) & 63) as u8
    }

    pub const fn flags(self) -> u16 {
        self.0 >> 12
    }

    pub const fn is_capture(self) -> bool {
        self.flags() & CAPTURE != 0
    }

    pub const fn is_en_passant(self) -> bool {
        self.flags() == EN_PASSANT
    }

    pub const fn is_castle(self) -> bool {
        matches!(self.flags(), KING_CASTLE | QUEEN_CASTLE)
    }

    pub const fn is_double_push(self) -> bool {
        self.flags() == DOUBLE_PUSH
    }

    pub const fn promotion(self) -> Option<Piece> {
        if self.flags() & PROMOTION != 0 {
            Some(PROMOTIONS[(self.flags() & 3) as usize])
        } else {
            None
        }
    }

    /// Resolve UCI coordinates against the legal moves to recover all flags.
    pub fn from_uci(board: &Board, text: &str) -> Option<Self> {
        let bytes = text.as_bytes();
        let from = parse_square(bytes.get(..2)?)?;
        let to = parse_square(bytes.get(2..4)?)?;
        let promotion = match &bytes[4..] {
            [] => None,
            [b'n'] => Some(Piece::Knight),
            [b'b'] => Some(Piece::Bishop),
            [b'r'] => Some(Piece::Rook),
            [b'q'] => Some(Piece::Queen),
            _ => return None,
        };
        generate_legal_moves(board)
            .into_iter()
            .find(|m| m.from() == from && m.to() == to && m.promotion() == promotion)
    }
}

impl fmt::Display for Move {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        for sq in [self.from(), self.to()] {
            write!(f, "{}{}", char::from(b'a' + sq % 8), 1 + sq / 8)?;
        }
        if self.promotion().is_some() {
            let suffix = b"nbrq"[(self.flags() & 3) as usize];
            write!(f, "{}", char::from(suffix))?;
        }
        Ok(())
    }
}

fn pawn_move(from: u8, to: u8, flags: u16, emit: &mut impl FnMut(Move)) {
    if to / 8 == 0 || to / 8 == 7 {
        for promo in 0..4 {
            emit(Move::new(from, to, flags | PROMOTION | promo));
        }
    } else {
        emit(Move::new(from, to, flags));
    }
}

fn pawn_candidates(board: &Board, from: u8, enemies: Bitboard, mut emit: impl FnMut(Move)) {
    let us = board.side_to_move();
    let (step, start_rank) = if us == Color::White { (8, 1) } else { (-8, 6) };
    // Pawns on the first or eighth rank cannot occur after parsing or promotion.
    let one = from
        .checked_add_signed(step)
        .expect("pawn has a forward rank");
    if !board.occupied().contains(one) {
        pawn_move(from, one, QUIET, &mut emit);
        if from / 8 == start_rank {
            let two = one.checked_add_signed(step).expect("pawn on starting rank");
            if !board.occupied().contains(two) {
                emit(Move::new(from, two, DOUBLE_PUSH));
            }
        }
    }
    let attacks = PAWN_ATTACKS[us as usize][from as usize];
    for to in attacks & enemies {
        pawn_move(from, to, CAPTURE, &mut emit);
    }
    if let Some(to) = board.en_passant()
        && attacks.contains(to)
    {
        emit(Move::new(from, to, EN_PASSANT));
    }
}

/// Generate for a single origin. Both the public raw-move validator and
/// the traversal below use the same movement rules.
pub(crate) fn candidates(board: &Board, kind: Piece, from: u8, mut emit: impl FnMut(Move)) {
    let us = board.side_to_move();
    let them = us.opposite();
    let enemy_king = board.pieces(them, Piece::King);
    let enemies = board.occupancy(them) & !enemy_king;
    let occupied = board.occupied();
    let targets = match kind {
        Piece::Pawn => return pawn_candidates(board, from, enemies, emit),
        Piece::Knight => KNIGHT_ATTACKS[from as usize],
        Piece::Bishop => bishop_attacks(from, occupied),
        Piece::Rook => rook_attacks(from, occupied),
        Piece::Queen => bishop_attacks(from, occupied) | rook_attacks(from, occupied),
        Piece::King => {
            if board.can_castle(true) {
                emit(Move::new(from, from + 2, KING_CASTLE));
            }
            if board.can_castle(false) {
                emit(Move::new(from, from - 2, QUEEN_CASTLE));
            }
            KING_ATTACKS[from as usize]
        }
    };
    for to in targets & !(board.occupancy(us) | enemy_king) {
        let flags = if enemies.contains(to) { CAPTURE } else { QUIET };
        emit(Move::new(from, to, flags));
    }
}

/// Visit each legal child once, without building a move list or replaying moves.
pub(crate) fn for_each_legal(board: &Board, mut visit: impl FnMut(Move, Board)) {
    for kind in Piece::ALL {
        for from in board.pieces(board.side_to_move(), kind) {
            candidates(board, kind, from, |m| {
                if let Some(next) = board.apply_candidate(m, kind) {
                    visit(m, next);
                }
            });
        }
    }
}

pub fn generate_legal_moves(board: &Board) -> Vec<Move> {
    let mut moves = Vec::with_capacity(40);
    for_each_legal(board, |m, _| moves.push(m));
    moves
}
