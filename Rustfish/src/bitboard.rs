//! Bit 0 is a1. A step north adds 8, a step east adds 1.
use std::ops::{BitAnd, BitAndAssign, BitOr, BitOrAssign, BitXor, BitXorAssign, Not};

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct Bitboard(pub u64);

impl Bitboard {
    pub const EMPTY: Self = Self(0);

    pub const fn single(square: u8) -> Self {
        Self(1_u64 << square)
    }

    pub const fn contains(self, square: u8) -> bool {
        self.0 & Self::single(square).0 != 0
    }

    pub const fn count_bits(self) -> u32 {
        self.0.count_ones()
    }

    pub fn pop_lsb(&mut self) -> Option<u8> {
        if self.0 == 0 {
            return None;
        }
        let square = self.0.trailing_zeros() as u8;
        self.0 &= self.0 - 1;
        Some(square)
    }
}

impl Iterator for Bitboard {
    type Item = u8;

    fn next(&mut self) -> Option<u8> {
        self.pop_lsb()
    }
}

macro_rules! bit_op {
    ($trait:ident, $op:ident, $assign_trait:ident, $assign:ident) => {
        impl $trait for Bitboard {
            type Output = Self;

            fn $op(self, other: Self) -> Self {
                Self(self.0.$op(other.0))
            }
        }

        impl $assign_trait for Bitboard {
            fn $assign(&mut self, other: Self) {
                self.0.$assign(other.0);
            }
        }
    };
}

bit_op!(BitAnd, bitand, BitAndAssign, bitand_assign);
bit_op!(BitOr, bitor, BitOrAssign, bitor_assign);
bit_op!(BitXor, bitxor, BitXorAssign, bitxor_assign);

impl Not for Bitboard {
    type Output = Self;

    fn not(self) -> Self {
        Self(!self.0)
    }
}

type Offset = (i8, i8);
const DIRECTIONS: [Offset; 8] = [
    (0, 1),
    (1, 0),
    (0, -1),
    (-1, 0),
    (1, 1),
    (-1, 1),
    (1, -1),
    (-1, -1),
];

const fn step(square: usize, delta: Offset) -> Option<usize> {
    let file = (square % 8) as i8 + delta.0;
    let rank = (square / 8) as i8 + delta.1;
    if file >= 0 && file < 8 && rank >= 0 && rank < 8 {
        Some((rank * 8 + file) as usize)
    } else {
        None
    }
}

const fn leaps(offsets: &[Offset]) -> [Bitboard; 64] {
    let mut table = [Bitboard::EMPTY; 64];
    let mut sq = 0;
    while sq < 64 {
        let mut i = 0;
        while i < offsets.len() {
            if let Some(to) = step(sq, offsets[i]) {
                table[sq].0 |= 1 << to;
            }
            i += 1;
        }
        sq += 1;
    }
    table
}

pub static KNIGHT_ATTACKS: [Bitboard; 64] = leaps(&[
    (1, 2),
    (2, 1),
    (2, -1),
    (1, -2),
    (-1, -2),
    (-2, -1),
    (-2, 1),
    (-1, 2),
]);
pub static KING_ATTACKS: [Bitboard; 64] = leaps(&DIRECTIONS);
/// Indexed by color (white = 0, black = 1) and origin square.
pub static PAWN_ATTACKS: [[Bitboard; 64]; 2] =
    [leaps(&[(-1, 1), (1, 1)]), leaps(&[(-1, -1), (1, -1)])];

const fn rays() -> [[Bitboard; 64]; 8] {
    let mut table = [[Bitboard::EMPTY; 64]; 8];
    let mut dir = 0;
    while dir < 8 {
        let mut sq = 0;
        while sq < 64 {
            let mut cursor = sq;
            while let Some(to) = step(cursor, DIRECTIONS[dir]) {
                table[dir][sq].0 |= 1 << to;
                cursor = to;
            }
            sq += 1;
        }
        dir += 1;
    }
    table
}

static RAYS: [[Bitboard; 64]; 8] = rays();

#[inline]
fn ray(dir: usize, square: u8, occupied: Bitboard) -> Bitboard {
    let full = RAYS[dir][square as usize];
    let blockers = (full & occupied).0;
    if blockers == 0 {
        return full;
    }
    let first = if matches!(dir, 0 | 1 | 4 | 5) {
        blockers.trailing_zeros()
    } else {
        63 - blockers.leading_zeros()
    };
    // Only the squares strictly beyond the nearest blocker disappear.
    full ^ RAYS[dir][first as usize]
}

pub fn rook_attacks(square: u8, occupied: Bitboard) -> Bitboard {
    ray(0, square, occupied)
        | ray(1, square, occupied)
        | ray(2, square, occupied)
        | ray(3, square, occupied)
}

pub fn bishop_attacks(square: u8, occupied: Bitboard) -> Bitboard {
    ray(4, square, occupied)
        | ray(5, square, occupied)
        | ray(6, square, occupied)
        | ray(7, square, occupied)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn scan_and_edges() {
        let mut bb = Bitboard::single(63) | Bitboard::single(0);
        assert_eq!(bb.count_bits(), 2);
        assert_eq!(bb.pop_lsb(), Some(0));
        assert_eq!(bb.pop_lsb(), Some(63));
        assert_eq!(bb.pop_lsb(), None);
        assert_eq!(KING_ATTACKS[7].count_bits(), 3);
        assert_eq!(
            KNIGHT_ATTACKS[0],
            Bitboard::single(10) | Bitboard::single(17)
        );
        assert_eq!(PAWN_ATTACKS[0][7], Bitboard::single(14));
        assert_eq!(PAWN_ATTACKS[1][56], Bitboard::single(49));
    }

    #[test]
    fn rays_stop_at_first_blocker_in_both_directions() {
        let occupied = Bitboard::single(25) | Bitboard::single(29) | Bitboard::single(31);
        let attacks = rook_attacks(27, occupied);
        assert_eq!(attacks.count_bits(), 11);
        assert!(attacks.contains(25) && attacks.contains(29));
        assert!(!attacks.contains(24) && !attacks.contains(30));
        assert_eq!(
            bishop_attacks(0, Bitboard::single(18)).0,
            (1 << 9) | (1 << 18)
        );
    }
}
