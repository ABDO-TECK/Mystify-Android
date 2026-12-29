//! Phase 8 bridge: Spotify Connect devices/transfer/remote commands, Google Cast mDNS discovery
//! & receiver sign-in, and UPnP/DLNA/Sonos local LAN audio casting.

use mystify_core::{
    cast::{self, upnp::soap::UpnpDevice},
    error::SpotifyError,
    ApiClient,
};
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::Arc;
use std::time::Duration;

const WEB_PLAYER_BASE: &str = "https://api.spotify.com/v1/me/player";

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

pub async fn list_connect_devices(api: &ApiClient) -> Result<Vec<ConnectDeviceJson>, SpotifyError> {
    let v = api.get_json(&format!("{WEB_PLAYER_BASE}/devices")).await?;
    Ok(parse_connect_devices_value(&v))
}

pub async fn transfer_connect(
    api: &ApiClient,
    device_id: &str,
    play: bool,
) -> Result<(), SpotifyError> {
    let body = json!({
        "device_ids": [device_id],
        "play": play,
    });
    api.put_json_empty(WEB_PLAYER_BASE, Some(&body)).await
}

pub async fn connect_remote_command(
    api: &ApiClient,
    command: &str,
    value: i64,
    device_id: Option<&str>,
) -> Result<(), SpotifyError> {
    let suffix = device_id
        .map(str::trim)
        .filter(|s| !s.is_empty())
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

    match command {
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
        other => Err(SpotifyError::Status {
            status: 0,
            body: format!("Unknown Connect command: {other}"),
        }),
    }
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
    use std::collections::HashMap;
    use std::net::{IpAddr, Ipv4Addr};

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
        assert!(devices[0].is_active);
        assert_eq!(devices[0].volume_percent, 65);
    }

    #[test]
    fn speaker_and_upnp_converters_preserve_metadata() {
        let sp = cast::Speaker::new(
            "Kitchen",
            "Nest Audio",
            "199172",
            IpAddr::from([192, 168, 1, 10]),
            8009,
        )
        .unwrap();
        let sp_json = speaker_to_json(&sp);
        assert_eq!(sp_json.name, "Kitchen");
        assert!(!sp_json.video);

        let dev = UpnpDevice {
            id: "uuid:sonos-1".into(),
            uuid: "sonos-1".into(),
            name: "Bedroom".into(),
            model: "Sonos One".into(),
            host: Ipv4Addr::new(192, 168, 1, 20),
            sonos: true,
            group_members: 2,
            location: "http://192.168.1.20:1400/xml/device_description.xml".into(),
            services: HashMap::new(),
        };
        let u_json = upnp_to_json(&dev);
        assert!(u_json.sonos);
        assert_eq!(u_json.group_members, 2);
        assert_eq!(u_json.host, "192.168.1.20");
    }
}
