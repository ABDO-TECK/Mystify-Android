# Mystify Android — Project Constitution (الدستور الدائم للمشروع)

> **Status:** Active & Mandatory (Enforced via `.agents/rules/project-constitution.md`, `AGENTS.md`, and `GEMINI.md`)
> **Repository:** `https://github.com/ABDO-TECK/Mystify-Android`
> **Active Channel:** **Beta (`v0.9.x-beta.x`)** — **LOCKED**

---

## 0. Channel Lock Rule (قفل القناة الصارم)

1. The project is currently in the **Beta channel** (`v0.9.0-beta.1` → `v0.9.x-beta.x`).
2. **Promoting to Stable (`v1.0.0`) or removing the `-beta.*` pre-release tag is STRICTLY FORBIDDEN** until the project owner explicitly commands it.
3. GitHub Releases in Beta MUST be published with `--prerelease`.
4. The in-app Binary Delta updater MUST stay locked to Beta pre-releases while on the Beta channel.

---

## 1. Issue-First Workflow (سير عمل فتح الـ Issue أولاً)

Before implementing **any** new feature, bug fix, security hardening, performance improvement, or CI change:

1. Open a detailed **GitHub Issue** via:
   `gh issue create -R ABDO-TECK/Mystify-Android --title "..." --body "..."`
2. Every Issue MUST include:
   - **Context & Scope** (problem statement or feature goal)
   - **Execution Steps** (concrete implementation plan across Rust / JNI / Android / CI)
   - **Acceptance Criteria** (measurable checkboxes)
   - **Stress & Performance Test Plan** (concurrency, memory, latency, throughput tests)
   - **Security Checklist** (OWASP MASVS, `cargo-audit`/`cargo-deny`, secrets, JNI, manifest, HTTPS, crypto)
3. Reference the Issue number in commits (e.g. `feat(updater): ... (#2)`).
4. Close the Issue **only after** CI and/or Release verification is 100% green, posting verified GitHub Actions run IDs and release URLs as evidence.

---

## 2. Permanent Performance & Stress Testing in CI (اختبارات الأداء والضغط الدائمة)

Every change, fix, or feature MUST pass permanent automated performance & stress tests on **GitHub Actions** (since local machines may lack `rustc`, `cargo`, `java`, or `gradle`):

1. **Rust Stress & Concurrency Suite** (`cargo test --workspace -- --nocapture` and dedicated `stress_tests` targets):
   - High-concurrency contention across shared caches (`page_cache`, track index, auth snapshot).
   - DSP / 12-band EQ / FFT visualizer / pitch pipeline throughput & latency budgets under burst load.
   - Binary Delta (`MYDT` / `bidiff` / `bipatch` / gzip) multi-megabyte round-trip, memory-bound, malformed, zip-bomb, and concurrent patch stress tests.
   - Serialization/deserialization stress tests across JNI JSON payloads.
2. **Android / JVM Stress & Benchmark Suite** (`gradle --no-daemon testDebugUnitTest`):
   - Concurrent updater URL validation, semver ordering, manifest parsing, and delta savings calculations.
   - CSS theme engine parser stress tests (large/malformed stylesheets, adversarial inputs, latency budget).
   - Adaptive layout breakpoint logic, crash log secret redaction stress tests, and plugin merging tests.
3. **Failure Policy & Zero-Regression Compatibility Rule:**
   - Any panic, deadlock, OOM, unbounded allocation, or latency regression blocks merging/releasing until fixed.
   - Every fix, visual polish, or new feature MUST pass full Rust workspace + Binary Delta + Stress + Android/JVM Unit & Zero-Regression suites + Lint/Security gates proving **zero existing functionality across Phases 1–9 breaks**.
   - Every bug fix MUST add a dedicated regression test covering the failure mode.

---

## 3. Permanent Security & Vulnerability Gates in CI (بوابات الأمان وفحص الثغرات الدائمة)

Every change, fix, or feature MUST pass permanent automated security gates on **GitHub Actions**:

1. **Rust Supply-Chain Security:**
   - `cargo audit` (RustSec advisory database scan on `Cargo.lock`).
   - `cargo deny check advisories bans sources` (configured via `rust/deny.toml` — enforces allowed registries, flags vulnerabilities, yanked crates, and disallowed sources).
2. **Secret & Token Leak Prevention:**
   - Automated secret scanning (Gitleaks or hardened regex scanner across repo files, excluding vendor binary signatures/test vectors where documented).
   - Zero hardcoded tokens, private keys, or credentials in code, tests, logs, or manifests.
3. **Android & Platform Security:**
   - `gradle --no-daemon lintDebug` with security-critical checks enforced (`ExportedReceiver`, `ExportedService`, `SetJavaScriptEnabled`, `UnsafeIntentLaunch`, `TrustAllX509TrustManager`, `AllowBackup`, `NetworkSecurityConfig`, etc.).
   - `AndroidManifest.xml` hardening: `usesCleartextTraffic="false"`, explicit `network_security_config.xml`, hardened `data_extraction_rules.xml` & `backup_rules.xml`, minimal `exported` surface, strict `FileProvider` paths.
4. **JNI Boundary Safety:**
   - Every new/updated `extern "system"` JNI function MUST prevent Rust panics from unwinding across the FFI boundary (`std::panic::catch_unwind`).
   - Validate all incoming JNI strings/byte arrays, lengths, and paths before acting.
5. **Updater Security Contract:**
   - `https://` ONLY; strict GitHub official host allowlist (`api.github.com`, `github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com`) validated on every request and HTTP redirect.
   - Strict size caps for manifest, patch, uncompressed stream (anti-zip-bomb), and target APK.
   - Triple integrity verification: `baseSha256` (installed APK) → `patchSha256` (downloaded delta) → `targetSha256` (reconstructed APK, byte-for-byte).
   - Canonical path checks (no `../`, no absolute path escapes), temp file cleanup on success/failure/cancel, `REQUEST_INSTALL_PACKAGES` runtime check, and scoped `FileProvider`.
6. **Zero-Tolerance Policy:** Any discovered vulnerability or security weakness MUST be fixed and hardened with the strongest practical solution **before shipping**.

---

## 4. Official Documentation & Craftsmanship Standards

1. Write Kotlin, Jetpack Compose, AndroidX, and Rust code against **current official documentation** (using Context7 MCP / upstream official docs when verifying APIs).
2. Maintain Mystify's visual identity (`docs/DESIGN_SYSTEM.md`): Liquid Glass (`AGSL RuntimeShader` on API 33+, graceful fallbacks on API 26–32), Mystify Flat, 15 presets, 12 gallery themes, and Spring Physics.
3. Encode files in **clean UTF-8 without BOM**.
4. Preserve `LICENSE` and `NOTICE.md` (including upstream attributions for `Angelydapeely56/Mystify` and third-party crates).
5. Use Windows PowerShell 5.1 syntax locally (no `&&`, `||`, or bash utilities in local commands).

---

## 5. Synchronization, Dual-Artifact Release & Evidence Closure

1. **All builds, tests, stress suites, security audits, and releases run on GitHub Actions** when local toolchains are absent.
2. **Dual-Artifact Release Rule (Mandatory for Every Release):** Every published release MUST automatically build, verify, and upload **BOTH**:
   - Verified **Binary Delta patch(es)** (`.delta`) against the previous release APK (with byte-for-byte `mystify-delta patch` round-trip verification inside CI) whenever a compatible prior release exists, **AND**
   - Complete **Full APK** assets (`*-release-unsigned.apk` and `*-debug.apk`), plus `update-manifest.json` and `SHA256SUMS.txt`.
3. **100% Green CI & Release:** Never claim completion on a red or skipped gate.
4. **Update `docs/PROGRESS.md`** with exact run IDs, release URLs, artifact names/sizes, and delta metrics.
5. **Keep `HEAD == origin/main`** with a clean working tree after every completed phase/milestone.
6. **Communicate final summaries in Arabic** with clickable `file://` links for referenced local files.
