//! Pure-Rust protobuf wire encoder/decoder matching upstream
//! `crates/mystify/src/connect/wire.proto` field numbers verbatim (no `protoc` required).

use base64::{engine::general_purpose::STANDARD, Engine};
use flate2::read::GzDecoder;
use ring::rand::{SecureRandom, SystemRandom};
use serde_json::Value;
use std::collections::BTreeMap;
use std::io::Read;

pub const MAX_DEALER_PAYLOAD_BYTES: usize = 2 * 1024 * 1024;

// --- Low-level protobuf wire helpers ---

pub fn write_varint(out: &mut Vec<u8>, mut value: u64) {
    loop {
        let mut b = (value & 0x7f) as u8;
        value >>= 7;
        if value != 0 {
            b |= 0x80;
        }
        out.push(b);
        if value == 0 {
            break;
        }
    }
}

pub fn field_varint(out: &mut Vec<u8>, field: u32, value: u64) {
    if value == 0 {
        return;
    }
    write_varint(out, ((field as u64) << 3) | 0);
    write_varint(out, value);
}

pub fn field_varint_always(out: &mut Vec<u8>, field: u32, value: u64) {
    write_varint(out, ((field as u64) << 3) | 0);
    write_varint(out, value);
}

pub fn field_bool(out: &mut Vec<u8>, field: u32, value: bool) {
    if value {
        field_varint_always(out, field, 1);
    }
}

pub fn field_f64(out: &mut Vec<u8>, field: u32, value: f64) {
    if value == 0.0 {
        return;
    }
    write_varint(out, ((field as u64) << 3) | 1);
    out.extend_from_slice(&value.to_le_bytes());
}

pub fn field_bytes(out: &mut Vec<u8>, field: u32, bytes: &[u8]) {
    if bytes.is_empty() {
        return;
    }
    write_varint(out, ((field as u64) << 3) | 2);
    write_varint(out, bytes.len() as u64);
    out.extend_from_slice(bytes);
}

pub fn field_string(out: &mut Vec<u8>, field: u32, value: &str) {
    if !value.is_empty() {
        field_bytes(out, field, value.as_bytes());
    }
}

pub fn field_map_str_str(out: &mut Vec<u8>, field: u32, map: &BTreeMap<String, String>) {
    for (k, v) in map {
        let mut entry = Vec::with_capacity(k.len() + v.len() + 8);
        field_string(&mut entry, 1, k);
        field_string(&mut entry, 2, v);
        field_bytes(out, field, &entry);
    }
}

#[derive(Clone, Copy)]
pub struct Field<'a> {
    pub num: u32,
    pub wire: u8,
    pub varint: u64,
    pub bytes: &'a [u8],
}

fn read_varint(buf: &[u8], pos: &mut usize) -> Result<u64, &'static str> {
    let mut value = 0u64;
    let mut shift = 0u32;
    loop {
        let b = *buf.get(*pos).ok_or("protobuf: eof")?;
        *pos += 1;
        value |= ((b & 0x7f) as u64) << shift;
        if b & 0x80 == 0 {
            return Ok(value);
        }
        shift += 7;
        if shift > 63 {
            return Err("protobuf: varint overflow");
        }
    }
}

pub fn parse_fields(buf: &[u8]) -> Result<Vec<Field<'_>>, &'static str> {
    let mut out = Vec::new();
    let mut pos = 0usize;
    while pos < buf.len() {
        let key = read_varint(buf, &mut pos)?;
        let num = (key >> 3) as u32;
        let wire = (key & 7) as u8;
        let mut varint = 0u64;
        let mut bytes = &buf[0..0];
        match wire {
            0 => varint = read_varint(buf, &mut pos)?,
            1 => {
                if pos + 8 > buf.len() {
                    return Err("protobuf: fixed64 eof");
                }
                bytes = &buf[pos..pos + 8];
                pos += 8;
            }
            2 => {
                let len = read_varint(buf, &mut pos)? as usize;
                if len > buf.len() - pos {
                    return Err("protobuf: length overflow");
                }
                bytes = &buf[pos..pos + len];
                pos += len;
            }
            5 => {
                if pos + 4 > buf.len() {
                    return Err("protobuf: fixed32 eof");
                }
                bytes = &buf[pos..pos + 4];
                pos += 4;
            }
            _ => return Err("protobuf: unsupported wire type"),
        }
        out.push(Field {
            num,
            wire,
            varint,
            bytes,
        });
    }
    Ok(out)
}

pub fn read_str(bytes: &[u8]) -> String {
    String::from_utf8_lossy(bytes).into_owned()
}

pub fn read_f64(bytes: &[u8]) -> f64 {
    bytes
        .try_into()
        .map(f64::from_le_bytes)
        .unwrap_or(1.0)
}

// --- Random ID helpers (using ring::rand::SystemRandom) ---

pub fn random_hex(num_bytes: usize) -> String {
    let mut buf = vec![0u8; num_bytes];
    let _ = SystemRandom::new().fill(&mut buf);
    let mut out = String::with_capacity(num_bytes * 2);
    for b in buf {
        out.push_str(&format!("{b:02x}"));
    }
    out
}

pub fn random_uuid_v4() -> String {
    let mut b = [0u8; 16];
    let _ = SystemRandom::new().fill(&mut b);
    b[6] = (b[6] & 0x0f) | 0x40;
    b[8] = (b[8] & 0x3f) | 0x80;
    format!(
        "{:02x}{:02x}{:02x}{:02x}-{:02x}{:02x}-{:02x}{:02x}-{:02x}{:02x}-{:02x}{:02x}{:02x}{:02x}{:02x}{:02x}",
        b[0], b[1], b[2], b[3], b[4], b[5], b[6], b[7],
        b[8], b[9], b[10], b[11], b[12], b[13], b[14], b[15]
    )
}

/// Decodes a 16-byte Spotify track GID into a base62 `spotify:track:<22chars>` URI.
pub fn from_gid(bytes: &[u8]) -> Option<String> {
    let mut id = u128::from_be_bytes(bytes.try_into().ok()?);
    let mut digits = [0u8; 22];
    for digit in digits.iter_mut().rev() {
        *digit =
            b"0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"[(id % 62) as usize];
        id /= 62;
    }
    Some(format!(
        "spotify:track:{}",
        std::str::from_utf8(&digits).ok()?
    ))
}

/// Converts a Spotify image URI (`spotify:image:<id>`) or HTTPS URL into an HTTPS image URL.
pub fn spotify_image_uri_to_https(raw: &str) -> Option<String> {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return None;
    }
    if trimmed.starts_with("https://") {
        return Some(trimmed.to_string());
    }
    if let Some(id) = trimmed.strip_prefix("spotify:image:") {
        let id = id.trim();
        if !id.is_empty() && id.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'-' || b == b'_') {
            return Some(format!("https://i.scdn.co/image/{id}"));
        }
    }
    None
}

/// Decodes a Dealer base64 payload (with optional gzip inflation capped at 2 MiB).
pub fn decode_dealer_payload(value: &Value) -> Option<Vec<u8>> {
    let encoded = value.as_str()?;
    if encoded.len() > MAX_DEALER_PAYLOAD_BYTES * 2 {
        return None;
    }
    let data = STANDARD.decode(encoded).ok()?;
    if !data.starts_with(&[0x1f, 0x8b]) {
        return (data.len() <= MAX_DEALER_PAYLOAD_BYTES).then_some(data);
    }
    let mut out = Vec::new();
    GzDecoder::new(&data[..])
        .take(MAX_DEALER_PAYLOAD_BYTES as u64 + 1)
        .read_to_end(&mut out)
        .ok()?;
    (out.len() <= MAX_DEALER_PAYLOAD_BYTES).then_some(out)
}

// --- Connect Wire Enums ---

#[derive(Clone, Copy, Debug, PartialEq, Eq, Default)]
#[repr(i32)]
pub enum DeviceType {
    #[default]
    Unknown = 0,
    Computer = 1,
    Tablet = 2,
    Smartphone = 3,
    Speaker = 4,
    Tv = 5,
    Avr = 6,
    Stb = 7,
    AudioDongle = 8,
    GameConsole = 9,
    CastVideo = 10,
    CastAudio = 11,
    Automobile = 12,
    Smartwatch = 13,
    Chromebook = 14,
    Other = 100,
    CarThing = 101,
    Observer = 102,
    HomeThing = 103,
}

impl DeviceType {
    pub fn from_raw(raw: i32) -> Self {
        match raw {
            1 => Self::Computer,
            2 => Self::Tablet,
            3 => Self::Smartphone,
            4 => Self::Speaker,
            5 => Self::Tv,
            6 => Self::Avr,
            7 => Self::Stb,
            8 => Self::AudioDongle,
            9 => Self::GameConsole,
            10 => Self::CastVideo,
            11 => Self::CastAudio,
            12 => Self::Automobile,
            13 => Self::Smartwatch,
            14 => Self::Chromebook,
            100 => Self::Other,
            101 => Self::CarThing,
            102 => Self::Observer,
            103 => Self::HomeThing,
            _ => Self::Unknown,
        }
    }

    pub fn label(self) -> &'static str {
        match self {
            Self::Computer => "Computer",
            Self::Tablet => "Tablet",
            Self::Smartphone => "Phone",
            Self::Speaker => "Speaker",
            Self::Tv | Self::CastVideo => "TV",
            Self::Avr => "Receiver",
            Self::Stb => "Set-top box",
            Self::AudioDongle | Self::CastAudio => "Cast Audio",
            Self::GameConsole => "Console",
            Self::Automobile | Self::CarThing => "Car",
            Self::Smartwatch => "Smartwatch",
            Self::Chromebook => "Chromebook",
            Self::Observer => "Observer",
            Self::HomeThing => "Smart Speaker",
            Self::Other | Self::Unknown => "Device",
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, Default)]
#[repr(u64)]
pub enum PutStateReason {
    #[default]
    Unknown = 0,
    PlayerStateChanged = 4,
    VolumeChanged = 5,
    BecameInactive = 7,
    NewConnection = 9,
}

// --- Connect Wire Messages ---

#[derive(Clone, Debug, Default)]
pub struct Capabilities {
    pub can_be_player: bool,
    pub is_observable: bool,
    pub volume_steps: i32,
    pub supported_types: Vec<String>,
    pub command_acks: bool,
    pub hidden: bool,
    pub disable_volume: bool,
    pub connect_disabled: bool,
    pub supports_playlist_v2: bool,
    pub is_controllable: bool,
    pub supports_transfer_command: bool,
    pub supports_command_request: bool,
    pub needs_full_player_state: bool,
    pub supports_gzip_pushes: bool,
    pub supports_set_options_command: bool,
    pub supports_ping_request: bool,
}

impl Capabilities {
    pub fn encode(&self) -> Vec<u8> {
        let mut out = Vec::with_capacity(96);
        field_bool(&mut out, 2, self.can_be_player);
        field_bool(&mut out, 7, self.is_observable);
        field_varint(&mut out, 8, self.volume_steps.max(0) as u64);
        for t in &self.supported_types {
            field_string(&mut out, 9, t);
        }
        field_bool(&mut out, 10, self.command_acks);
        field_bool(&mut out, 12, self.hidden);
        field_bool(&mut out, 13, self.disable_volume);
        field_bool(&mut out, 14, self.connect_disabled);
        field_bool(&mut out, 15, self.supports_playlist_v2);
        field_bool(&mut out, 16, self.is_controllable);
        field_bool(&mut out, 19, self.supports_transfer_command);
        field_bool(&mut out, 20, self.supports_command_request);
        field_bool(&mut out, 22, self.needs_full_player_state);
        field_bool(&mut out, 23, self.supports_gzip_pushes);
        field_bool(&mut out, 25, self.supports_set_options_command);
        field_bool(&mut out, 35, self.supports_ping_request);
        out
    }

    pub fn decode(buf: &[u8]) -> Result<Self, &'static str> {
        let mut c = Self::default();
        for f in parse_fields(buf)? {
            match (f.num, f.wire) {
                (2, 0) => c.can_be_player = f.varint != 0,
                (7, 0) => c.is_observable = f.varint != 0,
                (8, 0) => c.volume_steps = f.varint as i32,
                (9, 2) => c.supported_types.push(read_str(f.bytes)),
                (10, 0) => c.command_acks = f.varint != 0,
                (12, 0) => c.hidden = f.varint != 0,
                (13, 0) => c.disable_volume = f.varint != 0,
                (14, 0) => c.connect_disabled = f.varint != 0,
                (15, 0) => c.supports_playlist_v2 = f.varint != 0,
                (16, 0) => c.is_controllable = f.varint != 0,
                (19, 0) => c.supports_transfer_command = f.varint != 0,
                (20, 0) => c.supports_command_request = f.varint != 0,
                (22, 0) => c.needs_full_player_state = f.varint != 0,
                (23, 0) => c.supports_gzip_pushes = f.varint != 0,
                (25, 0) => c.supports_set_options_command = f.varint != 0,
                (35, 0) => c.supports_ping_request = f.varint != 0,
                _ => {}
            }
        }
        Ok(c)
    }
}

#[derive(Clone, Debug, Default)]
pub struct DeviceInfo {
    pub can_play: bool,
    pub volume: u32,
    pub name: String,
    pub capabilities: Capabilities,
    pub device_software_version: String,
    pub device_type: DeviceType,
    pub spirc_version: String,
    pub device_id: String,
    pub is_private_session: bool,
    pub client_id: String,
    pub brand: String,
    pub model: String,
    pub is_offline: bool,
    pub license: String,
}

impl DeviceInfo {
    pub fn encode(&self) -> Vec<u8> {
        let mut out = Vec::with_capacity(200);
        field_bool(&mut out, 1, self.can_play);
        field_varint(&mut out, 2, self.volume as u64);
        field_string(&mut out, 3, &self.name);
        let caps = self.capabilities.encode();
        field_bytes(&mut out, 4, &caps);
        field_string(&mut out, 6, &self.device_software_version);
        field_varint(&mut out, 7, self.device_type as i32 as u64);
        field_string(&mut out, 9, &self.spirc_version);
        field_string(&mut out, 10, &self.device_id);
        field_bool(&mut out, 11, self.is_private_session);
        field_string(&mut out, 13, &self.client_id);
        field_string(&mut out, 14, &self.brand);
        field_string(&mut out, 15, &self.model);
        field_bool(&mut out, 21, self.is_offline);
        field_string(&mut out, 23, &self.license);
        out
    }

    pub fn decode(buf: &[u8]) -> Result<Self, &'static str> {
        let mut d = Self::default();
        for f in parse_fields(buf)? {
            match (f.num, f.wire) {
                (1, 0) => d.can_play = f.varint != 0,
                (2, 0) => d.volume = f.varint as u32,
                (3, 2) => d.name = read_str(f.bytes),
                (4, 2) => d.capabilities = Capabilities::decode(f.bytes).unwrap_or_default(),
                (6, 2) => d.device_software_version = read_str(f.bytes),
                (7, 0) => d.device_type = DeviceType::from_raw(f.varint as i32),
                (9, 2) => d.spirc_version = read_str(f.bytes),
                (10, 2) => d.device_id = read_str(f.bytes),
                (11, 0) => d.is_private_session = f.varint != 0,
                (13, 2) => d.client_id = read_str(f.bytes),
                (14, 2) => d.brand = read_str(f.bytes),
                (15, 2) => d.model = read_str(f.bytes),
                (21, 0) => d.is_offline = f.varint != 0,
                (23, 2) => d.license = read_str(f.bytes),
                _ => {}
            }
        }
        Ok(d)
    }
}

#[derive(Clone, Debug, Default)]
pub struct ProvidedTrack {
    pub uri: String,
    pub uid: String,
    pub metadata: BTreeMap<String, String>,
    pub provider: String,
    pub album_uri: String,
    pub artist_uri: String,
}

impl ProvidedTrack {
    pub fn encode(&self) -> Vec<u8> {
        let mut out = Vec::with_capacity(200);
        field_string(&mut out, 1, &self.uri);
        field_string(&mut out, 2, &self.uid);
        field_map_str_str(&mut out, 3, &self.metadata);
        field_string(&mut out, 6, &self.provider);
        field_string(&mut out, 8, &self.album_uri);
        field_string(&mut out, 10, &self.artist_uri);
        out
    }

    pub fn decode(buf: &[u8]) -> Result<Self, &'static str> {
        let mut t = Self::default();
        for f in parse_fields(buf)? {
            match (f.num, f.wire) {
                (1, 2) => t.uri = read_str(f.bytes),
                (2, 2) => t.uid = read_str(f.bytes),
                (3, 2) => {
                    let mut key = String::new();
                    let mut val = String::new();
                    for ef in parse_fields(f.bytes)? {
                        match (ef.num, ef.wire) {
                            (1, 2) => key = read_str(ef.bytes),
                            (2, 2) => val = read_str(ef.bytes),
                            _ => {}
                        }
                    }
                    if !key.is_empty() {
                        t.metadata.insert(key, val);
                    }
                }
                (6, 2) => t.provider = read_str(f.bytes),
                (8, 2) => t.album_uri = read_str(f.bytes),
                (10, 2) => t.artist_uri = read_str(f.bytes),
                _ => {}
            }
        }
        Ok(t)
    }
}

#[derive(Clone, Debug, Default)]
pub struct ContextPlayerOptions {
    pub shuffling_context: bool,
    pub repeating_context: bool,
    pub repeating_track: bool,
}

impl ContextPlayerOptions {
    pub fn encode(&self) -> Vec<u8> {
        let mut out = Vec::with_capacity(12);
        field_bool(&mut out, 1, self.shuffling_context);
        field_bool(&mut out, 2, self.repeating_context);
        field_bool(&mut out, 3, self.repeating_track);
        out
    }

    pub fn decode(buf: &[u8]) -> Result<Self, &'static str> {
        let mut o = Self::default();
        for f in parse_fields(buf)? {
            match (f.num, f.wire) {
                (1, 0) => o.shuffling_context = f.varint != 0,
                (2, 0) => o.repeating_context = f.varint != 0,
                (3, 0) => o.repeating_track = f.varint != 0,
                _ => {}
            }
        }
        Ok(o)
    }
}

#[derive(Clone, Debug, Default)]
pub struct PlaybackQuality {
    pub bitrate_level: i32,
    pub strategy: i32,
    pub target_bitrate_level: i32,
    pub target_bitrate_available: bool,
    pub hifi_status: i32,
    pub playing_sample_rate_hz: i32,
    pub playing_bit_depth: i32,
}

impl PlaybackQuality {
    pub fn encode(&self) -> Vec<u8> {
        let mut out = Vec::with_capacity(32);
        field_varint(&mut out, 1, self.bitrate_level.max(0) as u64);
        field_varint(&mut out, 2, self.strategy.max(0) as u64);
        field_varint(&mut out, 3, self.target_bitrate_level.max(0) as u64);
        field_bool(&mut out, 4, self.target_bitrate_available);
        field_varint(&mut out, 5, self.hifi_status.max(0) as u64);
        field_varint(&mut out, 8, self.playing_sample_rate_hz.max(0) as u64);
        field_varint(&mut out, 13, self.playing_bit_depth.max(0) as u64);
        out
    }
}

#[derive(Clone, Debug, Default)]
pub struct RemoteState {
    pub timestamp: i64,
    pub context_uri: String,
    pub context_url: String,
    pub play_origin_feature: String,
    pub play_origin_referrer: String,
    pub index_track: u32,
    pub track: Option<ProvidedTrack>,
    pub playback_id: String,
    pub playback_speed: f64,
    pub position_as_of_timestamp: i64,
    pub duration: i64,
    pub is_playing: bool,
    pub is_paused: bool,
    pub is_buffering: bool,
    pub options: ContextPlayerOptions,
    pub next_tracks: Vec<ProvidedTrack>,
    pub context_metadata: BTreeMap<String, String>,
    pub session_id: String,
    pub queue_revision: String,
    pub position: i64,
    pub playback_quality: Option<PlaybackQuality>,
    pub logical_playback_identifier: String,
}

impl RemoteState {
    pub fn encode(&self) -> Vec<u8> {
        let mut out = Vec::with_capacity(512);
        field_varint(&mut out, 1, self.timestamp.max(0) as u64);
        field_string(&mut out, 2, &self.context_uri);
        field_string(&mut out, 3, &self.context_url);
        if !self.play_origin_feature.is_empty() || !self.play_origin_referrer.is_empty() {
            let mut po = Vec::new();
            field_string(&mut po, 1, &self.play_origin_feature);
            field_string(&mut po, 5, &self.play_origin_referrer);
            field_bytes(&mut out, 5, &po);
        }
        if self.index_track > 0 {
            let mut idx = Vec::new();
            field_varint(&mut idx, 2, self.index_track as u64);
            field_bytes(&mut out, 6, &idx);
        }
        if let Some(ref t) = self.track {
            let tb = t.encode();
            field_bytes(&mut out, 7, &tb);
        }
        field_string(&mut out, 8, &self.playback_id);
        field_f64(&mut out, 9, self.playback_speed);
        field_varint(&mut out, 10, self.position_as_of_timestamp.max(0) as u64);
        field_varint(&mut out, 11, self.duration.max(0) as u64);
        field_bool(&mut out, 12, self.is_playing);
        field_bool(&mut out, 13, self.is_paused);
        field_bool(&mut out, 14, self.is_buffering);
        let opts = self.options.encode();
        field_bytes(&mut out, 16, &opts);
        for nt in &self.next_tracks {
            let ntb = nt.encode();
            field_bytes(&mut out, 20, &ntb);
        }
        field_map_str_str(&mut out, 21, &self.context_metadata);
        field_string(&mut out, 23, &self.session_id);
        field_string(&mut out, 24, &self.queue_revision);
        field_varint(&mut out, 25, self.position.max(0) as u64);
        if let Some(ref q) = self.playback_quality {
            let qb = q.encode();
            field_bytes(&mut out, 32, &qb);
        }
        field_string(&mut out, 39, &self.logical_playback_identifier);
        out
    }

    pub fn decode(buf: &[u8]) -> Result<Self, &'static str> {
        let mut r = Self::default();
        for f in parse_fields(buf)? {
            match (f.num, f.wire) {
                (1, 0) => r.timestamp = f.varint as i64,
                (2, 2) => r.context_uri = read_str(f.bytes),
                (3, 2) => r.context_url = read_str(f.bytes),
                (7, 2) => r.track = ProvidedTrack::decode(f.bytes).ok(),
                (8, 2) => r.playback_id = read_str(f.bytes),
                (9, 1) => r.playback_speed = read_f64(f.bytes),
                (10, 0) => r.position_as_of_timestamp = f.varint as i64,
                (11, 0) => r.duration = f.varint as i64,
                (12, 0) => r.is_playing = f.varint != 0,
                (13, 0) => r.is_paused = f.varint != 0,
                (14, 0) => r.is_buffering = f.varint != 0,
                (16, 2) => r.options = ContextPlayerOptions::decode(f.bytes).unwrap_or_default(),
                (20, 2) => {
                    if let Ok(nt) = ProvidedTrack::decode(f.bytes) {
                        r.next_tracks.push(nt);
                    }
                }
                (21, 2) => {
                    let mut key = String::new();
                    let mut val = String::new();
                    for ef in parse_fields(f.bytes)? {
                        match (ef.num, ef.wire) {
                            (1, 2) => key = read_str(ef.bytes),
                            (2, 2) => val = read_str(ef.bytes),
                            _ => {}
                        }
                    }
                    if !key.is_empty() {
                        r.context_metadata.insert(key, val);
                    }
                }
                (25, 0) => r.position = f.varint as i64,
                _ => {}
            }
        }
        if r.playback_speed == 0.0 && r.is_playing && !r.is_paused {
            r.playback_speed = 1.0;
        }
        Ok(r)
    }
}

#[derive(Clone, Debug, Default)]
pub struct ContextTrack {
    pub uri: String,
    pub uid: String,
    pub gid: Vec<u8>,
}

impl ContextTrack {
    pub fn encode(&self) -> Vec<u8> {
        let mut out = Vec::new();
        field_string(&mut out, 1, &self.uri);
        field_string(&mut out, 2, &self.uid);
        field_bytes(&mut out, 3, &self.gid);
        out
    }

    pub fn decode(buf: &[u8]) -> Result<Self, &'static str> {
        let mut t = Self::default();
        for f in parse_fields(buf)? {
            match (f.num, f.wire) {
                (1, 2) => t.uri = read_str(f.bytes),
                (2, 2) => t.uid = read_str(f.bytes),
                (3, 2) => t.gid = f.bytes.to_vec(),
                _ => {}
            }
        }
        Ok(t)
    }
}

#[derive(Clone, Debug, Default)]
pub struct TransferPlayback {
    pub timestamp: i64,
    pub position_as_of_timestamp: i32,
    pub playback_speed: f64,
    pub is_paused: bool,
    pub current_track: ContextTrack,
}

impl TransferPlayback {
    pub fn encode(&self) -> Vec<u8> {
        let mut out = Vec::new();
        field_varint(&mut out, 1, self.timestamp.max(0) as u64);
        field_varint(&mut out, 2, self.position_as_of_timestamp.max(0) as u64);
        field_f64(&mut out, 3, self.playback_speed);
        field_bool(&mut out, 4, self.is_paused);
        let tb = self.current_track.encode();
        field_bytes(&mut out, 5, &tb);
        out
    }

    pub fn decode(buf: &[u8]) -> Result<Self, &'static str> {
        let mut p = Self::default();
        for f in parse_fields(buf)? {
            match (f.num, f.wire) {
                (1, 0) => p.timestamp = f.varint as i64,
                (2, 0) => p.position_as_of_timestamp = f.varint as i32,
                (3, 1) => p.playback_speed = read_f64(f.bytes),
                (4, 0) => p.is_paused = f.varint != 0,
                (5, 2) => p.current_track = ContextTrack::decode(f.bytes).unwrap_or_default(),
                _ => {}
            }
        }
        Ok(p)
    }
}

#[derive(Clone, Debug, Default)]
pub struct TransferState {
    pub options: ContextPlayerOptions,
    pub playback: Option<TransferPlayback>,
    pub context_uri: String,
    pub page_tracks: Vec<ContextTrack>,
    pub current_uid: String,
    pub original_session_id: String,
    pub queue_tracks: Vec<ContextTrack>,
    pub logical_playback_identifier: String,
}

impl TransferState {
    pub fn encode(&self) -> Vec<u8> {
        let mut out = Vec::with_capacity(256);
        let opts = self.options.encode();
        field_bytes(&mut out, 1, &opts);
        if let Some(ref pb) = self.playback {
            let pbb = pb.encode();
            field_bytes(&mut out, 2, &pbb);
        }
        let mut page = Vec::new();
        for t in &self.page_tracks {
            let tb = t.encode();
            field_bytes(&mut page, 4, &tb);
        }
        let mut ctx = Vec::new();
        field_string(&mut ctx, 1, &self.context_uri);
        field_bytes(&mut ctx, 5, &page);
        let mut sess = Vec::new();
        field_bytes(&mut sess, 2, &ctx);
        field_string(&mut sess, 3, &self.current_uid);
        field_string(&mut sess, 9, &self.original_session_id);
        field_bytes(&mut out, 3, &sess);
        if !self.queue_tracks.is_empty() {
            let mut q = Vec::new();
            for t in &self.queue_tracks {
                let tb = t.encode();
                field_bytes(&mut q, 1, &tb);
            }
            field_bytes(&mut out, 4, &q);
        }
        field_string(&mut out, 8, &self.logical_playback_identifier);
        out
    }

    pub fn decode(buf: &[u8]) -> Result<Self, &'static str> {
        let mut ts = Self::default();
        for f in parse_fields(buf)? {
            match (f.num, f.wire) {
                (1, 2) => ts.options = ContextPlayerOptions::decode(f.bytes).unwrap_or_default(),
                (2, 2) => ts.playback = TransferPlayback::decode(f.bytes).ok(),
                (3, 2) => {
                    for sf in parse_fields(f.bytes)? {
                        match (sf.num, sf.wire) {
                            (2, 2) => {
                                for cf in parse_fields(sf.bytes)? {
                                    match (cf.num, cf.wire) {
                                        (1, 2) => ts.context_uri = read_str(cf.bytes),
                                        (5, 2) => {
                                            for pf in parse_fields(cf.bytes)? {
                                                if pf.num == 4 && pf.wire == 2 {
                                                    if let Ok(t) = ContextTrack::decode(pf.bytes) {
                                                        ts.page_tracks.push(t);
                                                    }
                                                }
                                            }
                                        }
                                        _ => {}
                                    }
                                }
                            }
                            (3, 2) => ts.current_uid = read_str(sf.bytes),
                            (9, 2) => ts.original_session_id = read_str(sf.bytes),
                            _ => {}
                        }
                    }
                }
                (4, 2) => {
                    for qf in parse_fields(f.bytes)? {
                        if qf.num == 1 && qf.wire == 2 {
                            if let Ok(t) = ContextTrack::decode(qf.bytes) {
                                ts.queue_tracks.push(t);
                            }
                        }
                    }
                }
                (8, 2) => ts.logical_playback_identifier = read_str(f.bytes),
                _ => {}
            }
        }
        Ok(ts)
    }

    pub fn from_remote(remote: &RemoteState) -> Self {
        let mut page_tracks = Vec::new();
        let mut queue_tracks = Vec::new();
        let current = remote.track.as_ref().map(|t| ContextTrack {
            uri: t.uri.clone(),
            uid: t.uid.clone(),
            gid: Vec::new(),
        });
        if let Some(ref cur) = current {
            page_tracks.push(cur.clone());
        }
        for nt in &remote.next_tracks {
            let ct = ContextTrack {
                uri: nt.uri.clone(),
                uid: nt.uid.clone(),
                gid: Vec::new(),
            };
            if nt.provider == "queue" {
                queue_tracks.push(ct);
            } else {
                page_tracks.push(ct);
            }
        }
        Self {
            options: remote.options.clone(),
            playback: current.map(|ct| TransferPlayback {
                timestamp: remote.timestamp,
                position_as_of_timestamp: remote.position_as_of_timestamp as i32,
                playback_speed: 1.0,
                is_paused: remote.is_paused,
                current_track: ct,
            }),
            context_uri: remote.context_uri.clone(),
            page_tracks,
            current_uid: remote.track.as_ref().map(|t| t.uid.clone()).unwrap_or_default(),
            original_session_id: remote.session_id.clone(),
            queue_tracks,
            logical_playback_identifier: remote.logical_playback_identifier.clone(),
        }
    }
}

#[derive(Clone, Debug, Default)]
pub struct PutStateRequest {
    pub device_info: DeviceInfo,
    pub player_state: RemoteState,
    pub transfer_data: Vec<u8>,
    pub member_type: u64,
    pub is_active: bool,
    pub put_state_reason: PutStateReason,
    pub message_id: u32,
    pub last_command_sent_by_device_id: String,
    pub last_command_message_id: u32,
    pub started_playing_at: u64,
    pub has_been_playing_for_ms: u64,
    pub client_side_timestamp: u64,
}

impl PutStateRequest {
    pub fn encode(&self) -> Vec<u8> {
        let mut dev = Vec::with_capacity(512);
        let di = self.device_info.encode();
        field_bytes(&mut dev, 1, &di);
        let ps = self.player_state.encode();
        field_bytes(&mut dev, 2, &ps);
        field_bytes(&mut dev, 4, &self.transfer_data);

        let mut out = Vec::with_capacity(dev.len() + 64);
        field_bytes(&mut out, 2, &dev);
        field_varint(&mut out, 3, self.member_type);
        field_bool(&mut out, 4, self.is_active);
        field_varint(&mut out, 5, self.put_state_reason as u64);
        field_varint(&mut out, 6, self.message_id as u64);
        field_string(&mut out, 7, &self.last_command_sent_by_device_id);
        field_varint(&mut out, 8, self.last_command_message_id as u64);
        field_varint(&mut out, 9, self.started_playing_at);
        field_varint(&mut out, 11, self.has_been_playing_for_ms);
        field_varint(&mut out, 12, self.client_side_timestamp);
        out
    }
}

#[derive(Clone, Debug, Default)]
pub struct Cluster {
    pub changed_timestamp_ms: i64,
    pub active_device_id: String,
    pub player_state: Option<RemoteState>,
    pub devices: BTreeMap<String, DeviceInfo>,
    pub needs_state_updates: bool,
}

impl Cluster {
    pub fn decode(buf: &[u8]) -> Result<Self, &'static str> {
        let mut c = Self::default();
        for f in parse_fields(buf)? {
            match (f.num, f.wire) {
                (1, 0) => c.changed_timestamp_ms = f.varint as i64,
                (2, 2) => c.active_device_id = read_str(f.bytes),
                (3, 2) => c.player_state = RemoteState::decode(f.bytes).ok(),
                (4, 2) => {
                    let mut key = String::new();
                    let mut val = DeviceInfo::default();
                    for ef in parse_fields(f.bytes)? {
                        match (ef.num, ef.wire) {
                            (1, 2) => key = read_str(ef.bytes),
                            (2, 2) => val = DeviceInfo::decode(ef.bytes).unwrap_or_default(),
                            _ => {}
                        }
                    }
                    if !key.is_empty() {
                        c.devices.insert(key, val);
                    }
                }
                (10, 0) => c.needs_state_updates = f.varint != 0,
                _ => {}
            }
        }
        Ok(c)
    }
}

#[derive(Clone, Debug, Default)]
pub struct ClusterUpdate {
    pub cluster: Cluster,
}

impl ClusterUpdate {
    pub fn decode(buf: &[u8]) -> Result<Self, &'static str> {
        let mut cu = Self::default();
        for f in parse_fields(buf)? {
            if f.num == 1 && f.wire == 2 {
                cu.cluster = Cluster::decode(f.bytes)?;
            }
        }
        Ok(cu)
    }
}

#[derive(Clone, Debug, Default)]
pub struct SetVolumeCommand {
    pub volume: i32,
    pub message_id: u32,
    pub sent_by_device_id: String,
}

impl SetVolumeCommand {
    pub fn decode(buf: &[u8]) -> Result<Self, &'static str> {
        let mut cmd = Self::default();
        for f in parse_fields(buf)? {
            match (f.num, f.wire) {
                (1, 0) => cmd.volume = f.varint as i32,
                (2, 2) => {
                    for cf in parse_fields(f.bytes)? {
                        if cf.num == 1 && cf.wire == 0 {
                            cmd.message_id = cf.varint as u32;
                        }
                    }
                }
                (5, 2) => cmd.sent_by_device_id = read_str(f.bytes),
                _ => {}
            }
        }
        Ok(cmd)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use flate2::{write::GzEncoder, Compression};
    use serde_json::json;
    use std::io::Write;

    #[test]
    fn transfer_state_and_gid_round_trip() {
        let mut ts = TransferState {
            options: ContextPlayerOptions {
                shuffling_context: true,
                repeating_context: false,
                repeating_track: true,
            },
            playback: Some(TransferPlayback {
                timestamp: 1700000000123,
                position_as_of_timestamp: 42000,
                playback_speed: 1.0,
                is_paused: true,
                current_track: ContextTrack {
                    uri: "spotify:track:3zOYmiNOuyDL0ClxJcEJ0T".into(),
                    uid: "context:0".into(),
                    gid: Vec::new(),
                },
            }),
            context_uri: "spotify:album:1234567890123456789012".into(),
            page_tracks: vec![ContextTrack {
                uri: "spotify:track:3zOYmiNOuyDL0ClxJcEJ0T".into(),
                uid: "context:0".into(),
                gid: Vec::new(),
            }],
            current_uid: "context:0".into(),
            original_session_id: "sess-1".into(),
            queue_tracks: vec![ContextTrack {
                uri: "spotify:track:7ouMYWpwJ422jRcDASZB7P".into(),
                uid: "queue:0".into(),
                gid: Vec::new(),
            }],
            logical_playback_identifier: "lpi-1".into(),
        };
        let bytes = ts.encode();
        let decoded = TransferState::decode(&bytes).unwrap();
        assert!(decoded.options.shuffling_context);
        assert!(decoded.options.repeating_track);
        assert_eq!(decoded.context_uri, ts.context_uri);
        assert_eq!(decoded.queue_tracks.len(), 1);
        let pb = decoded.playback.unwrap();
        assert_eq!(pb.position_as_of_timestamp, 42000);
        assert!(pb.is_paused);
        assert_eq!(pb.current_track.uri, "spotify:track:3zOYmiNOuyDL0ClxJcEJ0T");

        ts.queue_tracks.clear();
        assert_eq!(
            from_gid(&1u128.to_be_bytes()).unwrap(),
            "spotify:track:0000000000000000000001"
        );
    }

    #[test]
    fn cluster_and_volume_command_decode_correctly() {
        let mut dev_entry = Vec::new();
        field_string(&mut dev_entry, 1, "phone-1");
        let di = DeviceInfo {
            name: "Mystify Android".into(),
            device_id: "phone-1".into(),
            device_type: DeviceType::Smartphone,
            can_play: true,
            volume: 32768,
            capabilities: Capabilities {
                is_controllable: true,
                can_be_player: true,
                ..Default::default()
            },
            ..Default::default()
        };
        let dib = di.encode();
        field_bytes(&mut dev_entry, 2, &dib);

        let mut cluster_bytes = Vec::new();
        field_varint(&mut cluster_bytes, 1, 999);
        field_string(&mut cluster_bytes, 2, "phone-1");
        field_bytes(&mut cluster_bytes, 4, &dev_entry);
        field_bool(&mut cluster_bytes, 10, true);

        let mut cu_bytes = Vec::new();
        field_bytes(&mut cu_bytes, 1, &cluster_bytes);

        let cu = ClusterUpdate::decode(&cu_bytes).unwrap();
        assert_eq!(cu.cluster.active_device_id, "phone-1");
        assert!(cu.cluster.needs_state_updates);
        assert_eq!(cu.cluster.devices["phone-1"].device_type, DeviceType::Smartphone);
        assert_eq!(cu.cluster.devices["phone-1"].volume, 32768);

        let mut opts = Vec::new();
        field_varint(&mut opts, 1, 42);
        let mut vol = Vec::new();
        field_varint(&mut vol, 1, 50000);
        field_bytes(&mut vol, 2, &opts);
        field_string(&mut vol, 5, "desktop-1");
        let parsed = SetVolumeCommand::decode(&vol).unwrap();
        assert_eq!(parsed.volume, 50000);
        assert_eq!(parsed.message_id, 42);
        assert_eq!(parsed.sent_by_device_id, "desktop-1");
    }

    #[test]
    fn dealer_gzip_payload_decodes_and_blocks_bombs() {
        let body = json!({"command":{"endpoint":"skip_next"}});
        let mut gz = GzEncoder::new(Vec::new(), Compression::fast());
        gz.write_all(body.to_string().as_bytes()).unwrap();
        let val = Value::String(STANDARD.encode(gz.finish().unwrap()));
        let decoded = decode_dealer_payload(&val).unwrap();
        assert_eq!(serde_json::from_slice::<Value>(&decoded).unwrap(), body);

        // Bomb defense: > 2 MiB zeros compressed tightly must be rejected!
        let big = vec![0u8; MAX_DEALER_PAYLOAD_BYTES + 128];
        let mut gz_big = GzEncoder::new(Vec::new(), Compression::fast());
        gz_big.write_all(&big).unwrap();
        let bomb = Value::String(STANDARD.encode(gz_big.finish().unwrap()));
        assert!(decode_dealer_payload(&bomb).is_none());
    }

    #[test]
    fn remote_state_and_cluster_player_state_round_trip() {
        let mut meta = BTreeMap::new();
        meta.insert("title".into(), "Midnight".into());
        meta.insert("artist_name".into(), "Luna".into());
        meta.insert("album_title".into(), "Skies".into());
        meta.insert("image_large_url".into(), "spotify:image:ab67616d0000b2731234".into());

        let mut ctx_meta = BTreeMap::new();
        ctx_meta.insert("context_description".into(), "Night Mix".into());

        let rs = RemoteState {
            timestamp: 1_700_000_000_000,
            context_uri: "spotify:playlist:37i9dQZF1DXcBWIGoYBM5M".into(),
            track: Some(ProvidedTrack {
                uri: "spotify:track:3zOYmiNOuyDL0ClxJcEJ0T".into(),
                uid: "uid1".into(),
                metadata: meta,
                provider: "context".into(),
                album_uri: "spotify:album:123".into(),
                artist_uri: "spotify:artist:456".into(),
            }),
            playback_speed: 1.0,
            position_as_of_timestamp: 45_000,
            duration: 210_000,
            is_playing: true,
            is_paused: false,
            is_buffering: false,
            options: ContextPlayerOptions {
                shuffling_context: true,
                repeating_context: true,
                repeating_track: false,
            },
            context_metadata: ctx_meta,
            position: 45_000,
            ..Default::default()
        };

        let rs_bytes = rs.encode();
        let mut cluster_bytes = Vec::new();
        field_varint(&mut cluster_bytes, 1, 1_700_000_000_100);
        field_string(&mut cluster_bytes, 2, "desktop-pc");
        field_bytes(&mut cluster_bytes, 3, &rs_bytes);

        let cluster = Cluster::decode(&cluster_bytes).unwrap();
        assert_eq!(cluster.active_device_id, "desktop-pc");
        let ps = cluster.player_state.expect("player_state must decode");
        assert_eq!(ps.timestamp, 1_700_000_000_000);
        assert_eq!(ps.position_as_of_timestamp, 45_000);
        assert_eq!(ps.duration, 210_000);
        assert!(ps.is_playing && !ps.is_paused);
        assert!(ps.options.shuffling_context && ps.options.repeating_context);
        assert_eq!(ps.context_metadata.get("context_description").map(String::as_str), Some("Night Mix"));
        let tr = ps.track.expect("track must decode");
        assert_eq!(tr.uri, "spotify:track:3zOYmiNOuyDL0ClxJcEJ0T");
        assert_eq!(tr.metadata.get("title").map(String::as_str), Some("Midnight"));
        assert_eq!(
            spotify_image_uri_to_https("spotify:image:ab67616d0000b2731234").as_deref(),
            Some("https://i.scdn.co/image/ab67616d0000b2731234")
        );
        assert_eq!(
            spotify_image_uri_to_https("https://i.scdn.co/image/xyz").as_deref(),
            Some("https://i.scdn.co/image/xyz")
        );
        assert!(spotify_image_uri_to_https("http://insecure.example/x.jpg").is_none());
        assert!(spotify_image_uri_to_https("javascript:alert(1)").is_none());
    }
}
