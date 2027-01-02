package com.mystify.android.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import java.util.Locale
import kotlin.math.pow

@Immutable
data class MystifyGalleryTheme(
    val id: String,
    val name: String,
    val skin: MystifySkin,
    val palette: MystifyPalette,
    val panelRadiusDp: Float,
    val glassBlurDp: Float,
    val glassOpacity: Float,
    val description: String,
) {
    val cssSource: String
        get() = exportPaletteToCss(name, skin, palette, panelRadiusDp)
}

@Immutable
data class CssThemeOverrides(
    val skin: MystifySkin? = null,
    val bgTop: Color? = null,
    val bgBottom: Color? = null,
    val bgGlow: Color? = null,
    val panel: Color? = null,
    val raised: Color? = null,
    val text: Color? = null,
    val muted: Color? = null,
    val accent: Color? = null,
    val panelBorder: Color? = null,
    val panelRadiusDp: Float? = null,
    val glassOpacity: Float? = null,
    val lyricInactiveOpacity: Float? = null,
    val lyricGlowOpacity: Float? = null,
    val rawVars: Map<String, String> = emptyMap(),
)

private fun galleryPalette(
    skin: MystifySkin,
    bgTop: Color,
    bgBottom: Color,
    panel: Color,
    accent: Color,
    bgGlow: Color = Color.Transparent,
    text: Color = MystifyBrandColors.White,
    muted: Color = MystifyBrandColors.Muted,
    panelBorder: Color? = null,
    playBg: Color = accent,
    ink: Color? = null,
): MystifyPalette {
    val resolvedInk = ink ?: contrastingInk(accent, bgBottom)
    val raised = lerp(panel, text, 0.10f)
    val hover = lerp(panel, text, 0.18f)
    val faint = lerp(muted, panel, 0.25f)
    return MystifyPalette(
        bgTop = bgTop,
        bgBottom = bgBottom,
        bgGlow = if (skin == MystifySkin.LIQUID_GLASS) bgGlow else Color.Transparent,
        panel = if (skin == MystifySkin.LIQUID_GLASS) panel.copy(alpha = 0.56f) else panel,
        raised = if (skin == MystifySkin.LIQUID_GLASS) raised.copy(alpha = 0.68f) else raised,
        hover = hover,
        popup = raised,
        text = text,
        muted = muted,
        faint = faint,
        accent = accent,
        ink = resolvedInk,
        playBg = playBg,
        playColor = contrastingInk(playBg, bgBottom),
        panelBorder = panelBorder,
    )
}

/**
 * All 12 exact Gallery Themes extracted from upstream Mystify CSS theme files (`docs/DESIGN_SYSTEM.md`).
 */
val MYSTIFY_GALLERY_THEMES: List<MystifyGalleryTheme> = listOf(
    MystifyGalleryTheme(
        id = "adwaita",
        name = "Adwaita",
        skin = MystifySkin.MYSTIFY_FLAT,
        palette = galleryPalette(
            MystifySkin.MYSTIFY_FLAT,
            bgTop = Color(0xFF1D1D20),
            bgBottom = Color(0xFF1D1D20),
            panel = Color(0xFF28282C),
            accent = Color(0xFF8CBCF5),
            text = Color(0xFFFFFFFF),
            muted = Color(0xFFC8C8CD),
            playBg = Color(0xFF1C71D8),
            ink = Color(0xFF151519),
        ),
        panelRadiusDp = 15f,
        glassBlurDp = 0f,
        glassOpacity = 1f,
        description = "GNOME style: flat, borderless and dark.",
    ),
    MystifyGalleryTheme(
        id = "adwaita-light",
        name = "Adwaita Light",
        skin = MystifySkin.MYSTIFY_FLAT,
        palette = galleryPalette(
            MystifySkin.MYSTIFY_FLAT,
            bgTop = Color(0xFFEBEBED),
            bgBottom = Color(0xFFEBEBED),
            panel = Color(0xFFFAFAFB),
            accent = Color(0xFF1A5FB4),
            text = Color(0xFF1E1E22),
            muted = Color(0xFF505057),
            playBg = Color(0xFF1C71D8),
            ink = Color(0xFFFFFFFF),
        ),
        panelRadiusDp = 15f,
        glassBlurDp = 0f,
        glassOpacity = 1f,
        description = "GNOME style: flat, borderless and light.",
    ),
    MystifyGalleryTheme(
        id = "arcade",
        name = "Arcade",
        skin = MystifySkin.MYSTIFY_FLAT,
        palette = galleryPalette(MystifySkin.MYSTIFY_FLAT, Color(0xFF08030F), Color(0xFF08030F), Color(0xFF12081F), Color(0xFF35E6FF), panelBorder = Color(0xFFFF3FA4), playBg = Color(0xFFFF5DB4)),
        panelRadiusDp = 10f,
        glassBlurDp = 0f,
        glassOpacity = 1f,
        description = "Retro neon borders & hot-pink play controls.",
    ),
    MystifyGalleryTheme(
        id = "aurora",
        name = "Aurora",
        skin = MystifySkin.LIQUID_GLASS,
        palette = galleryPalette(MystifySkin.LIQUID_GLASS, Color(0xFF0F3D4A), Color(0xFF070D1F), Color(0xFF0D1F2B), Color(0xFF5CF2C0), bgGlow = Color(0x5C3EF0B0)),
        panelRadiusDp = 30f,
        glassBlurDp = 40f,
        glassOpacity = 0.85f,
        description = "Polar teal glass with luminous emerald aurora glow.",
    ),
    MystifyGalleryTheme(
        id = "blueprint",
        name = "Blueprint",
        skin = MystifySkin.MYSTIFY_FLAT,
        palette = galleryPalette(MystifySkin.MYSTIFY_FLAT, Color(0xFF0A2242), Color(0xFF0A2242), Color(0xFF0D2B52), Color(0xFFFFD166), panelBorder = Color(0xFF5F93CC)),
        panelRadiusDp = 0f,
        glassBlurDp = 0f,
        glassOpacity = 1f,
        description = "Architectural sharp edges with technical drafting borders.",
    ),
    MystifyGalleryTheme(
        id = "bubblegum",
        name = "Bubblegum",
        skin = MystifySkin.LIQUID_GLASS,
        palette = galleryPalette(MystifySkin.LIQUID_GLASS, Color(0xFF8C3A72), Color(0xFF2A1140), Color(0xFF35183F), Color(0xFFFF9AD1), bgGlow = Color(0x66FF9AD1)),
        panelRadiusDp = 40f,
        glassBlurDp = 32f,
        glassOpacity = 0.82f,
        description = "Playful rounded glass bathed in berry and blush tones.",
    ),
    MystifyGalleryTheme(
        id = "chameleon",
        name = "Chameleon",
        skin = MystifySkin.MYSTIFY_FLAT,
        palette = galleryPalette(MystifySkin.MYSTIFY_FLAT, Color(0xFF101418), Color(0xFF101418), Color(0xFF1A2128), Color(0xFF8FC7FF)),
        panelRadiusDp = 12f,
        glassBlurDp = 0f,
        glassOpacity = 1f,
        description = "Clean slate base tuned for live album-art tinting.",
    ),
    MystifyGalleryTheme(
        id = "compact",
        name = "Compact",
        skin = MystifySkin.MYSTIFY_FLAT,
        palette = galleryPalette(MystifySkin.MYSTIFY_FLAT, Color(0xFF0B0D10), Color(0xFF0B0D10), Color(0xFF13161B), Color(0xFF8AB4FF)),
        panelRadiusDp = 8f,
        glassBlurDp = 0f,
        glassOpacity = 1f,
        description = "High-density minimal dark surface with cool blue accents.",
    ),
    MystifyGalleryTheme(
        id = "daylight",
        name = "Daylight",
        skin = MystifySkin.LIQUID_GLASS,
        palette = galleryPalette(MystifySkin.LIQUID_GLASS, Color(0xFF1B2F5C), Color(0xFF4A3560), Color(0xFF232D4D), Color(0xFFFFC27A), bgGlow = Color(0x52FFC27A)),
        panelRadiusDp = 26f,
        glassBlurDp = 26f,
        glassOpacity = 0.9f,
        description = "Twilight-to-dawn sky gradient with golden sunlight glow.",
    ),
    MystifyGalleryTheme(
        id = "dusk",
        name = "Dusk",
        skin = MystifySkin.LIQUID_GLASS,
        palette = galleryPalette(MystifySkin.LIQUID_GLASS, Color(0xFF6B3550), Color(0xFF140F26), Color(0xFF241A33), Color(0xFFFFB27A), bgGlow = Color(0x52FFA25C)),
        panelRadiusDp = 26f,
        glassBlurDp = 24f,
        glassOpacity = 0.88f,
        description = "Warm sunset plum and amber dusk atmosphere.",
    ),
    MystifyGalleryTheme(
        id = "dynamic",
        name = "Dynamic",
        skin = MystifySkin.MYSTIFY_FLAT,
        palette = galleryPalette(MystifySkin.MYSTIFY_FLAT, Color(0xFF0A0A0A), Color(0xFF0A0A0A), Color(0xFF121212), Color(0xFF1ED760)),
        panelRadiusDp = 12f,
        glassBlurDp = 0f,
        glassOpacity = 1f,
        description = "Adaptive contrast canvas inspired by desktop Dynamic theme.",
    ),
    MystifyGalleryTheme(
        id = "spectrum",
        name = "Spectrum",
        skin = MystifySkin.MYSTIFY_FLAT,
        palette = galleryPalette(MystifySkin.MYSTIFY_FLAT, Color(0xFF000000), Color(0xFF000000), Color(0xFF08080A), Color(0xFFFF7A7A)),
        panelRadiusDp = 12f,
        glassBlurDp = 0f,
        glassOpacity = 1f,
        description = "OLED pitch black paired with vivid coral accent.",
    ),
    MystifyGalleryTheme(
        id = "terminal",
        name = "Terminal",
        skin = MystifySkin.MYSTIFY_FLAT,
        palette = galleryPalette(MystifySkin.MYSTIFY_FLAT, Color(0xFF000000), Color(0xFF000000), Color(0xFF050805), Color(0xFF39FF6A), text = Color(0xFFD6FFE0), muted = Color(0xFF7BC88F), panelBorder = Color(0xFF1E6E33)),
        panelRadiusDp = 0f,
        glassBlurDp = 0f,
        glassOpacity = 1f,
        description = "Sharp phosphor green console with zero corner radius.",
    ),
    MystifyGalleryTheme(
        id = "vinyl",
        name = "Vinyl",
        skin = MystifySkin.MYSTIFY_FLAT,
        palette = galleryPalette(MystifySkin.MYSTIFY_FLAT, Color(0xFF1A100B), Color(0xFF1A100B), Color(0xFF271A13), Color(0xFFF0A350), text = Color(0xFFFFF4E6), muted = Color(0xFFCBB29C)),
        panelRadiusDp = 16f,
        glassBlurDp = 0f,
        glassOpacity = 1f,
        description = "Warm espresso sleeve tones & classic golden amber.",
    ),
)

fun findGalleryTheme(id: String?): MystifyGalleryTheme? =
    if (id.isNullOrEmpty()) null else MYSTIFY_GALLERY_THEMES.firstOrNull { it.id == id }

fun parseCssColor(raw: String): Color? {
    val s = raw.trim().lowercase(Locale.US)
    if (s.startsWith("#")) {
        val hex = s.drop(1)
        return when (hex.length) {
            3 -> {
                val r = hex[0].digitToIntOrNull(16)?.let { it * 17 } ?: return null
                val g = hex[1].digitToIntOrNull(16)?.let { it * 17 } ?: return null
                val b = hex[2].digitToIntOrNull(16)?.let { it * 17 } ?: return null
                Color(r, g, b, 255)
            }
            6 -> {
                val rgb = hex.toLongOrNull(16) ?: return null
                Color(((0xFF000000L or rgb).toInt()))
            }
            8 -> {
                // CSS `#RRGGBBAA` -> Android `0xAARRGGBB`
                val r = hex.substring(0, 2).toIntOrNull(16) ?: return null
                val g = hex.substring(2, 4).toIntOrNull(16) ?: return null
                val b = hex.substring(4, 6).toIntOrNull(16) ?: return null
                val a = hex.substring(6, 8).toIntOrNull(16) ?: return null
                Color(r, g, b, a)
            }
            else -> null
        }
    }
    if (s.startsWith("rgb(") || s.startsWith("rgba(")) {
        val inside = s.substringAfter('(').substringBefore(')')
        val parts = inside.split(',').map { it.trim() }
        if (parts.size < 3) return null
        val r = parts[0].toIntOrNull()?.coerceIn(0, 255) ?: return null
        val g = parts[1].toIntOrNull()?.coerceIn(0, 255) ?: return null
        val b = parts[2].toIntOrNull()?.coerceIn(0, 255) ?: return null
        val a = if (parts.size >= 4) {
            parts[3].toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
        } else 1f
        return Color(r / 255f, g / 255f, b / 255f, a)
    }
    return null
}

private val cssVarRegex = Regex("""(--[a-zA-Z0-9_-]+)\s*:\s*([^;\n}]+)""")

/**
 * Parses Mystify desktop-compatible CSS custom properties into [CssThemeOverrides].
 */
fun parseCssTheme(css: String): CssThemeOverrides {
    if (css.isBlank()) return CssThemeOverrides()
    val vars = linkedMapOf<String, String>()
    for (match in cssVarRegex.findAll(css)) {
        vars[match.groupValues[1].lowercase(Locale.US)] = match.groupValues[2].trim()
    }
    val skin = when (vars["--layout"]?.lowercase(Locale.US)) {
        "glass", "liquid-glass" -> MystifySkin.LIQUID_GLASS
        "spotify", "flat", "mystify-flat" -> MystifySkin.MYSTIFY_FLAT
        else -> null
    }
    val radius = vars["--panel-radius"]
        ?.removeSuffix("px")
        ?.removeSuffix("dp")
        ?.trim()
        ?.toFloatOrNull()
        ?.coerceIn(0f, 44f)
    val opacity = vars["--glass-opacity"]
        ?.trim()
        ?.toFloatOrNull()
        ?.coerceIn(0.2f, 1.5f)
    val lyricInactiveOpacity = vars["--lyric-inactive-opacity"]
        ?.trim()
        ?.toFloatOrNull()
        ?.coerceIn(0.25f, 0.85f)
    val lyricGlowOpacity = vars["--lyric-glow-opacity"]
        ?.trim()
        ?.toFloatOrNull()
        ?.coerceIn(0f, 1f)

    return CssThemeOverrides(
        skin = skin,
        bgTop = vars["--bg-top"]?.let(::parseCssColor),
        bgBottom = vars["--bg-bottom"]?.let(::parseCssColor),
        bgGlow = vars["--bg-glow"]?.let(::parseCssColor),
        panel = vars["--panel"]?.let(::parseCssColor),
        raised = vars["--raised"]?.let(::parseCssColor),
        text = vars["--text"]?.let(::parseCssColor),
        muted = vars["--muted"]?.let(::parseCssColor),
        accent = vars["--accent"]?.let(::parseCssColor),
        panelBorder = vars["--panel-border"]?.let(::parseCssColor),
        panelRadiusDp = radius,
        glassOpacity = opacity,
        lyricInactiveOpacity = lyricInactiveOpacity,
        lyricGlowOpacity = lyricGlowOpacity,
        rawVars = vars,
    )
}

fun applyCssOverrides(base: MystifyPalette, overrides: CssThemeOverrides?): MystifyPalette {
    if (overrides == null) return base
    val accent = overrides.accent ?: base.accent
    val bgBottom = overrides.bgBottom ?: base.bgBottom
    return base.copy(
        bgTop = overrides.bgTop ?: base.bgTop,
        bgBottom = bgBottom,
        bgGlow = overrides.bgGlow ?: base.bgGlow,
        panel = overrides.panel ?: base.panel,
        raised = overrides.raised ?: base.raised,
        text = overrides.text ?: base.text,
        muted = overrides.muted ?: base.muted,
        accent = accent,
        playBg = if (overrides.accent != null) accent else base.playBg,
        playColor = if (overrides.accent != null) contrastingInk(accent, bgBottom) else base.playColor,
        ink = if (overrides.accent != null) contrastingInk(accent, bgBottom) else base.ink,
        panelBorder = overrides.panelBorder ?: base.panelBorder,
    )
}

private fun Color.toHexRgb(): String = String.format(
    Locale.US,
    "#%02X%02X%02X",
    (red * 255f).toInt().coerceIn(0, 255),
    (green * 255f).toInt().coerceIn(0, 255),
    (blue * 255f).toInt().coerceIn(0, 255),
)

fun exportPaletteToCss(
    name: String,
    skin: MystifySkin,
    palette: MystifyPalette,
    panelRadiusDp: Float,
): String = """
/* Mystify Theme: $name */
:root {
  --layout: ${if (skin == MystifySkin.LIQUID_GLASS) "glass" else "spotify"};
  --bg-top: ${palette.bgTop.toHexRgb()};
  --bg-bottom: ${palette.bgBottom.toHexRgb()};
  --panel: ${palette.panel.toHexRgb()};
  --raised: ${palette.raised.toHexRgb()};
  --text: ${palette.text.toHexRgb()};
  --muted: ${palette.muted.toHexRgb()};
  --accent: ${palette.accent.toHexRgb()};
  --panel-radius: ${panelRadiusDp.toInt()}px;
}
""".trimIndent()

// ---------------------------------------------------------------------------
// Phase 9.7 (Upstream v0.10.0): WCAG 2.1 Contrast, @scheme & @setting Directives

private fun srgbToLinear(channel: Float): Float {
    val c = channel.coerceIn(0f, 1f)
    return if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
}

/** Exact WCAG 2.1 relative luminance (`0.0..1.0`). */
fun wcagRelativeLuminance(color: Color): Float =
    0.2126f * srgbToLinear(color.red) +
        0.7152f * srgbToLinear(color.green) +
        0.0722f * srgbToLinear(color.blue)

/** Exact WCAG 2.1 contrast ratio between two colors (`1.0..21.0`). */
fun wcagContrastRatio(a: Color, b: Color): Float {
    val la = wcagRelativeLuminance(a)
    val lb = wcagRelativeLuminance(b)
    val hi = maxOf(la, lb)
    val lo = minOf(la, lb)
    return (hi + 0.05f) / (lo + 0.05f)
}

/** Human-readable WCAG 2.1 grade badge label. */
fun wcagContrastGrade(ratio: Float): String = when {
    ratio >= 7.0f -> "AAA"
    ratio >= 4.5f -> "AA"
    ratio >= 3.0f -> "AA Large"
    else -> "Low"
}

data class ThemeScheme(
    val name: String,
    val cssBody: String,
)

sealed class ThemeSettingKind {
    data class Slider(
        val min: Float,
        val max: Float,
        val defaultValue: Float,
        val unit: String = "",
    ) : ThemeSettingKind()

    data class Toggle(val defaultValue: Boolean) : ThemeSettingKind()

    data class ColorPick(val defaultHex: String) : ThemeSettingKind()
}

data class ThemeSetting(
    val key: String,
    val label: String,
    val kind: ThemeSettingKind,
)

private val schemeHeaderRegex = Regex("""/\*\s*@scheme\s+([^*\r\n]+?)\s*\*/""", RegexOption.IGNORE_CASE)
private val settingDirectiveRegex = Regex("""/\*\s*@setting\s+([^*\r\n]+?)\s*\*/""", RegexOption.IGNORE_CASE)
private val sliderSpecRegex = Regex("""slider\(\s*([-0-9.]+)\s*,\s*([-0-9.]+)\s*,\s*([-0-9.]+)\s*(?:,\s*([^)]+?)\s*)?\)""", RegexOption.IGNORE_CASE)
private val toggleSpecRegex = Regex("""toggle\(\s*(true|false|1|0)\s*\)""", RegexOption.IGNORE_CASE)
private val colorSpecRegex = Regex("""color\(\s*(#[0-9a-fA-F]{3,8})\s*\)""", RegexOption.IGNORE_CASE)

/**
 * Parses named color schemes declared via `/* @scheme Name */` sections inside CSS themes.
 */
fun parseThemeSchemes(css: String): List<ThemeScheme> {
    if (css.isBlank()) return emptyList()
    val matches = schemeHeaderRegex.findAll(css).toList()
    if (matches.isEmpty()) return emptyList()
    return matches.mapIndexedNotNull { idx, m ->
        val name = m.groupValues[1].trim()
        if (name.isEmpty()) return@mapIndexedNotNull null
        val start = m.range.last + 1
        val end = if (idx + 1 < matches.size) matches[idx + 1].range.first else css.length
        val body = css.substring(start, end).trim()
        if (body.isEmpty()) null else ThemeScheme(name = name, cssBody = body)
    }
}

/**
 * Parses declarative theme controls declared via:
 * `/* @setting --var-name | Label | slider(min,max,default,unit) */`
 * `/* @setting --var-name | Label | toggle(true) */`
 * `/* @setting --var-name | Label | color(#35E6FF) */`
 */
fun parseThemeSettings(css: String): List<ThemeSetting> {
    if (css.isBlank()) return emptyList()
    val out = mutableListOf<ThemeSetting>()
    val seen = HashSet<String>()
    for (m in settingDirectiveRegex.findAll(css)) {
        val parts = m.groupValues[1].split('|').map { it.trim() }
        if (parts.size < 3) continue
        val rawKey = parts[0]
        val key = if (rawKey.startsWith("--")) rawKey else "--$rawKey"
        if (!key.matches(Regex("""--[a-zA-Z0-9_-]+"""))) continue
        if (!seen.add(key.lowercase(Locale.US))) continue
        val label = parts[1].ifEmpty { key }
        val spec = parts[2]
        val kind: ThemeSettingKind? = sliderSpecRegex.matchEntire(spec)?.let { sm ->
            val min = sm.groupValues[1].toFloatOrNull() ?: return@let null
            val max = sm.groupValues[2].toFloatOrNull() ?: return@let null
            val def = sm.groupValues[3].toFloatOrNull() ?: min
            if (max <= min) return@let null
            ThemeSettingKind.Slider(min = min, max = max, defaultValue = def.coerceIn(min, max), unit = sm.groupValues[4].trim())
        } ?: toggleSpecRegex.matchEntire(spec)?.let { tm ->
            val v = tm.groupValues[1].lowercase(Locale.US)
            ThemeSettingKind.Toggle(defaultValue = v == "true" || v == "1")
        } ?: colorSpecRegex.matchEntire(spec)?.let { cm ->
            ThemeSettingKind.ColorPick(defaultHex = cm.groupValues[1])
        }
        if (kind != null) {
            out.add(ThemeSetting(key = key, label = label, kind = kind))
        }
    }
    return out
}

/**
 * Combines base theme CSS with the selected `@scheme` block and active `@setting` overrides.
 */
fun applyThemeSchemeAndSettings(
    baseCss: String,
    selectedScheme: ThemeScheme?,
    settingOverrides: Map<String, String>,
): String = buildString {
    if (baseCss.isNotBlank()) appendLine(baseCss.trim())
    if (selectedScheme != null && selectedScheme.cssBody.isNotBlank()) {
        appendLine()
        appendLine("/* @scheme ${selectedScheme.name} */")
        appendLine(selectedScheme.cssBody.trim())
    }
    if (settingOverrides.isNotEmpty()) {
        appendLine()
        settingOverrides.forEach { (key, value) ->
            val normKey = if (key.startsWith("--")) key else "--$key"
            if (normKey.matches(Regex("""--[a-zA-Z0-9_-]+""")) && value.isNotBlank() && !value.contains(';') && !value.contains('}')) {
                appendLine("$normKey: ${value.trim()};")
            }
        }
    }
}.trim()
