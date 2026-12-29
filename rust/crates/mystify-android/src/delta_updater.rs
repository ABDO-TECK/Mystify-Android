//! Hardened JNI Binary Delta updater bridge (`MYDT` v1).
//!
//! All entry points:
//! - Wrap execution inside `std::panic::catch_unwind` so Rust panics never unwind across JNI.
//! - Reject NUL bytes, empty paths, and parent-traversal (`..`) components in untrusted paths.
//! - Delegate streaming patch verification & decompression-bomb defense to `mystify-delta`.

use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::path::{Component, Path, PathBuf};

fn validate_safe_path(raw: &str, must_exist: bool) -> Result<PathBuf, String> {
    if raw.trim().is_empty() {
        return Err("path must not be empty".into());
    }
    if raw.contains('\0') {
        return Err("path contains null byte".into());
    }
    let path = PathBuf::from(raw);
    if path
        .components()
        .any(|c| matches!(c, Component::ParentDir))
    {
        return Err("path traversal component ('..') is forbidden".into());
    }
    if must_exist && !path.is_file() {
        return Err("required file does not exist".into());
    }
    Ok(path)
}

fn jni_safe_json(env: &JNIEnv, f: impl FnOnce() -> Result<String, String>) -> jstring {
    let out = match catch_unwind(AssertUnwindSafe(f)) {
        Ok(Ok(json)) => json,
        Ok(Err(msg)) => crate::json_err(msg),
        Err(_) => crate::json_err("native delta engine caught unexpected panic"),
    };
    crate::to_jstring(env, &out)
}

fn read_jstring(env: &mut JNIEnv, value: &JString) -> Result<String, String> {
    env.get_string(value)
        .map(|s| s.into())
        .map_err(|e| format!("invalid JNI string: {e}"))
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeSha256File(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
) -> jstring {
    let raw = read_jstring(&mut env, &path);
    jni_safe_json(&env, || {
        let p = validate_safe_path(&raw?, true)?;
        let (sha256, size) =
            mystify_delta::sha256_file_with_size(&p, mystify_delta::MAX_TARGET_BYTES)?;
        Ok(serde_json::json!({
            "ok": true,
            "sha256": sha256,
            "size": size,
        })
        .to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeInspectDeltaHeader(
    mut env: JNIEnv,
    _class: JClass,
    patch_path: JString,
) -> jstring {
    let raw = read_jstring(&mut env, &patch_path);
    jni_safe_json(&env, || {
        let p = validate_safe_path(&raw?, true)?;
        let header = mystify_delta::inspect_delta_header(&p)?;
        Ok(serde_json::json!({
            "ok": true,
            "version": header.version,
            "base_size": header.base_size,
            "target_size": header.target_size,
            "base_sha256": header.base_sha256,
            "target_sha256": header.target_sha256,
        })
        .to_string())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeApplyDeltaPatch(
    mut env: JNIEnv,
    _class: JClass,
    base_path: JString,
    patch_path: JString,
    out_path: JString,
    expected_patch_sha256: JString,
    expected_target_sha256: JString,
) -> jstring {
    let inputs = (|| -> Result<(String, String, String, String, String), String> {
        Ok((
            read_jstring(&mut env, &base_path)?,
            read_jstring(&mut env, &patch_path)?,
            read_jstring(&mut env, &out_path)?,
            read_jstring(&mut env, &expected_patch_sha256)?,
            read_jstring(&mut env, &expected_target_sha256)?,
        ))
    })();

    jni_safe_json(&env, || {
        let (base_raw, patch_raw, out_raw, exp_patch, exp_target) = inputs?;
        let base = validate_safe_path(&base_raw, true)?;
        let patch = validate_safe_path(&patch_raw, true)?;
        let out = validate_safe_path(&out_raw, false)?;
        if Path::new(&base) == Path::new(&out) || Path::new(&patch) == Path::new(&out) {
            return Err("output path must differ from base and patch paths".into());
        }
        let report = mystify_delta::apply_delta_file(
            &base,
            &patch,
            &out,
            Some(exp_patch.as_str()),
            Some(exp_target.as_str()),
        )?;
        Ok(serde_json::json!({
            "ok": true,
            "base_size": report.base_size,
            "target_size": report.target_size,
            "patch_size": report.patch_size,
            "base_sha256": report.base_sha256,
            "patch_sha256": report.patch_sha256,
            "target_sha256": report.target_sha256,
        })
        .to_string())
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn path_validation_rejects_traversal_and_nul() {
        assert!(validate_safe_path("", false).is_err());
        assert!(validate_safe_path("foo\0bar", false).is_err());
        assert!(validate_safe_path("../secret/app.apk", false).is_err());
        assert!(validate_safe_path("/tmp/a/../b.apk", false).is_err());
        assert!(validate_safe_path("/tmp/nonexistent_mystify_xyz.apk", true).is_err());
        assert!(validate_safe_path("updates/Mystify-0.9.0-beta.1.apk", false).is_ok());
    }
}
