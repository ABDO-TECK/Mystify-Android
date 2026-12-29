//! Phase 7 Rust bridge helpers: Offline Downloads, audio export (.ogg/.flac), Local Files,
//! Quick Discover, AI DJ, Friends Activity, and What's New releases.

use crate::catalog_bridge::TrackJson;
use mystify_core::{
    catalog::Track,
    downloads::{self, OfflineManifest},
    error::SpotifyError,
    friends::{self, FriendActivity, FriendContextKind},
    user_data,
    util::{now_ms, replace_file},
    AudioCache,
};
use serde::{Deserialize, Serialize};
use std::path::{Path, PathBuf};

/// Returns the shared Android audio cache (512 MiB streaming cap + unpruned `pinned/` store).
pub fn audio_cache() -> AudioCache {
    AudioCache::new(
        user_data::data_dir().join("cache").join("audio"),
        512 * 1024 * 1024,
    )
}

/// Computes total bytes stored under `cache.pinned_dir()`.
pub fn pinned_storage_bytes(cache: &AudioCache) -> u64 {
    let Ok(entries) = std::fs::read_dir(cache.pinned_dir()) else {
        return 0;
    };
    entries
        .flatten()
        .filter_map(|e| e.metadata().ok())
        .filter(|m| m.is_file())
        .map(|m| m.len())
        .sum()
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct OfflinePlaylistSummaryJson {
    pub uri: String,
    pub title: String,
    pub owner: String,
    pub art_url: Option<String>,
    pub color: Option<u32>,
    pub total_tracks: usize,
    pub pinned_tracks: usize,
    pub total_ms: u64,
}

pub fn summarize_offline_manifest(
    manifest: &OfflineManifest,
    cache: &AudioCache,
) -> Vec<OfflinePlaylistSummaryJson> {
    let mut out: Vec<OfflinePlaylistSummaryJson> = manifest
        .playlists
        .values()
        .map(|pl| {
            let uris = pl.download_uris();
            let pinned_tracks = uris.iter().filter(|u| cache.is_pinned(u)).count();
            OfflinePlaylistSummaryJson {
                uri: pl.uri.clone(),
                title: pl.title.clone(),
                owner: pl.owner.clone(),
                art_url: crate::catalog_bridge::pick_art(&pl.art, 320),
                color: pl.color,
                total_tracks: uris.len(),
                pinned_tracks,
                total_ms: if pl.total_ms > 0 {
                    pl.total_ms
                } else {
                    pl.tracks.iter().map(|t| t.duration_ms).sum()
                },
            }
        })
        .collect();
    out.sort_by(|a, b| a.title.to_lowercase().cmp(&b.title.to_lowercase()));
    out
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct FriendActivityJson {
    pub timestamp_ms: u64,
    pub playing: bool,
    pub age_label: String,
    pub user_uri: String,
    pub user_name: String,
    pub user_avatar_url: String,
    pub track_uri: String,
    pub track_name: String,
    pub artist_name: String,
    pub artist_uri: String,
    pub album_name: String,
    pub album_uri: String,
    pub track_art_url: String,
    pub context_uri: String,
    pub context_name: String,
    pub context_kind: String,
}

pub fn friend_to_json(item: &FriendActivity, now_ms: u64) -> FriendActivityJson {
    let context_kind = match item.context.kind {
        FriendContextKind::Playlist => "playlist",
        FriendContextKind::Album => "album",
        FriendContextKind::Artist => "artist",
        FriendContextKind::Other => "other",
    };
    FriendActivityJson {
        timestamp_ms: item.timestamp,
        playing: item.playing || friends::is_listening_now(item.timestamp, now_ms),
        age_label: friends::format_activity_age(item.timestamp, now_ms),
        user_uri: item.user.uri.clone(),
        user_name: item.user.name.clone(),
        user_avatar_url: item.user.image_url.clone(),
        track_uri: item.track.uri.clone(),
        track_name: item.track.name.clone(),
        artist_name: item.track.artist_name.clone(),
        artist_uri: item.track.artist_uri.clone(),
        album_name: item.track.album_name.clone(),
        album_uri: item.track.album_uri.clone(),
        track_art_url: item.track.image_url.clone(),
        context_uri: item.context.uri.clone(),
        context_name: item.context.name.clone(),
        context_kind: context_kind.to_string(),
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct DjResponseJson {
    pub ok: bool,
    pub tracks: Vec<TrackJson>,
    pub missed_voice: bool,
    pub has_next: bool,
    pub message: String,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct LocalFilesJson {
    pub ok: bool,
    pub count: usize,
    pub tracks: Vec<TrackJson>,
}

/// Pure civil-from-days conversion (Howard Hinnant's algorithm) returning UTC `YYYY-MM-DDT00:00:00Z`.
pub fn format_iso_utc_from_epoch_secs(epoch_secs: i64) -> String {
    let z = epoch_secs.div_euclid(86_400) + 719_468;
    let era = if z >= 0 { z } else { z - 146_096 } / 146_097;
    let doe = (z - era * 146_097) as u64;
    let yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365;
    let mut y = yoe as i64 + era * 400;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let d = doy - (153 * mp + 2) / 5 + 1;
    let m = if mp < 10 { mp + 3 } else { mp - 9 };
    if m <= 2 {
        y += 1;
    }
    format!("{y:04}-{m:02}-{d:02}T00:00:00Z")
}

/// Computes an ISO 8601 UTC date string `days` ago from the current wall clock.
pub fn iso_days_ago(days: u64) -> String {
    let now_secs = (now_ms() / 1000) as i64;
    let target = now_secs.saturating_sub((days as i64).saturating_mul(86_400));
    format_iso_utc_from_epoch_secs(target)
}

/// Exports a decrypted audio entry from `cache` as a standard `.ogg` or `.flac` file inside `dest_dir`.
pub fn export_pinned_track(
    cache: &AudioCache,
    track: &Track,
    dest_dir: &Path,
) -> Result<PathBuf, SpotifyError> {
    let (format, raw) = cache.get(&track.uri).ok_or_else(|| SpotifyError::Status {
        status: 0,
        body: "Track audio is not cached locally yet".into(),
    })?;
    let (out_fmt, clean_bytes) = downloads::prepare_export_audio(format, &raw)?;
    std::fs::create_dir_all(dest_dir)?;
    let out_path = downloads::export_file_path(dest_dir, track, out_fmt);
    replace_file(&out_path, clean_bytes);
    if !out_path.exists() {
        return Err(SpotifyError::Io(std::io::Error::other(
            "failed writing exported audio file",
        )));
    }
    Ok(out_path)
}

#[cfg(test)]
mod tests {
    use super::*;
    use mystify_core::downloads::OfflinePlaylist;
    use mystify_core::friends::{FriendContext, FriendTrack, FriendUser};

    #[test]
    fn iso_date_formatter_matches_reference_dates() {
        assert_eq!(format_iso_utc_from_epoch_secs(0), "1970-01-01T00:00:00Z");
        assert_eq!(
            format_iso_utc_from_epoch_secs(1_709_164_800),
            "2024-02-29T00:00:00Z"
        );
        let past = iso_days_ago(30);
        assert_eq!(past.len(), 20);
        assert!(past.ends_with("T00:00:00Z"));
    }

    #[test]
    fn summarize_offline_manifest_counts_pinned_tracks() {
        let dir = std::env::temp_dir().join(format!(
            "mystify_offline_bridge_{}_{}",
            std::process::id(),
            now_ms()
        ));
        let _ = std::fs::remove_dir_all(&dir);
        let cache = AudioCache::new(dir.join("audio"), 10 * 1024 * 1024);

        let t1 = Track {
            uri: "spotify:track:aaa".into(),
            title: "One".into(),
            duration_ms: 120_000,
            playable: true,
            ..Default::default()
        };
        let t2 = Track {
            uri: "spotify:track:bbb".into(),
            title: "Two".into(),
            duration_ms: 180_000,
            playable: true,
            ..Default::default()
        };
        cache.put_pinned(&t1.uri, 1, &vec![42u8; 256]).unwrap();

        let mut manifest = OfflineManifest::default();
        manifest.insert(OfflinePlaylist {
            uri: "spotify:playlist:p1".into(),
            title: "Roadtrip".into(),
            owner: "You".into(),
            tracks: vec![t1, t2],
            total_tracks: 2,
            total_ms: 300_000,
            ..Default::default()
        });

        let summary = summarize_offline_manifest(&manifest, &cache);
        assert_eq!(summary.len(), 1);
        assert_eq!(summary[0].total_tracks, 2);
        assert_eq!(summary[0].pinned_tracks, 1);
        assert!(pinned_storage_bytes(&cache) >= 256);
        let _ = std::fs::remove_dir_all(&dir);
    }

    #[test]
    fn friend_to_json_maps_fields_and_context_kind() {
        let now = 1_700_000_000_000u64;
        let item = FriendActivity {
            timestamp: now - 30_000,
            playing: false,
            user: FriendUser {
                uri: "spotify:user:sam".into(),
                name: "Sam".into(),
                image_url: "https://i.scdn.co/sam".into(),
            },
            track: FriendTrack {
                uri: "spotify:track:t1".into(),
                name: "Nightfall".into(),
                artist_name: "Nova".into(),
                artist_uri: "spotify:artist:a1".into(),
                album_name: "Orbit".into(),
                album_uri: "spotify:album:al1".into(),
                image_url: "https://i.scdn.co/cov".into(),
            },
            context: FriendContext {
                uri: "spotify:album:al1".into(),
                name: "Orbit".into(),
                kind: FriendContextKind::Album,
            },
        };
        let dto = friend_to_json(&item, now);
        assert!(dto.playing);
        assert_eq!(dto.context_kind, "album");
        assert_eq!(dto.user_name, "Sam");
        assert_eq!(dto.track_name, "Nightfall");
    }
}
