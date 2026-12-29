# Mystify Android — Visual Identity & Design System Reference

> مرجع الهوية البصرية الكامل المستخرج حرفياً من كود مشروع **Mystify** الأصلي (`v0.9.8`):
> `crates/mystify/src/ui_kit.rs`, `crates/mystify/src/themes.rs`, `crates/mystify/src/css.rs`,
> `crates/mystify/src/spotify.rs`, `vendor/rust-glass/src/material.rs`,
> `vendor/rust-glass/src/animation.rs`, وجميع ملفات `themes/*.css` (12 ثيماً).

---

## 1. الألوان الأساسية للعلامة التجارية (Brand Constants)

مستخرجة من `crates/mystify/src/ui_kit.rs`:

| Token | Hex | الاستخدام |
| --- | --- | --- |
| `WHITE` (`text`) | `#FAF9FF` | النص الأساسي في Liquid Glass |
| `MUTED` (`muted`) | `#B9B7CB` | النص الثانوي / الوصف |
| `FAINT` (`faint`) | `#9896AF` | النص الخافت / التسميات الفرعية |
| `ACCENT` (`accent`) | `#C0ADFF` | اللون المميّز الافتراضي (لافندر زجاجي) |
| `INK` (`ink`) | `#1B1033` | لون النص/الأيقونة فوق خلفيات الـ Accent الفاتحة |
| `PINK` | `#FF83AC` | إبرازات القلوب / التأكيدات الدافئة |
| `SPOTIFY_GREEN` | `#1ED760` | اللون المميّز الافتراضي في نمط **Mystify Flat** |

### خلفية Liquid Glass والتوهج المحيطي (Ambient Glow)
- **التدرج الرئيسي للخلفية (`bgTop` → `bgBottom`)**:
  - `bgTop`: `#211C38`
  - `bgBottom`: `#090911`
  - اتجاه التدرج: متجه `(0.25, 1.0)` (مائل قليلاً من أعلى اليسار إلى أسفل اليمين).
- **التوهج المحيطي (`bgGlow`)**:
  - يُشتق من لون الغلاف أو `0x8056FA` في شاشة الترحيب.
  - تحويل HSV: `sat = max(sat, 0.52)`, `val = 0.84`, `alpha = 0.46`.
  - موضع المركز: `(0.68 * width, 0.04 * height)`، نصف القطر ممتد `(1.7 * width, 1.6 * height)`.
  - منحنى التلاشي: `(1 - r²)^3` (توهج ناعم جداً بدون حواف حادة).
- **أعمدة الموجة الصوتية في شاشة الترحيب (`Welcome Header`)**:
  - 38 عموداً (`i = -19..19` مع ترك المنتصف `|i| <= 2` للشعار `74dp`).
  - عرض العمود: `4dp`، التباعد من المركز: `24 + 10 * |i|`.
  - الطول: `(5 + level * 29..35) * (0.25 + 0.75 * t)`.
  - تدرج اللون: `#FFDBFF` → `#9670FF` في Liquid Glass، أو `accent` صافي في Flat.

### ألوان نمط Mystify Flat (`Skin::Spotify`)
مستخرجة من `crates/mystify/src/spotify.rs`:

| Surface | Hex | الاستخدام |
| --- | --- | --- |
| `bg` | `#000000` | الخلفية السوداء النقية |
| `panel` | `#121212` | الألواح الرئيسية |
| `raised` | `#1F1F1F` | البطاقات وحقول الإدخال |
| `hover` | `#2A2A2A` | الحالة عند التفاعل / الضغط |
| `popup` | `#282828` | القوائم المنبثقة ومربعات الحوار |
| `accent` | `#1ED760` | الأخضر الافتراضي |

### قاعدة السطح التكيفي (`tone(alpha)`) ووضع الثيم الفاتح
- يتم اكتشاف **الثيم الفاتح** تلقائياً عندما يكون `bgTop.luma() > 0.5`.
- الدالة `tone(alpha)`:
  - في الوضع الداكن: `rgba(255, 255, 255, alpha)`
  - في الوضع الفاتح: `rgba(0, 0, 0, alpha * 0.8)`

---

## 2. مقاييس التخطيط (`Look` Tokens)

مستخرجة من `crates/mystify/src/ui_kit.rs`:

| الخاصية | `Skin::Glass` (Liquid Glass) | `Skin::Spotify` (Mystify Flat) |
| --- | --- | --- |
| `blur` | `28dp` (thick) / `21dp` (regular) | `0dp` (مصمت) |
| `tint` (glass milkiness) | `0.22` | `1.0` (opaque `#282828` للـ popup) |
| `light` (max artwork brightness under text) | `54 / 255` (لضمان تباين 4.5:1) | `54 / 255` |
| `panel_radius` | `26dp` (شاشة الترحيب: `36dp`) | `8dp` |
| `gap` | `12dp` | `8dp` |
| `side` (desktop ref) | `304dp` | `320dp` |
| `row` (ارتفاع صف الأغنية) | `48dp` | `50dp` |
| `card` (عرض بطاقة الغلاف) | `168dp` | `155dp` |
| `space` (المسافة بين الأغلفة) | `18dp` | `20dp` |

---

## 3. خامات الزجاج البصرية (`Material` Presets) والتكافؤ على Android

مستخرجة من `vendor/rust-glass/src/material.rs`:

| Preset | Refraction | Depth | Outer Ref. | Dispersion | Blur | Saturation | Rim | Rim Base | Shadow | Shadow Y | الاستخدام |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `REGULAR` | `17` | `13` | `3` | `0.10` | `4.2` | `1.45` | `0.75` | `0.34` | `0.16` | `6` | الأزرار والأشرطة |
| `CLEAR` | `24` | `18` | `4` | `0.20` | `0.5` | `1.25` | `0.85` | `0.34` | `0.16` | `6` | عناصر فوق الصور والفيديو |
| `THICK` | `34` | `26` | `4` | `0.10` | `11.0` | `1.60` | `0.75` | `0.34` | `0.26` | `14` | الألواح، القوائم، الـ Bottom Sheets |
| `LENS` | `20` | `9.4` | `6` | `0.17` | `0.0` | `1.06` | `1.00` | `0.06` | `0.17` | `5` | مقابض الـ Slider والـ Switch |
| `BLOB` | `24` | `8.0` | `0` | `1.20` | `0.0` | `1.05` | `0.55` | `0.12` | — | — | مؤشر التبويب النشط أثناء السحب |

### استراتيجية التصيير على Android
1. **Android 13+ (API 33+)**: AGSL `RuntimeShader` لتقليد الانكسار البصري (`refraction`) والتوهج الحافي (`rim` + `inner_glow`) مع `RenderEffect.createBlurEffect`.
2. **Android 12 (API 31–32)**: ضبابية أصلية عبر `RenderEffect` + طبقات تدرج Specular Rim وInner Stroke في Compose.
3. **Android 8–11 (API 26–30)**: سطح نصف شفاف مع طبقة إضاءة علوية متدرجة وحدود زجاجية (`tone(0.16)`).

### انحناء الزوايا المستمر (Continuous Squircle Corners)
- في `rust-glass`: `superellipse` بامتداد `1.35 * r` وأس `2.83` (للزوايا المستديرة العادية) و`2.18` (للكبسولة `Capsule`).

---

## 4. فيزياء الحركة (Spring Physics)

مستخرجة من `vendor/rust-glass/src/animation.rs`:

$$
\text{stiffness} = \left(\frac{2\pi}{\text{response}}\right)^2
$$

| Preset | Response (s) | Damping Ratio | Compose Stiffness | الاستخدام |
| --- | --- | --- | --- | --- |
| `SNAP` | `0.22` | `1.00` | `≈ 815.7` | الألوان والشفافية (بلا ارتداد) |
| `SMOOTH` | `0.38` | `0.86` | `≈ 273.4` | المواقع والأحجام والتنقل |
| `PRESS` | `0.36` | `0.62` | `≈ 304.6` | الضغط والرفع والتمدد |
| `BOUNCY` | `0.48` | `0.68` | `≈ 171.3` | القوائم والبطاقات المنبثقة |

---

## 5. الخطوط والطباعة (Typography)

مستخرجة من `assets/fonts/` و`crates/mystify/src/themes.rs`:

| Family | الأوزان المضمّنة | ملفات Android (`res/font/`) |
| --- | --- | --- |
| `Spotify Mix UI` | Regular (400), Bold (700) | `spotify_mix_ui_regular.ttf`, `spotify_mix_ui_bold.ttf` |
| `Spotify Mix UI Title` | Bold (700), ExtraBold (800) | `spotify_mix_ui_title_bold.ttf`, `spotify_mix_ui_title_extrabold.ttf` |

*(في المرحلة 8 سيتم إضافة الخطوط السيريلية والعربية المتناسقة للترجمة الكاملة.)*

| الدور | الحجم | الوزن |
| --- | --- | --- |
| Hero / Welcome Title | `30sp` | Bold (`Title`) |
| Page Title | `26–28sp` | ExtraBold (`Title`) |
| Section Heading | `18sp` | SemiBold/Bold |
| Body / Control | `15sp` | Medium/Regular |
| Caption / Subtitle | `14sp` | Medium |
| Label / Badge | `12–13sp` | SemiBold |
| Micro | `11sp` | SemiBold |

---

## 6. جميع الـ Color Presets المدمجة (15 ثيماً)

مستخرجة حرفياً من `crates/mystify/src/themes.rs`:

| ID | الاسم | `base` | `panel` | `raised` | `hover` | `text` | `muted` | `accent` |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `catppuccin` | Catppuccin Mocha | `#11111B` | `#1E1E2E` | `#313244` | `#45475A` | `#CDD6F4` | `#B4BBD6` | `#CBA6F7` |
| `dracula` | Dracula | `#191A21` | `#282A36` | `#363948` | `#44475A` | `#F8F8F2` | `#B9BFDA` | `#BD93F9` |
| `nord` | Nord | `#242933` | `#2E3440` | `#3B4252` | `#434C5E` | `#ECEFF4` | `#C3CBD9` | `#88C0D0` |
| `gruvbox` | Gruvbox | `#1D2021` | `#282828` | `#3C3836` | `#504945` | `#EBDBB2` | `#C9BAA0` | `#FABD2F` |
| `tokyo-night` | Tokyo Night | `#13131A` | `#1A1B26` | `#292E42` | `#3B4261` | `#C0CAF5` | `#A9B1D6` | `#7AA2F7` |
| `rose-pine` | Rosé Pine | `#13111C` | `#1F1D2E` | `#2A2740` | `#403D52` | `#E0DEF4` | `#AAA6C3` | `#EBBCBA` |
| `everforest` | Everforest | `#1E2326` | `#2D353B` | `#36403F` | `#434E53` | `#E0D5BA` | `#B5BFB0` | `#A7C080` |
| `solarized` | Solarized Dark | `#00212B` | `#002B36` | `#073642` | `#11485A` | `#EEE8D5` | `#A3B1B1` | `#2AA198` |
| `one-dark` | One Dark | `#1B1E23` | `#282C34` | `#353B45` | `#3E4451` | `#DCE0E8` | `#B3BAC6` | `#61AFEF` |
| `midnight` | Midnight | `#000000` | `#0A0A0A` | `#181818` | `#262626` | `#FFFFFF` | `#B0B0B0` | `#E8E8E8` |
| `synthwave` | Synthwave | `#150D26` | `#241B3A` | `#352954` | `#473870` | `#FFFFFF` | `#C0B3E0` | `#FF7EDB` |
| `ocean` | Ocean | `#06141F` | `#0B2030` | `#123047` | `#1B4260` | `#E6F4FF` | `#9CBDD4` | `#38BDF8` |
| `sunset` | Sunset | `#1A0E14` | `#28141D` | `#3D1F2A` | `#55293A` | `#FFEEE6` | `#DAB3AB` | `#FF8A5C` |
| `forest` | Forest | `#0B1510` | `#12211A` | `#1C3227` | `#274436` | `#E9F5EC` | `#A3C2AE` | `#5FD38D` |
| `cherry` | Cherry | `#17090E` | `#240F16` | `#3A1823` | `#522232` | `#FFE9EE` | `#DCAEB9` | `#FF6B95` |

### قواعد تحويل الـ Preset إلى Palette كاملة
- `faint = lerp(muted, panel, 0.22)`
- `ink = base`, `playBg = accent`, `playColor = base`, `popup = raised`
- في `Skin::Glass`: `bgTop = lerp(panel, raised, 0.5)`, `bgBottom = base`, `bgGlow = accent.copy(alpha = 0.20)`
- في `Skin::Spotify`: `bgTop = base`, `bgBottom = base`, `buttonBg = raised`, `buttonHoverBg = hover`, `buttonActiveBg = text`, `buttonActiveColor = base`, `surfaceBg = raised`

---

## 7. جميع الـ Gallery Themes المدمجة (12 ثيماً)

مستخرجة من `themes/*.css` (ستُفعّل بالكامل مع محرك CSS في المرحلة 8):

| الملف | الاسم | Layout | `bgTop` | `bgBottom` | `panel` | `accent` | أبرز الخصائص |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `arcade.css` | Arcade | `spotify` | `#08030F` | `#08030F` | `#12081F` | `#35E6FF` | حد نيون `#FF3FA4`, `play-bg: #FF5DB4`, حروف كبيرة |
| `aurora.css` | Aurora | `glass` | `#0F3D4A` | `#070D1F` | `#0D1F2B` | `#5CF2C0` | توهج `#3EF0B05C`, `blur: 40px`, `panel-radius: 30px` |
| `blueprint.css` | Blueprint | `spotify` | `#0A2242` | `#0A2242` | `#0D2B52` | `#FFD166` | زوايا حادة `0px`, حد `#5F93CC`, قوائم بخطوط |
| `bubblegum.css` | Bubblegum | `glass` | `#8C3A72` | `#2A1140` | `#35183F` | `#FF9AD1` | زوايا دائرية `40px`, `blur: 32px`, حروف صغيرة |
| `chameleon.css` | Chameleon | `spotify` | `#101418` | `#101418` | `#1A2128` | `#8FC7FF` | `<script>` يلوّن كل الألواح ديناميكياً من غلاف الأغنية |
| `compact.css` | Compact | `spotify` | `#0B0D10` | `#0B0D10` | `#13161B` | `#8AB4FF` | صفوف مدمجة `38px`, أغلفة `120px`, `stripes` |
| `daylight.css` | Daylight | `glass` | `#1B2F5C` | `#4A3560` | `#232D4D` | `#FFC27A` | `<script>` يغيّر السماء تلقائياً حسب الساعة |
| `dusk.css` | Dusk | `glass` | `#6B3550` | `#140F26` | `#241A33` | `#FFB27A` | توهج دافئ `#FFA25C52`, `blur: 24px` |
| `dynamic.css` | Dynamic | `spotify` | `#0A0A0A` | `#0A0A0A` | `#121212` | `#1ED760` | `<script>` + خلفية متحركة + تبديل فاتح/داكن |
| `spectrum.css` | Spectrum | `spotify` | `#000000` | `#000000` | `#08080A` | `#FF7A7A` | `<script>` ألوان قوس قزح تدور مع تقدم الأغنية |
| `terminal.css` | Terminal | `spotify` | `#000000` | `#000000` | `#050805` | `#39FF6A` | خط أحادي العرض, زوايا `0px`, عناوين ألواح ظاهرة |
| `vinyl.css` | Vinyl | `spotify` | `#1A100B` | `#1A100B` | `#271A13` | `#F0A350` | غلاف دوّار `record`, خط عناوين كلاسيكي |

---

## 8. أولوية طبقات الثيمات (CSS Resolution Priority)

من الأقل إلى الأعلى:
1. الافتراضيات الخاصة بالـ Layout (`Liquid Glass` أو `Mystify Flat`)
2. ملف الثيم المختار (Preset أو Gallery أو Custom `.css`)
3. سكربت الثيم التفاعلي (`<script>`)
4. ملف `custom.css` العام
5. تعديلات الإضافات (`Mystify.theme.set(...)`)
6. خيار **Dynamic accent from cover art** وشريطَي **Glass blur / Glass opacity**
