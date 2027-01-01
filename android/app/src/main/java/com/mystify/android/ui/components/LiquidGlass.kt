package com.mystify.android.ui.components

import android.os.Build
import android.os.PowerManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mystify.android.R
import com.mystify.android.ui.theme.LocalGlassOpacityScale
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifyLook
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifyBrandColors
import com.mystify.android.ui.theme.MystifySkin
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Reproduces upstream `ui_kit::background_bleed`:
 * - Diagonal gradient (`bgTop` → `bgBottom`) along vector `(0.25, 1.0)`.
 * - Ambient soft radial glow centered at `(0.68w, 0.04h)` with `(1 - r²)³` falloff.
 * Cached via `drawWithCache` so gradients are only rebuilt when colors or bounds change.
 */
@Composable
fun MystifyBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalMystifyColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val bgBrush = Brush.linearGradient(
                    colors = listOf(colors.bgTop, colors.bgBottom),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.25f, h),
                )
                val glowBrush = if (colors.bgGlow.alpha > 0.001f) {
                    Brush.radialGradient(
                        0.0f to colors.bgGlow,
                        0.28f to colors.bgGlow.copy(alpha = colors.bgGlow.alpha * 0.52f),
                        0.58f to colors.bgGlow.copy(alpha = colors.bgGlow.alpha * 0.16f),
                        0.82f to colors.bgGlow.copy(alpha = colors.bgGlow.alpha * 0.03f),
                        1.0f to Color.Transparent,
                        center = Offset(w * 0.68f, h * 0.04f),
                        radius = maxOf(w, h) * 1.25f,
                    )
                } else {
                    null
                }
                val secondaryBase = if (colors.bgGlowSecondary.alpha > 0.001f) {
                    colors.bgGlowSecondary
                } else {
                    colors.accent.copy(alpha = colors.bgGlow.alpha * 0.24f)
                }
                val secondaryGlow = if (secondaryBase.alpha > 0.001f) {
                    Brush.radialGradient(
                        0.0f to secondaryBase,
                        0.45f to secondaryBase.copy(alpha = secondaryBase.alpha * 0.42f),
                        0.78f to secondaryBase.copy(alpha = secondaryBase.alpha * 0.08f),
                        1.0f to Color.Transparent,
                        center = Offset(w * 0.14f, h * 0.86f),
                        radius = maxOf(w, h) * 0.92f,
                    )
                } else {
                    null
                }
                val centerMix = if (colors.bgGlow.alpha > 0.001f && secondaryBase.alpha > 0.001f) {
                    val mixed = lerp(colors.bgGlow, secondaryBase, 0.5f)
                    Brush.radialGradient(
                        0.0f to mixed.copy(alpha = (mixed.alpha * 0.34f).coerceAtMost(0.24f)),
                        0.55f to mixed.copy(alpha = (mixed.alpha * 0.10f).coerceAtMost(0.08f)),
                        1.0f to Color.Transparent,
                        center = Offset(w * 0.42f, h * 0.48f),
                        radius = maxOf(w, h) * 0.76f,
                    )
                } else {
                    null
                }
                onDrawBehind {
                    drawRect(brush = bgBrush)
                    if (glowBrush != null) drawRect(brush = glowBrush)
                    if (secondaryGlow != null) drawRect(brush = secondaryGlow)
                    if (centerMix != null) drawRect(brush = centerMix)
                }
            },
        content = content,
    )
}

/**
 * Maps the user's Glass Opacity setting (`0.40f..1.40f`) smoothly to `0f..1f`.
 * Non-finite inputs default to `0.6f` (balanced neutral frost).
 */
fun normalizeGlassOpacityProgress(opacityScale: Float): Float {
    if (!opacityScale.isFinite()) return 0.6f
    return ((opacityScale - 0.40f) / 1.00f).coerceIn(0f, 1f)
}

/**
 * Scales a glass surface tint alpha perceptibly across `40%..140%`:
 * crystal-clear at `40%` (`minAlpha + baseAlpha * 0.18f`) up to rich frosted at `140%`.
 */
fun computeScaledGlassTintAlpha(
    baseAlpha: Float,
    opacityScale: Float,
    minAlpha: Float = 0.05f,
    maxAlpha: Float = 0.84f,
): Float {
    val safeMin = if (minAlpha.isFinite()) minAlpha.coerceIn(0f, 1f) else 0.05f
    val safeMax = if (maxAlpha.isFinite()) maxAlpha.coerceIn(safeMin, 1f) else 0.84f
    val safeBase = if (baseAlpha.isFinite()) baseAlpha.coerceIn(safeMin, safeMax) else safeMin
    val t = normalizeGlassOpacityProgress(opacityScale)
    val low = (safeMin + safeBase * 0.18f).coerceIn(safeMin, safeMax)
    val high = (safeBase + (safeMax - safeBase) * 0.88f).coerceIn(low, safeMax)
    return (low + (high - low) * t).coerceIn(safeMin, safeMax)
}

/**
 * Scales the AGSL shader `iOpacity` uniform from ~`0.42f` at `40%` up to `0.96f` at `140%`
 * so optical refraction tint, luminance compression, and frost density respond immediately.
 */
fun computeScaledGlassShaderOpacity(baseOpacity: Float, opacityScale: Float): Float {
    val safeBase = if (baseOpacity.isFinite()) baseOpacity.coerceIn(0.20f, 0.96f) else 0.86f
    val t = normalizeGlassOpacityProgress(opacityScale)
    val low = (safeBase * 0.48f).coerceIn(0.32f, 0.56f)
    val high = (safeBase + (0.96f - safeBase) * 0.90f).coerceIn(low, 0.96f)
    return (low + (high - low) * t).coerceIn(0.32f, 0.96f)
}

/**
 * Blends `panel` toward `raised` and a subtle frost lift as Glass Opacity rises so even
 * Midnight / AMOLED `#000000` presets visibly frost up instead of blending black on black.
 */
fun computeGlassFrostTintColor(
    panel: Color,
    raised: Color,
    isLight: Boolean,
    opacityScale: Float,
): Color {
    val t = normalizeGlassOpacityProgress(opacityScale)
    val baseBlend = lerp(panel.copy(alpha = 1f), raised.copy(alpha = 1f), (0.25f + 0.55f * t).coerceIn(0f, 1f))
    val frostLift = if (isLight) Color.White else Color(0xFFDCD8F0)
    val liftAmount = if (isLight) (0.08f + 0.22f * t) else (0.02f + 0.14f * t)
    return lerp(baseBlend, frostLift, liftAmount.coerceIn(0f, 0.35f))
}

/**
 * Adaptive surface faithfully reproducing upstream `vendor/rust-glass` panels in Liquid Glass mode
 * and flat opaque panels in Mystify Flat mode.
 *
 * Tiering:
 * - Android 13+ (API 33+): Continuous `SquircleShape` + hardware AGSL `RuntimeShader` optical bevel/rim.
 * - Android 12 (API 31–32): Continuous `SquircleShape` + multi-stop frosted fill & directional specular rim.
 * - Android 8–11 (API 26–30): Lightweight translucent glass fallback preserving the squircle silhouette.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp? = null,
    padding: Dp = 20.dp,
    borderColor: Color? = null,
    useShader: Boolean = true,
    material: GlassMaterialPreset = GlassMaterialPreset.THICK,
    isCapsule: Boolean = false,
    useBackdrop: Boolean = true,
    explicitBackdrop: LiquidBackdropState? = null,
    extraOffsetY: () -> Float = { 0f },
    isAnimating: Boolean = false,
    overlayFrosted: Boolean = false,
    staticBackdropOffset: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalMystifyColors.current
    val look = LocalMystifyLook.current
    val skin = LocalMystifySkin.current
    val quality = LocalGlassQuality.current
    val glassOpacityScale = LocalGlassOpacityScale.current
    val radius = cornerRadius ?: look.panelRadius
    val density = LocalDensity.current
    val backdrop = explicitBackdrop ?: resolveActiveLiquidBackdrop()
    val tier = remember { resolveGlassRenderTier(Build.VERSION.SDK_INT) }
    val useHardwareShader = shouldUseHardwareGlassShader(Build.VERSION.SDK_INT, quality)
    val canUseRealBackdrop = useBackdrop &&
        useShader &&
        backdrop != null &&
        useHardwareShader

    if (skin == MystifySkin.LIQUID_GLASS) {
        val shape = remember(radius, isCapsule) { SquircleShape(radius, isCapsule = isCapsule) }
        val rimBrush = remember(borderColor, colors.panelBorder, colors.isLight, colors.accent, material) {
            val baseRim = borderColor ?: colors.panelBorder
            Brush.linearGradient(
                colors = listOf(
                    baseRim ?: colors.tone(0.32f * material.rim.coerceAtLeast(0.65f)),
                    baseRim?.copy(alpha = (baseRim.alpha * 0.45f).coerceAtLeast(0.14f)) ?: colors.tone(0.08f),
                    baseRim?.copy(alpha = (baseRim.alpha * 0.65f).coerceAtLeast(0.18f)) ?: colors.tone(0.16f),
                    baseRim?.copy(alpha = (baseRim.alpha * 0.90f).coerceAtLeast(0.24f)) ?: colors.accent.copy(alpha = 0.16f),
                ),
                start = Offset.Zero,
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
            )
        }
        val radiusPx = with(density) { radius.toPx() }
        val opacityProgress = normalizeGlassOpacityProgress(glassOpacityScale)
        val frostTintBase = computeGlassFrostTintColor(
            panel = colors.panel,
            raised = colors.raised,
            isLight = colors.isLight,
            opacityScale = glassOpacityScale,
        )
        val baseTintAlpha = if (material == GlassMaterialPreset.CLEAR) 0.24f else 0.42f
        val scaledTintAlpha = computeScaledGlassTintAlpha(baseTintAlpha, glassOpacityScale)
        val scaledShaderOpacity = computeScaledGlassShaderOpacity(0.88f, glassOpacityScale)
        val effectiveOpacity = scaledTintAlpha.coerceIn(0.08f, 0.88f)
        val shadowAlpha = if (
            quality == GlassQuality.HIGH &&
            (material == GlassMaterialPreset.THICK || material == GlassMaterialPreset.REGULAR)
        ) {
            material.shadow * (if (colors.isLight) 0.45f else 0.90f)
        } else {
            0f
        }
        val shadowColor = remember(colors.scrim, colors.accent) {
            androidx.compose.ui.graphics.lerp(colors.scrim, colors.accent, 0.18f)
        }

        Box(
            modifier = modifier
                .liquidOuterShadow(
                    shape = shape,
                    shadowColor = shadowColor,
                    alpha = shadowAlpha,
                    radiusPx = with(density) { (material.shadowRadius * 0.65f).dp.toPx() },
                    offsetYPx = with(density) { (material.shadowY * 0.6f).dp.toPx() },
                )
                .clip(shape)
                .then(
                    if (canUseRealBackdrop) {
                        Modifier
                    } else if (
                        useShader &&
                        useHardwareShader &&
                        tier == GlassRenderTier.AGSL_SHADER &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        Modifier.agslLiquidGlassSurface(
                            cornerRadiusPx = radiusPx,
                            panelColor = frostTintBase,
                            accentColor = colors.accent,
                            rimColor = borderColor ?: colors.panelBorder ?: colors.tone(0.95f),
                            opacity = effectiveOpacity,
                            refractionStrength = (material.refraction / 40f).coerceIn(0.12f, 0.9f),
                            rimIntensity = material.rim,
                            preset = material,
                            isCapsule = isCapsule,
                            isLight = colors.isLight,
                        )
                    } else {
                        Modifier.background(
                            brush = if (overlayFrosted) {
                                Brush.verticalGradient(
                                    colors = listOf(
                                        colors.popup.copy(alpha = if (colors.isLight) 0.92f else 0.90f),
                                        colors.popup.copy(alpha = if (colors.isLight) 0.95f else 0.93f),
                                    )
                                )
                            } else {
                                Brush.verticalGradient(
                                    colors = listOf(
                                        colors.tone(if (colors.isLight) 0.72f else 0.18f).copy(
                                            alpha = (effectiveOpacity * 0.82f + 0.04f).coerceIn(0.06f, 0.82f)
                                        ),
                                        frostTintBase.copy(alpha = (effectiveOpacity + 0.08f).coerceIn(0.08f, 0.88f)),
                                        frostTintBase.copy(alpha = effectiveOpacity.coerceIn(0.06f, 0.84f)),
                                    )
                                )
                            },
                            shape = shape,
                        )
                    }
                )
                .border(width = 0.85.dp, brush = rimBrush, shape = shape),
        ) {
            if (canUseRealBackdrop) {
                RealLiquidGlassBackdropLayer(
                    modifier = Modifier.matchParentSize(),
                    cornerRadiusPx = radiusPx,
                    tintColor = if (overlayFrosted) {
                        colors.popup.copy(alpha = if (colors.isLight) 0.50f else 0.46f)
                    } else {
                        frostTintBase.copy(alpha = scaledTintAlpha)
                    },
                    opacity = if (overlayFrosted) 0.94f else scaledShaderOpacity,
                    preset = material,
                    isCapsule = isCapsule,
                    isLight = colors.isLight,
                    explicitBackdrop = backdrop,
                    extraOffsetY = extraOffsetY,
                    isAnimating = isAnimating,
                    overlayFrosted = overlayFrosted,
                    staticBackdropOffset = staticBackdropOffset,
                )
            }
            if (!overlayFrosted && opacityProgress > 0.15f) {
                val sheenAlpha = if (colors.isLight) {
                    (0.04f + 0.08f * opacityProgress).coerceIn(0f, 0.18f)
                } else {
                    (0.015f + 0.085f * opacityProgress).coerceIn(0f, 0.14f)
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(colors.tone(sheenAlpha)),
                )
            }
            Box(modifier = Modifier.padding(padding)) {
                CompositionLocalProvider(LocalInsideGlassSurface provides true) {
                    content()
                }
            }
        }
    } else {
        val shape = RoundedCornerShape(radius)
        Box(
            modifier = modifier
                .clip(shape)
                .background(color = colors.panel, shape = shape)
                .then(
                    if (borderColor != null || colors.panelBorder != null) {
                        Modifier.border(
                            width = 1.dp,
                            color = borderColor ?: colors.panelBorder ?: colors.tone(0.12f),
                            shape = shape,
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(padding),
            content = content,
        )
    }
}

/**
 * Mirrors upstream `ui_kit::welcome_header`:
 * 38 animated equalizer bars (`i = -19..19`, skipping center `|i| <= 2`) flanking the 74dp
 * Mystify logo, automatically pausing animation when in Power Save Mode or off-screen.
 */
@Composable
fun MystifyEqualizerHeader(
    modifier: Modifier = Modifier,
    busy: Boolean = false,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val powerSaver = remember(context) {
        val pm = context.getSystemService(PowerManager::class.java)
        pm?.isPowerSaveMode == true
    }
    val shouldAnimate = !powerSaver && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

    val timeSeconds = if (shouldAnimate) {
        val infiniteTransition = rememberInfiniteTransition(label = "welcomeWave")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wavePhase",
        )
        animated
    } else {
        0.6f
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(82.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val barWidth = 4.dp.toPx()
            val step = 9.dp.toPx()
            val innerOffset = 22.dp.toPx()
            val peakExtra = if (busy) 35f else 29f
            val densityScale = density

            for (i in -19..19) {
                val n = abs(i).toFloat()
                if (n <= 2f) continue

                val x = center.x + i.toFloat().sign * (innerOffset + step * n)
                if (x < 0f || x > size.width) continue

                val phase = timeSeconds * 2f + i * 0.18f
                val wave = sin(phase - n * 0.72f)
                val beat = sin(phase * 1.91f + n * 1.53f)
                val level = (0.53f + 0.29f * wave + 0.18f * beat).coerceAtLeast(0f).pow(2)
                val barHeight = (5f + level * peakExtra) * densityScale
                val alpha = ((20f - n) * (0.026f + 0.015f * level)).coerceIn(0f, 1f)

                val topColor = if (skin == MystifySkin.MYSTIFY_FLAT) {
                    colors.accent.copy(alpha = alpha)
                } else {
                    MystifyBrandColors.WaveTop.copy(alpha = alpha)
                }
                val bottomColor = if (skin == MystifySkin.MYSTIFY_FLAT) {
                    colors.accent.copy(alpha = alpha)
                } else {
                    MystifyBrandColors.WaveBottom.copy(alpha = alpha)
                }

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(topColor, bottomColor),
                        startY = center.y - barHeight * 0.5f,
                        endY = center.y + barHeight * 0.5f,
                    ),
                    topLeft = Offset(x - barWidth * 0.5f, center.y - barHeight * 0.5f),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth * 0.5f, barWidth * 0.5f),
                )
            }
        }

        Image(
            painter = painterResource(id = R.drawable.mystify_logo),
            contentDescription = "Mystify logo",
            modifier = Modifier.size(74.dp),
        )
    }
}
