# Mystify Android

<div align="center">

<img src="android/app/src/main/res/drawable/mystify_logo.png" width="96" alt="Mystify Android logo">

**تحويل أصلي ومستقل لتطبيق [Mystify](https://github.com/Angelydapeely56/Mystify) إلى Android — نواة Rust عبر JNI + واجهة Jetpack Compose بهوية Liquid Glass.**

An independent native Android port of **Mystify** (Spotify client), combining a shared **Rust core** compiled via `cargo-ndk`/JNI with a **Kotlin + Jetpack Compose** interface faithful to Mystify's Liquid Glass and Mystify Flat visual identities.

[![Channel](https://img.shields.io/badge/channel-beta-3ddc84?style=flat-square)](#release-lifecycle)
[![Version](https://img.shields.io/badge/version-v0.9.1--beta.1-9670ff?style=flat-square)](#release-lifecycle)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-3ddc84?style=flat-square)](#architecture)
[![Rust Core](https://img.shields.io/badge/core-Rust%20%2B%20JNI-dea584?style=flat-square)](#architecture)
[![License: MIT](https://img.shields.io/badge/license-MIT-48c6a9?style=flat-square)](LICENSE)

</div>

---

## Architecture

```text
Mystify_app/
├── android/                  # Native Kotlin + Jetpack Compose app (API 26–35)
│   └── app/src/main/
│       ├── java/com/mystify/android/
│       │   ├── core/         # MystifyNative JNI, Keystore, AppUpdater (Binary Delta), Catalog/Lyrics/Audio/Cast/Plugins
│       │   ├── playback/     # MediaBrowserService (Android Auto), Widget, QS Tile, WorkManager Downloads
│       │   ├── ui/theme/     # Extracted Colors, 15 Presets, 12 Gallery Themes, CSS Engine, Springs
│       │   ├── ui/components/# AGSL LiquidGlass, UpdateSheet, AdaptiveLayout, LyricsPanel, Canvas, Spectrum
│       │   ├── ui/screens/   # Home, Search, Library, Details, DJ, Social, Stats, Cast, Themes, Plugins, Settings
│       │   ├── MystifyApplication.kt # Coil 100 MiB disk cache & CrashReporter
│       │   └── MainActivity.kt
│       └── res/              # Bundled Spotify Mix UI fonts, logo, 12 languages (incl. AR RTL)
├── rust/                     # Shared Rust workspace compiled with cargo-ndk
│   ├── crates/
│   │   ├── mystify-proto/    # Spotify Desktop/Web endpoints & persisted GraphQL hashes
│   │   ├── mystify-audio/    # Codecs, DSP, EQ, loudness, mix, spectrum & Android AAudio
│   │   ├── mystify-core/     # Auth, SpClient, PlayPlay v5, Lyrics, Cast/UPnP, Android crypto
│   │   ├── mystify-player/   # Queue, shuffle modes, repeat, autoplay, A-B repeat, preload
│   │   ├── mystify-delta/    # Pure-Rust MYDT v1 Binary Delta (bipatch/bidiff + gzip + SHA-256)
│   │   └── mystify-android/  # cdylib JNI + delta updater + caches + DSP/EQ/FFT + Connect/Cast/UPnP
│   ├── deny.toml             # cargo-deny supply-chain & source policy
│   └── vendor/
│       └── symphonia-codec-vorbis/ # Patched Vorbis decoder without peak clamping
├── .agents/
│   ├── rules/                # Always-on Project Constitution enforcement
│   └── skills/               # 41 curated skills (21 upstream Mystify + Android/Compose/Rust/Security/Stress)
├── docs/
│   ├── CONSTITUTION.md       # Permanent Issue-First, Stress/Perf & Security Constitution
│   ├── DESIGN_SYSTEM.md      # Complete extracted visual identity reference
│   ├── ROADMAP.md            # 10-phase migration plan (Alpha → Beta → Stable)
│   └── PROGRESS.md           # Current phase tracker & sync status
└── .github/workflows/
    ├── ci.yml                # Rust + stress + cargo-audit/cargo-deny + secrets + NDK + Lint + Compose
    └── release.yml           # Automated APK + real Binary Delta (.delta) + update-manifest.json pipeline
```

## Documentation
- **[Visual Identity & Design System (`docs/DESIGN_SYSTEM.md`)](docs/DESIGN_SYSTEM.md)**
- **[10-Phase Roadmap (`docs/ROADMAP.md`)](docs/ROADMAP.md)**
- **[Live Progress Tracker (`docs/PROGRESS.md`)](docs/PROGRESS.md)**
- **[Third-Party Notices (`NOTICE.md`)](NOTICE.md)**

## Release Lifecycle
- **Alpha (`v0.1.0-alpha.1` → `v0.8.x-alpha.x`):** Incremental port of every Mystify module and feature to Android.
- **Beta (`v0.9.0-beta.1+`):** Real-device testing, AGSL Liquid Glass shader tuning, performance profiling, and Android-native additions.
- **Stable (`v1.0.0`):** Hardened, production-ready release.

All builds, unit tests, and release APKs are produced automatically on **GitHub Actions** and kept strictly synchronized with the local workspace.

## License
Released under the [MIT License](LICENSE). See [NOTICE.md](NOTICE.md) for upstream attributions. Mystify Android is an unofficial client and is not affiliated with Spotify AB.
