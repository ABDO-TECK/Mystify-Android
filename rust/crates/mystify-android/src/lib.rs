//! JNI bridge between the native Kotlin/Compose Android app and the shared Mystify Rust core.
//!
//! Phase 3 exposes:
//! - Core initialization with Android `filesDir`, Keystore-wrapped AES-256-GCM key, timezone & locale
//! - OAuth 2.0 Device Authorization login flow (start, poll, restore, logout)
//! - Proxy configuration (Auto / Off / HTTP / SOCKS4 / SOCKS5)
//! - PlayPlay v5 decryption self-test
//! - Shared `mystify-player` engine backed by Android AAudio (`libaaudio.so`)
//! - Liked Songs loader + playback, Track URI playback, Queue & transport commands, AudioQuality

use jni::objects::{JByteArray, JClass, JString};
use jni::sys::{jint, jlong, jstring};
use jni::JNIEnv;
use mystify_core::{
    actions, auth,
    catalog::{self, Track, COLLECTION_TRACKS_URI},
    client, login,
    playplay::PlayPlayEngine,
    proxy::{self, ProxySettings},
    spclient::{self, AudioQuality},
    time_zone, user_data, ApiClient, AuthSession, Pathfinder, SpClient, SpotifyError,
};
use mystify_player::{Player, PlayerCommand, PlayerState, RepeatMode, UpcomingSource};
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
            avatar_url: p.avatar.pick(300).or_else(|| p.avatar.best_url()),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
struct TrackJson {
    uri: String,
    title: String,
    artists: String,
    album: String,
    album_uri: String,
    duration_ms: u64,
    art_url: Option<String>,
    playable: bool,
}

impl From<&Track> for TrackJson {
    fn from(t: &Track) -> Self {
        Self {
            uri: t.uri.clone(),
            title: t.title.clone(),
            artists: t.artist_names.clone(),
            album: t.album.as_ref().map(|a| a.name.clone()).unwrap_or_default(),
            album_uri: t.album.as_ref().map(|a| a.uri.clone()).unwrap_or_default(),
            duration_ms: t.duration_ms,
            art_url: t.art.pick(640).or_else(|| t.art.best_url()),
            playable: t.playable,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
struct UpcomingJson {
    index: usize,
    source: String,
    track: TrackJson,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
struct PlayerSnapshotJson {
    has_track: bool,
    now_playing: Option<TrackJson>,
    context_uri: String,
    context_label: String,
    playing: bool,
    paused: bool,
    audio_loading: bool,
    position_ms: u64,
    duration_ms: u64,
    volume: f32,
    shuffle: bool,
    repeat: String,
    format_label: String,
    sample_rate: u32,
    audio_backend: String,
    error: Option<String>,
    can_undo: bool,
    playback_generation: u64,
    upcoming: Vec<UpcomingJson>,
}

fn repeat_label(mode: RepeatMode) -> &'static str {
    match mode {
        RepeatMode::Off => "off",
        RepeatMode::Context => "context",
        RepeatMode::Track => "track",
    }
}

fn source_label(src: UpcomingSource) -> &'static str {
    match src {
        UpcomingSource::UserQueue(_) => "queue",
        UpcomingSource::Context(_) => "context",
        UpcomingSource::SmartShuffle(_) => "smart",
        UpcomingSource::Autoplay(_) => "autoplay",
    }
}

impl From<&PlayerState> for PlayerSnapshotJson {
    fn from(s: &PlayerState) -> Self {
        let upcoming = s
            .upcoming
            .iter()
            .take(40)
            .enumerate()
            .map(|(index, item)| UpcomingJson {
                index,
                source: source_label(item.source).to_string(),
                track: TrackJson::from(&item.track),
            })
            .collect();
        Self {
            has_track: s.now_playing.is_some(),
            now_playing: s.now_playing.as_ref().map(TrackJson::from),
            context_uri: s.context_uri.clone(),
            context_label: s.context_label.clone(),
            playing: s.is_playing(),
            paused: s.paused,
            audio_loading: s.audio_loading,
            position_ms: s.position_ms,
            duration_ms: s.duration_ms,
            volume: s.volume,
            shuffle: s.shuffle,
            repeat: repeat_label(s.repeat).to_string(),
            format_label: s.format_label.clone(),
            sample_rate: s.sample_rate,
            audio_backend: s.audio_backend.to_string(),
            error: s.error.clone(),
            can_undo: s.can_undo,
            playback_generation: s.playback_generation,
            upcoming,
        }
    }
}

struct ActiveAuth {
    _session: AuthSession,
    api: ApiClient,
    profile: actions::UserProfile,
    _product: String,
    _country: String,
    player: Player,
    liked_cache: Vec<Track>,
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

/// Returns the crate version string (`0.3.0-alpha.1` in Phase 3).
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
            "mystify-player".to_string(),
            "aaudio-output".to_string(),
            "queue-engine".to_string(),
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
            format!("Spotify rejected the request (HTTP {status})")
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
    spclient::set_account_free(product.eq_ignore_ascii_case("free"));
    let profile_json = ProfileJson::from(&profile);
    let cache = mystify_core::AudioCache::new(
        user_data::data_dir().join("cache").join("audio"),
        512 * 1024 * 1024,
    );
    let player = Player::spawn_with(session.clone(), cache);

    if let Ok(mut slot) = ACTIVE_AUTH.write() {
        if let Some(prev) = slot.take() {
            prev.player.stop();
        }
        *slot = Some(ActiveAuth {
            _session: session,
            api,
            profile,
            _product: product.clone(),
            _country: country.clone(),
            player,
            liked_cache: Vec::new(),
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
        if let Some(prev) = slot.take() {
            prev.player.stop();
        }
    }
    spclient::reset_format_access();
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

// ---------------------------------------------------------------------------
// Phase 3 Playback & Quick-Play JNI Entry Points

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativePlayerSnapshot(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let snapshot = ACTIVE_AUTH
        .read()
        .ok()
        .and_then(|slot| slot.as_ref().map(|a| a.player.snapshot()))
        .unwrap_or_default();
    let json = PlayerSnapshotJson::from(&*snapshot);
    let out = serde_json::to_string(&json).unwrap_or_else(|_| "{}".to_string());
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeLoadLikedTracks(
    env: JNIEnv,
    _class: JClass,
    limit: jint,
) -> jstring {
    let ctx = ACTIVE_AUTH
        .read()
        .ok()
        .and_then(|slot| slot.as_ref().map(|a| (a.api.clone(), a.profile.username.clone())));
    let Some((api, username)) = ctx else {
        return to_jstring(&env, &json_err("Not signed in"));
    };

    let out = runtime().block_on(async {
        let sp = SpClient::new(api.clone());
        let viewer = (!username.is_empty()).then_some(username.as_str());
        match catalog::load_liked_songs_for(&sp, &api, viewer).await {
            Ok(page) => {
                let total = page.tracks.len();
                let take_n = if limit <= 0 {
                    total
                } else {
                    (limit as usize).min(total)
                };
                let tracks_json: Vec<TrackJson> =
                    page.tracks.iter().take(take_n).map(TrackJson::from).collect();
                if let Ok(mut slot) = ACTIVE_AUTH.write() {
                    if let Some(auth) = slot.as_mut() {
                        auth.liked_cache = page.tracks;
                    }
                }
                serde_json::json!({
                    "ok": true,
                    "total": total,
                    "tracks": tracks_json,
                })
                .to_string()
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativePlayLikedAt(
    env: JNIEnv,
    _class: JClass,
    index: jint,
) -> jstring {
    let out = ACTIVE_AUTH
        .read()
        .ok()
        .and_then(|slot| {
            let auth = slot.as_ref()?;
            if auth.liked_cache.is_empty() {
                return Some(json_err("Liked Songs not loaded"));
            }
            let idx = (index.max(0) as usize).min(auth.liked_cache.len() - 1);
            auth.player.play_context(
                "Liked Songs".to_string(),
                COLLECTION_TRACKS_URI.to_string(),
                auth.liked_cache.clone(),
                idx,
            );
            Some(serde_json::json!({ "ok": true }).to_string())
        })
        .unwrap_or_else(|| json_err("Not signed in"));
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativePlayTrackUri(
    mut env: JNIEnv,
    _class: JClass,
    uri_str: JString,
) -> jstring {
    let uri = match get_string(&mut env, &uri_str) {
        Ok(u) => u.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    if uri.is_empty() {
        return to_jstring(&env, &json_err("Empty track URI"));
    }
    let ctx = ACTIVE_AUTH
        .read()
        .ok()
        .and_then(|slot| slot.as_ref().map(|a| (a.api.clone(), a.player.clone())));
    let Some((api, player)) = ctx else {
        return to_jstring(&env, &json_err("Not signed in"));
    };

    let out = runtime().block_on(async {
        let pf = Pathfinder::new(api);
        match catalog::load_track(&pf, &uri).await {
            Ok(track) => {
                player.play_track(track);
                serde_json::json!({ "ok": true }).to_string()
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativePlayerCommand(
    mut env: JNIEnv,
    _class: JClass,
    action: JString,
    value: jlong,
) -> jstring {
    let cmd_name = match get_string(&mut env, &action) {
        Ok(s) => s,
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let player = ACTIVE_AUTH
        .read()
        .ok()
        .and_then(|slot| slot.as_ref().map(|a| a.player.clone()));
    let Some(player) = player else {
        return to_jstring(&env, &json_err("Not signed in"));
    };

    let ok = match cmd_name.as_str() {
        "toggle" => {
            player.toggle_pause();
            true
        }
        "play" => {
            player.send(PlayerCommand::SetPaused(false));
            true
        }
        "pause" => {
            player.send(PlayerCommand::SetPaused(true));
            true
        }
        "next" => {
            player.next();
            true
        }
        "previous" => {
            player.previous();
            true
        }
        "seek" => {
            player.seek_ms(value.max(0) as u64);
            true
        }
        "volume" => {
            player.set_volume((value.clamp(0, 1000) as f32) / 1000.0);
            true
        }
        "toggle_shuffle" => {
            player.toggle_shuffle();
            true
        }
        "cycle_repeat" => {
            player.cycle_repeat();
            true
        }
        "play_upcoming" => {
            player.play_upcoming(value.max(0) as usize);
            true
        }
        "clear_queue" => {
            player.send(PlayerCommand::ClearQueue);
            true
        }
        "stop" => {
            player.stop();
            true
        }
        _ => false,
    };

    let out = if ok {
        serde_json::json!({ "ok": true }).to_string()
    } else {
        json_err(format!("Unknown player command: {cmd_name}"))
    };
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeSetAudioQuality(
    env: JNIEnv,
    _class: JClass,
    index: jint,
) -> jstring {
    let quality = AudioQuality::from_index(index.max(0) as usize);
    spclient::set_audio_quality(quality);
    let out = serde_json::json!({
        "ok": true,
        "quality_index": quality.index(),
        "label": quality.label(),
    })
    .to_string();
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeGetAudioQuality(
    _env: JNIEnv,
    _class: JClass,
) -> jint {
    spclient::audio_quality().index() as jint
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
        assert_eq!(release_channel("0.3.0-alpha.1"), "alpha");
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
        assert!(parsed.features.contains(&"aaudio-output".to_string()));
        assert!(parsed.features.contains(&"mystify-player".to_string()));
    }

    #[test]
    fn default_player_snapshot_serializes_cleanly() {
        let state = PlayerState::default();
        let json = serde_json::to_string(&PlayerSnapshotJson::from(&state)).unwrap();
        let round: PlayerSnapshotJson = serde_json::from_str(&json).unwrap();
        assert!(!round.has_track);
        assert!(!round.playing);
        assert_eq!(round.repeat, "off");
        assert!(round.upcoming.is_empty());
    }

    #[test]
    fn audio_quality_round_trips_indices() {
        for q in AudioQuality::ALL {
            assert_eq!(AudioQuality::from_index(q.index()), q);
        }
    }

    #[test]
    fn playplay_v5_self_test_passes() {
        playplay_self_test().expect("PlayPlay v5 self-test must pass");
    }
}
