//! Small, deterministic alpha-beta search for the mobile opponent.
use crate::{Board, Color, Move, Piece, movegen::for_each_legal};

const MATE: i32 = 30_000;
const VALUES: [i32; 6] = [100, 320, 335, 510, 935, 0];

pub(crate) fn repetition_key(board: &Board, moves: &[Move]) -> u64 {
    // An uncapturable en passant square does not change legal moves.
    if board.en_passant().is_some() && !moves.iter().any(|m| m.is_en_passant()) {
        let side = board.side_to_move();
        let rights = board.castling_rights();
        return board.hash()
            ^ crate::zobrist::state(side, rights, board.en_passant())
            ^ crate::zobrist::state(side, rights, None);
    }
    board.hash()
}

pub(crate) fn insufficient(board: &Board) -> bool {
    let both = |kind| board.pieces(Color::White, kind) | board.pieces(Color::Black, kind);
    if (both(Piece::Pawn) | both(Piece::Rook) | both(Piece::Queen)).0 != 0 {
        return false;
    }
    let bishops = both(Piece::Bishop);
    let knights = both(Piece::Knight);
    if (bishops | knights).count_bits() <= 1 {
        return true;
    }
    let dark = 0xaa55_aa55_aa55_aa55;
    knights.0 == 0 && (bishops.0 & dark == 0 || bishops.0 & !dark == 0)
}

fn evaluate(board: &Board) -> i32 {
    let mut score = 0;
    for side in [board.side_to_move(), board.side_to_move().opposite()] {
        let mut value = 0;
        for kind in Piece::ALL {
            let pieces = board.pieces(side, kind);
            if kind == Piece::Bishop && pieces.count_bits() >= 2 {
                value += 30;
            }
            for sq in pieces {
                let rank = if side == Color::White {
                    sq / 8
                } else {
                    7 - sq / 8
                } as i32;
                let file = (sq % 8) as i32;
                let central = 14 - (2 * file - 7).abs() - (2 * rank - 7).abs();
                value += VALUES[kind as usize]
                    + match kind {
                        Piece::Pawn => {
                            rank * 6
                                + central * 2
                                + if (3..=4).contains(&file) && rank >= 3 {
                                    15
                                } else {
                                    0
                                }
                        }
                        Piece::Knight => 5 * central,
                        Piece::Bishop => 3 * central,
                        Piece::Rook => {
                            if rank == 6 {
                                20
                            } else {
                                rank
                            }
                        }
                        Piece::Queen => central,
                        Piece::King if board.occupied().count_bits() < 10 => 4 * central,
                        Piece::King if rank == 0 && matches!(file, 2 | 6) => 38,
                        Piece::King => -3 * central,
                    };
            }
        }
        score = value - score;
    }
    -score
}

fn priority(board: &Board, m: Move) -> i32 {
    let mut score = m.promotion().map_or(0, |p| VALUES[p as usize]);
    if m.is_capture() {
        let us = board.side_to_move();
        let value = |side, sq| {
            Piece::ALL
                .into_iter()
                .find(|&p| board.pieces(side, p).contains(sq))
                .map_or(100, |p| VALUES[p as usize])
        };
        score += 10 * value(us.opposite(), m.to()) - value(us, m.from());
    }
    score
}

struct Budget {
    left: usize,
    visited: usize,
    deadline: Option<std::time::Instant>,
    stopped: bool,
    root_move: Option<Move>,
}
impl Budget {
    fn new(nodes: usize, millis: u64) -> Self {
        Self {
            left: nodes,
            visited: 0,
            deadline: (millis != 0)
                .then(|| std::time::Instant::now() + std::time::Duration::from_millis(millis)),
            stopped: false,
            root_move: None,
        }
    }
    fn enter(&mut self) -> bool {
        if self.left == 0
            || (self.visited.is_multiple_of(256)
                && self
                    .deadline
                    .is_some_and(|t| std::time::Instant::now() >= t))
        {
            self.stopped = true;
            return false;
        }
        self.left -= 1;
        self.visited += 1;
        true
    }
}

fn negamax(
    board: &Board,
    depth: i32,
    ply: i32,
    mut alpha: i32,
    beta: i32,
    history: &mut Vec<u64>,
    budget: &mut Budget,
) -> (i32, Option<Move>) {
    if !budget.enter() {
        return (0, None);
    }
    let check = board.in_check(board.side_to_move());
    let mut children = Vec::with_capacity(36);
    // Keep every legal reply to check. Extend captures and promotions at the horizon.
    let mut legal = false;
    let mut can_ep = false;
    for_each_legal(board, |m, next| {
        legal = true;
        can_ep |= m.is_en_passant();
        if depth > 0 || check || m.is_capture() || m.promotion().is_some() {
            children.push((
                if ply == 0 && budget.root_move == Some(m) {
                    100000
                } else {
                    priority(board, m)
                },
                m,
                next,
            ));
        }
    });
    if !legal {
        return (if check { ply - MATE } else { 0 }, None);
    }
    let key = if can_ep {
        board.hash()
    } else {
        repetition_key(board, &[])
    };
    if board.halfmove_clock() >= 100
        || insufficient(board)
        || history.iter().filter(|&&k| k == key).count() >= 2
    {
        return (0, None);
    }
    if depth <= -3 {
        return (evaluate(board), None);
    }
    let mut best = -MATE;
    let mut best_move = None;
    if depth <= 0 && !check {
        best = evaluate(board);
        if best >= beta {
            return (best, None);
        }
        alpha = alpha.max(best);
    }
    children.sort_unstable_by_key(|(score, _, _)| -score);
    history.push(key);
    for (_, m, next) in children {
        let score = -negamax(&next, depth - 1, ply + 1, -beta, -alpha, history, budget).0;
        if budget.stopped {
            break;
        }
        if score > best {
            best = score;
            best_move = Some(m);
            alpha = alpha.max(score);
            if alpha >= beta {
                break;
            }
        }
    }
    history.pop();
    (best, best_move)
}

/// Search one to four plies plus bounded tactical extensions.
pub fn best_move(board: &Board, depth: u8) -> Option<Move> {
    search(board, depth, &[])
}

pub(crate) fn search(board: &Board, depth: u8, previous: &[u64]) -> Option<Move> {
    negamax(
        board,
        i32::from(depth.clamp(1, 4)),
        0,
        -MATE,
        MATE,
        &mut previous.to_vec(),
        &mut Budget::new(usize::MAX, 0),
    )
    .1
}

/// Result of the last fully completed iteration. No partial score is used.
pub struct Analysis {
    pub best: Option<Move>,
    pub depth: u8,
    pub nodes: usize,
    pub score: Option<i32>,
}
/// Eight mobile skill presets. Lower levels use seeded variation rather than a fictitious Elo.
pub fn level(board: &Board, level: u8, previous: &[u64], seed: u64) -> Analysis {
    let moves = crate::generate_legal_moves(board);
    let mut result = Analysis {
        best: None,
        depth: 0,
        nodes: 0,
        score: None,
    };
    if moves.is_empty()
        || insufficient(board)
        || board.halfmove_clock() >= 100
        || previous
            .iter()
            .filter(|&&k| k == repetition_key(board, &moves))
            .count()
            >= 2
    {
        return result;
    }
    let level = level.clamp(1, 8);
    let mut rnd = seed ^ board.hash();
    let mut next = || {
        rnd = rnd
            .wrapping_mul(6364136223846793005)
            .wrapping_add(1442695040888963407);
        (rnd >> 32) as usize
    };
    if level == 1 {
        result.best = Some(moves[next() % moves.len()]);
        result.nodes = 1;
        return result;
    }
    if level <= 3 {
        let noise = if level == 2 { 520 } else { 125 };
        result.best = moves.iter().copied().max_by_key(|&m| {
            let child = board.make_move(m).expect("legal move");
            let bonus = if child.in_check(child.side_to_move())
                && crate::generate_legal_moves(&child).is_empty()
            {
                MATE
            } else {
                0
            };
            -evaluate(&child) + bonus + (next() % noise) as i32
        });
        result.nodes = moves.len();
        result.depth = 1;
        return result;
    }
    let (max_depth, cap, ms) = [
        (2, 4500, 140),
        (3, 22000, 350),
        (4, 110000, 800),
        (5, 380000, 1800),
        (7, 1400000, 3600),
    ][usize::from(level - 4)];
    let mut budget = Budget::new(cap, ms);
    result.best = Some(moves[0]);
    let mut history = previous.to_vec();
    for depth in 1..=max_depth {
        budget.root_move = result.best;
        let (score, m) = negamax(board, depth, 0, -MATE, MATE, &mut history, &mut budget);
        if budget.stopped {
            break;
        }
        result.best = m;
        result.depth = depth as u8;
        result.score = Some(score);
        if score.abs() > MATE - 100 {
            break;
        }
    }
    result.nodes = budget.visited;
    result
}

// Evaluate the engine choice and the game move with the same horizon and
// history. Never compare a completed search with a cut-off partial score.
pub(crate) struct Comparison {
    pub best: Move,
    pub before: i32,
    pub played: i32,
    pub response: Option<Move>,
    pub depth: i32,
}

pub(crate) fn compare(board: &Board, m: Move, previous: &[u64], limit: i32) -> Option<Comparison> {
    let child = board.make_move(m)?;
    let mut history = previous.to_vec();
    let key = repetition_key(board, &crate::generate_legal_moves(board));
    let mut search = Budget::new(if limit > 3 { 220000 } else { 35000 }, 0);
    let mut result = None;
    for depth in 1..=limit {
        let (before, best) = negamax(board, depth, 0, -MATE, MATE, &mut history, &mut search);
        if search.stopped {
            break;
        }
        history.push(key);
        let (reply, response) =
            negamax(&child, depth - 1, 1, -MATE, MATE, &mut history, &mut search);
        history.pop();
        if search.stopped {
            break;
        }
        search.root_move = best;
        result = Some(Comparison {
            best: best?,
            before,
            played: -reply,
            response,
            depth,
        });
    }
    result
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn levels_are_legal_reproducible_and_respect_draws() {
        let b = Board::startpos();
        let moves = crate::generate_legal_moves(&b);
        for skill in 1..=8 {
            let r = level(&b, skill, &[], 2);
            assert!(moves.contains(&r.best.unwrap()));
            assert!(r.nodes > 0 && r.nodes <= 1400000);
            assert!(level(&b, skill, &[b.hash(), b.hash()], 7).best.is_none());
        }
        assert_eq!(level(&b, 2, &[], 42).best, level(&b, 2, &[], 42).best);
        assert!((1..20).any(|s| level(&b, 1, &[], s).best != level(&b, 1, &[], 0).best));
    }
    #[test]
    fn cancelled_depth_does_not_corrupt_history() {
        let mut h = vec![42];
        let mut budget = Budget::new(12, 0);
        negamax(&Board::startpos(), 5, 0, -MATE, MATE, &mut h, &mut budget);
        assert!(budget.stopped);
        assert_eq!(budget.visited, 12);
        assert_eq!(h, [42]);
    }
    #[test]
    fn mate_in_one_and_no_move_after_mate() {
        let b = Board::from_fen("7k/8/5KQ1/8/8/8/8/8 w - - 0 1").unwrap();
        let m = best_move(&b, 2).unwrap();
        let next = b.make_move(m).unwrap();
        assert!(next.in_check(Color::Black));
        assert!(crate::generate_legal_moves(&next).is_empty());
        assert_eq!(best_move(&next, 2), None);
    }

    #[test]
    fn takes_a_free_queen() {
        let b = Board::from_fen("7k/8/8/2q5/8/8/2R5/6K1 w - - 0 1").unwrap();
        assert_eq!(best_move(&b, 2).unwrap().to_string(), "c2c5");
    }
}
