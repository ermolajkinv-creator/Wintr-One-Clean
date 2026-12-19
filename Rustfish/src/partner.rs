//! One private UCI session per game request. Never accept executable paths from
//! the UI or execute engine output. Torch is a user-provided LAN service.
use crate::{Board, Move, game::Game, review, search::Comparison};
use std::{
    io::{self, BufRead, BufReader, Read, Write},
    net::{SocketAddr, SocketAddrV4, TcpStream},
    process::{Child, Command, Stdio},
    sync::mpsc::{self, Receiver},
    thread,
    time::{Duration, Instant},
};

fn bad() -> io::Error {
    io::Error::new(io::ErrorKind::InvalidData, "invalid engine response")
}

fn address(text: &str) -> io::Result<SocketAddr> {
    let addr: SocketAddrV4 = text.parse().map_err(|_| bad())?;
    if addr.port() < 1024 || !(addr.ip().is_loopback() || addr.ip().is_private()) {
        return Err(bad());
    }
    Ok(addr.into())
}

struct Session {
    leela: bool,
    child: Option<Child>,
    input: Box<dyn Write>,
    output: Receiver<String>,
}
impl Drop for Session {
    fn drop(&mut self) {
        let _ = writeln!(self.input, "quit");
        if let Some(child) = self.child.as_mut() {
            let _ = child.kill();
            let _ = child.wait();
        }
    }
}

struct Evaluation {
    best: Move,
    cp: i32,
    depth: i32,
}
fn score(line: &str) -> Option<(i32, i32, &str)> {
    let tail = line.strip_prefix("info ")?;
    if tail.starts_with("string ") {
        return None;
    }
    let parts: Vec<_> = tail.split_ascii_whitespace().collect();
    let field = |key| parts.iter().position(|&s| s == key).map(|p| p + 1);
    if let Some(i) = field("multipv")
        && *parts.get(i)? != "1"
    {
        return None;
    }
    if parts.contains(&"upperbound") || parts.contains(&"lowerbound") {
        return None;
    }
    let depth = parts
        .get(field("depth")?)?
        .parse::<i32>()
        .ok()?
        .clamp(0, 255);
    let at = field("score")?;
    let n = parts.get(at + 1)?.parse::<i32>().ok()?;
    let cp = match *parts.get(at)? {
        "cp" => n.clamp(-29000, 29000),
        "mate" if (1..=49).contains(&n) => 30001 - 2 * n,
        "mate" if (-49..=-1).contains(&n) => -30000 - 2 * n,
        "mate" if n != 0 => n.signum() * 29000,
        _ => return None,
    };
    Some((depth, cp, parts.get(field("pv")?)?))
}

// Lc0 uses MCTS. Bound both the work and time spent on each position,
// including the two review settings (6 and 9 in the depth-based engines).
fn search_command(leela: bool, depth: i32) -> String {
    if !leela {
        return format!("go depth {depth}");
    }
    let (nodes, millis) = match depth {
        1 => (4, 500),
        2 => (6, 650),
        3 => (10, 800),
        4 => (16, 950),
        5 => (24, 1100),
        6 => (32, 1200),
        7 => (48, 1500),
        9 => (96, 2200),
        _ => (192, 4000),
    };
    format!("go nodes {nodes} movetime {millis}")
}

impl Session {
    fn open(name: &str, host: &str) -> io::Result<Self> {
        let (child, input, output): (Option<Child>, Box<dyn Write>, Box<dyn Read + Send>) =
            match name {
                "stockfish" | "plentychess" | "reckless" | "berserk" | "obsidian"
                | "viridithas" | "cinder" | "lc0" | "koivisto" | "ethereal" | "weiss"
                | "smallbrain" => {
                    let exe = std::env::current_exe()?.with_file_name(format!("lib{name}.so"));
                    let mut p = Command::new(exe)
                        .stdin(Stdio::piped())
                        .stdout(Stdio::piped())
                        .stderr(Stdio::null())
                        .spawn()?;
                    let input = p.stdin.take().ok_or_else(bad)?;
                    let output = p.stdout.take().ok_or_else(bad)?;
                    (Some(p), Box::new(input), Box::new(output))
                }
                "torch" => {
                    let stream =
                        TcpStream::connect_timeout(&address(host)?, Duration::from_secs(4))?;
                    stream.set_write_timeout(Some(Duration::from_secs(3)))?;
                    stream.set_nodelay(true)?;
                    (None, Box::new(stream.try_clone()?), Box::new(stream))
                }
                _ => return Err(bad()),
            };
        let (tx, rx) = mpsc::sync_channel(32);
        let mut session = Self {
            child,
            input,
            leela: name == "lc0",
            output: rx,
        };
        thread::Builder::new()
            .name("uci-reader".into())
            .spawn(move || {
                let mut reader = BufReader::new(output);
                loop {
                    let mut line = String::new();
                    // Bound memory even if a LAN bridge never terminates its line.
                    if reader.by_ref().take(16384).read_line(&mut line).is_err()
                        || !line.ends_with('\n')
                        || tx.send(line).is_err()
                    {
                        break;
                    }
                }
            })?;
        let deadline = Instant::now() + Duration::from_secs(12);
        writeln!(session.input, "uci")?;
        let mut identified = false;
        loop {
            let msg = session.next(deadline)?;
            if let Some(id) = msg.trim().strip_prefix("id name ") {
                identified = id
                    .split_whitespace()
                    .next()
                    .is_some_and(|s| s.eq_ignore_ascii_case(name));
            }
            if msg.trim() == "uciok" {
                break;
            }
        }
        if !identified {
            return Err(bad());
        }
        // BLAS on a phone does not benefit from large GPU-sized batches.
        if session.leela {
            writeln!(session.input, "setoption name Threads value 1")?;
            writeln!(session.input, "setoption name MinibatchSize value 1")?;
            writeln!(session.input, "setoption name ScoreType value centipawn")?;
        }
        writeln!(session.input, "ucinewgame\nisready")?;
        while session.next(deadline)?.trim() != "readyok" {}
        Ok(session)
    }
    fn next(&self, deadline: Instant) -> io::Result<String> {
        let remaining = deadline
            .checked_duration_since(Instant::now())
            .ok_or_else(bad)?;
        self.output.recv_timeout(remaining).map_err(|_| bad())
    }
    fn search(
        &mut self,
        game: &Game,
        history: &str,
        depth: i32,
        need_score: bool,
    ) -> io::Result<Evaluation> {
        if history.is_empty() {
            writeln!(self.input, "position startpos")?
        } else {
            writeln!(self.input, "position startpos moves {history}")?
        }
        writeln!(self.input, "{}", search_command(self.leela, depth))?;
        let deadline = Instant::now() + Duration::from_secs(20);
        let mut last = None;
        loop {
            let line = self.next(deadline)?;
            if let Some((d, cp, pv)) = score(line.trim()) {
                last = Some((d, cp, pv.to_owned()));
            }
            if let Some(tail) = line.trim().strip_prefix("bestmove ") {
                let uci = tail.split_ascii_whitespace().next().ok_or_else(bad)?;
                let best = game
                    .moves
                    .iter()
                    .copied()
                    .find(|m| m.to_string() == uci)
                    .ok_or_else(bad)?;
                let (d, cp, _) = match last {
                    Some(record) if record.2 == uci => record,
                    _ if !need_score => (0, 0, String::new()),
                    _ => return Err(bad()),
                };
                return Ok(Evaluation { best, cp, depth: d });
            }
        }
    }
}

fn report(session: &mut Session, args: &str, out: &mut impl Write) -> io::Result<()> {
    let mut history = String::new();
    let mut previous = None;
    review::with_search(args, out, |game, played, setting| {
        // The position after one ply is the root before the next. Reuse its
        // result for an N+1 search review and keep the original repetition history.
        let depth = if setting == 4 { 9 } else { 6 };
        let root = match previous.take() {
            Some(value) => value,
            None => session.search(game, &history, depth, true)?,
        };
        let mut child = game.clone();
        let text = played.to_string();
        child.play(&text).map_err(|_| bad())?;
        if !history.is_empty() {
            history.push(' ')
        }
        history.push_str(&text);
        let (after, response) = match child.status() {
            "mate" => (29999, None),
            "playing" | "check" => {
                let next = session.search(&child, &history, depth, true)?;
                let mut value = -next.cp;
                if value.abs() > 29900 {
                    value -= value.signum()
                }
                let reply = next.best;
                previous = Some(next);
                (
                    if root.best == played { root.cp } else { value },
                    Some(reply),
                )
            }
            _ => (0, None),
        };
        Ok(Some(Comparison {
            before: root.cp,
            played: after,
            best: root.best,
            response,
            depth: root.depth,
        }))
    })
}

pub fn run(name: &str, host: &str, request: &str, out: &mut impl Write) -> io::Result<()> {
    let mut engine = Session::open(name, host)?;
    let request = request.trim();
    if request == "probe" {
        let start = Game::new(Board::startpos());
        engine.search(&start, "", 1, true)?;
        return writeln!(out, "engineok {name}");
    }
    if let Some(args) = request.strip_prefix("review ") {
        return report(&mut engine, args, out);
    }
    let mut words = request.split_whitespace();
    if words.next() != Some("think") {
        return Err(bad());
    }
    let level = words
        .next()
        .and_then(|s| s.parse::<usize>().ok())
        .ok_or_else(bad)?;
    let depth = *([1, 2, 3, 4, 5, 7, 9, 11]
        .get(level.checked_sub(1).ok_or_else(bad)?)
        .ok_or_else(bad)?);
    let mut game = Game::new(Board::startpos());
    let mut history = Vec::new();
    for word in words {
        game.play(word).map_err(|_| bad())?;
        history.push(word);
    }
    let answer = engine.search(&game, &history.join(" "), depth, false)?;
    writeln!(out, "bestmove {}", answer.best)
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn uses_mcts_limits_only_for_leela() {
        assert_eq!(search_command(false, 9), "go depth 9");
        assert_eq!(search_command(true, 6), "go nodes 32 movetime 1200");
        assert_eq!(search_command(true, 9), "go nodes 96 movetime 2200");
        for level in [1, 2, 3, 4, 5, 7, 9, 11] {
            assert!(search_command(true, level).starts_with("go nodes "));
        }
    }

    #[test]
    fn parses_primary_scores() {
        assert_eq!(
            score("info depth 9 score cp -113 nodes 40 pv b8c6"),
            Some((9, -113, "b8c6"))
        );
        assert_eq!(
            score("info depth 4 multipv 1 score mate 1 pv f3f7"),
            Some((4, 29999, "f3f7"))
        );
        assert_eq!(
            score("info depth 4 score mate -1 pv b7b5"),
            Some((4, -29998, "b7b5"))
        );
        for s in [
            "info depth 4 multipv 2 score cp -10 pv c2c4",
            "info depth 4 score cp -10 upperbound pv c2c4",
            "info string depth 8 score cp 15 pv g1f3",
            "bestmove e2e4",
        ] {
            assert!(score(s).is_none());
        }
    }
    #[test]
    fn only_authorized_local_addresses() {
        assert!(address("127.0.0.1:5000").is_ok());
        assert!(address("192.168.1.50:5000").is_ok());
        for v in [
            "example.org:8080",
            "192.168.1.1:80",
            "8.8.8.8:6912",
            "192.168.1.2:5555\nquit",
        ] {
            assert!(address(v).is_err());
        }
    }

    // This is a protocol fixture, not an implementation of Torch.
    fn local_peer(id: &'static str, best: &'static str) -> io::Result<Vec<u8>> {
        let socket = std::net::TcpListener::bind("127.0.0.1:0")?;
        let addr = socket.local_addr()?.to_string();
        let server = thread::spawn(move || {
            let (mut client, _) = socket.accept().unwrap();
            client
                .set_read_timeout(Some(Duration::from_secs(3)))
                .unwrap();
            let lines = BufReader::new(client.try_clone().unwrap()).lines();
            for row in lines {
                match row.unwrap().trim() {
                    "uci" => writeln!(client, "id name {id} 1.0\nuciok").unwrap(),
                    "isready" => writeln!(client, "readyok").unwrap(),
                    "go depth 1" => {
                        writeln!(client, "info depth 1 score cp 5 pv {best}\nbestmove {best}")
                            .unwrap()
                    }
                    "quit" => break,
                    "ucinewgame" | "position startpos" => {}
                    other => panic!("Unexpected command {other}"),
                }
            }
        });
        let mut reply = Vec::new();
        let result = run("torch", &addr, "probe", &mut reply);
        server.join().unwrap();
        result.map(|_| reply)
    }

    #[test]
    fn checks_identity_and_legality_before_switching() {
        assert_eq!(local_peer("Torch", "g1f3").unwrap(), b"engineok torch\n");
        assert!(local_peer("Other", "g1f3").is_err());
        assert!(local_peer("Torch", "a1a8").is_err());
    }
}
