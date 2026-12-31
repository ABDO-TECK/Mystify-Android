//! Phase 8 / 9.2 bridge: Spotify Connect devices/transfer/remote commands using Spotify's
//! native `spclient.wg.spotify.com/connect-state/v1` protocol (with cached Dealer Connection ID,
//! 15-second device cache, and HTTP 429 backoff) before falling back to the rate-limited Web API.
//! Also covers Google Cast mDNS discovery & receiver sign-in, and UPnP/DLNA/Sonos LAN casting.

use mystify_core::{
    cast::{self, upnp::soap::UpnpDevice},
    error::SpotifyError,
    spclient::SpClient,
    ApiClient,
};
use reqwest::Method;
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, LazyLock, Mutex};
use std::time::{Duration, Instant};

const SPCLIENT_CONNECT_BASE: &str = "https://spclient.wg.spotify.com/connect-state/v1";
const WEB_PLAYER_BASE: &str = "https://api.spotify.com/v1/me/player";
const OBSERVER_DEVICE_ID: &str = "mystify_android_obs";
const DEALER_CACHE_TTL: Duration = Duration::from_secs(8 * 60);
const DEVICES_CACHE_TTL: Duration = Duration::from_secs(5);
const RATE_LIMIT_BACKOFF: Duration = Duration::from_secs(45);

struct ConnectCache {
    dealer_conn_id: Option<(String, Instant)>,
    devices: Option<(Vec<ConnectDeviceJson>, Instant)>,
    web_rate_limited_until: Option<Instant>,
}

static CONNECT_CACHE: LazyLock<Mutex<ConnectCache>> = LazyLock::new(|| {
    Mutex::new(ConnectCache {
        dealer_conn_id: None,
        devices: None,
        web_rate_limited_until: None,
    })
});

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct ConnectDeviceJson {
    pub id: String,
    pub name: String,
    pub kind: String,
    pub is_active: bool,
    pub is_restricted: bool,
    pub volume_percent: u32,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct CastSpeakerJson {
    pub id: String,
    pub name: String,
    pub model: String,
    pub video: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct UpnpDeviceJson {
    pub id: String,
    pub name: String,
    pub model: String,
    pub host: String,
    pub sonos: bool,
    pub group_members: usize,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct CastSessionStatusJson {
    pub active: bool,
    pub device_id: String,
    pub device_name: String,
    pub sonos: bool,
    pub volume_percent: u8,
}

impl Default for CastSessionStatusJson {
    fn default() -> Self {
        Self {
            active: false,
            device_id: String::new(),
            device_name: String::new(),
            sonos: false,
            volume_percent: 100,
        }
    }
}

/// Converts raw HTTP/Spotify errors into clean, user-friendly messages without dumping raw JSON.
pub fn friendly_connect_error(status: u16, fallback: &str) -> String {
    match status {
        429 => "Spotify Connect is temporarily busy (rate limit). Please wait a moment and try again.".to_string(),
        401 => "Spotify session expired. Please sign in again.".to_string(),
        403 => "Spotify Connect access was denied for this account or device.".to_string(),
        404 => "No active Spotify Connect device found.".to_string(),
        _ => fallback.to_string(),
    }
}

pub fn parse_connect_devices_value(v: &Value) -> Vec<ConnectDeviceJson> {
    let Some(arr) = v.get("devices").and_then(Value::as_array) else {
        return Vec::new();
    };
    arr.iter()
        .filter_map(|d| {
            let id = d.get("id").and_then(Value::as_str)?.trim();
            if id.is_empty() {
                return None;
            }
            Some(ConnectDeviceJson {
                id: id.to_string(),
                name: d
                    .get("name")
                    .and_then(Value::as_str)
                    .unwrap_or("Spotify device")
                    .to_string(),
                kind: d
                    .get("type")
                    .and_then(Value::as_str)
                    .unwrap_or("Unknown")
                    .to_string(),
                is_active: d.get("is_active").and_then(Value::as_bool).unwrap_or(false),
                is_restricted: d
                    .get("is_restricted")
                    .and_then(Value::as_bool)
                    .unwrap_or(false),
                volume_percent: d
                    .get("volume_percent")
                    .and_then(Value::as_u64)
                    .unwrap_or(0)
                    .min(100) as u32,
            })
        })
        .collect()
}

/// Parses a `spclient.wg.spotify.com/connect-state/v1` cluster JSON response (where `devices`
/// is an object map keyed by device ID with raw volumes in `0..=65535`).
pub fn parse_connect_state_cluster_value(v: &Value) -> Vec<ConnectDeviceJson> {
    if v.get("devices").and_then(Value::as_array).is_some() {
        return parse_connect_devices_value(v);
    }
    let active_id = v
        .get("active_device_id")
        .or_else(|| v.get("activeDeviceId"))
        .and_then(Value::as_str)
        .unwrap_or_default();
    let Some(map) = v.get("devices").and_then(Value::as_object) else {
        return Vec::new();
    };
    let mut out = Vec::with_capacity(map.len());
    for (key, d) in map {
        if key == OBSERVER_DEVICE_ID {
            continue;
        }
        let info = d.get("device_info").unwrap_or(d);
        let id = info
            .get("device_id")
            .or_else(|| info.get("id"))
            .and_then(Value::as_str)
            .unwrap_or(key.as_str())
            .trim();
        if id.is_empty() || id == OBSERVER_DEVICE_ID {
            continue;
        }
        let caps = info.get("capabilities");
        if caps
            .and_then(|c| c.get("hidden"))
            .and_then(Value::as_bool)
            .unwrap_or(false)
        {
            continue;
        }
        let raw_vol = info
            .get("volume")
            .and_then(Value::as_u64)
            .unwrap_or(0);
        let vol_pct = if raw_vol > 100 {
            ((raw_vol.min(65_535) as f64 / 65_535.0) * 100.0).round() as u32
        } else {
            raw_vol as u32
        };
        let is_active = d.get("is_active").and_then(Value::as_bool).unwrap_or(false)
            || (!active_id.is_empty() && id == active_id);
        let kind_raw = info
            .get("device_type")
            .or_else(|| info.get("type"))
            .and_then(Value::as_str)
            .unwrap_or("Speaker");
        let kind = match kind_raw.to_ascii_uppercase().as_str() {
            "COMPUTER" => "Computer",
            "TABLET" => "Tablet",
            "SMARTPHONE" | "PHONE" => "Phone",
            "SPEAKER" => "Speaker",
            "TV" | "CAST_VIDEO" => "TV",
            "CAST_AUDIO" | "AUDIO_DONGLE" => "Cast Audio",
            "GAME_CONSOLE" => "Console",
            "AUTOMOBILE" | "CAR_THING" => "Car",
            _ => "Device",
        };
        let can_control = caps
            .and_then(|c| c.get("is_controllable"))
            .and_then(Value::as_bool)
            .unwrap_or(true);
        out.push(ConnectDeviceJson {
            id: id.to_string(),
            name: info
                .get("name")
                .and_then(Value::as_str)
                .unwrap_or("Spotify device")
                .to_string(),
            kind: kind.to_string(),
            is_active,
            is_restricted: !can_control,
            volume_percent: vol_pct.min(100),
        });
    }
    out.sort_by(|a, b| b.is_active.cmp(&a.is_active).then_with(|| a.name.cmp(&b.name)));
    out
}

async fn get_or_fetch_connection_id(api: &ApiClient) -> Option<String> {
    if let Ok(cache) = CONNECT_CACHE.lock() {
        if let Some((ref id, at)) = cache.dealer_conn_id {
            if at.elapsed() < DEALER_CACHE_TTL {
                return Some(id.clone());
            }
        }
    }
    let fresh = api.dealer_connection_id().await.ok()?;
    if let Ok(mut cache) = CONNECT_CACHE.lock() {
        cache.dealer_conn_id = Some((fresh.clone(), Instant::now()));
    }
    Some(fresh)
}

async fn spclient_connect_request(
    api: &ApiClient,
    method: Method,
    path: &str,
    body: Option<Value>,
    conn_id_override: Option<&str>,
) -> Result<(u16, Vec<u8>), SpotifyError> {
    let conn_id = match conn_id_override.filter(|s| !s.is_empty()) {
        Some(c) => Some(c.to_string()),
        None => get_or_fetch_connection_id(api).await,
    };
    let sp = SpClient::new(api.clone());
    let ct = sp.client_token_cached().await.ok();

    let mut headers: Vec<(&str, String)> = vec![("app-platform", "Win32".to_string())];
    if let Some(c) = conn_id.filter(|s| !s.is_empty()) {
        headers.push(("X-Spotify-Connection-Id", c));
    }
    if let Some(t) = ct.filter(|s| !s.is_empty()) {
        headers.push(("client-token", t));
    }
    let header_refs: Vec<(&str, &str)> = headers.iter().map(|(k, v)| (*k, v.as_str())).collect();
    let payload = body.and_then(|b| serde_json::to_vec(&b).ok());
    api.request_raw(method, &format!("{SPCLIENT_CONNECT_BASE}/{path}"), &header_refs, payload)
        .await
}

fn is_web_api_rate_limited() -> bool {
    CONNECT_CACHE
        .lock()
        .ok()
        .and_then(|c| c.web_rate_limited_until)
        .is_some_and(|until| Instant::now() < until)
}

fn mark_web_api_rate_limited() {
    if let Ok(mut c) = CONNECT_CACHE.lock() {
        c.web_rate_limited_until = Some(Instant::now() + RATE_LIMIT_BACKOFF);
    }
}

/// Merges idle Web API Connect speakers into the primary cluster list without duplicating IDs,
/// preserving `is_active` from either source when the primary entry was inactive.
pub fn merge_connect_devices(
    mut primary: Vec<ConnectDeviceJson>,
    extra: Vec<ConnectDeviceJson>,
) -> Vec<ConnectDeviceJson> {
    for dev in extra {
        if let Some(existing) = primary.iter_mut().find(|d| d.id == dev.id) {
            if !existing.is_active && dev.is_active {
                existing.is_active = true;
            }
            if existing.volume_percent == 0 && dev.volume_percent > 0 {
                existing.volume_percent = dev.volume_percent;
            }
        } else {
            primary.push(dev);
        }
    }
    primary.sort_by(|a, b| b.is_active.cmp(&a.is_active).then_with(|| a.name.cmp(&b.name)));
    primary
}

pub async fn list_connect_devices(
    api: &ApiClient,
    live: Option<&crate::connect_service::LiveConnectSnapshot>,
) -> Result<Vec<ConnectDeviceJson>, SpotifyError> {
    // 0. Instant path: live Dealer cluster snapshot from the persistent Connect service (zero HTTP calls!).
    if let Some(snap) = live.filter(|s| s.connected) {
        return Ok(snap.devices.clone());
    }

    // 1. Return fresh 15s cache to prevent accidental pull-to-refresh hammering.
    if let Ok(cache) = CONNECT_CACHE.lock() {
        if let Some((ref list, at)) = cache.devices {
            if at.elapsed() < DEVICES_CACHE_TTL {
                return Ok(list.clone());
            }
        }
    }

    // 2. Primary fallback: Spotify native spclient connect-state/v1 (avoids Web API 429 limits).
    let observe_body = json!({
        "member_type": "CONNECT_STATE",
        "device": {
            "device_info": {
                "name": "Mystify Android",
                "device_id": OBSERVER_DEVICE_ID,
                "device_type": "OBSERVER",
                "can_play": false,
                "capabilities": {
                    "can_be_player": false,
                    "hidden": true,
                    "needs_full_player_state": true,
                    "is_observable": false
                }
            }
        }
    });
    if let Ok((status, bytes)) = spclient_connect_request(
        api,
        Method::PUT,
        &format!("devices/{OBSERVER_DEVICE_ID}"),
        Some(observe_body),
        live.map(|s| s.connection_id.as_str()),
    )
    .await
    {
        if (200..300).contains(&status) {
            if let Ok(v) = serde_json::from_slice::<Value>(&bytes) {
                let mut parsed = parse_connect_state_cluster_value(&v);
                if !is_web_api_rate_limited() {
                    match api.get_json(&format!("{WEB_PLAYER_BASE}/devices")).await {
                        Ok(web_v) => {
                            let extra = parse_connect_devices_value(&web_v);
                            if !extra.is_empty() {
                                parsed = merge_connect_devices(parsed, extra);
                            }
                        }
                        Err(SpotifyError::Status { status: 429, .. }) => {
                            mark_web_api_rate_limited();
                        }
                        Err(_) => {}
                    }
                }
                if let Ok(mut cache) = CONNECT_CACHE.lock() {
                    cache.devices = Some((parsed.clone(), Instant::now()));
                }
                return Ok(parsed);
            }
        }
    }

    // 3. Fallback: Web API /v1/me/player/devices (guarded by 429 backoff).
    if is_web_api_rate_limited() {
        if let Ok(cache) = CONNECT_CACHE.lock() {
            if let Some((ref stale, _)) = cache.devices {
                return Ok(stale.clone());
            }
        }
        return Err(SpotifyError::Status {
            status: 429,
            body: friendly_connect_error(429, "Spotify Connect is temporarily busy."),
        });
    }

    match api.get_json(&format!("{WEB_PLAYER_BASE}/devices")).await {
        Ok(v) => {
            let parsed = parse_connect_devices_value(&v);
            if let Ok(mut cache) = CONNECT_CACHE.lock() {
                cache.devices = Some((parsed.clone(), Instant::now()));
            }
            Ok(parsed)
        }
        Err(SpotifyError::Status { status, .. }) => {
            if status == 429 {
                mark_web_api_rate_limited();
            }
            Err(SpotifyError::Status {
                status,
                body: friendly_connect_error(status, "Could not load Spotify Connect devices."),
            })
        }
        Err(e) => Err(e),
    }
}

pub async fn transfer_connect(
    api: &ApiClient,
    device_id: &str,
    play: bool,
    live: Option<&crate::connect_service::LiveConnectSnapshot>,
) -> Result<(), SpotifyError> {
    let from_id = live
        .filter(|s| s.connected && !s.local_id.is_empty())
        .map(|s| s.local_id.as_str())
        .unwrap_or(OBSERVER_DEVICE_ID);
    let conn_override = live
        .filter(|s| s.connected)
        .map(|s| s.connection_id.as_str());
    let sp_body = json!({
        "transfer_options": {
            "restore_paused": if play { "resume" } else { "pause" },
            "restore_position": "extrapolate"
        }
    });
    if let Ok((status, _)) = spclient_connect_request(
        api,
        Method::POST,
        &format!("connect/transfer/from/{from_id}/to/{device_id}"),
        Some(sp_body),
        conn_override,
    )
    .await
    {
        if (200..300).contains(&status) {
            if let Ok(mut c) = CONNECT_CACHE.lock() {
                c.devices = None;
            }
            return Ok(());
        }
    }

    let body = json!({
        "device_ids": [device_id],
        "play": play,
    });
    api.put_json_empty(WEB_PLAYER_BASE, Some(&body))
        .await
        .map_err(|e| match e {
            SpotifyError::Status { status, .. } => {
                if status == 429 {
                    mark_web_api_rate_limited();
                }
                SpotifyError::Status {
                    status,
                    body: friendly_connect_error(status, "Could not transfer playback."),
                }
            }
            other => other,
        })
}

pub async fn connect_remote_command(
    api: &ApiClient,
    command: &str,
    value: i64,
    device_id: Option<&str>,
    live: Option<&crate::connect_service::LiveConnectSnapshot>,
) -> Result<(), SpotifyError> {
    let target = device_id.map(str::trim).filter(|s| !s.is_empty());
    let from_id = live
        .filter(|s| s.connected && !s.local_id.is_empty())
        .map(|s| s.local_id.as_str())
        .unwrap_or(OBSERVER_DEVICE_ID);
    let conn_override = live
        .filter(|s| s.connected)
        .map(|s| s.connection_id.as_str());

    // Try native spclient connect-state/v1 command when targeting a known device.
    if let Some(target_id) = target {
        let sp_res = match command {
            "volume" => {
                let raw = ((value.clamp(0, 100) as f64 / 100.0) * 65_535.0).round() as u32;
                spclient_connect_request(
                    api,
                    Method::PUT,
                    &format!("connect/volume/from/{from_id}/to/{target_id}"),
                    Some(json!({ "volume": raw, "connection_type": "CONNECT" })),
                    conn_override,
                )
                .await
            }
            "play" | "pause" | "next" | "previous" => {
                let endpoint = match command {
                    "play" => "resume",
                    "pause" => "pause",
                    "next" => "skip_next",
                    _ => "skip_prev",
                };
                spclient_connect_request(
                    api,
                    Method::POST,
                    &format!("player/command/from/{from_id}/to/{target_id}"),
                    Some(json!({
                        "command": { "endpoint": endpoint },
                        "connection_type": "CONNECT"
                    })),
                    conn_override,
                )
                .await
            }
            "seek" => {
                spclient_connect_request(
                    api,
                    Method::POST,
                    &format!("player/command/from/{from_id}/to/{target_id}"),
                    Some(json!({
                        "command": { "endpoint": "seek_to", "value": value.max(0) },
                        "connection_type": "CONNECT"
                    })),
                    conn_override,
                )
                .await
            }
            "shuffle" => {
                spclient_connect_request(
                    api,
                    Method::POST,
                    &format!("player/command/from/{from_id}/to/{target_id}"),
                    Some(json!({
                        "command": { "endpoint": "set_shuffling_context", "value": value != 0 },
                        "connection_type": "CONNECT"
                    })),
                    conn_override,
                )
                .await
            }
            "repeat_off" | "repeat_context" | "repeat_track" => {
                let (rep_ctx, rep_trk) = match command {
                    "repeat_context" => (true, false),
                    "repeat_track" => (false, true),
                    _ => (false, false),
                };
                spclient_connect_request(
                    api,
                    Method::POST,
                    &format!("player/command/from/{from_id}/to/{target_id}"),
                    Some(json!({
                        "command": {
                            "endpoint": "set_options",
                            "repeating_context": rep_ctx,
                            "repeating_track": rep_trk
                        },
                        "connection_type": "CONNECT"
                    })),
                    conn_override,
                )
                .await
            }
            _ => Err(SpotifyError::Status {
                status: 0,
                body: "Unknown command".into(),
            }),
        };
        if let Ok((status, _)) = sp_res {
            if (200..300).contains(&status) {
                return Ok(());
            }
        }
    }

    let suffix = target
        .map(|id| format!("device_id={id}"))
        .unwrap_or_default();

    let with_query = |path: &str, extra: Option<String>| -> String {
        let mut params = Vec::new();
        if let Some(e) = extra {
            params.push(e);
        }
        if !suffix.is_empty() {
            params.push(suffix.clone());
        }
        if params.is_empty() {
            format!("{WEB_PLAYER_BASE}/{path}")
        } else {
            format!("{WEB_PLAYER_BASE}/{path}?{}", params.join("&"))
        }
    };

    let res = match command {
        "play" => api.put_json_empty(&with_query("play", None), None).await,
        "pause" => api.put_json_empty(&with_query("pause", None), None).await,
        "next" => api.post_empty(&with_query("next", None)).await,
        "previous" => api.post_empty(&with_query("previous", None)).await,
        "volume" => {
            let pct = value.clamp(0, 100);
            api.put_json_empty(
                &with_query("volume", Some(format!("volume_percent={pct}"))),
                None,
            )
            .await
        }
        "seek" => {
            let pos_ms = value.max(0);
            api.put_json_empty(
                &with_query("seek", Some(format!("position_ms={pos_ms}"))),
                None,
            )
            .await
        }
        "shuffle" => {
            let state = if value != 0 { "true" } else { "false" };
            api.put_json_empty(
                &with_query("shuffle", Some(format!("state={state}"))),
                None,
            )
            .await
        }
        "repeat_off" | "repeat_context" | "repeat_track" => {
            let state = match command {
                "repeat_context" => "context",
                "repeat_track" => "track",
                _ => "off",
            };
            api.put_json_empty(
                &with_query("repeat", Some(format!("state={state}"))),
                None,
            )
            .await
        }
        other => Err(SpotifyError::Status {
            status: 0,
            body: format!("Unknown Connect command: {other}"),
        }),
    };
    res.map_err(|e| match e {
        SpotifyError::Status { status, .. } => {
            if status == 429 {
                mark_web_api_rate_limited();
            }
            SpotifyError::Status {
                status,
                body: friendly_connect_error(status, "Connect command failed."),
            }
        }
        other => other,
    })
}

pub fn speaker_to_json(s: &cast::Speaker) -> CastSpeakerJson {
    CastSpeakerJson {
        id: s.id.clone(),
        name: s.name.clone(),
        model: s.model.clone(),
        video: s.video,
    }
}

pub fn upnp_to_json(d: &UpnpDevice) -> UpnpDeviceJson {
    UpnpDeviceJson {
        id: d.id.clone(),
        name: d.name.clone(),
        model: d.model.clone(),
        host: d.host.to_string(),
        sonos: d.sonos,
        group_members: d.group_members,
    }
}

pub fn discover_cast_speakers(timeout_ms: u64) -> Vec<cast::Speaker> {
    let stop = Arc::new(AtomicBool::new(false));
    let stop_timer = stop.clone();
    let wait = Duration::from_millis(timeout_ms.clamp(800, 5000));
    std::thread::spawn(move || {
        std::thread::sleep(wait);
        stop_timer.store(true, Ordering::Relaxed);
    });
    let mut latest = Vec::new();
    cast::search(&stop, Vec::new(), |list| {
        latest = list;
    });
    latest
}

pub fn discover_upnp_devices(timeout_ms: u64) -> Vec<UpnpDevice> {
    let stop = Arc::new(AtomicBool::new(false));
    let stop_timer = stop.clone();
    let wait = Duration::from_millis(timeout_ms.clamp(800, 5000));
    std::thread::spawn(move || {
        std::thread::sleep(wait);
        stop_timer.store(true, Ordering::Relaxed);
    });
    let mut latest = Vec::new();
    cast::upnp::discovery::search(&stop, Vec::new(), |list| {
        latest = list;
    });
    latest
}

pub fn cast_problem_message(problem: cast::Problem) -> &'static str {
    match problem {
        cast::Problem::Silent => "Cast device did not respond on the local network",
        cast::Problem::Fake => "Cast device verification failed",
        cast::Problem::Refused => "Cast device refused Spotify sign-in",
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parse_connect_devices_extracts_valid_entries() {
        let v = json!({
            "devices": [
                {
                    "id": "dev-1",
                    "name": "Living Room TV",
                    "type": "TV",
                    "is_active": true,
                    "is_restricted": false,
                    "volume_percent": 65
                },
                {
                    "id": "",
                    "name": "Ignored"
                }
            ]
        });
        let devices = parse_connect_devices_value(&v);
        assert_eq!(devices.len(), 1);
        assert_eq!(devices[0].id, "dev-1");
        assert_eq!(devices[0].volume_percent, 65);
    }

    #[test]
    fn parse_connect_state_cluster_map_handles_raw_volume_and_hidden_devices() {
        let v = json!({
            "active_device_id": "spk-1",
            "devices": {
                "mystify_android_obs": {
                    "device_info": {
                        "device_id": "mystify_android_obs",
                        "name": "Mystify Observer",
                        "capabilities": { "hidden": true }
                    }
                },
                "spk-1": {
                    "device_info": {
                        "device_id": "spk-1",
                        "name": "Studio Monitor",
                        "device_type": "SPEAKER",
                        "volume": 32768,
                        "capabilities": { "is_controllable": true }
                    }
                },
                "tv-2": {
                    "device_info": {
                        "device_id": "tv-2",
                        "name": "Bedroom TV",
                        "device_type": "TV",
                        "volume": 65535,
                        "capabilities": { "is_controllable": false }
                    }
                }
            }
        });
        let list = parse_connect_state_cluster_value(&v);
        assert_eq!(list.len(), 2);
        assert_eq!(list[0].id, "spk-1");
        assert!(list[0].is_active);
        assert_eq!(list[0].volume_percent, 50);
        assert_eq!(list[1].id, "tv-2");
        assert!(list[1].is_restricted);
        assert_eq!(list[1].volume_percent, 100);
    }

    #[test]
    fn friendly_connect_error_strips_raw_json() {
        let msg = friendly_connect_error(429, "fallback");
        assert!(!msg.contains('{'));
        assert!(msg.to_lowercase().contains("rate limit") || msg.to_lowercase().contains("busy"));
    }

    #[test]
    fn merge_connect_devices_adds_idle_speakers_and_preserves_active() {
        let primary = vec![ConnectDeviceJson {
            id: "dev-1".into(),
            name: "Phone".into(),
            kind: "Phone".into(),
            is_active: false,
            is_restricted: false,
            volume_percent: 0,
        }];
        let extra = vec![
            ConnectDeviceJson {
                id: "dev-1".into(),
                name: "Phone".into(),
                kind: "Phone".into(),
                is_active: true,
                is_restricted: false,
                volume_percent: 60,
            },
            ConnectDeviceJson {
                id: "spk-2".into(),
                name: "Kitchen Speaker".into(),
                kind: "Speaker".into(),
                is_active: false,
                is_restricted: false,
                volume_percent: 35,
            },
        ];
        let merged = merge_connect_devices(primary, extra);
        assert_eq!(merged.len(), 2);
        assert_eq!(merged[0].id, "dev-1");
        assert!(merged[0].is_active);
        assert_eq!(merged[0].volume_percent, 60);
        assert_eq!(merged[1].id, "spk-2");
    }
}
