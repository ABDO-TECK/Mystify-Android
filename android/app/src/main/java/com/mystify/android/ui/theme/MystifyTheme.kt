package com.mystify.android.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.os.ConfigurationCompat
import com.mystify.android.core.LocaleHelper

val LocalMystifyColors = staticCompositionLocalOf {
    MystifyPalette.resolve(MystifySkin.LIQUID_GLASS, null)
}

val LocalMystifyLook = staticCompositionLocalOf { MystifyLook.Glass }

val LocalMystifySkin = staticCompositionLocalOf { MystifySkin.LIQUID_GLASS }

val LocalGlassOpacityScale = staticCompositionLocalOf { 1.0f }

@Composable
fun MystifyTheme(
    skin: MystifySkin = MystifySkin.LIQUID_GLASS,
    preset: MystifyPreset? = null,
    dynamicAccentColor: Int? = null,
    dynamicCoverPalette: ExtractedCoverPalette? = null,
    galleryTheme: MystifyGalleryTheme? = null,
    cssOverrides: CssThemeOverrides? = null,
    glassOpacityScale: Float = 1f,
    panelRadiusOverrideDp: Float? = null,
    content: @Composable () -> Unit,
) {
    val effectiveSkin = cssOverrides?.skin ?: galleryTheme?.skin ?: skin
    val basePalette = if (galleryTheme != null) {
        if (dynamicCoverPalette != null) {
            val accent = deriveReadableAccent(dynamicCoverPalette.primaryRgb, galleryTheme.palette.bgTop)
            val secondary = deriveReadableAccent(dynamicCoverPalette.secondaryRgb, galleryTheme.palette.bgTop)
            val ink = contrastingInk(accent, galleryTheme.palette.ink)
            galleryTheme.palette.copy(
                accent = accent,
                secondaryAccent = secondary,
                playBg = accent,
                playColor = ink,
                ink = ink,
                bgGlow = if (effectiveSkin == MystifySkin.LIQUID_GLASS) accent.copy(alpha = 0.36f) else androidx.compose.ui.graphics.Color.Transparent,
                bgGlowSecondary = if (effectiveSkin == MystifySkin.LIQUID_GLASS) secondary.copy(alpha = 0.28f) else androidx.compose.ui.graphics.Color.Transparent,
            )
        } else if (dynamicAccentColor != null) {
            val accent = deriveReadableAccent(dynamicAccentColor, galleryTheme.palette.bgTop)
            val ink = contrastingInk(accent, galleryTheme.palette.ink)
            galleryTheme.palette.copy(
                accent = accent,
                secondaryAccent = accent,
                playBg = accent,
                playColor = ink,
                ink = ink,
                bgGlow = if (effectiveSkin == MystifySkin.LIQUID_GLASS) accent.copy(alpha = 0.36f) else androidx.compose.ui.graphics.Color.Transparent,
                bgGlowSecondary = if (effectiveSkin == MystifySkin.LIQUID_GLASS) accent.copy(alpha = 0.22f) else androidx.compose.ui.graphics.Color.Transparent,
            )
        } else {
            galleryTheme.palette
        }
    } else {
        MystifyPalette.resolve(effectiveSkin, preset, dynamicAccentColor, dynamicCoverPalette)
    }
    val overridden = applyCssOverrides(basePalette, cssOverrides)
    val opacityFactor = (cssOverrides?.glassOpacity ?: glassOpacityScale).coerceIn(0.3f, 1.5f)
    val target = if (effectiveSkin == MystifySkin.LIQUID_GLASS && opacityFactor != 1f) {
        overridden.copy(panel = overridden.panel.copy(alpha = (overridden.panel.alpha * opacityFactor).coerceIn(0.05f, 0.92f)))
    } else {
        overridden
    }
    val baseLook = MystifyLook.of(effectiveSkin)
    val radiusDp = cssOverrides?.panelRadiusDp ?: panelRadiusOverrideDp ?: galleryTheme?.panelRadiusDp
    val look = if (radiusDp != null) {
        baseLook.copy(panelRadius = androidx.compose.ui.unit.Dp(radiusDp.coerceIn(0f, 44f)))
    } else {
        baseLook
    }
    val snap = MystifySprings.snap<androidx.compose.ui.graphics.Color>()

    val animated = target.copy(
        bgTop = animateColorAsState(target.bgTop, snap, label = "bgTop").value,
        bgBottom = animateColorAsState(target.bgBottom, snap, label = "bgBottom").value,
        bgGlow = animateColorAsState(target.bgGlow, snap, label = "bgGlow").value,
        bgGlowSecondary = animateColorAsState(target.bgGlowSecondary, snap, label = "bgGlowSecondary").value,
        panel = animateColorAsState(target.panel, snap, label = "panel").value,
        raised = animateColorAsState(target.raised, snap, label = "raised").value,
        hover = animateColorAsState(target.hover, snap, label = "hover").value,
        text = animateColorAsState(target.text, snap, label = "text").value,
        muted = animateColorAsState(target.muted, snap, label = "muted").value,
        faint = animateColorAsState(target.faint, snap, label = "faint").value,
        accent = animateColorAsState(target.accent, snap, label = "accent").value,
        secondaryAccent = animateColorAsState(target.secondaryAccent, snap, label = "secondaryAccent").value,
        ink = animateColorAsState(target.ink, snap, label = "ink").value,
        playBg = animateColorAsState(target.playBg, snap, label = "playBg").value,
        playColor = animateColorAsState(target.playColor, snap, label = "playColor").value,
    )

    val colorScheme = if (animated.isLight) {
        lightColorScheme(
            primary = animated.accent,
            onPrimary = animated.ink,
            background = animated.bgBottom,
            onBackground = animated.text,
            surface = animated.popup,
            onSurface = animated.text,
            surfaceVariant = animated.raised,
            onSurfaceVariant = animated.muted,
        )
    } else {
        darkColorScheme(
            primary = animated.accent,
            onPrimary = animated.ink,
            background = animated.bgBottom,
            onBackground = animated.text,
            surface = animated.popup,
            onSurface = animated.text,
            surfaceVariant = animated.raised,
            onSurfaceVariant = animated.muted,
        )
    }

    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val savedTag = remember(context, configuration) { LocaleHelper.savedLanguageTag(context) }
    val activeLocaleTag = if (savedTag.isNotEmpty()) {
        savedTag
    } else {
        ConfigurationCompat.getLocales(configuration).get(0)?.toLanguageTag()
    }
    val isArabic = shouldUseArabicTypography(activeLocaleTag)
    val layoutDirection = if (LocaleHelper.isRtlLanguageTag(activeLocaleTag)) {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }
    val typography = remember(isArabic) { mystifyTypography(isArabic) }

    CompositionLocalProvider(
        LocalMystifyColors provides animated,
        LocalMystifyLook provides look,
        LocalMystifySkin provides effectiveSkin,
        LocalGlassOpacityScale provides opacityFactor,
        LocalLayoutDirection provides layoutDirection,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}
