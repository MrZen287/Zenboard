//! Cầu nối giữa bàn phím (Giong.kt) và tinyasr. Mọi hàm chỉ được gọi từ một luồng duy nhất.
use jni::JNIEnv;
use jni::objects::{JByteBuffer, JClass, JFloatArray};
use jni::sys::{jint, jlong, jstring};
use std::panic::{AssertUnwindSafe, catch_unwind};
use std::time::Instant;
use tinyasr::{Event, Files, Models, Options, Session, Word};

struct Engine {
    // Khai báo trước để bị hủy trước models, vì nó mượn models.
    session: Option<Session<'static>>,
    models: *mut Models,
}
impl Drop for Engine {
    fn drop(&mut self) {
        self.session = None;
        unsafe { drop(Box::from_raw(self.models)) }
    }
}

/// Ghim luồng này vào các nhân lớn, như tinyasr khuyên; trả về số nhân lớn (0: không rõ).
fn pin_to_big_cores() -> usize {
    let mut caps = Vec::new();
    while let Ok(s) = std::fs::read_to_string(format!("/sys/devices/system/cpu/cpu{}/cpu_capacity", caps.len())) {
        caps.push(s.trim().parse::<u32>().unwrap_or(0));
    }
    let max = caps.iter().copied().max().unwrap_or(0);
    if max == 0 {
        return 0;
    }
    unsafe {
        let mut set: libc::cpu_set_t = std::mem::zeroed();
        let mut big = 0;
        for (i, c) in caps.iter().enumerate() {
            if c * 10 >= max * 9 {
                libc::CPU_SET(i, &mut set);
                big += 1;
            }
        }
        if libc::sched_setaffinity(0, size_of::<libc::cpu_set_t>(), &set) == 0 { big } else { 0 }
    }
}

fn join(ws: &[Word], out: &mut String) {
    for w in ws {
        if !out.is_empty() && !w.join {
            out.push(' ');
        }
        out.extend(w.text.chars().map(|c| if c == '\n' { ' ' } else { c }));
    }
}

/// Mỗi dòng một tin: "C" là chữ đã chốt, "P" là chữ tạm thay cho chữ tạm trước đó.
fn lines(events: Vec<Event>) -> String {
    let mut out = String::new();
    for e in events {
        let mut s = String::new();
        let mark = match e {
            Event::Commit(w) => {
                join(&w, &mut s);
                'C'
            }
            Event::Partial { open, tail } => {
                join(&open, &mut s);
                join(&tail, &mut s);
                'P'
            }
            _ => continue,
        };
        out.push(mark);
        out.push_str(&s);
        out.push('\n');
    }
    out
}

fn text(env: &mut JNIEnv, s: &str) -> jstring {
    env.new_string(s).map_or(std::ptr::null_mut(), |s| s.into_raw())
}

fn fail(env: &mut JNIEnv, why: &str) {
    if !env.exception_check().unwrap_or(true) {
        let _ = env.throw_new("java/lang/IllegalStateException", why);
    }
}

/// Nạp mô hình từ vùng nhớ ánh xạ thẳng vào APK (không chép ra bộ nhớ máy).
#[unsafe(no_mangle)]
pub extern "system" fn Java_vn_labansung_Giong_load(mut env: JNIEnv, _: JClass, asr: JByteBuffer, vad: JByteBuffer) -> jlong {
    let r = catch_unwind(AssertUnwindSafe(|| -> Result<jlong, String> {
        let slice = |b: &JByteBuffer| -> Result<&'static [u8], String> {
            let p = env.get_direct_buffer_address(b).map_err(|e| e.to_string())?;
            let n = env.get_direct_buffer_capacity(b).map_err(|e| e.to_string())?;
            Ok(unsafe { std::slice::from_raw_parts(p, n) })
        };
        let big = pin_to_big_cores();
        let mut m = Models::load(Files { asr: slice(&asr)?, vad: slice(&vad)? }).map_err(str::to_string)?;
        m.set_threads(big.clamp(1, 4));
        Ok(Box::into_raw(Box::new(Engine { session: None, models: Box::into_raw(Box::new(m)) })) as jlong)
    }));
    match r {
        Ok(Ok(h)) => h,
        Ok(Err(e)) => {
            fail(&mut env, &e);
            0
        }
        Err(_) => {
            fail(&mut env, "không nạp được mô hình");
            0
        }
    }
}

fn run(env: &mut JNIEnv, h: jlong, f: impl FnOnce(&mut JNIEnv, &mut Engine) -> Result<String, String>) -> jstring {
    if h == 0 {
        fail(env, "chưa nạp mô hình");
        return std::ptr::null_mut();
    }
    let e = unsafe { &mut *(h as *mut Engine) };
    match catch_unwind(AssertUnwindSafe(|| f(env, e))) {
        Ok(Ok(s)) => text(env, &s),
        Ok(Err(why)) => {
            fail(env, &why);
            std::ptr::null_mut()
        }
        Err(_) => {
            // Phiên này có thể đã hỏng giữa chừng, bỏ hẳn chứ không dùng tiếp.
            std::mem::forget(e.session.take());
            fail(env, "lỗi khi nhận giọng nói");
            std::ptr::null_mut()
        }
    }
}

/// Bắt đầu một lượt nói mới. low=1: máy yếu, tính lại thưa hơn.
#[unsafe(no_mangle)]
pub extern "system" fn Java_vn_labansung_Giong_start(mut env: JNIEnv, _: JClass, h: jlong, low: jint) -> jstring {
    run(&mut env, h, |_, e| {
        e.session = None;
        let m: &'static Models = unsafe { &*e.models };
        let began = Instant::now();
        let opt = Options { clock: Some(Box::new(move || began.elapsed().as_secs_f64())), low_cpu: low != 0, ..Options::default() };
        e.session = Some(Session::new(m, "vi", opt)?);
        Ok(String::new())
    })
}

/// Âm thanh 16 kHz một kênh, từ -1 đến 1.
#[unsafe(no_mangle)]
pub extern "system" fn Java_vn_labansung_Giong_push(mut env: JNIEnv, _: JClass, h: jlong, pcm: JFloatArray, n: jint) -> jstring {
    run(&mut env, h, |env, e| {
        let s = e.session.as_mut().ok_or("chưa bắt đầu")?;
        let mut x = vec![0f32; n.max(0) as usize];
        env.get_float_array_region(&pcm, 0, &mut x).map_err(|e| e.to_string())?;
        Ok(lines(s.push(&x)))
    })
}

/// Hết tiếng: chốt mọi chữ còn lại.
#[unsafe(no_mangle)]
pub extern "system" fn Java_vn_labansung_Giong_finish(mut env: JNIEnv, _: JClass, h: jlong) -> jstring {
    run(&mut env, h, |_, e| Ok(e.session.take().map_or(String::new(), |mut s| lines(s.finish()))))
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_vn_labansung_Giong_free(_: JNIEnv, _: JClass, h: jlong) {
    if h != 0 {
        let _ = catch_unwind(|| unsafe { drop(Box::from_raw(h as *mut Engine)) });
    }
}
