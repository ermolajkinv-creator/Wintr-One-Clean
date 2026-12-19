//! Reproducible, non-cryptographic keys for chess positions.
use crate::board::{Color, Piece};

const SIDE: usize = 12 * 64;
const CASTLING: usize = SIDE + 1;
const EP: usize = CASTLING + 16;
const N: usize = EP + 8;

const fn keys() -> [u64; N] {
    // SplitMix64 with a fixed seed so keys also agree across architectures.
    let mut state = 0x5255_5354_4649_5348_u64;
    let mut keys = [0; N];
    let mut i = 0;
    while i < N {
        state = state.wrapping_add(0x9e37_79b9_7f4a_7c15);
        let mut z = state;
        z = (z ^ (z >> 30)).wrapping_mul(0xbf58_476d_1ce4_e5b9);
        z = (z ^ (z >> 27)).wrapping_mul(0x94d0_49bb_1331_11eb);
        keys[i] = z ^ (z >> 31);
        i += 1;
    }
    keys
}

static KEYS: [u64; N] = keys();

pub fn piece(color: Color, kind: Piece, square: u8) -> u64 {
    KEYS[(color as usize * 6 + kind as usize) * 64 + square as usize]
}

/// Include the FEN en passant file even if no capture is possible. Omit clocks.
pub fn state(side: Color, rights: u8, ep: Option<u8>) -> u64 {
    let turn = if side == Color::Black { KEYS[SIDE] } else { 0 };
    turn ^ KEYS[CASTLING + rights as usize] ^ ep.map_or(0, |sq| KEYS[EP + (sq % 8) as usize])
}
