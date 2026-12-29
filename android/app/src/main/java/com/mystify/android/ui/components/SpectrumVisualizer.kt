package com.mystify.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifyBrandColors
import com.mystify.android.ui.theme.MystifySkin

/**
 * 32-band live FFT spectrum visualizer matching Mystify's Liquid Glass gradient aesthetic,
 * with smooth peak-hold caps and idle baseline decay when paused.
 */
@Composable
fun SpectrumVisualizer(
    bars: List<Float>,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val barCount = 32
    val peaks = remember { mutableStateListOf<Float>().apply { repeat(barCount) { add(0f) } } }

    LaunchedEffect(bars, isPlaying) {
        for (i in 0 until barCount) {
            val v = if (isPlaying) (bars.getOrNull(i) ?: 0f).coerceIn(0f, 1f) else 0f
            val prev = peaks[i]
            peaks[i] = if (v >= prev) v else (prev - 0.035f).coerceAtLeast(v)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val gap = 3.dp.toPx()
        val totalGap = gap * (barCount - 1)
        val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(2f)
        val maxBarHeight = size.height - 4.dp.toPx()
        val minBarHeight = 3.dp.toPx()
        val radius = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)

        val topColor = if (skin == MystifySkin.MYSTIFY_FLAT) colors.accent else MystifyBrandColors.WaveTop
        val bottomColor = colors.accent

        for (i in 0 until barCount) {
            val raw = if (isPlaying) (bars.getOrNull(i) ?: 0f).coerceIn(0f, 1f) else 0f
            val barHeight = (minBarHeight + raw * (maxBarHeight - minBarHeight)).coerceAtMost(maxBarHeight)
            val x = i * (barWidth + gap)
            val y = size.height - barHeight

            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(topColor.copy(alpha = if (isPlaying) 0.92f else 0.25f), bottomColor.copy(alpha = if (isPlaying) 0.65f else 0.16f)),
                    startY = y,
                    endY = size.height,
                ),
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = radius,
            )

            val peak = peaks.getOrElse(i) { 0f }
            if (isPlaying && peak > 0.06f) {
                val peakY = (size.height - (minBarHeight + peak * (maxBarHeight - minBarHeight))).coerceIn(0f, size.height - 2.dp.toPx())
                drawRoundRect(
                    color = topColor.copy(alpha = 0.85f),
                    topLeft = Offset(x, peakY),
                    size = Size(barWidth, 2.dp.toPx()),
                    cornerRadius = radius,
                )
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
        val strokePath = Path()
        val fillPath = Path()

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

        val lineColor = if (enabled) colors.accent else colors.faint
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = if (enabled) 0.30f else 0.08f), Color.Transparent),
                startY = 0f,
                endY = h,
            ),
        )
        drawPath(
            path = strokePath,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}
