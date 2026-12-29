mod agent_runtime;

use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;

#[no_mangle]
pub extern "system" fn Java_com_avambella_localai_bridge_NativeCore_nativeVersion(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    env.new_string("0.1.0")
        .expect("JNI string allocation")
        .into_raw()
}

/// Returns an empty string for invalid input; otherwise "name\\0arguments".
#[no_mangle]
pub extern "system" fn Java_com_avambella_localai_bridge_NativeCore_nativeParseSlashCommand(
    mut env: JNIEnv,
    _class: JClass,
    input: JString,
) -> jstring {
    let parsed = env
        .get_string(&input)
        .ok()
        .and_then(|value| agent_runtime::parse_slash_command(value.to_str().ok()?));

    let encoded = parsed
        .map(|(name, arguments)| format!("{name}\\0{arguments}"))
        .unwrap_or_default();

    env.new_string(encoded)
        .map(|value| value.into_raw())
        .unwrap_or(std::ptr::null_mut())
}
