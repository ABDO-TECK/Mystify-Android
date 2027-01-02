# Mystify Android — Progress Tracker

## الحالة الحالية
- **آخر إصدار منشور:** المرحلة 9.24 (`v0.9.14-beta.1` / `versionCode = 23`, `Pre-release`) — يجمع إصلاحات المرحلة 9.22 (إصلاح تجمّد وتكرار Home عند الضغط على الإشعار وتنظيف الشريط المصغّر القديم) والمرحلة 9.23 (مزامنة تحديثات **Mystify** الأصلية حتى `v0.10.7`، تمدّد صفحة الأغنية المتواصل من الشريط المصغّر، وقطرة الماء الحية في الشريط السفلي)، مع تطابق جميع الترجمات الـ 12 (**610/610 مفتاح**) ✅
- **القناة النشطة:** **Beta (`v0.9.x-beta.x`)** — **مقفولة** (يُمنع الانتقال إلى `v1.0.0` Stable دون أمر صريح).
- **المستودع العام:** https://github.com/ABDO-TECK/Mystify-Android
- **إصدار المرحلة 9.24 (`v0.9.14-beta.1`):** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.14-beta.1 (`Pre-release`)
- **حالة CI (أحدث التزام على `main`):** ✅ أخضر 100% (`Rust Core & Stress Tests` + `Security & Policy Gates` + `Android NDK + Compose Build, Lint & Stress Test` — Run `53245931652`، **168/168** اختبار Android/JVM + Rust + Security + Lint + APK، **610/610** مفتاح ترجمة)
- **حالة Release (آخر إصدار منشور `v0.9.14-beta.1`):** ✅ منشور (Run `53246927011` — 12m59s — `Pre-release`, Dual-Artifact الموقَّع بمفتاح Beta الدائم):
  - `Mystify-Android-0.9.14-beta.1-release.apk` (**موقَّعة رسمياً** — `80.85 MiB`)
  - `Mystify-Android-0.9.14-beta.1-debug.apk` (**موقَّعة رسمياً** — `87.42 MiB`)
  - `Mystify-Android-0.9.13-beta.1-to-0.9.14-beta.1-release.delta` (`12.35 MiB` — **توفير 84.7%!**)
  - `Mystify-Android-0.9.13-beta.1-to-0.9.14-beta.1-debug.delta` (`3.47 MiB` — **توفير 96.0%!**)
  - `update-manifest.json` (`2,638 B`), `SHA256SUMS.txt` (`553 B`)
- **حالة التزامن المحلي / GitHub:** متزامن بالكامل مع الفرع `main`

---

## المرحلة 9.24 — Released (`v0.9.14-beta.1` / `versionCode = 23`, Pre-release)
- **الحالة:** ✅ منشورة ومُتحقق منها (Issue `#52` مغلقة) — **تشمل المرحلتين 9.22 و9.23 بالكامل**
- **CI:** Run `53245931652` ✅ (`Rust Core & Stress Tests` 3m33s + `Security & Policy Gates` 22s + `Android NDK + Compose Build, Lint & Stress Test` 5m21s — **168/168** اختبار Android/JVM وضغط + Android Lint)
- **Release:** Run `53246927011` ✅ (12m59s) — https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.14-beta.1
- **Commits:** `18b7266`, `ab9eb88`
- **ما تم إنجازه:**
  - رفع الإصدار إلى `0.9.14-beta.1` (`versionCode = 23`) مع الحفاظ على قفل قناة **Beta (`Pre-release`)**.
  - تحديث `WhatsNewDialog.kt` بـ 5 بطاقات ميزات وإصلاحات جديدة (`wn_0914_*`) عبر جميع اللغات الـ 12 (**610/610 مفتاح** متطابق بصفر BOM).
  - تحديث حرّاس الإصدار في `Phase9_21Release0913Test.kt` وإضافة `Phase9_24Release0914Test.kt` (حرّاس قفل Beta و610 مفتاح وعدم تراجع للمرحلتين 9.22 و9.23).
  - إصدار Dual-Artifact موقَّع بمفتاح Beta الدائم مع باتشات `.delta` محقَّقة بايت-بايت ضد `v0.9.13-beta.1`:
    - `Mystify-Android-0.9.14-beta.1-release.apk` (`80.85 MiB`)
    - `Mystify-Android-0.9.14-beta.1-debug.apk` (`87.42 MiB`)
    - `Mystify-Android-0.9.13-beta.1-to-0.9.14-beta.1-release.delta` (`12.35 MiB` — **توفير 84.7%!**)
    - `Mystify-Android-0.9.13-beta.1-to-0.9.14-beta.1-debug.delta` (`3.47 MiB` — **توفير 96.0%!**)
    - `update-manifest.json` (`2,638 B`) + `SHA256SUMS.txt` (`553 B`)

---

## المرحلة 9.23 — Staged on `main` (Unpublished — `v0.9.13-beta.1` / `versionCode = 22`)
- **الحالة:** ✅ مدمجة ومُتحقق منها على `main` ومثبَّتة للمعاينة على المحاكي (Issue `#51` مغلقة) — **لم يُرفع رقم الإصدار أو يُنشر Release جديد** (`versionCode = 22` و`versionName = "0.9.13-beta.1"` محفوظان كما هما وفق قفل قناة Beta)
- **CI:** Run `53242151370` ✅ (`Rust Core & Stress Tests` 2m55s + `Security & Policy Gates` 22s + `Android NDK + Compose Build, Lint & Stress Test` 3m57s — **166/166** اختبار Android/JVM + Android Lint + حزمة `Mystify-Android-debug` الموقَّعة)
- **Commits:** `cce0972`, `47093db`, `2201d42`
- **ما تم إنجازه:**
  - **مزامنة تحديثات Mystify الأصلية (`v0.10.3` → `v0.10.7`) المناسبة للأندرويد:**
    - **شكل الغلاف الدائري الدوّار (`Vinyl` — `33 1/3 RPM`):** إضافة `CoverShapeStyle.VINYL` في `AudioStudioModels.kt`، قرص دوّار بسرعة `0.2f deg/ms` مع أخاديد متحدة المركز وحلقة وسطية في `StageScreen.kt`، ومطابقة `CircleShape` في `MiniPlayerBar.kt` وخيار رابع في `Phase8Screens.kt`.
    - **إبقاء قائمة الانتظار عند تغيير الأغنية (`Keep queue`):** أمر `"keep_queue"` في `rust/crates/mystify-android/src/lib.rs` وربطه وتخزينه في `MainActivity.kt` و`Phase8Screens.kt`.
    - **اختيار مزوّد الكلمات (`Lyrics provider`) مع بديل تلقائي وتنظيف عناوين الموسيقى التصويرية:** إضافة `LyricsProviderPref` (`Auto`, `Spotify`, `Lrclib`, `LrcRed`, `LyricsPlus`) وتنظيف `(From "...")` و`[Original Motion Picture Soundtrack]` في `rust/crates/mystify-core/src/lyrics.rs` مع ربط JNI (`nativeSetLyricsProvider` محمية بـ `catch_unwind`) وخيارات `LyricsProviderOption` في أندرويد.
    - **التحكم بسطوع الأسطر غير النشطة وتوهّج السطر النشط:** معاملا `inactiveLineOpacity` و`activeGlowIntensity` مع دعم متغيّرَي CSS (`--lyric-inactive-opacity` و`--lyric-glow-opacity`) في `CssThemeEngine.kt` و`LyricsPanel.kt` وشاشة الإعدادات مع حفظهما عبر إعادة التشغيل.
    - **نطق لاتيني أوفلاين للغات الهندية (الهندية و9 أبجديات هندية):** إضافة `rust/crates/mystify-core/src/readings/indic.rs` وتصديره في `mod.rs` (Devanagari, Bengali/Assamese, Gurmukhi, Gujarati, Odia, Tamil, Telugu, Kannada, Malayalam).
    - **إصلاحات المحرك والاتصال:** تفعيل `|| self.shuffle` في حارس `next_blend` داخل `queue.rs` (#215)، تقليص `fade_out` إلى `25ms` عند التبديل المباشر في `engine.rs` (#247)، وتعويض فارق الساعة `clock_offset_ms` بحد أقصى `±15s` وتجميد التقدّم أثناء الـ buffering في `connect_service.rs` (#240).
    - *(ميزات سطح المكتب التي تم تخطيها عمداً: مستورد Spicetify لسطح المكتب، ودجت/شريط قائمة/نوتش macOS، حزم F11/COM/RPM لويندوز، Discord Rich Presence، اختصارات لوحة المفاتيح، ومحرّر `.lrc` لسطح المكتب.)*
  - **إصلاح التصميم #1 — تمدّد وانكماش صفحة الأغنية (`Stage`) المتواصل من الشريط المصغّر:** إضافة `StageContainerMorph` و`computeStageContainerExpandMorph` في `StageScreen.kt` وتطبيقهما في `MainActivity.kt` بقصّ GPU (`Outline.Rounded`) وتدرّج لوني من `extractedCoverPalette?.deepRgb` إلى `bgBottom` بدلاً من الظهور المنبثق.
  - **إصلاح التصميم #2 — قطرة الماء الحية في شريط التنقل السفلي:** إضافة `computeBackdropDrawTranslation` والمعامل `localOriginOffset` في `LiquidBackdrop.kt`، وتحديث `NavigationChrome.kt` لتحريك القطرة أفقياً عبر `translationX` على الـ GPU وقراءة `slotAnim.value` مباشرةً أثناء الرسم مع تسجيل حي لـ `barSurfaceBackdrop` أثناء السحب أو الانتفاخ (`enabled = useRealBackdrop && (held || swell > 0.01f)`).
  - **الترجمة والاختبارات والتحقق العملي:** إضافة 7 مفاتيح `p107_*` عبر جميع اللغات الـ 12 (**600/600 مفتاح** متطابق بصفر BOM)، إضافة `Phase9_23Upstream0107AndMotionTest.kt` وتحديث حرّاس الاختبار في `Phase9_18Release0911Test.kt` و`Phase9_21Release0913Test.kt` (اجتياز 166/166). تم تثبيت `app-debug.apk` (`67.31 MB`) من Run `53242151370` على `emulator-5554` وإقلاعه بنجاح (`COLD`, `2779 ms`, `PID: 3220`, `ActivityRecord` واحد) بصفر أعطال في `logcat`.

---

## المرحلة 9.22 — Staged on `main` (Unpublished — `v0.9.13-beta.1` / `versionCode = 22`)
- **الحالة:** ✅ مدمجة ومُتحقق منها على `main` ومثبَّتة للمعاينة على المحاكي (Issue `#50` مغلقة) — **لم يُرفع رقم الإصدار أو يُنشر Release جديد** (`versionCode = 22` و`versionName = "0.9.13-beta.1"` محفوظان كما هما)
- **CI:** Run `53235173866` ✅ (`Rust Core & Stress Tests` + `Security & Policy Gates` + `Android NDK + Compose Build, Lint & Stress Test` — **161/161** اختبار Android/JVM + Android Lint + حزمة `Mystify-Android-debug` الموقَّعة)
- **Commits:** `bea7132`, `17fae35`
- **ما تم إنجازه:**
  - **إصلاح تجمّد التطبيق وتكرار/تلف صفحة Home عند الضغط على الإشعار:**
    - تحويل `MainActivity` في `AndroidManifest.xml` من `singleTop` إلى `singleTask`.
    - إضافة `MainActivityLaunchPolicy.buildResumeAppIntent` (`FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_SINGLE_TOP | FLAG_ACTIVITY_REORDER_TO_FRONT | FLAG_ACTIVITY_CLEAR_TOP`) وتوحيد فتح التطبيق من الإشعار والودجت وبلاطة الإعدادات السريعة.
    - تحصين `LiquidBackdrop.kt` بإضافة `canDrawGlassBackdropContent`، و`runCatching` حول `state.layer.record`، ووضع `clip = true` قبل الإرجاع المبكر، وقصّ `drawLayer(backdrop.layer)` داخل `clipRect(0f, 0f, size.width, size.height)`.
    - إبطال طبقات `GraphicsLayer` عند `ON_STOP`/`ON_RESUME`/`onNewIntent`، ربط `liquidBackdropSource` بـ `isWindowResumed`، استبدال `contentLayerOffset` بـ `OffsetWindowRef`، ونقل `pluginStore.load()` إلى `Dispatchers.IO`.
  - **إصلاح شريط الأغنية القديم غير القابل للتشغيل (MiniPlayerBar):**
    - إضافة `PlaybackRestorePolicy` (صلاحية `MAX_RESTORE_AGE_MS = 2h`، التحقق من قابلية التشغيل أوفلاين، وشرط تهيئة المحرك `shouldHydrateNativePlayerBeforeCommand`) و`PlaybackStateStore.loadFresh()`.
    - منع `onStop()` من تجديد وقت لقطة غير مشغَّلة (`hasLiveEngineSnapshot`)، ومصالحة الشريط مع المحرك الحي وحالة الأوفلاين عند الفتح والعودة من الإشعار.
    - تهيئة المحرك تلقائياً عند الضغط على Play/Next/Previous/Seek لشريط مستعاد، أو مسح الشريط الميت وتنبيه المستخدم إذا فشل الاسترجاع.
  - **الاختبارات والتحقق العملي:** تحديث `Phase9_17StabilityAutoOfflineTest.kt` و`Phase9_12Release097Test.kt` وإضافة `Phase9_22NotificationAndRestoreTest.kt` (يشمل اختبارات ضغط `10,000` تكرار). تم التحقق على محاكي `emulator-5554` (إرسال أمر العودة 3 مرات أظهر بقاء نسخة `ActivityRecord` واحدة فقط مع صفر تحذيرات أو أعطال في `logcat`).

---

## المرحلة 9.21 — Released (`v0.9.13-beta.1` / `versionCode = 22`, Pre-release)
- **الحالة:** ✅ منشورة ومُتحقق منها (Issue `#49` مغلقة) — **تشمل أيضاً جميع إصلاحات المرحلة 9.20**
- **CI:** Run `53113843027` ✅ (`Rust Core & Stress Tests` 2m9s + `Security & Policy Gates` 27s + `Android NDK + Compose Build, Lint & Stress Test` 4m40s — 157/157 اختبار JVM وضغط + Android Lint)
- **Release:** Run `53114646450` ✅ (16m9s) — https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.13-beta.1
- **Commits:** `904432b`, `03855e6`
- **ما تم إنجازه:**
  - **مزامنة تحديثات Mystify الأصلية (`v0.10.2` → `v0.10.3`) المناسبة للأندرويد:**
    - **فتح روابط `spotify:` و`https://open.spotify.com/...` مباشرة داخل التطبيق** (PR #197): إنشاء `SpotifyLinkParser.kt` المحصّن ضد الروابط غير الآمنة و`http://` والـ traversal، وإضافة `<intent-filter>` في `AndroidManifest.xml`، ومعالجة `onNewIntent` مع `setIntent(intent)` في `MainActivity.kt` مع دعم روابط Jam و`/intl-*/`.
    - **إزالة عدة أغاني محددة معاً مع تراجع 30 ثانية** (PR #196): زر `DeleteOutline` في شريط التحديد المتعدد داخل `DetailScreens.kt` مع `removeTracksBatchOptimistic` في `MainActivity.kt`.
    - **خيار «إخفاء أزرار شريط الكلمات»** (PR #196): خيار اختياري في الإعدادات (`SettingsHubScreen`) مربوط بـ `MainActivity` → `StageScreen` → `LyricsPanel` مع بقاء النسخ بالضغط المطوّل وزر المزامنة.
    - **تفضيل أغلفة WebP الأصغر حجماً** (#198): إضافة ترويسة `Accept: image/webp,image/png,image/jpeg,*/*;q=0.5` في `OfflineArtworkStore.kt` و`MystifyPlaybackService.kt`.
    - *(ملاحظة: إصلاح جذور TLS `webpki-roots` #199 مضمّن بالفعل في `rust/Cargo.toml`؛ وميزات Windows/macOS مثل شاشة قفل macOS غير مطلوبة على أندرويد.)*
  - **تحسينات الأداء الشاملة للأجهزة الضعيفة (دون تغيير أي تصميم أو كسر أي ميزة):**
    - إعادة استخدام مسارات `Path.rewind()` وإلغاء إنشاء الفرش والقوائم داخل حلقة الـ 32 عموداً في `SpectrumVisualizer.kt` + تردد استطلاع متكيّف (`computeSpectrumPollDelayMs`) في `StageScreen.kt`.
    - إصلاح قراءة `cover_cache_limit_mb` من `mystify_ui_prefs`، وتقليص ذاكرة Coil تلقائياً على الأجهزة قليلة الرام (`computeCoilMemoryCachePercent`) مع `.allowRgb565(true)` في `MystifyApplication.kt`، وتصغير صور `LibraryScreen.kt` و`MiniPlayerBar.kt`.
    - تخزين مؤقت لهندسة `SquircleShape` (`CachedOutline`) لتجنّب تكرار الحسابات المثلثية، وإضافة `contentType` لإعادة تدوير عناصر `LazyColumn`/`LazyVerticalGrid` في `LibraryScreen.kt` و`DetailScreens.kt` و`StageScreen.kt`.
    - إضافة `browseSnapshot` (دون `positionMs`) لمنع إعادة بناء شاشات التصفح أثناء تقدّم الأغنية، وتردد استطلاع متكيّف (`computeSnapshotPollCadence`)، وتجميد `bgBackdropState` مع إبطاله فقط عند تغيّر ألوان الخلفية في `MainActivity.kt`.
    - تسلسل JSON مكتوب (`SpectrumResponse`) بلا تخصيصات `Value` ديناميكية + حماية `catch_unwind` لدالتَي `nativePlayerSnapshot` و`nativeSampleSpectrum` في `rust/crates/mystify-android/src/lib.rs` مع اختبار ضغط `50,000` عملية (`stress_spectrum_serialization_latency_budget`).
  - **الترقيات والترجمة والاختبارات:** رفع الإصدار إلى `0.9.13-beta.1` (`versionCode = 22`)، تحديث `WhatsNewDialog.kt` بـ 10 مفاتيح `wn_0913_*` + 5 مفاتيح `p103_*`/`undo_removed_tracks_count` عبر جميع اللغات الـ 12 (**593/593 مفتاح** بصفر BOM)، وتحديث حرّاس الإصدار في اختبارات 9.19 و9.20 وإضافة `Phase9_21Release0913Test.kt`.

---

## المرحلة 9.20 — Staged on `main` (Unpublished — `v0.9.12-beta.1` / `versionCode = 21`)
- **الحالة:** ✅ مدمجة ومُتحقق منها على `main` (Issue `#48` مغلقة) — **لم يُنشر إصدار جديد بناءً على طلب المستخدم** (`versionCode = 21` و`versionName = "0.9.12-beta.1"` محفوظان كما هما)
- **CI:** Run `53110070171` ✅ (`Rust Core & Stress Tests` 3m19s + `Security & Policy Gates` 21s + `Android NDK + Compose Build, Lint & Stress Test` 8m5s — 153/153 اختبار JVM وضغط + Android Lint)
- **Commits:** `6d3f924`, `e99f2ab`
- **ما تم إنجازه:**
  - **إيقاف التشغيل مؤقتاً عند تشغيل ميديا منافسة بدلاً من الصوت الخافت:** تحديث `AudioFocusStateMachine` في `MystifyPlaybackService.kt` لإيقاف التشغيل مؤقتاً دائماً عند `AUDIOFOCUS_LOSS_TRANSIENT` مع استعادة مستوى الصوت الكامل وإعادة التشغيل تلقائياً عند `AUDIOFOCUS_GAIN`، وإضافة `hasCompetingMediaPlayback(...)` و`onCompetingMediaDetectedDuringDuck(...)` للتصعيد التلقائي من خفض الصوت إلى إيقاف مؤقت عند تشغيل ميديا منافسة (فيديو/ألعاب/مقاطع صوتية)، وتفعيل `.setWillPauseWhenDucked(true)` وحارس `!pausedByTransientFocus` في `syncOnce`.
  - **وضوح تام للإشعارات الزجاجية العلوية (`LiquidGlassToastOverlay`):** إضافة `computeToastSurfaceAlpha` (`0.86f` داكن / `0.90f` فاتح) وتغطية `toastVeil` متباينة مع `overlayFrosted = true` وحدّ زجاجي أوضح ودعم الخط العربي (`withArabicScriptFallback`) في `LiquidGlassOverlays.kt`، وتوجيه رسائل `Toast.makeText` المتبقية في `StageScreen.kt` و`ActionSheets.kt` عبرها.
  - **إزالة جميع الأخطاء الإنجليزية أوفلاين وأونلاين في 12 لغة:** توسيع أنماط `LocalizedErrorMapper.kt` (Android/OkHttp/Java/Rust وفقدان الكاش قبل كلمة `offline` العامة)، ومنع تسريب أي نص إنجليزي خام في `UserErrorKind.GENERIC` بإرجاع `R.string.error_generic_retry` دائماً، وتمرير كافة مواضع عرض الأخطاء المتبقية في `MainActivity.kt` و`DetailScreens.kt` و`LyricsPanel.kt` و`AudioStudioSheet.kt` و`Phase7Screens.kt` و`Phase8Screens.kt` عبر المترجم مع الحفاظ على **578/578 مفتاح** في جميع اللغات الـ 12 بصفر BOM.
  - **تفعيل إعداد شفافية الزجاج بشكل ملموس في كامل التطبيق:** إضافة `LocalGlassOpacityScale` في `MystifyTheme.kt` ودوال `normalizeGlassOpacityProgress` و`computeScaledGlassTintAlpha` و`computeScaledGlassShaderOpacity` و`computeGlassFrostTintColor` (لتضبيب واضح حتى على `Midnight`/AMOLED) في `LiquidGlass.kt`، وربطها بكل من `MiniPlayerBar.kt` و`NavigationChrome.kt` (الشريط + دائرة البحث) و`LiquidGlassButtons.kt` و`LiquidGlassOverlays.kt` (`LiquidGlassSheet`).
  - **تحسين السحب السريع لأعلى لفتح شاشة الأغنية دون ارتداد:** إضافة `computeEffectiveSwipeVelocityY` وتحديث `resolveStageSettleTarget(..., startedOpen)` في `StageScreen.kt`، وتصحيح ترتيب فحص `!change.pressed` قبل `tracker.addPosition` في `StageScreen.kt` و`MiniPlayerBar.kt`، وتوحيد كافة حركات `stageProgress` تحت `stageAnimJob` واحد في `MainActivity.kt`.
  - **تسريع نافذة تنبيه التحديث عند فتح التطبيق:** إضافة `FAST_RELEASES_API` (`per_page=5`)، ضغط `GZIPInputStream` مقيّد بـ `MAX_MANIFEST_BYTES`، `buildApkHashCacheKey` مع كاش SHA-256 لحزمة APK المثبّتة وحسابه بالتوازي عبر `async`، و`UpdateOfferCacheCodec` المحمي بكافة فحوصات الأمان وTTL في `AppUpdater.kt`، وإظهار العرض المخزّن الموثوق فوراً في `MainActivity.kt`.
  - **الاختبارات:** تحديث `Phase9_5PerfOfflineWidgetTest.kt` وإضافة `Phase9_20UxFocusGlassSwipeUpdaterTest.kt` (اختبارات ضغط `10,000` دورة للصوت والأخطاء والشفافية والسرعة و`5,000` دورة لكاش التحديث وحرّاس المصدر واللغات الـ 12).

---

## المرحلة 9.19 — Released (`v0.9.12-beta.1` / `versionCode = 21`, Pre-release)
- **الحالة:** ✅ منشورة ومُتحقق منها (Issue `#47` مغلقة)
- **CI:** Run `53052856319` ✅ (`Rust Core & Stress Tests` 2m5s + `Security & Policy Gates` 27s + `Android NDK + Compose Build, Lint & Stress Test` 6m57s)
- **Release:** Run `53054051856` ✅ (14m59s) — https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.12-beta.1
- **Commit:** `d8b1da1`
- **ما تم إنجازه:**
  - **استعادة نقاء زجاج قوائم الثلاث نقاط دون التضحية بالسرعة:** في `LiquidBackdrop.kt` تمت استعادة `state.recordedFrames >= 2` في `liquidBackdropSource` حتى يلتقط `rootSceneBackdrop` إطاراً مستقراً بعد تخطيط الواجهة، مع إبقاء `OffsetRef` غير المسبّب لإعادة التركيب للبطاقات المتحركة واستخدام `settledOverlayOffset` (`MutableState<Offset>`) حصرياً عند `freezePos == true` (`overlayFrosted || staticBackdropOffset`) حتى تُرسم قوائم الثلاث نقاط بموقعها النهائي النقي بدلاً من بقائها على `(0, 0)`.
  - **حفظ مستوى الصوت تلقائياً عبر إعادة التشغيل:** إضافة `clampPersistedVolume` و`saveVolume` و`loadVolume` في `PlaybackStateStore.kt` وتمرير الصوت المحفوظ لـ `toPausedSnapshot`، حفظه عند أوامر `"volume"` الصريحة في `MainActivity.kt` (دون أن يكتب خفض الصوت المؤقت فوقه)، وإعادة إرساله إلى Rust عند `sessionReady` وداخل `MystifyColdStartHelper.ensureNativeSessionReady`.
  - **تلوّن الأزرار والأيقونات وبطاقة الأغاني المفضلة بألوان غلاف الأغنية بالكامل:** إضافة `isDynamicAccentActive` في `MystifyColors.kt`؛ استبدال الألوان الثابتة `Color(0xFF450AF5)` في `DetailScreens.kt` و`LibraryScreen.kt` و`AccountHubScreen.kt` بـ `colors.secondaryAccent` → `colors.accent`؛ استبدال `0xFFD0C4FF` في `MystifyPlayButton` بـ `colors.secondaryAccent`؛ وتحديث `DownloadProgressRing` و`MystifyIconButton` و`MystifyGlassButton` و`DetailTopWash` لتتناغم كلها مع ألوان غلاف الأغنية عند تفعيل `WHOLE_APP`.
  - **حركة قطرة الماء الزجاجية المتناسقة لصفحة الأغنية (بدون تسطيح أو تشوّه):** إعادة كتابة `computeStageDropletMorph(...)` في `StageScreen.kt` للحفاظ على نسبة الأبعاد متناسقة (`0.64f..1.0f` مع مرونة سطحية لطيفة `sy/sx` بين `0.94..1.06`) واستقرار الحافة السفلية فوق `MystifyBottomBar` تماماً على `MiniPlayerBar`، وترقية `MainActivity.kt` بإطار زجاجي مزدوج ولمعان كوستيك علوي أيسر وحواف مستديرة حتى `42dp`.
  - **حفظ أغلفة الأغاني أوفلاين وإصلاح أيقونة المزامنة الكاذبة:**
    - إنشاء `OfflineArtworkStore.kt` (`filesDir/offline_art/<sha256>.img`، HTTPS فقط، حد 2 MiB، كتابة ذرّية، وتنظيف الملفات اليتيمة عند الحذف).
    - ربط `OfflineArtworkCoilInterceptor` في `MystifyApplication.newImageLoader()`، والمسار السريع المحلي في `MystifyPlaybackService.fetchArtwork`، وتحميل الأغلفة في `OfflineDownloadWorker.doWork()`، والاستكمال الكسول أونلاين وتنظيف الأغلفة اليتيمة في `DetailScreens.kt` و`Phase7Screens.kt`.
    - إضافة `computeHasPendingOfflineSync(...)` في `DetailScreens.kt` بحيث تُرجع `false` دائماً أوفلاين وتقارن الأغاني القابلة للتشغيل فقط بدلاً من إجمالي `baseTracks.size`، وحراسة النقر أوفلاين.
  - **الترقيات والترجمة والاختبارات:** رفع الإصدار إلى `0.9.12-beta.1` (`versionCode = 21`)، تحديث `WhatsNewDialog.kt` وإضافة 10 مفاتيح `wn_0912_*` في جميع اللغات الـ 12 (**578/578 مفتاح** بصفر BOM)، تحديث `Phase9_18Release0911Test.kt`، وإضافة `Phase9_19Release0912Test.kt` (اختبارات ضغط `10,000` دورة للتحوّل المتناسب وتجزئة عناوين الأغلفة، اختبارات الصوت والمزامنة وحرّاس المصدر).

---

## المرحلة 9.18 — Released (`v0.9.11-beta.1` / `versionCode = 20`, Pre-release)
- **الحالة:** ✅ منشورة ومُتحقق منها (Issue `#46` مغلقة) — **تشمل أيضاً جميع إصلاحات المرحلة 9.17**
- **CI:** Run `53043915081` ✅ (`Rust Core & Stress Tests` 3m4s + `Security & Policy Gates` 25s + `Android NDK + Compose Build, Lint & Stress Test` 4m51s)
- **Release:** Run `53044963240` ✅ (13m24s) — https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.11-beta.1
- **Commits:** `439282b`, `05eb273`
- **ما تم إنجازه:**
  - **انكماش وخروج شاشة الأغنية مثل قطرة الماء فوق شريط التنقل السفلي:** إضافة `MystifySprings.droplet()` في `MystifyMotion.kt` و`computeStageDropletMorph(...)` في `StageScreen.kt`، وربطها في `MainActivity.kt` مع حدود `MiniPlayerBar` الحية (`miniBoundsRef` بدون إعادة تركيب) بحيث تنكمش شاشة الأغنية وتخرج بسلاسة تامة مباشرةً نحو/من `MiniPlayerBar` فوق شريط التنقل السفلي مع توهج حافة الزجاج واختفاء `MiniPlayerBar` التدريجي لمنع الازدواج البصري.
  - **دقة وسلاسة قطرة شريط التنقل السفلي:** إضافة `resolveDropletReleaseSlot(...)` في `NavigationChrome.kt` لتسهيل التوقف على التبويب الأوسط (`Library`) وتقييد السحبات المتوسطة بـ `±1` مع دعم كامل للغة العربية (RTL)، واستبدال `animateFloatAsState` + `dragFraction` + `glowPos` بـ `Animatable` واحد (`slotAnim`) و`pendingTargetSlot` و`OffsetRef` لإزالة التقطيع.
  - **تسريع شامل للتطبيق (أوامر التشغيل، القوائم، الإعدادات، التمرير):**
    - استبدال `mutableStateOf(Offset.Zero)` بـ `OffsetRef` وتجميد الالتقاط بعد إطار واحد (`recordedFrames >= 1`) في `LiquidBackdrop.kt`.
    - تسريع فتح وإغلاق `LiquidGlassModal` و`LiquidGlassSheet` (`145ms`/`155ms` فتح، `115ms`/`125ms` إغلاق، وقياس ديناميكي لمسافة انزلاق قوائم الثلاث نقاط) في `LiquidGlassOverlays.kt`.
    - تقليص تحديثات `positionMs` في `MainActivity.kt` خارج شاشة الأغنية (`450ms`)، إزالة استدعاء `playerSnapshot()` المكرر قبل الأوامر، إطلاق `playTrackUri`/`playContext` قبل `ensureActiveForPlayback`، ونقل `historyStore.load()`/`record()` و`pluginStore.save()` و`CrashReporter.listReports()` إلى `Dispatchers.IO`.
  - **الترقيات والترجمة والاختبارات:** رفع الإصدار إلى `0.9.11-beta.1` (`versionCode = 20`)، إضافة 10 مفاتيح `wn_0911_*` في جميع اللغات الـ 12 (**568/568 مفتاح** بصفر BOM)، تحديث حرّاس المصدر القدامى (`Phase9_11`, `Phase9_15`, `Phase9_16`, `Phase9_17`)، وإضافة `Phase9_18Release0911Test.kt` (اختبارات ضغط `10,000` دورة وحرّاس الانكماش ودقة القطرة).

---

## المرحلة 9.17 — Shipped inside `v0.9.11-beta.1` (`versionCode = 20`)
- **الحالة:** ✅ مكتملة ومُتحقق منها على `main` (Issue `#45` مغلقة) — **دون نشر إصدار جديد**
- **CI:** Run `53039408019` ✅ (`Rust Core & Stress Tests` 2m40s + `Security & Policy Gates` 24s + `Android NDK + Compose Build, Lint & Stress Test` 3m47s)
- **Commits:** `82aeee4`, `1398b24`, `b20e8ce`
- **ما تم إنجازه:**
  - **استقرار Android Auto وإعادة التشغيل بعد إطفاء السيارة:**
    - إضافة `onPrepare()` و`onPlayFromMediaId()` و`ACTION_PREPARE` / `ACTION_PLAY_FROM_MEDIA_ID` و`setSessionActivity(...)` واستعادة الجلسة والمسار التلقائية (أو أول قائمة أوفلاين متاحة عبر `ensureTrackReadyForPlayback`) في `MystifyPlaybackService.kt` و`MystifyColdStartHelper.kt`.
    - ترقية `onLoadChildren(...)` لاستخدام `result.detach()` وتحميل غير حاجز على `Dispatchers.IO` مع شجرة تصفح حقيقية: **استئناف آخر تشغيل**، **التنزيلات (أوفلاين)**، و**المكتبة (الأغاني المفضلة + القوائم المحفوظة)**.
    - تقوية مخرجات **AAudio** (`rust/crates/mystify-audio/src/android_aaudio.rs`) بضبط `AAUDIO_USAGE_MEDIA` و`AAUDIO_CONTENT_TYPE_MUSIC` ديناميكياً عبر `libc::dlsym` لحماية أجهزة API 26–27، وسعة مخزن مؤقت `~320 ms` + `4 bursts` لتفادي التقطيع عبر Bluetooth/Auto، وإشارة `closing`/`lost` لإيقاف `data_callback` وتفادي استدعاء `requestStop` على مخرج مفصول.
    - رفع سعة المخزن الحلقي الصوتي على أندرويد إلى **4 ثوانٍ** (`playback.rs`)، ورفع تحمّل انقطاعات جهاز الصوت في `engine.rs` إلى `8` محاولات خلال `20s` مع تصفير `device_losses` عند التشغيل/الاستئناف الصريح أو استقرار التشغيل.
  - **منع قتل التطبيق وتجمّده بعد المكالمات الهاتفية:**
    - الاحتفاظ بخدمة `Foreground Service` حية أثناء التوقف المؤقت بسبب المكالمات (`pausedByTransientFocus` و`NotificationLifecyclePolicy.shouldKeepForegroundWhilePaused`) لمنع Android من قتل العملية وترك إشعار معلّق.
    - إزالة `runBlocking` من `MystifyPlaybackService.onDestroy()` واستبداله بـ `MystifyNative.playerCommandImmediate(...)` غير الحاجز.
    - إضافة `android:launchMode="singleTop"` لـ `.MainActivity` في `AndroidManifest.xml`، وإعادة استخدام الجلسة الحية (`should_reuse_live_auth`) داخل `nativeRestoreSession` في `rust/crates/mystify-android/src/lib.rs` حتى لا يُدمّر `Player`/`AAudio`/`Connect` عند فتح الإشعار.
    - تغليف `nativePlayerCommand` بـ `catch_unwind`.
  - **تحسين الأداء مع ضعف الإنترنت وحماية الكاش من التلف:**
    - فرض مهلات افتراضية شاملة (`connect_timeout = 10s`, `read_timeout = 15s`, `tcp_keepalive = 20s`) في `rust/crates/mystify-core/src/proxy.rs` لكل أوضاع البروكسي، ورفع إعادة المحاولات إلى `5` مع مهلة `12s` لكل حزمة في `spclient.rs`، وتوسيع `start_with_retry` في `loader.rs` لإعادة محاولة أخطاء الشبكة/المهل المؤقتة.
    - ضبط مهلات `OkHttpClient` في `MystifyApplication.kt` (`6s`/`8s`/`12s`) مع `buildSafeCoverDiskCache` للإصلاح الذاتي لكاش الصور التالف ونقل `AppUpdater.pruneTempFiles` إلى خيط خلفي، وإضافة `withTimeoutOrNull(4_000L)` في `CoverPaletteExtractor.kt`، وتحميل صور إشعار `MystifyPlaybackService` بشكل غير حاجز وبحد أقصى `512px`.
    - إضافة حدود حماية حجم والتقاط `Throwable` في `HistoryStore` و`PluginStore`.
  - **إصلاح أخطاء اللغة العربية أوفلاين وتوحيد رسائل الخطأ في 12 لغة:**
    - استبدال `Locale.getDefault()` بـ `LocaleHelper.currentLanguageTag(appContext)` في `MystifyColdStartHelper.kt` لمنع مسح `page_cache` عن طريق الخطأ.
    - إضافة `onConfigurationChanged` في `MystifyApplication.kt` و`MystifyPlaybackService.kt`، وإضافة `LocaleHelper.isRtlLanguageTag` وتثبيت `LocalLayoutDirection` والخط العربي في `MystifyTheme.kt`.
    - إنشاء `LocalizedErrorMapper.kt` وتطبيقه على `MainActivity.kt` و`LibraryScreen.kt` و`SearchScreen.kt` و`DetailScreens.kt` و`Phase7Screens.kt` و`Phase8Screens.kt` و`StageScreen.kt` و`MystifyPlaybackService.kt`، ومنع الطلبات الشبكية المحكوم بفشلها في الوضع الأوفلاين.
    - إضافة **13 مفتاحاً** مترجماً بالكامل عبر جميع اللغات الـ 12 (**558/558 مفتاح**، صفر أخطاء، صفر BOM) وإضافة اختبارات `Phase9_17StabilityAutoOfflineTest.kt` (تشمل ضغط `10,000` دورة وحرّاس المصدر والـ ANR).

---

## المرحلة 9.16 — Released (`v0.9.10-beta.1` / `versionCode = 19`, Pre-release)
- **الحالة:** ✅ منشورة ومُتحقق منها (Issue `#44` مغلقة)
- **CI:** Run `52978033031` ✅ (`Rust Core & Stress Tests` 3m8s + `Security & Policy Gates` 21s + `Android NDK + Compose Build, Lint & Stress Test` 5m45s)
- **Release:** Run `52979519126` ✅ (11m12s) — https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.10-beta.1
- **Commits:** `c0e4d35`, `7336334`, `742a06e`, `f326369`
- **ما تم إنجازه:**
  - **استعادة الزجاج الكلاسيكي الشفاف لقوائم الثلاث نقاط بسرعة 120fps:** إضافة `staticBackdropOffset = true` في `LiquidBackdrop.kt` و`LiquidGlass.kt` و`LiquidGlassOverlays.kt` بحيث تحتفظ `LiquidGlassSheet` بدرجة الزجاج الشفافة الأصلية (`0.10–0.16` داكن / `0.18–0.24` فاتح + تعتيم `0.30f`) مع الاحتفاظ بسرعة `Animatable(0f)` وكاش `HWUI` الثابت، بينما تبقى `LiquidGlassModal` واضحة تماماً عبر `overlayFrosted = true`.
  - **إزالة تقطيع رمي قطرة الشريط السفلي:** إضافة `resolveFlingTargetSlot` مع `VelocityTracker` وتأجيل `onSelectTab` بـ `36ms`، وتثبيت حجم تخطيط القطرة مع تحجيم `graphicsLayer` فقط، ونقل توهّج اللمس إلى `drawBehind` في `NavigationChrome.kt` لإلغاء إعادة بناء `RenderEffect` أثناء الرمي.
  - **إصلاح تشوّه السحب البطيء لشاشة الأغنية وتنعيم الصعود والنزول:** تحويل إحداثيات اللمس إلى `localToWindow` في `StageScreen.kt` و`MiniPlayerBar.kt`، واستخدام `dragProgressLive` المتزامنة مع 9 أشكال حواف مخزّنة مسبقاً وتدرّج `computeStageTransitionAlpha` وخلفية معتمة لطيفة في `MainActivity.kt`.
  - **دمج تحديثات Mystify الأصلية (`v0.10.1`–`v0.10.2`) المناسبة للأندرويد:**
    - إصلاح انهيار UTF-8 متعدد البايت في محلل روابط Jam (`rust/crates/mystify-core/src/jam.rs`) مع اختبارات يابانية وعربية (`v0.10.1`, PR #184).
    - تقوية عشوائية `nonce` في Cast عبر `ring::rand::generate` (`rust/crates/mystify-core/src/cast/sign_in.rs`, `v0.10.1`).
    - تحميل بقية ألبومات الفنان في الخلفية عند تشغيل صفحة الفنان عبر `extend_context` (`queue.rs`, `mystify-player/src/lib.rs`, `engine.rs`, `mystify-android/src/lib.rs`, `v0.10.1` #180).
    - إضافة ميزة **الجلسة الخاصة (Private Session)** المتزامنة مع Spotify Connect وموقفة لسجل الاستماع المحلي في الإعدادات وشارة صورة الحساب (`connect_service.rs`, `lib.rs` بـ `catch_unwind`, `MystifyNative.kt`, `MainActivity.kt`, `Phase8Screens.kt`, `AccountHubScreen.kt`, `v0.10.1` #179).
    - توسيع شريط التحديد المتعدد في قوائم التشغيل بـ **حفظ في المفضلة** و**إضافة إلى قائمة تشغيل** (`DetailScreens.kt`, `MainActivity.kt`, `v0.10.1` #186).
    - الحفاظ على الرمادي المحايد للأغلفة بالأبيض والأسود ودرجات الأزرق والأخضر الهادئة الحقيقية عبر `isNeutralArtworkChroma` (`CoverPaletteExtractor.kt`, `StageScreen.kt`, `v0.10.2` #189).
  - **الترقيات والترجمة والاختبارات:** رفع الإصدار إلى `0.9.10-beta.1` (`versionCode = 19`)، وإضافة 14 مفتاحاً مترجماً عبر جميع اللغات الـ 12 (**545/545 مفتاح** بصفر أخطاء وصفر BOM)، وإضافة `Phase9_16Release0910Test.kt` (ضغط `10,000` دورة لـ `resolveFlingTargetSlot` وفحص `computeStageTransitionAlpha` وألوان الأغلفة المحايدة وحرّاس المصدر).

---

## المرحلة 9.15 — Released (`v0.9.9-beta.1` / `versionCode = 18`, Pre-release)
- **الحالة:** ✅ منشورة ومُتحقق منها (Issue `#43` مغلقة)
- **CI:** Run `52933004207` ✅ (`Rust Core & Stress Tests` 3m30s + `Security & Policy Gates` 25s + `Android NDK + Compose Build, Lint & Stress Test` 8m35s)
- **Release:** Run `52934753462` ✅ (13m43s) — https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.9-beta.1
- **Commit:** `9996d1e`
- **ما تم إنجازه:**
  - **تسريع جميع القوائم المنزلقة والنوافذ الزجاجية (120fps بدون ثقل):** تحويل `LiquidGlassModal` و`LiquidGlassSheet` في `LiquidGlassOverlays.kt` إلى `Animatable(0f)` و`drawBehind` (صفر إعادة تركيب أثناء الحركة)، وإضافة `overlayFrosted = true` و`computeOverlayPreBlurRadiusPx` الثابت في `LiquidBackdrop.kt` و`LiquidGlass.kt` لتفادي إعادة ترجمة `RenderEffect` وإبطال كاش HWUI في كل إطار، مع تجميد `DetailTopWash` (`DetailScreens.kt`) و`stageBgBackdrop` (`StageScreen.kt`) و`bgBackdropState`/`backdropState` (`MainActivity.kt`) أثناء فتح النوافذ أو تغطية شاشة الأغنية.
  - **وضوح تام للنوافذ الزجاجية (منع ذوبان المحتوى):** إضافة تدرّج قراءة ضبابي عالي التباين داخل `LiquidGlassModal` و`LiquidGlassSheet` وتقوية بطاقات `WhatsNewDialog.kt` و`UpdateSheet.kt` بخلفيات `colors.raised.copy(...)` وإطارات `1.dp` ونصوص أوضح.
  - **توحيد سحب شاشة الأغنية نزولاً وصعوداً ومنع تعليقها:** استبدال حالة `dismissingBySwipe` المنفصلة في `StageScreen.kt` بحاوية GPU موحّدة بـ `Animatable(0f)` في `MainActivity.kt` مع `computeNextStageProgress` و`resolveStageSettleTarget`، وإضافة السحب للأعلى من `MiniPlayerBar.kt` لفتح الشاشة بسلاسة، وإيقاف استطلاع الطيف الصوتي مؤقتاً أثناء الانتقال أو فتح القوائم.
  - **إصلاح خروج أزرار `MiniPlayerBar` عن الإطار في العربية (RTL):** نقل `padding(end = 10.dp)` إلى الـ `Row` الخارجي، وتصغير التباعد والأزرار داخل الحاوية المثبّتة على `LayoutDirection.Ltr`، وتثبيت شريط التقدّم السفلي الرفيع من اليسار لليمين.
  - **إرجاع شريط التقدّم ومستوى الصوت إلى LTR في العربية:** تغليف شريط التقدّم وتوقيت الأغنية وشريط الصوت في `StageScreen.kt` وشريط صوت UPnP في `Phase8Screens.kt` بـ `LocalLayoutDirection provides LayoutDirection.Ltr`.
  - **القضاء على بقايا اللغة العربية في الإعدادات عند التبديل للإنجليزية:** إضافة `buildLocalizedConfiguration` و`applyLocaleToApplication` مع `LocaleList` في `LocaleHelper.kt`، واستدعاؤها قبل `recreate()` في `MainActivity.kt`، وتمرير `this@MainActivity` بدلاً من `applicationContext` إلى `activeDevice.localizedLabel(...)` و`AppUpdater.downloadAndVerifyUpdate(...)`.
  - **الترقيات والترجمة والاختبارات:** رفع الإصدار إلى `0.9.9-beta.1` (`versionCode = 18`)، وإضافة 10 مفاتيح `wn_099_*` مترجمة بالكامل عبر جميع اللغات الـ 12 (**531/531 مفتاح** بصفر أخطاء وصفر BOM)، وتحديث حرّاس النسخة/البنية في اختبارات 9.11 و9.13 و9.14، وإضافة `Phase9_15Release099Test.kt` (اختبار ضغط `10,000` دورة لـ `computeNextStageProgress` و`resolveStageSettleTarget` وفحص حدود `computeOverlayPreBlurRadiusPx`).

---

## المرحلة 9.14 — Released (`v0.9.8-beta.1` / `versionCode = 17`, Pre-release)
- **الحالة:** ✅ منشورة ومُتحقق منها (Issue `#42` مغلقة)
- **CI:** Run `52924477947` ✅ (`Rust Core & Stress Tests` 3m25s + `Security & Policy Gates` 21s + `Android NDK + Compose Build, Lint & Stress Test` 6m36s)
- **Release:** Run `52925868013` ✅ (10m48s) — https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.8-beta.1
- **Commit:** `4a7e245`
- **ما تم إنجازه (مع تضمين المرحلة 9.13):**
  - **خط الآيفون العربي (`IBM Plex Sans Arabic`) للنصوص والكلمات العربية في أي لغة واجهة:** إضافة `hasArabicScript` و`TextStyle.withArabicScriptFallback` في `MystifyTypography.kt` وتطبيقها على عناوين وأسماء الفنانين والقوائم ونتائج البحث وشاشة التشغيل المصغّرة والكبيرة والكلمات (`StageScreen.kt`, `MiniPlayerBar.kt`, `AdaptiveLayout.kt`, `ActionSheets.kt`, `HomeScreen.kt`, `SearchScreen.kt`, `LyricsPanel.kt`).
  - **معالجة تأخر مزامنة كلمات الأغاني في جميع الأغاني:** رفع تردد تحديث موضع التشغيل في `MainActivity.kt` إلى `80L` ms عند فتح `StageScreen` أثناء التشغيل/التحميل، وإضافة `LYRIC_VISUAL_LEAD_MS = 160L` وساعة إطارات متصلة غير منقطعة عبر `SideEffect` (`reportedPosRef`, `reportedWallRef`, `shownPosRef`) مع تحديث `steadyLyricClock` (انطباق فوري عند `abs(off) > 180.0` ومكسب `0.35` وحماية من `NaN`) وتضييق `MAX_ESTIMATED_LINE_MS = 3800L` وموجة السطر المزامَن في `LyricsPanel.kt`.
  - **إصلاح انعكاس زري الأغنية التالية والسابقة في العربية (RTL):** تثبيت اتجاه صف أزرار التحكم (`LocalLayoutDirection provides LayoutDirection.Ltr`) في `StageScreen.kt` و`MiniPlayerBar.kt` و`AdaptiveLayout.kt` و`Phase8Screens.kt`.
  - **إصلاح اختفاء قطرة الشريط السفلي الزجاجية عند السحب في العربية (RTL):** إضافة `.align(AbsoluteAlignment.TopLeft)` قبل `.absoluteOffset` في `NavigationChrome.kt` مع حصر `dragFraction` ضمن الحدود الصحيحة لمنع دفع القطرة خارج حدود الشريط في RTL.
  - **الترقيات والترجمة والاختبارات:** رفع الإصدار إلى `0.9.8-beta.1` (`versionCode = 17`)، وتحديث `WhatsNewDialog.kt` بـ 10 مفاتيح `wn_098_*` مترجمة بالكامل عبر جميع اللغات الـ 12 (**521/521 مفتاح** بصفر أخطاء وصفر BOM)، وإضافة `Phase9_14Release098Test.kt` (اختبارات ضغط `10,000` دورة للخط العربي وساعة الكلمات وحرّاس المصدر).

---

## المرحلة 9.13 — Staged on `main` (Shipped in `v0.9.8-beta.1` — Smooth Glass Animations, Modal Contrast, Smart Multi-Color Cover Palette, RTL Sliders, Arabic Lyrics Font, Stage Swipe-Down, Split Bottom Bar & Rich Search Browse)
- **الحالة:** ✅ مدمجة ومُتحقق منها على `main` (Issue `#41` مغلقة) — **بانتظار الإصدار القادم** (لم يُرفع رقم الإصدار؛ النسخة ما زالت `0.9.7-beta.1` / `versionCode = 16`)
- **CI:** Run `52921405506` ✅ (`Rust Core & Stress Tests` 3m20s + `Security & Policy Gates` 25s + `Android NDK + Compose Build, Lint & Stress Test` 6m22s)
- **Commits:** `bfa328b`, `64f096e`
- **ما تم إنجازه:**
  - **تسريع وتنعيم أنيميشن النوافذ والقوائم الزجاجية:** إضافة `freezeWhenRecorded` إلى `liquidBackdropSource` في `LiquidBackdrop.kt` (وتفعيله في `MainActivity.kt` و`StageScreen.kt`) لتجنّب إعادة تسجيل كامل الشاشة في كل إطار أثناء حركة النوافذ، وخفض تضبيب `REDUCED`، وإضافة `isAnimating` لتجاوز سلسلة الـ blur الثانوية أثناء الحركة على الأجهزة الأضعف، وتحويل حركات `LiquidGlassModal` و`LiquidGlassSheet` في `LiquidGlassOverlays.kt` إلى `graphicsLayer` خالصة.
  - **إصلاح الحقول والأزرار «الذائبة» داخل النوافذ الزجاجية:** تقوية الـ scrim (`0.44f` للنوافذ و`0.30f` للقوائم) وإضافة طبقة خلفية ضبابية ناعمة داخل `LiquidGlassModal`، وإبراز حقول `LiquidGlassTextField` عند `insideGlass == true` (إطار أوضح + خلفية غائرة متباينة + placeholder مقروء)، وتقوية الأزرار الثانوية في `LiquidGlassButtons.kt` وصفوف الخيارات في `Phase8Screens.kt`.
  - **استخراج لوحة ألوان ذكية متعددة الألوان من غلاف كل أغنية:** إنشاء `CoverPaletteExtractor.kt` (تجميع `24` نطاق لون عبر Coil `48×48` مع كاش LRU `64` عنصراً) يعمل مع **كل** الأغاني (المفضلة، قوائم التشغيل، الألبومات، البحث، الأوفلاين، Spotify Connect)، ودمج `secondaryAccent` و`bgGlowSecondary` ومزيج الوسط في `MystifyColors.kt` و`MystifyTheme.kt` و`LiquidGlass.kt` و`StageScreen.kt`.
  - **إصلاح انعكاس شريط التقدّم والصوت والمفاتيح في اللغة العربية (RTL):** تحديث `resolveSliderFraction` و`LiquidGlassSlider` (مع عكس الارتداد والسرعة) و`LiquidGlassToggle` و`LiquidGlassSegmented` في `LiquidGlassControls.kt` لتطابق حركة الإصبع 1:1 في RTL.
  - **تطبيق خط الآيفون العربي (`IBM Plex Sans Arabic`) على كلمات الأغاني العربية:** إضافة `resolveLyricFontFamily` و`resolveLyricSubFontFamily` في `LyricsPanel.kt` وتطبيقهما على كل سطر وكلمة عربية بارتفاع أسطر مريح (`1.44×`) بغض النظر عن لغة واجهة التطبيق.
  - **سحب شاشة الأغنية للأسفل بإصبعك بإنيميشن زجاجي:** إضافة `computeStageSwipeDismissVisual` و`shouldDismissStageSwipe` ومقبض سحب علوي وإيماءة غير مزاحمة في `StageScreen.kt` (تصغّر الشاشة وتدوّر حوافها وتضيف إطاراً ووشاحاً زجاجياً فوق التطبيق أثناء السحب).
  - **شريط تنقل سفلي بنمط iOS 26 (دمج الرئيسية/المكتبة/الحساب + فصل البحث في دائرة مستقلة):** إعادة تصميم `MystifyBottomBar` في `NavigationChrome.kt` مع `PRIMARY_BOTTOM_TABS` و`resolvePrimaryBarSlot` ودائرة بحث زجاجية مستقلة ودعم كامل لـ RTL والقطرة المنزلقة.
  - **شاشة بحث غنية بالتصنيفات والاقتراحات قبل الكتابة:** تحديث `SearchScreen.kt` بـ `SEARCH_BROWSE_CATEGORIES` (8 بطاقات ملونة بأغلفة مائلة بزاوية `20°`) ورفّي **اكتشف قوائم التشغيل** (بطاقات طولية بحافة ملونة بارزة) و**مقترحات لك**، مع إخفاء فلاتر البحث حتى يبدأ المستخدم بالكتابة، وإضافة 11 مفتاحاً مترجماً بالكامل لجميع اللغات الـ 12 (**511/511 مفتاح** بصفر أخطاء وصفر BOM).
  - **الاختبارات:** إضافة `Phase9_13UxPolishPerfTest.kt` (اختبارات ضغط `10,000` دورة للـ RTL slider وإيماءة سحب شاشة الأغنية، واختبار استخراج الألوان المتعددة، وحرّاس المصدر وعدم رفع رقم الإصدار).

---

## المرحلة 9.12 — Released (`v0.9.7-beta.1` / `versionCode = 16`, Pre-release)
- **الحالة:** ✅ منشورة ومُتحقق منها (Issue `#40` مغلقة)
- **CI:** Run `52911120888` ✅ (`Rust Core & Stress Tests` 3m25s + `Security & Policy Gates` 24s + `Android NDK + Compose Build, Lint & Stress Test` 8m3s — 113/113 اختبار JVM وضغط + Android Lint)
- **Release:** Run `52912591231` ✅ — https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.7-beta.1
- **Commits:** `d8fba95`, `dbb6723`, `5b96a38`, `e8a29dd`, `96ed7a5`
- **ما تم إنجازه:**
  - **إصلاح قائمة التالي (Next Up / Queue) الفارغة:**
    - `rust/crates/mystify-android/src/lib.rs`: إضافة `load_context_tracks_for_uri` (ذاكرة → `OfflineManifest` → `page_cache` على القرص → جلب مقيّد بـ 6 ثوانٍ عبر Pathfinder) واستخدامه في `nativeResumeSavedPlayback` و`nativePlayContext` (كلاهما محروس بـ `catch_unwind`).
    - `rust/crates/mystify-player/src/engine.rs` و`rust/crates/mystify-core/src/catalog.rs`: تفعيل الجلب المسبق التلقائي فوراً داخل `PlayTrack` مع إعادة المحاولة عند الأخطاء العابرة (`autoplay_failures` حتى محاولتين)، والسماح بالتشغيل التلقائي طالما `repeat != RepeatMode::Track`، وإضافة بديل تلقائي من أفضل أغاني الفنان أو أغاني الألبوم إذا أعادت خدمة التشغيل التلقائي قائمة فارغة.
    - `rust/crates/mystify-android/src/connect_service.rs`: إضافة `RemoteUpcomingTrack` وفك ترميز `ps.next_tracks` (حتى 40 أغنية مع استبعاد `spotify:delimiter`) لعرضها داخل `snapshot.upcoming` أثناء التحكم بأجهزة Spotify Connect، مع اختبار وحدة.
  - **فيديو الأغنية بملء الشاشة مع عودة الغلاف المتحركة + خلفية متدرجة مستوحاة من الغلاف:**
    - `StageScreen.kt` و`CanvasBackdrop.kt`: إخفاء الغلاف الأوسط بسلاسة (`AnimatedVisibility`) عند تشغيل فيديو الأغنية ودفع العنوان وأزرار التحكم للأسفل فوق طبقة تظليل سينمائية خفيفة؛ وعند إيقاف الفيديو يعود الغلاف بحركة نابضة وتظهر خلفية `StageCoverBackdrop` متدرجة متعددة الألوان مستوحاة من ألوان غلاف كل أغنية (`deriveStageCoverPalette`) تتغير بنعومة مع كل أغنية.
  - **إصلاح توقف أعمدة الطيف الصوتي (Spectrum Visualizer):**
    - `rust/crates/mystify-audio/src/spectrum.rs`: رفع `Tap::lease` من `24` إلى `256` (`Acquire`/`Release`)، وحماية `sample_rate().max(44_100)`، وتنقية قيم `NaN`/`Inf` في كل المراحل لمنع التسمم الدائم للأعمدة، وتلاشي سلس عند توقف العينات، مع اختبارات وحدة في Rust.
    - `SpectrumVisualizer.kt` و`StageScreen.kt`: إزالة إعادة إنشاء الـ coroutine كل 42ms واستبدالها بحساب قمم مباشر بالوقت الفعلي داخل `Canvas`، وإضافة موجة ترددية ناعمة أثناء التشغيل البعيد عبر Spotify Connect.
  - **تحسين الأداء والسلاسة على الأجهزة الضعيفة:**
    - `LiquidBackdrop.kt` و`MainActivity.kt`: إضافة `enabled` لـ `liquidBackdropSource` بحيث لا يُلتقط المشهد الكامل إلا عند فتح نافذة منبثقة (وتعطيل الطبقات غير اللازمة عند جودة `LOW`)، وحصر `activeTrackUri` و`hasTrack` و`isSnapshotPlaying` و`dynamicAccentColor` داخل `derivedStateOf` لتفادي إعادة بناء `HomeScreen` 4 مرات بالثانية، مع انتقالات تبويب خفيفة عند `REDUCED`/`LOW`.
    - `HomeScreen.kt` و`ActionSheets.kt`: تخزين `visibleSections` بـ `remember`، وتحسين تحميل صور Coil (`allowRgb565(true)` + `Precision.INEXACT` + تعطيل `crossfade` في الجودات المنخفضة)، وتخزين الفرش والأشكال بـ `remember`.
  - **تعتيم الأغاني غير القابلة للتشغيل (توافق Mystify الأصلي):**
    - `ActionSheets.kt` و`StageScreen.kt` و`MainActivity.kt`: تعتيم الأغاني التي فيها `!track.playable` (`alpha = 0.42f` ونص خافت)، ومنع تشغيلها مع إظهار إشعار واضح بلغة المستخدم مع إبقاء زر الثلاث نقاط متاحاً.
  - **إصلاح شفافية قوائم الخيارات المنزلقة (بما فيها 3 نقاط البحث) + الإعدادات الافتراضية الجديدة:**
    - `Phase8Models.kt`: تحويل لوحة إضافة `amoled-pure` من `#0A0A0A` المصمت إلى `rgba(20, 20, 28, 0.36)` الشفافة مع بقاء الخلفية `#000000` الحقيقية، وتحديث نصوص الإضافات المدمجة عند الترقية مع حفظ اختيارات المستخدم والإضافات المخصصة، وتفعيل `amoled-pure` و`high-contrast-rim` فقط افتراضياً.
    - `LiquidGlassOverlays.kt` و`LiquidGlass.kt` و`MainActivity.kt` و`StageScreen.kt`: إزالة التضبيب المزدوج عن `rootSceneBackdrop`/`stageSceneBackdrop`، وتحويل جميع النوافذ والقوائم المنزلقة والإشعارات إلى `GlassMaterialPreset.REGULAR` مع احترام `colors.panelBorder` لتعزيز اللمعان.
    - تطبيق الإعدادات الافتراضية الجديدة لمرة واحدة (`defaults_v097_applied`): `preset_id = "midnight"`، `glass_opacity = 0.40f` (40%)، `glass_quality = "reduced"` (Medium)، مع تفعيل `AMOLED Pure Black` و`Glass Specular Boost` فقط.
  - **أنيميشن الكلمات الأصلي من Mystify (`verse.rs` + `sung.rs`):**
    - `LyricsPanel.kt`: إضافة `computeUpstreamWordVisual` وإضاءة أفقية متدرجة كلمة بكلمة (`Brush.horizontalGradient`) مع ارتفاع وتوهج انسيابي، وموجة حرف بحرف للكلمات الممدودة غير المتصلة، مع الحفاظ الكامل على ترابط الحروف العربية في RTL.
  - **الترجمة ونافذة «ما الجديد» والاختبارات:**
    - تحديث `WhatsNewDialog.kt` وإضافة 12 مفتاحاً جديداً (`track_unavailable`, `queue_loading_next`, `wn_097_*`) في جميع اللغات الـ 12 (**500/500 مفتاح** بصفر أخطاء وصفر BOM).
    - إضافة `Phase9_12Release097Test.kt` (اختبارات ضغط `10,000` دورة لكل من `deriveStageCoverPalette` و`computeUpstreamWordVisual`، وحرّاس الإعدادات الافتراضية والإضافات وتعتيم الأغاني والزجاج) وتحديث حرّاس النسخة في اختبارات 9.10 و9.11 لمراقبة قناة Beta تصاعدياً.

---

## المرحلة 9.11 — Staged on `main` (Unpublished — Glass Overlays & Sheet, Stage 3-Dot Menu, Home Pull-to-Refresh, RTL Bottom Bar, Arabic Font & 12-Locale Parity)
- **الحالة:** ✅ مدمجة ومُتحقق منها على `main` (Issue `#39` مغلقة) — **بانتظار الإصدار القادم** (لم يُرفع رقم الإصدار ولم يُنشأ Tag أو Release بناءً على طلب المستخدم؛ النسخة ما زالت `0.9.6-beta.1` / `versionCode = 15`)
- **CI:** Run `52902252326` ✅ (`Rust Core & Stress Tests` 2m6s + `Security & Policy Gates` 24s + `Android NDK + Compose Build, Lint & Stress Test` 8m15s)
- **Commits:** `125e0df`, `f012049`
- **ما تم إنجازه:**
  - **إصلاح بصريات Liquid Glass للنوافذ المنبثقة (`WhatsNewDialog` / `UpdateSheet` / Modals) وقائمة الثلاث نقاط (`CollectionActionSheet`):**
    - `LiquidBackdrop.kt`: إضافة `computePreBlurRadiusPx` وربط `RenderEffect.createBlurEffect` الحقيقي مع `createRuntimeShaderEffect` عبر `createChainEffect` لفئتي `THICK`/`REGULAR` (بدلاً من التضبيب الحلقي 9-tap الذي كان يسبّب تشويهاً)، وقراءة `localOffset.value` دائماً مع معامل `extraOffsetY` لتتبّع موقع النوافذ المنزلقة بدقة دون بقاء مربعات مجمّدة خلفها.
    - `LiquidGlass.kt` و`LiquidGlassOverlays.kt`: تمرير `extraOffsetY = { animDragY }`، وترقية `LiquidGlassModal` و`LiquidGlassSheet` إلى خامة `GlassMaterialPreset.THICK` مع تخفيف الـ scrim وتحسين الـ fallback للأجهزة القديمة.
    - `MainActivity.kt`: مطابقة معمارية التقاط المشهد الناجحة في `StageScreen` بإضافة `rootSceneBackdrop`، ورسم `bgBackdropState.layer` داخل `backdropState` لمنع الفراغ الأسود الشفاف خلف القوائم، وإضافة `showWhatsNewModal` إلى `anyModalOpen`.
  - **تنظيم شريط شاشة الأغنية العلوي (`StageScreen.kt`):** دمج الأزرار الـ 7 المزدحمة في زر ثلاث نقاط واحد أنيق (`Icons.Rounded.MoreVert`) يفتح `LiquidGlassSheet` منسّقة ومقسمة تضم (الكلمات، الطابور، الأجهزة والبث، استوديو الصوت، الطبقة والمقام، إظهار/إخفاء فيديو الأغنية، تصدير الصوت، جودة البث، وعرض الغلاف بالحجم الكامل) مع `BackHandler` للعودة من الكلمات/الطابور إلى الغلاف.
  - **تنظيف شاشة الرئيسية (`HomeScreen.kt`) وإضافة السحب للتحديث العائم:** إزالة زر التحديث العلوي وصف اختصارات الإعدادات العلوي بالكامل، وتغليف `LazyColumn` بـ `PullToRefreshBox` مع مؤشر سهم زجاجي دائري عائم (`LiquidGlassSurface` + `computePullRefreshVisual`) يدور أثناء السحب وأثناء التحديث.
  - **إصلاح شريط التنقل السفلي في اللغة العربية (`NavigationChrome.kt`):** إضافة `resolveTabSlotFromX(..., isRtl)` وتحديث `computeDropletGeometry(..., isRtl)` واستخدام `Modifier.absoluteOffset` بحيث يتطابق اللمس والسحب والقطرة العائمة مع الأيقونات تماماً في RTL وLTR.
  - **إضافة خط عربي أنيق بأسلوب iPhone (`IBM Plex Sans Arabic`, SIL OFL 1.1):** تنزيل والتحقق من الأوزان الأربعة (`Regular`, `Medium`, `SemiBold`, `Bold`) داخل `res/font/` وتوثيقها في `NOTICE.md`، وتحديث `MystifyTypography.kt` و`MystifyTheme.kt` لاختيار الخط العربي تلقائياً بارتفاع أسطر مناسب عند تفعيل اللغة العربية.
  - **تحديث نظام اللغة وإكمال الترجمة بنسبة 100% لجميع اللغات الـ 12:** إنشاء `LocaleHelper.kt` وتطبيقه في `MainActivity` و`MystifyApplication` و`MystifyPlaybackService`، ومسح `page_cache` عند تغيير اللغة في Kotlin وRust (`nativeInit` محروس بـ `catch_unwind` + `should_clear_page_cache_on_language_change`)، وتوطين النصوص الإنجليزية المتبقية في الواجهة والموديلات والـ `StatsCardRenderer`، واستكمال **488/488 مفتاحاً** في جميع ملفات `values-*/strings.xml` الـ 11 (`ar`, `de`, `es`, `fr`, `it`, `ja`, `ko`, `pt`, `ru`, `tr`, `zh`) بصفر أخطاء وصفر BOM.
  - **الاختبارات:** إضافة `Phase9_11UxGlassRtlI18nTest.kt` (اختبارات ضغط `10,000` دورة لـ RTL وdroplet، فحص `computePreBlurRadiusPx` و`computePullRefreshVisual`، بوابة تطابق اللغات الـ 12 كاملة وصلاحية ملفات الخطوط وحارس عدم رفع الإصدار) واختبار Rust لتطهير كاش الصفحات عند تغيّر اللغة.

---

## المرحلة 9.10 — Released (`v0.9.6-beta.1` / `versionCode = 15`, Pre-release)
- **الحالة:** ✅ منشورة ومُتحقق منها (Issue `#38` مغلقة)
- **CI:** Run `52887982015` ✅ (`Rust Core & Stress Tests` 2m14s + `Security & Policy Gates` 20s + `Android NDK + Compose Build, Lint & Stress Test` 6m16s — 102/102 اختبار JVM وضغط + Android Lint)
- **Release:** Run `52889174630` ✅ — https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.6-beta.1
- **Commits:** `4a698c4`, `a7663d8`, `27bc506`
- **ما تم إنجازه:**
  - **تصدير ملفات الأغاني المحلية ومجلد الحفظ الدائم:** إنشاء `LocalExportManager.kt` مع اختيار مجلد دائم عبر SAF (`OpenDocumentTree` + صلاحية دائمة) أو `Music/Mystify` الافتراضي (`MediaStore`)، مع منتقي المجلد في `Settings → Storage` وزر حفظ في قائمة الثلاث نقاط وشاشة `StageScreen`.
  - **التحكم في قوة الزجاج (`High / Medium / Low`):** تحديث `GlassQuality` في `LiquidBackdrop.kt` و`LiquidGlass.kt` و`NavigationChrome.kt` و`LiquidGlassButtons.kt` و`LiquidGlassControls.kt` لتعطيل شيدر AGSL كلياً عند اختيار `Low` لتوفير أعلى سلاسة للأجهزة الضعيفة.
  - **زر سريع لإغلاق فيديو الأغنية + إعداد دائم:** إضافة زر `Videocam / VideocamOff` في `StageScreen.kt` مرتبط بإعداد `canvas_enabled` المحفوظ تلقائياً.
  - **إصلاح قوائم الثلاث نقاط الزجاجية والانزلاق للأسفل:** ضبط `LocalInsideContentBackdrop provides false` داخل `LiquidOverlayLayer`، واستخدام `REGULAR` preset مع تتبّع حيّ لموضع `LayoutCoordinates.positionInWindow()`، وإضافة `triggerAnimatedDismiss()` للانزلاق السلس للأسفل عند الضغط بالخارج أو السحب أو الرجوع.
  - **إيقاف واستئناف التحميلات أوفلاين + تصحيح نسبة التقدّم (`0% → 100%`):** إضافة `PAUSED` و`PausedDownloadStore` في `OfflineDownloadWorker.kt`، ودالة `computeDownloadCompletedPercent`، وتحديث `DownloadProgressRing` و`CollectionActionSheet` و`DetailScreens` و`Phase7Screens` (Downloads).
  - **زر الأغنية السابقة وتطوير أزرار Liquid Glass:** إضافة `SkipPrevious` في `MiniPlayerBar.kt` وترقية أزرار `StageScreen` و`DetailScreens` و`MiniPlayerBar` بانعكاسات لمّاعة وحالات `active` متوهجة.
  - **وضع أوفلاين حقيقي وإعادة اتصال تلقائية فورية:** إنشاء `NetworkMonitor.kt` وتطبيقه على `MainActivity.kt` و`HomeScreen.kt` و`LibraryScreen.kt` لإظهار المحتوى الجاهز بدون إنترنت فقط وإعادة التحميل تلقائياً فور عودة الاتصال.
  - **التنبيه الفوري للتحديث ونافذة ما الجديد بعد التحديث:** إضافة `UpdateExperiencePolicy` و`UpdateExperiencePrefs` في `AppUpdater.kt` ونافذة `WhatsNewDialog.kt` في `MainActivity.kt`.
  - **الاختبارات:** إضافة `Phase9_10Release096Test.kt` (متضمناً اختبار ضغط `10,000` خطوة للتقدّم التصاعدي وحرّاس المصدر).

---

## المرحلة 9.9 — Staged on `main` (Unpublished — Tailored Liquid Glass Skeletons, Desktop→Mobile Sync, Notification Dismiss Fix, Home & Search Polish)
- **الحالة:** ✅ مدمجة ومُتحقق منها على `main` (Issue `#37` مغلقة) — **بانتظار الإصدار القادم** (لم يُنشأ Release أو Tag؛ النسخة ما زالت `0.9.5-beta.1` / `versionCode = 14`)
- **CI:** Run `52880921332` ✅ (`Rust Core & Stress Tests` 2m54s + `Security & Policy Gates` 20s + `Android NDK + Compose Build, Lint & Stress Test` 7m32s)
- **Commits:** `48cb2ca`, `4f85329`, `9a9a372`
- **ما تم إنجازه:**
  - **Skeleton Loading زجاجي مخصّص لكل الصفحات:** إنشاء `LiquidGlassSkeletons.kt` مع `rememberGlassSkeletonPalette` مشترك (120fps ويحترم وضع تقليل الحركة بدون `RenderEffect` ثقيل)، وإعادة توظيفه في `HomeGlassSkeleton.kt`، واستبدال جميع مؤشرات `CircularProgressIndicator` الخاصة بالصفحات في `LibraryScreen.kt`، `SearchScreen.kt`، `DetailScreens.kt`، `Phase7Screens.kt` (Downloads, Local Files, Quick Discover, Friends, What's New)، `LyricsPanel.kt`، `ActionSheets.kt`، و`Phase8Screens.kt`.
  - **مزامنة Desktop → Mobile عند بدء التشغيل:** فك ترميز `Cluster.player_state` و`RemoteState` و`ProvidedTrack` و`spotify_image_uri_to_https` (HTTPS فقط) في `connect_wire.rs`، واستخراج وحساب موضع التشغيل الحي لـ `RemotePlaybackSnapshot` مع جلب فوري لـ `cluster` وإثراء بيانات الغلاف/العنوان بحدّ ذاكرة `64` أغنية في `connect_service.rs`، وتوجيه أوامر `seek`/`shuffle`/`repeat_*` في `cast_connect_bridge.rs`، وعرض طبقة التحكم البعيد في `lib.rs` و`MainActivity.kt` و`MiniPlayerBar.kt` و`StageScreen.kt`.
  - **إصلاح حذف الإشعار دون إعادة الأغنية للبداية:** إضافة `NotificationDismissPolicy` و`ACTION_DISMISS` و`dismissNotificationPreservingPosition()` في `MystifyPlaybackService.kt` و`MystifyColdStartHelper.kt` لإيقاف التشغيل مؤقتاً (`"pause"`) مع حفظ `positionMs` الدقيق وعدم استدعاء `"stop"` نهائياً.
  - **تحسين تخطيط شاشة Home:** إضافة `HomeSectionLayout` و`classifyHomeSectionLayout` في `HomeScreen.kt` لإلغاء الصفوف الفردية المعلّقة (عرض `1-card` كبانر زجاجي عريض، و`2-card` كشبكة عمودين متوازنة، و`3+` كرف أفقي، وتخطي الأقسام الفارغة).
  - **تحسين نتائج Search وإغلاق لوحة المفاتيح تلقائياً:** إضافة `keyboardActions` في `LiquidGlassControls.kt`، وتفعيل `ImeAction.Search` مع البحث الفوري وإخفاء الكيبورد تلقائياً عند الإرسال أو التمرير أو اختيار فلتر أو عنصر في `SearchScreen.kt`، وتنظيم النتائج (Top Result مع شارة الفئة، بطاقة Songs زجاجية مجمّعة مع زر **عرض الكل**، وشبكة عمودين للفلاتر المتخصصة).
  - **الاختبارات:** إضافة اختبارات Rust (`connect_wire.rs`, `connect_service.rs`, `lib.rs`) و`Phase9_9UxSyncNotifSkeletonTest.kt` (متضمنة اختبار ضغط `10,000` دورة وحرّاس المصدر).

---

## المرحلة 9.8 — Staged on `main` (Unpublished — Liquid Glass Bottom-Bar Optics & Droplet Fix)
- **الحالة:** ✅ مدمجة ومُتحقق منها على `main` (Issue `#36` مغلقة) — **بانتظار الإصدار القادم** (لم يُنشأ Release أو Tag؛ النسخة ما زالت `0.9.5-beta.1` / `versionCode = 14`)
- **CI:** Run `52875377016` ✅ (أخضر 100% من المحاولة الأولى عبر جميع الوظائف الثلاث!)
- **Commit:** `224e18d`
- **ما تم إصلاحه:**
  - `LiquidBackdrop.kt`: إضافة `BoundedGlassOptics` و`computeBoundedGlassOptics` وتقييد `REAL_LIQUID_GLASS_AGSL`: منع انعكاس القناة الزرقاء وتشويه الألوان (`rgbSplit` مقيّد بالبكسل `±2.2px`)، تقليل التكبير لنطاق طبيعي (`1.0..1.055`)، تقييد الانكسار (`maxSafeShift = min(halfDim * 0.26, 22px)`) و`spillReach` لمنع عكس بيانات المربعات المجاورة، وتحويل `localOffset` إلى `State<Offset>` يُقرأ في مرحلة الرسم فقط لمنع تجمّد الخلفية أثناء السحب.
  - `NavigationChrome.kt`: إضافة `computeDropletGeometry` وفصل `MystifyBottomBar` إلى طبقتين غير متداخلتين (`barSurfaceBackdrop` تلتقط الخلفية + الأيقونات + الكبسولة الساكنة، وقطرة `BLOB` صافية فوقها عند الإمساك تعكس الأيقونات والصفحة خلفها بسلاسة ومطّة طبيعية دون `scaleX/scaleY`).
  - إضافة اختبارات الوحدة والضغط (`10,000` دورة) في `Phase9_8LiquidGlassOpticsFixTest.kt`.

---

## المرحلة 9.7 — Staged on `main` (Unpublished — Upstream `v0.10.0` Parity)
- **الحالة:** ✅ مدمجة ومُتحقق منها على `main` (Issues `#33`, `#34`, `#35` مغلقة) — **بانتظار الإصدار القادم** (لم يُنشأ Release أو Tag؛ النسخة ما زالت `0.9.5-beta.1` / `versionCode = 14`)
- **CI:** Run `52872758145` ✅ (أخضر 100% من المحاولة الأولى عبر جميع الوظائف الثلاث!)
- **Commit:** `65b0258`
- **ما تم نقله وتكييفه للهاتف من `v0.10.0`:**
  - **نواة Rust والتخزين والذاكرة المؤقتة (`#33`):**
    - `proxy.rs`: إضافة `pub fn init_tls()` عبر `std::sync::Once` لضمان تهيئة `rustls::crypto::ring` قبل أي اتصال HTTP، مع اختبار `init_tls_is_idempotent`.
    - `StorageCacheManager.kt`: تفصيل **التخزين والذاكرة المؤقتة** (`audioBytes`, `coverBytes`, `pageBytes`, بالإضافة إلى `downloadsBytes` و`historyBytes` للقراءة فقط)، وحذف آمن محمي بفحص المسار القانوني يحفظ التنزيلات داخل `pinned/` دائماً، وحدّ أقصى لذاكرة الأغلفة (`50 / 100 / 250 / 500 MB`) مربوط مباشرةً بـ `MystifyApplication.kt`.
  - **جودة Liquid Glass وشكل الغلاف المربّع والإعدادات القابلة للطي (`#34`):**
    - `LiquidBackdrop.kt`: إضافة `GlassQuality` (`HIGH` / `REDUCED` / `LOW`) و`LocalGlassQuality` لتقليل التضبيب والانكسار وتخطّي الظلال في الأوضاع المنخفضة مع تمييز مفتاح كاش التأثيرات GPU.
    - `AudioStudioModels.kt`, `StageScreen.kt`, `MiniPlayerBar.kt`: إضافة شكل الغلاف **`SQUARE` (مربّع)** بجانب الدائري والحواف المستديرة.
    - `Phase8Screens.kt` & `MainActivity.kt`: إضافة `CollapsibleSettingsSection` (تفتح تلقائياً عند البحث)، وتبويب **التخزين (`STORAGE`)** مع أزرار مسح منفصلة وحدّ ذاكرة الأغلفة، ومحدّد جودة المؤثرات البصرية.
  - **استوديو المظهر والإضافات (`#35`):**
    - `CssThemeEngine.kt`: حساب تباين **WCAG 2.1** (`wcagRelativeLuminance`, `wcagContrastRatio`, `wcagContrastGrade`)، ودعم مخططات الألوان `/* @scheme Name */` وعناصر التحكم التصريحية `/* @setting ... */` (`slider`, `toggle`, `color`).
    - `Phase8Models.kt` & `Phase8Screens.kt`: مثبّت الثيمات والإضافات عبر رابط HTTPS آمن (حظر HTTP وuserInfo وlocalhost وعناوين IP الخاصة، مهلة `10s`، حد `512 KiB`، رفض HTML)، وشارة تباين حيّة في **Theme Studio**، ووحدة **Console & Inspector** في شاشة الإضافات مع أزرار **Reload** و**Clear** وسجلّات ملوّنة.
    - اختبارات الوحدة والضغط الجديدة (`10,000` دورة) في `Phase9_7Upstream0100ParityTest.kt` ونصوص EN/AR نظيفة في `values/strings.xml` و`values-ar/strings.xml`.

---

## المرحلة 9.6 — Staged on `main` (Unpublished — Upstream `v0.9.10`–`v0.9.12` Parity)
- **الحالة:** ✅ مدمجة ومُتحقق منها على `main` (Issues `#29`, `#30`, `#31`, `#32` مغلقة) — **بانتظار الإصدار القادم** (لم يُنشأ Release أو Tag؛ النسخة ما زالت `0.9.5-beta.1` / `versionCode = 14`)
- **خط الأساس السابق من Mystify الأصلي:** تم تأكيد أن آخر تحديث أصلي منقول مسبقاً هو **`v0.9.9`** (Commit `41c9ea9`).
- **CI:** Run `52870549632` ✅ (`Rust Core & Stress Tests` + `Security & Policy Gates` + `Android NDK + Compose Build, Lint & Stress Test` — 82/82 اختبار JVM/ضغط + Android Lint Security)
- **Commits:** `7af4c2b`, `6168de2`, `b1881e4`, `1025a4e`
- **ما تم نقله وتكييفه للهاتف من `v0.9.10`–`v0.9.12`:**
  - **نواة Rust والصوت والاتصال (`#29`):**
    - `soap.rs`: فرض حد `MAX_XML_BYTES` (`1 MiB`) عبر `read_bounded_xml` لحماية محلّل UPnP/DLNA XML.
    - `client.rs` & `spclient.rs` & `loader.rs`: تحليل `Retry-After` (`1..=120s`) وإعادة محاولة واحدة لـ HTTP `429` (عدا `/playplay/` وعند `wait <= 15s`)، ورفع تبريد الترخيص إلى `45s`، وتخطي التحميل المسبق في الخلفية أثناء التبريد.
    - `local.rs` & `local_files.rs` & `catalog.rs`: حفظ وسوم الملفات المحلية حتى عند غياب `n_frames`، إصلاح مدة روابط الملفات المحلية القصيرة (PR `#130`)، أولوية `local_artist` في حلقات الملفات المحلية المستوردة، ودعم `Episode`/`Chapter` داخل قوائم التشغيل عبر `parse_playlist_episode`.
    - `playback.rs` & `engine.rs` & `queue.rs` & `listening.rs` & `audio_bridge.rs`: إضافة `crossfade_now` للانتقال الفوري بالـ Crossfade عند التخطي اليدوي (`SetManualCrossfade`)، دعم المسارات المخفية (`SetHiddenTracks`) وحارس `RepeatMode::Context`، تخطي انتظار `120ms` عند فقدان المخرج تلقائياً، وتراجع تصاعدي `60/250/750ms` عند تكرار انقطاع الإخراج.
    - `cast_connect_bridge.rs`: خفض كاش أجهزة Connect إلى `5s` وإضافة `merge_connect_devices` لدمج مكبرات Web API الخاملة مع الحفاظ على `is_active`.
  - **التشغيل والأغلفة والتحديثات (`#30`):**
    - `AudioStudioModels.kt` & `AudioStudioSheet.kt`: مفتاح **تداخل الصوت عند التخطي اليدوي** (عندما يكون Crossfade > 0) ومقاطع الأغنية (**A–B Loop**: بداية A / نهاية B / تكرار / مسح).
    - `ArtworkDownloader.kt` & `StageScreen.kt`: نافذة معاينة الغلاف الزجاجية (**Artwork Lightbox**) مع حفظ الغلاف (HTTPS فقط، حظر localhost/IPs خاصة/userInfo، مهلة `10s` وحد `15 MiB`، تحقق magic bytes لـ JPEG/PNG/WEBP، `MediaStore` على API 29+ و`FileProvider` على API 26–28).
    - `MainActivity.kt`: إعادة فحص وجود إصدار Beta أحدث عند الضغط على تحميل داخل نافذة التحديث باستخدام `UpdatePolicy.parseSemVer` للانتقال مباشرةً لأحدث نسخة.
  - **المظهر والمرئيات (`#31`):**
    - `CssThemeEngine.kt`: إضافة ثيمَي **`Adwaita`** و**`Adwaita Light`** (إجمالي `14` ثيماً في المعرض).
    - `SpectrumVisualizer.kt`: دعم 4 أشكال (`BARS`, `WAVE`, `MIRROR`, `RING`) × 4 لوحات ألوان (`COVER`, `WHITE`, `RAINBOW`, `SUNSET`).
    - `MiniPlayerBar.kt` & `StageScreen.kt` & `Phase8Screens.kt`: نطاق اللون الديناميكي (`التطبيق بالكامل` / `المشغّل فقط`)، شكل الغلاف (`دائري الحواف` / `دائرة`)، وغلاف يساري ممتد بالكامل في نمط Liquid Glass الدائري الحواف.
  - **المكتبة والملفات المحلية والإحصاءات (`#32`):**
    - `PlaylistTools.kt` & `DetailScreens.kt`: تدوير فرز ثلاثي الحالات (`تصاعدي → تنازلي → افتراضي`).
    - `Phase7Models.kt` & `Phase7Screens.kt`: تبويب **مقترح لك (`FOR_YOU`)** للملفات المحلية (`buildLocalForYouMixes`)، ومخططات الإحصاءات (`آخر 7 أيام` مع خط المتوسط، `أوقات الاستماع` بدوائر تناسبية، `أيام الأسبوع` بأعمدة)، وزر **أفضل 5 / أفضل 10**.
    - إضافة اختبارات `Phase9_6Upstream0912ParityTest.kt` (8 اختبارات بينها اختبار ضغط `10,000` دورة) وتحديث اختبارَي `catalog.rs` و`Phase8ModelsTest.kt`.

---

## المرحلة 9.5 — `v0.9.5-beta.1` (سلاسة Liquid Glass، استئناف التشغيل، Ducking ناعم للإشعارات، Widget زجاجي مع Cold-Start، وضع أوفلاين كامل، وSkeleton Loading زجاجي)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions (Issues `#24`, `#25`, `#26`, `#27`, `#28` مغلقة)
- **CI:** Run `52767337793` ✅ | **Release:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.5-beta.1 (Run `52768913091` ✅ — توفير Delta `84.7%` release / `96.7%` debug)
- **Commit:** `371ba1d`
- **ما تم تنفيذه:**
  - **تحسين أداء وسلاسة Liquid Glass بدون التأثير على التصميم (`#24`):**
    - تقليص `sampleBlurredBg` في `REAL_LIQUID_GLASS_AGSL` من 17-tap إلى 9-tap dual-ring disk، واستخدام عينات `sampleBg` الحادة لقناتَي R/B على الحافة (توفير ~5× من قراءات النسيج مع تشتت لوني أحدّ).
    - إضافة `GlassEffectCacheKey` و`buildGlassEffectCacheKey` لإعادة استخدام `RenderEffect` في `RealLiquidGlassBackdropLayer`، واستبدال `localOffset` بـ `OffsetRef` لمنع عواصف إعادة التركيب أثناء السحب والتمرير.
    - تحويل `liquidOuterShadow` إلى `drawWithCache`، وتخزين `rimBrush`/`shadowColor` عبر `remember` في `LiquidGlass.kt`.
    - تحويل سحب `LiquidGlassSheet` إلى `graphicsLayer { translationY = ... }` وإزالة `animateDpAsState` للتضبيب الكامل للشاشة في `MainActivity.kt` و`StageScreen.kt`.
  - **حفظ واستئناف آخر أغنية وقائمة وتشغيل أوفلاين (`#25`, `#28`):**
    - إنشاء `PlaybackStateStore.kt` (`SavedPlaybackState` + `PlaybackStateStore` + `AuthProfileCache` لبيانات العرض فقط دون أي أسرار).
    - إضافة `AuthSession::from_stored_offline` و`CachedAccountProfile` (`cached_profile.json`) وجعل `nativeRestoreSession` فوريًا ويعمل 100% أوفلاين مع تحديث صامت بالخلفية عند عودة الإنترنت، وفحص `OfflineManifest` في `nativePlayTrackUri`، وإضافة `nativeResumeSavedPlayback` المحروس بـ `catch_unwind`.
  - **خفض الصوت بنعومة عند الإشعارات (`#26`):**
    - تحديث `AudioFocusStateMachine.onFocusChange` لتمرير `isVoiceCallOrRingtone` بحيث تقوم الإشعارات والتنبيهات بـ Duck ناعم عبر `computeVolumeRampSteps` دون إيقاف الأغنية، بينما تبقى المكالمات وفقدان التركيز الدائم يوقفان التشغيل.
    - إضافة `setWillPauseWhenDucked(false)` و`setAcceptsDelayedFocusGain(true)` وحارس watchdog لمدة `5.5s` لاستعادة الصوت بنعومة.
  - **Widget زجاجي حقيقي وتشغيل عند إغلاق التطبيق بالكامل (`#27`):**
    - إعادة تصميم `widget_glass_bg.xml` و`widget_glass_btn.xml` و`widget_play_circle.xml` و`widget_art_frame.xml` وأيقونات vector جديدة مع عرض غلاف الأغنية الدائري (محفوظ محلياً بـ `cacheDir/widget_art.png` بحجم `160×160`).
    - إنشاء `MystifyColdStartHelper.kt` وربطه بـ `MystifyMediaActionReceiver.kt` لتهيئة الجلسة واستئناف آخر أغنية/قائمة حتى عند إغلاق التطبيق تماماً.
  - **فتح فوري وSkeleton Loading زجاجي لـ Home (`#28`):**
    - إنشاء `HomeGlassSkeleton.kt` (محاكاة زجاجية متلألئة لشبكة Quick Access والرفوف بسرعة 120fps) واستبدال مؤشر التحميل العادي بها في `HomeScreen.kt`، مع بطاقة أوفلاين ودّية للانتقال السريع إلى التنزيلات والملفات المحلية.
    - إضافة اختبارات `Phase9_5PerfOfflineWidgetTest.kt` و3 اختبارات وحدة في Rust.

---

## المرحلة 9.4 — `v0.9.4-beta.1` (إصلاح انهيار Account، استجابة فورية للتشغيل والأزرار، حلقة التقدم، إعادة تنظيم الإعدادات، تطهير المصطلحات التقنية، وتطابق Liquid Glass الكامل)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions (Issues `#17`, `#18`, `#19`, `#20`, `#21`, `#22`, `#23` مغلقة)
- **CI:** Run `52754766431` ✅ | **Release:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.4-beta.1 (Run `52756036242` ✅ — توفير Delta `84.8%` release / `96.8%` debug)
- **Commits:** `12eb2a0` (`#17`), `4e01136` (`#18`), `e3a2678` & `7bbbd20` (`#19`), `2a93a09`, `9ac0781`, `8f413be` (`#20`–`#23`)
- **ما تم تنفيذه في إصلاحات `v0.9.4-beta.1` (`#20`–`#23`):**
  - **إصلاح انهيار تبويب Account وعاصفة إعادة الرسم (`#20`):**
    - فصل `MystifyBackground(Modifier.liquidBackdropSource(bgBackdropState)) {}` كطبقة شقيقة فارغة خلف `BoxWithConstraints` في `MainActivity.kt` (منع استدعاء `drawLayer` أثناء تسجيل نفس `GraphicsLayer` على الأب).
    - إضافة حارس منع التداخل `isRecording` وعلم `hasRecorded` لمرة واحدة في `LiquidBackdrop.kt` (بدلاً من `frameTick++` المستمر)، وإضافة `canDrawBackdropLayer(...)` وحماية الأبعاد `<= 1f`.
  - **تسريع بدء التشغيل الأولي وإزالة تأخير زر التشغيل/الإيقاف (`#21`):**
    - تفعيل `SpClient::warm_up()` غير المتزامن في `build_active_auth_payload`، والبحث في `auth.track_index` أولاً داخل `nativePlayTrackUri` (محروس بـ `catch_unwind`).
    - رفع `worker_threads` في `loader.rs` إلى `2` وخفض `START_BYTES` في `growing.rs` إلى `32 * 1024`.
    - إضافة `applyOptimisticPlayerCommand(...)` و`dispatchPlayerCommand(...)` مع تحديث فوري للحالة ومزامنة `playerSnapshot()` بعد `40ms` وتكثيف التحديث إلى `250ms` أثناء العرض/التشغيل/التحميل.
  - **وضوح حالات التفعيل وحلقة التقدم الدائرية والنسبة المتبقية المتسقة (`#22`):**
    - إضافة `computeRemainingDownloadPercent(done, total, fraction)` الموحّدة بين الزر الدائري واللافتة وقائمة الـ 3 نقاط.
    - ترقية `MystifyIconButton` (`isModeToggle`) بحواف وتوهج ونقطة سفلية واضحة عند التفعيل، وترقية `DownloadProgressRing` بسمك `3.4.dp` متحرك وشارة `%` المتبقية ولون `success` واضح عند الاكتمال.
    - ربط حالات `isPlaying` و`isShuffleActive` الفعلية داخل `DetailScreens.kt` وعرض النسبة المتبقية وشريط التقدم داخل `CollectionActionSheet.kt`.
  - **إعادة تنظيم الإعدادات والحساب وتطهير التطبيق من المصطلحات التقنية (`#23`):**
    - تبسيط `AccountHubScreen.kt` (الملف الشخصي، اختصارات المكتبة، وقائمة الإعدادات والمظهر والإضافات والتحديثات) دون بطاقة التشخيص أو التكرار.
    - إعادة تنظيم `SettingsHubScreen` في 6 تبويبات نظيفة (`الكل`، `المظهر`، `الصوت`، `الاتصال والإضافات`، `اللغة`، `حول التطبيق`) مع إتاحة جودة البث واختيار نمط الواجهة وإخفاء تقارير المشاكل إلا عند وجودها.
    - إزالة المصطلحات التقنية وملاحظات التطوير (`PlayPlay v5`, `Keystore`, `Rust Core`, `JNI`, `AAudio`, `WSOLA`, `LUFS`, `FFT`, `Preamp`, `Binary Delta`, `GitHub Releases`, `APK`, `Beta Channel Lock`, `cached_badge`, `· RTL`) من الواجهة وملفات `values/strings.xml` و`values-ar/strings.xml`.
    - إضافة اختبارات `Phase9_4FixesRegressionTest.kt` (بما فيها اختبار ضغط `10,000` دورة).
- **تطابق Liquid Glass الكامل المشمول أيضاً في هذا الإصدار (`#17`, `#18`, `#19`):**
  - **مكتبة `rust-glass` الكاملة ونوافذ In-Window Overlays (`#17`):**
    - ترقية `GlassMaterialPreset` و`REAL_LIQUID_GLASS_AGSL` و`RealGlassConfig` بدعم `magnify` و`sideways` ونواة ضبابية 17-tap ثابتة التكلفة، وفرض قاعدة `glass-on-glass` عبر `LocalInsideGlassSurface`.
    - إنشاء `LiquidGlassControls.kt`: دوال الفيزياء المختبرة (`rubberBandOffset`، `computeDropletThumbScale`، `resolveSliderFraction`) ومكوّنات `LiquidGlassSlider` (`LENS`)، `LiquidGlassToggle` (`LENS`)، `LiquidGlassSegmented` (`LENS`)، `LiquidGlassTextField`، `MystifyIconButton`، `MystifyPlayButton`، `DownloadProgressRing`، و`NowPlayingBars`.
    - إنشاء `LiquidGlassOverlays.kt`: `LiquidOverlayHostState` و`LiquidGlassModal` و`LiquidGlassSheet` (مع سحب للإغلاق و`rubber_band` للأعلى) و`LiquidGlassToastOverlay` / `LiquidToastHostState`.
    - إضافة اختبارات `Phase9_4LiquidGlassParityTest.kt` (ضغط 10,000 دورة لـ `rubberBandOffset`، حفظ المساحة لـ `LENS`، واختبار دورة حياة الـ Overlays وToasts).
  - **ترقية `StageScreen` و`DetailScreens` و`LyricsPanel` والقوائم (`#18`):**
    - تركيب `stageBgBackdrop` و`stageSceneBackdrop` و`stageOverlayHost` داخل `StageScreen.kt` (انكسار حقيقي لـ Canvas/الخلفية وغلاف الأغنية) مع `LiquidGlassSlider` للـ Seek والصوت و`MystifyIconButton`/`MystifyPlayButton`/`LiquidGlassModal`.
    - تركيب `detailBackdrop` وشريط `BackHeaderBar` عائم زجاجي في `DetailScreens.kt` مع `DownloadProgressRing` و`LiquidGlassTextField` و`LiquidGlassModal` و`SquircleShape` و`LocalLiquidToastHost`.
    - ترقية `ActionSheets.kt` (`NowPlayingBars` في `TrackRowItem` و`LiquidGlassSheet`/`LiquidGlassModal`/`LiquidGlassTextField`) و`CollectionActionSheet.kt` و`LyricsPanel.kt`.
  - **إكمال التطابق على باقي الشاشات الداخلية (`#19`):**
    - ربط `rootOverlayHost` و`rootToastHost` و`LiquidOverlayLayer` و`LiquidGlassToastOverlay` في `MainActivity.kt` مع تضبيب الخلفية.
    - إزالة جميع مكونات Material 3 الخام (`Slider`, `Switch`, `OutlinedTextField`, `AlertDialog`, `ModalBottomSheet`, `TextButton`, `OutlinedTextFieldDefaults`) والألوان الثابتة `Color(0xFFFF83AC)` عبر `AudioStudioSheet`, `PitchKeyPopup`, `UpdateSheet`, `AdaptiveLayout`, `HomeScreen`, `SearchScreen`, `LibraryScreen`, `AccountHubScreen`, `Phase7Screens`, `Phase8Screens`, و`LoginScreen` وتحويل `RoundedCornerShape` الرقمية إلى `SquircleShape`.

---

## المرحلة 9.3 — `v0.9.3-beta.1` (Spotify Connect الحي، إعادة ظهور الإشعار، نسخة `release` الموقَّعة، و`rust-glass` الحقيقي الكامل)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions (Issues `#13`, `#14`, `#15`, `#16`)
- **CI:** Run `52658064867` ✅ | **Release:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.3-beta.1 (Run `52659054063` ✅ — توفير Delta `92.9%` release / `96.3%` debug)
- **ما تم تنفيذه:**
  - **مزامنة Spotify Connect ثنائية الاتجاه (`#13`):**
    - إنشاء `rust/crates/mystify-android/src/connect_wire.rs` (ترميز/فك ترميز protobuf نقي مطابق لـ `wire.proto` مع `from_gid` وحماية gzip bomb حتى `2 MiB`).
    - إنشاء `rust/crates/mystify-android/src/connect_service.rs` (اتصال `wss://dealer.g2.spotify.com` دائم وcancel-safe مع `ConnectHttp` المعزول كـ `Send + Sync`، ونشر حالة `Mystify Android` كجهاز `SMARTPHONE` حقيقي عبر `PUT connect-state/v1/devices/<id>`، واستقبال أوامر التحكم/النقل البعيد، والحفاظ على خصوصية الملفات المحلية، وقراءة قائمة الأجهزة الحية فوراً دون استدعاءات إضافية).
    - ربط `ConnectHandle` بدورة حياة `ActiveAuth` (`lib.rs`) و`cast_connect_bridge.rs`.
  - **إصلاح إعادة ظهور الإشعار بعد الإيقاف والمسح ثم التشغيل (`#14`):**
    - إضافة `NotificationLifecyclePolicy` و`isRunning` و`ensureActiveForPlayback` و`onAppPlaybackStarted` في `MystifyPlaybackService.kt`.
    - إزالة علم `serviceStarted` العالق في `MainActivity.kt` وربط كل مسارات التشغيل/الاستئناف/التخطي (`MiniPlayerBar`، `StageScreen`، `ExpandedNowPlayingPane`، والقوائم).
  - **توقيع نسخة `release` الرسمية السريعة (`#15`):**
    - رفع الإصدار إلى `0.9.3-beta.1` (`versionCode = 12`)، وتطبيق `signingConfigs.betaStable` على `buildTypes.release` و`debug`.
    - تحديث `.github/workflows/release.yml` لنشر `Mystify-Android-0.9.3-beta.1-release.apk` الموقَّعة وباتشات `.delta` المحقّقة للنسختين معاً، وتحديث `AppUpdater.kt` لاختيار نسخة `release` / `releaseUnsigned` / `debug` بدقة.
  - **ترقية محرك Liquid Glass الحقيقي (`vendor/rust-glass`) ومهارات Mystify الـ 21 (`#16`):**
    - فصل قنوات التقاط الخلفية غير التكرارية (`LocalBackgroundBackdrop` و`LocalLiquidBackdrop` و`LocalInsideContentBackdrop`) في `LiquidBackdrop.kt`.
    - ضبط مقاييس AGSL وفق `density` الفعلية، وإزالة الـ pre-blur الذي كان يُضعف نقاء الحافة لصالح **depth-adaptive interior blur** (حافة انكسار حادة + ضبابية داخلية ناعمة)، وإضافة `light_spill` و`corner_dispersion` والظل الخارجي النقي `liquidOuterShadow` (`ClipOp.Difference`).
    - تفعيل الانكسار الحقيقي في `LoginScreen.kt` (مع دخول متدرج `100ms`)، وفي `LiquidGlassSurface` افتراضياً، وحبة `BLOB` الحقيقية في `NavigationChrome.kt`.
    - إنشاء `LiquidGlassButtons.kt` (`MystifyGlassButton`، `ContextualIconSwap`، `mystifyCoverOutline`)، وتطبيق رموز الألوان الدلالية (`success`, `danger`, `warning`, `scrim`) في `MystifyColors.kt` وتنظيف 8 ملفات واجهة، وضبط أنصاف الأقطار متحدة المركز في `UpdateSheet.kt`.
    - إضافة اختبارات `Phase9_3ZeroRegressionTest.kt` واختبارات Rust في `connect_wire.rs` و`connect_service.rs`.

---

## المرحلة 9.2 — `v0.9.2-beta.1` (التوقيع الدائم، Real-Backdrop Liquid Glass، إصلاح Connect 429، الإشعارات/الـ Widget/AudioFocus، وسلاسة Home)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions (Issues `#9`, `#10`, `#11`, `#12`)
- **ما تم تنفيذه:**
  - **مفتاح التوقيع الدائم وحل تعارض التثبيت (`#9`):**
    - توليد ورفع مفتاح `PKCS12` دائم (`CN=Mystify Android Beta`) إلى GitHub Actions Secrets (`MYSTIFY_KEYSTORE_BASE64`, `MYSTIFY_KEYSTORE_PASSWORD`, `MYSTIFY_KEY_ALIAS`, `MYSTIFY_KEY_PASSWORD`) بدون حفظه في المستودع مع حذف تلقائي بعد كل بناء (`if: always()`).
    - إضافة `signingConfigs.betaStable` في `android/app/build.gradle.kts` (`versionCode = 11` / `0.9.2-beta.1`) وفحص `checkSigningCompatibility` / `certificatesMatch` في `AppUpdater.kt`، وتعتيم/تضبيب نافذة التحديث `UpdateSheet.kt` لمنع تداخل النص الخلفي.
  - **محرك Real-Backdrop `vendor/rust-glass` Liquid Glass وتصميم Home (`#10`):**
    - إنشاء `LiquidBackdrop.kt` (`RenderEffect.createChainEffect` + `REAL_LIQUID_GLASS_AGSL` مع `uniform shader backdrop` الحقيقي والانكسار والتشتت اللوني `RGB` وضغط الإضاءة `face_lo..face_hi` و`glow`).
    - إزالة `.shadow(...)` من الأسطح الزجاجية الشفافة للقضاء التام على المربع الداكن الداخلي، وتفعيل الانكسار الحقيقي في `MiniPlayerBar` و`MystifyBottomBar` و`UndoBanner`.
    - ترقية `MystifyBottomBar` إلى حبة **Liquid BLOB** قابلة للسحب والضغط مع تمدد وتوهج وتتبع لإصبع المستخدم وفق `tab_bar.rs`، وتضبيب الخلفية `14.dp` عند فتح أي نافذة.
    - إضافة شبكة **Quick Access** الثنائية (`shouldRenderAsQuickAccessGrid`) في `HomeScreen.kt`.
  - **إصلاح `Spotify Connect HTTP 429` (`#11`):**
    - إضافة `ApiClient::dealer_connection_id()` عبر مصافحة TLS WebSocket (`reqwest::Response::upgrade()`) في `client.rs` (بدون أي crates خارجية إضافية).
    - ترقية `cast_connect_bridge.rs` لاستخدام `spclient.wg.spotify.com/connect-state/v1` مباشرة مع كاش `Dealer Connection ID` (8 دقائق) وكاش الأجهزة (15 ثانية) وحماية `429 backoff` (45 ثانية) ورسائل خطأ واضحة.
  - **إصلاح الإشعارات والـ Widget وAudioFocus وسلاسة Home (`#12`):**
    - إنشاء `MystifyMediaActionReceiver.kt` (`exported="false"`, `goAsync()`) واستخدام `PendingIntent.getBroadcast` لكل أزرار الإشعار والـ Widget لضمان استجابة فورية حتى في الخلفية على Android 12–15.
    - إعادة هيكلة `MystifyPlaybackService.kt`: آلة حالة `AudioFocusStateMachine` نقية تمنع تضاعف خفض الصوت مع watchdog أمان لإعادة الصوت، إزالة `requestFocus()` من حلقة المزامنة، تحديث متفائل فوري `< 50ms`، `IPC diffing`، وإزالة الإشعار تلقائياً عند إغلاق التطبيق (`onTaskRemoved`) أو السحب (`STOP_FOREGROUND_DETACH` + `deleteIntent`).
    - إضافة `@Immutable` لنماذج الكتالوج والتشغيل مع تصغير صور Coil (`360×360` / `168×168`) و`contentType` في `HomeScreen.kt` و`ActionSheets.kt` واختبارات `Phase9_2ZeroRegressionTest.kt`.
- **ملاحظة ترقية لمرة واحدة:** لأن الإصدارات السابقة (`0.9.0` / `0.9.1`) وُقِّعت بمفتاح GitHub Actions مؤقت، فإن الترقية إلى `0.9.2-beta.1` تتطلب حذف التطبيق القديم مرة واحدة ثم تثبيت `v0.9.2-beta.1`؛ بعد ذلك ستُثبَّت جميع تحديثات **Binary Delta** المستقبلية مباشرةً فوق التطبيق دون حذف.

---

## المرحلة 9.1 — `v0.9.1-beta.1` (Liquid Glass المطابق لـ `rust-glass`، حركة الكلمات، قائمة Liked Songs، وميزات Mystify `v0.9.9`)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions (Issues `#5`, `#6`, `#7`, `#8`)
- **CI:** Run `52639358933` ✅ | **Release:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.9.1-beta.1 (Run `52640714855` ✅ — توفير Delta `96.3%` debug / `83.3%` release-unsigned)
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
