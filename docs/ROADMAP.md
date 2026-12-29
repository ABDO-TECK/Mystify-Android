# Mystify Android — 10-Phase Master Roadmap

خارطة الطريق الكاملة لتحويل **Mystify** (`Angelydapeely56/Mystify`) إلى تطبيق Android أصلي باستخدام:
- **نواة Rust مشتركة عبر JNI** (`rust/` → `cargo-ndk` → `arm64-v8a`, `armeabi-v7a`, `x86_64`)
- **واجهة Kotlin + Jetpack Compose أصلية** (`android/`) مطابقة للهوية البصرية (`docs/DESIGN_SYSTEM.md`)
- **بناء واختبار وإصدار تلقائي بالكامل على GitHub Actions**

دورة الإصدارات: **Alpha (`v0.1.0-alpha.1` → `v0.8.x-alpha.x`)** → **Beta (`v0.9.0-beta.1+`)** → **Stable (`v1.0.0`)**.

---

| المرحلة | الإصدار | القناة | النطاق والمخرجات | معيار القبول |
| --- | --- | --- | --- | --- |
| **1** | `v0.1.0-alpha.1` | Alpha | استخراج الهوية البصرية الكاملة (`DESIGN_SYSTEM.md`)، الشعار والخطوط، هيكل Rust JNI (`mystify-android`)، نظام تصميم Compose (Liquid Glass + Mystify Flat + 15 ثيماً + Wave Header)، GitHub Actions CI & Release، وإنشاء مستودع `ABDO-TECK/Mystify-Android` | CI أخضر + إصدار GitHub Release `v0.1.0-alpha.1` جاهز مع APK |
| **2** | `v0.2.0-alpha.1` | Alpha | نقل `mystify-proto` و`mystify-core` (مع `rustls` + Android data dir + تشفير Android Keystore + PlayPlay v5 + Proxy) + شاشة تسجيل الدخول OAuth Device Code | اختبارات Rust/Android خضراء + تسجيل دخول ناجح وحفظ الجلسة بأمان |
| **3** | `v0.3.0-alpha.1` | Alpha | نقل `vendor/symphonia-codec-vorbis`, `mystify-audio` (خرج Android Oboe/AAudio), `mystify-player` + خدمة `MediaSessionService` + Mini-Player & Full-Screen Stage | تشغيل حقيقي لصوت Spotify + إشعار وسائط بالخلفية + التحكم من شاشة القفل |
| **4** | `v0.4.0-alpha.1` | Alpha | الصفحات الأساسية: الرئيسية، البحث، المكتبة، الألبوم، الفنان، القائمة، البودكاست، القوائم السياقية، Undo لمدة 30 ثانية، كاش الصفحات والأغلفة، Dynamic Cover Accent | تصفح وتشغيل وتعديل قوائم كامل مع كاش سريع وتراجع متفائل |
| **5** | `v0.5.0-alpha.1` | Alpha | الكلمات المتزامنة (Spotify + LRCLIB + TTML/LRC + Karaoke)، القراءات الصوتية المحلية (JP Furigana/Romaji, KR, CN Pinyin)، فيديو Spotify Canvas | تزامن كلمات بالكلمة مع إزاحة التوقيت + قراءات أوفلاين + حلقات Canvas |
| **6** | `v0.6.0-alpha.1` | Alpha | المعادل الصوتي 6/12 نطاق، FFT Visualizer حي، Pitch Shifter، المؤثرات الـ 8، بروفايلات EQ لكل جهاز، مؤقت النوم، محرر انتقالات Mix | استجابة صوتية فورية للمعادل والمؤثرات + حفظ تلقائي لكل سماعة/بلوتوث |
| **7** | `v0.7.0-alpha.1` | Alpha | التنزيلات الأوفلاين (WorkManager + pinned cache + تصدير)، الملفات المحلية (SAF)، Quick Discover، AI DJ، نشاط الأصدقاء، What's New، سجل الاستماع وصورة الإحصائيات | تشغيل أوفلاين كامل بدون إنترنت + فحص ملفات الجهاز + إحصائيات محلية |
| **8** | `v0.8.0-alpha.1` | Alpha | Spotify Connect (WebSocket/Protobuf)، Google Cast + UPnP/DLNA/Sonos، محرك CSS الكامل + 12 Gallery Themes + محرر الثيمات، صندوق QuickJS للإضافات، الإعدادات المبوبة والبحث، الترجمة (12+ لغة منها العربية RTL)، تقارير الأعطال | تكافؤ كامل مع نسخة سطح المكتب في الميزات الأساسية والمتقدمة |
| **9** | `v0.9.0-beta.1+` | Beta | اختبارات شاملة على أجهزة حقيقية، AGSL Liquid Glass Shader للأداء العالي، تقليل استهلاك البطارية/الذاكرة، ميزات Android الأصلية (Home Widget, Quick Settings Tile, Android Auto, دعم التابلت) | استقرار كامل عبر عدة أجهزة وإصدارات Android (26–35) |
| **10** | `v1.0.0` | Stable | إغلاق جميع مشاكل Beta، توثيق نهائي، توقيع Release، والتحقق الشامل قبل النشر الرسمي | إصدار `v1.0.0` مستقر ومتكامل ومنشور على GitHub Releases |
