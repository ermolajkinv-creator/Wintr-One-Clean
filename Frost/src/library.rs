//! Small, bounded text formats shared by the Android tools.
use std::io::{self, Read};
fn value(input: &str, key: &str) -> Option<String> {
    input.lines().find_map(|s| {
        let line = s.trim().strip_prefix('"')?;
        let (k, v) = line.split_once('"')?;
        if !key.eq_ignore_ascii_case(k) {
            return None;
        }
        let value = v.trim().strip_prefix('"')?.strip_suffix('"')?;
        Some(
            value
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
                .replace(['\r', '\n', '\t'], " "),
        )
    })
}
fn acf(src: &str) -> Option<(u32, String)> {
    let id = value(src, "appid")?.parse::<u32>().ok()?;
    let title = value(src, "name")?;
    if id == 0 || title.is_empty() || title.len() > 400 {
        return None;
    }
    Some((id, title))
}
fn clean(url: &str) -> String {
    let (main, hash) = url.split_at(url.find('#').unwrap_or(url.len()));
    let Some((base, pairs)) = main.split_once('?') else {
        return url.into();
    };
    let mut keys = vec![];
    for pair in pairs.split('&') {
        let k = pair.split('=').next().unwrap_or("").to_ascii_lowercase();
        if k.starts_with("utm_")
            || matches!(
                k.as_str(),
                "fbclid"
                    | "gclid"
                    | "yclid"
                    | "mc_eid"
                    | "mc_cid"
                    | "igshid"
                    | "msclkid"
                    | "ttclid"
            )
        {
            continue;
        }
        if matches!(k.as_str(), "signature" | "x-amz-signature" | "sig") {
            return url.into();
        }
        if !pair.is_empty() {
            keys.push(pair)
        }
    }
    if keys.is_empty() {
        format!("{base}{hash}")
    } else {
        format!("{base}?{}{hash}", keys.join("&"))
    }
}
fn draw(n: u16) -> usize {
    match n {
        0 => 5,
        1..=11 => 4,
        12..=69 => 3,
        70..=219 => 2,
        220..=499 => 1,
        _ => 0,
    }
}
fn cases(input: &str) -> io::Result<()> {
    let n: usize = input.trim().parse().map_err(|_| super::invalid())?;
    if !(1..=10).contains(&n) {
        return Err(super::invalid());
    }
    let mut src = std::fs::File::open("/dev/urandom")?;
    let mut items = Vec::new();
    while items.len() < n {
        let mut bytes = [0u8; 2];
        src.read_exact(&mut bytes)?;
        let x = u16::from_le_bytes(bytes);
        if x < 65000 {
            items.push(draw(x % 1000).to_string())
        }
    }
    println!("{}", items.join(","));
    Ok(())
}
pub fn run(op: &str) -> io::Result<()> {
    let mut input = String::new();
    io::stdin().take(524289).read_to_string(&mut input)?;
    if input.len() > 524288 {
        return Err(super::invalid());
    }
    match op {
        "cases" => return cases(&input),
        "acf" => {
            let (id, name) = acf(&input).ok_or_else(super::invalid)?;
            println!("{id}\t{name}")
        }
        "clean" => println!("{}", clean(input.trim())),
        _ => return Err(super::invalid()),
    }
    Ok(())
}
#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn phone_probabilities() {
        let mut totals = [0; 6];
        for i in 0..1000 {
            totals[draw(i)] += 1
        }
        assert_eq!(totals, [500, 280, 150, 58, 11, 1]);
    }
    #[test]
    fn imports_real_format() {
        assert_eq!(
            acf("\"AppState\"\n{\n \"appid\"\t\"620\"\n \"name\"  \"Portal 2\"\n}\n"),
            Some((620, "Portal 2".into()))
        );
        assert!(acf("\"name\" \"fake\"").is_none());
    }
    #[test]
    fn respects_opaque_parameters() {
        assert_eq!(
            clean("https://x.y/?a=%2B&utm_content=1&fbclid=x#book"),
            "https://x.y/?a=%2B#book"
        );
        let s = "https://x.y?sig=7&utm_campaign=c";
        assert_eq!(clean(s), s)
    }
}
