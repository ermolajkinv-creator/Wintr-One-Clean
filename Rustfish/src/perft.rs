//! Count legal move sequences without search, caching or draw adjudication.
use crate::board::Board;
use crate::movegen::{Move, for_each_legal};

pub fn perft(board: &Board, depth: u8) -> u64 {
    if depth == 0 {
        return 1;
    }
    let mut nodes = 0;
    for_each_legal(board, |_, child| nodes += perft(&child, depth - 1));
    nodes
}

/// Counts by root move. At depth zero the root is the only node, with no moves.
pub fn divide(board: &Board, depth: u8) -> Vec<(Move, u64)> {
    let mut rows = Vec::new();
    if depth > 0 {
        for_each_legal(board, |m, child| rows.push((m, perft(&child, depth - 1))));
    }
    rows
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::{Color, Piece, generate_legal_moves};

    const KIWIPETE: &str = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1";
    const POSITION_3: &str = "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1";

    // Standard Perft Results, https://www.chessprogramming.org/Perft_Results
    fn check_counts(board: Board, expected: &[u64]) {
        assert_eq!(perft(&board, 0), 1);
        for (i, &count) in expected.iter().enumerate() {
            let depth = (i + 1) as u8;
            assert_eq!(perft(&board, depth), count, "depth {depth}");
        }
    }

    #[test]
    fn startpos_depths_1_to_5() {
        check_counts(Board::startpos(), &[20, 400, 8_902, 197_281, 4_865_609]);
    }

    #[test]
    fn kiwipete_depths_1_to_4() {
        check_counts(
            Board::from_fen(KIWIPETE).unwrap(),
            &[48, 2_039, 97_862, 4_085_603],
        );
    }

    #[test]
    fn position_3_depths_1_to_5() {
        check_counts(
            Board::from_fen(POSITION_3).unwrap(),
            &[14, 191, 2_812, 43_238, 674_624],
        );
    }

    #[test]
    fn promotion_and_check_evasion_reference_positions() {
        check_counts(
            Board::from_fen("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1")
                .unwrap(),
            &[6, 264, 9_467, 422_333],
        );
        check_counts(
            Board::from_fen("rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8").unwrap(),
            &[44, 1_486, 62_379, 2_103_487],
        );
    }

    #[test]
    fn en_passant_cannot_expose_the_king() {
        // Removing BOTH pawns opens the rook's rank. The third case instead
        // exposes the king on a file when the capturing pawn moves away.
        for (fen, text, counts) in [
            ("8/8/8/r4pPK/8/8/8/k7 w - f6 0 1", "g5f6", [4, 56, 259]),
            ("K7/8/8/8/R4Ppk/8/8/8 b - f3 0 1", "g4f3", [4, 56, 259]),
            ("k3r3/8/8/3pP3/8/8/8/4K3 w - d6 0 1", "e5d6", [6, 77, 530]),
        ] {
            let b = Board::from_fen(fen).unwrap();
            assert!(Move::from_uci(&b, text).is_none());
            check_counts(b, &counts);
        }
        let clear = Board::from_fen("8/8/8/5pPK/8/8/8/k7 w - f6 0 1").unwrap();
        check_counts(clear, &[5, 19, 99]);
        let ep = Move::from_uci(&clear, "g5f6").unwrap();
        assert!(ep.is_en_passant() && ep.is_capture());
        let pinned = Board::from_fen("8/8/8/r4pPK/8/8/8/k7 w - f6 0 1").unwrap();
        assert_eq!(pinned.make_move(ep), None);
    }

    #[test]
    fn en_passant_can_remove_a_checking_pawn() {
        let board = Board::from_fen("k7/8/8/3pP3/4K3/8/8/8 w - d6 0 1").unwrap();
        check_counts(board, &[8, 29, 217]);
        assert!(board.in_check(Color::White));
        let m = Move::from_uci(&board, "e5d6").unwrap();
        assert_eq!(
            board.make_move(m).unwrap(),
            Board::from_fen("k7/8/3P4/8/4K3/8/8/8 b - - 0 1").unwrap()
        );
    }

    #[test]
    fn castling_start_transit_destination_and_rook_path() {
        let both = Board::from_fen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1").unwrap();
        check_counts(both, &[26, 568, 13_744, 314_346]);
        let short = Move::from_uci(&both, "e1g1").unwrap();
        let long = Move::from_uci(&both, "e1c1").unwrap();
        assert!(short.is_castle() && long.is_castle());

        for (fen, kingside, queenside, counts) in [
            (
                "1k2r3/8/8/8/8/8/8/R3K2R w KQ - 0 1",
                false,
                false,
                [4, 60, 1_430],
            ),
            (
                "1k3r2/8/8/8/8/8/8/R3K2R w KQ - 0 1",
                false,
                true,
                [23, 316, 7_321],
            ),
            (
                "1k4r1/8/8/8/8/8/8/R3K2R w KQ - 0 1",
                false,
                true,
                [25, 346, 8_301],
            ),
            // A rook may cross an attacked b1, but not an occupied b1.
            (
                "1r2k3/8/8/8/8/8/8/R3K2R w KQ - 0 1",
                true,
                true,
                [26, 357, 9_198],
            ),
            (
                "4k3/8/8/8/8/8/8/RN2K2R w KQ - 0 1",
                true,
                false,
                [25, 111, 3_216],
            ),
            ("4k3/8/8/8/8/8/8/4K3 w KQ - 0 1", false, false, [5, 25, 170]),
        ] {
            let b = Board::from_fen(fen).unwrap();
            assert_eq!(b.make_move(short).is_some(), kingside, "{fen}");
            assert_eq!(b.make_move(long).is_some(), queenside, "{fen}");
            check_counts(b, &counts);
        }
    }

    #[test]
    fn all_eight_promotions_are_distinct() {
        let b = Board::from_fen("1r5k/P7/8/8/8/8/8/7K w - - 0 1").unwrap();
        check_counts(b, &[11, 108, 1_034]);
        assert!(Move::from_uci(&b, "a7a8").is_none());
        for (letter, kind) in [
            ('n', Piece::Knight),
            ('b', Piece::Bishop),
            ('r', Piece::Rook),
            ('q', Piece::Queen),
        ] {
            for target in ["a8", "b8"] {
                let text = format!("a7{target}{letter}");
                let m = Move::from_uci(&b, &text).unwrap();
                assert_eq!(m.to_string(), text);
                assert_eq!(m.is_capture(), target == "b8");
                assert_eq!(m.promotion(), Some(kind));
                let next = b.make_move(m).unwrap();
                assert!(next.pieces(Color::White, kind).contains(m.to()));
                assert_eq!(next.pieces(Color::White, Piece::Pawn).count_bits(), 0);
            }
        }
    }

    #[test]
    fn terminal_nodes_and_divide() {
        for fen in [
            "7k/6Q1/6K1/8/8/8/8/8 b - - 0 1",
            "7k/5Q2/6K1/8/8/8/8/8 b - - 0 1",
        ] {
            check_counts(Board::from_fen(fen).unwrap(), &[0, 0, 0]);
        }
        let board = Board::startpos();
        assert!(divide(&board, 0).is_empty());
        let rows = divide(&board, 3);
        assert_eq!(rows.len(), generate_legal_moves(&board).len());
        assert_eq!(rows.iter().map(|(_, n)| *n).sum::<u64>(), 8_902);
        assert!(rows.contains(&(Move::from_uci(&board, "e2e4").unwrap(), 600)));
    }
}
