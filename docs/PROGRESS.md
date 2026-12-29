# Mystify Android — Progress Tracker

## الحالة الحالية
- **المرحلة المكتملة:** المرحلة 4 (`v0.4.0-alpha.1` — Alpha) ✅
- **المستودع العام:** https://github.com/ABDO-TECK/Mystify-Android
- **إصدار المرحلة 4:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.4.0-alpha.1 (`Pre-release`)
- **حالة CI:** ✅ أخضر (`Rust Core Tests` 2m31s + `Android NDK + Compose Build & Test` 2m54s — Run `52602523327`)
- **حالة Release:** ✅ منشور (`Mystify-Android-0.4.0-alpha.1-debug.apk` 73.2 MiB, `Mystify-Android-0.4.0-alpha.1-release-unsigned.apk` 67.3 MiB, `SHA256SUMS.txt` — Run `52602535515`)
- **حالة التزامن المحلي / GitHub:** متزامن بالكامل مع الفرع `main`

---

## المرحلة 4 — `v0.4.0-alpha.1` (التصفح الكامل، صفحات التفاصيل، القوائم السياقية، Undo لمدة 30 ثانية، كاش القرص، ولون الغلاف الديناميكي)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions (من المحاولة الأولى)
- **ما تم تنفيذه:**
  - بناء كاش صفحات JSON في Rust (`page_cache.rs`) معزول لكل حساب ومرتبط بـ `CORE_VERSION` وبكتابة ذرية وسقف 24 MiB LRU.
  - إنشاء محولات JSON (`catalog_bridge.rs`) وإضافة 14 دالة JNI جديدة في `mystify-android`: الرئيسية، البحث، المكتبة، الألبوم، القائمة (مع Liked Songs وصلاحية الملكية)، الفنان، البودكاست، تشغيل السياق، الإضافة للطابور، فحص/تبديل الحفظ والمتابعة، الإضافة/الإزالة من القوائم، وإنشاء قوائم جديدة.
  - إضافة `MystifyApplication.kt` لضبط Coil بذاكرة قرص 100 MiB (`cacheDir/cover_cache`) وذاكرة RAM بنسبة 25%.
  - إضافة `deriveReadableAccent()` في `MystifyColors.kt` وتمرير `dynamicAccentColor` إلى `MystifyTheme` لتلوين الواجهة والتوهج من غلاف المقطع الحالي مع مفتاح تشغيل/إيقاف في شاشة الحساب.
  - بناء شريط التنقل السفلي (`MystifyBottomBar`) وشريط التراجع (`UndoBanner` بعدّ تنازلي 30 ثانية) وقوائم الإجراءات السياقية (`TrackContextMenuSheet`, `SaveToPlaylistSheet`, `CreatePlaylistDialog`).
  - بناء الشاشات الكاملة: `HomeScreen` (Stale-while-revalidate)، `SearchScreen` (debounce 450ms + فلاتر)، `LibraryScreen` (فلاتر + شارات التثبيت + إنشاء قائمة)، وصفحات التفاصيل (`Album`, `Playlist`, `Artist`, `Show`) مع تدرج لوني علوي من الغلاف وتحديثات تفاؤلية مع التراجع التلقائي عند الفشل.
  - إضافة اختبارات `CatalogModelsTest.kt` واختبارات Rust لـ `page_cache.rs` و`catalog_bridge.rs`.
- **أين توقفنا:** انتهينا بالكامل من المرحلة 4 ونُشر إصدار `v0.4.0-alpha.1` (`Pre-release`)، والنسخة المحلية متزامنة بالكامل مع `origin/main` على GitHub.
- **الخطوة القادمة:** **المرحلة 5 (`v0.5.0-alpha.1`)** — الكلمات المتزامنة (Synced Lyrics)، القراءات المحلية للغة (Japanese/Chinese/Korean offline romanization)، وفيديوهات/خلفيات Canvas.

---

## المرحلة 3 — `v0.3.0-alpha.1` (خرج AAudio الأصلي، `mystify-player`، `MediaSessionService`، Mini-Player وStage)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions
- **CI:** Run `52598920815` ✅
- **Release:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.3.0-alpha.1 (Run `52598944371` ✅)

---

## المرحلة 2 — `v0.2.0-alpha.1` (النواة المشتركة، PlayPlay v5، تشفير Keystore، وتسجيل الدخول)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions
- **CI:** Run `52593003689` ✅
- **Release:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.2.0-alpha.1 (Run `52593022460` ✅)

---

## المرحلة 1 — `v0.1.0-alpha.1` (التأسيس، الهوية البصرية، JNI Core، وCI/CD)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions
- **CI:** Run `52587282227` ✅
- **Release:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.1.0-alpha.1 (Run `52587303478` ✅)
