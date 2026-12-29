---
trigger: always_on
description: Mandatory Project Constitution enforcing Issue-First workflow, permanent Stress/Performance & Security CI gates, Beta Channel Lock, and GitHub Actions verification for Mystify Android.
---

# Mystify Android — Mandatory Constitution Rule (`always_on`)

Read and obey [docs/CONSTITUTION.md](../../docs/CONSTITUTION.md) on **every** task in this repository.

## Non-Negotiable Rules

1. **Beta Channel Lock:** Current channel is **Beta (`v0.9.x-beta.x`)**. NEVER bump to `1.0.0` or publish a non-prerelease Stable release unless the user explicitly orders it.
2. **Issue-First Workflow:** Before writing code for ANY fix, feature, security hardening, or CI update, open a detailed GitHub Issue via `gh issue create -R ABDO-TECK/Mystify-Android` covering:
   - Execution steps
   - Acceptance criteria
   - Stress & performance test plan
   - Security checklist
   Reference `#<issue>` in commits and close the issue only after green CI/Release evidence is posted.
3. **Permanent Stress, Performance & Zero-Regression CI Gates:** Every change must pass automated concurrency, cache/JNI/DSP/Delta Patcher stress tests, Android/JVM latency/parsing benchmarks, and zero-regression checks proving existing Phases 1–9 features never break on GitHub Actions (`.github/workflows/ci.yml`). Add a regression test for every bug fix.
4. **Permanent Security & Vulnerability CI Gates:** Every change must pass `cargo-audit`, `cargo-deny` (`rust/deny.toml`), secret-leak scanning, Android Lint Security, JNI panic-safety (`catch_unwind`), `AndroidManifest.xml`, HTTPS, and updater hardening checks. **Fix every discovered vulnerability before shipping.**
5. **Dual-Artifact Release Rule:** Every release MUST publish **BOTH** verified Binary Delta patch(es) (`.delta` vs the prior release APK, byte-for-byte verified in CI) **AND** complete Full APKs (`release-unsigned` + `debug`) along with `update-manifest.json` and `SHA256SUMS.txt`.
6. **Environment & Hygiene:**
   - Windows PowerShell 5.1 locally (no `&&`, `||`, or POSIX commands).
   - No local `rustc`/`cargo`/`java`/`gradle` assumed — run builds, tests, audits, and releases on GitHub Actions.
   - Save files as UTF-8 **without BOM**.
   - Preserve `LICENSE` and `NOTICE.md`.
   - Keep `HEAD == origin/main` (clean working tree) and update `docs/PROGRESS.md` after every milestone.
   - Prefer official up-to-date docs (Context7 MCP) and activate relevant skills in `.agents/skills/` before specialized work.
   - Write final user-facing reports in Arabic with clickable `file://` links.
