---
name: stress-load-benchmark-ci
description: >-
  Use this skill when designing, writing, reviewing, or debugging automated
  stress, load, concurrency, memory, and latency benchmark tests in CI for
  Mystify Android (Rust caches, DSP/EQ/FFT, JNI JSON serialization, Binary Delta
  patcher, and Kotlin/JVM parsers, updaters, and state helpers).
---

# Stress, Load, Concurrency, Memory & Latency Testing in CI

Every feature, fix, and release in Mystify Android must pass permanent stress & performance gates on GitHub Actions.

## Rust Stress Test Standards

Place deterministic stress suites in crate tests (`#[test] fn stress_...`) so `cargo test --workspace` executes them on every CI push without needing external services or hardware:

1. **Concurrency & Lock Contention:**
   - Spawn `8–16` threads hammering shared caches/maps/atomics (`page_cache`, `track_index`, `VisualizerState`, delta patcher concurrent readers/writers).
   - Verify zero deadlocks, zero panics, bounded cache eviction (size never exceeds configured cap), and data integrity after concurrent mutations.
2. **Audio DSP / EQ / FFT Throughput & Latency:**
   - Process large bursts of PCM frames (e.g., 10+ seconds of 48 kHz stereo buffers) through EQ/effects/FFT pipelines.
   - Assert finite outputs (no `NaN` or `Inf`), bounded amplitude, and deterministic elapsed-time budget well below real-time deadline.
3. **Binary Delta Patcher Stress & Bomb Defense:**
   - Round-trip synthetic multi-megabyte APK-like blobs with diffs (insertions, shifts, edits, incompressible blocks).
   - Verify peak memory remains bounded, patch application stays fast, and **adversarial inputs** (truncated gzip, corrupted SHA-256, flipped header magic, oversized claimed `target_size`, zip-bomb expanding past cap) fail cleanly with `Err(...)` and delete temp files.
   - Run multiple patch checks concurrently across threads.
4. **JNI Payload Serialization Stress:**
   - Serialize/deserialize large library/playlist/lyrics/update-manifest JSON payloads and assert latency budgets and zero panics on malformed UTF-8 / control characters.

## Android / JVM Stress & Latency Tests

1. Execute via `gradle --no-daemon testDebugUnitTest`.
2. Cover:
   - Concurrent `AppUpdater` URL validation, redirect host validation, semver Beta channel ordering, and manifest parsing under `ExecutorService` / thread bursts.
   - `CssThemeEngine` parsing large, deeply nested, and adversarial CSS strings within strict wall-clock bounds.
   - `CrashReporter` redaction regex benchmark on huge stack traces with embedded tokens (avoid catastrophic backtracking / ReDoS!).
   - Adaptive breakpoint calculations, widget metadata truncation, and plugin CSS merging under repeated calls.

## Rules for CI Reliability

- Use generous CI runner budgets (e.g., fail only on true regressions like >5–10x slowdown) so shared Ubuntu runners don't flake while genuine O(n²) or ReDoS bugs still fail loudly.
- Always clean up `tempfile::TempDir` / temp files inside tests.
- Never rely on live internet, Spotify credentials, or real audio hardware in CI stress tests.
