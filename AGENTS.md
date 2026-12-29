# Mystify Android — Agent Instructions (`AGENTS.md`)

All agents working in this repository **MUST** follow the permanent Project Constitution:

- Full Constitution: [docs/CONSTITUTION.md](docs/CONSTITUTION.md)
- Always-on Rule: [.agents/rules/project-constitution.md](.agents/rules/project-constitution.md)
- Visual Identity: [docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md)
- Roadmap & Progress: [docs/ROADMAP.md](docs/ROADMAP.md), [docs/PROGRESS.md](docs/PROGRESS.md)

## Quick Mandate Summary
1. **Channel Lock:** Stay on **Beta (`v0.9.x-beta.x`)** until the user explicitly commands Stable (`v1.0.0`).
2. **Issue-First:** Open a detailed GitHub Issue (`ABDO-TECK/Mystify-Android`) before implementing any feature, fix, or hardening change; close it only with green CI/Release evidence.
3. **Permanent CI Gates:** Keep and pass Rust & JVM stress/performance/zero-regression tests AND security gates (`cargo-audit`, `cargo-deny`, secret scan, Android Lint, JNI `catch_unwind`, HTTPS/manifest/updater hardening) on GitHub Actions. Fix any discovered vulnerability immediately before shipping, and add a regression test for every bug fix.
4. **Dual-Artifact Releases:** Every release MUST publish **both** verified Binary Delta `.delta` patch(es) against the prior release **and** complete Full APKs (`debug` + `release-unsigned`) with `update-manifest.json` and `SHA256SUMS.txt`.
5. **Skills Library:** Check `.agents/skills/` for the 21 imported Mystify design/review skills plus curated Android/Compose/Rust/Security/Stress/AGSL/Context7 skills.
6. **Hygiene:** UTF-8 without BOM, preserve `LICENSE` & `NOTICE.md`, PowerShell 5.1 syntax locally, keep `HEAD == origin/main`, and write final reports in Arabic with clickable `file://` links.
