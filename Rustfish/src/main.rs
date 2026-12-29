#![forbid(unsafe_code)]

use std::io;

fn main() -> io::Result<()> {
    let mut args = std::env::args().skip(1);
    if args.next().as_deref() == Some("--engine") {
        let name = args.next().unwrap_or_default();
        let addr = args.next().unwrap_or_default();
        let mut request = String::new();
        io::stdin().read_line(&mut request)?;
        if rustfish::partner::run(&name, &addr, &request, &mut io::stdout().lock()).is_err() {
            println!("error|engine");
        }
        return Ok(());
    }
    rustfish::uci::run(io::stdin().lock(), io::stdout().lock())
}
