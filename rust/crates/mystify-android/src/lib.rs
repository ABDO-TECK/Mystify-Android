//! JNI bridge between the native Kotlin/Compose Android app and the shared Mystify Rust core.
//!
//! Phase 8 exposes:
//! - Full Mystify Rust core via JNI (Auth, PlayPlay v5, Proxy, AAudio, Player, Catalog, Cache)
//! - Synced Lyrics, Offline Readings (JP/KR/CN), Spotify Canvas
//! - 6/12-band EQ, 8 audio effects, real-time pitch shifter, 32-band FFT visualizer, Sleep Timer & Mix
//! - Offline Downloads (pinned cache + audio export), Local Files, Quick Discover, AI DJ, Friends & What's New
//! - Spotify Connect, Google Cast mDNS/sign-in & UPnP/DLNA/Sonos casting

mod audio_bridge;
mod canvas_bridge;
mod cast_connect_bridge;
mod catalog_bridge;
mod connect_service;
mod connect_wire;
mod delta_updater;
mod jam_bridge;
mod lyrics_bridge;
mod offline_bridge;
mod page_cache;
#[cfg(test)]
mod stress_tests;

use audio_bridge::{EqConfigJson, MixPairConfigJson, TransitionsConfigJson, VisualizerState};
use cast_connect_bridge::CastSessionStatusJson;
use offline_bridge::{DjResponseJson, FriendActivityJson, LocalFilesJson};

use catalog_bridge::{
    AlbumPageJson, ArtistPageJson, HomeJson, LibraryJson, PlaylistPageJson, SearchJson,
    ShowPageJson, TrackJson,
};
use lyrics_bridge::LyricsPayloadJson;
use jni::objects::{JByteArray, JClass, JString};
use jni::sys::{jboolean, jint, jlong, jstring};
use jni::JNIEnv;
use mystify_core::{
    actions::{self, PlaylistPosition, RootlistPosition},
    auth,
    cast::{
        self,
        upnp::{session::UpnpSession, soap::UpnpDevice},
    },
    catalog::{
        self, AlbumPage, ArtistPage, HomeData, LibraryV3, PlaylistPage, Track,
        COLLECTION_TRACKS_URI, LIKED_SONGS_URI,
    },
    client, dj,
    downloads::{OfflineManifest, OfflinePlaylist},
    friends, local_files, login,
    playplay::PlayPlayEngine,
    podcast::{self, ShowPage},
    proxy::{self, ProxySettings},
    releases,
    spclient::{self, AudioQuality},
    time_zone, user_data, util, ApiClient, AuthSession, Pathfinder, SpClient, SpotifyError,
};
use mystify_player::{Blend, Player, PlayerCommand, PlayerState, RepeatMode, UpcomingSource};
use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, AtomicU64, Ordering};
use std::sync::{LazyLock, Mutex, OnceLock, RwLock};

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

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
struct ProfileJson {
    uri: String,
    username: String,
    display_name: String,
    avatar_url: Option<String>,
}

/// Non-secret cached account display metadata so Mystify launches instantly offline.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
struct CachedAccountProfile {
    profile: ProfileJson,
    product: String,
    country: String,
}

fn cached_profile_path() -> PathBuf {
    user_data::data_dir().join("cached_profile.json")
}

fn save_cached_profile(profile: &actions::UserProfile, product: &str, country: &str) {
    let payload = CachedAccountProfile {
        profile: ProfileJson::from(profile),
        product: product.to_string(),
        country: country.to_string(),
    };
    if let Ok(bytes) = serde_json::to_vec(&payload) {
        let _ = std::fs::create_dir_all(user_data::data_dir());
        let _ = std::fs::write(cached_profile_path(), bytes);
    }
}

fn load_cached_profile(fallback_username: &str) -> (actions::UserProfile, String, String) {
    if let Ok(bytes) = std::fs::read(cached_profile_path()) {
        if let Ok(cached) = serde_json::from_slice::<CachedAccountProfile>(&bytes) {
            if !cached.profile.username.is_empty() {
                let avatar = cached.profile.avatar_url.map(|url| catalog::ImageSet {
                    sources: vec![catalog::ImageSource {
                        url,
                        width: Some(300),
                        height: Some(300),
                    }],
                }).unwrap_or_default();
                let profile = actions::UserProfile {
                    uri: if cached.profile.uri.is_empty() {
                        format!("spotify:user:{}", cached.profile.username)
                    } else {
                        cached.profile.uri
                    },
                    display_name: if cached.profile.display_name.is_empty() {
                        cached.profile.username.clone()
                    } else {
                        cached.profile.display_name
                    },
                    username: cached.profile.username,
                    avatar,
                    ..Default::default()
                };
                return (profile, cached.product, cached.country);
            }
        }
    }
    let uname = if fallback_username.is_empty() {
        "spotify-user".to_string()
    } else {
        fallback_username.to_string()
    };
    (
        actions::UserProfile {
            uri: format!("spotify:user:{uname}"),
            display_name: uname.clone(),
            username: uname,
            ..Default::default()
        },
        String::new(),
        String::new(),
    )
}

fn clear_cached_profile() {
    let _ = std::fs::remove_file(cached_profile_path());
}

fn track_from_saved_json(raw: &str) -> Result<Track, String> {
    let v: serde_json::Value = serde_json::from_str(raw).map_err(|e| format!("invalid track json: {e}"))?;
    let uri = v.get("uri").and_then(|x| x.as_str()).unwrap_or("").trim().to_string();
    if uri.is_empty() {
        return Err("Empty track URI".to_string());
    }
    let title = v.get("title").and_then(|x| x.as_str()).unwrap_or("").to_string();
    let artist_names = v.get("artists").and_then(|x| x.as_str()).unwrap_or("").to_string();
    let artist_uri = v.get("artist_uri").and_then(|x| x.as_str()).unwrap_or("").to_string();
    let album_name = v.get("album").and_then(|x| x.as_str()).unwrap_or("").to_string();
    let album_uri = v.get("album_uri").and_then(|x| x.as_str()).unwrap_or("").to_string();
    let duration_ms = v.get("duration_ms").and_then(|x| x.as_u64()).unwrap_or(0);
    let art_url = v.get("art_url").and_then(|x| x.as_str()).filter(|s| !s.is_empty()).map(str::to_string);
    let color = v.get("color").and_then(|x| x.as_u64()).map(|c| c as u32);
    let playable = v.get("playable").and_then(|x| x.as_bool()).unwrap_or(true);
    let explicit = v.get("explicit").and_then(|x| x.as_bool()).unwrap_or(false);

    let artists = if !artist_names.is_empty() {
        vec![catalog::ArtistRef {
            uri: artist_uri,
            name: artist_names.clone(),
        }]
    } else {
        Vec::new()
    };
    let album = if !album_name.is_empty() || !album_uri.is_empty() {
        Some(catalog::AlbumRef {
            uri: album_uri,
            name: album_name,
        })
    } else {
        None
    };
    let art = art_url
        .map(|url| catalog::ImageSet {
            sources: vec![catalog::ImageSource {
                url,
                width: Some(640),
                height: Some(640),
            }],
        })
        .unwrap_or_default();

    Ok(Track {
        uri,
        title,
        artists,
        artist_names,
        album,
        duration_ms,
        art,
        color,
        playable,
        explicit,
        ..Default::default()
    })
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
            avatar_url: catalog_bridge::pick_art(&p.avatar, 300),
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
    #[serde(default)]
    remote_active: bool,
    #[serde(default)]
    remote_device_id: String,
    #[serde(default)]
    remote_device_name: String,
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
            remote_active: false,
            remote_device_id: String::new(),
            remote_device_name: String::new(),
        }
    }
}

fn snapshot_with_remote_overlay(
    local: &PlayerState,
    live: Option<&connect_service::LiveConnectSnapshot>,
    now_epoch_ms: u64,
) -> PlayerSnapshotJson {
    if !local.is_playing() && !local.audio_loading {
        if let Some(remote) = live
            .filter(|l| l.connected)
            .and_then(|l| l.remote_playback.as_ref())
        {
            return PlayerSnapshotJson {
                has_track: true,
                now_playing: Some(TrackJson {
                    uri: remote.track_uri.clone(),
                    title: if remote.title.is_empty() {
                        "Spotify track".to_string()
                    } else {
                        remote.title.clone()
                    },
                    artists: remote.artists.clone(),
                    artist_uri: remote.artist_uri.clone(),
                    album: remote.album.clone(),
                    album_uri: remote.album_uri.clone(),
                    duration_ms: remote.duration_ms,
                    art_url: remote.art_url.clone(),
                    color: None,
                    playable: true,
                    explicit: false,
                    uid: None,
                }),
                context_uri: remote.context_uri.clone(),
                context_label: remote.context_label.clone(),
                playing: remote.is_playing && !remote.is_paused,
                paused: remote.is_paused || !remote.is_playing,
                audio_loading: remote.is_buffering,
                position_ms: remote.interpolated_position_ms(now_epoch_ms),
                duration_ms: remote.duration_ms,
                volume: (remote.volume_percent as f32 / 100.0).clamp(0.0, 1.0),
                shuffle: remote.shuffle,
                repeat: repeat_label(remote.repeat).to_string(),
                format_label: String::new(),
                sample_rate: 0,
                audio_backend: "connect".to_string(),
                error: None,
                can_undo: false,
                playback_generation: 0,
                upcoming: remote
                    .upcoming
                    .iter()
                    .enumerate()
                    .map(|(i, u)| UpcomingJson {
                        index: i,
                        source: if u.from_queue {
                            "queue".to_string()
                        } else {
                            "context".to_string()
                        },
                        track: TrackJson {
                            uri: u.uri.clone(),
                            title: if u.title.is_empty() {
                                "Spotify track".to_string()
                            } else {
                                u.title.clone()
                            },
                            artists: u.artists.clone(),
                            artist_uri: u.artist_uri.clone(),
                            album: u.album.clone(),
                            album_uri: u.album_uri.clone(),
                            duration_ms: u.duration_ms,
                            art_url: u.art_url.clone(),
                            color: None,
                            playable: true,
                            explicit: false,
                            uid: None,
                        },
                    })
                    .collect(),
                remote_active: true,
                remote_device_id: remote.active_device_id.clone(),
                remote_device_name: remote.active_device_name.clone(),
            };
        }
    }
    PlayerSnapshotJson::from(local)
}

struct ActiveAuth {
    _session: AuthSession,
    api: ApiClient,
    profile: actions::UserProfile,
    _product: String,
    _country: String,
    player: Player,
    liked_cache: Vec<Track>,
    context_tracks: HashMap<String, Vec<Track>>,
    track_index: HashMap<String, Track>,
    visualizer: Mutex<VisualizerState>,
    mix_blends: HashMap<String, HashMap<(String, String), Blend>>,
    dj_cursor: Mutex<Option<dj::Cursor>>,
    dj_revision: AtomicU64,
    cast_speakers: Mutex<Vec<cast::Speaker>>,
    upnp_devices: Mutex<Vec<UpnpDevice>>,
    upnp_session: tokio::sync::Mutex<Option<UpnpSession>>,
    connect: connect_service::ConnectHandle,
}

fn live_connect_snapshot() -> Option<connect_service::LiveConnectSnapshot> {
    ACTIVE_AUTH
        .read()
        .ok()
        .and_then(|slot| slot.as_ref().map(|a| a.connect.snapshot()))
}

const MAX_CONTEXT_CACHE: usize = 24;
const MAX_TRACK_INDEX: usize = 4000;

fn auth_snapshot() -> Option<(ApiClient, String, Player)> {
    ACTIVE_AUTH
        .read()
        .ok()
        .and_then(|slot| {
            slot.as_ref()
                .map(|a| (a.api.clone(), a.profile.username.clone(), a.player.clone()))
        })
}

fn remember_tracks_in(auth: &mut ActiveAuth, tracks: &[Track]) {
    if auth.track_index.len() + tracks.len() > MAX_TRACK_INDEX {
        auth.track_index.clear();
    }
    for t in tracks {
        if !t.uri.is_empty() {
            auth.track_index.insert(t.uri.clone(), t.clone());
        }
    }
}

fn remember_context_in(auth: &mut ActiveAuth, context_uri: &str, tracks: &[Track]) {
    if context_tracks_key_is_liked(context_uri) {
        auth.liked_cache = tracks.to_vec();
    }
    if auth.context_tracks.len() >= MAX_CONTEXT_CACHE && !auth.context_tracks.contains_key(context_uri) {
        if let Some(evict) = auth.context_tracks.keys().next().cloned() {
            auth.context_tracks.remove(&evict);
        }
    }
    auth.context_tracks
        .insert(context_uri.to_string(), tracks.to_vec());
    remember_tracks_in(auth, tracks);
}

fn context_tracks_key_is_liked(uri: &str) -> bool {
    uri == COLLECTION_TRACKS_URI || uri == LIKED_SONGS_URI || uri == "liked"
}

fn remember_context(context_uri: &str, tracks: &[Track]) {
    if let Ok(mut slot) = ACTIVE_AUTH.write() {
        if let Some(auth) = slot.as_mut() {
            remember_context_in(auth, context_uri, tracks);
        }
    }
}

fn remember_tracks(tracks: &[Track]) {
    if let Ok(mut slot) = ACTIVE_AUTH.write() {
        if let Some(auth) = slot.as_mut() {
            remember_tracks_in(auth, tracks);
        }
    }
}

fn remember_home_tracks(home: &HomeData) {
    let tracks: Vec<Track> = home
        .sections
        .iter()
        .flat_map(|s| s.cards.iter().filter_map(|c| c.track.clone()))
        .collect();
    if !tracks.is_empty() {
        remember_tracks(&tracks);
    }
}

fn parse_string_list(raw: &str) -> Result<Vec<String>, String> {
    serde_json::from_str::<Vec<String>>(raw).map_err(|e| format!("invalid JSON string array: {e}"))
}

fn is_track_like_uri(uri: &str) -> bool {
    uri.starts_with("spotify:track:")
        || uri.starts_with("spotify:episode:")
        || mystify_core::local_files::is_local_uri(uri)
}

static RUNTIME: OnceLock<tokio::runtime::Runtime> = OnceLock::new();
static ACTIVE_AUTH: LazyLock<RwLock<Option<ActiveAuth>>> = LazyLock::new(|| RwLock::new(None));
static ANDROID_TZ: LazyLock<RwLock<Option<String>>> = LazyLock::new(|| RwLock::new(None));
static LAST_ACCEPT_LANGUAGE: LazyLock<RwLock<Option<String>>> = LazyLock::new(|| RwLock::new(None));
static PRIVATE_SESSION: AtomicBool = AtomicBool::new(false);

fn should_clear_page_cache_on_language_change(prev: Option<&str>, next: &str) -> bool {
    let norm_next = next.trim().to_ascii_lowercase();
    if norm_next.is_empty() {
        return false;
    }
    match prev.map(|p| p.trim().to_ascii_lowercase()).filter(|p| !p.is_empty()) {
        Some(norm_prev) => norm_prev != norm_next,
        None => false,
    }
}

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

/// Returns the crate version string (`0.8.0-alpha.1` in Phase 8).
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
            "page-cache".to_string(),
            "catalog-browse".to_string(),
            "library-actions".to_string(),
            "synced-lyrics".to_string(),
            "offline-readings".to_string(),
            "spotify-canvas".to_string(),
            "equalizer-12band".to_string(),
            "audio-effects-8".to_string(),
            "pitch-shifter".to_string(),
            "fft-visualizer".to_string(),
            "sleep-timer".to_string(),
            "mix-transitions".to_string(),
            "offline-downloads".to_string(),
            "audio-export".to_string(),
            "local-files".to_string(),
            "quick-discover".to_string(),
            "ai-dj".to_string(),
            "friends-activity".to_string(),
            "whats-new".to_string(),
            "spotify-connect".to_string(),
            "google-cast".to_string(),
            "upnp-dlna-sonos".to_string(),
            "css-themes".to_string(),
            "plugins-sandbox".to_string(),
            "i18n-12".to_string(),
            "crash-reporter".to_string(),
            "binary-delta-updater".to_string(),
            "agsl-liquid-glass".to_string(),
            "home-widget".to_string(),
            "quick-settings-tile".to_string(),
            "adaptive-tablet".to_string(),
            "android-auto".to_string(),
            "wsola-pitch-shifter".to_string(),
            "spotify-jam".to_string(),
            "lyrics-sung-motion".to_string(),
            "liked-songs-menu".to_string(),
            "incremental-offline-sync".to_string(),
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
    let _rt_guard = runtime().enter();
    let connect = connect_service::ConnectHandle::spawn_with_privacy(
        session.clone(),
        api.clone(),
        player.clone(),
        PRIVATE_SESSION.load(Ordering::Relaxed),
    );
    let warm_api = api.clone();
    runtime().spawn(async move {
        spclient::SpClient::new(warm_api).warm_up().await;
    });
    drop(_rt_guard);

    if let Ok(mut slot) = ACTIVE_AUTH.write() {
        if let Some(prev) = slot.take() {
            prev.connect.close();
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
            context_tracks: HashMap::new(),
            track_index: HashMap::new(),
            visualizer: audio_bridge::new_visualizer(),
            mix_blends: HashMap::new(),
            dj_cursor: Mutex::new(None),
            dj_revision: AtomicU64::new(0),
            cast_speakers: Mutex::new(Vec::new()),
            upnp_devices: Mutex::new(Vec::new()),
            upnp_session: tokio::sync::Mutex::new(None),
            connect,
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
    save_cached_profile(&profile, &product, &country);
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
    let out = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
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
            let trimmed_lang = lang.trim();
            if !trimmed_lang.is_empty() {
                let mut should_clear = false;
                if let Ok(mut slot) = LAST_ACCEPT_LANGUAGE.write() {
                    should_clear = should_clear_page_cache_on_language_change(
                        slot.as_deref(),
                        trimmed_lang,
                    );
                    *slot = Some(trimmed_lang.to_string());
                }
                if should_clear {
                    page_cache::clear_all();
                }
                client::set_accept_language(Some(trimmed_lang.to_string()));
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

        result.unwrap_or_else(json_err)
    }))
    .unwrap_or_else(|_| json_err("Internal panic during nativeInit"));

    to_jstring(&env, &out)
}

fn should_reuse_live_auth(live_username: &str, stored_username: Option<&str>) -> bool {
    match stored_username.map(str::trim).filter(|s| !s.is_empty()) {
        Some(stored) => live_username.trim().eq_ignore_ascii_case(stored),
        None => !live_username.trim().is_empty(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeRestoreSession(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let out = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let Some(stored) = login::load_stored_session() else {
            return serde_json::json!({
                "ok": false,
                "has_saved_session": false,
                "retryable": false,
                "error": "No saved session",
            })
            .to_string();
        };

        // Reuse the live ActiveAuth if the same account is already running so returning
        // from Android Auto or a phone call never tears down Player / AAudio / Connect.
        let reused_payload = ACTIVE_AUTH.read().ok().and_then(|slot| {
            let auth = slot.as_ref()?;
            if !should_reuse_live_auth(&auth.profile.username, stored.username.as_deref()) {
                return None;
            }
            Some(serde_json::json!({
                "ok": true,
                "has_saved_session": true,
                "offline_capable": true,
                "reused": true,
                "profile": ProfileJson::from(&auth.profile),
                "product": auth._product.clone(),
                "country": auth._country.clone(),
            }))
        });
        if let Some(payload) = reused_payload {
            return payload.to_string();
        }

        // Offline-first: activate the saved session immediately (< 5ms, zero network RTT)
        // so downloaded playlists and local files work cleanly with no internet connection.
        let offline_session = AuthSession::saved()
            .unwrap_or_else(|| AuthSession::from_stored_offline(stored));
        let fallback_user = offline_session.username().unwrap_or_default();
        let (profile, product, country) = load_cached_profile(&fallback_user);
        let api = ApiClient::from_session(&offline_session);
        let mut payload = build_active_auth_payload(
            offline_session.clone(),
            api.clone(),
            profile,
            product,
            country,
        );

        // Silently refresh token & display profile in the background when online.
        runtime().spawn(async move {
            if let Ok(token) = offline_session.token().await {
                if offline_session.username().is_none() {
                    if let Some(username) = login::fetch_current_username(&token).await {
                        if let Some(mut persisted) = login::load_stored_session() {
                            if persisted.username.is_none() {
                                persisted.username = Some(username);
                                let _ = login::save_stored_session(&persisted);
                            }
                        }
                    }
                }
                if let Ok(fresh_profile) = actions::load_profile(&api).await {
                    let (fresh_product, fresh_country) =
                        actions::account_summary(&api).await.unwrap_or_default();
                    save_cached_profile(&fresh_profile, &fresh_product, &fresh_country);
                    spclient::set_account_free(fresh_product.eq_ignore_ascii_case("free"));
                    if let Ok(mut slot) = ACTIVE_AUTH.write() {
                        if let Some(auth) = slot.as_mut() {
                            auth.profile = fresh_profile;
                            auth._product = fresh_product;
                            auth._country = fresh_country;
                        }
                    }
                }
            }
        });

        payload["ok"] = serde_json::json!(true);
        payload["has_saved_session"] = serde_json::json!(true);
        payload["offline_capable"] = serde_json::json!(true);
        payload.to_string()
    }))
    .unwrap_or_else(|_| json_err("Internal restore error"));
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
    let mut prev_user = None;
    let mut prev_upnp = None;
    if let Ok(mut slot) = ACTIVE_AUTH.write() {
        if let Some(prev) = slot.take() {
            prev_user = Some(prev.profile.username);
            prev.connect.close();
            prev.player.stop();
            prev_upnp = Some(prev.upnp_session);
        }
    }
    if let Some(session_mutex) = prev_upnp {
        let _ = runtime().block_on(async move {
            if let Some(mut s) = session_mutex.lock().await.take() {
                let _ = s.stop().await;
            }
        });
    }
    if let Some(user) = prev_user {
        page_cache::clear_account(&user);
    }
    page_cache::clear_all();
    clear_cached_profile();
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
    let out = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let snapshot = ACTIVE_AUTH
            .read()
            .ok()
            .and_then(|slot| slot.as_ref().map(|a| a.player.snapshot()))
            .unwrap_or_default();
        let live = live_connect_snapshot();
        let now_epoch_ms = std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .map(|d| d.as_millis() as u64)
            .unwrap_or(0);
        let json = snapshot_with_remote_overlay(&snapshot, live.as_ref(), now_epoch_ms);
        serde_json::to_string(&json).unwrap_or_else(|_| "{}".to_string())
    }))
    .unwrap_or_else(|_| "{}".to_string());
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
    let out = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let uri = match get_string(&mut env, &uri_str) {
            Ok(u) => u.trim().to_string(),
            Err(e) => return json_err(e),
        };
        if uri.is_empty() {
            return json_err("Empty track URI");
        }
        let ctx = ACTIVE_AUTH.read().ok().and_then(|slot| {
            let a = slot.as_ref()?;
            let cached = a.track_index.get(&uri).cloned();
            Some((a.api.clone(), a.player.clone(), cached))
        });
        let Some((api, player, cached_track)) = ctx else {
            return json_err("Not signed in");
        };

        if let Some(track) = cached_track {
            player.play_track(track);
            return serde_json::json!({ "ok": true }).to_string();
        }

        // Check saved offline playlists before making a network call.
        let offline_track = OfflineManifest::load_default()
            .playlists
            .values()
            .flat_map(|p| p.tracks.iter())
            .find(|t| t.uri == uri)
            .cloned();
        if let Some(track) = offline_track {
            player.play_track(track);
            return serde_json::json!({ "ok": true }).to_string();
        }

        runtime().block_on(async {
            let pf = Pathfinder::new(api);
            match catalog::load_track(&pf, &uri).await {
                Ok(track) => {
                    player.play_track(track);
                    serde_json::json!({ "ok": true }).to_string()
                }
                Err(err) => json_err(format_error(&err)),
            }
        })
    }))
    .unwrap_or_else(|_| json_err("Internal playback error"));
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativePlayerCommand(
    mut env: JNIEnv,
    _class: JClass,
    action: JString,
    value: jlong,
) -> jstring {
    let out = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let cmd_name = match get_string(&mut env, &action) {
            Ok(s) => s,
            Err(e) => return json_err(e),
        };
        let player = ACTIVE_AUTH
            .read()
            .ok()
            .and_then(|slot| slot.as_ref().map(|a| a.player.clone()));
        let Some(player) = player else {
            return json_err("Not signed in");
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
            "sleep_gain" => {
                player.send(PlayerCommand::SetSleepGain(
                    (value.clamp(0, 1000) as f32) / 1000.0,
                ));
                true
            }
            "sleep_at_end" => {
                player.send(PlayerCommand::SleepAtEnd(value != 0));
                true
            }
            "keep_queue" => {
                player.send(PlayerCommand::SetKeepQueue(value != 0));
                true
            }
            "stop_mix_preview" => {
                player.send(PlayerCommand::StopMixPreview);
                true
            }
            "stop" => {
                player.stop();
                true
            }
            _ => false,
        };

        if ok {
            serde_json::json!({ "ok": true }).to_string()
        } else {
            json_err(format!("Unknown player command: {cmd_name}"))
        }
    }))
    .unwrap_or_else(|_| json_err("Internal player command error"));
    to_jstring(&env, &out)
}

fn load_context_tracks_for_uri(ctx_uri: &str, allow_network: bool) -> Option<Vec<Track>> {
    let trimmed = ctx_uri.trim();
    if trimmed.is_empty() {
        return None;
    }
    let is_liked = context_tracks_key_is_liked(trimmed);
    let key = if is_liked {
        COLLECTION_TRACKS_URI.to_string()
    } else {
        trimmed.to_string()
    };

    let (cached_mem, api, username) = {
        let Ok(slot) = ACTIVE_AUTH.read() else {
            return None;
        };
        let Some(auth) = slot.as_ref() else {
            return None;
        };
        let mem = auth.context_tracks.get(&key).cloned().or_else(|| {
            if is_liked && !auth.liked_cache.is_empty() {
                Some(auth.liked_cache.clone())
            } else {
                None
            }
        });
        (mem, auth.api.clone(), auth.profile.username.clone())
    };
    if let Some(tracks) = cached_mem.filter(|t| !t.is_empty()) {
        return Some(tracks);
    }

    // 1. Offline manifest fallback
    let offline = OfflineManifest::load_default();
    if let Some(saved) = offline.get(&key).or_else(|| offline.get(trimmed)) {
        if !saved.tracks.is_empty() {
            remember_context(&key, &saved.tracks);
            return Some(saved.tracks.clone());
        }
    }

    // 2. Disk page_cache fallback (survives cold starts!)
    let disk_tracks: Option<Vec<Track>> = if is_liked {
        page_cache::load::<PlaylistPage>(&username, "playlist:liked").map(|p| p.tracks)
    } else if key.starts_with("spotify:playlist:") {
        page_cache::load::<PlaylistPage>(&username, &format!("playlist:{key}")).map(|p| p.tracks)
    } else if key.starts_with("spotify:album:") {
        page_cache::load::<AlbumPage>(&username, &format!("album:{key}")).map(|p| p.tracks)
    } else if key.starts_with("spotify:artist:") {
        page_cache::load::<ArtistPage>(&username, &format!("artist:{key}")).map(|p| p.top_tracks)
    } else if key.starts_with("spotify:show:") {
        page_cache::load::<ShowPage>(&username, &format!("show:{key}:0:40"))
            .map(|p| p.episodes.iter().map(|e| e.as_track()).collect())
    } else {
        None
    };
    if let Some(tracks) = disk_tracks.filter(|t| !t.is_empty()) {
        remember_context(&key, &tracks);
        return Some(tracks);
    }

    // 3. Bounded online Pathfinder fetch fallback
    if !allow_network || !key.starts_with("spotify:") {
        return None;
    }
    let fetched: Option<Vec<Track>> = runtime().block_on(async {
        let timeout_dur = std::time::Duration::from_secs(6);
        let viewer = (!username.is_empty()).then_some(username.as_str());
        if is_liked {
            let sp = SpClient::new(api.clone());
            tokio::time::timeout(timeout_dur, catalog::load_liked_songs_for(&sp, &api, viewer))
                .await
                .ok()?
                .ok()
                .map(|p| p.tracks)
        } else if key.starts_with("spotify:playlist:") {
            let sp = SpClient::new(api.clone());
            tokio::time::timeout(timeout_dur, catalog::load_playlist_for(&sp, &api, &key, viewer))
                .await
                .ok()?
                .ok()
                .map(|p| p.tracks)
        } else if key.starts_with("spotify:album:") {
            let pf = Pathfinder::new(api.clone());
            tokio::time::timeout(timeout_dur, catalog::load_album(&pf, &key))
                .await
                .ok()?
                .ok()
                .map(|p| p.tracks)
        } else if key.starts_with("spotify:artist:") {
            let pf = Pathfinder::new(api.clone());
            tokio::time::timeout(timeout_dur, catalog::load_artist(&pf, &key))
                .await
                .ok()?
                .ok()
                .map(|p| p.top_tracks)
        } else {
            None
        }
    });
    if let Some(tracks) = fetched.filter(|t| !t.is_empty()) {
        remember_context(&key, &tracks);
        return Some(tracks);
    }
    None
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeResumeSavedPlayback(
    mut env: JNIEnv,
    _class: JClass,
    track_json: JString,
    context_uri: JString,
    context_label: JString,
    position_ms: jlong,
    shuffle: jboolean,
    repeat: JString,
    auto_play: jboolean,
) -> jstring {
    let out = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let raw_track = match get_string(&mut env, &track_json) {
            Ok(s) => s,
            Err(e) => return json_err(e),
        };
        let track = match track_from_saved_json(&raw_track) {
            Ok(t) => t,
            Err(e) => return json_err(e),
        };
        let ctx_uri = get_string(&mut env, &context_uri).unwrap_or_default().trim().to_string();
        let ctx_label = get_string(&mut env, &context_label).unwrap_or_default();
        let rep = get_string(&mut env, &repeat).unwrap_or_else(|_| "off".to_string());

        let player = {
            let Ok(slot) = ACTIVE_AUTH.read() else {
                return json_err("Not signed in");
            };
            let Some(auth) = slot.as_ref() else {
                return json_err("Not signed in");
            };
            auth.player.clone()
        };

        let repeat_mode = match rep.as_str() {
            "context" => RepeatMode::Context,
            "track" => RepeatMode::Track,
            _ => RepeatMode::Off,
        };
        player.set_shuffle(shuffle != 0);
        player.set_repeat(repeat_mode);

        let context_tracks = if !ctx_uri.is_empty() {
            load_context_tracks_for_uri(&ctx_uri, true)
        } else {
            None
        };
        if let Some(tracks) = context_tracks {
            if !tracks.is_empty() {
                let start_idx = tracks
                    .iter()
                    .position(|t| t.uri == track.uri)
                    .unwrap_or(0);
                let resolved_key = if context_tracks_key_is_liked(&ctx_uri) {
                    COLLECTION_TRACKS_URI.to_string()
                } else {
                    ctx_uri.clone()
                };
                remember_context(&resolved_key, &tracks);
                player.play_context(ctx_label, resolved_key, tracks, start_idx);
            } else {
                player.play_track(track);
            }
        } else {
            player.play_track(track);
        }

        if position_ms > 1_000 {
            player.seek_ms(position_ms as u64);
        }
        if auto_play == 0 {
            player.send(PlayerCommand::SetPaused(true));
        }

        serde_json::json!({ "ok": true }).to_string()
    }))
    .unwrap_or_else(|_| json_err("Internal resume error"));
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

// ---------------------------------------------------------------------------
// Phase 4 Catalog Browsing, Disk Cache, Context Playback & Account Actions

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeLoadHome(
    mut env: JNIEnv,
    _class: JClass,
    facet: JString,
    use_cache: jboolean,
) -> jstring {
    let facet = get_string(&mut env, &facet).unwrap_or_default();
    let Some((api, username, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let cache_key = format!("home:{facet}");
    if use_cache != 0 {
        if let Some(cached) = page_cache::load::<HomeData>(&username, &cache_key) {
            remember_home_tracks(&cached);
            let dto = HomeJson::from_data(&cached, true);
            let out = serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()));
            return to_jstring(&env, &out);
        }
        return to_jstring(
            &env,
            &serde_json::json!({ "ok": false, "cache_miss": true }).to_string(),
        );
    }

    let out = runtime().block_on(async {
        let pf = Pathfinder::new(api);
        match catalog::load_home(&pf, &facet).await {
            Ok(data) => {
                page_cache::save(&username, &cache_key, &data);
                remember_home_tracks(&data);
                let dto = HomeJson::from_data(&data, false);
                serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()))
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeSearch(
    mut env: JNIEnv,
    _class: JClass,
    query: JString,
) -> jstring {
    let query = match get_string(&mut env, &query) {
        Ok(q) => q.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    if query.is_empty() {
        return to_jstring(&env, &json_err("Empty search query"));
    }
    let Some((api, _, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };

    let out = runtime().block_on(async {
        let pf = Pathfinder::new(api);
        match catalog::load_search(&pf, &query).await {
            Ok(data) => {
                remember_tracks(&data.tracks);
                if let Some(catalog::TopResult::Track(ref t)) = data.top {
                    remember_tracks(std::slice::from_ref(t));
                }
                let dto = SearchJson::from(&data);
                serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()))
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeLoadLibrary(
    env: JNIEnv,
    _class: JClass,
    use_cache: jboolean,
) -> jstring {
    let Some((api, username, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let cache_key = "library:v3";
    if use_cache != 0 {
        if let Some(cached) = page_cache::load::<LibraryV3>(&username, cache_key) {
            let dto = LibraryJson::from_data(&cached, true);
            let out = serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()));
            return to_jstring(&env, &out);
        }
        return to_jstring(
            &env,
            &serde_json::json!({ "ok": false, "cache_miss": true }).to_string(),
        );
    }

    let out = runtime().block_on(async {
        let pf = Pathfinder::new(api);
        let viewer = (!username.is_empty()).then_some(username.as_str());
        match catalog::load_library_v3(&pf, viewer).await {
            Ok(data) => {
                page_cache::save(&username, cache_key, &data);
                let dto = LibraryJson::from_data(&data, false);
                serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()))
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeLoadAlbum(
    mut env: JNIEnv,
    _class: JClass,
    uri: JString,
    use_cache: jboolean,
) -> jstring {
    let uri = match get_string(&mut env, &uri) {
        Ok(u) => u.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let Some((api, username, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let cache_key = format!("album:{uri}");
    if use_cache != 0 {
        if let Some(cached) = page_cache::load::<AlbumPage>(&username, &cache_key) {
            remember_context(&cached.uri, &cached.tracks);
            let dto = AlbumPageJson::from_page(&cached, true);
            let out = serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()));
            return to_jstring(&env, &out);
        }
        return to_jstring(
            &env,
            &serde_json::json!({ "ok": false, "cache_miss": true }).to_string(),
        );
    }

    let out = runtime().block_on(async {
        let pf = Pathfinder::new(api);
        match catalog::load_album(&pf, &uri).await {
            Ok(page) => {
                page_cache::save(&username, &cache_key, &page);
                remember_context(&page.uri, &page.tracks);
                let dto = AlbumPageJson::from_page(&page, false);
                serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()))
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeLoadPlaylist(
    mut env: JNIEnv,
    _class: JClass,
    uri: JString,
    use_cache: jboolean,
) -> jstring {
    let uri = match get_string(&mut env, &uri) {
        Ok(u) => u.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let Some((api, username, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let is_liked = context_tracks_key_is_liked(&uri);
    let cache_key = if is_liked {
        "playlist:liked".to_string()
    } else {
        format!("playlist:{uri}")
    };
    let context_key = if is_liked {
        COLLECTION_TRACKS_URI.to_string()
    } else {
        uri.clone()
    };

    if use_cache != 0 {
        if let Some(cached) = page_cache::load::<PlaylistPage>(&username, &cache_key) {
            remember_context(&context_key, &cached.tracks);
            let dto = PlaylistPageJson::from_page(&cached, &username, true);
            let out = serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()));
            return to_jstring(&env, &out);
        }
        return to_jstring(
            &env,
            &serde_json::json!({ "ok": false, "cache_miss": true }).to_string(),
        );
    }

    let out = runtime().block_on(async {
        let sp = SpClient::new(api.clone());
        let viewer = (!username.is_empty()).then_some(username.as_str());
        let res = if is_liked {
            catalog::load_liked_songs_for(&sp, &api, viewer).await
        } else {
            catalog::load_playlist_for(&sp, &api, &uri, viewer).await
        };
        match res {
            Ok(page) => {
                page_cache::save(&username, &cache_key, &page);
                remember_context(&context_key, &page.tracks);
                let dto = PlaylistPageJson::from_page(&page, &username, false);
                serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()))
            }
            Err(err) => {
                let offline = OfflineManifest::load_default();
                if let Some(saved) = offline.get(&context_key).or_else(|| offline.get(&uri)) {
                    let page = saved.to_page();
                    remember_context(&context_key, &page.tracks);
                    let dto = PlaylistPageJson::from_page(&page, &username, true);
                    serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()))
                } else {
                    json_err(format_error(&err))
                }
            }
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeLoadArtist(
    mut env: JNIEnv,
    _class: JClass,
    uri: JString,
    use_cache: jboolean,
) -> jstring {
    let uri = match get_string(&mut env, &uri) {
        Ok(u) => u.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let Some((api, username, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let cache_key = format!("artist:{uri}");
    if use_cache != 0 {
        if let Some(cached) = page_cache::load::<ArtistPage>(&username, &cache_key) {
            remember_context(&cached.uri, &cached.top_tracks);
            let dto = ArtistPageJson::from_page(&cached, true);
            let out = serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()));
            return to_jstring(&env, &out);
        }
        return to_jstring(
            &env,
            &serde_json::json!({ "ok": false, "cache_miss": true }).to_string(),
        );
    }

    let out = runtime().block_on(async {
        let pf = Pathfinder::new(api);
        match catalog::load_artist(&pf, &uri).await {
            Ok(page) => {
                page_cache::save(&username, &cache_key, &page);
                remember_context(&page.uri, &page.top_tracks);
                let dto = ArtistPageJson::from_page(&page, false);
                serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()))
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeLoadShow(
    mut env: JNIEnv,
    _class: JClass,
    uri: JString,
    offset: jint,
    limit: jint,
    use_cache: jboolean,
) -> jstring {
    let uri = match get_string(&mut env, &uri) {
        Ok(u) => u.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let Some((api, username, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let off = offset.max(0) as u64;
    let lim = if limit <= 0 { 40u64 } else { limit as u64 };
    let cache_key = format!("show:{uri}:{off}:{lim}");
    if use_cache != 0 {
        if let Some(cached) = page_cache::load::<ShowPage>(&username, &cache_key) {
            let tracks: Vec<Track> = cached.episodes.iter().map(|e| e.as_track()).collect();
            remember_context(&cached.show.uri, &tracks);
            let dto = ShowPageJson::from_page(&cached, true);
            let out = serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()));
            return to_jstring(&env, &out);
        }
        return to_jstring(
            &env,
            &serde_json::json!({ "ok": false, "cache_miss": true }).to_string(),
        );
    }

    let out = runtime().block_on(async {
        let pf = Pathfinder::new(api);
        match podcast::load_show(&pf, &uri, off, lim).await {
            Ok(page) => {
                if off == 0 {
                    page_cache::save(&username, &cache_key, &page);
                }
                let tracks: Vec<Track> = page.episodes.iter().map(|e| e.as_track()).collect();
                remember_context(&page.show.uri, &tracks);
                let dto = ShowPageJson::from_page(&page, false);
                serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()))
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativePlayContext(
    mut env: JNIEnv,
    _class: JClass,
    context_uri: JString,
    label: JString,
    index: jint,
) -> jstring {
    let out = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let uri = match get_string(&mut env, &context_uri) {
            Ok(u) => u.trim().to_string(),
            Err(e) => return json_err(e),
        };
        let label = get_string(&mut env, &label).unwrap_or_default();
        let key = if context_tracks_key_is_liked(&uri) {
            COLLECTION_TRACKS_URI.to_string()
        } else {
            uri.clone()
        };

        let tracks = load_context_tracks_for_uri(&key, true);
        ACTIVE_AUTH
            .read()
            .ok()
            .and_then(|slot| {
                let auth = slot.as_ref()?;
                let tracks = tracks?;
                if tracks.is_empty() {
                    return Some(json_err("Context has no playable tracks"));
                }
                let idx = (index.max(0) as usize).min(tracks.len() - 1);
                let ctx_label = if label.is_empty() {
                    key.clone()
                } else {
                    label
                };
                let bg_api = auth.api.clone();
                let bg_player = auth.player.clone();
                let bg_key = key.clone();
                auth.player.play_context(ctx_label, key, tracks, idx);
                // Upstream Mystify v0.10.1 (#180): load artist discography in background so playback
                // continues past the initial top 10 tracks.
                if bg_key.starts_with("spotify:artist:") {
                    runtime().spawn(async move {
                        let pf = Pathfinder::new(bg_api);
                        let Ok(Ok(artist)) = tokio::time::timeout(
                            std::time::Duration::from_secs(8),
                            catalog::load_artist(&pf, &bg_key),
                        )
                        .await
                        else {
                            return;
                        };
                        let album_uris: Vec<String> = artist
                            .albums
                            .iter()
                            .chain(artist.singles.iter())
                            .map(|c| c.uri.clone())
                            .filter(|u| u.starts_with("spotify:album:"))
                            .take(4)
                            .collect();
                        let mut extra_tracks = Vec::new();
                        for album_uri in album_uris {
                            if let Ok(Ok(album)) = tokio::time::timeout(
                                std::time::Duration::from_secs(6),
                                catalog::load_album(&pf, &album_uri),
                            )
                            .await
                            {
                                extra_tracks.extend(album.tracks);
                            }
                        }
                        if !extra_tracks.is_empty() {
                            bg_player.extend_context(bg_key, extra_tracks);
                        }
                    });
                }
                Some(serde_json::json!({ "ok": true }).to_string())
            })
            .unwrap_or_else(|| json_err("Context not loaded"))
    }))
    .unwrap_or_else(|_| json_err("Internal play context error"));
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeSetPrivateSession(
    env: JNIEnv,
    _class: JClass,
    enabled: jboolean,
) -> jstring {
    let out = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let on = enabled != 0;
        PRIVATE_SESSION.store(on, Ordering::Relaxed);
        if let Ok(slot) = ACTIVE_AUTH.read() {
            if let Some(auth) = slot.as_ref() {
                auth.connect.set_private_session(on);
            }
        }
        serde_json::json!({ "ok": true, "private_session": on }).to_string()
    }))
    .unwrap_or_else(|_| json_err("Internal private session error"));
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeQueueTrack(
    mut env: JNIEnv,
    _class: JClass,
    uri: JString,
    play_next: jboolean,
) -> jstring {
    let uri = match get_string(&mut env, &uri) {
        Ok(u) => u.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    if uri.is_empty() {
        return to_jstring(&env, &json_err("Empty track URI"));
    }
    let cached_track = ACTIVE_AUTH
        .read()
        .ok()
        .and_then(|slot| slot.as_ref()?.track_index.get(&uri).cloned());
    let Some((api, _, player)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };

    let out = if let Some(track) = cached_track {
        if play_next != 0 {
            player.play_next(track);
        } else {
            player.add_to_queue(track);
        }
        serde_json::json!({ "ok": true }).to_string()
    } else {
        runtime().block_on(async {
            let pf = Pathfinder::new(api);
            match catalog::load_track(&pf, &uri).await {
                Ok(track) => {
                    remember_tracks(std::slice::from_ref(&track));
                    if play_next != 0 {
                        player.play_next(track);
                    } else {
                        player.add_to_queue(track);
                    }
                    serde_json::json!({ "ok": true }).to_string()
                }
                Err(err) => json_err(format_error(&err)),
            }
        })
    };
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeAreInLibrary(
    mut env: JNIEnv,
    _class: JClass,
    uris_json: JString,
) -> jstring {
    let uris = match get_string(&mut env, &uris_json).and_then(|s| parse_string_list(&s)) {
        Ok(list) => list,
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let Some((api, _, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let out = runtime().block_on(async {
        match actions::are_in_library(&api, &uris).await {
            Ok(pairs) => {
                let mut map = serde_json::Map::new();
                for (u, saved) in pairs {
                    map.insert(u, serde_json::Value::Bool(saved));
                }
                serde_json::json!({ "ok": true, "saved": map }).to_string()
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeSetSaved(
    mut env: JNIEnv,
    _class: JClass,
    uris_json: JString,
    saved: jboolean,
) -> jstring {
    let uris = match get_string(&mut env, &uris_json).and_then(|s| parse_string_list(&s)) {
        Ok(list) => list,
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let Some((api, username, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let want_saved = saved != 0;

    let out = runtime().block_on(async {
        let (track_uris, library_uris): (Vec<String>, Vec<String>) =
            uris.into_iter().partition(|u| is_track_like_uri(u));
        let mut res = Ok(());
        if !track_uris.is_empty() {
            res = if want_saved {
                actions::like_tracks(&api, &track_uris).await
            } else {
                actions::unlike_tracks(&api, &track_uris).await
            };
        }
        if res.is_ok() && !library_uris.is_empty() {
            res = if want_saved {
                actions::add_to_library(&api, &library_uris, None).await
            } else {
                actions::remove_from_library(&api, &library_uris).await
            };
        }
        match res {
            Ok(()) => {
                page_cache::remove(&username, "library:v3");
                if !track_uris.is_empty() {
                    page_cache::remove(&username, "playlist:liked");
                }
                serde_json::json!({ "ok": true, "saved": want_saved }).to_string()
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeAddToPlaylist(
    mut env: JNIEnv,
    _class: JClass,
    playlist_uri: JString,
    track_uris_json: JString,
) -> jstring {
    let playlist_uri = match get_string(&mut env, &playlist_uri) {
        Ok(u) => u.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let track_uris =
        match get_string(&mut env, &track_uris_json).and_then(|s| parse_string_list(&s)) {
            Ok(list) => list,
            Err(e) => return to_jstring(&env, &json_err(e)),
        };
    let Some((api, username, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let target_uri = if context_tracks_key_is_liked(&playlist_uri) {
        LIKED_SONGS_URI.to_string()
    } else {
        playlist_uri.clone()
    };

    let out = runtime().block_on(async {
        match actions::add_to_playlist(
            &api,
            &target_uri,
            &track_uris,
            PlaylistPosition::Bottom,
            None,
        )
        .await
        {
            Ok(()) => {
                page_cache::remove(&username, &format!("playlist:{playlist_uri}"));
                page_cache::remove(&username, &format!("playlist:{target_uri}"));
                serde_json::json!({ "ok": true }).to_string()
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeRemoveFromPlaylist(
    mut env: JNIEnv,
    _class: JClass,
    playlist_uri: JString,
    uids_json: JString,
) -> jstring {
    let playlist_uri = match get_string(&mut env, &playlist_uri) {
        Ok(u) => u.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let uids = match get_string(&mut env, &uids_json).and_then(|s| parse_string_list(&s)) {
        Ok(list) => list,
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let Some((api, username, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let target_uri = if context_tracks_key_is_liked(&playlist_uri) {
        LIKED_SONGS_URI.to_string()
    } else {
        playlist_uri.clone()
    };

    let out = runtime().block_on(async {
        match actions::remove_from_playlist(&api, &target_uri, &uids).await {
            Ok(()) => {
                page_cache::remove(&username, &format!("playlist:{playlist_uri}"));
                page_cache::remove(&username, &format!("playlist:{target_uri}"));
                serde_json::json!({ "ok": true }).to_string()
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeCreatePlaylist(
    mut env: JNIEnv,
    _class: JClass,
    name: JString,
) -> jstring {
    let name = match get_string(&mut env, &name) {
        Ok(n) => n.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    if name.is_empty() {
        return to_jstring(&env, &json_err("Playlist name cannot be empty"));
    }
    let Some((api, username, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };

    let out = runtime().block_on(async {
        match actions::create_playlist(&api, &username, &name, RootlistPosition::Top).await {
            Ok(uri) => {
                page_cache::remove(&username, "library:v3");
                serde_json::json!({ "ok": true, "uri": uri, "name": name }).to_string()
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

// ---------------------------------------------------------------------------
// Phase 5 Synced Lyrics, Offline Readings & Spotify Canvas JNI Entry Points

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeSetLyricsProvider(
    mut env: JNIEnv,
    _class: JClass,
    provider: JString,
) -> jstring {
    let out = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let raw = get_string(&mut env, &provider).unwrap_or_else(|_| "auto".to_string());
        let pref = mystify_core::lyrics::LyricsProviderPref::from_id(&raw);
        mystify_core::lyrics::set_preferred_provider(pref);
        serde_json::json!({ "ok": true, "provider": raw.trim().to_ascii_lowercase() }).to_string()
    }))
    .unwrap_or_else(|_| json_err("Internal panic setting lyrics provider"));
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeLoadLyrics(
    mut env: JNIEnv,
    _class: JClass,
    track_uri: JString,
    use_cache: jboolean,
) -> jstring {
    let uri = match get_string(&mut env, &track_uri) {
        Ok(u) => u.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    if uri.is_empty() {
        return to_jstring(&env, &json_err("Empty track URI"));
    }

    if use_cache != 0 {
        let out = if let Some(cached) = lyrics_bridge::load_cached_lyrics(&uri) {
            let dto = LyricsPayloadJson::from_lyrics(&uri, &cached, true);
            serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()))
        } else {
            serde_json::json!({ "ok": false, "cache_miss": true }).to_string()
        };
        return to_jstring(&env, &out);
    }

    let ctx = ACTIVE_AUTH.read().ok().and_then(|slot| {
        let auth = slot.as_ref()?;
        let hint = auth.track_index.get(&uri).cloned().or_else(|| {
            let snap = auth.player.snapshot();
            snap.now_playing.as_ref().filter(|t| t.uri == uri).cloned()
        });
        Some((auth.api.clone(), hint))
    });
    let Some((api, track_hint)) = ctx else {
        return to_jstring(&env, &json_err("Not signed in"));
    };

    let out = runtime().block_on(async {
        match mystify_core::lyrics::load_lyrics_with_track(&api, &uri, track_hint.as_ref()).await {
            Ok(lyrics) => {
                lyrics_bridge::save_cached_lyrics(&uri, &lyrics);
                let uri_clone = uri.clone();
                let payload_res = tokio::task::spawn_blocking(move || {
                    LyricsPayloadJson::from_lyrics(&uri_clone, &lyrics, false)
                })
                .await;
                match payload_res {
                    Ok(dto) => serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string())),
                    Err(err) => json_err(format!("Readings worker failed: {err}")),
                }
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeComputeReadings(
    mut env: JNIEnv,
    _class: JClass,
    lines_json: JString,
) -> jstring {
    let lines = match get_string(&mut env, &lines_json).and_then(|s| parse_string_list(&s)) {
        Ok(list) => list,
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let out = lyrics_bridge::compute_readings_json(&lines);
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeLoadCanvas(
    mut env: JNIEnv,
    _class: JClass,
    track_uri: JString,
) -> jstring {
    let uri = match get_string(&mut env, &track_uri) {
        Ok(u) => u.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    if uri.is_empty() {
        return to_jstring(&env, &json_err("Empty track URI"));
    }
    let Some((api, _, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };

    let out = runtime().block_on(async {
        match canvas_bridge::load_and_cache_canvas(&api, &uri).await {
            Ok(payload) => serde_json::to_string(&payload).unwrap_or_else(|e| json_err(e.to_string())),
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

// ---------------------------------------------------------------------------
// Phase 6 Equalizer, Effects, Pitch Shifter, FFT Visualizer & Mix Transitions

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeConfigureEq(
    mut env: JNIEnv,
    _class: JClass,
    config_json: JString,
) -> jstring {
    let raw = match get_string(&mut env, &config_json) {
        Ok(s) => s,
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let parsed: EqConfigJson = match serde_json::from_str(&raw) {
        Ok(cfg) => cfg,
        Err(e) => return to_jstring(&env, &json_err(format!("Invalid EQ JSON: {e}"))),
    };
    let core_cfg = parsed.to_core();
    let sample_rate = ACTIVE_AUTH
        .read()
        .ok()
        .and_then(|slot| {
            let auth = slot.as_ref()?;
            auth.player.equalizer().configure(core_cfg);
            Some((
                auth.player.equalizer().sample_rate() as f32,
                auth.player.equalizer().preamp_db(),
            ))
        });

    let (sr, applied_preamp) = sample_rate.unwrap_or_else(|| (48_000.0, core_cfg.preamp_db(48_000.0)));
    let curve_db = audio_bridge::response_curve(&core_cfg, sr);
    let out = serde_json::json!({
        "ok": true,
        "applied_preamp_db": applied_preamp,
        "sample_rate": sr.round() as u32,
        "curve_db": curve_db,
    })
    .to_string();
    to_jstring(&env, &out)
}

#[derive(Serialize)]
struct SpectrumResponse {
    ok: bool,
    bars: [f32; audio_bridge::SPECTRUM_BARS],
}

fn serialize_spectrum_json(mut bars: [f32; audio_bridge::SPECTRUM_BARS]) -> String {
    for v in &mut bars {
        if !v.is_finite() {
            *v = 0.0;
        }
    }
    let resp = SpectrumResponse { ok: true, bars };
    serde_json::to_string(&resp).unwrap_or_else(|_| "{\"ok\":false,\"bars\":[]}".to_string())
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeSampleSpectrum(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let out = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
        let bars = ACTIVE_AUTH
            .read()
            .ok()
            .and_then(|slot| {
                let auth = slot.as_ref()?;
                let mut vis = auth.visualizer.lock().ok()?;
                Some(vis.sample(auth.player.equalizer()))
            })
            .unwrap_or([0.0; audio_bridge::SPECTRUM_BARS]);
        serialize_spectrum_json(bars)
    }))
    .unwrap_or_else(|_| "{\"ok\":false,\"bars\":[]}".to_string());
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeSetTransitions(
    mut env: JNIEnv,
    _class: JClass,
    config_json: JString,
) -> jstring {
    let raw = match get_string(&mut env, &config_json) {
        Ok(s) => s,
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let cfg: TransitionsConfigJson = match serde_json::from_str(&raw) {
        Ok(c) => c,
        Err(e) => return to_jstring(&env, &json_err(format!("Invalid transitions JSON: {e}"))),
    };
    let out = ACTIVE_AUTH
        .read()
        .ok()
        .and_then(|slot| {
            let auth = slot.as_ref()?;
            auth.player.send(PlayerCommand::SetTransitions {
                gapless: cfg.gapless,
                crossfade_ms: cfg.crossfade_ms.min(12_000),
            });
            auth.player
                .send(PlayerCommand::SetSmartCrossfade(cfg.smart_crossfade));
            auth.player
                .send(PlayerCommand::SetManualCrossfade(cfg.manual_crossfade));
            auth.player
                .set_level(cfg.normalize_lufs.filter(|v| v.is_finite()));
            Some(serde_json::json!({ "ok": true }).to_string())
        })
        .unwrap_or_else(|| json_err("Not signed in"));
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeApplyMixTransition(
    mut env: JNIEnv,
    _class: JClass,
    config_json: JString,
    preview: jboolean,
) -> jstring {
    let raw = match get_string(&mut env, &config_json) {
        Ok(s) => s,
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let cfg: MixPairConfigJson = match serde_json::from_str(&raw) {
        Ok(c) => c,
        Err(e) => return to_jstring(&env, &json_err(format!("Invalid mix JSON: {e}"))),
    };
    if cfg.from_uri.is_empty() || cfg.to_uri.is_empty() {
        return to_jstring(&env, &json_err("Missing tracks for mix transition"));
    }
    let Some((api, _, player)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };

    let out = runtime().block_on(async {
        let sp = SpClient::new(api);
        let uris = vec![cfg.from_uri.clone(), cfg.to_uri.clone()];
        let tempos = sp.tempos(&uris).await.unwrap_or_default();
        let from_bpm = tempos
            .get(&cfg.from_uri)
            .map(|t| t.bpm)
            .filter(|b| *b > 0.0)
            .unwrap_or(120.0);
        let to_bpm = tempos
            .get(&cfg.to_uri)
            .map(|t| t.bpm)
            .filter(|b| *b > 0.0)
            .unwrap_or(120.0);

        let (from_grid_res, to_grid_res) =
            tokio::join!(sp.grid(&cfg.from_uri), sp.grid(&cfg.to_uri));
        let from_grid = from_grid_res.ok();
        let to_grid = to_grid_res.ok();

        let planned = audio_bridge::build_blend(
            &cfg,
            from_bpm,
            to_bpm,
            from_grid.as_ref(),
            to_grid.as_ref(),
        );

        let pair_key = (cfg.from_uri.clone(), cfg.to_uri.clone());
        if preview != 0 {
            match planned {
                Some(blend) => player.send(PlayerCommand::PreviewMix {
                    songs: [
                        (cfg.from_uri.clone(), cfg.from_duration_ms),
                        (cfg.to_uri.clone(), cfg.to_duration_ms),
                    ],
                    blend,
                }),
                None => player.send(PlayerCommand::StopMixPreview),
            }
        } else if let Ok(mut slot) = ACTIVE_AUTH.write() {
            if let Some(auth) = slot.as_mut() {
                let ctx_map = auth.mix_blends.entry(cfg.context_uri.clone()).or_default();
                match planned {
                    Some(blend) => {
                        ctx_map.insert(pair_key, blend);
                    }
                    None => {
                        ctx_map.remove(&pair_key);
                    }
                }
                auth.player.send(PlayerCommand::SetMix {
                    context_uri: cfg.context_uri.clone(),
                    blends: ctx_map.clone(),
                });
            }
        }

        match planned {
            Some(b) => serde_json::json!({
                "ok": true,
                "length_ms": b.length_ms,
                "bars": b.bars,
                "speed": b.speed,
                "beatmatched": b.bars > 0,
                "from_bpm": from_bpm,
                "to_bpm": to_bpm,
            })
            .to_string(),
            None => serde_json::json!({
                "ok": true,
                "length_ms": 0,
                "bars": 0,
                "speed": 1.0,
                "beatmatched": false,
                "from_bpm": from_bpm,
                "to_bpm": to_bpm,
            })
            .to_string(),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeClearMix(
    mut env: JNIEnv,
    _class: JClass,
    context_uri: JString,
) -> jstring {
    let ctx = get_string(&mut env, &context_uri).unwrap_or_default();
    let out = ACTIVE_AUTH
        .write()
        .ok()
        .and_then(|mut slot| {
            let auth = slot.as_mut()?;
            auth.mix_blends.remove(&ctx);
            auth.player.send(PlayerCommand::SetMix {
                context_uri: ctx,
                blends: HashMap::new(),
            });
            Some(serde_json::json!({ "ok": true }).to_string())
        })
        .unwrap_or_else(|| json_err("Not signed in"));
    to_jstring(&env, &out)
}

// ---------------------------------------------------------------------------
// Phase 7 Offline Downloads, Export, Local Files, Quick Discover, AI DJ, Friends & What's New

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeListOfflineDownloads(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let manifest = OfflineManifest::load_default();
    let cache = offline_bridge::audio_cache();
    let playlists = offline_bridge::summarize_offline_manifest(&manifest, &cache);
    let pinned_bytes = offline_bridge::pinned_storage_bytes(&cache);
    let out = serde_json::json!({
        "ok": true,
        "playlists": playlists,
        "pinned_bytes": pinned_bytes,
    })
    .to_string();
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeSaveOfflinePlaylist(
    mut env: JNIEnv,
    _class: JClass,
    uri_str: JString,
) -> jstring {
    let uri = match get_string(&mut env, &uri_str) {
        Ok(u) => u.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let Some((api, username, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let is_liked = context_tracks_key_is_liked(&uri);
    let canonical = if is_liked {
        COLLECTION_TRACKS_URI.to_string()
    } else {
        uri.clone()
    };

    let out = runtime().block_on(async {
        let sp = SpClient::new(api.clone());
        let viewer = (!username.is_empty()).then_some(username.as_str());
        let page_res = if is_liked {
            catalog::load_liked_songs_for(&sp, &api, viewer).await
        } else {
            catalog::load_playlist_for(&sp, &api, &uri, viewer).await
        };
        let offline = match page_res {
            Ok(page) => OfflinePlaylist::from(&page),
            Err(err) => {
                let existing = OfflineManifest::load_default();
                if let Some(saved) = existing.get(&canonical).or_else(|| existing.get(&uri)) {
                    saved.clone()
                } else {
                    return json_err(format_error(&err));
                }
            }
        };
        let download_uris = offline.download_uris();
        let cache = offline_bridge::audio_cache();
        let missing_uris: Vec<String> = download_uris
            .iter()
            .filter(|u| !cache.is_pinned(u))
            .cloned()
            .collect();
        let already_pinned = download_uris.len().saturating_sub(missing_uris.len());
        let title = offline.title.clone();
        let mut manifest = OfflineManifest::load_default();
        manifest.insert(offline);
        let _ = manifest.cleanup_orphans(&cache);
        if let Err(err) = manifest.save_default() {
            return json_err(format_error(&err));
        }
        serde_json::json!({
            "ok": true,
            "uri": canonical,
            "title": title,
            "download_uris": if missing_uris.is_empty() { download_uris.clone() } else { missing_uris.clone() },
            "missing_uris": missing_uris,
            "already_pinned": already_pinned,
        })
        .to_string()
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeDownloadTrackPin(
    mut env: JNIEnv,
    _class: JClass,
    track_uri: JString,
) -> jstring {
    let uri = match get_string(&mut env, &track_uri) {
        Ok(u) => u.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    if uri.is_empty() {
        return to_jstring(&env, &json_err("Empty track URI"));
    }
    let cache = offline_bridge::audio_cache();
    if cache.is_pinned(&uri) {
        return to_jstring(
            &env,
            &serde_json::json!({ "ok": true, "already_pinned": true, "bytes": 0, "format": 0 }).to_string(),
        );
    }
    let Some((api, _, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };

    let out = runtime().block_on(async {
        let sp = SpClient::new(api);
        match sp.fetch_decrypted_ogg(&uri).await {
            Ok((format, bytes)) => match cache.put_pinned(&uri, format, &bytes) {
                Ok(()) => serde_json::json!({
                    "ok": true,
                    "already_pinned": false,
                    "bytes": bytes.len(),
                    "format": format,
                })
                .to_string(),
                Err(err) => json_err(format_error(&err)),
            },
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeRemoveOfflinePlaylist(
    mut env: JNIEnv,
    _class: JClass,
    uri_str: JString,
) -> jstring {
    let uri = match get_string(&mut env, &uri_str) {
        Ok(u) => u.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let cache = offline_bridge::audio_cache();
    let mut manifest = OfflineManifest::load_default();
    let _ = manifest.remove_playlist_and_unpin(&uri, &cache);
    let out = match manifest.save_default() {
        Ok(()) => serde_json::json!({ "ok": true }).to_string(),
        Err(err) => json_err(format_error(&err)),
    };
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeGetOfflinePlaylistTracks(
    mut env: JNIEnv,
    _class: JClass,
    uri_str: JString,
) -> jstring {
    let uri = match get_string(&mut env, &uri_str) {
        Ok(u) => u.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let manifest = OfflineManifest::load_default();
    let Some(saved) = manifest.get(&uri) else {
        return to_jstring(&env, &json_err("Offline playlist not found"));
    };
    let page = saved.to_page();
    let viewer = ACTIVE_AUTH
        .read()
        .ok()
        .and_then(|slot| slot.as_ref().map(|a| a.profile.username.clone()))
        .unwrap_or_default();
    remember_context(&page.uri, &page.tracks);
    let dto = PlaylistPageJson::from_page(&page, &viewer, true);
    let out = serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()));
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeExportTrack(
    mut env: JNIEnv,
    _class: JClass,
    track_uri: JString,
    dest_dir: JString,
) -> jstring {
    let uri = match get_string(&mut env, &track_uri) {
        Ok(u) => u.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let dest = match get_string(&mut env, &dest_dir) {
        Ok(d) => d.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    if uri.is_empty() || dest.is_empty() {
        return to_jstring(&env, &json_err("Missing track URI or destination folder"));
    }

    let known_track = ACTIVE_AUTH
        .read()
        .ok()
        .and_then(|slot| slot.as_ref()?.track_index.get(&uri).cloned())
        .or_else(|| {
            OfflineManifest::load_default()
                .playlists
                .values()
                .flat_map(|p| p.tracks.iter())
                .find(|t| t.uri == uri)
                .cloned()
        })
        .unwrap_or_else(|| Track {
            uri: uri.clone(),
            title: "Track".into(),
            ..Default::default()
        });

    let cache = offline_bridge::audio_cache();
    let out = if cache.entry_path(&uri).is_some() {
        match offline_bridge::export_pinned_track(&cache, &known_track, Path::new(&dest)) {
            Ok(path) => serde_json::json!({
                "ok": true,
                "path": path.to_string_lossy(),
            })
            .to_string(),
            Err(err) => json_err(format_error(&err)),
        }
    } else {
        let Some((api, _, _)) = auth_snapshot() else {
            return to_jstring(&env, &json_err("Not signed in and track not cached"));
        };
        runtime().block_on(async {
            let sp = SpClient::new(api);
            match sp.fetch_decrypted_ogg(&uri).await {
                Ok((format, bytes)) => {
                    let _ = cache.put(&uri, format, &bytes);
                    match offline_bridge::export_pinned_track(&cache, &known_track, Path::new(&dest)) {
                        Ok(path) => serde_json::json!({
                            "ok": true,
                            "path": path.to_string_lossy(),
                        })
                        .to_string(),
                        Err(err) => json_err(format_error(&err)),
                    }
                }
                Err(err) => json_err(format_error(&err)),
            }
        })
    };
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeScanLocalFolders(
    mut env: JNIEnv,
    _class: JClass,
    folders_json: JString,
) -> jstring {
    let folders = get_string(&mut env, &folders_json)
        .ok()
        .and_then(|s| parse_string_list(&s).ok())
        .unwrap_or_default();

    let files = if folders.is_empty() {
        local_files::load_registry()
    } else {
        let paths: Vec<PathBuf> = folders.into_iter().map(PathBuf::from).collect();
        match local_files::scan_and_register(&paths) {
            Ok(found) => found,
            Err(err) => return to_jstring(&env, &json_err(format_error(&err))),
        }
    };

    let tracks: Vec<Track> = files.iter().map(|f| f.as_track()).collect();
    remember_context("mystify:local:files", &tracks);
    let dto = LocalFilesJson {
        ok: true,
        count: tracks.len(),
        tracks: tracks.iter().map(TrackJson::from).collect(),
    };
    let out = serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()));
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeLoadQuickDiscover(
    mut env: JNIEnv,
    _class: JClass,
    seed_uri: JString,
) -> jstring {
    let requested = get_string(&mut env, &seed_uri).unwrap_or_default().trim().to_string();
    let ctx = ACTIVE_AUTH.read().ok().and_then(|slot| {
        let auth = slot.as_ref()?;
        let seed_track = if !requested.is_empty() {
            requested.clone()
        } else {
            auth.player
                .snapshot()
                .now_playing
                .as_ref()
                .map(|t| t.uri.clone())
                .or_else(|| auth.liked_cache.first().map(|t| t.uri.clone()))
                .unwrap_or_default()
        };
        let seed_ctx = auth.player.snapshot().context_uri.clone();
        Some((auth.api.clone(), seed_ctx, seed_track))
    });
    let Some((api, seed_ctx, seed_track)) = ctx else {
        return to_jstring(&env, &json_err("Not signed in"));
    };

    let out = runtime().block_on(async {
        let sp = SpClient::new(api.clone());
        let context_uri = if !seed_ctx.is_empty() && seed_ctx.starts_with("spotify:") {
            seed_ctx
        } else {
            "spotify:playlist:37i9dQZF1DXcBWIGoYBM5M".to_string()
        };
        match sp.autoplay_context(&context_uri, &seed_track).await {
            Ok(ap) => {
                let uris: Vec<String> = ap.tracks.into_iter().take(25).collect();
                let tracks: Vec<Track> = catalog::load_tracks(&api, &uris)
                    .await
                    .into_iter()
                    .filter(|t| t.is_playable())
                    .collect();
                remember_context("mystify:discover", &tracks);
                let tracks_json: Vec<TrackJson> = tracks.iter().map(TrackJson::from).collect();
                serde_json::json!({
                    "ok": true,
                    "title": if ap.title.is_empty() { "Quick Discover".to_string() } else { ap.title },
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
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeStartAiDj(
    mut env: JNIEnv,
    _class: JClass,
    prompt: JString,
) -> jstring {
    let prompt_text = get_string(&mut env, &prompt).unwrap_or_default().trim().to_string();
    let ctx = ACTIVE_AUTH.read().ok().and_then(|slot| {
        let auth = slot.as_ref()?;
        Some((auth.api.clone(), auth._country.clone(), auth.player.clone()))
    });
    let Some((api, country, player)) = ctx else {
        return to_jstring(&env, &json_err("Not signed in"));
    };

    let out = runtime().block_on(async {
        let market = if country.is_empty() { "US" } else { country.as_str() };
        let res = if prompt_text.is_empty() {
            dj::start(&api).await
        } else {
            dj::request(&api, market, &prompt_text).await
        };
        match res {
            Ok(page) => {
                let has_next = page.next.is_some();
                if let Ok(slot) = ACTIVE_AUTH.read() {
                    if let Some(auth) = slot.as_ref() {
                        auth.dj_revision.fetch_add(1, Ordering::Relaxed);
                        if let Ok(mut c) = auth.dj_cursor.lock() {
                            *c = page.next;
                        }
                    }
                }
                remember_context(dj::URI, &page.tracks);
                if !page.tracks.is_empty() {
                    player.play_context(
                        "Spotify DJ".to_string(),
                        dj::URI.to_string(),
                        page.tracks.clone(),
                        0,
                    );
                }
                let dto = DjResponseJson {
                    ok: true,
                    tracks: page.tracks.iter().map(TrackJson::from).collect(),
                    missed_voice: page.missed_voice,
                    has_next,
                    message: if prompt_text.is_empty() {
                        "DJ session started".into()
                    } else {
                        format!("Playing DJ set for: {prompt_text}")
                    },
                };
                serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()))
            }
            Err(msg) => json_err(msg),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeLoadNextAiDj(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let ctx = ACTIVE_AUTH.read().ok().and_then(|slot| {
        let auth = slot.as_ref()?;
        let cursor = auth.dj_cursor.lock().ok()?.take()?;
        let rev = auth.dj_revision.load(Ordering::Relaxed);
        Some((auth.api.clone(), auth.player.clone(), cursor, rev))
    });
    let Some((api, player, cursor, rev)) = ctx else {
        return to_jstring(&env, &json_err("No active DJ session"));
    };

    let out = runtime().block_on(async {
        match cursor.load(&api).await {
            Ok(page) => {
                let has_next = page.next.is_some();
                if let Ok(slot) = ACTIVE_AUTH.read() {
                    if let Some(auth) = slot.as_ref() {
                        if let Ok(mut c) = auth.dj_cursor.lock() {
                            *c = page.next;
                        }
                    }
                }
                remember_tracks(&page.tracks);
                player.send(PlayerCommand::AppendDj {
                    revision: rev,
                    tracks: page.tracks.clone(),
                });
                let dto = DjResponseJson {
                    ok: true,
                    tracks: page.tracks.iter().map(TrackJson::from).collect(),
                    missed_voice: page.missed_voice,
                    has_next,
                    message: "Queued next DJ set".into(),
                };
                serde_json::to_string(&dto).unwrap_or_else(|e| json_err(e.to_string()))
            }
            Err(msg) => json_err(msg),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeLoadFriends(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let Some((api, _, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let out = runtime().block_on(async {
        match friends::load_friend_activity(&api).await {
            Ok(list) => {
                let now = util::now_ms();
                let items: Vec<FriendActivityJson> = list
                    .iter()
                    .map(|f| offline_bridge::friend_to_json(f, now))
                    .collect();
                serde_json::json!({ "ok": true, "items": items }).to_string()
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeLoadWhatsNew(
    env: JNIEnv,
    _class: JClass,
    days: jint,
) -> jstring {
    let Some((api, username, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let since = offline_bridge::iso_days_ago(days.clamp(7, 180) as u64);
    let out = runtime().block_on(async {
        let pf = Pathfinder::new(api);
        let viewer = (!username.is_empty()).then_some(username.as_str());
        match releases::load_new_releases(&pf, viewer, &since).await {
            Ok(cards) => {
                let cards_json: Vec<catalog_bridge::CardJson> =
                    cards.iter().map(catalog_bridge::CardJson::from).collect();
                serde_json::json!({ "ok": true, "cards": cards_json }).to_string()
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

// ---------------------------------------------------------------------------
// Phase 8 Spotify Connect, Google Cast & UPnP/DLNA/Sonos JNI Entry Points

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeListConnectDevices(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let Some((api, _, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let live = live_connect_snapshot();
    let out = runtime().block_on(async {
        match cast_connect_bridge::list_connect_devices(&api, live.as_ref()).await {
            Ok(devices) => serde_json::json!({ "ok": true, "devices": devices }).to_string(),
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeTransferConnect(
    mut env: JNIEnv,
    _class: JClass,
    device_id: JString,
    play: jboolean,
) -> jstring {
    let id = match get_string(&mut env, &device_id) {
        Ok(s) => s.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let Some((api, _, player)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let live = live_connect_snapshot();
    let out = runtime().block_on(async {
        match cast_connect_bridge::transfer_connect(&api, &id, play != 0, live.as_ref()).await {
            Ok(()) => {
                player.send(PlayerCommand::SetPaused(true));
                serde_json::json!({ "ok": true }).to_string()
            }
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeConnectCommand(
    mut env: JNIEnv,
    _class: JClass,
    command: JString,
    value: jlong,
    device_id: JString,
) -> jstring {
    let cmd = match get_string(&mut env, &command) {
        Ok(s) => s.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let dev = get_string(&mut env, &device_id).unwrap_or_default();
    let Some((api, _, _)) = auth_snapshot() else {
        return to_jstring(&env, &json_err("Not signed in"));
    };
    let live = live_connect_snapshot();
    let out = runtime().block_on(async {
        let dev_opt = (!dev.trim().is_empty()).then_some(dev.trim());
        match cast_connect_bridge::connect_remote_command(&api, &cmd, value as i64, dev_opt, live.as_ref()).await {
            Ok(()) => serde_json::json!({ "ok": true }).to_string(),
            Err(err) => json_err(format_error(&err)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeDiscoverLanDevices(
    env: JNIEnv,
    _class: JClass,
    timeout_ms: jint,
) -> jstring {
    let wait_ms = timeout_ms.clamp(800, 5000) as u64;
    let out = runtime().block_on(async {
        let cast_task =
            tokio::task::spawn_blocking(move || cast_connect_bridge::discover_cast_speakers(wait_ms));
        let upnp_task =
            tokio::task::spawn_blocking(move || cast_connect_bridge::discover_upnp_devices(wait_ms));
        let (cast_res, upnp_res) = tokio::join!(cast_task, upnp_task);
        let speakers = cast_res.unwrap_or_default();
        let upnp = upnp_res.unwrap_or_default();

        let cast_json: Vec<_> = speakers
            .iter()
            .map(cast_connect_bridge::speaker_to_json)
            .collect();
        let upnp_json: Vec<_> = upnp.iter().map(cast_connect_bridge::upnp_to_json).collect();

        if let Ok(slot) = ACTIVE_AUTH.read() {
            if let Some(auth) = slot.as_ref() {
                if let Ok(mut guard) = auth.cast_speakers.lock() {
                    *guard = speakers;
                }
                if let Ok(mut guard) = auth.upnp_devices.lock() {
                    *guard = upnp;
                }
            }
        }

        serde_json::json!({
            "ok": true,
            "cast": cast_json,
            "upnp": upnp_json,
        })
        .to_string()
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeStartCastSpeaker(
    mut env: JNIEnv,
    _class: JClass,
    speaker_id: JString,
) -> jstring {
    let id = match get_string(&mut env, &speaker_id) {
        Ok(s) => s.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let found = ACTIVE_AUTH.read().ok().and_then(|slot| {
        let auth = slot.as_ref()?;
        let speaker = auth
            .cast_speakers
            .lock()
            .ok()?
            .iter()
            .find(|s| s.id == id)
            .cloned()?;
        Some((auth.api.clone(), speaker))
    });
    let Some((api, speaker)) = found else {
        return to_jstring(&env, &json_err("Cast device not found. Scan again."));
    };
    let name = speaker.name.clone();
    let out = runtime().block_on(async {
        match cast::start(&api, speaker).await {
            Ok(()) => serde_json::json!({ "ok": true, "id": id, "name": name }).to_string(),
            Err(problem) => json_err(cast_connect_bridge::cast_problem_message(problem)),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeCastUpnpTrack(
    mut env: JNIEnv,
    _class: JClass,
    device_id: JString,
) -> jstring {
    let id = match get_string(&mut env, &device_id) {
        Ok(s) => s.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let target = ACTIVE_AUTH.read().ok().and_then(|slot| {
        let auth = slot.as_ref()?;
        let dev = auth
            .upnp_devices
            .lock()
            .ok()?
            .iter()
            .find(|d| d.id == id)
            .cloned()?;
        let track = auth.player.snapshot().now_playing.clone()?;
        Some((auth.api.clone(), auth.player.clone(), dev, track))
    });
    let Some((api, player, dev, track)) = target else {
        return to_jstring(&env, &json_err("Start playing a track and scan for devices first"));
    };

    let out = runtime().block_on(async {
        let cache = offline_bridge::audio_cache();
        let local_path = local_files::is_local_uri(&track.uri)
            .then(|| local_files::path_for_uri(&track.uri))
            .flatten();

        let mut session = match UpnpSession::connect(&dev).await {
            Ok(s) => s,
            Err(e) => return json_err(e),
        };
        let meta = match session
            .prepare_track(&api, &cache, &track, local_path.as_deref())
            .await
        {
            Ok(m) => m,
            Err(e) => return json_err(e),
        };
        if let Err(e) = session.play_prepared(&meta).await {
            return json_err(e);
        }
        let vol = session.get_volume().await.unwrap_or(100);
        player.send(PlayerCommand::SetCastOutput(true));

        let status = CastSessionStatusJson {
            active: true,
            device_id: dev.id.clone(),
            device_name: dev.name.clone(),
            sonos: dev.sonos,
            volume_percent: vol,
        };

        if let Ok(slot) = ACTIVE_AUTH.read() {
            if let Some(auth) = slot.as_ref() {
                if let Some(mut old) = auth.upnp_session.lock().await.replace(session) {
                    let _ = old.stop().await;
                }
            }
        }
        serde_json::to_string(&status).unwrap_or_else(|_| "{}".into())
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeUpnpCommand(
    mut env: JNIEnv,
    _class: JClass,
    action: JString,
    value: jlong,
) -> jstring {
    let cmd = match get_string(&mut env, &action) {
        Ok(s) => s.trim().to_string(),
        Err(e) => return to_jstring(&env, &json_err(e)),
    };
    let out = runtime().block_on(async {
        let Ok(slot) = ACTIVE_AUTH.read() else {
            return json_err("Not signed in");
        };
        let Some(auth) = slot.as_ref() else {
            return json_err("Not signed in");
        };
        let mut guard = auth.upnp_session.lock().await;
        match cmd.as_str() {
            "stop" | "disconnect" => {
                if let Some(mut s) = guard.take() {
                    let _ = s.stop().await;
                }
                auth.player.send(PlayerCommand::SetCastOutput(false));
                serde_json::json!({ "ok": true }).to_string()
            }
            "pause" => match guard.as_mut() {
                Some(s) => match s.pause().await {
                    Ok(()) => serde_json::json!({ "ok": true }).to_string(),
                    Err(e) => json_err(e),
                },
                None => json_err("No active cast session"),
            },
            "resume" => match guard.as_mut() {
                Some(s) => match s.resume().await {
                    Ok(()) => serde_json::json!({ "ok": true }).to_string(),
                    Err(e) => json_err(e),
                },
                None => json_err("No active cast session"),
            },
            "volume" => match guard.as_ref() {
                Some(s) => match s.set_volume(value.clamp(0, 100) as u8).await {
                    Ok(()) => serde_json::json!({ "ok": true }).to_string(),
                    Err(e) => json_err(e),
                },
                None => json_err("No active cast session"),
            },
            _ => json_err(format!("Unknown UPnP command: {cmd}")),
        }
    });
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_mystify_android_core_MystifyNative_nativeGetCastStatus(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let out = runtime().block_on(async {
        let status = match ACTIVE_AUTH.read() {
            Ok(slot) => match slot.as_ref() {
                Some(auth) => {
                    let guard = auth.upnp_session.lock().await;
                    match guard.as_ref() {
                        Some(s) => {
                            let d = s.device();
                            CastSessionStatusJson {
                                active: true,
                                device_id: d.id.clone(),
                                device_name: d.name.clone(),
                                sonos: d.sonos,
                                volume_percent: s.get_volume().await.unwrap_or(100),
                            }
                        }
                        None => CastSessionStatusJson::default(),
                    }
                }
                None => CastSessionStatusJson::default(),
            },
            Err(_) => CastSessionStatusJson::default(),
        };
        serde_json::to_string(&status).unwrap_or_else(|_| "{}".into())
    });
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
        assert_eq!(release_channel("0.8.0-alpha.1"), "alpha");
        assert_eq!(release_channel("0.9.0-beta.2"), "beta");
        assert_eq!(release_channel("1.0.0-rc.1"), "rc");
        assert_eq!(release_channel("1.0.0"), "stable");
    }

    #[test]
    fn engine_info_json_is_valid() {
        let json = engine_info_json();
        let parsed: EngineInfo = serde_json::from_str(&json).expect("valid EngineInfo JSON");
        assert_eq!(parsed.version, CORE_VERSION);
        assert_eq!(parsed.channel, "beta");
        assert!(parsed.features.contains(&"aaudio-output".to_string()));
        assert!(parsed.features.contains(&"binary-delta-updater".to_string()));
        assert!(parsed.features.contains(&"agsl-liquid-glass".to_string()));
        assert!(parsed.features.contains(&"mystify-player".to_string()));
        assert!(parsed.features.contains(&"spotify-connect".to_string()));
        assert!(parsed.features.contains(&"google-cast".to_string()));
        assert!(parsed.features.contains(&"upnp-dlna-sonos".to_string()));
        assert!(parsed.features.contains(&"css-themes".to_string()));
        assert!(parsed.features.contains(&"plugins-sandbox".to_string()));
        assert!(parsed.features.contains(&"i18n-12".to_string()));
        assert!(parsed.features.contains(&"crash-reporter".to_string()));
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

    #[test]
    fn saved_track_json_parses_cleanly() {
        let raw = r#"{"uri":"spotify:track:abc","title":"Sky","artists":"Nova","artist_uri":"spotify:artist:1","album":"Dawn","album_uri":"spotify:album:2","duration_ms":210000,"art_url":"https://i.scdn.co/image/x","color":4287531775,"playable":true,"explicit":false}"#;
        let t = track_from_saved_json(raw).expect("valid saved track JSON");
        assert_eq!(t.uri, "spotify:track:abc");
        assert_eq!(t.title, "Sky");
        assert_eq!(t.artist_names, "Nova");
        assert_eq!(t.duration_ms, 210_000);
        assert!(t.album.is_some());
        assert_eq!(t.art.sources.len(), 1);
        assert!(track_from_saved_json(r#"{"uri":""}"#).is_err());
    }

    #[test]
    fn cached_account_profile_round_trips() {
        let cached = CachedAccountProfile {
            profile: ProfileJson {
                uri: "spotify:user:abdo".to_string(),
                username: "abdo".to_string(),
                display_name: "Abdo".to_string(),
                avatar_url: Some("https://i.scdn.co/image/a".to_string()),
            },
            product: "premium".to_string(),
            country: "EG".to_string(),
        };
        let encoded = serde_json::to_string(&cached).unwrap();
        let decoded: CachedAccountProfile = serde_json::from_str(&encoded).unwrap();
        assert_eq!(decoded, cached);
    }

    #[test]
    fn offline_session_from_stored_preserves_username() {
        let stored = login::StoredSession {
            access_token: String::new(),
            refresh_token: "dummy-refresh".to_string(),
            expires_at_ms: 0,
            scope: None,
            username: Some("offline-user".to_string()),
        };
        let session = AuthSession::from_stored_offline(stored);
        assert_eq!(session.username().as_deref(), Some("offline-user"));
    }

    #[test]
    fn remote_desktop_playback_overlays_idle_local_snapshot_but_yields_when_local_plays() {
        let live = connect_service::LiveConnectSnapshot {
            connected: true,
            remote_playback: Some(connect_service::RemotePlaybackSnapshot {
                active_device_id: "desktop-1".into(),
                active_device_name: "Mystify Desktop".into(),
                volume_percent: 70,
                track_uri: "spotify:track:3zOYmiNOuyDL0ClxJcEJ0T".into(),
                title: "Remote Song".into(),
                artists: "Artist".into(),
                duration_ms: 200_000,
                position_as_of_timestamp_ms: 50_000,
                timestamp_ms: 10_000,
                playback_speed: 1.0,
                is_playing: true,
                is_paused: false,
                ..Default::default()
            }),
            ..Default::default()
        };

        let idle_local = PlayerState::default();
        let overlaid = snapshot_with_remote_overlay(&idle_local, Some(&live), 15_000);
        assert!(overlaid.has_track);
        assert!(overlaid.remote_active);
        assert_eq!(overlaid.remote_device_id, "desktop-1");
        assert_eq!(overlaid.remote_device_name, "Mystify Desktop");
        assert_eq!(overlaid.position_ms, 55_000);
        assert!(overlaid.playing);

        let mut playing_local = PlayerState::default();
        playing_local.playing = true;
        playing_local.paused = false;
        playing_local.now_playing = Some(Track {
            uri: "spotify:track:local123".into(),
            title: "Local Song".into(),
            ..Default::default()
        });
        let local_wins = snapshot_with_remote_overlay(&playing_local, Some(&live), 15_000);
        assert!(!local_wins.remote_active);
        assert_eq!(local_wins.now_playing.unwrap().title, "Local Song");
    }

    #[test]
    fn language_change_invalidates_page_cache_only_when_changed() {
        assert!(!should_clear_page_cache_on_language_change(None, "ar"));
        assert!(!should_clear_page_cache_on_language_change(Some("ar"), "ar"));
        assert!(!should_clear_page_cache_on_language_change(Some("AR-EG"), "ar-eg"));
        assert!(!should_clear_page_cache_on_language_change(Some("en"), ""));
        assert!(should_clear_page_cache_on_language_change(Some("en"), "ar"));
        assert!(should_clear_page_cache_on_language_change(Some("ar"), "en-US"));
    }

    #[test]
    fn live_auth_reuse_matches_account_safely() {
        assert!(should_reuse_live_auth("Alice", Some("alice")));
        assert!(should_reuse_live_auth("Alice", Some("  ALICE  ")));
        assert!(should_reuse_live_auth("Alice", None));
        assert!(should_reuse_live_auth("Alice", Some("")));
        assert!(!should_reuse_live_auth("Alice", Some("bob")));
        assert!(!should_reuse_live_auth("", None));
        assert!(!should_reuse_live_auth("   ", Some("")));
    }

    #[test]
    fn stress_spectrum_serialization_latency_budget() {
        let mut bars = [0.25_f32; audio_bridge::SPECTRUM_BARS];
        bars[0] = f32::NAN;
        bars[1] = f32::INFINITY;
        bars[2] = f32::NEG_INFINITY;
        let sample = serialize_spectrum_json(bars);
        assert!(sample.starts_with("{\"ok\":true,\"bars\":[0.0,0.0,0.0,"));
        let start = std::time::Instant::now();
        let mut total_len = 0usize;
        for i in 0..50_000 {
            bars[i % audio_bridge::SPECTRUM_BARS] = ((i % 100) as f32) / 100.0;
            total_len += serialize_spectrum_json(bars).len();
        }
        let elapsed = start.elapsed();
        assert!(total_len > 1_000_000);
        assert!(
            elapsed.as_millis() < 1500,
            "50k spectrum JSON serializations too slow: {:?}",
            elapsed
        );
    }
}
