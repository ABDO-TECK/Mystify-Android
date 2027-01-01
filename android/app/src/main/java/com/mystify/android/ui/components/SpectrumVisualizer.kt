package com.mystify.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mystify.android.core.VisualizerPalette
import com.mystify.android.core.VisualizerStyle
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifyBrandColors
import com.mystify.android.ui.theme.MystifySkin
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private fun paletteColors(
    palette: VisualizerPalette,
    accent: Color,
    isFlat: Boolean,
): List<Color> = when (palette) {
    VisualizerPalette.COVER -> listOf(
        accent,
        if (isFlat) accent else MystifyBrandColors.WaveTop,
    )
    VisualizerPalette.WHITE -> listOf(
        Color.White.copy(alpha = 0.72f),
        Color.White,
    )
    VisualizerPalette.RAINBOW -> listOf(
        Color(0xFF5CF2C0),
        Color(0xFF5CC8FF),
        Color(0xFFB388FF),
        Color(0xFFFF6B9E),
        Color(0xFFFFC27A),
    )
    VisualizerPalette.SUNSET -> listOf(
        Color(0xFFFF5E7E),
        Color(0xFFFF8F5C),
        Color(0xFFFFD166),
    )
}

/**
 * 32-band live FFT spectrum visualizer supporting 4 styles (`BARS`, `WAVE`, `MIRROR`, `RING`)
 * and 4 palettes (`COVER`, `WHITE`, `RAINBOW`, `SUNSET`) matching upstream Mystify v0.9.10–v0.9.12.
 */
@Composable
fun SpectrumVisualizer(
    bars: List<Float>,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    style: VisualizerStyle = VisualizerStyle.BARS,
    palette: VisualizerPalette = VisualizerPalette.COVER,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val barCount = 32
    val peakState = remember { FloatArray(barCount) }
    val lastPeakNs = remember { longArrayOf(0L) }
    // Pre-allocated reusable paths eliminate GC churn on low-end devices.
    val strokePath = remember { Path() }
    val fillPath = remember { Path() }

    val isFlat = skin == MystifySkin.MYSTIFY_FLAT
    val stops = remember(palette, colors.accent, isFlat) {
        paletteColors(palette, colors.accent, isFlat)
    }
    val alphaScale = if (isPlaying) 1f else 0.28f
    val barColorsTop = remember(stops, alphaScale) {
        Array(barCount) { i ->
            if (stops.size > 2) {
                val t = i.toFloat() / (barCount - 1).coerceAtLeast(1)
                val cIdx = (t * (stops.size - 1)).toInt().coerceIn(0, stops.lastIndex)
                stops[cIdx].copy(alpha = 0.92f * alphaScale)
            } else {
                stops.last().copy(alpha = 0.92f * alphaScale)
            }
        }
    }
    val barColorsBottom = remember(stops, alphaScale) {
        Array(barCount) { i ->
            if (stops.size > 2) {
                val t = i.toFloat() / (barCount - 1).coerceAtLeast(1)
                val cIdx = (t * (stops.size - 1)).toInt().coerceIn(0, stops.lastIndex)
                stops[cIdx].copy(alpha = 0.56f * alphaScale)
            } else {
                stops.first().copy(alpha = 0.62f * alphaScale)
            }
        }
    }
    val ringColors = remember(stops, alphaScale) {
        Array(barCount) { i ->
            val cIdx = ((i.toFloat() / barCount) * stops.size).toInt().coerceIn(0, stops.lastIndex)
            stops[cIdx].copy(alpha = 0.90f * alphaScale)
        }
    }
    val peakColor = remember(stops) { stops.last().copy(alpha = 0.85f) }
    val ringBaseColor = remember(stops, alphaScale) { stops.first().copy(alpha = 0.22f * alphaScale) }
    val horizontalStops = remember(stops, alphaScale) { stops.map { it.copy(alpha = 0.90f * alphaScale) } }
    val waveFillStops = remember(stops, alphaScale) {
        listOf(stops.last().copy(alpha = 0.30f * alphaScale), Color.Transparent)
    }
    val twoStopBarStops = remember(stops, alphaScale) {
        listOf(stops.last().copy(alpha = 0.92f * alphaScale), stops.first().copy(alpha = 0.62f * alphaScale))
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val nowNs = System.nanoTime()
        val prevNs = lastPeakNs[0]
        val dtSec = if (prevNs == 0L) 0.042f else ((nowNs - prevNs) / 1_000_000_000f).coerceIn(0.008f, 0.25f)
        lastPeakNs[0] = nowNs
        val drop = dtSec * 0.85f
        for (i in 0 until barCount) {
            val raw = bars.getOrNull(i) ?: 0f
            val v = if (isPlaying && raw.isFinite()) raw.coerceIn(0f, 1f) else 0f
            val prev = peakState[i]
            peakState[i] = if (v >= prev) v else (prev - drop).coerceAtLeast(v)
        }

        val w = size.width
        val h = size.height
        val horizontalBrush = Brush.horizontalGradient(
            colors = horizontalStops,
            startX = 0f,
            endX = w,
        )

        when (style) {
            VisualizerStyle.BARS -> {
                val gap = 3.dp.toPx()
                val totalGap = gap * (barCount - 1)
                val barWidth = ((w - totalGap) / barCount).coerceAtLeast(2f)
                val maxBarHeight = h - 4.dp.toPx()
                val minBarHeight = 3.dp.toPx()
                val radius = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)
                val sharedTwoStopBrush = if (stops.size <= 2) {
                    Brush.verticalGradient(colors = twoStopBarStops, startY = 0f, endY = h)
                } else {
                    null
                }

                for (i in 0 until barCount) {
                    val sample = bars.getOrNull(i) ?: 0f
                    val raw = if (isPlaying && sample.isFinite()) sample.coerceIn(0f, 1f) else 0f
                    val barHeight = (minBarHeight + raw * (maxBarHeight - minBarHeight)).coerceAtMost(maxBarHeight)
                    val x = i * (barWidth + gap)
                    val y = h - barHeight
                    if (sharedTwoStopBrush != null) {
                        drawRoundRect(
                            brush = sharedTwoStopBrush,
                            topLeft = Offset(x, y),
                            size = Size(barWidth, barHeight),
                            cornerRadius = radius,
                        )
                    } else {
                        drawRoundRect(
                            color = barColorsTop[i],
                            topLeft = Offset(x, y),
                            size = Size(barWidth, barHeight),
                            cornerRadius = radius,
                        )
                        if (barHeight > 6.dp.toPx()) {
                            drawRoundRect(
                                color = barColorsBottom[i],
                                topLeft = Offset(x, y + barHeight * 0.5f),
                                size = Size(barWidth, barHeight * 0.5f),
                                cornerRadius = radius,
                            )
                        }
                    }

                    val peak = peakState[i]
                    if (isPlaying && peak > 0.06f) {
                        val peakY = (h - (minBarHeight + peak * (maxBarHeight - minBarHeight))).coerceIn(0f, h - 2.dp.toPx())
                        drawRoundRect(
                            color = peakColor,
                            topLeft = Offset(x, peakY),
                            size = Size(barWidth, 2.dp.toPx()),
                            cornerRadius = radius,
                        )
                    }
                }
            }

            VisualizerStyle.WAVE -> {
                strokePath.rewind()
                fillPath.rewind()
                val baseline = h - 3.dp.toPx()
                val maxAmp = (h - 6.dp.toPx()).coerceAtLeast(4f)
                for (i in 0 until barCount) {
                    val sample = bars.getOrNull(i) ?: 0f
                    val raw = if (isPlaying && sample.isFinite()) sample.coerceIn(0f, 1f) else 0f
                    val x = (i.toFloat() / (barCount - 1).coerceAtLeast(1)) * w
                    val y = (baseline - raw * maxAmp).coerceIn(2f, baseline)
                    if (i == 0) {
                        strokePath.moveTo(x, y)
                        fillPath.moveTo(x, h)
                        fillPath.lineTo(x, y)
                    } else {
                        val prevSample = bars.getOrNull(i - 1) ?: 0f
                        val prevRaw = if (isPlaying && prevSample.isFinite()) prevSample.coerceIn(0f, 1f) else 0f
                        val prevX = ((i - 1).toFloat() / (barCount - 1).coerceAtLeast(1)) * w
                        val prevY = (baseline - prevRaw * maxAmp).coerceIn(2f, baseline)
                        val midX = (prevX + x) * 0.5f
                        strokePath.cubicTo(midX, prevY, midX, y, x, y)
                        fillPath.cubicTo(midX, prevY, midX, y, x, y)
                    }
                }
                fillPath.lineTo(w, h)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(colors = waveFillStops, startY = 0f, endY = h),
                )
                drawPath(
                    path = strokePath,
                    brush = horizontalBrush,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            VisualizerStyle.MIRROR -> {
                val gap = 3.dp.toPx()
                val totalGap = gap * (barCount - 1)
                val barWidth = ((w - totalGap) / barCount).coerceAtLeast(2f)
                val midY = h * 0.5f
                val maxHalf = (h * 0.46f).coerceAtLeast(2f)
                val minHalf = 2.dp.toPx()
                val radius = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)
                for (i in 0 until barCount) {
                    val sample = bars.getOrNull(i) ?: 0f
                    val raw = if (isPlaying && sample.isFinite()) sample.coerceIn(0f, 1f) else 0f
                    val half = (minHalf + raw * (maxHalf - minHalf)).coerceAtMost(maxHalf)
                    val x = i * (barWidth + gap)
                    drawRoundRect(
                        brush = horizontalBrush,
                        topLeft = Offset(x, midY - half),
                        size = Size(barWidth, half * 2f),
                        cornerRadius = radius,
                    )
                }
            }

            VisualizerStyle.RING -> {
                val cx = w * 0.5f
                val cy = h * 0.5f
                val baseRadius = (min(w, h) * 0.28f).coerceAtLeast(6f)
                val maxExtra = (min(w, h) * 0.20f).coerceAtLeast(4f)
                drawCircle(
                    color = ringBaseColor,
                    radius = baseRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.6.dp.toPx()),
                )
                val strokeW = 2.4.dp.toPx()
                for (i in 0 until barCount) {
                    val sample = bars.getOrNull(i) ?: 0f
                    val raw = if (isPlaying && sample.isFinite()) sample.coerceIn(0f, 1f) else 0f
                    val angle = (i.toDouble() / barCount.toDouble()) * 2.0 * PI - PI * 0.5
                    val r0 = baseRadius
                    val r1 = baseRadius + 2.dp.toPx() + raw * maxExtra
                    drawLine(
                        color = ringColors[i],
                        start = Offset(cx + (cos(angle) * r0).toFloat(), cy + (sin(angle) * r0).toFloat()),
                        end = Offset(cx + (cos(angle) * r1).toFloat(), cy + (sin(angle) * r1).toFloat()),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

/**
 * Draws the exact biquad filter cascade frequency response curve (`-6 dB` to `+6 dB`)
 * computed by Rust (`EqConfig::response_db`).
 */
@Composable
fun EqResponseCurveCanvas(
    curveDb: List<Float>,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 84.dp,
) {
    val colors = LocalMystifyColors.current
    val strokePath = remember { Path() }
    val fillPath = remember { Path() }
    val lineColor = if (enabled) colors.accent else colors.faint
    val fillStops = remember(lineColor, enabled) {
        listOf(lineColor.copy(alpha = if (enabled) 0.30f else 0.08f), Color.Transparent)
    }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val w = size.width
        val h = size.height
        val midY = h * 0.5f
        val rangeDb = 7.5f

        // Subtle grid lines: +6, 0, -6 dB
        for (db in listOf(6f, 0f, -6f)) {
            val y = midY - (db / rangeDb) * (h * 0.44f)
            drawLine(
                color = colors.tone(if (db == 0f) 0.22f else 0.09f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = if (db == 0f) 1.5f else 1f,
            )
        }

        val count = curveDb.size.coerceAtLeast(2)
        strokePath.rewind()
        fillPath.rewind()

        for (i in 0 until count) {
            val x = (i.toFloat() / (count - 1).toFloat()) * w
            val db = if (enabled) (curveDb.getOrNull(i) ?: 0f).coerceIn(-rangeDb, rangeDb) else 0f
            val y = (midY - (db / rangeDb) * (h * 0.44f)).coerceIn(2f, h - 2f)
            if (i == 0) {
                strokePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                strokePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(colors = fillStops, startY = 0f, endY = h),
        )
        drawPath(
            path = strokePath,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}
