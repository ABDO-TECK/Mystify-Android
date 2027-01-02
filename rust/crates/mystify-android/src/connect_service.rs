//! Persistent same-account Spotify Connect receiver & state publisher.
//!
//! Mirrors upstream `crates/mystify/src/connect/{mod.rs, state.rs, commands.rs}` using
//! `connect_wire` pure-Rust protobufs and a cancel-safe RFC 6455 Dealer WebSocket so
//! Desktop Mystify and Official Spotify immediately see **"Mystify Android"** playing
//! and can control or transfer playback bidirectionally.

use crate::cast_connect_bridge::ConnectDeviceJson;
use crate::connect_wire::{
    decode_dealer_payload, from_gid, random_hex, random_uuid_v4, spotify_image_uri_to_https,
    Capabilities, Cluster, ClusterUpdate, ContextPlayerOptions, DeviceInfo, DeviceType,
    PlaybackQuality, ProvidedTrack, PutStateReason, PutStateRequest, RemoteState,
    SetVolumeCommand, TransferState,
};
use base64::{engine::general_purpose::STANDARD, Engine};
use mystify_core::{
    catalog::{self, Track, LIKED_SONGS_URI},
    client::{SPOTIFY_DESKTOP_VERSION, SPOTIFY_USER_AGENT},
    podcast, proxy, spclient, user_data, ApiClient, AuthSession, Pathfinder, SpClient,
};
use mystify_player::{Player, PlayerCommand, PlayerState, RepeatMode, UpcomingSource};
use ring::digest;
use ring::rand::{SecureRandom, SystemRandom};
use serde_json::{json, Value};
use std::collections::{BTreeMap, HashMap};
use std::sync::{Arc, RwLock};
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::sync::{mpsc, watch};
use tokio::time::timeout;

const SPCLIENT_CONNECT_BASE: &str = "https://spclient.wg.spotify.com/connect-state/v1";
const SPOTIFY_CLIENT_ID: &str = "65b708073fc0480ea92a077233ca87bd";
const MAX_WS_FRAME_BYTES: usize = 4 * 1024 * 1024;
const WS_ACCEPT_GUID: &str = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";

fn now_ms() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as u64)
        .unwrap_or(0)
}

fn valid_id(id: &str) -> bool {
    id.len() == 22 && id.bytes().all(|c| c.is_ascii_alphanumeric())
}

fn is_connect_item(uri: &str) -> bool {
    let Some((kind, id)) = uri.rsplit_once(':') else {
        return false;
    };
    matches!(kind, "spotify:track" | "spotify:episode") && valid_id(id)
}

fn load_or_create_device_id() -> String {
    let path = user_data::data_dir().join("connect_device_id.txt");
    if let Ok(raw) = std::fs::read_to_string(&path) {
        let trimmed = raw.trim().to_ascii_lowercase();
        if trimmed.len() == 32 && trimmed.bytes().all(|b| b.is_ascii_hexdigit()) {
            return trimmed;
        }
    }
    let id = random_hex(16);
    if let Some(parent) = path.parent() {
        let _ = std::fs::create_dir_all(parent);
    }
    let _ = std::fs::write(&path, &id);
    id
}

fn build_local_device_info(id: &str, volume: f32) -> DeviceInfo {
    DeviceInfo {
        name: "Mystify Android".into(),
        device_id: id.into(),
        device_type: DeviceType::Smartphone,
        device_software_version: SPOTIFY_DESKTOP_VERSION.into(),
        spirc_version: "3.2.6".into(),
        volume: (volume.clamp(0.0, 1.0) * 65_535.0).round() as u32,
        can_play: true,
        is_private_session: false,
        client_id: SPOTIFY_CLIENT_ID.into(),
        brand: "Mystify".into(),
        model: "Android".into(),
        license: if spclient::account_free() {
            "free".into()
        } else {
            "premium".into()
        },
        capabilities: Capabilities {
            can_be_player: true,
            is_controllable: true,
            is_observable: true,
            volume_steps: 100,
            command_acks: true,
            needs_full_player_state: true,
            supports_playlist_v2: true,
            supports_transfer_command: true,
            supports_command_request: true,
            supports_set_options_command: true,
            supports_gzip_pushes: true,
            supports_ping_request: true,
            supported_types: vec!["audio/track".into(), "audio/episode".into()],
            ..Default::default()
        },
        ..Default::default()
    }
}

fn initial_put_state(id: &str, volume: f32) -> PutStateRequest {
    PutStateRequest {
        device_info: build_local_device_info(id, volume),
        player_state: RemoteState::default(),
        transfer_data: Vec::new(),
        member_type: 2, // CONNECT_STATE
        is_active: false,
        put_state_reason: PutStateReason::NewConnection,
        message_id: 1,
        client_side_timestamp: now_ms(),
        ..Default::default()
    }
}

fn provided_track(track: &Track, provider: &str, index: usize) -> ProvidedTrack {
    let mut metadata = BTreeMap::new();
    metadata.insert("title".into(), track.title.clone());
    metadata.insert("artist_name".into(), track.artist_names.clone());
    metadata.insert("duration".into(), track.duration_ms.to_string());
    if let Some(ref album) = track.album {
        metadata.insert("album_title".into(), album.name.clone());
    }
    if let Some(url) = track.art.pick(640) {
        if let Some(img_id) = url.strip_prefix("https://i.scdn.co/image/") {
            metadata.insert("image_url".into(), format!("spotify:image:{img_id}"));
        }
    }
    ProvidedTrack {
        uri: track.uri.clone(),
        uid: format!("{provider}:{index}"),
        metadata,
        provider: provider.into(),
        album_uri: track
            .album
            .as_ref()
            .map(|a| a.uri.clone())
            .unwrap_or_default(),
        artist_uri: track
            .artists
            .first()
            .map(|a| a.uri.clone())
            .unwrap_or_default(),
    }
}

fn build_playback_quality(
    quality: spclient::AudioQuality,
    format: Option<u32>,
    sample_rate: u32,
) -> PlaybackQuality {
    use spclient::AudioQuality;
    let (bitrate_level, hifi_status, bit_depth) = match format {
        Some(22) => (6, 2, 24),
        Some(16) => (5, 2, 16),
        Some(2) => (4, 1, 0),
        Some(1) => (3, 1, 0),
        Some(0) => (2, 1, 0),
        _ => (0, 1, 0),
    };
    let target = match quality {
        AudioQuality::Auto => bitrate_level,
        AudioQuality::Lossless => 5,
        AudioQuality::VeryHigh => 4,
        AudioQuality::High => 3,
        AudioQuality::Normal | AudioQuality::Low => 2,
    };
    PlaybackQuality {
        bitrate_level,
        strategy: if format == Some(100) { 5 } else { 1 },
        target_bitrate_level: target,
        target_bitrate_available: target != 0 && bitrate_level >= target,
        hifi_status,
        playing_sample_rate_hz: sample_rate as i32,
        playing_bit_depth: bit_depth,
    }
}

fn controllable(s: &PlayerState) -> bool {
    s.now_playing.as_ref().is_some_and(|t| is_connect_item(&t.uri))
}

fn player_is_active(s: &PlayerState) -> bool {
    (s.is_playing() || s.audio_loading) && controllable(s)
}

/// Pure state publisher translating `PlayerState` snapshots into `PutStateRequest` protobufs.
pub struct ConnectPublisher {
    pub request: PutStateRequest,
    previous: Arc<PlayerState>,
    sent: Instant,
    dirty: bool,
    activating: bool,
    pub yielding: bool,
    revision: i64,
    needs_state_updates: bool,
}

impl ConnectPublisher {
    pub fn new(id: &str, initial_state: Arc<PlayerState>) -> Self {
        Self {
            request: initial_put_state(id, initial_state.volume),
            previous: initial_state,
            sent: Instant::now(),
            dirty: false,
            activating: false,
            yielding: false,
            revision: 0,
            needs_state_updates: false,
        }
    }

    pub fn acknowledge(&mut self, from: String, message_id: u32) {
        self.request.last_command_sent_by_device_id = from;
        self.request.last_command_message_id = message_id;
        self.dirty = true;
    }

    pub fn set_private_session(&mut self, on: bool) {
        if self.request.device_info.is_private_session != on {
            self.request.device_info.is_private_session = on;
            self.dirty = true;
        }
    }

    pub fn activate(&mut self) {
        self.yielding = false;
        self.activating = true;
    }

    pub fn registered(&mut self, cluster: &Cluster) -> bool {
        self.request.last_command_sent_by_device_id.clear();
        self.request.last_command_message_id = 0;
        self.revision = i64::MIN;
        self.dirty = self.request.is_active;
        self.observe(cluster)
    }

    pub fn observe(&mut self, cluster: &Cluster) -> bool {
        if cluster.changed_timestamp_ms <= self.revision {
            return false;
        }
        self.revision = cluster.changed_timestamp_ms;
        if cluster.needs_state_updates && !self.needs_state_updates && self.request.is_active {
            self.dirty = true;
        }
        self.needs_state_updates = cluster.needs_state_updates;
        if self.request.is_active
            && !self.activating
            && !self.yielding
            && !cluster.active_device_id.is_empty()
            && cluster.active_device_id != self.request.device_info.device_id
        {
            self.yielding = true;
            self.dirty = true;
            return true;
        }
        false
    }

    pub fn update(&mut self, s: Arc<PlayerState>) -> bool {
        let old = &self.previous;
        let was_active = self.request.is_active;
        if self.yielding && player_is_active(&s) {
            return false;
        }
        if self.activating && !player_is_active(&s) && !s.paused && s.error.is_none() {
            return false;
        }
        let is_active = !self.yielding
            && (player_is_active(&s)
                || (s.paused && (was_active || self.activating) && controllable(&s)));
        self.yielding = false;
        self.activating = false;

        let elapsed = self.sent.elapsed().as_millis() as u64;
        let expected = old
            .position_ms
            .saturating_add(if old.is_playing() { elapsed } else { 0 });
        let changed_track = old.now_playing.as_ref().map(|t| &t.uri)
            != s.now_playing.as_ref().map(|t| &t.uri)
            || old.finished_serial != s.finished_serial
            || old.playback_generation != s.playback_generation
            || old.context_index != s.context_index;
        let changed_queue = !Arc::ptr_eq(&old.upcoming, &s.upcoming);
        let changed = changed_track
            || changed_queue
            || old.context_uri != s.context_uri
            || old.paused != s.paused
            || old.playing != s.playing
            || old.audio_loading != s.audio_loading
            || old.shuffle != s.shuffle
            || old.repeat != s.repeat
            || s.position_ms.abs_diff(expected) > 800
            || (s.is_playing() && elapsed > 30_000);

        if !self.dirty
            && was_active == is_active
            && !(is_active && changed)
            && (s.volume - old.volume).abs() < 0.001
        {
            return false;
        }

        let r = &mut self.request;
        r.message_id = r.message_id.wrapping_add(1).max(1);
        r.client_side_timestamp = now_ms();
        r.put_state_reason = if was_active && !is_active {
            PutStateReason::BecameInactive
        } else if (old.volume - s.volume).abs() >= 0.001 && (!is_active || !changed) {
            PutStateReason::VolumeChanged
        } else {
            PutStateReason::PlayerStateChanged
        };
        r.device_info.volume = (s.volume.clamp(0.0, 1.0) * 65_535.0).round() as u32;
        r.device_info.license = if spclient::account_free() {
            "free".into()
        } else {
            "premium".into()
        };
        r.is_active = is_active;

        if is_active {
            if let Some(ref t) = s.now_playing {
                let p = &mut r.player_state;
                if !was_active || old.context_uri != s.context_uri || p.session_id.is_empty() {
                    p.session_id = random_uuid_v4();
                }
                if !was_active || changed_track || p.playback_id.is_empty() {
                    let pid = random_hex(16);
                    p.playback_id = pid.clone();
                    p.logical_playback_identifier = pid;
                    r.started_playing_at = r.client_side_timestamp;
                    r.has_been_playing_for_ms = 0;
                } else if old.is_playing() {
                    r.has_been_playing_for_ms = r.has_been_playing_for_ms.saturating_add(elapsed);
                }
                p.timestamp = r.client_side_timestamp as i64;
                p.context_uri = if s.context_uri.starts_with("spotify:")
                    && !s.context_uri.starts_with("spotify:local")
                {
                    s.context_uri.clone()
                } else {
                    t.uri.clone()
                };
                p.context_url = format!("context://{}", p.context_uri);
                let mut pt = provided_track(t, "context", s.context_index);
                pt.metadata.insert("context_uri".into(), p.context_uri.clone());
                pt.metadata.insert("requested_uri".into(), t.uri.clone());
                pt.metadata.insert("track_player".into(), "audio".into());
                pt.metadata.insert("media.type".into(), "audio".into());
                pt.metadata.insert("playback_speed".into(), "1.000000".into());
                p.track = Some(pt);

                p.context_metadata.insert("uri".into(), p.context_uri.clone());
                p.context_metadata.insert("play_source".into(), "local_play".into());
                if !s.context_label.is_empty() {
                    p.context_metadata
                        .insert("context_description".into(), s.context_label.clone());
                }
                p.play_origin_feature = "partner_api_client".into();
                p.play_origin_referrer = "app_integration".into();
                p.playback_quality = Some(build_playback_quality(
                    spclient::audio_quality(),
                    s.stream_format,
                    s.sample_rate,
                ));
                p.index_track = s.context_index as u32;
                p.position_as_of_timestamp = s.position_ms as i64;
                p.position = p.position_as_of_timestamp;
                p.duration = s.duration_ms as i64;
                p.playback_speed = 1.0;
                p.is_playing = true;
                p.is_paused = s.paused;
                p.is_buffering = s.audio_loading;
                p.options = ContextPlayerOptions {
                    shuffling_context: s.shuffle,
                    repeating_track: s.repeat == RepeatMode::Track,
                    repeating_context: s.repeat == RepeatMode::Context,
                };
                if !was_active || changed_queue || changed_track {
                    p.queue_revision = random_hex(16);
                    p.next_tracks = s
                        .upcoming
                        .iter()
                        .filter(|n| is_connect_item(&n.track.uri))
                        .take(20)
                        .map(|n| {
                            let (provider, index) = match n.source {
                                UpcomingSource::UserQueue(i) => ("queue", i),
                                UpcomingSource::Context(i) => ("context", i),
                                UpcomingSource::SmartShuffle(i) => ("smart_shuffle", i),
                                UpcomingSource::Autoplay(i) => ("autoplay", i),
                            };
                            provided_track(&n.track, provider, index)
                        })
                        .collect();
                }
                r.transfer_data = TransferState::from_remote(p).encode();
            }
        } else {
            r.player_state = RemoteState::default();
            r.transfer_data.clear();
            r.started_playing_at = 0;
            r.has_been_playing_for_ms = 0;
        }

        self.sent = Instant::now();
        self.previous = s;
        self.dirty = false;
        true
    }
}

// --- Live shared snapshot exposed to JNI / CastConnectBridge ---

#[derive(Clone, Debug, Default)]
pub struct RemoteUpcomingTrack {
    pub uri: String,
    pub title: String,
    pub artists: String,
    pub album: String,
    pub album_uri: String,
    pub artist_uri: String,
    pub art_url: Option<String>,
    pub duration_ms: u64,
    pub from_queue: bool,
}

#[derive(Clone, Debug)]
pub struct RemotePlaybackSnapshot {
    pub active_device_id: String,
    pub active_device_name: String,
    pub active_device_kind: String,
    pub volume_percent: u32,
    pub track_uri: String,
    pub title: String,
    pub artists: String,
    pub album: String,
    pub album_uri: String,
    pub artist_uri: String,
    pub art_url: Option<String>,
    pub context_uri: String,
    pub context_label: String,
    pub is_playing: bool,
    pub is_paused: bool,
    pub is_buffering: bool,
    pub position_as_of_timestamp_ms: u64,
    pub timestamp_ms: u64,
    pub clock_offset_ms: i64,
    pub playback_speed: f64,
    pub duration_ms: u64,
    pub shuffle: bool,
    pub repeat: RepeatMode,
    pub upcoming: Vec<RemoteUpcomingTrack>,
}

impl Default for RemotePlaybackSnapshot {
    fn default() -> Self {
        Self {
            active_device_id: String::new(),
            active_device_name: String::new(),
            active_device_kind: String::new(),
            volume_percent: 0,
            track_uri: String::new(),
            title: String::new(),
            artists: String::new(),
            album: String::new(),
            album_uri: String::new(),
            artist_uri: String::new(),
            art_url: None,
            context_uri: String::new(),
            context_label: String::new(),
            is_playing: false,
            is_paused: false,
            is_buffering: false,
            position_as_of_timestamp_ms: 0,
            timestamp_ms: 0,
            clock_offset_ms: 0,
            playback_speed: 1.0,
            duration_ms: 0,
            shuffle: false,
            repeat: RepeatMode::Off,
            upcoming: Vec::new(),
        }
    }
}

impl RemotePlaybackSnapshot {
    pub fn interpolated_position_ms(&self, now_epoch_ms: u64) -> u64 {
        if self.is_paused || !self.is_playing || self.is_buffering || self.timestamp_ms == 0 {
            return if self.duration_ms > 0 {
                self.position_as_of_timestamp_ms.min(self.duration_ms)
            } else {
                self.position_as_of_timestamp_ms
            };
        }
        let speed = if self.playback_speed > 0.0 { self.playback_speed } else { 1.0 };
        let server_now_ms = if self.clock_offset_ms >= 0 {
            now_epoch_ms.saturating_sub(self.clock_offset_ms as u64)
        } else {
            now_epoch_ms.saturating_add(self.clock_offset_ms.unsigned_abs())
        };
        let elapsed = server_now_ms.saturating_sub(self.timestamp_ms).min(600_000);
        let pos = self
            .position_as_of_timestamp_ms
            .saturating_add((elapsed as f64 * speed) as u64);
        if self.duration_ms > 0 {
            pos.min(self.duration_ms)
        } else {
            pos
        }
    }
}

fn extract_metadata_artists(meta: &BTreeMap<String, String>) -> String {
    let mut artist_list = Vec::new();
    if let Some(a) = meta.get("artist_name").filter(|s| !s.trim().is_empty()) {
        artist_list.push(a.trim().to_string());
    }
    for idx in 1..=6 {
        let key = format!("artist_name:{idx}");
        if let Some(a) = meta.get(&key).filter(|s| !s.trim().is_empty()) {
            let trimmed = a.trim();
            if !artist_list.iter().any(|x| x == trimmed) {
                artist_list.push(trimmed.to_string());
            }
        }
    }
    artist_list.join(", ")
}

fn extract_metadata_art(meta: &BTreeMap<String, String>) -> Option<String> {
    ["image_xlarge_url", "image_large_url", "image_url", "image_small_url"]
        .iter()
        .find_map(|k| meta.get(*k).and_then(|v| spotify_image_uri_to_https(v)))
}

pub fn extract_remote_playback(cluster: &Cluster, local_id: &str) -> Option<RemotePlaybackSnapshot> {
    if cluster.active_device_id.is_empty() || cluster.active_device_id == local_id {
        return None;
    }
    let ps = cluster.player_state.as_ref()?;
    let tr = ps.track.as_ref()?;
    let track_uri = tr.uri.trim().to_string();
    if track_uri.is_empty() {
        return None;
    }

    let title = tr.metadata.get("title").cloned().unwrap_or_default();
    let artists = extract_metadata_artists(&tr.metadata);
    let album = tr.metadata.get("album_title").cloned().unwrap_or_default();
    let album_uri = if !tr.album_uri.is_empty() {
        tr.album_uri.clone()
    } else {
        tr.metadata.get("album_uri").cloned().unwrap_or_default()
    };
    let artist_uri = if !tr.artist_uri.is_empty() {
        tr.artist_uri.clone()
    } else {
        tr.metadata.get("artist_uri").cloned().unwrap_or_default()
    };
    let art_url = extract_metadata_art(&tr.metadata);
    let upcoming: Vec<RemoteUpcomingTrack> = ps
        .next_tracks
        .iter()
        .filter(|nt| {
            let u = nt.uri.trim();
            !u.is_empty() && u != "spotify:delimiter"
        })
        .take(40)
        .map(|nt| {
            let u = nt.uri.trim().to_string();
            let t_title = nt.metadata.get("title").cloned().unwrap_or_default();
            let t_artists = extract_metadata_artists(&nt.metadata);
            let t_album = nt.metadata.get("album_title").cloned().unwrap_or_default();
            let t_album_uri = if !nt.album_uri.is_empty() {
                nt.album_uri.clone()
            } else {
                nt.metadata.get("album_uri").cloned().unwrap_or_default()
            };
            let t_artist_uri = if !nt.artist_uri.is_empty() {
                nt.artist_uri.clone()
            } else {
                nt.metadata.get("artist_uri").cloned().unwrap_or_default()
            };
            let t_dur = nt
                .metadata
                .get("duration")
                .and_then(|s| s.parse::<u64>().ok())
                .unwrap_or(0);
            RemoteUpcomingTrack {
                uri: u,
                title: t_title,
                artists: t_artists,
                album: t_album,
                album_uri: t_album_uri,
                artist_uri: t_artist_uri,
                art_url: extract_metadata_art(&nt.metadata),
                duration_ms: t_dur,
                from_queue: nt.provider == "queue",
            }
        })
        .collect();
    let duration_ms = if ps.duration > 0 {
        ps.duration as u64
    } else {
        tr.metadata
            .get("duration")
            .and_then(|s| s.parse::<u64>().ok())
            .unwrap_or(0)
    };
    let position_as_of_timestamp_ms = if ps.position_as_of_timestamp > 0 {
        ps.position_as_of_timestamp as u64
    } else {
        ps.position.max(0) as u64
    };
    let timestamp_ms = if ps.timestamp > 0 {
        ps.timestamp as u64
    } else {
        now_ms()
    };
    let clock_offset_ms = if cluster.changed_timestamp_ms > 0 {
        let diff = now_ms() as i64 - cluster.changed_timestamp_ms;
        if diff.abs() <= 15_000 { diff } else { 0 }
    } else {
        0
    };
    let context_label = ps
        .context_metadata
        .get("context_description")
        .cloned()
        .unwrap_or_default();
    let dev = cluster.devices.get(&cluster.active_device_id);
    let active_device_name = dev
        .map(|d| d.name.trim())
        .filter(|s| !s.is_empty())
        .unwrap_or("Spotify device")
        .to_string();
    let active_device_kind = dev
        .map(|d| d.device_type.label())
        .unwrap_or("Device")
        .to_string();
    let volume_percent = dev
        .map(|d| ((d.volume.min(65_535) as f64 / 65_535.0) * 100.0).round() as u32)
        .unwrap_or(80)
        .min(100);
    let repeat = if ps.options.repeating_track {
        RepeatMode::Track
    } else if ps.options.repeating_context {
        RepeatMode::Context
    } else {
        RepeatMode::Off
    };

    Some(RemotePlaybackSnapshot {
        active_device_id: cluster.active_device_id.clone(),
        active_device_name,
        active_device_kind,
        volume_percent,
        track_uri,
        title,
        artists,
        album,
        album_uri,
        artist_uri,
        art_url,
        context_uri: ps.context_uri.clone(),
        context_label,
        is_playing: ps.is_playing,
        is_paused: ps.is_paused,
        is_buffering: ps.is_buffering,
        position_as_of_timestamp_ms,
        timestamp_ms,
        clock_offset_ms,
        playback_speed: if ps.playback_speed > 0.0 { ps.playback_speed } else { 1.0 },
        duration_ms,
        shuffle: ps.options.shuffling_context,
        repeat,
        upcoming,
    })
}

#[derive(Clone, Debug, Default)]
pub struct LiveConnectSnapshot {
    pub local_id: String,
    pub connection_id: String,
    pub connected: bool,
    pub devices: Vec<ConnectDeviceJson>,
    pub remote_playback: Option<RemotePlaybackSnapshot>,
}

fn cluster_to_devices(cluster: &Cluster, local_id: &str) -> Vec<ConnectDeviceJson> {
    let mut out = Vec::with_capacity(cluster.devices.len());
    for (key, d) in &cluster.devices {
        let id = if d.device_id.is_empty() { key } else { &d.device_id };
        if id.is_empty() || d.capabilities.hidden || id == local_id {
            continue;
        }
        let vol_pct = ((d.volume.min(65_535) as f64 / 65_535.0) * 100.0).round() as u32;
        out.push(ConnectDeviceJson {
            id: id.clone(),
            name: if d.name.is_empty() {
                "Spotify device".into()
            } else {
                d.name.clone()
            },
            kind: d.device_type.label().into(),
            is_active: !cluster.active_device_id.is_empty() && id == &cluster.active_device_id,
            is_restricted: !d.capabilities.is_controllable || d.is_offline || d.capabilities.connect_disabled,
            volume_percent: vol_pct.min(100),
        });
    }
    out.sort_by(|a, b| b.is_active.cmp(&a.is_active).then_with(|| a.name.cmp(&b.name)));
    out
}

pub struct ConnectHandle {
    shutdown: watch::Sender<bool>,
    snapshot: Arc<RwLock<LiveConnectSnapshot>>,
    private_session: Arc<std::sync::atomic::AtomicBool>,
}

impl ConnectHandle {
    pub fn spawn(session: AuthSession, api: ApiClient, player: Player) -> Self {
        Self::spawn_with_privacy(session, api, player, false)
    }

    pub fn spawn_with_privacy(
        session: AuthSession,
        api: ApiClient,
        player: Player,
        initial_private: bool,
    ) -> Self {
        let local_id = load_or_create_device_id();
        let (shutdown, mut shutdown_rx) = watch::channel(false);
        let private_session = Arc::new(std::sync::atomic::AtomicBool::new(initial_private));
        let private_ref = private_session.clone();
        let snapshot = Arc::new(RwLock::new(LiveConnectSnapshot {
            local_id: local_id.clone(),
            ..Default::default()
        }));
        let snap_ref = snapshot.clone();

        tokio::spawn(async move {
            let mut delay_secs = 1u64;
            let mut publisher = ConnectPublisher::new(&local_id, player.snapshot());
            publisher.set_private_session(private_ref.load(std::sync::atomic::Ordering::Relaxed));
            while !*shutdown_rx.borrow() {
                let opened = tokio::select! {
                    biased;
                    _ = shutdown_rx.changed() => break,
                    r = timeout(Duration::from_secs(15), DealerLink::open(&session, &local_id)) => {
                        r.unwrap_or(Err("Dealer timed out"))
                    }
                };

                let err = match opened {
                    Err(e) => e,
                    Ok(mut link) => {
                        let started = Instant::now();
                        let res = tokio::select! {
                            biased;
                            _ = shutdown_rx.changed() => {
                                let _ = timeout(Duration::from_secs(3), link.close()).await;
                                break;
                            }
                            r = link.listen(&api, &player, &snap_ref, &mut publisher, &private_ref) => r,
                        };
                        if started.elapsed().as_secs() > 30 {
                            delay_secs = 1;
                        }
                        res.err().unwrap_or("Disconnected")
                    }
                };

                if let Ok(mut guard) = snap_ref.write() {
                    guard.connected = false;
                }
                if matches!(err, "Rate limited" | "Connect access denied") {
                    delay_secs = 120;
                }
                tokio::select! {
                    biased;
                    _ = shutdown_rx.changed() => break,
                    _ = tokio::time::sleep(Duration::from_secs(delay_secs)) => {
                        delay_secs = (delay_secs * 2).min(15);
                    }
                }
            }
        });

        Self {
            shutdown,
            snapshot,
            private_session,
        }
    }

    pub fn set_private_session(&self, on: bool) {
        self.private_session
            .store(on, std::sync::atomic::Ordering::Relaxed);
    }

    pub fn snapshot(&self) -> LiveConnectSnapshot {
        self.snapshot
            .read()
            .map(|g| g.clone())
            .unwrap_or_default()
    }

    pub fn close(&self) {
        let _ = self.shutdown.send(true);
    }
}

// --- Cancel-Safe RFC 6455 WebSocket Client ---

enum WsFrame {
    Text(String),
    Ping(Vec<u8>),
    Pong,
    Close,
}

fn ws_accept_value(client_key: &str) -> String {
    let mut input = Vec::with_capacity(client_key.len() + WS_ACCEPT_GUID.len());
    input.extend_from_slice(client_key.as_bytes());
    input.extend_from_slice(WS_ACCEPT_GUID.as_bytes());
    let hash = digest::digest(&digest::SHA1_FOR_LEGACY_USE_ONLY, &input);
    STANDARD.encode(hash.as_ref())
}

fn encode_masked_ws_frame(opcode: u8, payload: &[u8], mask: [u8; 4]) -> Vec<u8> {
    let mut frame = Vec::with_capacity(payload.len() + 14);
    frame.push(0x80 | (opcode & 0x0f));
    let len = payload.len();
    if len <= 125 {
        frame.push(0x80 | len as u8);
    } else if len <= u16::MAX as usize {
        frame.push(0x80 | 126);
        frame.extend_from_slice(&(len as u16).to_be_bytes());
    } else {
        frame.push(0x80 | 127);
        frame.extend_from_slice(&(len as u64).to_be_bytes());
    }
    frame.extend_from_slice(&mask);
    for (i, b) in payload.iter().enumerate() {
        frame.push(*b ^ mask[i & 3]);
    }
    frame
}

async fn read_one_ws_frame<R: AsyncReadExt + Unpin>(reader: &mut R) -> Option<WsFrame> {
    let mut frag_buf: Vec<u8> = Vec::new();
    let mut in_text_frag = false;
    loop {
        let mut hdr = [0u8; 2];
        reader.read_exact(&mut hdr).await.ok()?;
        let fin = (hdr[0] & 0x80) != 0;
        let opcode = hdr[0] & 0x0f;
        let masked = (hdr[1] & 0x80) != 0;
        let len_code = hdr[1] & 0x7f;
        let payload_len = match len_code {
            0..=125 => len_code as usize,
            126 => {
                let mut ext = [0u8; 2];
                reader.read_exact(&mut ext).await.ok()?;
                u16::from_be_bytes(ext) as usize
            }
            127 => {
                let mut ext = [0u8; 8];
                reader.read_exact(&mut ext).await.ok()?;
                u64::from_be_bytes(ext) as usize
            }
            _ => return None,
        };
        if payload_len > MAX_WS_FRAME_BYTES || frag_buf.len().saturating_add(payload_len) > MAX_WS_FRAME_BYTES {
            return None;
        }
        let mut mask = [0u8; 4];
        if masked {
            reader.read_exact(&mut mask).await.ok()?;
        }
        let mut payload = vec![0u8; payload_len];
        if payload_len > 0 {
            reader.read_exact(&mut payload).await.ok()?;
            if masked {
                for (i, b) in payload.iter_mut().enumerate() {
                    *b ^= mask[i & 3];
                }
            }
        }
        match opcode {
            0x01 => {
                if fin {
                    let text = String::from_utf8(payload).ok()?;
                    return Some(WsFrame::Text(text));
                } else {
                    frag_buf.clear();
                    frag_buf.extend_from_slice(&payload);
                    in_text_frag = true;
                }
            }
            0x00 if in_text_frag => {
                frag_buf.extend_from_slice(&payload);
                if fin {
                    let text = String::from_utf8(std::mem::take(&mut frag_buf)).ok()?;
                    return Some(WsFrame::Text(text));
                }
            }
            0x09 => return Some(WsFrame::Ping(payload)),
            0x0a => return Some(WsFrame::Pong),
            0x08 => return Some(WsFrame::Close),
            _ => continue,
        }
    }
}

#[derive(Clone)]
struct ConnectHttp {
    session: AuthSession,
    http: reqwest::Client,
    device_id: String,
    connection_id: String,
}

impl ConnectHttp {
    async fn proto_request(
        &self,
        method: reqwest::Method,
        path: &str,
        body: Vec<u8>,
    ) -> Result<Vec<u8>, &'static str> {
        let token = self.session.token().await.map_err(|_| "Sign in again")?;
        let resp = self
            .http
            .request(method, format!("{SPCLIENT_CONNECT_BASE}/{path}"))
            .bearer_auth(&token)
            .header("app-platform", "Win32")
            .header("X-Spotify-Connection-Id", &self.connection_id)
            .header("Content-Type", "application/x-protobuf")
            .header("Accept", "application/x-protobuf")
            .header(reqwest::header::CONTENT_LENGTH, body.len())
            .body(body)
            .send()
            .await
            .map_err(|_| "Connect unavailable")?;
        match resp.status().as_u16() {
            200..=299 => resp
                .bytes()
                .await
                .map(|b| b.to_vec())
                .map_err(|_| "Incomplete response"),
            401 => {
                let _ = self.session.refresh_after_unauthorized(&token).await;
                Err("Refreshing session")
            }
            403 => Err("Connect access denied"),
            429 => Err("Rate limited"),
            _ => Err("Connect request failed"),
        }
    }

    async fn put_state(&self, req: &PutStateRequest) -> Result<Cluster, &'static str> {
        let body = req.encode();
        let data = self
            .proto_request(
                reqwest::Method::PUT,
                &format!("devices/{}", self.device_id),
                body,
            )
            .await?;
        Cluster::decode(&data).map_err(|_| "Invalid cluster")
    }

    async fn get_cluster(&self) -> Result<Cluster, &'static str> {
        let data = self
            .proto_request(
                reqwest::Method::GET,
                &format!("cluster?device_id={}", self.device_id),
                Vec::new(),
            )
            .await?;
        Cluster::decode(&data).map_err(|_| "Invalid cluster")
    }
}

struct DealerLink {
    writer: tokio::io::WriteHalf<reqwest::Upgraded>,
    rx: mpsc::Receiver<WsFrame>,
    reader_task: tokio::task::JoinHandle<()>,
    client: ConnectHttp,
}

impl Drop for DealerLink {
    fn drop(&mut self) {
        self.reader_task.abort();
    }
}

impl DealerLink {
    async fn open(session: &AuthSession, device_id: &str) -> Result<Self, &'static str> {
        let token = session.token().await.map_err(|_| "Sign in again")?;
        let mut nonce = [0u8; 16];
        SystemRandom::new()
            .fill(&mut nonce)
            .map_err(|_| "RNG unavailable")?;
        let ws_key = STANDARD.encode(nonce);

        let mut url = reqwest::Url::parse("https://dealer.g2.spotify.com:443/")
            .map_err(|_| "Dealer unavailable")?;
        url.query_pairs_mut().append_pair("access_token", &token);

        let ws_http = proxy::client_builder()
            .http1_only()
            .redirect(reqwest::redirect::Policy::none())
            .build()
            .map_err(|_| "HTTP unavailable")?;

        // Never propagate reqwest error strings (URL contains bearer token).
        let resp = ws_http
            .get(url)
            .header("Connection", "Upgrade")
            .header("Upgrade", "websocket")
            .header("Sec-WebSocket-Version", "13")
            .header("Sec-WebSocket-Key", &ws_key)
            .header("User-Agent", SPOTIFY_USER_AGENT)
            .header("App-Platform", "Win32")
            .header("Spotify-App-Version", SPOTIFY_DESKTOP_VERSION)
            .send()
            .await
            .map_err(|_| "Dealer unavailable")?;

        let expected_accept = ws_accept_value(&ws_key);
        let accept_ok = resp
            .headers()
            .get("Sec-WebSocket-Accept")
            .is_some_and(|v| v.as_bytes() == expected_accept.as_bytes());
        if resp.status() != reqwest::StatusCode::SWITCHING_PROTOCOLS || !accept_ok {
            return Err("Dealer handshake refused");
        }

        let upgraded = resp.upgrade().await.map_err(|_| "Dealer upgrade failed")?;
        let (mut reader, writer) = tokio::io::split(upgraded);
        let (tx, mut rx) = mpsc::channel::<WsFrame>(32);
        let reader_task = tokio::spawn(async move {
            while let Some(frame) = read_one_ws_frame(&mut reader).await {
                let is_close = matches!(frame, WsFrame::Close);
                if tx.send(frame).await.is_err() || is_close {
                    break;
                }
            }
        });

        let hello_text = match timeout(Duration::from_secs(6), rx.recv()).await {
            Ok(Some(WsFrame::Text(t))) => t,
            _ => {
                reader_task.abort();
                return Err("Dealer hello timed out");
            }
        };
        let hello: Value = serde_json::from_str(&hello_text).map_err(|_| "Invalid hello")?;
        let connection_id = hello["headers"]["Spotify-Connection-Id"]
            .as_str()
            .or_else(|| hello["headers"]["spotify-connection-id"].as_str())
            .filter(|s| !s.is_empty())
            .ok_or("Missing connection ID")?
            .to_string();

        let http = proxy::client_builder()
            .timeout(Duration::from_secs(8))
            .pool_idle_timeout(Duration::from_secs(20))
            .redirect(reqwest::redirect::Policy::none())
            .user_agent(SPOTIFY_USER_AGENT)
            .build()
            .map_err(|_| "HTTP unavailable")?;

        Ok(Self {
            writer,
            rx,
            reader_task,
            client: ConnectHttp {
                session: session.clone(),
                http,
                device_id: device_id.to_string(),
                connection_id,
            },
        })
    }

    async fn send_frame(&mut self, opcode: u8, payload: &[u8]) -> Result<(), &'static str> {
        let mut mask = [0u8; 4];
        let _ = SystemRandom::new().fill(&mut mask);
        let bytes = encode_masked_ws_frame(opcode, payload, mask);
        timeout(Duration::from_secs(5), self.writer.write_all(&bytes))
            .await
            .map_err(|_| "Send timed out")?
            .map_err(|_| "Disconnected")?;
        let _ = self.writer.flush().await;
        Ok(())
    }

    async fn send_json(&mut self, v: &Value) -> Result<(), &'static str> {
        let text = v.to_string();
        self.send_frame(0x01, text.as_bytes()).await
    }

    async fn close(&mut self) {
        let _ = self
            .client
            .proto_request(
                reqwest::Method::DELETE,
                &format!("devices/{}", self.client.device_id),
                Vec::new(),
            )
            .await;
        let _ = self.send_frame(0x08, &[]).await;
        self.reader_task.abort();
    }

    async fn listen(
        &mut self,
        api: &ApiClient,
        player: &Player,
        snap_ref: &Arc<RwLock<LiveConnectSnapshot>>,
        publisher: &mut ConnectPublisher,
        private_ref: &Arc<std::sync::atomic::AtomicBool>,
    ) -> Result<(), &'static str> {
        let id = self.client.device_id.clone();
        let conn_id = self.client.connection_id.clone();
        let mut init = initial_put_state(&id, player.snapshot().volume);
        init.device_info.is_private_session = private_ref.load(std::sync::atomic::Ordering::Relaxed);
        let cluster = self.client.put_state(&init).await?;
        if cluster.devices.get(&id).is_none_or(|d| d.is_offline) {
            return Err("Device registration failed");
        }
        if publisher.registered(&cluster) {
            player.send(PlayerCommand::SetPaused(true));
        }
        let mut remote_active = publish_live(snap_ref, &cluster, &id, &conn_id);
        let mut track_meta_cache: HashMap<String, Track> = HashMap::new();
        if remote_active {
            let needs_cluster = snap_ref
                .read()
                .ok()
                .and_then(|g| g.remote_playback.as_ref().map(|r| r.track_uri.clone()))
                .is_none();
            if needs_cluster {
                if let Ok(full_cluster) = self.client.get_cluster().await {
                    remote_active = publish_live(snap_ref, &full_cluster, &id, &conn_id);
                }
            }
            enrich_remote_metadata(api, snap_ref, &mut track_meta_cache).await;
        }

        let mut tick = tokio::time::interval(Duration::from_millis(250));
        tick.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Skip);
        let mut heartbeat = tokio::time::interval(Duration::from_secs(15));
        heartbeat.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Delay);
        let mut ping_sent: Option<Instant> = None;
        let mut last_refresh = Instant::now();
        let mut last_key = String::new();

        loop {
            let frame = tokio::select! {
                _ = heartbeat.tick() => {
                    if ping_sent.is_some() {
                        return Err("Dealer heartbeat timed out");
                    }
                    self.send_json(&json!({"type":"ping"})).await?;
                    ping_sent = Some(Instant::now());
                    continue;
                }
                _ = tick.tick() => {
                    if ping_sent.is_some_and(|t| t.elapsed() > Duration::from_secs(10)) {
                        return Err("Dealer heartbeat timed out");
                    }
                    let snap = player.snapshot();
                    publisher.set_private_session(private_ref.load(std::sync::atomic::Ordering::Relaxed));
                    if publisher.update(snap) {
                        if publisher.request.put_state_reason == PutStateReason::BecameInactive {
                            let _ = self
                                .client
                                .proto_request(
                                    reqwest::Method::PUT,
                                    &format!("devices/{id}/inactive?notify=false"),
                                    Vec::new(),
                                )
                                .await;
                        } else {
                            let c = self.client.put_state(&publisher.request).await?;
                            remote_active = publish_live(snap_ref, &c, &id, &conn_id);
                            if publisher.observe(&c) {
                                player.send(PlayerCommand::SetPaused(true));
                            }
                        }
                        last_refresh = Instant::now();
                    } else {
                        let every = if remote_active {
                            Duration::from_secs(3)
                        } else {
                            Duration::from_secs(15)
                        };
                        if last_refresh.elapsed() >= every {
                            last_refresh = Instant::now();
                            if let Ok(c) = self.client.get_cluster().await {
                                remote_active = publish_live(snap_ref, &c, &id, &conn_id);
                                if remote_active {
                                    enrich_remote_metadata(api, snap_ref, &mut track_meta_cache).await;
                                }
                                if publisher.observe(&c) {
                                    player.send(PlayerCommand::SetPaused(true));
                                }
                            }
                        }
                    }
                    continue;
                }
                maybe_frame = self.rx.recv() => match maybe_frame {
                    Some(f) => f,
                    None => return Err("Disconnected"),
                }
            };

            match frame {
                WsFrame::Ping(p) => {
                    self.send_frame(0x0a, &p).await?;
                }
                WsFrame::Pong => {
                    ping_sent = None;
                }
                WsFrame::Close => return Err("Dealer closed connection"),
                WsFrame::Text(text) => {
                    let Ok(v) = serde_json::from_str::<Value>(&text) else {
                        continue;
                    };
                    match v["type"].as_str() {
                        Some("pong") => ping_sent = None,
                        Some("ping") => self.send_json(&json!({"type":"pong"})).await?,
                        Some("message") => {
                            let Some(uri) = v["uri"].as_str().and_then(|u| u.strip_prefix("hm://connect-state/v1/")) else {
                                continue;
                            };
                            let Some(bytes) = decode_dealer_payload(&v["payloads"][0]) else {
                                continue;
                            };
                            if uri == "cluster" {
                                if let Ok(update) = ClusterUpdate::decode(&bytes) {
                                    remote_active = publish_live(snap_ref, &update.cluster, &id, &conn_id);
                                    if remote_active {
                                        enrich_remote_metadata(api, snap_ref, &mut track_meta_cache).await;
                                    }
                                    if publisher.observe(&update.cluster) {
                                        player.send(PlayerCommand::SetPaused(true));
                                    }
                                }
                            } else if uri == "connect/volume" {
                                if let Ok(cmd) = SetVolumeCommand::decode(&bytes) {
                                    player.set_volume(cmd.volume.clamp(0, 65_535) as f32 / 65_535.0);
                                    publisher.acknowledge(cmd.sent_by_device_id, cmd.message_id);
                                }
                            }
                        }
                        Some("request") => {
                            let Some(key) = v["key"].as_str().filter(|s| !s.is_empty()) else {
                                continue;
                            };
                            let mut success = key == last_key || v["message_ident"] == "hm://connect-state/v1/ping";
                            if !success && v["message_ident"] == "hm://connect-state/v1/player/command" {
                                if let Some(body) = extract_command(&v) {
                                    let cmd = &body["command"];
                                    let is_start = matches!(cmd["endpoint"].as_str(), Some("transfer" | "play"));
                                    if (is_start || (publisher.request.is_active && !publisher.yielding))
                                        && timeout(Duration::from_secs(8), apply_remote_command(cmd, api, player))
                                            .await
                                            .ok()
                                            .flatten()
                                            .is_some()
                                    {
                                        publisher.acknowledge(
                                            body["sent_by_device_id"].as_str().unwrap_or_default().into(),
                                            body["message_id"].as_u64().unwrap_or_default() as u32,
                                        );
                                        if is_start {
                                            publisher.activate();
                                        }
                                        last_key = key.into();
                                        success = true;
                                    }
                                }
                            }
                            self.send_json(&json!({"type":"reply","key":key,"payload":{"success":success}})).await?;
                        }
                        _ => {}
                    }
                }
            }
        }
    }
}

fn publish_live(
    snap_ref: &Arc<RwLock<LiveConnectSnapshot>>,
    cluster: &Cluster,
    local_id: &str,
    conn_id: &str,
) -> bool {
    let devices = cluster_to_devices(cluster, local_id);
    let remote_active = !cluster.active_device_id.is_empty() && cluster.active_device_id != local_id;
    let extracted = if remote_active {
        extract_remote_playback(cluster, local_id)
    } else {
        None
    };
    if let Ok(mut guard) = snap_ref.write() {
        guard.local_id = local_id.to_string();
        guard.connection_id = conn_id.to_string();
        guard.connected = true;
        guard.devices = devices;
        if !remote_active {
            guard.remote_playback = None;
        } else if let Some(mut rp) = extracted {
            if let Some(prev) = guard.remote_playback.as_ref().filter(|p| p.track_uri == rp.track_uri) {
                if rp.title.is_empty() {
                    rp.title = prev.title.clone();
                }
                if rp.artists.is_empty() {
                    rp.artists = prev.artists.clone();
                }
                if rp.album.is_empty() {
                    rp.album = prev.album.clone();
                }
                if rp.art_url.is_none() {
                    rp.art_url = prev.art_url.clone();
                }
                if rp.album_uri.is_empty() {
                    rp.album_uri = prev.album_uri.clone();
                }
                if rp.artist_uri.is_empty() {
                    rp.artist_uri = prev.artist_uri.clone();
                }
                if rp.duration_ms == 0 {
                    rp.duration_ms = prev.duration_ms;
                }
                if rp.upcoming.is_empty() && !prev.upcoming.is_empty() {
                    rp.upcoming = prev.upcoming.clone();
                }
            }
            guard.remote_playback = Some(rp);
        } else if guard
            .remote_playback
            .as_ref()
            .is_some_and(|r| r.active_device_id != cluster.active_device_id)
        {
            guard.remote_playback = None;
        }
    }
    remote_active
}

async fn enrich_remote_metadata(
    api: &ApiClient,
    snap_ref: &Arc<RwLock<LiveConnectSnapshot>>,
    cache: &mut HashMap<String, Track>,
) {
    let target_uri = match snap_ref.read() {
        Ok(guard) => guard
            .remote_playback
            .as_ref()
            .filter(|r| is_connect_item(&r.track_uri) && (r.title.is_empty() || r.art_url.is_none()))
            .map(|r| r.track_uri.clone()),
        Err(_) => None,
    };
    let Some(uri) = target_uri else {
        return;
    };
    let track = if let Some(cached) = cache.get(&uri) {
        Some(cached.clone())
    } else {
        let pf = Pathfinder::new(api.clone());
        match timeout(Duration::from_secs(5), catalog::load_track(&pf, &uri)).await {
            Ok(Ok(t)) => {
                if cache.len() >= 64 {
                    cache.clear();
                }
                cache.insert(uri.clone(), t.clone());
                Some(t)
            }
            _ => None,
        }
    };
    let Some(t) = track else {
        return;
    };
    if let Ok(mut guard) = snap_ref.write() {
        if let Some(rp) = guard.remote_playback.as_mut().filter(|r| r.track_uri == uri) {
            if rp.title.is_empty() {
                rp.title = t.title.clone();
            }
            if rp.artists.is_empty() {
                rp.artists = t.artist_names.clone();
            }
            if rp.album.is_empty() {
                rp.album = t.album.as_ref().map(|a| a.name.clone()).unwrap_or_default();
            }
            if rp.album_uri.is_empty() {
                rp.album_uri = t.album.as_ref().map(|a| a.uri.clone()).unwrap_or_default();
            }
            if rp.artist_uri.is_empty() {
                rp.artist_uri = t.artists.first().map(|a| a.uri.clone()).unwrap_or_default();
            }
            if rp.art_url.is_none() {
                rp.art_url = t
                    .art
                    .sources
                    .iter()
                    .max_by_key(|s| s.width.unwrap_or(0))
                    .map(|s| s.url.as_str())
                    .and_then(spotify_image_uri_to_https);
            }
            if rp.duration_ms == 0 {
                rp.duration_ms = t.duration_ms;
            }
        }
    }
}

fn extract_command(v: &Value) -> Option<Value> {
    if let Some(data) = v["payload"].get("compressed") {
        serde_json::from_slice(&decode_dealer_payload(data)?).ok()
    } else {
        v["payload"].as_object().map(|_| v["payload"].clone())
    }
}

fn apply_options(opts: &Value, player: &Player) -> bool {
    let shuffle = opts["shuffling_context"].as_bool();
    let repeat_ctx = opts["repeating_context"].as_bool();
    let repeat_trk = opts["repeating_track"].as_bool();
    if let Some(on) = shuffle {
        player.set_shuffle(on);
    }
    if repeat_trk.is_some() || repeat_ctx.is_some() {
        player.set_repeat(if repeat_trk == Some(true) {
            RepeatMode::Track
        } else if repeat_ctx == Some(true) {
            RepeatMode::Context
        } else {
            RepeatMode::Off
        });
    }
    shuffle.is_some() || repeat_ctx.is_some() || repeat_trk.is_some()
}

async fn resolve_context_tracks(
    api: &ApiClient,
    context_uri: &str,
    target_uri: &str,
) -> Option<(String, String, Vec<Track>)> {
    let pf = Pathfinder::new(api.clone());
    let sp = SpClient::new(api.clone());
    if context_uri == LIKED_SONGS_URI || (context_uri.starts_with("spotify:user:") && context_uri.ends_with(":collection")) {
        if let Ok(page) = catalog::load_liked_songs_for(&sp, api, None).await {
            return Some((page.title, page.uri, page.tracks));
        }
    } else if context_uri.starts_with("spotify:album:") {
        if let Ok(page) = catalog::load_album(&pf, context_uri).await {
            return Some((page.title, page.uri, page.tracks));
        }
    } else if context_uri.starts_with("spotify:playlist:") {
        if let Ok(page) = catalog::load_playlist(&sp, api, context_uri).await {
            return Some((page.title, page.uri, page.tracks));
        }
    } else if context_uri.starts_with("spotify:artist:") {
        if let Ok(page) = catalog::load_artist(&pf, context_uri).await {
            return Some((page.name, page.uri, page.top_tracks));
        }
    } else if context_uri.starts_with("spotify:show:") {
        if let Ok(page) = podcast::load_show(&pf, context_uri, 0, 50).await {
            let tracks: Vec<Track> = page.episodes.into_iter().map(|e| e.as_track()).collect();
            return Some((page.show.name, page.show.uri, tracks));
        }
    }
    if is_connect_item(target_uri) {
        if let Ok(track) = catalog::load_track(&pf, target_uri).await {
            return Some((track.title.clone(), target_uri.to_string(), vec![track]));
        }
    }
    None
}

async fn apply_remote_command(c: &Value, api: &ApiClient, player: &Player) -> Option<()> {
    let s = player.snapshot();
    let endpoint = c["endpoint"].as_str().unwrap_or_default();
    if !matches!(endpoint, "play" | "transfer") && !controllable(&s) {
        return None;
    }
    match endpoint {
        "transfer" => {
            let bytes = decode_dealer_payload(&c["data"])?;
            let ts = TransferState::decode(&bytes).ok()?;
            let pb = ts.playback?;
            let mut uri = pb.current_track.uri;
            if uri.is_empty() {
                uri = from_gid(&pb.current_track.gid)?;
            }
            if !is_connect_item(&uri) {
                return None;
            }
            let paused = match c["options"]["restore_paused"].as_str().unwrap_or_default().to_ascii_lowercase().as_str() {
                "pause" => true,
                "resume" => false,
                _ => pb.is_paused,
            };
            let elapsed = now_ms().saturating_sub(pb.timestamp.max(0) as u64);
            let mut position = pb.position_as_of_timestamp.max(0) as u64;
            let speed = if pb.playback_speed > 0.0 { pb.playback_speed } else { 1.0 };
            if !pb.is_paused
                && elapsed < 300_000
                && !c["options"]["restore_position"].as_str().is_some_and(|v| v.eq_ignore_ascii_case("last_known"))
            {
                position = position.saturating_add((elapsed as f64 * speed) as u64);
            }
            let (label, ctx_uri, tracks) = resolve_context_tracks(api, &ts.context_uri, &uri).await?;
            let index = tracks.iter().position(|t| t.uri == uri).unwrap_or(0);
            let clamped_pos = tracks
                .get(index)
                .map(|t| position.min(t.duration_ms.saturating_sub(1)))
                .unwrap_or(position);
            let queue_uris: Vec<String> = ts
                .queue_tracks
                .iter()
                .map(|t| t.uri.clone())
                .filter(|u| is_connect_item(u))
                .take(20)
                .collect();
            let queued = if queue_uris.is_empty() {
                Vec::new()
            } else {
                catalog::load_tracks(api, &queue_uris).await
            };
            player.set_shuffle(ts.options.shuffling_context);
            player.set_repeat(if ts.options.repeating_track {
                RepeatMode::Track
            } else if ts.options.repeating_context {
                RepeatMode::Context
            } else {
                RepeatMode::Off
            });
            player.send(PlayerCommand::Transfer {
                label,
                uri: ctx_uri,
                tracks,
                index,
                position_ms: clamped_pos,
                paused,
            });
            for qt in queued.into_iter().filter(Track::is_playable) {
                player.add_to_queue(qt);
            }
        }
        "play" => {
            let opts = &c["options"];
            let skip = &opts["skip_to"];
            let context_uri = c["context"]["uri"].as_str().unwrap_or_default();
            let mut target_uri = skip["track_uri"]
                .as_str()
                .or_else(|| skip["uri"].as_str())
                .unwrap_or_default()
                .to_string();
            let skip_idx = skip["track_index"]
                .as_u64()
                .or_else(|| skip["index"].as_u64())
                .map(|n| n as usize);
            if target_uri.is_empty() {
                target_uri = c["track"]["uri"].as_str().unwrap_or_default().to_string();
            }
            if target_uri.is_empty() {
                if let Some(pages) = c["context"]["pages"].as_array() {
                    if let Some(idx) = skip_idx {
                        target_uri = pages
                            .first()
                            .and_then(|p| p["tracks"][idx]["uri"].as_str())
                            .unwrap_or_default()
                            .to_string();
                    } else if let Some(u) = pages.first().and_then(|p| p["tracks"][0]["uri"].as_str()) {
                        target_uri = u.to_string();
                    }
                }
            }
            let (label, ctx_uri, tracks) = resolve_context_tracks(api, context_uri, &target_uri).await?;
            let index = if !target_uri.is_empty() {
                tracks.iter().position(|t| t.uri == target_uri).unwrap_or(0)
            } else {
                skip_idx.unwrap_or(0).min(tracks.len().saturating_sub(1))
            };
            let seek_to = opts["seek_to"].as_u64().unwrap_or(0);
            let paused = opts["initially_paused"].as_bool().unwrap_or(false);
            apply_options(&opts["player_options_override"], player);
            player.send(PlayerCommand::Transfer {
                label,
                uri: ctx_uri,
                tracks,
                index,
                position_ms: seek_to,
                paused,
            });
        }
        "pause" | "resume" => player.send(PlayerCommand::SetPaused(endpoint == "pause")),
        "seek_to" => {
            let ms = c["value"].as_u64().or_else(|| c["position"].as_u64())?;
            player.seek_ms(ms.min(s.duration_ms));
        }
        "skip_next" | "skip_to_next_track" => player.next(),
        "skip_prev" | "skip_to_prev_track" => player.previous(),
        "set_shuffling_context" => player.set_shuffle(c["value"].as_bool()?),
        "set_repeating_track" | "set_repeating_context" => {
            let mode = if endpoint == "set_repeating_track" {
                RepeatMode::Track
            } else {
                RepeatMode::Context
            };
            if c["value"].as_bool()? {
                player.set_repeat(mode);
            } else if s.repeat == mode {
                player.set_repeat(RepeatMode::Off);
            }
        }
        "set_options" => {
            apply_options(c, player).then_some(())?;
        }
        "add_to_queue" | "play_as_next_in_queue" => {
            let uri = c["track"]["uri"].as_str()?;
            if !is_connect_item(uri) {
                return None;
            }
            let pf = Pathfinder::new(api.clone());
            let track = catalog::load_track(&pf, uri).await.ok()?;
            if endpoint == "play_as_next_in_queue" {
                player.play_next(track);
            } else {
                player.add_to_queue(track);
            }
        }
        _ => return None,
    }
    Some(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn publisher_tracks_playback_seek_yield_and_privacy() {
        let mut s = PlayerState {
            now_playing: Some(Track {
                uri: "spotify:track:3zOYmiNOuyDL0ClxJcEJ0T".into(),
                title: "Test Track".into(),
                artist_names: "Test Artist".into(),
                duration_ms: 180_000,
                ..Default::default()
            }),
            ..Default::default()
        };
        let mut pub_state = ConnectPublisher::new("android123", Arc::new(s.clone()));
        assert_eq!(pub_state.request.device_info.device_type, DeviceType::Smartphone);
        assert_eq!(pub_state.request.device_info.name, "Mystify Android");
        assert!(pub_state.request.device_info.can_play);
        assert!(!pub_state.update(Arc::new(s.clone())));

        // Starting playback makes device active & emits transfer_data.
        s.playing = true;
        assert!(pub_state.update(Arc::new(s.clone())));
        assert!(pub_state.request.is_active);
        assert!(!pub_state.request.transfer_data.is_empty());

        // Small drift (< 800ms) ignored; seek (> 800ms) triggers publish.
        s.position_ms = 200;
        assert!(!pub_state.update(Arc::new(s.clone())));
        s.position_ms = 25_000;
        assert!(pub_state.update(Arc::new(s.clone())));

        // Yield when another device takes over.
        let mut cluster = Cluster::default();
        cluster.changed_timestamp_ms = 10;
        cluster.active_device_id = "desktop-pc".into();
        assert!(pub_state.observe(&cluster));
        assert!(!pub_state.update(Arc::new(s.clone())));
        s.playing = false;
        s.paused = true;
        assert!(pub_state.update(Arc::new(s.clone())));
        assert!(!pub_state.request.is_active);

        // Local files must stay private (never activate Connect).
        s.now_playing = Some(Track {
            uri: "spotify:local:Artist:Album:Private".into(),
            ..Default::default()
        });
        s.playing = true;
        s.paused = false;
        s.volume = 0.4;
        assert!(pub_state.update(Arc::new(s)));
        assert!(!pub_state.request.is_active);
        assert!(pub_state.request.transfer_data.is_empty());
    }

    #[test]
    fn websocket_accept_and_masked_frame_match_rfc6455() {
        // RFC 6455 official test vector
        assert_eq!(
            ws_accept_value("dGhlIHNhbXBsZSBub25jZQ=="),
            "s3pPLMBiTxaQ9kYGzzhZRbK+xOo="
        );

        let payload = br#"{"type":"ping"}"#;
        let mask = [0x12, 0x34, 0x56, 0x78];
        let encoded = encode_masked_ws_frame(0x01, payload, mask);
        let rt = tokio::runtime::Builder::new_current_thread()
            .build()
            .unwrap();
        let decoded = rt.block_on(async {
            let mut cursor = std::io::Cursor::new(encoded);
            read_one_ws_frame(&mut cursor).await
        });
        match decoded {
            Some(WsFrame::Text(t)) => assert_eq!(t, r#"{"type":"ping"}"#),
            _ => panic!("expected text frame"),
        }
    }

    #[test]
    fn extracts_remote_playback_when_desktop_is_active_and_interpolates_position() {
        let mut meta = BTreeMap::new();
        meta.insert("title".into(), "Starlight".into());
        meta.insert("artist_name".into(), "Muse".into());
        meta.insert("album_title".into(), "Black Holes".into());
        meta.insert("image_large_url".into(), "spotify:image:ab67616d0000b273cafe".into());

        let mut devices = BTreeMap::new();
        devices.insert(
            "desktop-pc".into(),
            DeviceInfo {
                name: "Mystify Desktop".into(),
                device_id: "desktop-pc".into(),
                device_type: DeviceType::Computer,
                volume: 32_768,
                ..Default::default()
            },
        );

        let mut next_meta = BTreeMap::new();
        next_meta.insert("title".into(), "Supermassive Black Hole".into());
        next_meta.insert("artist_name".into(), "Muse".into());
        next_meta.insert("duration".into(), "209000".into());
        next_meta.insert("image_url".into(), "spotify:image:ab67616d0000b273beef".into());

        let cluster = Cluster {
            active_device_id: "desktop-pc".into(),
            devices,
            player_state: Some(RemoteState {
                timestamp: 100_000,
                context_uri: "spotify:album:abc".into(),
                track: Some(ProvidedTrack {
                    uri: "spotify:track:3zOYmiNOuyDL0ClxJcEJ0T".into(),
                    metadata: meta,
                    ..Default::default()
                }),
                next_tracks: vec![
                    ProvidedTrack {
                        uri: "spotify:delimiter".into(),
                        ..Default::default()
                    },
                    ProvidedTrack {
                        uri: "spotify:track:7ouMYWpwJ422jRcDASZB7P".into(),
                        provider: "queue".into(),
                        metadata: next_meta,
                        ..Default::default()
                    },
                ],
                playback_speed: 1.0,
                position_as_of_timestamp: 30_000,
                duration: 240_000,
                is_playing: true,
                is_paused: false,
                options: ContextPlayerOptions {
                    shuffling_context: true,
                    repeating_context: false,
                    repeating_track: true,
                },
                ..Default::default()
            }),
            ..Default::default()
        };

        let rp = extract_remote_playback(&cluster, "android-1").expect("desktop playback extracted");
        assert_eq!(rp.active_device_name, "Mystify Desktop");
        assert_eq!(rp.title, "Starlight");
        assert_eq!(rp.artists, "Muse");
        assert_eq!(rp.art_url.as_deref(), Some("https://i.scdn.co/image/ab67616d0000b273cafe"));
        assert_eq!(rp.volume_percent, 50);
        assert!(rp.shuffle);
        assert_eq!(rp.repeat, RepeatMode::Track);
        assert_eq!(rp.upcoming.len(), 1);
        assert_eq!(rp.upcoming[0].title, "Supermassive Black Hole");
        assert!(rp.upcoming[0].from_queue);
        assert_eq!(rp.interpolated_position_ms(115_000), 45_000);
        assert_eq!(rp.interpolated_position_ms(9_999_999), 240_000);

        let mut paused_rp = rp.clone();
        paused_rp.is_paused = true;
        assert_eq!(paused_rp.interpolated_position_ms(150_000), 30_000);

        // Upstream v0.10.5 (#240): clock offset compensation + buffering freeze
        let mut offset_rp = rp.clone();
        offset_rp.clock_offset_ms = 5_000;
        assert_eq!(offset_rp.interpolated_position_ms(115_000), 40_000);
        offset_rp.is_buffering = true;
        assert_eq!(offset_rp.interpolated_position_ms(140_000), 30_000);
    }

    #[test]
    fn clears_remote_playback_when_local_device_becomes_active() {
        let snap_ref = Arc::new(RwLock::new(LiveConnectSnapshot {
            remote_playback: Some(RemotePlaybackSnapshot {
                active_device_id: "desktop-pc".into(),
                track_uri: "spotify:track:3zOYmiNOuyDL0ClxJcEJ0T".into(),
                ..Default::default()
            }),
            ..Default::default()
        }));
        let local_cluster = Cluster {
            active_device_id: "android-1".into(),
            ..Default::default()
        };
        let remote_active = publish_live(&snap_ref, &local_cluster, "android-1", "conn-1");
        assert!(!remote_active);
        assert!(snap_ref.read().unwrap().remote_playback.is_none());
    }

    #[test]
    fn private_session_marks_dirty_and_updates_device_info() {
        let s = Arc::new(PlayerState {
            now_playing: Some(Track {
                uri: "spotify:track:3zOYmiNOuyDL0ClxJcEJ0T".into(),
                ..Default::default()
            }),
            playing: true,
            paused: false,
            ..Default::default()
        });
        let mut pub_state = ConnectPublisher::new("android-1", s.clone());
        assert!(!pub_state.request.device_info.is_private_session);
        assert!(pub_state.update(s.clone()));
        assert!(!pub_state.update(s.clone()));
        pub_state.set_private_session(true);
        assert!(pub_state.request.device_info.is_private_session);
        assert!(pub_state.update(s.clone()));
        assert!(pub_state.request.device_info.is_private_session);
        assert!(!pub_state.update(s.clone()));
        pub_state.set_private_session(false);
        assert!(pub_state.update(s));
        assert!(!pub_state.request.device_info.is_private_session);
    }
}
