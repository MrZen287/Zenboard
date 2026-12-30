//! Đo tốc độ và in chữ: do <thư mục mô hình> <tệp wav 16 kHz 16 bit> [số luồng]
use std::time::Instant;
use tinyasr::{Event, Models, Options, Session};
fn main() {
    let a: Vec<String> = std::env::args().collect();
    let t = Instant::now();
    let mut m = Models::load_file(format!("{}/vi.tzf", a[1]), format!("{}/silero_vad.onnx", a[1])).unwrap();
    m.set_threads(a.get(3).map_or(1, |n| n.parse().unwrap()));
    println!("nạp {:?}", t.elapsed());
    let x: Vec<f32> = std::fs::read(&a[2]).unwrap()[44..].chunks_exact(2).map(|c| i16::from_le_bytes([c[0], c[1]]) as f32 / 32768.0).collect();
    let mut s = Session::new(&m, "vi", Options::default()).unwrap();
    let t = Instant::now();
    let mut ev = Vec::new();
    for c in x.chunks(1600) {
        ev.extend(s.push(c));
    }
    ev.extend(s.finish());
    for e in ev {
        if let Event::Commit(w) = e {
            println!("{}", w.iter().map(|w| w.text.as_str()).collect::<Vec<_>>().join(" "));
        }
    }
    println!("{:.1} s tiếng hết {:?}", x.len() as f32 / 16000.0, t.elapsed());
}
