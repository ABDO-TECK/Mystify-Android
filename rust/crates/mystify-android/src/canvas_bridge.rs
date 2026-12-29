//! Spotify Canvas metadata loader and 32 MiB LRU disk cache for looping video/image backdrops.

use mystify_core::{
    canvas,
    error::SpotifyError,
    util::replace_file,
    ApiClient, Pathfinder,
};
use serde::{Deserialize, Serialize};
use std::path::{Path, PathBuf};
use std::time::SystemTime;

/// Maximum aggregate size of downloaded Canvas media cached on disk (32 MiB).
pub const MAX_CANVAS_CACHE_BYTES: u64 = 32 * 1024 * 1024;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct CanvasPayloadJson {
    pub ok: bool,
    pub has_canvas: bool,
    pub track_uri: String,
    pub uri: String,
    pub kind: String,
    pub is_video: bool,
    pub url: Option<String>,
    pub local_path: Option<String>,
}

/// Determines whether a Canvas payload points to a video loop (e.g. MP4/WebM) vs. static/GIF image.
pub fn is_video_canvas(kind: &str, url: Option<&str>) -> bool {
    if kind.to_ascii_uppercase().contains("VIDEO") {
        return true;
    }
    if let Some(u) = url {
        let path_part = u.split('?').next().unwrap_or(u).to_ascii_lowercase();
        if path_part.ends_with(".mp4")
            || path_part.ends_with(".webm")
            || path_part.ends_with(".m4v")
        {
            return true;
        }
    }
    false
}

/// Selects a clean file extension for the cached Canvas asset.
pub fn canvas_ext(is_video: bool, url: Option<&str>) -> &'static str {
    if is_video {
        if let Some(u) = url {
            let path_part = u.split('?').next().unwrap_or(u).to_ascii_lowercase();
            if path_part.ends_with(".webm") {
                return "webm";
            }
            if path_part.ends_with(".m4v") {
                return "m4v";
            }
        }
        return "mp4";
    }
    if let Some(u) = url {
        let path_part = u.split('?').next().unwrap_or(u).to_ascii_lowercase();
        if path_part.ends_with(".gif") {
            return "gif";
        }
        if path_part.ends_with(".webp") {
            return "webp";
        }
        if path_part.ends_with(".png") {
            return "png";
        }
    }
    "jpg"
}

fn cache_root() -> PathBuf {
    mystify_core::user_data::data_dir()
        .join("cache")
        .join("canvas")
}

fn sanitize_name(raw: &str) -> String {
    let mut hash: u64 = 0xcbf29ce484222325;
    for b in raw.as_bytes() {
        hash ^= *b as u64;
        hash = hash.wrapping_mul(0x100000001b3);
    }
    let prefix: String = raw
        .chars()
        .filter(|c| c.is_ascii_alphanumeric() || *c == '-' || *c == '_')
        .take(20)
        .collect();
    if prefix.is_empty() {
        format!("c_{hash:016x}")
    } else {
        format!("{prefix}_{hash:016x}")
    }
}

pub fn cached_canvas_file(track_uri: &str, file_id: Option<&str>, ext: &str) -> PathBuf {
    cached_canvas_file_at(&cache_root(), track_uri, file_id, ext)
}

fn cached_canvas_file_at(root: &Path, track_uri: &str, file_id: Option<&str>, ext: &str) -> PathBuf {
    let key = file_id
        .filter(|id| !id.is_empty())
        .map(|id| format!("{track_uri}:{id}"))
        .unwrap_or_else(|| track_uri.to_string());
    root.join(format!("{}.{}", sanitize_name(&key), ext))
}

pub fn save_canvas_bytes(path: &Path, bytes: &[u8]) {
    save_canvas_bytes_at(&cache_root(), path, bytes, MAX_CANVAS_CACHE_BYTES);
}

fn save_canvas_bytes_at(root: &Path, path: &Path, bytes: &[u8], max_bytes: u64) {
    if bytes.is_empty() {
        return;
    }
    if std::fs::create_dir_all(root).is_err() {
        return;
    }
    replace_file(path, bytes);
    prune_canvas_dir(root, max_bytes);
}

fn prune_canvas_dir(root: &Path, max_bytes: u64) {
    let Ok(entries) = std::fs::read_dir(root) else {
        return;
    };
    let mut files: Vec<(SystemTime, u64, PathBuf)> = Vec::new();
    for entry in entries.flatten() {
        let path = entry.path();
        if !path.is_file() || path.extension().and_then(|e| e.to_str()) == Some("tmp") {
            continue;
        }
        if let Ok(meta) = entry.metadata() {
            files.push((
                meta.modified().unwrap_or(SystemTime::UNIX_EPOCH),
                meta.len(),
                path,
            ));
        }
    }
    let mut total: u64 = files.iter().map(|(_, len, _)| *len).sum();
    if total <= max_bytes {
        return;
    }
    files.sort_by_key(|(mtime, _, _)| *mtime);
    for (_, len, path) in files {
        if total <= max_bytes {
            break;
        }
        if std::fs::remove_file(&path).is_ok() {
            total = total.saturating_sub(len);
        }
    }
}

/// Fetches Canvas metadata and caches its media file locally.
/// If downloading media fails, still returns the remote `url` with `local_path: None` so image fallback works.
pub async fn load_and_cache_canvas(
    api: &ApiClient,
    track_uri: &str,
) -> Result<CanvasPayloadJson, SpotifyError> {
    let pf = Pathfinder::new(api.clone());
    let Some(info) = canvas::load_canvas(&pf, track_uri).await? else {
        return Ok(CanvasPayloadJson {
            ok: true,
            has_canvas: false,
            track_uri: track_uri.to_string(),
            uri: String::new(),
            kind: String::new(),
            is_video: false,
            url: None,
            local_path: None,
        });
    };

    let is_video = is_video_canvas(&info.kind, info.url.as_deref());
    let ext = canvas_ext(is_video, info.url.as_deref());

    let local_path = if info.url.is_some() {
        let dest = cached_canvas_file(track_uri, info.file_id.as_deref(), ext);
        let has_valid_file = dest
            .metadata()
            .map(|m| m.is_file() && m.len() > 0)
            .unwrap_or(false);
        if has_valid_file {
            Some(dest.to_string_lossy().to_string())
        } else {
            match canvas::download_canvas(api, &info).await {
                Ok(bytes) if !bytes.is_empty() => {
                    save_canvas_bytes(&dest, &bytes);
                    dest.exists().then(|| dest.to_string_lossy().to_string())
                }
                _ => None,
            }
        }
    } else {
        None
    };

    Ok(CanvasPayloadJson {
        ok: true,
        has_canvas: info.url.is_some(),
        track_uri: track_uri.to_string(),
        uri: info.uri,
        kind: info.kind,
        is_video,
        url: info.url,
        local_path,
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    use mystify_core::util::now_ms;
    use std::time::Duration;

    #[test]
    fn video_and_extension_detection_covers_spotify_canvas_types() {
        assert!(is_video_canvas("VIDEO_LOOPING", None));
        assert!(is_video_canvas("UNKNOWN", Some("https://canvaz.scdn.co/upload/abc.mp4?token=1")));
        assert!(!is_video_canvas("IMAGE", Some("https://canvaz.scdn.co/upload/abc.jpg")));

        assert_eq!(canvas_ext(true, Some("https://cdn/x.mp4?a=1")), "mp4");
        assert_eq!(canvas_ext(true, Some("https://cdn/x.webm")), "webm");
        assert_eq!(canvas_ext(false, Some("https://cdn/x.gif?q=1")), "gif");
        assert_eq!(canvas_ext(false, Some("https://cdn/x.webp")), "webp");
        assert_eq!(canvas_ext(false, None), "jpg");
    }

    #[test]
    fn canvas_lru_prune_evicts_oldest_files() {
        let root = std::env::temp_dir().join(format!(
            "mystify_canvas_cache_{}_{}",
            std::process::id(),
            now_ms()
        ));
        let _ = std::fs::remove_dir_all(&root);
        let p1 = cached_canvas_file_at(&root, "spotify:track:1", Some("f1"), "mp4");
        let p2 = cached_canvas_file_at(&root, "spotify:track:2", Some("f2"), "mp4");
        let p3 = cached_canvas_file_at(&root, "spotify:track:3", Some("f3"), "mp4");
        let chunk = vec![7u8; 500];

        save_canvas_bytes_at(&root, &p1, &chunk, 10_000);
        std::thread::sleep(Duration::from_millis(25));
        save_canvas_bytes_at(&root, &p2, &chunk, 10_000);
        std::thread::sleep(Duration::from_millis(25));
        save_canvas_bytes_at(&root, &p3, &chunk, 750);

        assert!(!p1.exists());
        assert!(p3.exists());
        let _ = std::fs::remove_dir_all(&root);
    }
}
