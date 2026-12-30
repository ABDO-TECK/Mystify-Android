# Mystify Android — Progress Tracker

## الحالة الحالية
- **المرحلة المكتملة:** المرحلة 9.1 (`v0.9.1-beta.1` — Liquid Glass الأصلي، حركة الكلمات، قائمة Liked Songs الكاملة، وميزات Mystify v0.9.9) ✅
- **القناة النشطة:** **Beta (`v0.9.x-beta.x`)** — **مقفولة** (يُمنع الانتقال إلى `v1.0.0` Stable دون أمر صريح).
- **المستودع العام:** https://github.com/ABDO-TECK/Mystify-Android
- **إصدار المرحلة 9.1:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.1-beta.1 (`Pre-release`)
- **حالة CI:** ✅ أخضر 100% (`Rust Core & Stress Tests` 2m54s + `Security & Policy Gates` 27s + `Android NDK + Compose Build, Lint & Stress Test` 4m38s — Run `52639358933`)
- **حالة Release:** ✅ منشور (Run `52640714855`، 12m57s):
  - `Mystify-Android-0.9.1-beta.1-debug.apk` (`84.67 MiB`)
  - `Mystify-Android-0.9.1-beta.1-release-unsigned.apk` (`78.36 MiB`)
  - `Mystify-Android-0.9.0-beta.1-to-0.9.1-beta.1-debug.delta` (`3.11 MiB` — **توفير 96.3%!**)
  - `Mystify-Android-0.9.0-beta.1-to-0.9.1-beta.1-release-unsigned.delta` (`13.08 MiB` — **توفير 83.3%!**)
  - `update-manifest.json` (`2,335 B`), `SHA256SUMS.txt` (`565 B`)
- **حالة التزامن المحلي / GitHub:** متزامن بالكامل مع الفرع `main`

---

## المرحلة 9.1 — `v0.9.1-beta.1` (Liquid Glass المطابق لـ `rust-glass`، حركة الكلمات، قائمة Liked Songs، وميزات Mystify `v0.9.9`)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions (Issues `#5`, `#6`, `#7`, `#8`)
- **ما تم تنفيذه:**
  - **تحديث الدستور وبوابات الإصدار (`#5`):** إضافة قاعدتي **Dual-Artifact Release** (رفع `.delta` المحقّق ضد الإصدار السابق + ملفات APK الكاملة في كل إصدار) و**Zero-Regression** إلى `docs/CONSTITUTION.md` و`.agents/rules/project-constitution.md` و`AGENTS.md` و`GEMINI.md` و`.github/workflows/release.yml`.
  - **هوية Liquid Glass الأصلية وحركة التنقل والكلمات (`#6`):**
    - إعادة بناء `LiquidGlassShader.kt` و`LiquidGlass.kt` وفق `vendor/rust-glass` (`GlassMaterialPreset`: `REGULAR`/`CLEAR`/`THICK`/`LENS`/`BLOB`، `SquircleShape` مستمر بأسّ `2.83/2.18`، انكسار/تشتت لوني/إضاءة حواف أحادي التمريرة، و`liquidPressFeedback`).
    - تحديث `NavigationChrome.kt` بحبوب تنقل منزلقة `BLOB` بنوابض `MystifySprings.smooth()` وتحديث `MiniPlayerBar.kt` وانتقالات `AnimatedContent` في `MainActivity.kt` مع احترام `isPowerSaveMode`.
    - إعادة بناء `LyricsPanel.kt` وفق `verse.rs`/`sung.rs` (ساعة `steadyLyricClock`، تدرج كاريوكي كلمة بكلمة، نقاط الانتظار الموسيقي، تدرج حواف `DstIn`، بحث بالكلمات، نسخ، وضبط التوقيت لكل أغنية).
  - **قائمة 3 نقاط الكاملة لـ Liked Songs وPlaylists + التحميل الحي والإلغاء (`#7`):**
    - `PlaylistTools.kt` و`CollectionActionSheet.kt` وترقية `PlaylistDetailScreen` (بحث داخلي، فرز متعدد، إحصائيات، تحديد متعدد للإضافة للطابور، نسخ/مشاركة الرابط، وإزالة/مزامنة التحميل).
    - إصلاح إلغاء التحميل في `OfflineDownloadWorker.kt` وإضافة `observeDownloadProgress()` + شريط التقدم وزر **Cancel** في شاشات القائمة والتنزيلات، مع مزامنة تفاضلية (`missing_download_uris` / `snapshot_differs`) في `downloads.rs`.
  - **نقل ميزات Mystify `v0.9.9` (`#8`):**
    - نقل محرك `WSOLA PitchShifter` في `eq.rs` + نافذة `PitchKeyPopup.kt` (بيانو 12 مفتاحاً مع Camelot وMajor/Minor ونطاق الأغنية/الكل) في `StageScreen.kt`.
    - نقل عميل **Spotify Jam** الأصلي (`jam.rs` + `jam_bridge.rs` المحروس بـ `catch_unwind` + `JamLinkParser` + بطاقة Jam في `CastConnectScreen` وكشف الروابط في `SearchScreen`).
    - ترقية **Local Music** (`local_files.rs` لمنع التكرار وتصحيح المسارات + 4 تبويبات `Overview`/`Songs`/`Albums`/`Artists` في `LocalFilesScreen`).
    - ترقية **Listening Stats** (`computeWeeklyRecap` بالتنقل الأسبوعي والنسب المئوية وشارات تغيّر الترتيب والملخصات).
    - إضافة زر **Grid/List** وفلتر **`Downloaded`** وشارات الحفظ في `LibraryScreen.kt` (محفوظة في `SharedPreferences`).
    - إضافة 68 نصاً مترجماً بالكامل (`EN` + `AR`) واختبار `Phase9_1ZeroRegressionTest.kt`.
- **أين توقفنا:** أُطلق إصدار **`v0.9.1-beta.1`** كـ Pre-release مزدوج (APKs كاملة + باتشات Binary Delta حقيقية ومحقّقة ضد `v0.9.0-beta.1`).
- **الخطوة القادمة:** مواصلة اختبارات الأجهزة الحقيقية على قناة **Beta (`v0.9.x-beta.x`)** دون الانتقال إلى Stable (`v1.0.0`) حتى يأمر المستخدم صراحةً.

---

## المرحلة 9 — `v0.9.0-beta.1` (الدستور، 41 مهارة، بوابات الضغط والأمان، Binary Delta، AGSL، Widget، QS Tile، Adaptive Tablet، وAndroid Auto)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions (Issues `#1`, `#2`, `#3`, `#4`)
- **CI:** Run `52628311247` ✅ | **Release:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.0-beta.1 (Run `52629678656` ✅ — توفير Delta `97.1%` debug / `83.9%` release-unsigned)
- **ما تم تنفيذه:**
  - **المهارات (41 مهارة صالحة بدون BOM في `.agents/skills/`):** سحب جميع الـ 21 مهارة من `Angelydapeely56/Mystify/.claude/skills/` + إضافة مهارات مختارة من `android/skills` (9) و`skydoves/compose-performance-skills` (2) و`po4yka/rust-skills` (5) + 4 مهارات متخصصة مخصّصة (`jetpack-compose-agsl-liquid-glass`, `official-docs-context7-workflow`, `stress-load-benchmark-ci`, `owasp-masvs-supply-chain-audit`).
  - **دستور المشروع الدائم:** إنشاء `docs/CONSTITUTION.md` و`.agents/rules/project-constitution.md` (`always_on`) و`AGENTS.md` و`GEMINI.md` مع فرض سير عمل **Issue-First** وبوابات الضغط والأمان الدائمة وقفل قناة **Beta**.
  - **بوابات الأمان والضغط الدائمة في CI/Release:** إضافة `rust/deny.toml` و`cargo-audit` و`cargo-deny` وفحص الأسرار وUTF-8 BOM وقفل القناة و`catch_unwind` و`Android Lint` (`lintDebug`)، مع اختبارات ضغط وتزامن دائمة في Rust (`stress_tests.rs`, `mystify-delta`) وJVM (`Phase9StressAndUpdaterTest.kt`).
    - `stress_dsp_eq_curve_and_fft`: 2,400 دورة / 6 خيوط في `34 ms`
    - `stress_jni_json_serialization`: 2,000 دورة في `138 ms`
    - `MYDT stress diff` (4 MiB): باتش `4,220 B` (**99.9% توفير**) في `1,103 ms`، و4 عمليات `patch` متزامنة في `217 ms`
  - **نظام التحديثات Binary Delta (`MYDT` v1):**
    - بناء `rust/crates/mystify-delta` النقي 100% (`bipatch` + `flate2`/`zlib-rs` + `ring` SHA-256، مع `bidiff` اختياري للـ CLI فقط) و`delta_updater.rs` المحروس بـ `catch_unwind` ومنع Path Traversal ومكافحة zip-bomb.
    - تحديث `release.yml` لتوليد باتشات `.delta` حقيقية مقابل الإصدار السابق مع فحص إعادة بناء بايت-ببايت في CI + `update-manifest.json` + `SHA256SUMS.txt`.
    - بناء `AppUpdater.kt` (قفل Beta، HTTPS-only + GitHub host allowlist، إعادة فحص redirects، تحقق ثلاثي SHA-256، fallback كامل آمن، `REQUEST_INSTALL_PACKAGES` + `FileProvider`) وواجهة `LiquidGlassUpdateSheet` في `UpdateSheet.kt`.
  - **تحسينات المرحلة 9 الأصلية لـ Android:**
    - `LiquidGlassShader.kt` (AGSL `RuntimeShader` على Android 13 / API 33+ مع fallbacks لـ API 26–32).
    - تحسينات البطارية والذاكرة (`drawWithCache`، احترام `PowerManager.isPowerSaveMode`، polling متكيّف مع `repeatOnLifecycle(STARTED)`، و`onTrimMemory(TRIM_MEMORY_UI_HIDDEN)` وتقليل Coil heap cache إلى 20%).
    - Home Screen Widget (`MystifyPlayerWidgetProvider.kt`) وQuick Settings Tile (`MystifyQuickTileService.kt`).
    - تخطيط متجاوب للتابلت والشاشات القابلة للطي (`AdaptiveLayout.kt`: `NavigationRail` عند `>= 600dp` ولوح تشغيل جانبي عند `>= 840dp`).
    - جاهزية **Android Auto** (`MediaBrowserServiceCompat` مع `onGetRoot`/`onLoadChildren`/`onPlayFromSearch` و`MEDIA_PLAY_FROM_SEARCH` و`automotive_app_desc.xml`).
    - تحصين `AndroidManifest.xml` (`usesCleartextTraffic="false"`, `network_security_config.xml`, `backup_rules.xml`, `data_extraction_rules.xml`, وتوسيع `file_paths.xml` لـ `updates/`).
- **أين توقفنا:** أُطلق أول إصدار **Beta** (`v0.9.0-beta.1`) مع باتشات **Binary Delta** حقيقية ومحقّقة ضد `v0.8.0-alpha.1`، وكل بوابات الأمان والضغط خضراء 100%.
- **الخطوة القادمة:** مواصلة اختبارات ودورات صقل **Beta (`v0.9.1-beta.x`)** حسب ملاحظات الأجهزة الحقيقية مع الإبقاء على قفل قناة Beta حتى يأمر المستخدم بالانتقال إلى Stable (`v1.0.0`).

---

## المرحلة 8 — `v0.8.0-alpha.1` (Spotify Connect، Google Cast / UPnP / Sonos، 12 Gallery Themes ومحرر CSS، الإضافات، الإعدادات المبوبة، 12 لغة، وتقارير الأعطال)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions (اكتملت جميع مراحل Alpha الثماني!)
- **CI:** Run `52619268577` ✅
- **Release:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.8.0-alpha.1 (Run `52619275788` ✅)

---

## المرحلة 7 — `v0.7.0-alpha.1`
- **CI:** Run `52614328592` ✅ | **Release:** Run `52614336289` ✅

## المرحلة 6 — `v0.6.0-alpha.1`
- **CI:** Run `52611226973` ✅ | **Release:** Run `52611234830` ✅

## المرحلة 5 — `v0.5.0-alpha.1`
- **CI:** Run `52606668361` ✅ | **Release:** Run `52606677873` ✅

## المرحلة 4 — `v0.4.0-alpha.1`
- **CI:** Run `52602523327` ✅ | **Release:** Run `52602535515` ✅

## المرحلة 3 — `v0.3.0-alpha.1`
- **CI:** Run `52598920815` ✅ | **Release:** Run `52598944371` ✅

## المرحلة 2 — `v0.2.0-alpha.1`
- **CI:** Run `52593003689` ✅ | **Release:** Run `52593022460` ✅

## المرحلة 1 — `v0.1.0-alpha.1`
- **CI:** Run `52587282227` ✅ | **Release:** Run `52587303478` ✅
