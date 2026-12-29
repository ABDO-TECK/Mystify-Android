//! Account-scoped JSON disk cache for catalog pages (Home, Library, Album, Playlist, Artist, Show).
//!
//! Entries are namespaced by account identifier and [`crate::CORE_VERSION`], written atomically via
//! `mystify_core::util::replace_file`, and bounded by a 24 MiB LRU eviction pass.

use mystify_core::util::{now_ms, replace_file};
use serde::{Deserialize, Serialize};
use std::path::{Path, PathBuf};
use std::time::SystemTime;

/// Maximum aggregate size of cached catalog pages across all accounts.
pub const MAX_PAGE_CACHE_BYTES: u64 = 24 * 1024 * 1024;

#[derive(Debug, Serialize, Deserialize)]
struct CacheEnvelope<T> {
    version: String,
    saved_at_ms: u64,
    payload: T,
}

fn cache_root() -> PathBuf {
    mystify_core::user_data::data_dir()
        .join("cache")
        .join("pages")
}

/// Deterministic, filesystem-safe segment derived from arbitrary account or page keys.
fn sanitize_key(raw: &str) -> String {
    // 64-bit FNV-1a hash keeps filenames short and collision-resistant across URIs and UTF-8.
    let mut hash: u64 = 0xcbf29ce484222325;
    for b in raw.as_bytes() {
        hash ^= *b as u64;
        hash = hash.wrapping_mul(0x100000001b3);
    }
    let prefix: String = raw
        .chars()
        .filter(|c| c.is_ascii_alphanumeric() || *c == '-' || *c == '_')
        .take(24)
        .collect();
    if prefix.is_empty() {
        format!("k_{hash:016x}")
    } else {
        format!("{prefix}_{hash:016x}")
    }
}

fn account_dir_at(root: &Path, account: &str) -> PathBuf {
    let key = if account.trim().is_empty() {
        "default"
    } else {
        account.trim()
    };
    root.join(sanitize_key(key))
}

fn entry_path_at(root: &Path, account: &str, key: &str) -> PathBuf {
    account_dir_at(root, account).join(format!("{}.json", sanitize_key(key)))
}

/// Reads a cached value if it exists and matches `expected_version`.
pub fn load<T: for<'de> Deserialize<'de>>(account: &str, key: &str) -> Option<T> {
    load_at(&cache_root(), account, key, crate::CORE_VERSION)
}

fn load_at<T: for<'de> Deserialize<'de>>(
    root: &Path,
    account: &str,
    key: &str,
    expected_version: &str,
) -> Option<T> {
    let path = entry_path_at(root, account, key);
    let bytes = std::fs::read(path).ok()?;
    let env: CacheEnvelope<T> = serde_json::from_slice(&bytes).ok()?;
    if env.version != expected_version {
        return None;
    }
    Some(env.payload)
}

/// Atomically writes a cached value and runs LRU pruning if total size exceeds 24 MiB.
pub fn save<T: Serialize>(account: &str, key: &str, payload: &T) {
    save_at(
        &cache_root(),
        account,
        key,
        crate::CORE_VERSION,
        payload,
        MAX_PAGE_CACHE_BYTES,
    );
}

fn save_at<T: Serialize>(
    root: &Path,
    account: &str,
    key: &str,
    version: &str,
    payload: &T,
    max_bytes: u64,
) {
    let dir = account_dir_at(root, account);
    if std::fs::create_dir_all(&dir).is_err() {
        return;
    }
    let env = CacheEnvelope {
        version: version.to_string(),
        saved_at_ms: now_ms(),
        payload,
    };
    if let Ok(bytes) = serde_json::to_vec(&env) {
        let path = entry_path_at(root, account, key);
        replace_file(&path, bytes);
        prune_at(root, max_bytes);
    }
}

/// Removes a single cached page for the given account.
pub fn remove(account: &str, key: &str) {
    let path = entry_path_at(&cache_root(), account, key);
    let _ = std::fs::remove_file(path);
}

/// Removes every cached page owned by `account`.
pub fn clear_account(account: &str) {
    clear_account_at(&cache_root(), account);
}

fn clear_account_at(root: &Path, account: &str) {
    let dir = account_dir_at(root, account);
    if dir.exists() {
        let _ = std::fs::remove_dir_all(dir);
    }
}

/// Removes cached pages for all accounts.
pub fn clear_all() {
    let root = cache_root();
    if root.exists() {
        let _ = std::fs::remove_dir_all(root);
    }
}

fn collect_json_files(dir: &Path, out: &mut Vec<(SystemTime, u64, PathBuf)>) {
    let Ok(entries) = std::fs::read_dir(dir) else {
        return;
    };
    for entry in entries.flatten() {
        let path = entry.path();
        if path.is_dir() {
            collect_json_files(&path, out);
        } else if path.extension().and_then(|e| e.to_str()) == Some("json") {
            if let Ok(meta) = entry.metadata() {
                let mtime = meta.modified().unwrap_or(SystemTime::UNIX_EPOCH);
                out.push((mtime, meta.len(), path));
            }
        }
    }
}

fn prune_at(root: &Path, max_bytes: u64) {
    let mut files = Vec::new();
    collect_json_files(root, &mut files);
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

#[cfg(test)]
mod tests {
    use super::*;
    use std::time::Duration;

    fn temp_root(label: &str) -> PathBuf {
        let dir = std::env::temp_dir().join(format!(
            "mystify_page_cache_{label}_{}_{}",
            std::process::id(),
            now_ms()
        ));
        let _ = std::fs::remove_dir_all(&dir);
        std::fs::create_dir_all(&dir).unwrap();
        dir
    }

    #[test]
    fn round_trips_and_rejects_mismatched_version() {
        let root = temp_root("roundtrip");
        let payload = serde_json::json!({ "greeting": "Good evening" });
        save_at(&root, "alice", "home:", "0.4.0-alpha.1", &payload, MAX_PAGE_CACHE_BYTES);

        let hit: Option<serde_json::Value> = load_at(&root, "alice", "home:", "0.4.0-alpha.1");
        assert_eq!(hit, Some(payload));

        let stale: Option<serde_json::Value> = load_at(&root, "alice", "home:", "0.5.0-alpha.1");
        assert!(stale.is_none());

        let other_user: Option<serde_json::Value> =
            load_at(&root, "bob", "home:", "0.4.0-alpha.1");
        assert!(other_user.is_none());

        clear_account_at(&root, "alice");
        assert!(load_at::<serde_json::Value>(&root, "alice", "home:", "0.4.0-alpha.1").is_none());
        let _ = std::fs::remove_dir_all(&root);
    }

    #[test]
    fn prune_evicts_oldest_entries_when_over_budget() {
        let root = temp_root("prune");
        let blob = "x".repeat(400);
        save_at(&root, "u", "first", "0.4.0", &blob, 100_000);
        std::thread::sleep(Duration::from_millis(25));
        save_at(&root, "u", "second", "0.4.0", &blob, 100_000);
        std::thread::sleep(Duration::from_millis(25));
        // Budget enough for ~1 entry triggers eviction of oldest ("first").
        save_at(&root, "u", "third", "0.4.0", &blob, 700);

        assert!(load_at::<String>(&root, "u", "first", "0.4.0").is_none());
        assert!(load_at::<String>(&root, "u", "third", "0.4.0").is_some());
        let _ = std::fs::remove_dir_all(&root);
    }

    #[test]
    fn sanitize_key_handles_special_and_unicode_strings() {
        let a = sanitize_key("spotify:playlist:37i9dQZF1DXcBWIGoYBM5M");
        let b = sanitize_key("spotify:playlist:../../../etc/passwd");
        let c = sanitize_key("اغاني عربية");
        assert!(!a.contains('/') && !a.contains(':'));
        assert!(!b.contains('/') && !b.contains(".."));
        assert!(c.starts_with("k_"));
        assert_ne!(a, b);
    }
}
