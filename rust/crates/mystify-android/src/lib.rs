//! JNI bridge between the native Kotlin/Compose Android app and the shared Mystify Rust core.
//!
//! Phase 2 exposes:
//! - Core initialization with Android `filesDir`, Keystore-wrapped AES-256-GCM key, timezone & locale
//! - OAuth 2.0 Device Authorization login flow (start, poll, restore, logout)
//! - Proxy configuration (Auto / Off / HTTP / SOCKS4 / SOCKS5)
//! - PlayPlay v5 decryption self-test

use jni::objects::{JByteArray, JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;
use mystify_core::{
    actions, auth, client, login,
    playplay::PlayPlayEngine,
    proxy::{self, ProxySettings},
    time_zone, user_data, ApiClient, AuthSession, SpotifyError,
};
use serde::{Deserialize, Serialize};
use std::path::PathBuf;
use std::sync::{LazyLock, OnceLock, RwLock};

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

#[derive(Debug, Clone, Serialize)]
struct ProfileJson {
    uri: String,
    username: String,
    display_name: String,
    avatar_url: Option<String>,
}

impl From<&actions::UserProfile> for ProfileJson {
    fn from(p: &actions::UserProfile) -> Self {
        Self {
            uri: p.uri.clone(),
            username: p.username.clone(),
            display_name: if p.display_name.is_empty() {
                p.username.clone()
            } else {
                p.display_name.clone()
            },
            avatar_url: p.avatar.best_url(),
        }
    }
}

struct ActiveAuth {
    _session: AuthSession,
    _api: ApiClient,
    _profile: actions::UserProfile,
    _product: String,
    _country: String,
}

static RUNTIME: OnceLock<tokio::runtime::Runtime> = OnceLock::new();
static ACTIVE_AUTH: LazyLock<RwLock<Option<ActiveAuth>>> = LazyLock::new(|| RwLock::new(None));
static ANDROID_TZ: LazyLock<RwLock<Option<String>>> = LazyLock::new(|| RwLock::new(None));

fn runtime() -> &'static tokio::runtime::Runtime {
    RUNTIME.get_or_init(|| {
        tokio::runtime::Builder::new_multi_thread()
            .worker_threads(2)
            .max_blocking_threads(6)
            .enable_all()
            .build()
            .expect("failed creating tokio runtime for mystify-android")
    })
}

fn lookup_android_tz() -> Option<String> {
    ANDROID_TZ.read().ok()?.clone()
}

/// Returns the crate version string (`0.2.0-alpha.1` in Phase 2).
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
            "mystify-proto".to_string(),
            "mystify-core".to_string(),
            "playplay-v5".to_string(),
            "oauth-device-flow".to_string(),
            "android-keystore".to_string(),
            "proxy".to_string(),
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

fn hex_decode(s: &str) -> Result<Vec<u8>, String> {
    if s.len() % 2 != 0 {
        return Err("odd hex length".into());
    }
    let bytes = s.as_bytes();
    (0..bytes.len() / 2)
        .map(|i| {
            let pair = std::str::from_utf8(&bytes[i * 2..i * 2 + 2])
                .map_err(|_| "invalid hex utf8".to_string())?;
            u8::from_str_radix(pair, 16).map_err(|_| "invalid hex byte".to_string())
        })
        .collect()
}

/// Verifies the bundled PlayPlay v5 P-code VM, key schedule, and stream cipher
/// against the upstream reference vector on the current CPU architecture.
pub fn playplay_self_test() -> Result<(), String> {
    let response = hex_decode("0a10000102030405060708090a0b0c0d0e0f120401000000")?;
    let expected_key = hex_decode("b3aca47599dbcc946744cf2d4814f66665b88e63035f09f401000000")?;
    let expected_data = hex_decode(
        "3bd34baac741ef271af190dd480e4a2463c9ebbd1c641c0df536e78130f4ab5d\
         9a536252a40c7bb4e18bdc605752e613402d3244d96af6f13d896b1b87cb2556",
    )?;

    let mut engine = PlayPlayEngine::new().map_err(|e| e.to_string())?;
    let key = engine.derive(&response).map_err(|e| e.to_string())?;
    if key.as_slice() != expected_key.as_slice() {
        return Err("PlayPlay v5 derived key mismatch".into());
    }
    engine.init_cipher(&key).map_err(|e| e.to_string())?;
    let mut data: Vec<u8> = (0..64).map(|i| (i * 3) as u8).collect();
    engine.decrypt(0, &mut data).map_err(|e| e.to_string())?;
    if data != expected_data {
        return Err("PlayPlay v5 decrypted buffer mismatch".into());
    }
    Ok(())
}

fn format_error(err: &SpotifyError) -> String {
    match err {
        SpotifyError::MissingToken => "Not signed in".to_string(),
        SpotifyError::Status { status, .. } if *status == 401 || *status == 403 => {
            format!("Spotify rejected the session (HTTP {status})")
        }
        SpotifyError::Status { status, body } => {
            let snippet: String = body.chars().take(120).collect();
            if snippet.is_empty() {
                format!("HTTP {status}")
            } else {
                format!("HTTP {status}: {snippet}")
            }
        }
        SpotifyError::Http(e) => format!("Network error: {e}"),
        other => other.to_string(),
    }
}

fn json_err(message: impl Into<String>) -> String {
    serde_json::json!({
        "ok": false,
        "error": message.into(),
    })
    .to_string()
}

fn build_active_auth_payload(
    session: AuthSession,
    api: ApiClient,
    profile: actions::UserProfile,
    product: String,
    country: String,
) -> serde_json::Value {
    let profile_json = ProfileJson::from(&profile);
    if let Ok(mut slot) = ACTIVE_AUTH.write() {
        *slot = Some(ActiveAuth {
            _session: session,
            _api: api,
            _profile: profile,
            _product: product.clone(),
            _country: country.clone(),
        });
    }
    serde_json::json!({
        "profile": profile_json,
        "product": product,
        "country": country,
    })
}

async fn finish_session(session: AuthSession) -> Result<serde_json::Value, SpotifyError> {
    let token = session.token().await?;
    let api = ApiClient::from_session(&session);
    let profile = match actions::load_profile(&api).await {
        Ok(p) => p,
        Err(_) => {
            let username = session
                .username()
                .or(login::fetch_current_username(&token).await)
                .unwrap_or_else(|| "spotify-user".into());
            actions::UserProfile {
                uri: format!("spotify:user:{username}"),
                display_name: username.clone(),
                username,
                ..Default::default()
            }
        }
    };
    let (product, country) = actions::account_summary(&api).await.unwrap_or_default();
    Ok(build_active_auth_payload(
        session, api, profile, product, country,
    ))
}

fn to_jstring(env: &JNIEnv, value: &str) -> jstring {
    env.new_string(value)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

fn get_string(env: &mut JNIEnv, input: &JString) -> Result<String, String> {
    env.get_string(input)
        .map(|s| s.into())
        .map_err(|e| format!("invalid JNI string: {e}"))
}

// ---------------------------------------------------------------------------
// JNI Entry Points (`com.mystify.android.core.MystifyNative`)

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

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeInit(
    mut env: JNIEnv,
    _class: JClass,
    data_dir: JString,
    storage_key: JByteArray,
    time_zone_name: JString,
    accept_language: JString,
) -> jstring {
    let result = (|| -> Result<String, String> {
        let dir = get_string(&mut env, &data_dir)?;
        let key_bytes = env
            .convert_byte_array(&storage_key)
            .map_err(|e| format!("invalid storage key bytes: {e}"))?;
        let key: [u8; 32] = key_bytes
            .try_into()
            .map_err(|_| "storage key must be exactly 32 bytes".to_string())?;
        let tz = get_string(&mut env, &time_zone_name).unwrap_or_default();
        let lang = get_string(&mut env, &accept_language).unwrap_or_default();

        #[allow(deprecated)]
        let _ = rustls::crypto::ring::default_provider().install_default();
        user_data::set_data_dir(PathBuf::from(dir));
        login::android_crypto::set_storage_key(key);

        if !tz.trim().is_empty() {
            if let Ok(mut slot) = ANDROID_TZ.write() {
                *slot = Some(tz.trim().to_string());
            }
            time_zone::set_platform_lookup(lookup_android_tz);
        }
        if !lang.trim().is_empty() {
            client::set_accept_language(Some(lang.trim().to_string()));
        }

        // Touch runtime and warm PlayPlay tables off the caller's thread.
        let _ = runtime();
        std::thread::spawn(mystify_core::playplay::preload);

        let has_saved = login::load_stored_session().is_some();
        Ok(serde_json::json!({
            "ok": true,
            "has_saved_session": has_saved,
        })
        .to_string())
    })();

    let out = result.unwrap_or_else(json_err);
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeRestoreSession(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let has_saved = login::load_stored_session().is_some();
    let out = if !has_saved {
        serde_json::json!({
            "ok": false,
            "has_saved_session": false,
            "retryable": false,
            "error": "No saved session",
        })
        .to_string()
    } else {
        let res = runtime().block_on(async {
            let session = AuthSession::from_default().await?;
            finish_session(session).await
        });
        match res {
            Ok(mut payload) => {
                payload["ok"] = serde_json::json!(true);
                payload["has_saved_session"] = serde_json::json!(true);
                payload.to_string()
            }
            Err(err) => {
                let rejected = auth::login_rejected(&err);
                let retryable = !rejected && login::poll_retryable(&err);
                serde_json::json!({
                    "ok": false,
                    "has_saved_session": !rejected,
                    "retryable": retryable,
                    "error": format_error(&err),
                })
                .to_string()
            }
        }
    };
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeStartDeviceLogin(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let out = match runtime().block_on(login::start_device_login(login::DEFAULT_SCOPES)) {
        Ok(code) => serde_json::json!({
            "ok": true,
            "device_code": code.device_code,
            "user_code": code.user_code,
            "verification_uri": code.verification_uri,
            "verification_uri_complete": code.verification_uri_complete,
            "expires_in": code.expires_in,
            "interval": code.interval,
        })
        .to_string(),
        Err(err) => json_err(format_error(&err)),
    };
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativePollDeviceLogin(
    mut env: JNIEnv,
    _class: JClass,
    device_code: JString,
) -> jstring {
    let out = match get_string(&mut env, &device_code) {
        Err(err) => serde_json::json!({
            "status": "error",
            "retryable": false,
            "error": err,
        })
        .to_string(),
        Ok(code) => {
            let poll = runtime().block_on(login::poll_device_token(&code));
            match poll {
                Ok(login::DevicePoll::Pending) => {
                    serde_json::json!({ "status": "pending" }).to_string()
                }
                Ok(login::DevicePoll::SlowDown) => {
                    serde_json::json!({ "status": "slow_down" }).to_string()
                }
                Ok(login::DevicePoll::Expired) => {
                    serde_json::json!({ "status": "expired" }).to_string()
                }
                Ok(login::DevicePoll::Denied) => {
                    serde_json::json!({ "status": "denied" }).to_string()
                }
                Ok(login::DevicePoll::Approved(mut stored)) => {
                    let final_res = runtime().block_on(async {
                        if stored.username.is_none() {
                            stored.username =
                                login::fetch_current_username(&stored.access_token).await;
                        }
                        login::save_stored_session(&stored)?;
                        let session = AuthSession::from_default().await?;
                        finish_session(session).await
                    });
                    match final_res {
                        Ok(mut payload) => {
                            payload["status"] = serde_json::json!("approved");
                            payload.to_string()
                        }
                        Err(err) => serde_json::json!({
                            "status": "error",
                            "retryable": login::poll_retryable(&err),
                            "error": format_error(&err),
                        })
                        .to_string(),
                    }
                }
                Err(err) => serde_json::json!({
                    "status": "error",
                    "retryable": login::poll_retryable(&err),
                    "error": format_error(&err),
                })
                .to_string(),
            }
        }
    };
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeLogout(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    if let Ok(mut slot) = ACTIVE_AUTH.write() {
        *slot = None;
    }
    mystify_core::spclient::reset_format_access();
    let out = match login::logout() {
        Ok(()) => serde_json::json!({ "ok": true }).to_string(),
        Err(err) => json_err(format_error(&err)),
    };
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeGetProxy(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let settings = proxy::current();
    let out = serde_json::to_string(&settings).unwrap_or_else(|_| "{}".to_string());
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeSetProxy(
    mut env: JNIEnv,
    _class: JClass,
    settings_json: JString,
) -> jstring {
    let out = (|| -> Result<String, String> {
        let raw = get_string(&mut env, &settings_json)?;
        let parsed: ProxySettings =
            serde_json::from_str(&raw).map_err(|e| format!("invalid proxy JSON: {e}"))?;
        proxy::set(parsed).map_err(|e| format_error(&e))?;
        Ok(serde_json::json!({ "ok": true }).to_string())
    })()
    .unwrap_or_else(json_err);
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeVerifyPlayPlay(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let out = match playplay_self_test() {
        Ok(()) => serde_json::json!({
            "ok": true,
            "protocol": "PlayPlay v5",
        })
        .to_string(),
        Err(err) => json_err(err),
    };
    to_jstring(&env, &out)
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
        assert_eq!(release_channel("0.2.0-alpha.1"), "alpha");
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
        assert!(parsed.features.contains(&"playplay-v5".to_string()));
        assert!(parsed.features.contains(&"android-keystore".to_string()));
    }

    #[test]
    fn playplay_v5_self_test_passes() {
        playplay_self_test().expect("PlayPlay v5 self-test must pass");
    }
}
