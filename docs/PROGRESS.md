# Mystify Android — Progress Tracker

## الحالة الحالية
- **المرحلة المكتملة:** المرحلة 2 (`v0.2.0-alpha.1` — Alpha) ✅
- **المستودع العام:** https://github.com/ABDO-TECK/Mystify-Android
- **إصدار المرحلة 2:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.2.0-alpha.1 (`Pre-release`)
- **حالة CI:** ✅ أخضر (`Rust Core Tests` + `Android NDK + Compose Build & Test` — Run `52593003689`)
- **حالة Release:** ✅ منشور (`Mystify-Android-0.2.0-alpha.1-debug.apk`, `Mystify-Android-0.2.0-alpha.1-release-unsigned.apk`, `SHA256SUMS.txt` — Run `52593022460`)
- **حالة التزامن المحلي / GitHub:** متزامن بالكامل مع الفرع `main`

---

## المرحلة 2 — `v0.2.0-alpha.1` (النواة المشتركة، PlayPlay v5، تشفير Keystore، وتسجيل الدخول)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions
- **ما تم تنفيذه:**
  - نقل `mystify-proto` و`mystify-core` و`mystify-audio` و`vendor/symphonia-codec-vorbis` إلى مساحة عمل `rust/` مع جميع الأصول الثنائية الـ 22 (`PlayPlay v5`, `readings`, `cast`, `audio testdata`).
  - تحويل اتصالات الشبكة إلى `rustls-tls-webpki-roots` الخالص بدون أي اعتماد على OpenSSL.
  - إضافة `user_data::set_data_dir(...)` لحقن `Context.filesDir` من Android.
  - إضافة وحدة تشفير `login/android_crypto.rs` (AES-256-GCM مع ترحيل تلقائي للملفات القديمة) مرتبطة بمفتاح محمي داخل **Android Keystore** (`KeystoreManager.kt`).
  - بناء جسر JNI الكامل (`mystify-android`) لتشغيل المصادقة بـ **OAuth 2.0 Device Code Flow**، حفظ واستعادة الجلسة، إعدادات البروكسي (`Auto`, `Off`, `HTTP`, `SOCKS4`, `SOCKS5`)، وفحص **PlayPlay v5**.
  - بناء شاشة تسجيل الدخول والإقران ونموذج البروكسي (`LoginScreen.kt`) ولوحة الحساب وفحص النواة (`AccountHubScreen.kt`) بهوية Liquid Glass وMystify Flat مع حفظ اختيار الثيم تلقائياً.
  - إضافة اختبارات الوحدة `CoreModelsTest.kt` واختبارات `android_crypto` و`playplay_v5_self_test_passes`.
  - التحقق من نجاح البناء والاختبار على GitHub Actions (`CI 52593003689` و`Release 52593022460`) بعد إصلاح `Zeroizing<Vec<u8>>` في `android_crypto.rs` وتوقيع `ImageSet::best_url()` في `mystify-android`.
- **أين توقفنا:** انتهينا بالكامل من المرحلة 2. النسخة المحلية متزامنة مع `origin/main` على GitHub. التطبيق الآن يدعم تسجيل الدخول الحقيقي لحساب Spotify عبر Device Code، حفظ الجلسة مشفرة داخل Android Keystore، إعداد البروكسي، والتحقق المباشر من محرك PlayPlay v5 على معالج الهاتف.
- **الخطوة القادمة:** **المرحلة 3 (`v0.3.0-alpha.1`)** — خرج الصوت الأصلي على Android (Oboe/AAudio)، نقل `mystify-player`، خدمة `MediaSessionService` للتشغيل في الخلفية وإشعار الوسائط وشاشة القفل، وشريط التشغيل المصغّر ووضع ملء الشاشة.

---

## المرحلة 1 — `v0.1.0-alpha.1` (التأسيس، الهوية البصرية، JNI Core، وCI/CD)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions
- **CI:** Run `52587282227` ✅
- **Release:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.1.0-alpha.1 (Run `52587303478` ✅)
- **ما تم تنفيذه:** استخراج الهوية البصرية الكاملة (`docs/DESIGN_SYSTEM.md`)، خارطة الطريق (`docs/ROADMAP.md`)، الشعار والخطوط الأصلية، هيكل `rust/crates/mystify-android`، نظام تصميم Jetpack Compose (Liquid Glass + Mystify Flat + 15 ثيماً)، ومسارات GitHub Actions CI & Release.
