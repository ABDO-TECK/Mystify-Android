//! Streaming pure-Rust Binary Delta format (`MYDT` v1) for Mystify Android Beta updates.
//!
//! Layout (all integers little-endian, 88-byte fixed header):
//! - Bytes `0..4`:   Magic `b"MYDT"`
//! - Bytes `4..8`:   Format version (`1u32`)
//! - Bytes `8..16`:  Expected base APK byte size (`u64`)
//! - Bytes `16..24`: Expected target APK byte size (`u64`)
//! - Bytes `24..56`: SHA-256 digest of base APK (`[u8; 32]`)
//! - Bytes `56..88`: SHA-256 digest of target APK (`[u8; 32]`)
//! - Bytes `88..`:   Gzip-compressed `bidiff` / `bipatch` delta payload
//!
//! Security properties:
//! - Pure Rust (`bipatch`, `flate2` with `zlib-rs`, `ring`); no unsafe C patchers.
//! - Triple integrity verification (`baseSha256`, `patchSha256`, `targetSha256`).
//! - Hard byte caps on patch file size, uncompressed delta stream (anti-zip-bomb), and target APK.
//! - Atomic temp-file reconstruction; temp file is deleted immediately on any failure.

use flate2::read::GzDecoder;
use ring::digest::{Context as DigestContext, SHA256};
use serde::{Deserialize, Serialize};
use std::fs::{self, File};
use std::io::{self, BufReader, BufWriter, Read, Seek, Write};
use std::path::Path;
use std::sync::atomic::{AtomicU64, Ordering};

static TMP_SEQ: AtomicU64 = AtomicU64::new(1);

pub const MAGIC: &[u8; 4] = b"MYDT";
pub const FORMAT_VERSION: u32 = 1;
pub const HEADER_SIZE: usize = 88;

/// Hard security caps to prevent memory/disk exhaustion attacks.
pub const MAX_PATCH_BYTES: u64 = 200 * 1024 * 1024;
pub const MAX_TARGET_BYTES: u64 = 300 * 1024 * 1024;
pub const MAX_UNCOMPRESSED_STREAM_BYTES: u64 = 400 * 1024 * 1024;
const IO_BUF_BYTES: usize = 64 * 1024;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DeltaHeader {
    pub version: u32,
    pub base_size: u64,
    pub target_size: u64,
    pub base_sha256: String,
    pub target_sha256: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DeltaDiffReport {
    pub base_size: u64,
    pub target_size: u64,
    pub patch_size: u64,
    pub base_sha256: String,
    pub target_sha256: String,
    pub patch_sha256: String,
    pub savings_bytes: i64,
    pub savings_percent: f64,
    pub worthwhile: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DeltaPatchReport {
    pub base_size: u64,
    pub target_size: u64,
    pub patch_size: u64,
    pub base_sha256: String,
    pub patch_sha256: String,
    pub target_sha256: String,
}

pub fn to_hex(bytes: &[u8]) -> String {
    let mut s = String::with_capacity(bytes.len() * 2);
    for b in bytes {
        use std::fmt::Write;
        let _ = write!(&mut s, "{b:02x}");
    }
    s
}

pub fn normalize_sha256_hex(raw: &str) -> Result<String, String> {
    let trimmed = raw.trim().to_ascii_lowercase();
    if trimmed.len() != 64 || !trimmed.bytes().all(|b| b.is_ascii_hexdigit()) {
        return Err("expected 64-character hexadecimal SHA-256 digest".into());
    }
    Ok(trimmed)
}

pub fn constant_time_eq_hex(a: &str, b: &str) -> bool {
    let ab = a.as_bytes();
    let bb = b.as_bytes();
    if ab.len() != bb.len() {
        return false;
    }
    let mut diff = 0u8;
    for (&x, &y) in ab.iter().zip(bb.iter()) {
        diff |= x.to_ascii_lowercase() ^ y.to_ascii_lowercase();
    }
    diff == 0
}

pub fn sha256_file_with_size(path: &Path, max_bytes: u64) -> Result<(String, u64), String> {
    let meta = fs::metadata(path).map_err(|e| format!("stat failed: {e}"))?;
    if !meta.is_file() {
        return Err("target path is not a regular file".into());
    }
    if meta.len() > max_bytes {
        return Err(format!(
            "file exceeds maximum allowed size ({} > {} bytes)",
            meta.len(),
            max_bytes
        ));
    }
    let mut file = File::open(path).map_err(|e| format!("open failed: {e}"))?;
    let mut ctx = DigestContext::new(&SHA256);
    let mut buf = vec![0u8; IO_BUF_BYTES];
    let mut total = 0u64;
    loop {
        let n = file.read(&mut buf).map_err(|e| format!("read failed: {e}"))?;
        if n == 0 {
            break;
        }
        total = total.saturating_add(n as u64);
        if total > max_bytes {
            return Err("file grew past maximum allowed size while hashing".into());
        }
        ctx.update(&buf[..n]);
    }
    Ok((to_hex(ctx.finish().as_ref()), total))
}

pub fn sha256_file(path: &Path) -> Result<String, String> {
    sha256_file_with_size(path, MAX_TARGET_BYTES).map(|(h, _)| h)
}

fn decode_hex_32(hex: &str) -> Result<[u8; 32], String> {
    let norm = normalize_sha256_hex(hex)?;
    let bytes = norm.as_bytes();
    let mut out = [0u8; 32];
    for i in 0..32 {
        let pair = std::str::from_utf8(&bytes[i * 2..i * 2 + 2])
            .map_err(|_| "invalid hex utf8".to_string())?;
        out[i] = u8::from_str_radix(pair, 16).map_err(|_| "invalid hex byte".to_string())?;
    }
    Ok(out)
}

fn read_header_from<R: Read>(reader: &mut R) -> Result<DeltaHeader, String> {
    let mut raw = [0u8; HEADER_SIZE];
    reader
        .read_exact(&mut raw)
        .map_err(|e| format!("delta header truncated: {e}"))?;
    if &raw[0..4] != MAGIC {
        return Err("invalid delta magic (expected MYDT)".into());
    }
    let version = u32::from_le_bytes(raw[4..8].try_into().map_err(|_| "header version")?);
    if version != FORMAT_VERSION {
        return Err(format!("unsupported delta format version: {version}"));
    }
    let base_size = u64::from_le_bytes(raw[8..16].try_into().map_err(|_| "header base_size")?);
    let target_size = u64::from_le_bytes(raw[16..24].try_into().map_err(|_| "header target_size")?);
    if base_size == 0 || base_size > MAX_TARGET_BYTES {
        return Err(format!("delta base_size out of bounds: {base_size}"));
    }
    if target_size == 0 || target_size > MAX_TARGET_BYTES {
        return Err(format!("delta target_size out of bounds: {target_size}"));
    }
    let base_sha256 = to_hex(&raw[24..56]);
    let target_sha256 = to_hex(&raw[56..88]);
    Ok(DeltaHeader {
        version,
        base_size,
        target_size,
        base_sha256,
        target_sha256,
    })
}

pub fn inspect_delta_header(patch_path: &Path) -> Result<DeltaHeader, String> {
    let meta = fs::metadata(patch_path).map_err(|e| format!("stat patch failed: {e}"))?;
    if !meta.is_file() {
        return Err("patch path is not a regular file".into());
    }
    if meta.len() < HEADER_SIZE as u64 || meta.len() > MAX_PATCH_BYTES {
        return Err(format!("patch file size out of bounds: {}", meta.len()));
    }
    let mut f = File::open(patch_path).map_err(|e| format!("open patch failed: {e}"))?;
    read_header_from(&mut f)
}

/// Reader wrapper that strictly caps decompressed bytes to defeat gzip zip-bombs.
struct BoundedReader<R> {
    inner: R,
    read: u64,
    limit: u64,
}

impl<R: Read> BoundedReader<R> {
    fn new(inner: R, limit: u64) -> Self {
        Self {
            inner,
            read: 0,
            limit,
        }
    }
}

impl<R: Read> Read for BoundedReader<R> {
    fn read(&mut self, buf: &mut [u8]) -> io::Result<usize> {
        let n = self.inner.read(buf)?;
        self.read = self.read.saturating_add(n as u64);
        if self.read > self.limit {
            return Err(io::Error::new(
                io::ErrorKind::InvalidData,
                "decompressed delta stream exceeded safety limit",
            ));
        }
        Ok(n)
    }
}

/// Applies a `MYDT` v1 binary delta patch from `patch_path` onto `base_path`, writing the verified
/// reconstructed file atomically to `out_path`.
pub fn apply_delta_file(
    base_path: &Path,
    patch_path: &Path,
    out_path: &Path,
    expected_patch_sha256: Option<&str>,
    expected_target_sha256: Option<&str>,
) -> Result<DeltaPatchReport, String> {
    let (actual_patch_sha, patch_size) = sha256_file_with_size(patch_path, MAX_PATCH_BYTES)?;
    if patch_size < HEADER_SIZE as u64 {
        return Err("patch file is smaller than MYDT header".into());
    }
    if let Some(exp) = expected_patch_sha256.filter(|s| !s.trim().is_empty()) {
        let norm = normalize_sha256_hex(exp)?;
        if !constant_time_eq_hex(&actual_patch_sha, &norm) {
            return Err("patch SHA-256 verification failed".into());
        }
    }

    let mut patch_file = BufReader::with_capacity(
        IO_BUF_BYTES,
        File::open(patch_path).map_err(|e| format!("open patch failed: {e}"))?,
    );
    let header = read_header_from(&mut patch_file)?;

    if let Some(exp_target) = expected_target_sha256.filter(|s| !s.trim().is_empty()) {
        let norm = normalize_sha256_hex(exp_target)?;
        if !constant_time_eq_hex(&header.target_sha256, &norm) {
            return Err("manifest targetSha256 does not match delta header".into());
        }
    }

    let (actual_base_sha, base_size) = sha256_file_with_size(base_path, MAX_TARGET_BYTES)?;
    if base_size != header.base_size {
        return Err(format!(
            "base APK size mismatch (installed={base_size}, expected={})",
            header.base_size
        ));
    }
    if !constant_time_eq_hex(&actual_base_sha, &header.base_sha256) {
        return Err("base APK SHA-256 mismatch".into());
    }

    let parent = out_path
        .parent()
        .ok_or_else(|| "output path has no parent directory".to_string())?;
    fs::create_dir_all(parent).map_err(|e| format!("create output dir failed: {e}"))?;
    let tmp_name = format!(
        ".{}.{}.{}.tmp",
        out_path
            .file_name()
            .and_then(|s| s.to_str())
            .unwrap_or("update.apk"),
        std::process::id(),
        TMP_SEQ.fetch_add(1, Ordering::Relaxed)
    );
    let tmp_path = parent.join(tmp_name);
    let _ = fs::remove_file(&tmp_path);

    let result = (|| -> Result<String, String> {
        let mut base_reader = BufReader::with_capacity(
            IO_BUF_BYTES,
            File::open(base_path).map_err(|e| format!("open base failed: {e}"))?,
        );
        let _ = base_reader.rewind();

        let gz = GzDecoder::new(patch_file);
        let stream_limit = header
            .target_size
            .saturating_add(header.base_size / 2)
            .saturating_add(16 * 1024 * 1024)
            .min(MAX_UNCOMPRESSED_STREAM_BYTES);
        let bounded = BoundedReader::new(gz, stream_limit);

        let mut bipatch_reader = bipatch::Reader::new(bounded, base_reader)
            .map_err(|e| format!("invalid binary patch stream: {e}"))?;

        let out_file = fs::OpenOptions::new()
            .write(true)
            .create_new(true)
            .open(&tmp_path)
            .map_err(|e| format!("create temp output failed: {e}"))?;
        let mut writer = BufWriter::with_capacity(IO_BUF_BYTES, out_file);
        let mut target_hash = DigestContext::new(&SHA256);
        let mut buf = vec![0u8; IO_BUF_BYTES];
        let mut written = 0u64;

        loop {
            let n = bipatch_reader
                .read(&mut buf)
                .map_err(|e| format!("delta patch apply failed: {e}"))?;
            if n == 0 {
                break;
            }
            written = written.saturating_add(n as u64);
            if written > header.target_size || written > MAX_TARGET_BYTES {
                return Err("reconstructed APK exceeded expected target size".into());
            }
            writer
                .write_all(&buf[..n])
                .map_err(|e| format!("write reconstructed APK failed: {e}"))?;
            target_hash.update(&buf[..n]);
        }

        writer
            .flush()
            .map_err(|e| format!("flush reconstructed APK failed: {e}"))?;
        let inner = writer
            .into_inner()
            .map_err(|e| format!("finalize reconstructed APK failed: {e}"))?;
        inner
            .sync_all()
            .map_err(|e| format!("sync reconstructed APK failed: {e}"))?;

        if written != header.target_size {
            return Err(format!(
                "reconstructed APK size mismatch (actual={written}, expected={})",
                header.target_size
            ));
        }

        let actual_target_sha = to_hex(target_hash.finish().as_ref());
        if !constant_time_eq_hex(&actual_target_sha, &header.target_sha256) {
            return Err("reconstructed APK SHA-256 mismatch".into());
        }
        Ok(actual_target_sha)
    })();

    let actual_target_sha = match result {
        Ok(sha) => sha,
        Err(e) => {
            let _ = fs::remove_file(&tmp_path);
            return Err(e);
        }
    };

    if out_path.exists() {
        let _ = fs::remove_file(out_path);
    }
    if let Err(e) = fs::rename(&tmp_path, out_path) {
        let _ = fs::remove_file(&tmp_path);
        return Err(format!("commit reconstructed APK failed: {e}"));
    }

    Ok(DeltaPatchReport {
        base_size,
        target_size: header.target_size,
        patch_size,
        base_sha256: actual_base_sha,
        patch_sha256: actual_patch_sha,
        target_sha256: actual_target_sha,
    })
}

/// Generates a `MYDT` v1 binary delta patch from `old_path` to `new_path`.
#[cfg(feature = "diff")]
pub fn create_delta_file(
    old_path: &Path,
    new_path: &Path,
    out_patch_path: &Path,
) -> Result<DeltaDiffReport, String> {
    use flate2::{write::GzEncoder, Compression};

    let (base_sha256, base_size) = sha256_file_with_size(old_path, MAX_TARGET_BYTES)?;
    let (target_sha256, target_size) = sha256_file_with_size(new_path, MAX_TARGET_BYTES)?;
    let base_bytes = decode_hex_32(&base_sha256)?;
    let target_bytes = decode_hex_32(&target_sha256)?;

    let old_data = fs::read(old_path).map_err(|e| format!("read old file failed: {e}"))?;
    let new_data = fs::read(new_path).map_err(|e| format!("read new file failed: {e}"))?;

    if let Some(parent) = out_patch_path.parent() {
        if !parent.as_os_str().is_empty() {
            fs::create_dir_all(parent).map_err(|e| format!("create patch dir failed: {e}"))?;
        }
    }

    let tmp_path = out_patch_path.with_extension(format!(
        "delta.{}.{}.tmp",
        std::process::id(),
        TMP_SEQ.fetch_add(1, Ordering::Relaxed)
    ));
    let _ = fs::remove_file(&tmp_path);

    let write_res = (|| -> Result<(), String> {
        let f = fs::OpenOptions::new()
            .write(true)
            .create_new(true)
            .open(&tmp_path)
            .map_err(|e| format!("create patch failed: {e}"))?;
        let mut writer = BufWriter::with_capacity(IO_BUF_BYTES, f);

        writer.write_all(MAGIC).map_err(|e| format!("write magic: {e}"))?;
        writer
            .write_all(&FORMAT_VERSION.to_le_bytes())
            .map_err(|e| format!("write version: {e}"))?;
        writer
            .write_all(&base_size.to_le_bytes())
            .map_err(|e| format!("write base_size: {e}"))?;
        writer
            .write_all(&target_size.to_le_bytes())
            .map_err(|e| format!("write target_size: {e}"))?;
        writer
            .write_all(&base_bytes)
            .map_err(|e| format!("write base_sha256: {e}"))?;
        writer
            .write_all(&target_bytes)
            .map_err(|e| format!("write target_sha256: {e}"))?;

        let gz = GzEncoder::new(writer, Compression::new(6));
        let mut encoder = bidiff::SimpleWriter::new(gz);
        let diff_params = bidiff::DiffParams::new(1, Some(16 * 1024 * 1024))
            .map_err(|e| format!("diff params: {e}"))?;
        bidiff::simple_diff_with_params(&old_data, &new_data, &mut encoder, &diff_params)
            .map_err(|e| format!("bidiff failed: {e}"))?;
        let mut gz_done = encoder
            .into_inner()
            .map_err(|e| format!("finalize bidiff writer: {e}"))?;
        gz_done.try_finish().map_err(|e| format!("finish gzip: {e}"))?;
        let mut bw = gz_done.finish().map_err(|e| format!("flush gzip: {e}"))?;
        bw.flush().map_err(|e| format!("flush patch: {e}"))?;
        Ok(())
    })();

    if let Err(e) = write_res {
        let _ = fs::remove_file(&tmp_path);
        return Err(e);
    }

    if out_patch_path.exists() {
        let _ = fs::remove_file(out_patch_path);
    }
    if let Err(e) = fs::rename(&tmp_path, out_patch_path) {
        let _ = fs::remove_file(&tmp_path);
        return Err(format!("commit patch failed: {e}"));
    }

    let (patch_sha256, patch_size) = sha256_file_with_size(out_patch_path, MAX_PATCH_BYTES)?;
    let savings_bytes = target_size as i64 - patch_size as i64;
    let savings_percent = if target_size > 0 {
        ((savings_bytes as f64 / target_size as f64) * 100.0).clamp(-100.0, 100.0)
    } else {
        0.0
    };
    let worthwhile = patch_size < target_size && savings_percent >= 5.0;

    Ok(DeltaDiffReport {
        base_size,
        target_size,
        patch_size,
        base_sha256,
        target_sha256,
        patch_sha256,
        savings_bytes,
        savings_percent: (savings_percent * 10.0).round() / 10.0,
        worthwhile,
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejects_invalid_header_magic_and_bounds() {
        let bad_magic = [0u8; HEADER_SIZE];
        assert!(read_header_from(&mut &bad_magic[..]).is_err());

        let mut bad_ver = [0u8; HEADER_SIZE];
        bad_ver[0..4].copy_from_slice(MAGIC);
        bad_ver[4..8].copy_from_slice(&99u32.to_le_bytes());
        assert!(read_header_from(&mut &bad_ver[..]).is_err());

        let mut huge = [0u8; HEADER_SIZE];
        huge[0..4].copy_from_slice(MAGIC);
        huge[4..8].copy_from_slice(&FORMAT_VERSION.to_le_bytes());
        huge[8..16].copy_from_slice(&1024u64.to_le_bytes());
        huge[16..24].copy_from_slice(&(MAX_TARGET_BYTES + 1).to_le_bytes());
        assert!(read_header_from(&mut &huge[..]).is_err());
    }

    #[test]
    fn bounded_reader_blocks_decompression_bomb() {
        use flate2::{write::GzEncoder, Compression};
        let dir = tempfile::tempdir().unwrap();
        let patch_path = dir.path().join("bomb.delta");
        let base_path = dir.path().join("base.apk");
        let out_path = dir.path().join("out.apk");

        let base = vec![0x41u8; 4096];
        fs::write(&base_path, &base).unwrap();
        let (base_sha, base_size) = sha256_file_with_size(&base_path, MAX_TARGET_BYTES).unwrap();

        let mut header = Vec::with_capacity(HEADER_SIZE);
        header.extend_from_slice(MAGIC);
        header.extend_from_slice(&FORMAT_VERSION.to_le_bytes());
        header.extend_from_slice(&base_size.to_le_bytes());
        header.extend_from_slice(&1024u64.to_le_bytes());
        header.extend_from_slice(&decode_hex_32(&base_sha).unwrap());
        header.extend_from_slice(&[0xABu8; 32]);

        let mut gz = GzEncoder::new(header, Compression::fast());
        let zeros = vec![0u8; 512 * 1024];
        for _ in 0..40 {
            gz.write_all(&zeros).unwrap();
        }
        let payload = gz.finish().unwrap();
        fs::write(&patch_path, payload).unwrap();

        let res = apply_delta_file(&base_path, &patch_path, &out_path, None, None);
        assert!(res.is_err());
        assert!(!out_path.exists());
    }

    #[test]
    fn constant_time_hex_and_validation_work() {
        let a = "a".repeat(64);
        let b = "A".repeat(64);
        let c = "b".repeat(64);
        assert!(constant_time_eq_hex(&a, &b));
        assert!(!constant_time_eq_hex(&a, &c));
        assert!(normalize_sha256_hex("abc").is_err());
        assert!(normalize_sha256_hex(&a).is_ok());
    }

    #[cfg(feature = "diff")]
    #[test]
    fn round_trip_diff_patch_and_tamper_rejection() {
        let dir = tempfile::tempdir().unwrap();
        let old_p = dir.path().join("old.apk");
        let new_p = dir.path().join("new.apk");
        let patch_p = dir.path().join("u.delta");
        let out_p = dir.path().join("rebuilt.apk");

        // Build deterministic synthetic APK-like binaries (shared chunks + shifted edits).
        let mut old_data = Vec::with_capacity(512 * 1024);
        for i in 0..16384u32 {
            old_data.extend_from_slice(&i.wrapping_mul(2654435761).to_le_bytes());
        }
        let mut new_data = old_data.clone();
        new_data[128..160].fill(0xEE);
        new_data.splice(30_000..30_000, [0x42u8; 2048]);

        fs::write(&old_p, &old_data).unwrap();
        fs::write(&new_p, &new_data).unwrap();

        let report = create_delta_file(&old_p, &new_p, &patch_p).expect("diff succeeds");
        assert!(report.patch_size < report.target_size, "delta should beat full copy");
        assert!(report.worthwhile);

        let applied = apply_delta_file(
            &old_p,
            &patch_p,
            &out_p,
            Some(&report.patch_sha256),
            Some(&report.target_sha256),
        )
        .expect("patch succeeds");
        assert_eq!(applied.target_sha256, report.target_sha256);
        assert_eq!(fs::read(&out_p).unwrap(), new_data);

        // Tampered expected patch hash must reject and leave no output.
        let bad_out = dir.path().join("bad.apk");
        let bad_hash = "0".repeat(64);
        assert!(apply_delta_file(&old_p, &patch_p, &bad_out, Some(&bad_hash), None).is_err());
        assert!(!bad_out.exists());

        // Flipped byte inside compressed patch payload must fail cleanly.
        let mut raw = fs::read(&patch_p).unwrap();
        let last = raw.len() - 1;
        raw[last] ^= 0xFF;
        let corrupt_p = dir.path().join("corrupt.delta");
        fs::write(&corrupt_p, raw).unwrap();
        assert!(apply_delta_file(&old_p, &corrupt_p, &bad_out, None, None).is_err());
        assert!(!bad_out.exists());
    }

    #[cfg(feature = "diff")]
    #[test]
    fn stress_multi_megabyte_and_concurrent_patch_application() {
        use std::sync::Arc;
        use std::time::Instant;

        let dir = tempfile::tempdir().unwrap();
        let old_p = Arc::new(dir.path().join("old_big.apk"));
        let new_p = dir.path().join("new_big.apk");
        let patch_p = Arc::new(dir.path().join("big.delta"));

        let size = 4 * 1024 * 1024;
        let mut old_data = vec![0u8; size];
        let mut seed = 0x1234_5678_9abc_def0u64;
        for chunk in old_data.chunks_exact_mut(8) {
            seed = seed.wrapping_mul(6364136223846793005).wrapping_add(1442695040888963407);
            chunk.copy_from_slice(&seed.to_le_bytes());
        }
        let mut new_data = old_data.clone();
        // Modify ~64 KiB across scattered offsets (mimicking updated dex/resources).
        for off in [1024usize, 500_000, 1_500_000, 3_000_000] {
            for b in &mut new_data[off..off + 16_384] {
                *b = b.wrapping_add(7);
            }
        }
        fs::write(&*old_p, &old_data).unwrap();
        fs::write(&new_p, &new_data).unwrap();

        let t0 = Instant::now();
        let diff_rep = create_delta_file(&old_p, &new_p, &patch_p).expect("big diff");
        let diff_ms = t0.elapsed().as_millis();
        eprintln!(
            "MYDT stress diff: base={} new={} patch={} ({:.1}% saved) in {} ms",
            diff_rep.base_size, diff_rep.target_size, diff_rep.patch_size, diff_rep.savings_percent, diff_ms
        );
        assert!(diff_rep.patch_size < diff_rep.target_size / 2);

        // Apply 4 patches concurrently across threads.
        let t1 = Instant::now();
        let handles: Vec<_> = (0..4)
            .map(|idx| {
                let old_p = Arc::clone(&old_p);
                let patch_p = Arc::clone(&patch_p);
                let out_p = dir.path().join(format!("out_{idx}.apk"));
                let p_sha = diff_rep.patch_sha256.clone();
                let t_sha = diff_rep.target_sha256.clone();
                std::thread::spawn(move || {
                    apply_delta_file(&old_p, &patch_p, &out_p, Some(&p_sha), Some(&t_sha))
                        .expect("concurrent patch")
                })
            })
            .collect();
        for h in handles {
            let rep = h.join().expect("thread join");
            assert_eq!(rep.target_sha256, diff_rep.target_sha256);
        }
        let patch_ms = t1.elapsed().as_millis();
        eprintln!("MYDT stress 4x concurrent 4MiB patch completed in {} ms", patch_ms);
        assert!(patch_ms < 20_000, "concurrent patching exceeded budget: {patch_ms} ms");
    }
}
