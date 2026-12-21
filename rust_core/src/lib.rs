use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jfloat, JNI_TRUE};
use jni::JNIEnv;
use std::sync::Mutex;

struct WallpaperState {
    video_uri: String,
    is_muted: bool,
    playback_speed: f32,
}

static STATE: Mutex<WallpaperState> = Mutex::new(WallpaperState {
    video_uri: String::new(),
    is_muted: true,
    playback_speed: 1.0,
});

#[no_mangle]
pub extern "system" fn Java_com_framerust_app_RustBridge_setVideoUri(
    mut env: JNIEnv,
    _class: JClass,
    uri: JString,
) {
    if let Ok(rust_str) = env.get_string(&uri) {
        let mut s = STATE.lock().unwrap();
        s.video_uri = rust_str.into();
    }
}

#[no_mangle]
pub extern "system" fn Java_com_framerust_app_RustBridge_getVideoUri<'local>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> JString<'local> {
    let s = STATE.lock().unwrap();
    env.new_string(&s.video_uri).unwrap()
}

#[no_mangle]
pub extern "system" fn Java_com_framerust_app_RustBridge_setMuted(
    _env: JNIEnv,
    _class: JClass,
    muted: jboolean,
) {
    let mut s = STATE.lock().unwrap();
    s.is_muted = muted == JNI_TRUE;
}

#[no_mangle]
pub extern "system" fn Java_com_framerust_app_RustBridge_isMuted(
    _env: JNIEnv,
    _class: JClass,
) -> jboolean {
    let s = STATE.lock().unwrap();
    if s.is_muted { 1 } else { 0 }
}

#[no_mangle]
pub extern "system" fn Java_com_framerust_app_RustBridge_setSpeed(
    _env: JNIEnv,
    _class: JClass,
    speed: jfloat,
) {
    let mut s = STATE.lock().unwrap();
    s.playback_speed = speed.clamp(0.25, 2.0);
}

#[no_mangle]
pub extern "system" fn Java_com_framerust_app_RustBridge_getSpeed(
    _env: JNIEnv,
    _class: JClass,
) -> jfloat {
    let s = STATE.lock().unwrap();
    s.playback_speed
}
