# Mystify Android — Progress Tracker

## الحالة الحالية
- **المرحلة المكتملة:** المرحلة 5 (`v0.5.0-alpha.1` — Alpha) ✅
- **المستودع العام:** https://github.com/ABDO-TECK/Mystify-Android
- **إصدار المرحلة 5:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.5.0-alpha.1 (`Pre-release`)
- **حالة CI:** ✅ أخضر (`Rust Core Tests` 2m25s + `Android NDK + Compose Build & Test` 2m25s — Run `52606668361`)
- **حالة Release:** ✅ منشور (`Mystify-Android-0.5.0-alpha.1-debug.apk` 78.0 MiB, `Mystify-Android-0.5.0-alpha.1-release-unsigned.apk` 72.1 MiB, `SHA256SUMS.txt` — Run `52606677873`)
- **حالة التزامن المحلي / GitHub:** متزامن بالكامل مع الفرع `main`

---

## المرحلة 5 — `v0.5.0-alpha.1` (الكلمات المتزامنة، القراءات المحلية دون اتصال، وSpotify Canvas)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions
- **ما تم تنفيذه:**
  - إنشاء `lyrics_bridge.rs` في `mystify-android`: تحويل إزاحات المقاطع والفوريغانا من UTF-8 إلى UTF-16 بأمان، حساب القراءات الصوتية محلياً دون اتصال (اليابانية Furigana/Romaji، الكورية Hangul، الصينية Pinyin)، وكاش قرص للكلمات بسقف **16 MiB LRU** مرتبط بـ `CORE_VERSION`.
  - إنشاء `canvas_bridge.rs` في `mystify-android`: جلب بيانات **Spotify Canvas** وحفظ مقاطع الفيديو/الصور محلياً بسقف **32 MiB LRU** مع بديل رابط بعيد عند تعذّر التنزيل.
  - إضافة 3 دوال JNI جديدة (`nativeLoadLyrics`, `nativeComputeReadings`, `nativeLoadCanvas`) وتحديث `engine_info()` ورفع الإصدار إلى `0.5.0-alpha.1`.
  - إضافة `LyricsCanvasModels.kt` ومغلّفات `MystifyNative` ودوال البحث الثنائي وتدرّج الكاريوكي وتقطيع Furigana الآمن وتنسيق إزاحة التوقيت.
  - بناء `CanvasBackdrop.kt` (تشغيل حلقات MP4/WebM عبر `MediaPlayer` + `TextureView` مع `center-crop` وبديل Coil للصورة/GIF) و`LyricsPanel.kt` (استكمال 60fps، إزاحة التوقيت `-5s..+5s`، أزرار Furigana/Romanization، RTL، نقر للانتقال، تمرير تلقائي ذكي وزر Sync).
  - ترقية `StageScreen.kt` إلى 3 أوضاع (`COVER` / `LYRICS` / `QUEUE`) مع خلفية Canvas وشريط تحكم مصغّر داخل الكلمات، وإضافة مفتاح **Spotify Canvas** في `AccountHubScreen.kt` وحفظ التفضيلات وإزاحة التوقيت لكل أغنية في `MainActivity.kt`.
  - إضافة اختبارات `LyricsCanvasModelsTest.kt` واختبارات Rust في `lyrics_bridge.rs` و`canvas_bridge.rs` وتحديث الترجمات الإنجليزية والعربية.
- **أين توقفنا:** انتهينا بالكامل من المرحلة 5 ونُشر إصدار `v0.5.0-alpha.1` (`Pre-release`)، والنسخة المحلية متزامنة بالكامل مع `origin/main` على GitHub.
- **الخطوة القادمة:** **المرحلة 6 (`v0.6.0-alpha.1`)** — المعادل الصوتي 6/12 نطاق (**EQ**)، المصور الحي (**FFT Visualizer**)، مبدّل الطبقة (**Pitch Shifter**)، المؤثرات الـ 8، بروفايلات EQ لكل جهاز، مؤقت النوم، ومحرر انتقالات **Mix**.

---

## المرحلة 4 — `v0.4.0-alpha.1` (التصفح الكامل، صفحات التفاصيل، القوائم السياقية، Undo لمدة 30 ثانية، كاش القرص، ولون الغلاف الديناميكي)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions (من المحاولة الأولى)
- **CI:** Run `52602523327` ✅
- **Release:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.4.0-alpha.1 (Run `52602535515` ✅)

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
