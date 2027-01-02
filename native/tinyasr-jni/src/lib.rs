//! JNI bridge for `com.codepotro.borno.feature.ime.voice.TinyAsrNative`.
//! All calls for one model come from a single thread on the Kotlin side.
//!
//! Events are returned as lines: `C<TAB>text` (final words) and `P<TAB>text` (words that may still change).

use jni::objects::{JClass, JShortArray, JString};
use jni::sys::{jint, jlong, jstring};
use jni::JNIEnv;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::time::Instant;
use tinyasr::{Event, Models, Options, Session, Word};

fn join(words: &[Word]) -> String {
    let mut out = String::new();
    for w in words {
        if !out.is_empty() && !w.join {
            out.push(' ');
        }
        // paragraph breaks are not used here, and a line break would split the protocol
        out.push_str(&w.text.replace(['\n', '\t'], " "));
    }
    out
}

fn encode(events: &[Event]) -> String {
    let mut out = String::new();
    for event in events {
        match event {
            Event::Commit(words) => {
                out.push_str("C\t");
                out.push_str(&join(words));
                out.push('\n');
            }
            Event::Partial { open, tail } => {
                let all: Vec<Word> = open.iter().chain(tail.iter()).cloned().collect();
                out.push_str("P\t");
                out.push_str(&join(&all));
                out.push('\n');
            }
            _ => {}
        }
    }
    out
}

/// Run the calling thread, and the threads tinyasr starts from it, on the fastest cores.
fn pin_to_big_cores() -> usize {
    #[cfg(target_os = "android")]
    {
        let mut capacity = Vec::new();
        while let Ok(text) = std::fs::read_to_string(format!(
            "/sys/devices/system/cpu/cpu{}/cpu_capacity",
            capacity.len()
        )) {
            capacity.push(text.trim().parse::<u32>().unwrap_or(0));
        }
        let max = capacity.iter().copied().max().unwrap_or(0);
        if max > 0 {
            // SAFETY: a zeroed cpu_set_t is an empty set; the indexes come from the kernel's CPU list.
            unsafe {
                let mut set: libc::cpu_set_t = std::mem::zeroed();
                let mut big = 0;
                for (cpu, c) in capacity.iter().enumerate() {
                    if c * 10 >= max * 9 {
                        libc::CPU_SET(cpu, &mut set);
                        big += 1;
                    }
                }
                if big > 0 {
                    libc::sched_setaffinity(0, std::mem::size_of::<libc::cpu_set_t>(), &set);
                    return big;
                }
            }
        }
    }
    std::thread::available_parallelism().map(|n| n.get() / 2).unwrap_or(1)
}

fn path(env: &mut JNIEnv, value: &JString) -> Option<String> {
    env.get_string(value).ok().map(Into::into)
}

#[no_mangle]
pub extern "system" fn Java_com_codepotro_borno_feature_ime_voice_TinyAsrNative_load(
    mut env: JNIEnv,
    _class: JClass,
    model: JString,
    vad: JString,
) -> jlong {
    let (Some(model), Some(vad)) = (path(&mut env, &model), path(&mut env, &vad)) else {
        return 0;
    };
    catch_unwind(|| {
        let threads = pin_to_big_cores().clamp(1, 4);
        match Models::load_file(model, vad) {
            Ok(mut models) => {
                models.set_threads(threads);
                Box::into_raw(Box::new(models)) as jlong
            }
            Err(_) => 0,
        }
    })
    .unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_com_codepotro_borno_feature_ime_voice_TinyAsrNative_free(
    _env: JNIEnv,
    _class: JClass,
    models: jlong,
) {
    if models != 0 {
        // SAFETY: came from `load`; Kotlin ends every session of it first and forgets the handle.
        drop(unsafe { Box::from_raw(models as *mut Models) });
    }
}

#[no_mangle]
pub extern "system" fn Java_com_codepotro_borno_feature_ime_voice_TinyAsrNative_start(
    mut env: JNIEnv,
    _class: JClass,
    models: jlong,
    language: JString,
) -> jlong {
    if models == 0 {
        return 0;
    }
    let Some(language) = path(&mut env, &language) else {
        return 0;
    };
    // SAFETY: the models outlive every session (Kotlin frees sessions first).
    let models: &'static Models = unsafe { &*(models as *const Models) };
    catch_unwind(AssertUnwindSafe(|| {
        let started = Instant::now();
        let options = Options {
            clock: Some(Box::new(move || started.elapsed().as_secs_f64())),
            low_cpu: true,
            ..Options::default()
        };
        match Session::new(models, &language, options) {
            Ok(session) => Box::into_raw(Box::new(session)) as jlong,
            Err(_) => 0,
        }
    }))
    .unwrap_or(0)
}

/// Feed `length` samples of 16 kHz mono 16-bit audio. Returns null if the recognizer failed.
#[no_mangle]
pub extern "system" fn Java_com_codepotro_borno_feature_ime_voice_TinyAsrNative_push(
    env: JNIEnv,
    _class: JClass,
    session: jlong,
    samples: JShortArray,
    length: jint,
) -> jstring {
    if session == 0 || length <= 0 {
        return std::ptr::null_mut();
    }
    let mut pcm = vec![0i16; length as usize];
    if env.get_short_array_region(&samples, 0, &mut pcm).is_err() {
        return std::ptr::null_mut();
    }
    let audio: Vec<f32> = pcm.iter().map(|&s| f32::from(s) / 32768.0).collect();
    // SAFETY: came from `start` and is not freed yet.
    let session = unsafe { &mut *(session as *mut Session<'static>) };
    match catch_unwind(AssertUnwindSafe(|| encode(&session.push(&audio)))) {
        Ok(text) => env.new_string(text).map(|s| s.into_raw()).unwrap_or(std::ptr::null_mut()),
        Err(_) => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_codepotro_borno_feature_ime_voice_TinyAsrNative_end(
    _env: JNIEnv,
    _class: JClass,
    session: jlong,
) {
    if session != 0 {
        // SAFETY: came from `start`; Kotlin forgets the handle after this call.
        drop(unsafe { Box::from_raw(session as *mut Session<'static>) });
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn events_become_lines() {
        let word = |t: &str, join| Word { text: t.into(), start: 0.0, end: 0.0, join };
        let events = [
            Event::Commit(vec![word("আমি", false), word("যাই।", false)]),
            Event::Partial { open: vec![word("তুমি", false)], tail: vec![word("ও", true)] },
        ];
        assert_eq!(encode(&events), "C\tআমি যাই।\nP\tতুমিও\n");
    }
}
