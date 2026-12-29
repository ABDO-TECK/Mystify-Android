---
name: official-docs-context7-workflow
description: >-
  Use this skill whenever writing or modifying Kotlin, Jetpack Compose, AndroidX,
  Media3/MediaCompat, WorkManager, Glance, AGSL, or Rust crate code to verify
  signatures, deprecations, and best practices against the latest official
  documentation via Context7 MCP before editing files.
---

# Official Documentation First (Context7 MCP Workflow)

Prevent deprecated APIs, hallucinated signatures, and outdated patterns across **Kotlin / Jetpack Compose / AndroidX / Rust**.

## Steps

1. **Identify exact library & version** in the repository before coding:
   - Android: check `android/build.gradle.kts` and `android/app/build.gradle.kts` (`compileSdk`, `compose-bom`, `kotlin`, `core-ktx`, `activity-compose`, `media`, `work-runtime-ktx`, `coil`).
   - Rust: check `rust/Cargo.toml` and crate `Cargo.toml` files (`jni`, `tokio`, `reqwest`, `rustls`, `flate2`, `ring`, `bidiff`/`bipatch`).
2. **Resolve documentation via Context7 MCP** (when available):
   - Call `resolve-library-id` for the target framework/crate.
   - Call `query-docs` with the exact API name, version constraints, and security/performance requirements.
   - Cross-check with official `developer.android.com` or `docs.rs` when Context7 lacks a niche crate version.
3. **Verify API-level compatibility & deprecations:**
   - Guard API 33+/31+/29+/26+ calls explicitly with `Build.VERSION.SDK_INT` checks matching `minSdk = 26` and `compileSdk = 35`.
   - Use modern AndroidX equivalents (e.g., `ServiceCompat.startForeground` with explicit `FOREGROUND_SERVICE_TYPE_*`, `RECEIVER_NOT_EXPORTED`, `PendingIntent.FLAG_IMMUTABLE`, `BackHandler`).
   - In Rust, prefer safe std/crate APIs, check MSRV compatibility, avoid unnecessary `unsafe`, and verify feature flags keep `cargo-ndk` free of brittle C dependencies.
4. **Confirm on CI:**
   - When local toolchains are absent, verify compilation and deprecation warnings via GitHub Actions logs.
