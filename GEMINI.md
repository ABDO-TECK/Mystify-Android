# Mystify Android — Gemini Workspace Instructions (`GEMINI.md`)

This repository enforces the permanent **Project Constitution**:

- Full Constitution: [docs/CONSTITUTION.md](docs/CONSTITUTION.md)
- Always-on Rule: [.agents/rules/project-constitution.md](.agents/rules/project-constitution.md)
- Design System: [docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md)
- Progress Tracker: [docs/PROGRESS.md](docs/PROGRESS.md)

## Mandatory Checklist on Every Task
1. **Channel Lock:** Remain on **Beta (`v0.9.x-beta.x`)** pre-release channel; never switch to Stable (`v1.0.0`) without explicit user command.
2. **Issue-First:** Open a structured GitHub Issue (`gh issue create -R ABDO-TECK/Mystify-Android`) with execution steps, acceptance criteria, stress/perf plan, and security checklist **before** implementing any feature or fix.
3. **Stress, Perf, Zero-Regression & Security CI:** Verify 100% green GitHub Actions CI covering unit tests, stress/concurrency/latency/memory tests, zero-regression checks, `cargo-audit`, `cargo-deny`, secret scanning, Android Lint Security, and JNI/manifest/updater hardening. Fix vulnerabilities before shipping and add regression tests for every bug fix.
4. **Dual-Artifact Releases:** Every release MUST publish **both** verified Binary Delta `.delta` patch(es) against the prior release **and** full APKs (`debug` + `release-unsigned`) with `update-manifest.json` and `SHA256SUMS.txt`.
5. **Docs & Skills:** Consult official docs (Context7 MCP) and relevant skills under `.agents/skills/`.
6. **Sync & Reporting:** No UTF-8 BOM, preserve `LICENSE` and `NOTICE.md`, Windows PowerShell 5.1 syntax locally, keep `HEAD == origin/main`, update `docs/PROGRESS.md`, and respond in Arabic with clickable `file://` links.
