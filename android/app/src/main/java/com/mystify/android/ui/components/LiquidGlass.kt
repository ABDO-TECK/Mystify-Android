package com.mystify.android.ui.components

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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mystify.android.R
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
            .drawBehind {
                val w = size.width
                val h = size.height

                // Match upstream gradient vector (0.25, 1.0).
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(colors.bgTop, colors.bgBottom),
                        start = Offset(0f, 0f),
                        end = Offset(w * 0.25f, h),
                    )
                )

                if (colors.bgGlow.alpha > 0.001f) {
                    val center = Offset(w * 0.68f, h * 0.04f)
                    val radius = maxOf(w, h) * 1.15f
                    drawRect(
                        brush = Brush.radialGradient(
                            0.0f to colors.bgGlow,
                            0.35f to colors.bgGlow.copy(alpha = colors.bgGlow.alpha * 0.42f),
                            0.72f to colors.bgGlow.copy(alpha = colors.bgGlow.alpha * 0.08f),
                            1.0f to Color.Transparent,
                            center = center,
                            radius = radius,
                        )
                    )
                }
            },
        content = content,
    )
}

/**
 * Adaptive surface matching `rust-glass`'s `THICK`/`REGULAR` panels in Liquid Glass mode
 * and flat opaque panels in Mystify Flat mode.
 *
 * Note: Full backdrop refraction (`AGSL RuntimeShader` + `RenderEffect` sampling behind the
 * panel) will be layered in during Phase 9 (Beta). In Phase 1, specular rim lighting, inner
 * edge glow, elevation shadow, and translucent frosted tint faithfully represent the palette
 * across all Android API levels (26–35).
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp? = null,
    padding: Dp = 20.dp,
    borderColor: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalMystifyColors.current
    val look = LocalMystifyLook.current
    val skin = LocalMystifySkin.current
    val radius = cornerRadius ?: look.panelRadius
    val shape = RoundedCornerShape(radius)

    val surfaceModifier = if (skin == MystifySkin.LIQUID_GLASS) {
        val rimBrush = Brush.verticalGradient(
            colors = listOf(
                borderColor ?: colors.tone(0.26f),
                borderColor?.copy(alpha = 0.35f) ?: colors.tone(0.08f),
                borderColor?.copy(alpha = 0.45f) ?: colors.tone(0.14f),
            )
        )
        val fillBrush = Brush.verticalGradient(
            colors = listOf(
                colors.panel.copy(alpha = (colors.panel.alpha + 0.07f).coerceAtMost(0.88f)),
                colors.panel.copy(alpha = (colors.panel.alpha - 0.02f).coerceAtLeast(0.06f)),
            )
        )
        modifier
            .shadow(
                elevation = 14.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = colors.accent.copy(alpha = 0.14f),
            )
            .clip(shape)
            .background(brush = fillBrush, shape = shape)
            .border(width = 1.dp, brush = rimBrush, shape = shape)
            .padding(padding)
    } else {
        modifier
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
            .padding(padding)
    }

    Box(modifier = surfaceModifier, content = content)
}

/**
 * Mirrors upstream `ui_kit::welcome_header`:
 * 38 animated equalizer bars (`i = -19..19`, skipping center `|i| <= 2`) flanking the 74dp
 * Mystify logo, using `#FFDBFF → #9670FF` in Liquid Glass or `accent` in Mystify Flat.
 */
@Composable
fun MystifyEqualizerHeader(
    modifier: Modifier = Modifier,
    busy: Boolean = false,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current

    val infiniteTransition = rememberInfiniteTransition(label = "welcomeWave")
    val timeSeconds by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )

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
