# Third-Party Notices & Attributions

Mystify Android is an independent Android port based on the architecture, visual
identity, and Rust backend design of the upstream Mystify desktop client.
These attribution lines must remain intact.

## Upstream Project
- **Mystify (Desktop Client)** — https://github.com/Angelydapeely56/Mystify
  - License: MIT License
  - Source of visual identity tokens, theme presets, gallery CSS themes, logo,
    bundled `Spotify Mix UI` font assets, and planned Rust core crates
    (`mystify-proto`, `mystify-core`, `mystify-audio`, `mystify-player`).

## UI Framework Inspiration
- **rust-glass** (vendored in upstream Mystify as `vendor/rust-glass`)
  - License: MIT OR Apache-2.0
  - Source of Liquid Glass optical material parameters (`REGULAR`, `CLEAR`,
    `THICK`, `LENS`, `BLOB`), continuous corner curvature math, and SwiftUI-style
    spring physics tuning (`SNAP`, `SMOOTH`, `PRESS`, `BOUNCY`).

## Planned Upstream Components (Subsequent Phases)
The following components from upstream Mystify will carry their respective
notices when ported in Phases 2–8:

- **PlayPlay clean-room resources** (`crates/mystify-core/src/playplay/data/NOTICE.md`)
  - Derived from SpotiRip-Lossless — **CC BY-NC-SA 4.0 (non-commercial)**.
- **Lyrics reading dictionaries** (`crates/mystify-core/src/readings/data/NOTICE.md`)
  - IPADIC (Japanese morphological dictionary) & Chinese Pinyin data.
- **Google Cast sign-in** (`crates/mystify-core/src/cast/NOTICE.md`)
  - License: MIT — adapted from Spotifast.
- **symphonia-codec-vorbis** (modified Vorbis decoder without peak clamping)
  - License: MPL-2.0 — Project Symphonia Developers.

## Disclaimer
Mystify Android is an unofficial, independent project and is not affiliated with,
endorsed by, or sponsored by Spotify AB. Spotify and its trademarks belong to
their respective owners.
