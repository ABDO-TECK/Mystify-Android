# Mystify Android — Progress Tracker

## الحالة الحالية
- **المرحلة المكتملة:** المرحلة 3 (`v0.3.0-alpha.1` — Alpha) ✅
- **المستودع العام:** https://github.com/ABDO-TECK/Mystify-Android
- **إصدار المرحلة 3:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.3.0-alpha.1 (`Pre-release`)
- **حالة CI:** ✅ أخضر (`Rust Core Tests` + `Android NDK + Compose Build & Test` — Run `52598920815`)
- **حالة Release:** ✅ منشور (`Mystify-Android-0.3.0-alpha.1-debug.apk`, `Mystify-Android-0.3.0-alpha.1-release-unsigned.apk`, `SHA256SUMS.txt` — Run `52598944371`)
- **حالة التزامن المحلي / GitHub:** متزامن بالكامل مع الفرع `main`

---

## المرحلة 3 — `v0.3.0-alpha.1` (خرج AAudio الأصلي، `mystify-player`، `MediaSessionService`، Mini-Player وStage)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions
- **ما تم تنفيذه:**
  - بناء مخرج الصوت الأصلي على Android (**AAudio API 26+**) عبر `rust/crates/mystify-audio/src/android_aaudio.rs` بربط مباشر بـ `libaaudio.so` وحماية FFI ضد أي Panic وتحرير آمن للذاكرة.
  - تفعيل `playback::Player` على Android وتمرير `--platform 26` إلى `cargo ndk` في مسارَي CI وRelease.
  - نقل `crates/mystify-player` بالكامل إلى مساحة عمل `rust/`.
  - ربط `mystify-player` داخل `mystify-android`: لقطة حالة التشغيل الحية (`nativePlayerSnapshot`)، تحميل وتشغيل **Liked Songs** مع السياق الكامل، تشغيل أي `spotify:track:...`، جميع أوامر النقل والطابور، واختيار جودة البث (`AudioQuality`: Automatic → Lossless FLAC).
  - إنشاء خدمة الخلفية `MystifyPlaybackService.kt` (`MediaSessionCompat`, إشعار `MediaStyle` بأزرار السابق/تشغيل/التالي، `AudioFocus` مع خفض الصوت عند التنبيهات، وإيقاف تلقائي عند فصل السماعة `ACTION_AUDIO_BECOMING_NOISY`).
  - بناء `MiniPlayerBar.kt` و`StageScreen.kt` (غلاف متفاعل بالنبض، شريط تقديم تفاعلي، Shuffle/Repeat، شريط صوت، منتقي الجودة، ولوحة الطابور القادم) وتحديث `AccountHubScreen.kt` و`MainActivity.kt` مع دعم زر الرجوع `BackHandler`.
  - إضافة اختبارات `CoreModelsTest.kt` واختبارات `mystify-android` الجديدة لـ `PlayerSnapshotJson` و`AudioQuality`.
- **أين توقفنا:** انتهينا بالكامل من المرحلة 3. النسخة المحلية متزامنة مع `origin/main` على GitHub. التطبيق الآن يدعم التشغيل الصوتي الحقيقي عبر **AAudio** وإدارة الطابور والتحكم في الخلفية وإشعار الوسائط وشاشة القفل ووضع ملء الشاشة.
- **الخطوة القادمة:** **المرحلة 4 (`v0.4.0-alpha.1`)** — الصفحات الأساسية الكاملة (الرئيسية، البحث، المكتبة، الألبومات، الفنانين، القوائم، البودكاست)، القوائم السياقية، Undo لمدة 30 ثانية، كاش الصفحات والأغلفة، وDynamic Cover Accent.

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
