//! CPU-only Gemma 4 E4B text inference. Fixed topology, signed Q4/32 matrices.
//! matvec works on bounded chunks to avoid allocating the entire model on Android.
#![forbid(unsafe_code)]
mod library;
use std::{
    collections::HashMap,
    env,
    fs::File,
    io::{self, BufReader, Read, Seek, Write},
    os::unix::fs::FileExt,
};

type Result<T> = io::Result<T>;
fn invalid() -> io::Error {
    io::Error::new(io::ErrorKind::InvalidData, "Проверь формат модели .g4r")
}
const H: usize = 2560;
const P: usize = 256;
const V: usize = 262144;
const N: usize = 42;
const MAX_TOKENS: usize = 640;
const DATA: u64 = 4_666_273_960;
struct Bpe {
    parts: Vec<String>,
    chars: HashMap<char, usize>,
    merges: HashMap<(usize, usize), (usize, usize)>,
}
fn word(r: &mut impl Read) -> Result<usize> {
    let mut a = [0; 4];
    r.read_exact(&mut a)?;
    Ok(u32::from_le_bytes(a) as usize)
}
impl Bpe {
    fn read(r: &mut impl Read) -> Result<Self> {
        let mut magic = [0; 8];
        r.read_exact(&mut magic)?;
        if &magic != b"FROST4R1" {
            return Err(invalid());
        }
        let mut parts = Vec::with_capacity(V);
        let mut chars = HashMap::new();
        for i in 0..V {
            let mut len = [0];
            r.read_exact(&mut len)?;
            let mut buf = vec![0; len[0] as usize];
            r.read_exact(&mut buf)?;
            let s = String::from_utf8(buf).map_err(|_| invalid())?;
            let mut it = s.chars();
            if let (Some(c), None) = (it.next(), it.next()) {
                chars.insert(c, i);
            }
            parts.push(s);
        }
        let count = word(r)?;
        if count > 1_000_000 || parts[2] != "<bos>" || parts[106] != "<turn|>" {
            return Err(invalid());
        }
        let mut merges = HashMap::with_capacity(count);
        for rank in 0..count {
            let a = word(r)?;
            let b = word(r)?;
            let t = word(r)?;
            if a.max(b).max(t) >= V {
                return Err(invalid());
            }
            merges.insert((a, b), (rank, t));
        }
        Ok(Self {
            parts,
            chars,
            merges,
        })
    }
    fn encode(&self, text: &str) -> Vec<usize> {
        let mut ids = Vec::new();
        for c in text.replace(' ', "▁").chars() {
            if let Some(&v) = self.chars.get(&c) {
                ids.push(v)
            } else {
                for &b in c.encode_utf8(&mut [0; 4]).as_bytes() {
                    ids.push(238 + b as usize)
                }
            }
        }
        while let Some((_, i, t)) = ids
            .windows(2)
            .enumerate()
            .filter_map(|(i, w)| {
                self.merges
                    .get(&(w[0], w[1]))
                    .map(|&(rank, t)| (rank, i, t))
            })
            .min()
        {
            ids[i] = t;
            ids.remove(i + 1);
        }
        ids
    }
    fn prompt(&self, query: &str) -> Vec<usize> {
        let mut ids = vec![2, 105, 2364, 107];
        ids.extend(self.encode(query.trim()));
        ids.extend([106, 107, 105, 4368, 107]);
        ids
    }
    fn bytes(&self, id: usize) -> Vec<u8> {
        if (238..494).contains(&id) {
            return vec![(id - 238) as u8];
        }
        self.parts[id].replace('▁', " ").into_bytes()
    }
}
fn f32le(x: &[u8]) -> f32 {
    f32::from_le_bytes([x[0], x[1], x[2], x[3]])
}
fn qdot(row: &[u8], x: &[f32]) -> f32 {
    let mut sum = 0.;
    for (b, y) in row.chunks_exact(20).zip(x.chunks_exact(32)) {
        let mut z = [0f32; 4];
        for i in 0..8 {
            let lo = b[4 + i * 2];
            let hi = b[5 + i * 2];
            z[0] += ((lo & 15) as f32 - 8.) * y[i * 4];
            z[1] += ((lo >> 4) as f32 - 8.) * y[i * 4 + 1];
            z[2] += ((hi & 15) as f32 - 8.) * y[i * 4 + 2];
            z[3] += ((hi >> 4) as f32 - 8.) * y[i * 4 + 3];
        }
        sum += z.iter().sum::<f32>() * f32le(b);
    }
    sum
}
fn qrow(row: &[u8], scale: f32) -> Vec<f32> {
    let mut res = Vec::with_capacity(row.len() / 20 * 32);
    for b in row.chunks_exact(20) {
        let s = f32le(b) * scale;
        for v in &b[4..] {
            res.push(((v & 15) as f32 - 8.) * s);
            res.push(((v >> 4) as f32 - 8.) * s);
        }
    }
    res
}
struct Reader<'a> {
    f: &'a File,
    start: u64,
    offset: u64,
    buf: Vec<u8>,
}
impl Reader<'_> {
    fn read(&mut self, offset: u64, n: usize) -> Result<&[u8]> {
        self.buf.resize(n, 0);
        self.f.read_exact_at(&mut self.buf, offset)?;
        Ok(&self.buf)
    }
    fn vec(&mut self, n: usize) -> Result<Vec<f32>> {
        let off = self.offset;
        self.offset += 4 * n as u64;
        Ok(self.read(off, 4 * n)?.chunks_exact(4).map(f32le).collect())
    }
    fn embed(&mut self, id: usize, cols: usize, scale: f32) -> Result<Vec<f32>> {
        let size = cols / 32 * 20;
        let off = self.offset;
        self.offset += (V * size) as u64;
        Ok(qrow(self.read(off + (id * size) as u64, size)?, scale))
    }
    fn mul(&mut self, x: &[f32], rows: usize) -> Result<Vec<f32>> {
        let size = x.len() / 32 * 20;
        let mut result = Vec::with_capacity(rows);
        while result.len() < rows {
            let n = (rows - result.len()).min(256);
            let off = self.offset;
            self.offset += (size * n) as u64;
            for b in self.read(off, size * n)?.chunks_exact(size) {
                result.push(qdot(b, x))
            }
        }
        Ok(result)
    }
}
fn norm(x: &mut [f32], w: &[f32]) {
    let inv = (x.iter().map(|t| t * t).sum::<f32>() / x.len() as f32 + 1e-6)
        .sqrt()
        .recip();
    for (i, v) in x.iter_mut().enumerate() {
        *v *= inv * w.get(i).copied().unwrap_or(1.)
    }
}
fn rope(x: &mut [f32], pos: usize, global: bool) {
    let n = x.len() / 2;
    let base: f32 = if global { 1e6 } else { 1e4 };
    let rotated = if global { n / 4 } else { n };
    for i in 0..rotated {
        let (s, c) = (pos as f32 * base.powf(-(i as f32) / n as f32)).sin_cos();
        (x[i], x[n + i]) = (x[i] * c - x[n + i] * s, x[i] * s + x[n + i] * c);
    }
}
fn gelu(x: f32) -> f32 {
    0.5 * x * (1. + (0.797_884_6 * (x + 0.044715 * x * x * x)).tanh())
}
fn residual(x: &mut [f32], mut delta: Vec<f32>, weight: &[f32]) {
    norm(&mut delta, weight);
    for (a, b) in x.iter_mut().zip(delta) {
        *a += b
    }
}
#[derive(Default)]
struct Cache {
    keys: Vec<Vec<f32>>,
    values: Vec<Vec<f32>>,
}
impl Cache {
    fn apply(&self, q: &[f32], dim: usize, global: bool) -> Vec<f32> {
        let mut out = vec![0.; q.len()];
        let first = if global {
            0
        } else {
            self.keys.len().saturating_sub(512)
        };
        for (i, head) in q.chunks_exact(dim).enumerate() {
            let offset = i / 4 * dim;
            let mut scores: Vec<f32> = self.keys[first..]
                .iter()
                .map(|k| k[offset..].iter().zip(head).map(|(a, b)| a * b).sum())
                .collect();
            let max = scores.iter().copied().fold(f32::NEG_INFINITY, f32::max);
            for x in &mut scores {
                *x = (*x - max).exp()
            }
            let den = scores.iter().sum::<f32>();
            for (v, s) in self.values[first..].iter().zip(scores) {
                for (dst, t) in out[i * dim..(i + 1) * dim].iter_mut().zip(&v[offset..]) {
                    *dst += t * (s / den)
                }
            }
        }
        out
    }
}
fn forward(
    r: &mut Reader<'_>,
    caches: &mut [Cache],
    pos: usize,
    id: usize,
    predict: bool,
) -> Result<usize> {
    r.offset = r.start;
    let mut x = r.embed(id, H, (H as f32).sqrt())?;
    let ple = r.embed(id, N * P, 16.)?;
    let mut project = r.mul(&x, N * P)?;
    let pw = r.vec(P)?;
    let final_norm = r.vec(H)?;
    for v in project.chunks_exact_mut(P) {
        for t in v.iter_mut() {
            *t /= (H as f32).sqrt()
        }
        norm(v, &pw);
    }
    for (a, b) in project.iter_mut().zip(ple) {
        *a = (*a + b) * std::f32::consts::FRAC_1_SQRT_2;
    }
    for l in 0..N {
        let global = l % 6 == 5;
        let d = if global { 512 } else { 256 };
        let input = r.vec(H)?;
        let post_attn = r.vec(H)?;
        let pre_ff = r.vec(H)?;
        let post_ff = r.vec(H)?;
        let post_ple = r.vec(H)?;
        let scalar = r.vec(1)?[0];
        let mut y = x.clone();
        norm(&mut y, &input);
        let qw = r.vec(d)?;
        let mut q = r.mul(&y, d * 8)?;
        for h in q.chunks_exact_mut(d) {
            norm(h, &qw);
            rope(h, pos, global)
        }
        let source = if l < 24 {
            l
        } else if global {
            23
        } else {
            22
        };
        let cache = &mut caches[source];
        if l < 24 {
            let kw = r.vec(d)?;
            let mut k = r.mul(&y, d * 2)?;
            let mut v = r.mul(&y, d * 2)?;
            for h in k.chunks_exact_mut(d) {
                norm(h, &kw);
                rope(h, pos, global)
            }
            for h in v.chunks_exact_mut(d) {
                norm(h, &[])
            }
            cache.keys.push(k);
            cache.values.push(v);
        }
        let a = cache.apply(&q, d, global);
        residual(&mut x, r.mul(&a, H)?, &post_attn);
        let mut f = x.clone();
        norm(&mut f, &pre_ff);
        let mut act = r.mul(&f, 10240)?;
        let up = r.mul(&f, 10240)?;
        for (g, u) in act.iter_mut().zip(up) {
            *g = gelu(*g) * u
        }
        residual(&mut x, r.mul(&act, H)?, &post_ff);
        let mut gate = r.mul(&x, P)?;
        for (g, t) in gate.iter_mut().zip(&project[l * P..]) {
            *g = gelu(*g) * t
        }
        residual(&mut x, r.mul(&gate, H)?, &post_ple);
        for v in &mut x {
            *v *= scalar
        }
    }
    if r.offset != r.start + DATA || x.iter().any(|t| !t.is_finite()) {
        return Err(invalid());
    }
    if !predict {
        return Ok(0);
    }
    norm(&mut x, &final_norm);
    r.offset = r.start;
    // The soft cap is monotonic. For greedy selection use the unsoftened logits.
    let logits = r.mul(&x, V)?;
    logits
        .iter()
        .enumerate()
        .filter(|(_, y)| y.is_finite())
        .max_by(|a, b| a.1.total_cmp(b.1))
        .map(|(i, _)| i)
        .ok_or_else(invalid)
}
fn run() -> Result<()> {
    let args: Vec<_> = env::args().collect();
    if args.len() == 2 {
        return library::run(&args[1]);
    }
    if args.len() < 3 {
        return Err(invalid());
    }
    let f = File::open(&args[2])?;
    let mut input = BufReader::new(&f);
    let bpe = Bpe::read(&mut input)?;
    let start = input.stream_position()?;
    if args[1] == "tokens" {
        println!("{:?}", bpe.prompt(&args[3]));
        return Ok(());
    }
    if f.metadata()?.len() != start + DATA {
        return Err(invalid());
    }
    if args[1] == "check" {
        println!("Gemma 4 E4B · Q4 · 42");
        return Ok(());
    }
    let mut reader = Reader {
        f: &f,
        start,
        offset: start,
        buf: Vec::new(),
    };
    if args[1] == "probe" {
        let mut x = reader.embed(2, H, 1.)?;
        norm(&mut x, &[]);
        println!("BOS {:?}", &x[..4]);
        return Ok(());
    }
    let mut line = String::new();
    io::stdin().take(8192).read_to_string(&mut line)?;
    let ids = bpe.prompt(&line);
    let limit = args
        .get(3)
        .and_then(|v| v.parse::<usize>().ok())
        .unwrap_or(32)
        .clamp(1, 128);
    if ids.len() + limit > MAX_TOKENS {
        return Err(io::Error::other("Сократи запрос до 512 токенов"));
    }
    let mut caches: Vec<_> = (0..24).map(|_| Cache::default()).collect();
    let mut next = 0;
    for (pos, &tok) in ids.iter().enumerate() {
        eprintln!("{} / {}", pos + 1, ids.len());
        next = forward(&mut reader, &mut caches, pos, tok, pos + 1 == ids.len())?;
    }
    let mut silent = false;
    for step in 0..limit {
        match next {
            1 | 106 => break,
            100 => silent = true,
            101 => silent = false,
            _ if !silent => {
                io::stdout().write_all(&bpe.bytes(next))?;
                io::stdout().flush()?;
            }
            _ => {}
        }
        if step + 1 < limit {
            next = forward(&mut reader, &mut caches, ids.len() + step, next, true)?
        }
    }
    Ok(())
}
fn main() {
    if let Err(e) = run() {
        eprintln!("{e}");
        std::process::exit(1)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn q4_layout() {
        let mut b = vec![0; 40];
        b[..4].copy_from_slice(&0.5f32.to_le_bytes());
        b[20..24].copy_from_slice(&2f32.to_le_bytes());
        b[4..20].fill(0x9a);
        b[24..].fill(0x77);
        let data = qrow(&b, 1.);
        assert_eq!(&data[..2], &[1., 0.5]);
        assert_eq!(qdot(&b, &[1.; 64]), -40.);
    }
    #[test]
    fn rotation_is_partial() {
        let mut a = vec![1.; 512];
        rope(&mut a, 53, true);
        assert_eq!(&a[64..256], &[1.; 192]);
        assert!((a.iter().map(|x| x * x).sum::<f32>() - 512.).abs() < 0.002);
    }
    #[test]
    fn grouped_attention() {
        let mut c = Cache::default();
        for _ in 0..2 {
            c.keys.push(vec![1.; 4]);
            c.values.push(vec![1., 2., 3., 4.]);
        }
        let y = c.apply(&[1.; 16], 2, false);
        assert_eq!(&y[6..10], &[1., 2., 3., 4.]);
    }
    #[test]
    fn normalizes() {
        let mut x = [3., 4.];
        norm(&mut x, &[]);
        assert!((x[0] * x[0] + x[1] * x[1] - 2.).abs() < 1e-5);
        assert!(gelu(-10.).abs() < 1e-5);
    }
}
