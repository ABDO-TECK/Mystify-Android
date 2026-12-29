package com.mystify.android.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

val LocalMystifyColors = staticCompositionLocalOf {
    MystifyPalette.resolve(MystifySkin.LIQUID_GLASS, null)
}

val LocalMystifyLook = staticCompositionLocalOf { MystifyLook.Glass }

val LocalMystifySkin = staticCompositionLocalOf { MystifySkin.LIQUID_GLASS }

@Composable
fun MystifyTheme(
    skin: MystifySkin = MystifySkin.LIQUID_GLASS,
    preset: MystifyPreset? = null,
    dynamicAccentColor: Int? = null,
    content: @Composable () -> Unit,
) {
    val target = MystifyPalette.resolve(skin, preset, dynamicAccentColor)
    val look = MystifyLook.of(skin)
    val snap = MystifySprings.snap<androidx.compose.ui.graphics.Color>()

    val animated = target.copy(
        bgTop = animateColorAsState(target.bgTop, snap, label = "bgTop").value,
        bgBottom = animateColorAsState(target.bgBottom, snap, label = "bgBottom").value,
        bgGlow = animateColorAsState(target.bgGlow, snap, label = "bgGlow").value,
        panel = animateColorAsState(target.panel, snap, label = "panel").value,
        raised = animateColorAsState(target.raised, snap, label = "raised").value,
        hover = animateColorAsState(target.hover, snap, label = "hover").value,
        text = animateColorAsState(target.text, snap, label = "text").value,
        muted = animateColorAsState(target.muted, snap, label = "muted").value,
        faint = animateColorAsState(target.faint, snap, label = "faint").value,
        accent = animateColorAsState(target.accent, snap, label = "accent").value,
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

    CompositionLocalProvider(
        LocalMystifyColors provides animated,
        LocalMystifyLook provides look,
        LocalMystifySkin provides skin,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MystifyTypography,
            content = content,
        )
    }
}
