#![forbid(unsafe_code)]

//! Standard chess move generation. Squares run from a1 = 0 to h8 = 63.
pub mod bitboard;
pub mod board;
mod game;
mod review;
pub mod movegen;
pub mod perft;
pub mod search;
pub mod uci;
pub mod partner;
mod zobrist;

pub use bitboard::Bitboard;
pub use board::{Board, Color, Piece};
pub use movegen::{Move, generate_legal_moves};
pub use perft::{divide, perft};
