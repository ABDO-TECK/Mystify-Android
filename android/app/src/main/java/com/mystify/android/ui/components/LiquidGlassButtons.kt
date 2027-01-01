package com.mystify.android.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mystify.android.ui.theme.LocalGlassOpacityScale
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifyPalette
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.MystifySprings

/**
 * Mirrors `vendor/rust-glass/src/widgets/button.rs` button variants.
 */
enum class GlassButtonStyle {
    Glass,
    Prominent,
    Clear,
    Tinted,
    Plain,
}

/**
 * Continuous capsule Liquid Glass button with touch-tracking glow, `0.96` spring press scale,
 * and clean Flat skin fallback.
 */
@Composable
fun MystifyGlassButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: GlassButtonStyle = GlassButtonStyle.Glass,
    enabled: Boolean = true,
    minHeight: Dp = 46.dp,
    tintColor: Color? = null,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val glassOpacityScale = LocalGlassOpacityScale.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val btnTintAlpha = computeScaledGlassTintAlpha(
        baseAlpha = if (style == GlassButtonStyle.Clear) 0.18f else 0.36f,
        opacityScale = glassOpacityScale,
        minAlpha = 0.06f,
        maxAlpha = 0.80f,
    )
    val btnShaderOpacity = computeScaledGlassShaderOpacity(
        baseOpacity = if (style == GlassButtonStyle.Clear) 0.72f else 0.84f,
        opacityScale = glassOpacityScale,
    )
    val btnFrostBase = computeGlassFrostTintColor(colors.panel, colors.raised, colors.isLight, glassOpacityScale)
    val shape = remember(isGlass) {
        if (isGlass) SquircleShape(999.dp, isCapsule = true) else CircleShape
    }
    val density = LocalDensity.current
    val backdrop = resolveActiveLiquidBackdrop()
    val insideGlass = LocalInsideGlassSurface.current
    val quality = LocalGlassQuality.current
    val useRealBackdrop = isGlass &&
        !insideGlass &&
        style in setOf(GlassButtonStyle.Glass, GlassButtonStyle.Clear, GlassButtonStyle.Tinted) &&
        backdrop != null &&
        shouldUseHardwareGlassShader(Build.VERSION.SDK_INT, quality)

    var pressed by remember { mutableStateOf(false) }
    var glowPos by remember { mutableStateOf<Offset?>(null) }

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = MystifySprings.press(),
        label = "glassBtnScale",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (pressed && enabled && isGlass) 0.55f else 0f,
        animationSpec = MystifySprings.snap(),
        label = "glassBtnGlow",
    )

    val effectiveAccent = tintColor ?: colors.accent
    val fgColor = when (style) {
        GlassButtonStyle.Prominent -> colors.ink
        GlassButtonStyle.Tinted -> effectiveAccent
        else -> colors.text
    }.let { if (enabled) it else it.copy(alpha = 0.45f) }

    val baseBg = when (style) {
        GlassButtonStyle.Prominent -> if (enabled) effectiveAccent else effectiveAccent.copy(alpha = 0.35f)
        GlassButtonStyle.Tinted -> effectiveAccent.copy(alpha = if (enabled) 0.20f else 0.10f)
        GlassButtonStyle.Clear -> colors.tone(if (enabled) (btnTintAlpha * 0.32f).coerceIn(0.03f, 0.24f) else 0.02f)
        GlassButtonStyle.Plain -> Color.Transparent
        GlassButtonStyle.Glass -> when {
            insideGlass -> btnFrostBase.copy(alpha = if (enabled) (btnTintAlpha * 0.75f).coerceIn(0.10f, 0.62f) else 0.08f)
            else -> btnFrostBase.copy(alpha = if (enabled) btnTintAlpha else 0.05f)
        }
    }

    val borderBrush = when {
        style == GlassButtonStyle.Plain -> null
        style == GlassButtonStyle.Prominent -> Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.08f))
        )
        style == GlassButtonStyle.Tinted -> Brush.verticalGradient(
            listOf(effectiveAccent.copy(alpha = 0.48f), effectiveAccent.copy(alpha = 0.16f))
        )
        insideGlass && style == GlassButtonStyle.Glass -> Brush.verticalGradient(
            listOf(colors.tone(0.42f), colors.tone(0.24f))
        )
        isGlass -> Brush.verticalGradient(
            listOf(
                colors.tone(0.32f),
                if (colors.isDynamicAccentActive) lerp(colors.tone(0.10f), effectiveAccent.copy(alpha = 0.36f), 0.45f) else colors.tone(0.10f),
                effectiveAccent.copy(alpha = if (colors.isDynamicAccentActive) 0.42f else 0.14f),
            )
        )
        else -> Brush.verticalGradient(listOf(colors.tone(0.16f), colors.tone(0.12f)))
    }

    Box(
        modifier = modifier
            .heightIn(min = minHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .then(
                if (useRealBackdrop) Modifier
                else Modifier.background(baseBg, shape)
            )
            .then(
                if (borderBrush != null) {
                    Modifier.border(
                        width = if (isGlass) 0.85.dp else 1.dp,
                        brush = borderBrush,
                        shape = shape,
                    )
                } else {
                    Modifier
                }
            )
            .pointerInput(enabled, onClick) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = { offset ->
                        glowPos = offset
                        pressed = true
                        val released = tryAwaitRelease()
                        pressed = false
                        if (released) {
                            onClick()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        if (useRealBackdrop) {
            RealLiquidGlassBackdropLayer(
                modifier = Modifier.matchParentSize(),
                cornerRadiusPx = with(density) { minHeight.toPx() * 0.5f },
                tintColor = when (style) {
                    GlassButtonStyle.Tinted -> effectiveAccent.copy(alpha = (btnTintAlpha * 0.70f).coerceIn(0.14f, 0.48f))
                    GlassButtonStyle.Clear -> btnFrostBase.copy(alpha = (btnTintAlpha * 0.65f).coerceIn(0.06f, 0.50f))
                    else -> btnFrostBase.copy(alpha = btnTintAlpha)
                },
                opacity = btnShaderOpacity,
                preset = if (style == GlassButtonStyle.Clear) GlassMaterialPreset.CLEAR else GlassMaterialPreset.REGULAR,
                isCapsule = true,
                isLight = colors.isLight,
                glow = glowAlpha,
                glowPos = glowPos,
            )
        }

        // Subtle luminous rim highlight under press for Prominent buttons.
        if (style == GlassButtonStyle.Prominent && glowAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.White.copy(alpha = glowAlpha * 0.18f)),
            )
        }

        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.padding(end = 2.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            trailingIcon?.invoke()
        }
    }
}

/**
 * Contextual icon cross-fade (`scale 0.25 -> 1f` + opacity) matching `.agents/skills/better-motion`.
 */
@Composable
fun ContextualIconSwap(
    icon: ImageVector,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = icon,
        transitionSpec = {
            (fadeIn(tween(150)) + scaleIn(initialScale = 0.25f, animationSpec = tween(180))) togetherWith
                (fadeOut(tween(110)) + scaleOut(targetScale = 0.25f, animationSpec = tween(120)))
        },
        label = "contextualIconSwap",
    ) { targetIcon ->
        Icon(
            imageVector = targetIcon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier,
        )
    }
}

/**
 * Hairline `1px` optical cover outline (`white/10%` dark, `black/10%` light) per `.agents/skills/better-ui`.
 */
fun Modifier.mystifyCoverOutline(
    colors: MystifyPalette,
    shape: Shape,
): Modifier = this.border(
    width = 0.5.dp,
    color = if (colors.isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.10f),
    shape = shape,
)
