//! Native Android audio output using the system AAudio C library (`libaaudio.so`, API 26+).
//!
//! Uses direct `extern "C"` bindings for API 26 symbols and runtime `dlsym` lookup for
//! API 28+ attribute setters (`setUsage`, `setContentType`) so the build needs zero C++,
//! zero `libc++_shared.so`, and zero `ndk-context` initialization while staying safe on API 26+.

use std::ffi::{c_char, c_void, CStr};
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::ptr;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::Arc;

#[repr(C)]
struct AAudioStreamBuilder {
    _private: [u8; 0],
}

#[repr(C)]
struct AAudioStream {
    _private: [u8; 0],
}

type DataCallback = extern "C" fn(
    stream: *mut AAudioStream,
    user_data: *mut c_void,
    audio_data: *mut c_void,
    num_frames: i32,
) -> i32;

type ErrorCallback =
    extern "C" fn(stream: *mut AAudioStream, user_data: *mut c_void, error: i32);

type SetIntAttrFn = unsafe extern "C" fn(builder: *mut AAudioStreamBuilder, value: i32);

const AAUDIO_OK: i32 = 0;
const AAUDIO_DIRECTION_OUTPUT: i32 = 0;
const AAUDIO_SHARING_MODE_SHARED: i32 = 1;
const AAUDIO_PERFORMANCE_MODE_NONE: i32 = 10;
const AAUDIO_FORMAT_PCM_FLOAT: i32 = 2;
const AAUDIO_USAGE_MEDIA: i32 = 1;
const AAUDIO_CONTENT_TYPE_MUSIC: i32 = 2;
const AAUDIO_CALLBACK_RESULT_CONTINUE: i32 = 0;
const AAUDIO_CALLBACK_RESULT_STOP: i32 = 1;

pub const SAMPLE_RATE: u32 = 48_000;
pub const CHANNELS: u16 = 2;

#[link(name = "aaudio")]
extern "C" {
    fn AAudio_createStreamBuilder(builder: *mut *mut AAudioStreamBuilder) -> i32;
    fn AAudioStreamBuilder_setDirection(builder: *mut AAudioStreamBuilder, direction: i32);
    fn AAudioStreamBuilder_setSharingMode(builder: *mut AAudioStreamBuilder, sharing_mode: i32);
    fn AAudioStreamBuilder_setPerformanceMode(builder: *mut AAudioStreamBuilder, mode: i32);
    fn AAudioStreamBuilder_setFormat(builder: *mut AAudioStreamBuilder, format: i32);
    fn AAudioStreamBuilder_setChannelCount(builder: *mut AAudioStreamBuilder, channel_count: i32);
    fn AAudioStreamBuilder_setSampleRate(builder: *mut AAudioStreamBuilder, sample_rate: i32);
    fn AAudioStreamBuilder_setBufferCapacityInFrames(
        builder: *mut AAudioStreamBuilder,
        num_frames: i32,
    );
    fn AAudioStreamBuilder_setDataCallback(
        builder: *mut AAudioStreamBuilder,
        callback: DataCallback,
        user_data: *mut c_void,
    );
    fn AAudioStreamBuilder_setErrorCallback(
        builder: *mut AAudioStreamBuilder,
        callback: ErrorCallback,
        user_data: *mut c_void,
    );
    fn AAudioStreamBuilder_openStream(
        builder: *mut AAudioStreamBuilder,
        stream: *mut *mut AAudioStream,
    ) -> i32;
    fn AAudioStreamBuilder_delete(builder: *mut AAudioStreamBuilder) -> i32;

    fn AAudioStream_getFramesPerBurst(stream: *mut AAudioStream) -> i32;
    fn AAudioStream_getBufferCapacityInFrames(stream: *mut AAudioStream) -> i32;
    fn AAudioStream_setBufferSizeInFrames(stream: *mut AAudioStream, num_frames: i32) -> i32;
    fn AAudioStream_requestStart(stream: *mut AAudioStream) -> i32;
    fn AAudioStream_requestPause(stream: *mut AAudioStream) -> i32;
    fn AAudioStream_requestStop(stream: *mut AAudioStream) -> i32;
    fn AAudioStream_close(stream: *mut AAudioStream) -> i32;
    fn AAudio_convertResultToText(return_code: i32) -> *const c_char;
}

/// Resolves API 28+ `AAudioStreamBuilder_setUsage` / `setContentType` via `dlsym` so
/// API 26–27 devices never hit `UnsatisfiedLinkError` while API 28+ gets proper media routing.
unsafe fn apply_media_attributes_if_available(builder: *mut AAudioStreamBuilder) {
    let set_usage_sym = libc::dlsym(
        libc::RTLD_DEFAULT,
        b"AAudioStreamBuilder_setUsage\0".as_ptr() as *const c_char,
    );
    if !set_usage_sym.is_null() {
        let f: SetIntAttrFn = std::mem::transmute(set_usage_sym);
        f(builder, AAUDIO_USAGE_MEDIA);
    }

    let set_content_sym = libc::dlsym(
        libc::RTLD_DEFAULT,
        b"AAudioStreamBuilder_setContentType\0".as_ptr() as *const c_char,
    );
    if !set_content_sym.is_null() {
        let f: SetIntAttrFn = std::mem::transmute(set_content_sym);
        f(builder, AAUDIO_CONTENT_TYPE_MUSIC);
    }
}

fn result_text(code: i32) -> String {
    unsafe {
        let ptr = AAudio_convertResultToText(code);
        if ptr.is_null() {
            format!("AAudio error {code}")
        } else {
            CStr::from_ptr(ptr).to_string_lossy().into_owned()
        }
    }
}

struct CallbackState {
    fill: Box<dyn FnMut(&mut [f32]) + Send>,
    channels: usize,
    lost: Arc<AtomicBool>,
    closing: AtomicBool,
}

extern "C" fn data_callback(
    _stream: *mut AAudioStream,
    user_data: *mut c_void,
    audio_data: *mut c_void,
    num_frames: i32,
) -> i32 {
    if user_data.is_null() || audio_data.is_null() || num_frames <= 0 {
        return AAUDIO_CALLBACK_RESULT_CONTINUE;
    }
    let state = unsafe { &mut *(user_data as *mut CallbackState) };
    let sample_count = (num_frames as usize).saturating_mul(state.channels);
    let out = unsafe { std::slice::from_raw_parts_mut(audio_data as *mut f32, sample_count) };
    if state.closing.load(Ordering::Acquire) || state.lost.load(Ordering::Acquire) {
        out.fill(0.0);
        return AAUDIO_CALLBACK_RESULT_STOP;
    }
    let res = catch_unwind(AssertUnwindSafe(|| (state.fill)(out)));
    if res.is_err() {
        out.fill(0.0);
        state.lost.store(true, Ordering::Release);
        return AAUDIO_CALLBACK_RESULT_STOP;
    }
    AAUDIO_CALLBACK_RESULT_CONTINUE
}

extern "C" fn error_callback(_stream: *mut AAudioStream, user_data: *mut c_void, _error: i32) {
    if user_data.is_null() {
        return;
    }
    let state = unsafe { &*(user_data as *mut CallbackState) };
    state.lost.store(true, Ordering::Release);
}

pub struct Stream {
    raw: *mut AAudioStream,
    state: *mut CallbackState,
}

// AAudio handles are thread-safe for start/pause/stop/close operations.
unsafe impl Send for Stream {}
unsafe impl Sync for Stream {}

impl Stream {
    pub fn set_paused(&self, paused: bool) {
        if self.raw.is_null() {
            return;
        }
        unsafe {
            if paused {
                let _ = AAudioStream_requestPause(self.raw);
            } else {
                let _ = AAudioStream_requestStart(self.raw);
            }
        }
    }
}

impl Drop for Stream {
    fn drop(&mut self) {
        unsafe {
            let mut already_lost = false;
            if !self.state.is_null() {
                (*self.state).closing.store(true, Ordering::Release);
                already_lost = (*self.state).lost.load(Ordering::Acquire);
            }
            if !self.raw.is_null() {
                // Calling requestStop on an already-disconnected stream during MODE_IN_CALL
                // or car shutdown can stall OEM AAudio HALs.
                if !already_lost {
                    let _ = AAudioStream_requestStop(self.raw);
                }
                // `AAudioStream_close` waits for any active callback invocation to finish.
                let _ = AAudioStream_close(self.raw);
                self.raw = ptr::null_mut();
            }
            if !self.state.is_null() {
                drop(Box::from_raw(self.state));
                self.state = ptr::null_mut();
            }
        }
    }
}

pub fn outputs() -> Vec<(String, String)> {
    vec![("aaudio:default".into(), "Android Audio (AAudio)".into())]
}

pub fn play(
    rate: u32,
    lost: Arc<AtomicBool>,
    fill: impl FnMut(&mut [f32]) + Send + 'static,
) -> Result<Stream, String> {
    let sample_rate = if rate == 44_100 || rate == 48_000 {
        rate
    } else {
        SAMPLE_RATE
    };
    let mut builder: *mut AAudioStreamBuilder = ptr::null_mut();
    let create_rc = unsafe { AAudio_createStreamBuilder(&mut builder) };
    if create_rc != AAUDIO_OK || builder.is_null() {
        return Err(format!("AAudio_createStreamBuilder: {}", result_text(create_rc)));
    }

    let state = Box::into_raw(Box::new(CallbackState {
        fill: Box::new(fill),
        channels: CHANNELS as usize,
        lost,
        closing: AtomicBool::new(false),
    }));

    // ~320 ms buffer capacity gives Bluetooth and Android Auto ample jitter headroom.
    let target_capacity = ((sample_rate as i32).saturating_mul(320)) / 1000;

    let mut raw_stream: *mut AAudioStream = ptr::null_mut();
    let open_rc = unsafe {
        AAudioStreamBuilder_setDirection(builder, AAUDIO_DIRECTION_OUTPUT);
        AAudioStreamBuilder_setSharingMode(builder, AAUDIO_SHARING_MODE_SHARED);
        AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_NONE);
        AAudioStreamBuilder_setFormat(builder, AAUDIO_FORMAT_PCM_FLOAT);
        AAudioStreamBuilder_setChannelCount(builder, CHANNELS as i32);
        AAudioStreamBuilder_setSampleRate(builder, sample_rate as i32);
        AAudioStreamBuilder_setBufferCapacityInFrames(builder, target_capacity);
        apply_media_attributes_if_available(builder);
        AAudioStreamBuilder_setDataCallback(builder, data_callback, state as *mut c_void);
        AAudioStreamBuilder_setErrorCallback(builder, error_callback, state as *mut c_void);
        let rc = AAudioStreamBuilder_openStream(builder, &mut raw_stream);
        let _ = AAudioStreamBuilder_delete(builder);
        rc
    };

    if open_rc != AAUDIO_OK || raw_stream.is_null() {
        unsafe { drop(Box::from_raw(state)) };
        return Err(format!("AAudioStreamBuilder_openStream: {}", result_text(open_rc)));
    }

    unsafe {
        let frames_per_burst = AAudioStream_getFramesPerBurst(raw_stream);
        let cap = AAudioStream_getBufferCapacityInFrames(raw_stream);
        if frames_per_burst > 0 && cap > 0 {
            let desired = frames_per_burst
                .saturating_mul(4)
                .clamp(frames_per_burst, cap);
            let _ = AAudioStream_setBufferSizeInFrames(raw_stream, desired);
        }
    }

    let start_rc = unsafe { AAudioStream_requestStart(raw_stream) };
    if start_rc != AAUDIO_OK {
        unsafe {
            let _ = AAudioStream_close(raw_stream);
            drop(Box::from_raw(state));
        }
        return Err(format!("AAudioStream_requestStart: {}", result_text(start_rc)));
    }

    Ok(Stream {
        raw: raw_stream,
        state,
    })
}
