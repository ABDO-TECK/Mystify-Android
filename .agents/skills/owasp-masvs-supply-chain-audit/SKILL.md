---
name: owasp-masvs-supply-chain-audit
description: >-
  Use this skill when auditing security or fixing vulnerabilities across Mystify
  Android: OWASP Mobile Top 10 / MASVS compliance, Rust cargo-audit & cargo-deny
  supply-chain checks, JNI FFI boundary safety, AndroidManifest/FileProvider/Intent
  hardening, secret-leak scanning, HTTPS/TLS validation, and Binary Delta updater
  security.
---

# OWASP MASVS + Rust Supply-Chain + JNI Security Audit

Every change in Mystify Android must pass automated security gates and eliminate discovered vulnerabilities before shipping.

## Audit Checklist

### 1. Rust Supply-Chain (`cargo-audit` & `cargo-deny`)
- Run `cargo audit` against `rust/Cargo.lock` to detect known CVEs, soundness advisories, and yanked crates.
- Run `cargo deny check advisories bans sources` using `rust/deny.toml`.
- Keep cryptographic/TLS crates current (`rustls`, `rustls-webpki`, `ring`, `reqwest`).
- Document any temporary ignored advisory with explicit rationale, scope, and expiry review date inside `rust/deny.toml` (only if truly unreachable and upstream fix does not exist yet).

### 2. Secret & Credential Hygiene (MASVS-STORAGE)
- Scan working tree for API keys, GitHub tokens (`ghp_`, `github_pat_`), private keys, passwords, or Spotify bearer tokens.
- Verify sensitive session/proxy files are encrypted via hardware-backed `AndroidKeyStore` (`AES-256-GCM`).
- Verify `CrashReporter` redacts tokens (`Bearer`, `access_token`, `refresh_token`, `Authorization`, cookies) before writing to disk.
- Exclude `files/` session storage and Keystore-wrapped prefs from Android backups (`data_extraction_rules.xml`, `backup_rules.xml`).

### 3. Network & Transport Security (MASVS-NETWORK)
- Enforce HTTPS via `network_security_config.xml` (`cleartextTrafficPermitted="false"` globally; never disable TLS verification or add trust-all `TrustManager`).
- In `AppUpdater`:
  - Accept ONLY `https://` URLs with strict host allowlist (`api.github.com`, `github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com`).
  - Disable automatic cross-host redirects (`instanceFollowRedirects = false`) and re-validate every redirect target URL against the same HTTPS + host allowlist (capped redirect hops, e.g. <= 5).
  - Never send GitHub/Spotify auth tokens to untrusted or third-party hosts.

### 4. Platform, Manifest & FileProvider (MASVS-PLATFORM)
- Audit every `exported="true"` Activity, Service, BroadcastReceiver, and ContentProvider.
- `FileProvider` MUST be `exported="false"` with `grantUriPermissions="true"` and strictly scoped `file_paths.xml` directories (`exports/`, `updates/`).
- Media/Widget/Tile components (`MediaBrowserServiceCompat`, `AppWidgetProvider`, `TileService`) must validate incoming intent actions, handle null extras safely, and never expose private session data in `onGetRoot` / `onLoadChildren`.
- Use `PendingIntent.FLAG_IMMUTABLE` everywhere and `Context.RECEIVER_NOT_EXPORTED` on runtime receivers (API 33+).
- Verify `REQUEST_INSTALL_PACKAGES` usage is gated by `packageManager.canRequestPackageInstalls()` and directs the user explicitly to system settings only when installing a user-approved update.

### 5. JNI & Native Boundary Safety (MASVS-CODE)
- Wrap every `extern "system"` JNI function in `std::panic::catch_unwind` (never unwind Rust panics across FFI!).
- Validate incoming `JString`, `JByteArray`, numeric ranges, and file paths before calling Rust internals.
- Guard against path traversal (`..`, absolute paths, symlinks escaping `cacheDir/updates`).
- Avoid `unwrap()` / `expect()` on untrusted input in JNI code.

### 6. Binary Delta Updater Integrity
- Enforce hard caps on manifest JSON size, delta patch size, gzip decompressed stream (anti-zip-bomb), and target APK size.
- Verify `baseSha256` against `applicationInfo.sourceDir`, `patchSha256` against downloaded delta bytes, and `targetSha256` byte-for-byte against the reconstructed APK.
- Delete partial, delta, and staged files on cancel, error, or post-install cleanup.
- Run `gradle --no-daemon lintDebug` and resolve all security/fatal findings.
