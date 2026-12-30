//! In từng tin theo giây khi sau lời nói là im lặng: lang <thư mục mô hình> <tệp wav>
use tinyasr::{Models, Options, Session};
fn main() {
    let a: Vec<String> = std::env::args().collect();
    let m = Models::load_file(format!("{}/vi.tzf", a[1]), format!("{}/silero_vad.onnx", a[1])).unwrap();
    let mut x: Vec<f32> = std::fs::read(&a[2]).unwrap()[44..].chunks_exact(2).map(|c| i16::from_le_bytes([c[0], c[1]]) as f32 / 32768.0).collect();
    x.extend(vec![0.0; 16000 * 40]);
    // Tham số thứ ba: giả máy chậm hơn bao nhiêu lần.
    let slow: f64 = a.get(3).map_or(1.0, |v| v.parse().unwrap());
    let t0 = std::time::Instant::now();
    let opt = Options { clock: Some(Box::new(move || t0.elapsed().as_secs_f64() * slow)), low_cpu: slow > 1.0, ..Options::default() };
    let mut s = Session::new(&m, "vi", opt).unwrap();
    for (i, c) in x.chunks(1600).enumerate() {
        let t = std::time::Instant::now();
        for e in s.push(c) {
            println!("{:.1} {:?}", i as f32 / 10.0, e);
        }
        if i % 50 == 0 {
            eprintln!("{} s: {:?} mỗi mẩu", i / 10, t.elapsed());
        }
    }
}
