package com.mystify.android.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Exact brand color constants extracted from upstream Mystify `crates/mystify/src/ui_kit.rs`.
 */
object MystifyBrandColors {
    val White = Color(0xFFFAF9FF)
    val Muted = Color(0xFFB9B7CB)
    val Faint = Color(0xFF9896AF)
    val Accent = Color(0xFFC0ADFF)
    val Ink = Color(0xFF1B1033)
    val Pink = Color(0xFFFF83AC)
    val SpotifyGreen = Color(0xFF1ED760)

    // Default Liquid Glass backdrop gradient & glow seed.
    val GlassBgTop = Color(0xFF211C38)
    val GlassBgBottom = Color(0xFF090911)
    val WelcomeGlowSeed = Color(0xFF8056FA)

    // Welcome equalizer bar gradient (Liquid Glass).
    val WaveTop = Color(0xFFFFDBFF)
    val WaveBottom = Color(0xFF9670FF)

    // Flat Mystify (`Skin::Spotify`) defaults from `crates/mystify/src/spotify.rs`.
    val FlatBg = Color(0xFF000000)
    val FlatPanel = Color(0xFF121212)
    val FlatRaised = Color(0xFF1F1F1F)
    val FlatHover = Color(0xFF2A2A2A)
    val FlatPopup = Color(0xFF282828)
}

/**
 * Mirrors upstream `model::Skin`.
 */
enum class MystifySkin {
    LIQUID_GLASS,
    MYSTIFY_FLAT,
}

/**
 * Mirrors upstream `ui_kit::Look` metrics in dp.
 */
@Immutable
data class MystifyLook(
    val blur: Dp,
    val tint: Float,
    val lightCap: Float,
    val panelRadius: Dp,
    val gap: Dp,
    val rowHeight: Dp,
    val cardWidth: Dp,
    val cardSpacing: Dp,
) {
    companion object {
        val Glass = MystifyLook(
            blur = 28.dp,
            tint = 0.22f,
            lightCap = 54f / 255f,
            panelRadius = 26.dp,
            gap = 12.dp,
            rowHeight = 48.dp,
            cardWidth = 168.dp,
            cardSpacing = 18.dp,
        )

        val Flat = MystifyLook(
            blur = 0.dp,
            tint = 1.0f,
            lightCap = 54f / 255f,
            panelRadius = 8.dp,
            gap = 8.dp,
            rowHeight = 50.dp,
            cardWidth = 155.dp,
            cardSpacing = 20.dp,
        )

        fun of(skin: MystifySkin): MystifyLook = when (skin) {
            MystifySkin.LIQUID_GLASS -> Glass
            MystifySkin.MYSTIFY_FLAT -> Flat
        }
    }
}

/**
 * Mirrors upstream `themes::Preset` (all 15 built-in color themes from `themes.rs`).
 */
@Immutable
data class MystifyPreset(
    val id: String,
    val name: String,
    val base: Color,
    val panel: Color,
    val raised: Color,
    val hover: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
) {
    companion object {
        val All: List<MystifyPreset> = listOf(
            MystifyPreset("catppuccin", "Catppuccin Mocha", Color(0xFF11111B), Color(0xFF1E1E2E), Color(0xFF313244), Color(0xFF45475A), Color(0xFFCDD6F4), Color(0xFFB4BBD6), Color(0xFFCBA6F7)),
            MystifyPreset("dracula", "Dracula", Color(0xFF191A21), Color(0xFF282A36), Color(0xFF363948), Color(0xFF44475A), Color(0xFFF8F8F2), Color(0xFFB9BFDA), Color(0xFFBD93F9)),
            MystifyPreset("nord", "Nord", Color(0xFF242933), Color(0xFF2E3440), Color(0xFF3B4252), Color(0xFF434C5E), Color(0xFFECEFF4), Color(0xFFC3CBD9), Color(0xFF88C0D0)),
            MystifyPreset("gruvbox", "Gruvbox", Color(0xFF1D2021), Color(0xFF282828), Color(0xFF3C3836), Color(0xFF504945), Color(0xFFEBDBB2), Color(0xFFC9BAA0), Color(0xFFFABD2F)),
            MystifyPreset("tokyo-night", "Tokyo Night", Color(0xFF13131A), Color(0xFF1A1B26), Color(0xFF292E42), Color(0xFF3B4261), Color(0xFFC0CAF5), Color(0xFFA9B1D6), Color(0xFF7AA2F7)),
            MystifyPreset("rose-pine", "Rosé Pine", Color(0xFF13111C), Color(0xFF1F1D2E), Color(0xFF2A2740), Color(0xFF403D52), Color(0xFFE0DEF4), Color(0xFFAAA6C3), Color(0xFFEBBCBA)),
            MystifyPreset("everforest", "Everforest", Color(0xFF1E2326), Color(0xFF2D353B), Color(0xFF36403F), Color(0xFF434E53), Color(0xFFE0D5BA), Color(0xFFB5BFB0), Color(0xFFA7C080)),
            MystifyPreset("solarized", "Solarized Dark", Color(0xFF00212B), Color(0xFF002B36), Color(0xFF073642), Color(0xFF11485A), Color(0xFFEEE8D5), Color(0xFFA3B1B1), Color(0xFF2AA198)),
            MystifyPreset("one-dark", "One Dark", Color(0xFF1B1E23), Color(0xFF282C34), Color(0xFF353B45), Color(0xFF3E4451), Color(0xFFDCE0E8), Color(0xFFB3BAC6), Color(0xFF61AFEF)),
            MystifyPreset("midnight", "Midnight", Color(0xFF000000), Color(0xFF0A0A0A), Color(0xFF181818), Color(0xFF262626), Color(0xFFFFFFFF), Color(0xFFB0B0B0), Color(0xFFE8E8E8)),
            MystifyPreset("synthwave", "Synthwave", Color(0xFF150D26), Color(0xFF241B3A), Color(0xFF352954), Color(0xFF473870), Color(0xFFFFFFFF), Color(0xFFC0B3E0), Color(0xFFFF7EDB)),
            MystifyPreset("ocean", "Ocean", Color(0xFF06141F), Color(0xFF0B2030), Color(0xFF123047), Color(0xFF1B4260), Color(0xFFE6F4FF), Color(0xFF9CBDD4), Color(0xFF38BDF8)),
            MystifyPreset("sunset", "Sunset", Color(0xFF1A0E14), Color(0xFF28141D), Color(0xFF3D1F2A), Color(0xFF55293A), Color(0xFFFFEEE6), Color(0xFFDAB3AB), Color(0xFFFF8A5C)),
            MystifyPreset("forest", "Forest", Color(0xFF0B1510), Color(0xFF12211A), Color(0xFF1C3227), Color(0xFF274436), Color(0xFFE9F5EC), Color(0xFFA3C2AE), Color(0xFF5FD38D)),
            MystifyPreset("cherry", "Cherry", Color(0xFF17090E), Color(0xFF240F16), Color(0xFF3A1823), Color(0xFF522232), Color(0xFFFFE9EE), Color(0xFFDCAEB9), Color(0xFFFF6B95)),
        )

        fun find(id: String?): MystifyPreset? = if (id.isNullOrEmpty()) null else All.firstOrNull { it.id == id }
    }
}

/**
 * Computes perceived luminance matching `rust-glass`'s light-theme switch (`luma > 0.5`).
 */
fun Color.perceivedLuma(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/**
 * Derives a readable UI accent from a raw 24-bit cover RGB integer (`0xRRGGBB`) using pure
 * Kotlin RGB-HSL math so both Android runtime and host JVM unit tests produce identical output.
 */
fun deriveReadableAccent(rawRgb: Int, background: Color): Color {
    val r = ((rawRgb shr 16) and 0xFF) / 255f
    val g = ((rawRgb shr 8) and 0xFF) / 255f
    val b = (rawRgb and 0xFF) / 255f

    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    var l = (max + min) * 0.5f
    var s = if (delta == 0f) 0f else delta / (1f - kotlin.math.abs(2f * l - 1f))
    val h = when {
        delta == 0f -> 0f
        max == r -> ((g - b) / delta + (if (g < b) 6f else 0f)) / 6f
        max == g -> ((b - r) / delta + 2f) / 6f
        else -> ((r - g) / delta + 4f) / 6f
    }

    // Keep neutral covers soft; enrich colorful covers for Liquid Glass readability.
    s = if (s < 0.08f) s else s.coerceIn(0.45f, 0.85f)
    l = if (background.perceivedLuma() > 0.5f) {
        l.coerceIn(0.28f, 0.44f)
    } else {
        l.coerceIn(0.62f, 0.78f)
    }

    return hslToColor(h, s, l)
}

private fun hslToColor(h: Float, s: Float, l: Float): Color {
    if (s == 0f) return Color(l, l, l, 1f)
    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
    val p = 2f * l - q
    fun hue2rgb(tRaw: Float): Float {
        var t = tRaw
        if (t < 0f) t += 1f
        if (t > 1f) t -= 1f
        return when {
            t < 1f / 6f -> p + (q - p) * 6f * t
            t < 1f / 2f -> q
            t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
            else -> p
        }
    }
    return Color(
        red = hue2rgb(h + 1f / 3f).coerceIn(0f, 1f),
        green = hue2rgb(h).coerceIn(0f, 1f),
        blue = hue2rgb(h - 1f / 3f).coerceIn(0f, 1f),
        alpha = 1f,
    )
}

/**
 * Computes contrasting foreground ink (`dark` or `white`) for a solid accent button.
 */
fun contrastingInk(fill: Color, fallbackDark: Color = MystifyBrandColors.Ink): Color =
    if (fill.perceivedLuma() > 0.55f) fallbackDark else MystifyBrandColors.White

/**
 * Resolved color palette for the active skin + preset.
 */
@Immutable
data class MystifyPalette(
    val bgTop: Color,
    val bgBottom: Color,
    val bgGlow: Color,
    val panel: Color,
    val raised: Color,
    val hover: Color,
    val popup: Color,
    val text: Color,
    val muted: Color,
    val faint: Color,
    val accent: Color,
    val secondaryAccent: Color = accent,
    val bgGlowSecondary: Color = Color.Transparent,
    val ink: Color,
    val playBg: Color,
    val playColor: Color,
    val panelBorder: Color? = null,
    val success: Color = MystifyBrandColors.SpotifyGreen,
    val danger: Color = MystifyBrandColors.Pink,
    val warning: Color = Color(0xFFFFB74D),
    val scrim: Color = Color(0xFF06060D),
    val isDynamicAccentActive: Boolean = false,
) {
    val isLight: Boolean
        get() = bgTop.perceivedLuma() > 0.5f

    /**
     * Mirrors upstream `ui_kit::tone(alpha)`.
     */
    fun tone(alpha: Float): Color = if (isLight) {
        Color.Black.copy(alpha = (alpha * 0.8f).coerceIn(0f, 1f))
    } else {
        Color.White.copy(alpha = alpha.coerceIn(0f, 1f))
    }

    companion object {
        fun resolve(
            skin: MystifySkin,
            preset: MystifyPreset?,
            dynamicAccentColor: Int? = null,
            coverPalette: ExtractedCoverPalette? = null,
        ): MystifyPalette {
            val base = resolveBase(skin, preset)
            if (coverPalette != null) {
                val primary = deriveReadableAccent(coverPalette.primaryRgb, base.bgTop)
                val secondary = deriveReadableAccent(coverPalette.secondaryRgb, base.bgTop)
                val deepColor = Color(
                    red = ((coverPalette.deepRgb ushr 16) and 0xFF) / 255f,
                    green = ((coverPalette.deepRgb ushr 8) and 0xFF) / 255f,
                    blue = (coverPalette.deepRgb and 0xFF) / 255f,
                    alpha = 1f,
                )
                val ink = contrastingInk(primary, base.ink)
                val isGlass = skin == MystifySkin.LIQUID_GLASS
                val tintedBgTop = if (isGlass && base.bgTop.perceivedLuma() > 0.005f) {
                    lerp(base.bgTop, deepColor, 0.30f)
                } else {
                    base.bgTop
                }
                return base.copy(
                    bgTop = tintedBgTop,
                    accent = primary,
                    secondaryAccent = secondary,
                    playBg = primary,
                    playColor = ink,
                    bgGlow = if (isGlass) primary.copy(alpha = if (preset == null) 0.44f else 0.34f) else Color.Transparent,
                    bgGlowSecondary = if (isGlass) secondary.copy(alpha = if (preset == null) 0.34f else 0.26f) else Color.Transparent,
                    isDynamicAccentActive = true,
                )
            }
            if (dynamicAccentColor == null) return base
            val accent = deriveReadableAccent(dynamicAccentColor, base.bgTop)
            val ink = contrastingInk(accent, base.ink)
            val glow = if (skin == MystifySkin.LIQUID_GLASS) {
                accent.copy(alpha = if (preset == null) 0.42f else 0.26f)
            } else {
                Color.Transparent
            }
            return base.copy(
                accent = accent,
                secondaryAccent = accent,
                playBg = accent,
                playColor = ink,
                bgGlow = glow,
                bgGlowSecondary = if (skin == MystifySkin.LIQUID_GLASS) glow.copy(alpha = glow.alpha * 0.65f) else Color.Transparent,
                isDynamicAccentActive = true,
            )
        }

        private fun resolveBase(skin: MystifySkin, preset: MystifyPreset?): MystifyPalette {
            if (preset == null) {
                return when (skin) {
                    MystifySkin.LIQUID_GLASS -> MystifyPalette(
                        bgTop = MystifyBrandColors.GlassBgTop,
                        bgBottom = MystifyBrandColors.GlassBgBottom,
                        bgGlow = MystifyBrandColors.WelcomeGlowSeed.copy(alpha = 0.46f),
                        panel = Color.White.copy(alpha = 0.08f),
                        raised = Color.White.copy(alpha = 0.14f),
                        hover = Color.White.copy(alpha = 0.20f),
                        popup = Color(0xFF1F1A34),
                        text = MystifyBrandColors.White,
                        muted = MystifyBrandColors.Muted,
                        faint = MystifyBrandColors.Faint,
                        accent = MystifyBrandColors.Accent,
                        ink = MystifyBrandColors.Ink,
                        playBg = MystifyBrandColors.Accent,
                        playColor = MystifyBrandColors.Ink,
                    )
                    MystifySkin.MYSTIFY_FLAT -> MystifyPalette(
                        bgTop = MystifyBrandColors.FlatBg,
                        bgBottom = MystifyBrandColors.FlatBg,
                        bgGlow = Color.Transparent,
                        panel = MystifyBrandColors.FlatPanel,
                        raised = MystifyBrandColors.FlatRaised,
                        hover = MystifyBrandColors.FlatHover,
                        popup = MystifyBrandColors.FlatPopup,
                        text = MystifyBrandColors.White,
                        muted = MystifyBrandColors.Muted,
                        faint = MystifyBrandColors.Faint,
                        accent = MystifyBrandColors.SpotifyGreen,
                        ink = MystifyBrandColors.FlatBg,
                        playBg = MystifyBrandColors.SpotifyGreen,
                        playColor = MystifyBrandColors.FlatBg,
                    )
                }
            }

            val faint = lerp(preset.muted, preset.panel, 0.22f)
            return when (skin) {
                MystifySkin.LIQUID_GLASS -> MystifyPalette(
                    bgTop = lerp(preset.panel, preset.raised, 0.5f),
                    bgBottom = preset.base,
                    bgGlow = preset.accent.copy(alpha = 0.22f),
                    panel = preset.panel.copy(alpha = 0.55f),
                    raised = preset.raised.copy(alpha = 0.65f),
                    hover = preset.hover.copy(alpha = 0.72f),
                    popup = preset.raised,
                    text = preset.text,
                    muted = preset.muted,
                    faint = faint,
                    accent = preset.accent,
                    ink = preset.base,
                    playBg = preset.accent,
                    playColor = preset.base,
                )
                MystifySkin.MYSTIFY_FLAT -> MystifyPalette(
                    bgTop = preset.base,
                    bgBottom = preset.base,
                    bgGlow = Color.Transparent,
                    panel = preset.panel,
                    raised = preset.raised,
                    hover = preset.hover,
                    popup = preset.raised,
                    text = preset.text,
                    muted = preset.muted,
                    faint = faint,
                    accent = preset.accent,
                    ink = preset.base,
                    playBg = preset.accent,
                    playColor = preset.base,
                )
            }
        }
    }
}
