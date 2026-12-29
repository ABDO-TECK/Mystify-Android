//! JNI bridge between the native Kotlin/Compose Android app and the shared Mystify Rust core.
//!
//! Phase 1 exposes engine metadata and build channel verification. Subsequent phases will
//! progressively mount `mystify-proto`, `mystify-core`, `mystify-audio`, and `mystify-player`
//! behind this boundary without leaking credentials or blocking the Android UI thread.

use jni::objects::JClass;
use jni::sys::jstring;
use jni::JNIEnv;
use serde::{Deserialize, Serialize};

/// Semantic version reported by the Rust core crate.
pub const CORE_VERSION: &str = env!("CARGO_PKG_VERSION");

/// Metadata snapshot serialized to JSON across the JNI boundary.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct EngineInfo {
    pub version: String,
    pub channel: String,
    pub target_arch: String,
    pub features: Vec<String>,
}

/// Returns the crate version string (`0.1.0-alpha.1` in Phase 1).
pub fn core_version() -> &'static str {
    CORE_VERSION
}

/// Derives the release channel label from the semantic version tag.
pub fn release_channel(version: &str) -> &'static str {
    if version.contains("-alpha") {
        "alpha"
    } else if version.contains("-beta") {
        "beta"
    } else if version.contains("-rc") {
        "rc"
    } else {
        "stable"
    }
}

/// Builds the structured engine metadata payload.
pub fn engine_info() -> EngineInfo {
    EngineInfo {
        version: CORE_VERSION.to_string(),
        channel: release_channel(CORE_VERSION).to_string(),
        target_arch: std::env::consts::ARCH.to_string(),
        features: vec![
            "jni-bridge".to_string(),
            "design-system-ref".to_string(),
        ],
    }
}

/// Serializes [`engine_info`] into a compact JSON string.
pub fn engine_info_json() -> String {
    serde_json::to_string(&engine_info()).unwrap_or_else(|_| {
        format!(
            r#"{{"version":"{CORE_VERSION}","channel":"{}","target_arch":"{}","features":[]}}"#,
            release_channel(CORE_VERSION),
            std::env::consts::ARCH
        )
    })
}

fn to_jstring(env: &JNIEnv, value: &str) -> jstring {
    env.new_string(value)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeCoreVersion(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    to_jstring(&env, core_version())
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeEngineInfoJson(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    to_jstring(&env, &engine_info_json())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn core_version_matches_cargo_pkg() {
        assert_eq!(core_version(), env!("CARGO_PKG_VERSION"));
        assert!(!core_version().is_empty());
    }

    #[test]
    fn channel_detection_covers_all_release_tiers() {
        assert_eq!(release_channel("0.1.0-alpha.1"), "alpha");
        assert_eq!(release_channel("0.9.0-beta.2"), "beta");
        assert_eq!(release_channel("1.0.0-rc.1"), "rc");
        assert_eq!(release_channel("1.0.0"), "stable");
    }

    #[test]
    fn engine_info_json_is_valid() {
        let json = engine_info_json();
        let parsed: EngineInfo = serde_json::from_str(&json).expect("valid EngineInfo JSON");
        assert_eq!(parsed.version, CORE_VERSION);
        assert_eq!(parsed.channel, "alpha");
        assert!(!parsed.target_arch.is_empty());
        assert!(parsed.features.contains(&"jni-bridge".to_string()));
    }
}
