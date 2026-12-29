# Mystify Android — Progress Tracker

## الحالة الحالية
- **المرحلة الحالية:** المرحلة 2 (`v0.2.0-alpha.1` — Alpha) — جاري البناء والتحقق على GitHub Actions
- **المستودع العام:** https://github.com/ABDO-TECK/Mystify-Android
- **آخر إصدار منشور:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.1.0-alpha.1

---

## المرحلة 2 — `v0.2.0-alpha.1` (النواة المشتركة، PlayPlay v5، تشفير Keystore، وتسجيل الدخول)
- **الحالة:** جاري الرفع والتحقق
- **ما تم تنفيذه:**
  - نقل `mystify-proto` و`mystify-core` و`mystify-audio` و`vendor/symphonia-codec-vorbis` إلى مساحة عمل `rust/` مع جميع الأصول الثنائية المطلوبة (`PlayPlay v5`, `readings`, `cast`, `audio testdata`).
  - تحويل اتصالات الشبكة إلى `rustls-tls-webpki-roots` الخالص بدون أي اعتماد على OpenSSL.
  - إضافة `user_data::set_data_dir(...)` لحقن `Context.filesDir` من Android.
  - إضافة وحدة تشفير `login/android_crypto.rs` (AES-256-GCM مع ترحيل تلقائي للملفات القديمة) مرتبطة بمفتاح محمي داخل **Android Keystore** (`KeystoreManager.kt`).
  - بناء جسر JNI الكامل (`mystify-android`) لتشغيل المصادقة بـ **OAuth 2.0 Device Code Flow**، حفظ واستعادة الجلسة، إعدادات البروكسي، وفحص **PlayPlay v5**.
  - بناء شاشة تسجيل الدخول والإقران ونموذج البروكسي (`LoginScreen.kt`) ولوحة الحساب وفحص النواة (`AccountHubScreen.kt`) بهوية Liquid Glass وMystify Flat مع حفظ اختيار الثيم تلقائياً.
  - إضافة اختبارات الوحدة `CoreModelsTest.kt` واختبارات `android_crypto` و`playplay_v5_self_test_passes`.
- **الخطوة القادمة:** **المرحلة 3 (`v0.3.0-alpha.1`)** — خرج الصوت الأصلي على Android (Oboe/AAudio)، نقل `mystify-player`، خدمة `MediaSessionService`، وشريط التشغيل المصغّر ووضع ملء الشاشة.

---

## المرحلة 1 — `v0.1.0-alpha.1` (التأسيس، الهوية البصرية، JNI Core، وCI/CD)
- **الحالة:** ✅ مكتملة ومُتحقق منها على GitHub Actions
- **CI:** Run `52587282227` ✅
- **Release:** https://github.com/ABDO-TECK/Mystify-Android/releases/tag/v0.1.0-alpha.1 (Run `52587303478` ✅)
- **ما تم تنفيذه:** استخراج الهوية البصرية الكاملة (`docs/DESIGN_SYSTEM.md`)، خارطة الطريق (`docs/ROADMAP.md`)، الشعار والخطوط الأصلية، هيكل `rust/crates/mystify-android`، نظام تصميم Jetpack Compose (Liquid Glass + Mystify Flat + 15 ثيماً)، ومسارات GitHub Actions CI & Release.
