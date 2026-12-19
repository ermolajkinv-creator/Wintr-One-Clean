#![forbid(unsafe_code)]

use std::io;

fn main() -> io::Result<()> {
    rustfish::uci::run(io::stdin().lock(), io::stdout().lock())
}
