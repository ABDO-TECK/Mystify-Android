//! JSON DTOs, UTF-16 offset conversion, offline readings computation, and versioned disk cache
//! for synced lyrics (`mystify_core::lyrics` + `mystify_core::readings`).

use mystify_core::{
    lyrics::{LyricLine, Lyrics, Syllable},
    readings,
    util::{now_ms, replace_file},
};
use serde::{Deserialize, Serialize};
use std::path::{Path, PathBuf};
use std::time::SystemTime;

/// Maximum aggregate size of cached lyrics envelopes on disk (16 MiB).
pub const MAX_LYRICS_CACHE_BYTES: u64 = 16 * 1024 * 1024;

#[derive(Debug, Serialize, Deserialize)]
struct LyricsCacheEnvelope {
    version: String,
    saved_at_ms: u64,
    lyrics: Lyrics,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct SyllableJson {
    pub start_u16: usize,
    pub start_ms: u64,
    pub end_ms: Option<u64>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct RubyJson {
    pub start_u16: usize,
    pub end_u16: usize,
    pub text: String,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct LyricLineJson {
    pub start_ms: u64,
    pub end_ms: Option<u64>,
    pub words: String,
    pub syllables: Vec<SyllableJson>,
    pub translation: Option<String>,
    pub background_words: Option<String>,
    pub background_syllables: Vec<SyllableJson>,
    pub is_background: bool,
    pub ruby: Vec<RubyJson>,
    pub roman: String,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct LyricsPayloadJson {
    pub ok: bool,
    pub cached: bool,
    pub track_uri: String,
    pub sync_type: String,
    pub is_synced: bool,
    pub has_word_sync: bool,
    pub provider: Option<String>,
    pub provider_display_name: Option<String>,
    pub language: Option<String>,
    pub is_rtl: bool,
    pub has_furigana: bool,
    pub has_romanization: bool,
    pub lines: Vec<LyricLineJson>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct LineReadingJson {
    pub ruby: Vec<RubyJson>,
    pub roman: String,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct ReadingsPayloadJson {
    pub ok: bool,
    pub has_furigana: bool,
    pub has_romanization: bool,
    pub readings: Vec<LineReadingJson>,
}

/// Converts a UTF-8 byte index into a UTF-16 code-unit offset matching Kotlin `String` indexing.
/// Clamps safely to a valid UTF-8 character boundary so multi-byte characters and emoji never panic.
pub fn byte_to_utf16(text: &str, byte_idx: usize) -> usize {
    let mut clamped = byte_idx.min(text.len());
    while clamped > 0 && !text.is_char_boundary(clamped) {
        clamped -= 1;
    }
    text[..clamped].encode_utf16().count()
}

fn convert_syllables(text: &str, syllables: &[Syllable]) -> Vec<SyllableJson> {
    syllables
        .iter()
        .map(|s| SyllableJson {
            start_u16: byte_to_utf16(text, s.start),
            start_ms: s.start_ms,
            end_ms: s.end_ms,
        })
        .collect()
}

fn convert_line(line: &LyricLine, reading: Option<&readings::LineReading>) -> LyricLineJson {
    let syllables = convert_syllables(&line.words, &line.syllables);
    let background_syllables = line
        .background_words
        .as_deref()
        .map(|bg| convert_syllables(bg, &line.background_syllables))
        .unwrap_or_default();

    let (ruby, roman) = match reading {
        Some(r) => {
            let rubies = r
                .ruby
                .iter()
                .map(|rb| RubyJson {
                    start_u16: byte_to_utf16(&line.words, rb.start),
                    end_u16: byte_to_utf16(&line.words, rb.end),
                    text: rb.text.clone(),
                })
                .filter(|rb| rb.end_u16 > rb.start_u16 && !rb.text.is_empty())
                .collect();
            (rubies, r.roman.clone())
        }
        None => (Vec::new(), String::new()),
    };

    LyricLineJson {
        start_ms: line.start_ms,
        end_ms: line.end_ms,
        words: line.words.clone(),
        syllables,
        translation: line.translation.clone(),
        background_words: line.background_words.clone(),
        background_syllables,
        is_background: line.is_background,
        ruby,
        roman,
    }
}

impl LyricsPayloadJson {
    /// Builds the JNI payload and computes offline readings (Furigana / Romaji / Pinyin / Hangul)
    /// when the lyric lines contain East Asian scripts.
    pub fn from_lyrics(track_uri: &str, lyrics: &Lyrics, cached: bool) -> Self {
        let (want_furigana, want_roman) =
            readings::wanted(lyrics.lines.iter().map(|l| l.words.as_str()));
        let computed = if want_furigana || want_roman {
            let texts: Vec<String> = lyrics.lines.iter().map(|l| l.words.clone()).collect();
            readings::read(&texts)
        } else {
            Vec::new()
        };

        let lines: Vec<LyricLineJson> = lyrics
            .lines
            .iter()
            .enumerate()
            .map(|(i, line)| convert_line(line, computed.get(i)))
            .collect();

        let is_synced = lyrics.sync_type != "UNSYNCED" && !lines.is_empty();
        let has_word_sync = lines
            .iter()
            .any(|l| !l.syllables.is_empty() || !l.background_syllables.is_empty());
        let has_furigana = lines.iter().any(|l| !l.ruby.is_empty());
        let has_romanization = lines.iter().any(|l| !l.roman.is_empty());

        Self {
            ok: true,
            cached,
            track_uri: track_uri.to_string(),
            sync_type: lyrics.sync_type.clone(),
            is_synced,
            has_word_sync,
            provider: lyrics.provider.clone(),
            provider_display_name: lyrics.provider_display_name.clone(),
            language: lyrics.language.clone(),
            is_rtl: lyrics.is_rtl,
            has_furigana,
            has_romanization,
            lines,
        }
    }
}

/// Computes offline Furigana and Latin romanization for arbitrary lines.
pub fn compute_readings_json(lines: &[String]) -> String {
    let (want_furigana, want_roman) = readings::wanted(lines.iter().map(|l| l.as_str()));
    let computed = if want_furigana || want_roman {
        readings::read(lines)
    } else {
        vec![readings::LineReading::default(); lines.len()]
    };

    let items: Vec<LineReadingJson> = lines
        .iter()
        .zip(computed.iter())
        .map(|(text, r)| {
            let ruby = r
                .ruby
                .iter()
                .map(|rb| RubyJson {
                    start_u16: byte_to_utf16(text, rb.start),
                    end_u16: byte_to_utf16(text, rb.end),
                    text: rb.text.clone(),
                })
                .filter(|rb| rb.end_u16 > rb.start_u16 && !rb.text.is_empty())
                .collect();
            LineReadingJson {
                ruby,
                roman: r.roman.clone(),
            }
        })
        .collect();

    let has_furigana = items.iter().any(|r| !r.ruby.is_empty());
    let has_romanization = items.iter().any(|r| !r.roman.is_empty());

    let payload = ReadingsPayloadJson {
        ok: true,
        has_furigana,
        has_romanization,
        readings: items,
    };
    serde_json::to_string(&payload).unwrap_or_else(|e| {
        serde_json::json!({ "ok": false, "error": e.to_string() }).to_string()
    })
}

fn cache_root() -> PathBuf {
    mystify_core::user_data::data_dir()
        .join("cache")
        .join("lyrics")
}

fn sanitize_track_key(track_uri: &str) -> String {
    let mut hash: u64 = 0xcbf29ce484222325;
    for b in track_uri.as_bytes() {
        hash ^= *b as u64;
        hash = hash.wrapping_mul(0x100000001b3);
    }
    let tail: String = track_uri
        .rsplit(':')
        .next()
        .unwrap_or("")
        .chars()
        .filter(|c| c.is_ascii_alphanumeric() || *c == '-' || *c == '_')
        .take(24)
        .collect();
    if tail.is_empty() {
        format!("lyr_{hash:016x}.json")
    } else {
        format!("{tail}_{hash:016x}.json")
    }
}

pub fn load_cached_lyrics(track_uri: &str) -> Option<Lyrics> {
    load_cached_at(&cache_root(), track_uri, crate::CORE_VERSION)
}

fn load_cached_at(root: &Path, track_uri: &str, expected_version: &str) -> Option<Lyrics> {
    let path = root.join(sanitize_track_key(track_uri));
    let bytes = std::fs::read(path).ok()?;
    let env: LyricsCacheEnvelope = serde_json::from_slice(&bytes).ok()?;
    if env.version != expected_version {
        return None;
    }
    Some(env.lyrics)
}

pub fn save_cached_lyrics(track_uri: &str, lyrics: &Lyrics) {
    save_cached_at(
        &cache_root(),
        track_uri,
        crate::CORE_VERSION,
        lyrics,
        MAX_LYRICS_CACHE_BYTES,
    );
}

fn save_cached_at(
    root: &Path,
    track_uri: &str,
    version: &str,
    lyrics: &Lyrics,
    max_bytes: u64,
) {
    if std::fs::create_dir_all(root).is_err() {
        return;
    }
    let env = LyricsCacheEnvelope {
        version: version.to_string(),
        saved_at_ms: now_ms(),
        lyrics: lyrics.clone(),
    };
    if let Ok(bytes) = serde_json::to_vec(&env) {
        let path = root.join(sanitize_track_key(track_uri));
        replace_file(&path, bytes);
        prune_dir(root, max_bytes);
    }
}

fn prune_dir(root: &Path, max_bytes: u64) {
    let Ok(entries) = std::fs::read_dir(root) else {
        return;
    };
    let mut files: Vec<(SystemTime, u64, PathBuf)> = Vec::new();
    for entry in entries.flatten() {
        let path = entry.path();
        if path.extension().and_then(|e| e.to_str()) != Some("json") {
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

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn byte_to_utf16_handles_ascii_cjk_arabic_and_emoji() {
        let s = "A春🎵م";
        // Byte offsets: 'A'=0..1 (u16=0..1), '春'=1..4 (u16=1..2), '🎵'=4..8 (u16=2..4), 'م'=8..10 (u16=4..5)
        assert_eq!(byte_to_utf16(s, 0), 0);
        assert_eq!(byte_to_utf16(s, 1), 1);
        assert_eq!(byte_to_utf16(s, 4), 2);
        assert_eq!(byte_to_utf16(s, 8), 4);
        assert_eq!(byte_to_utf16(s, 10), 5);
        // Mid-character byte clamps safely down to the preceding char boundary.
        assert_eq!(byte_to_utf16(s, 6), 2);
        assert_eq!(byte_to_utf16(s, 999), 5);
    }

    #[test]
    fn japanese_lyrics_produce_utf16_furigana_and_romaji() {
        let lyrics = Lyrics {
            sync_type: "LINE_SYNCED".into(),
            lines: vec![LyricLine {
                start_ms: 1000,
                end_ms: Some(4000),
                words: "春が来た".into(),
                ..Default::default()
            }],
            provider_display_name: Some("Musixmatch".into()),
            ..Default::default()
        };
        let dto = LyricsPayloadJson::from_lyrics("spotify:track:jp", &lyrics, false);
        assert!(dto.ok);
        assert!(dto.is_synced);
        assert!(dto.has_furigana);
        assert!(dto.has_romanization);
        assert_eq!(dto.lines[0].roman, "haru ga kita");
        let utf16: Vec<u16> = dto.lines[0].words.encode_utf16().collect();
        let rb = &dto.lines[0].ruby[0];
        let sliced = String::from_utf16(&utf16[rb.start_u16..rb.end_u16]).unwrap();
        assert_eq!(sliced, "春");
        assert_eq!(rb.text, "はる");
    }

    #[test]
    fn korean_and_chinese_produce_romanization() {
        let ko = Lyrics {
            sync_type: "UNSYNCED".into(),
            lines: vec![LyricLine {
                words: "한국어".into(),
                ..Default::default()
            }],
            ..Default::default()
        };
        let ko_dto = LyricsPayloadJson::from_lyrics("spotify:track:ko", &ko, false);
        assert!(ko_dto.has_romanization);
        assert!(!ko_dto.has_furigana);
        assert_eq!(ko_dto.lines[0].roman, "hangugeo");

        let zh = Lyrics {
            sync_type: "UNSYNCED".into(),
            lines: vec![LyricLine {
                words: "春天来了".into(),
                ..Default::default()
            }],
            ..Default::default()
        };
        let zh_dto = LyricsPayloadJson::from_lyrics("spotify:track:zh", &zh, false);
        assert!(zh_dto.has_romanization);
        assert_eq!(zh_dto.lines[0].roman, "chūn tiān lái le");
    }

    #[test]
    fn word_synced_lyrics_convert_syllable_offsets() {
        let words = "🎵 hi world";
        let hi_byte = words.find("hi").unwrap();
        let world_byte = words.find("world").unwrap();
        let lyrics = Lyrics {
            sync_type: "SYLLABLE_SYNCED".into(),
            lines: vec![LyricLine {
                start_ms: 0,
                end_ms: Some(3000),
                words: words.into(),
                syllables: vec![
                    Syllable {
                        start: hi_byte,
                        start_ms: 200,
                        end_ms: Some(800),
                    },
                    Syllable {
                        start: world_byte,
                        start_ms: 900,
                        end_ms: Some(1600),
                    },
                ],
                ..Default::default()
            }],
            ..Default::default()
        };
        let dto = LyricsPayloadJson::from_lyrics("spotify:track:ws", &lyrics, true);
        assert!(dto.cached);
        assert!(dto.has_word_sync);
        assert_eq!(dto.lines[0].syllables[0].start_u16, 3); // "🎵 " -> 2 + 1
        assert_eq!(dto.lines[0].syllables[1].start_u16, 6); // "🎵 hi " -> 2 + 4
    }

    #[test]
    fn lyrics_cache_round_trips_and_checks_version() {
        let root = std::env::temp_dir().join(format!(
            "mystify_lyrics_cache_{}_{}",
            std::process::id(),
            now_ms()
        ));
        let _ = std::fs::remove_dir_all(&root);
        let lyrics = Lyrics {
            sync_type: "LINE_SYNCED".into(),
            lines: vec![LyricLine {
                start_ms: 500,
                words: "Hello".into(),
                ..Default::default()
            }],
            ..Default::default()
        };
        save_cached_at(&root, "spotify:track:abc", "0.5.0-alpha.1", &lyrics, MAX_LYRICS_CACHE_BYTES);
        let hit = load_cached_at(&root, "spotify:track:abc", "0.5.0-alpha.1");
        assert!(hit.is_some());
        assert_eq!(hit.unwrap().lines[0].words, "Hello");
        assert!(load_cached_at(&root, "spotify:track:abc", "0.6.0-alpha.1").is_none());
        let _ = std::fs::remove_dir_all(&root);
    }
}
