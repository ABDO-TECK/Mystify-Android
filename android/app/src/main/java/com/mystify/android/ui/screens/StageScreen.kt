package com.mystify.android.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import com.mystify.android.core.LocalIsOnline
import com.mystify.android.core.LocalizedErrorMapper
import com.mystify.android.ui.theme.ExtractedCoverPalette
import com.mystify.android.ui.theme.isNeutralArtworkChroma
import com.mystify.android.ui.theme.withArabicScriptFallback
import androidx.activity.compose.BackHandler
import android.os.PowerManager
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import kotlin.math.sin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mystify.android.R
import com.mystify.android.core.ArtworkDownloader
import com.mystify.android.core.AudioQualityOption
import com.mystify.android.core.CanvasData
import com.mystify.android.core.CoverShapeStyle
import com.mystify.android.core.EqSettings
import com.mystify.android.core.LyricsData
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.core.SleepTimerMode
import com.mystify.android.core.SongSectionLoop
import com.mystify.android.core.TransitionsSettings
import com.mystify.android.core.VisualizerPalette
import com.mystify.android.core.VisualizerStyle
import com.mystify.android.core.formatDurationMs
import com.mystify.android.playback.OutputDeviceProfile
import com.mystify.android.ui.components.AudioStudioSheet
import com.mystify.android.ui.components.CanvasBackdrop
import com.mystify.android.ui.components.GlassButtonStyle
import com.mystify.android.ui.components.LiquidGlassModal
import com.mystify.android.ui.components.LiquidGlassSheet
import com.mystify.android.ui.components.LiquidGlassSlider
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.components.LiquidOverlayLayer
import com.mystify.android.ui.components.LocalBackgroundBackdrop
import com.mystify.android.ui.components.LocalInsideContentBackdrop
import com.mystify.android.ui.components.LocalLiquidBackdrop
import com.mystify.android.ui.components.LocalLiquidOverlayHost
import com.mystify.android.ui.components.LocalLiquidToastHost
import com.mystify.android.ui.components.LyricsPanel
import com.mystify.android.ui.components.MystifyBackground
import com.mystify.android.ui.components.MystifyGlassButton
import com.mystify.android.ui.components.MystifyIconButton
import com.mystify.android.ui.components.MystifyPlayButton
import com.mystify.android.ui.components.PitchKeyPopup
import com.mystify.android.ui.components.SpectrumVisualizer
import com.mystify.android.ui.components.SquircleShape
import com.mystify.android.ui.components.liquidBackdropSource
import com.mystify.android.ui.components.liquidPressFeedback
import com.mystify.android.ui.components.mystifyBackdropBlur
import com.mystify.android.ui.components.mystifyCoverOutline
import com.mystify.android.ui.components.rememberLiquidBackdropState
import com.mystify.android.ui.components.rememberLiquidOverlayHostState
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.MystifySprings
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private enum class StageView {
    COVER,
    LYRICS,
    QUEUE,
}

data class StageCoverBackdropPalette(
    val top: Color,
    val mid: Color,
    val bottom: Color,
    val primaryOrb: Color,
    val secondaryOrb: Color,
)

data class StageSwipeDismissVisual(
    val progress: Float,
    val scale: Float,
    val cornerRadiusDp: Float,
    val glassRimAlpha: Float,
    val glassVeilAlpha: Float,
)

fun computeStageSwipeDismissVisual(
    dragOffsetPx: Float,
    screenHeightPx: Float,
): StageSwipeDismissVisual {
    val safeDrag = if (dragOffsetPx.isFinite()) dragOffsetPx.coerceAtLeast(0f) else 0f
    val safeH = if (screenHeightPx.isFinite()) screenHeightPx.coerceAtLeast(1f) else 1f
    val progress = (safeDrag / (safeH * 0.48f)).coerceIn(0f, 1f)
    return StageSwipeDismissVisual(
        progress = progress,
        scale = (1f - 0.055f * progress).coerceIn(0.92f, 1f),
        cornerRadiusDp = (36f * (progress * 2.2f).coerceIn(0f, 1f)),
        glassRimAlpha = (0.52f * progress).coerceIn(0f, 0.52f),
        glassVeilAlpha = (0.16f * progress).coerceIn(0f, 0.16f),
    )
}

/**
 * Exact GPU transform & alpha values for the liquid water-droplet morph connecting
 * the full-screen [StageScreen] and the compact [MiniPlayerBar] above the bottom bar.
 * At `progress = 0f`, Stage collapses strictly onto `MiniPlayerBar` (never under nav bar).
 */
data class StageDropletMorph(
    val translationXPx: Float,
    val translationYPx: Float,
    val scaleX: Float,
    val scaleY: Float,
    val cornerRadiusDp: Float,
    val contentAlpha: Float,
    val miniPlayerAlpha: Float,
    val scrimAlpha: Float,
    val glassRimAlpha: Float,
    val glassVeilAlpha: Float,
)

fun computeStageDropletMorph(
    progress: Float,
    rootWidthPx: Float,
    rootHeightPx: Float,
    miniLeftPx: Float,
    miniTopPx: Float,
    miniWidthPx: Float,
    miniHeightPx: Float,
): StageDropletMorph {
    val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    val rw = if (rootWidthPx.isFinite()) rootWidthPx.coerceAtLeast(1f) else 1f
    val rh = if (rootHeightPx.isFinite()) rootHeightPx.coerceAtLeast(1f) else 1f
    val mw = if (miniWidthPx.isFinite() && miniWidthPx > 1f) miniWidthPx else (rw * 0.92f).coerceAtLeast(1f)
    val mh = if (miniHeightPx.isFinite() && miniHeightPx > 1f) miniHeightPx else (rh * 0.085f).coerceAtLeast(1f)
    val ml = if (miniLeftPx.isFinite()) miniLeftPx else (rw - mw) * 0.5f
    val mt = if (miniTopPx.isFinite()) miniTopPx else (rh - mh - rh * 0.10f).coerceAtLeast(0f)

    val eased = p * p * (3f - 2f * p)
    val pinch = sin(PI * p.toDouble()).toFloat().coerceIn(0f, 1f)

    val rootCx = rw * 0.5f
    val rootCy = rh * 0.5f
    val miniCx = ml + mw * 0.5f
    val miniCy = mt + mh * 0.5f

    val minScale = 0.64f
    val scaleCurve = p.toDouble().pow(0.78).toFloat()
    val baseScale = (minScale + (1f - minScale) * scaleCurve).coerceIn(minScale, 1f)
    // Proportional liquid water-droplet surface-tension elasticity (zero flat pancake squashing).
    val sx = (baseScale - 0.022f * pinch).coerceIn(0.60f, 1f)
    val sy = (baseScale + 0.018f * pinch).coerceIn(0.60f, 1f)

    val miniBottom = (mt + mh).coerceAtMost(rh)
    val targetCy = miniBottom - (rh * minScale * 0.5f)
    val cx = miniCx + (rootCx - miniCx) * eased
    val cy = targetCy + (rootCy - targetCy) * eased
    val tx = if (p >= 0.999f) 0f else cx - rootCx
    val ty = if (p >= 0.999f) 0f else cy - rootCy

    val corner = if (p >= 0.99f) 0f else ((1f - p) * 28f + pinch * 14f).coerceIn(0f, 42f)
    val contentAlpha = when {
        p <= 0.04f -> 0f
        p >= 0.28f -> 1f
        else -> ((p - 0.04f) / 0.24f).coerceIn(0f, 1f)
    }
    val miniAlpha = (1f - (p / 0.24f)).coerceIn(0f, 1f)
    val scrim = (eased * 0.48f).coerceIn(0f, 0.48f)
    val rim = (pinch * 0.88f + (1f - p) * 0.36f * (if (p > 0.01f) 1f else 0f)).coerceIn(0f, 0.92f)
    val veil = (pinch * 0.30f).coerceIn(0f, 0.30f)

    return StageDropletMorph(
        translationXPx = tx,
        translationYPx = ty,
        scaleX = if (p >= 0.999f) 1f else sx,
        scaleY = if (p >= 0.999f) 1f else sy,
        cornerRadiusDp = corner,
        contentAlpha = contentAlpha,
        miniPlayerAlpha = miniAlpha,
        scrimAlpha = scrim,
        glassRimAlpha = rim,
        glassVeilAlpha = veil,
    )
}

/**
 * Exact container bounds and optical values for continuous expansion/collapse between
 * [MiniPlayerBar] (at `progress = 0f`) and full-screen [StageScreen] (at `progress = 1f`).
 * Never pops in from thin air — the solid/glass container literally stretches from `MiniPlayerBar`.
 */
data class StageContainerMorph(
    val leftPx: Float,
    val topPx: Float,
    val widthPx: Float,
    val heightPx: Float,
    val cornerRadiusDp: Float,
    val contentOffsetYPx: Float,
    val contentScale: Float,
    val surfaceAlpha: Float,
    val stageContentAlpha: Float,
    val miniPlayerAlpha: Float,
    val scrimAlpha: Float,
    val glassRimAlpha: Float,
    val glassVeilAlpha: Float,
)

fun computeStageContainerExpandMorph(
    progress: Float,
    rootWidthPx: Float,
    rootHeightPx: Float,
    miniLeftPx: Float,
    miniTopPx: Float,
    miniWidthPx: Float,
    miniHeightPx: Float,
): StageContainerMorph {
    val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    val rw = if (rootWidthPx.isFinite()) rootWidthPx.coerceAtLeast(1f) else 1f
    val rh = if (rootHeightPx.isFinite()) rootHeightPx.coerceAtLeast(1f) else 1f
    val mw = if (miniWidthPx.isFinite() && miniWidthPx > 1f) miniWidthPx else (rw * 0.92f).coerceAtLeast(1f)
    val mh = if (miniHeightPx.isFinite() && miniHeightPx > 1f) miniHeightPx else (rh * 0.085f).coerceAtLeast(1f)
    val ml = if (miniLeftPx.isFinite()) miniLeftPx else (rw - mw) * 0.5f
    val mt = if (miniTopPx.isFinite()) miniTopPx else (rh - mh - rh * 0.10f).coerceAtLeast(0f)

    val smooth = p * p * (3f - 2f * p)
    val t = (0.72f * p + 0.28f * smooth).coerceIn(0f, 1f)
    val pinch = sin(PI * p.toDouble()).toFloat().coerceIn(0f, 1f)

    val left = if (p >= 0.999f) 0f else ml * (1f - t)
    val top = if (p >= 0.999f) 0f else mt * (1f - t)
    val width = if (p >= 0.999f) rw else (mw + (rw - mw) * t).coerceIn(1f, rw)
    val height = if (p >= 0.999f) rh else (mh + (rh - mh) * t).coerceIn(1f, rh)

    val corner = if (p >= 0.99f) 0f else (24f * (1f - t)).coerceIn(0f, 24f)
    val contentOffsetY = if (p >= 0.999f) 0f else (top * 0.42f)
    val contentScale = if (p >= 0.999f) 1f else (0.92f + 0.08f * t).coerceIn(0.92f, 1f)
    val surfaceAlpha = if (p <= 0.001f) 0f else 1f
    val stageContentAlpha = when {
        p <= 0.06f -> 0f
        p >= 0.30f -> 1f
        else -> ((p - 0.06f) / 0.24f).coerceIn(0f, 1f)
    }
    val miniAlpha = (1f - (p / 0.18f)).coerceIn(0f, 1f)
    val scrim = (smooth * 0.48f).coerceIn(0f, 0.48f)
    val rim = if (p <= 0.005f || p >= 0.995f) 0f else (pinch * 0.72f + (1f - p) * 0.32f).coerceIn(0f, 0.85f)
    val veil = if (p <= 0.005f || p >= 0.995f) 0f else (pinch * 0.20f).coerceIn(0f, 0.22f)

    return StageContainerMorph(
        leftPx = left,
        topPx = top,
        widthPx = width,
        heightPx = height,
        cornerRadiusDp = corner,
        contentOffsetYPx = contentOffsetY,
        contentScale = contentScale,
        surfaceAlpha = surfaceAlpha,
        stageContentAlpha = stageContentAlpha,
        miniPlayerAlpha = miniAlpha,
        scrimAlpha = scrim,
        glassRimAlpha = rim,
        glassVeilAlpha = veil,
    )
}

/**
 * Computes smooth Liquid Glass opacity for Stage during drag/slide transitions:
 * blooms gracefully out of MiniPlayerBar on pull-up (`0..0.14`) and glides softly translucent
 * (`0.93..1.0`) across Home when dragged down or up.
 */
fun computeStageTransitionAlpha(progress: Float): Float {
    if (!progress.isFinite()) return 1f
    val p = progress.coerceIn(0f, 1f)
    return when {
        p >= 0.985f -> 1f
        p < 0.14f -> (0.30f + 0.63f * (p / 0.14f)).coerceIn(0.30f, 0.93f)
        else -> (0.93f + 0.07f * ((p - 0.14f) / 0.845f)).coerceIn(0.93f, 1f)
    }
}

fun shouldDismissStageSwipe(
    dragOffsetPx: Float,
    velocityYPxPerSec: Float,
    screenHeightPx: Float,
): Boolean {
    if (!dragOffsetPx.isFinite() || !velocityYPxPerSec.isFinite() || !screenHeightPx.isFinite()) return false
    val safeH = screenHeightPx.coerceAtLeast(1f)
    return dragOffsetPx > safeH * 0.22f || (dragOffsetPx > 72f && velocityYPxPerSec > 850f)
}

/**
 * Computes the next normalized Stage expansion progress (`0f` = collapsed to MiniPlayer,
 * `1f` = fully expanded) from a signed vertical pointer delta in pixels.
 */
fun computeNextStageProgress(
    currentProgress: Float,
    deltaYPx: Float,
    screenHeightPx: Float,
): Float {
    if (!currentProgress.isFinite() || !deltaYPx.isFinite() || !screenHeightPx.isFinite()) {
        return currentProgress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    }
    val safeH = screenHeightPx.coerceAtLeast(1f)
    return (currentProgress - (deltaYPx / safeH)).coerceIn(0f, 1f)
}

/**
 * Computes a resilient vertical swipe velocity (px/s), rescuing ultra-fast 1–2 frame flicks
 * where Compose's `VelocityTracker` can report near-zero or opposite-sign velocity.
 */
fun computeEffectiveSwipeVelocityY(
    trackerVelYPxPerSec: Float,
    lastStepDyPx: Float,
    lastStepDtMs: Long,
    totalDyPx: Float,
    totalDtMs: Long,
): Float {
    val tracker = if (trackerVelYPxPerSec.isFinite()) trackerVelYPxPerSec.coerceIn(-12_000f, 12_000f) else 0f
    val stepDy = if (lastStepDyPx.isFinite()) lastStepDyPx else 0f
    val totDy = if (totalDyPx.isFinite()) totalDyPx else 0f
    val stepVel = (stepDy / (lastStepDtMs.coerceAtLeast(8L) / 1000f)).coerceIn(-12_000f, 12_000f)
    val avgVel = (totDy / (totalDtMs.coerceAtLeast(16L) / 1000f)).coerceIn(-12_000f, 12_000f)

    // Prefer recent step direction when non-trivial; fall back to total gesture displacement.
    val refDir = when {
        kotlin.math.abs(stepDy) > 1f -> kotlin.math.sign(stepDy)
        kotlin.math.abs(totDy) > 1f -> kotlin.math.sign(totDy)
        else -> 0f
    }
    if (refDir == 0f) return tracker

    val trackerAligned = tracker * refDir > 0f
    val bestFallback = if (stepVel * refDir > avgVel * refDir) stepVel else avgVel
    return if (!trackerAligned || kotlin.math.abs(tracker) < kotlin.math.abs(bestFallback) * 0.65f) {
        bestFallback
    } else {
        tracker
    }
}

/**
 * Decides whether Stage should settle open (`true`) or collapsed (`false`) after a drag ends.
 * Velocity-aware and direction-aware so quick upward flicks from `MiniPlayerBar` never bounce
 * back down while partial drags settle cleanly.
 */
fun resolveStageSettleTarget(
    progress: Float,
    velocityYPxPerSec: Float,
    startedOpen: Boolean? = null,
): Boolean {
    if (!progress.isFinite() || !velocityYPxPerSec.isFinite()) {
        return progress.isFinite() && progress >= 0.5f
    }
    return when (startedOpen) {
        false -> when {
            velocityYPxPerSec < -280f -> true
            velocityYPxPerSec > 550f -> false
            else -> progress >= 0.16f
        }
        true -> when {
            velocityYPxPerSec > 520f -> false
            velocityYPxPerSec < -320f -> true
            else -> progress > 0.74f
        }
        null -> {
            if (velocityYPxPerSec > 750f) return false
            if (velocityYPxPerSec < -750f) return true
            progress >= 0.55f
        }
    }
}

/**
 * Pure helper deriving an elegant multi-stop gradient and two ambient orbs from the
 * active track's extracted multi-color palette (or cover RGB / theme accent fallback).
 */
fun deriveStageCoverPalette(
    coverRgb: Int?,
    fallbackAccent: Color,
    bgTop: Color,
    bgBottom: Color,
    isLight: Boolean,
    extractedPalette: ExtractedCoverPalette? = null,
): StageCoverBackdropPalette {
    val baseArgb = extractedPalette?.primaryRgb ?: coverRgb ?: fallbackAccent.toArgb()
    val r = ((baseArgb ushr 16) and 0xFF) / 255f
    val g = ((baseArgb ushr 8) and 0xFF) / 255f
    val b = (baseArgb and 0xFF) / 255f
    val maxC = maxOf(r, g, b)
    val minC = minOf(r, g, b)
    val delta = maxC - minC
    val hue = when {
        delta <= 1e-5f -> 220f
        maxC == r -> 60f * (((g - b) / delta) % 6f)
        maxC == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    val rawSat = if (maxC <= 1e-5f) 0f else delta / maxC
    val sat = if (coverRgb == null) rawSat.coerceIn(0.28f, 0.72f) else rawSat.coerceIn(0.32f, 0.78f)
    val shiftedHueA = (hue + 28f) % 360f
    val shiftedHueB = (hue + 325f) % 360f

    fun hsvToColor(hDeg: Float, s: Float, v: Float, alpha: Float = 1f): Color {
        val hh = ((hDeg % 360f) + 360f) % 360f
        val ss = s.coerceIn(0f, 1f)
        val vv = v.coerceIn(0f, 1f)
        val c = vv * ss
        val x = c * (1f - kotlin.math.abs(((hh / 60f) % 2f) - 1f))
        val m = vv - c
        val (rr, gg, bb) = when {
            hh < 60f -> Triple(c, x, 0f)
            hh < 120f -> Triple(x, c, 0f)
            hh < 180f -> Triple(0f, c, x)
            hh < 240f -> Triple(0f, x, c)
            hh < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (rr + m).coerceIn(0f, 1f),
            green = (gg + m).coerceIn(0f, 1f),
            blue = (bb + m).coerceIn(0f, 1f),
            alpha = alpha.coerceIn(0f, 1f),
        )
    }

    if (extractedPalette != null) {
        fun rgbToHsv(rgb: Int): FloatArray {
            val rr = ((rgb ushr 16) and 0xFF) / 255f
            val gg = ((rgb ushr 8) and 0xFF) / 255f
            val bb = (rgb and 0xFF) / 255f
            val mx = maxOf(rr, gg, bb)
            val mn = minOf(rr, gg, bb)
            val dl = mx - mn
            val hh = when {
                dl <= 1e-5f -> 220f
                mx == rr -> 60f * (((gg - bb) / dl) % 6f)
                mx == gg -> 60f * (((bb - rr) / dl) + 2f)
                else -> 60f * (((rr - gg) / dl) + 4f)
            }.let { if (it < 0f) it + 360f else it }
            val ss = if (mx <= 1e-5f) 0f else dl / mx
            return floatArrayOf(hh, ss, mx)
        }
        val pHsv = rgbToHsv(extractedPalette.primaryRgb)
        val sHsv = rgbToHsv(extractedPalette.secondaryRgb)
        val tHsv = rgbToHsv(extractedPalette.tertiaryRgb)
        val dHsv = rgbToHsv(extractedPalette.deepRgb)
        // Upstream Mystify v0.10.2 (#189): preserve neutral monochrome grays and keep muted blue/green hues distinct.
        if (isNeutralArtworkChroma(pHsv[1], pHsv[2])) {
            val topG = if (isLight) 0.93f else (0.04f + pHsv[2] * 0.18f).coerceIn(0.05f, 0.22f)
            val midG = if (isLight) 0.90f else (topG * 0.68f).coerceIn(0.03f, 0.15f)
            val botG = if (isLight) 0.86f else (topG * 0.36f).coerceIn(0.02f, 0.09f)
            val orbG = if (isLight) 0.72f else (0.18f + pHsv[2] * 0.22f).coerceIn(0.16f, 0.38f)
            return StageCoverBackdropPalette(
                top = Color(topG, topG, topG, 1f),
                mid = Color(midG, midG, midG, 1f),
                bottom = Color(botG, botG, botG, 1f),
                primaryOrb = Color(orbG, orbG, orbG, if (isLight) 0.22f else 0.28f),
                secondaryOrb = Color(orbG * 0.85f, orbG * 0.85f, orbG * 0.85f, if (isLight) 0.16f else 0.20f),
            )
        }
        val pSat = (pHsv[1] * (1f + 0.60f * (1f - pHsv[1]))).coerceIn(0.24f, 0.86f)
        val sSat = (sHsv[1] * (1f + 0.55f * (1f - sHsv[1]))).coerceIn(0.22f, 0.82f)
        val tSat = (tHsv[1] * (1f + 0.50f * (1f - tHsv[1]))).coerceIn(0.20f, 0.78f)
        val dSat = (dHsv[1] * (1f + 0.45f * (1f - dHsv[1]))).coerceIn(0.18f, 0.72f)
        return if (isLight) {
            StageCoverBackdropPalette(
                top = lerp(bgTop, hsvToColor(pHsv[0], pSat * 0.42f, 0.94f), 0.62f),
                mid = lerp(bgTop, hsvToColor(sHsv[0], sSat * 0.34f, 0.95f), 0.50f),
                bottom = lerp(bgBottom, hsvToColor(tHsv[0], tSat * 0.24f, 0.94f), 0.32f),
                primaryOrb = hsvToColor(pHsv[0], pSat * 0.68f, 0.92f, 0.38f),
                secondaryOrb = hsvToColor(sHsv[0], sSat * 0.62f, 0.94f, 0.32f),
            )
        } else {
            StageCoverBackdropPalette(
                top = lerp(bgTop, hsvToColor(pHsv[0], pSat, 0.34f), 0.82f),
                mid = lerp(bgTop, hsvToColor(sHsv[0], sSat * 0.90f, 0.22f), 0.68f),
                bottom = lerp(bgBottom, hsvToColor(dHsv[0], dSat, 0.12f), 0.58f),
                primaryOrb = hsvToColor(pHsv[0], pSat.coerceAtLeast(0.45f), 0.76f, 0.46f),
                secondaryOrb = hsvToColor(tHsv[0], tSat.coerceAtLeast(0.42f), 0.68f, 0.34f),
            )
        }
    }

    if (coverRgb != null && isNeutralArtworkChroma(rawSat, maxC)) {
        val topG = if (isLight) 0.93f else (0.04f + maxC * 0.18f).coerceIn(0.05f, 0.22f)
        val midG = if (isLight) 0.90f else (topG * 0.68f).coerceIn(0.03f, 0.15f)
        val botG = if (isLight) 0.86f else (topG * 0.36f).coerceIn(0.02f, 0.09f)
        val orbG = if (isLight) 0.72f else (0.18f + maxC * 0.22f).coerceIn(0.16f, 0.38f)
        return StageCoverBackdropPalette(
            top = Color(topG, topG, topG, 1f),
            mid = Color(midG, midG, midG, 1f),
            bottom = Color(botG, botG, botG, 1f),
            primaryOrb = Color(orbG, orbG, orbG, if (isLight) 0.22f else 0.28f),
            secondaryOrb = Color(orbG * 0.85f, orbG * 0.85f, orbG * 0.85f, if (isLight) 0.16f else 0.20f),
        )
    }

    return if (isLight) {
        val topTint = hsvToColor(hue, sat * 0.42f, 0.94f)
        val midTint = hsvToColor(shiftedHueA, sat * 0.28f, 0.96f)
        StageCoverBackdropPalette(
            top = lerp(bgTop, topTint, 0.58f),
            mid = lerp(bgTop, midTint, 0.42f),
            bottom = lerp(bgBottom, topTint, 0.22f),
            primaryOrb = hsvToColor(hue, sat * 0.65f, 0.92f, 0.34f),
            secondaryOrb = hsvToColor(shiftedHueB, sat * 0.55f, 0.94f, 0.24f),
        )
    } else {
        val topColor = lerp(bgTop, hsvToColor(hue, sat, 0.34f), 0.78f)
        val midColor = lerp(bgTop, hsvToColor(shiftedHueA, sat * 0.85f, 0.20f), 0.62f)
        val bottomColor = lerp(bgBottom, hsvToColor(shiftedHueB, sat * 0.70f, 0.10f), 0.52f)
        StageCoverBackdropPalette(
            top = topColor,
            mid = midColor,
            bottom = bottomColor,
            primaryOrb = hsvToColor(hue, sat.coerceAtLeast(0.45f), 0.72f, 0.42f),
            secondaryOrb = hsvToColor(shiftedHueB, sat.coerceAtLeast(0.40f), 0.64f, 0.28f),
        )
    }
}

private fun synthesizeRemoteSpectrumBars(seedMs: Long, count: Int = 32): List<Float> {
    val t = seedMs / 1000.0
    return List(count) { i ->
        val norm = i.toDouble() / count.coerceAtLeast(1)
        val bassWeight = 1.0 - norm * 0.48
        val w1 = 0.5 + 0.5 * sin(t * 3.8 + i * 0.42)
        val w2 = 0.5 + 0.5 * sin(t * 6.3 - i * 0.27)
        val w3 = 0.5 + 0.5 * sin(t * 2.1 + i * 0.85)
        ((w1 * 0.48 + w2 * 0.34 + w3 * 0.18) * bassWeight * 0.78 + 0.08).toFloat().coerceIn(0f, 1f)
    }
}

/**
 * Adaptive FFT spectrum polling interval tuned for battery and low-end CPU/GPU headroom.
 */
fun computeSpectrumPollDelayMs(
    quality: com.mystify.android.ui.components.GlassQuality,
    reduceMotion: Boolean,
): Long = when {
    reduceMotion || quality == com.mystify.android.ui.components.GlassQuality.LOW -> 60L
    quality == com.mystify.android.ui.components.GlassQuality.REDUCED -> 45L
    else -> 33L
}

@Composable
private fun StageCoverBackdrop(
    palette: StageCoverBackdropPalette,
    modifier: Modifier = Modifier,
) {
    val top by animateColorAsState(palette.top, tween(650), label = "stageTop")
    val mid by animateColorAsState(palette.mid, tween(650), label = "stageMid")
    val bottom by animateColorAsState(palette.bottom, tween(650), label = "stageBottom")
    val orbA by animateColorAsState(palette.primaryOrb, tween(650), label = "stageOrbA")
    val orbB by animateColorAsState(palette.secondaryOrb, tween(650), label = "stageOrbB")

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val baseBrush = Brush.verticalGradient(
                    0.0f to top,
                    0.46f to mid,
                    1.0f to bottom,
                )
                val primaryGlow = Brush.radialGradient(
                    0.0f to orbA,
                    0.42f to orbA.copy(alpha = orbA.alpha * 0.42f),
                    1.0f to Color.Transparent,
                    center = Offset(w * 0.22f, h * 0.20f),
                    radius = maxOf(w, h) * 0.78f,
                )
                val secondaryGlow = Brush.radialGradient(
                    0.0f to orbB,
                    0.45f to orbB.copy(alpha = orbB.alpha * 0.36f),
                    1.0f to Color.Transparent,
                    center = Offset(w * 0.82f, h * 0.72f),
                    radius = maxOf(w, h) * 0.72f,
                )
                onDrawBehind {
                    drawRect(brush = baseBrush)
                    drawRect(brush = primaryGlow)
                    drawRect(brush = secondaryGlow)
                }
            },
    )
}

@Composable
fun StageScreen(
    snapshot: PlayerSnapshot,
    audioQuality: AudioQualityOption,
    canvasEnabled: Boolean,
    visualizerEnabled: Boolean,
    visualizerStyle: VisualizerStyle = VisualizerStyle.BARS,
    visualizerPalette: VisualizerPalette = VisualizerPalette.COVER,
    coverShapeStyle: CoverShapeStyle = CoverShapeStyle.ROUNDED,
    showFurigana: Boolean,
    showRomanization: Boolean,
    lyricsOffsetMs: Long,
    activeDevice: OutputDeviceProfile,
    perDeviceEqEnabled: Boolean,
    eqSettings: EqSettings,
    appliedPreampDb: Float,
    curveDb: List<Float>,
    transitions: TransitionsSettings,
    sleepTimer: SleepTimerMode,
    onDismiss: () -> Unit,
    onOpenCast: () -> Unit,
    onCommand: (String, Long) -> Unit,
    onSelectQuality: (AudioQualityOption) -> Unit,
    onToggleFurigana: () -> Unit,
    onToggleRomanization: () -> Unit,
    onLyricsOffsetChange: (Long) -> Unit,
    onPerDeviceEqToggle: (Boolean) -> Unit,
    onEqChange: (EqSettings) -> Unit,
    onTransitionsChange: (TransitionsSettings) -> Unit,
    onSetSleepTimer: (SleepTimerMode) -> Unit,
    onToggleCanvas: () -> Unit = {},
    hideLyricsToolbar: Boolean = false,
    lyricsProviderId: String = "auto",
    lyricInactiveOpacity: Float = 0.55f,
    lyricGlowIntensity: Float = 0.75f,
    onExportTrack: () -> Unit = {},
    extractedCoverPalette: ExtractedCoverPalette? = null,
    isTransitioning: Boolean = false,
    onSwipeDragStart: () -> Unit = {},
    onSwipeDragDelta: (Float) -> Unit = {},
    onSwipeDragEnd: (Float) -> Unit = {},
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val context = LocalContext.current
    val toastHost = LocalLiquidToastHost.current
    val scope = rememberCoroutineScope()
    val track = snapshot.nowPlaying
    val trackUri = track?.uri.orEmpty()
    val reduceMotion = remember(context) {
        context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
    }
    val stageBgBackdrop = rememberLiquidBackdropState()
    val stageSceneBackdrop = rememberLiquidBackdropState()
    val stageOverlayHost = rememberLiquidOverlayHostState()
    val quality = com.mystify.android.ui.components.LocalGlassQuality.current
    val useHardwareGlass = com.mystify.android.ui.components.shouldUseHardwareGlassShader(android.os.Build.VERSION.SDK_INT, quality)

    var activeView by remember { mutableStateOf(StageView.COVER) }
    var showStageMenu by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showAudioStudio by remember { mutableStateOf(false) }
    var showPitchPopup by remember { mutableStateOf(false) }
    var showArtworkLightbox by remember { mutableStateOf(false) }
    var savingArtwork by remember { mutableStateOf(false) }
    var sectionLoop by remember(trackUri) { mutableStateOf(SongSectionLoop()) }
    var lastSectionJumpAtMs by remember(trackUri) { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var spectrumBars by remember { mutableStateOf(List(32) { 0f }) }

    // Song Sections (A-B Loop) automatic seek-back while playing.
    LaunchedEffect(snapshot.positionMs, snapshot.playing, sectionLoop) {
        if (!snapshot.playing) return@LaunchedEffect
        val target = sectionLoop.shouldLoopSectionBack(snapshot.positionMs) ?: return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (now - lastSectionJumpAtMs > 350L) {
            lastSectionJumpAtMs = now
            onCommand("seek", target)
        }
    }

    // Poll FFT spectrum ONLY while Stage or Audio Studio is open and playing,
    // and pause polling during transitions or modal overlays to keep animations locked at 120fps.
    LaunchedEffect(
        snapshot.playing,
        snapshot.remoteActive,
        visualizerEnabled,
        showAudioStudio,
        quality,
        stageOverlayHost.hasActiveOverlay,
        isTransitioning,
    ) {
        if (!snapshot.playing || (!visualizerEnabled && !showAudioStudio)) {
            spectrumBars = List(32) { 0f }
            return@LaunchedEffect
        }
        if (stageOverlayHost.hasActiveOverlay || isTransitioning) {
            return@LaunchedEffect
        }
        val pollDelay = computeSpectrumPollDelayMs(quality = quality, reduceMotion = reduceMotion)
        var remoteClockMs = snapshot.positionMs
        while (isActive) {
            if (snapshot.remoteActive) {
                remoteClockMs += pollDelay
                spectrumBars = synthesizeRemoteSpectrumBars(remoteClockMs)
            } else {
                val sampled = MystifyNative.sampleSpectrum().bars
                spectrumBars = sampled
            }
            delay(pollDelay)
        }
    }

    var lyrics by remember(trackUri) { mutableStateOf<LyricsData?>(null) }
    var lyricsLoading by remember(trackUri) { mutableStateOf(false) }
    var canvas by remember(trackUri, canvasEnabled) { mutableStateOf<CanvasData?>(null) }

    fun fetchLyrics(uri: String, allowCache: Boolean) {
        if (uri.isEmpty()) return
        scope.launch {
            if (allowCache) {
                val cached = MystifyNative.loadLyrics(uri, useCache = true)
                if (cached.ok) lyrics = cached
            }
            lyricsLoading = true
            val fresh = MystifyNative.loadLyrics(uri, useCache = false)
            if (fresh.ok || lyrics == null) lyrics = fresh
            lyricsLoading = false
        }
    }

    LaunchedEffect(trackUri, lyricsProviderId) {
        if (trackUri.isEmpty()) {
            lyrics = null
            return@LaunchedEffect
        }
        val cached = MystifyNative.loadLyrics(trackUri, useCache = true)
        if (cached.ok) lyrics = cached
        lyricsLoading = true
        val fresh = MystifyNative.loadLyrics(trackUri, useCache = false)
        if (fresh.ok || lyrics == null) lyrics = fresh
        lyricsLoading = false
    }

    LaunchedEffect(trackUri, canvasEnabled) {
        if (!canvasEnabled || trackUri.isEmpty()) {
            canvas = null
            return@LaunchedEffect
        }
        val res = MystifyNative.loadCanvas(trackUri)
        canvas = if (res.ok && res.hasCanvas) res else null
    }

    val artworkScale by animateFloatAsState(
        targetValue = if (snapshot.playing) 1.0f else 0.93f,
        animationSpec = MystifySprings.smooth(),
        label = "artScale",
    )

    BackHandler(enabled = activeView != StageView.COVER) {
        activeView = StageView.COVER
    }

    val pitchActive = kotlin.math.abs(eqSettings.pitchSemitones) >= 0.05f
    val studioActive = eqSettings.enabled || eqSettings.effectIndex != 0 || sleepTimer !is SleepTimerMode.Off
    val hasActiveStageTool = pitchActive || studioActive || snapshot.remoteActive

    CompositionLocalProvider(LocalLiquidOverlayHost provides stageOverlayHost) {
        if (showStageMenu) {
            LiquidGlassSheet(onDismissRequest = { showStageMenu = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Text(
                            text = track?.title ?: stringResource(R.string.now_playing),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!track?.artists.isNullOrEmpty()) {
                            Text(
                                text = track!!.artists,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    HorizontalDivider(color = colors.tone(0.10f), modifier = Modifier.padding(vertical = 6.dp))

                    StageMenuRow(
                        icon = Icons.Rounded.Lyrics,
                        label = stringResource(R.string.lyrics_title),
                        active = activeView == StageView.LYRICS,
                        onClick = {
                            showStageMenu = false
                            activeView = if (activeView == StageView.LYRICS) StageView.COVER else StageView.LYRICS
                        },
                    )
                    StageMenuRow(
                        icon = Icons.Rounded.QueueMusic,
                        label = stringResource(R.string.queue_title),
                        active = activeView == StageView.QUEUE,
                        onClick = {
                            showStageMenu = false
                            activeView = if (activeView == StageView.QUEUE) StageView.COVER else StageView.QUEUE
                        },
                    )
                    StageMenuRow(
                        icon = Icons.Rounded.Cast,
                        label = stringResource(R.string.p8_cast_title),
                        trailingText = if (snapshot.remoteActive) snapshot.remoteDeviceName.ifEmpty { null } else null,
                        active = snapshot.remoteActive,
                        onClick = {
                            showStageMenu = false
                            onOpenCast()
                        },
                    )

                    HorizontalDivider(color = colors.tone(0.10f), modifier = Modifier.padding(vertical = 6.dp))

                    StageMenuRow(
                        icon = Icons.Rounded.Tune,
                        label = stringResource(R.string.audio_studio_title),
                        trailingText = if (studioActive) eqSettings.localizedPresetName(context) else null,
                        active = studioActive,
                        onClick = {
                            showStageMenu = false
                            showAudioStudio = true
                        },
                    )
                    StageMenuRow(
                        icon = Icons.Rounded.Piano,
                        label = stringResource(R.string.p91_pitch_title),
                        trailingText = if (pitchActive) {
                            val v = eqSettings.pitchSemitones
                            if (v > 0f) "+${v.toInt()}" else "${v.toInt()}"
                        } else null,
                        active = pitchActive,
                        onClick = {
                            showStageMenu = false
                            showPitchPopup = true
                        },
                    )
                    StageMenuRow(
                        icon = if (canvasEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                        label = stringResource(
                            if (canvasEnabled) R.string.stage_hide_video else R.string.stage_show_video
                        ),
                        active = canvasEnabled,
                        onClick = {
                            showStageMenu = false
                            onToggleCanvas()
                        },
                    )
                    StageMenuRow(
                        icon = Icons.Rounded.Download,
                        label = stringResource(R.string.p7_export_audio),
                        onClick = {
                            showStageMenu = false
                            onExportTrack()
                        },
                    )
                    StageMenuRow(
                        icon = Icons.Rounded.GraphicEq,
                        label = stringResource(R.string.audio_quality_title),
                        trailingText = stringResource(audioQuality.labelRes),
                        onClick = {
                            showStageMenu = false
                            showQualityDialog = true
                        },
                    )
                    if (!track?.artUrl.isNullOrEmpty()) {
                        StageMenuRow(
                            icon = Icons.Rounded.Image,
                            label = stringResource(R.string.stage_view_artwork),
                            onClick = {
                                showStageMenu = false
                                showArtworkLightbox = true
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }

        if (showPitchPopup) {
            PitchKeyPopup(
                eqSettings = eqSettings,
                onEqChange = onEqChange,
                onDismiss = { showPitchPopup = false },
            )
        }

        if (showArtworkLightbox && !track?.artUrl.isNullOrEmpty()) {
            val artUrl = track!!.artUrl!!
            LiquidGlassModal(
                onDismissRequest = { showArtworkLightbox = false },
                title = {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                buttons = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MystifyGlassButton(
                            label = stringResource(R.string.p96_close),
                            onClick = { showArtworkLightbox = false },
                            style = GlassButtonStyle.Glass,
                            modifier = Modifier.weight(1f),
                        )
                        MystifyGlassButton(
                            label = if (savingArtwork) stringResource(R.string.p96_saving_artwork) else stringResource(R.string.p96_save_artwork),
                            onClick = {
                                savingArtwork = true
                                scope.launch {
                                    val res = ArtworkDownloader.saveArtwork(context, artUrl, track.title)
                                    savingArtwork = false
                                    val msg = if (res.isSuccess) {
                                        context.getString(R.string.p96_artwork_saved)
                                    } else {
                                        context.getString(R.string.p96_artwork_save_failed)
                                    }
                                    if (toastHost != null) toastHost.show(msg)
                                    else android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            style = GlassButtonStyle.Prominent,
                            enabled = !savingArtwork,
                            modifier = Modifier.weight(1f),
                        )
                    }
                },
            ) {
                AsyncImage(
                    model = artUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(if (isGlass) SquircleShape(18.dp) else RoundedCornerShape(12.dp))
                        .background(colors.raised),
                )
            }
        }

        if (showAudioStudio) {
            AudioStudioSheet(
                snapshot = snapshot,
                activeDevice = activeDevice,
                perDeviceEqEnabled = perDeviceEqEnabled,
                eqSettings = eqSettings,
                appliedPreampDb = appliedPreampDb,
                curveDb = curveDb,
                spectrumBars = spectrumBars,
                transitions = transitions,
                sleepTimer = sleepTimer,
                songSectionLoop = sectionLoop,
                onDismiss = { showAudioStudio = false },
                onPerDeviceEqToggle = onPerDeviceEqToggle,
                onEqChange = onEqChange,
                onTransitionsChange = onTransitionsChange,
                onSetSleepTimer = onSetSleepTimer,
                onSongSectionChange = { sectionLoop = it },
            )
        }

        if (showQualityDialog) {
            LiquidGlassModal(
                onDismissRequest = { showQualityDialog = false },
                title = {
                    Text(
                        stringResource(R.string.audio_quality_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                    )
                },
                buttons = {
                    MystifyGlassButton(
                        label = stringResource(R.string.cancel),
                        onClick = { showQualityDialog = false },
                        style = GlassButtonStyle.Glass,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioQualityOption.entries.forEach { opt ->
                        val selected = opt == audioQuality
                        val rowShape = if (isGlass) SquircleShape(14.dp) else RoundedCornerShape(12.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.tone(0.05f))
                                .border(
                                    width = 1.dp,
                                    color = if (selected) colors.accent else Color.Transparent,
                                    shape = rowShape,
                                )
                                .liquidPressFeedback(onClick = {
                                    onSelectQuality(opt)
                                    showQualityDialog = false
                                })
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(opt.labelRes), style = MaterialTheme.typography.bodyLarge, color = colors.text)
                                Text(stringResource(opt.detailRes), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                            }
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent)
                            }
                        }
                    }
                }
            }
        }

        val showVideoBackdrop = canvasEnabled && canvas?.hasCanvas == true
        val stageCoverPalette = remember(track?.color, extractedCoverPalette, colors.accent, colors.bgTop, colors.bgBottom, colors.isLight) {
            deriveStageCoverPalette(
                coverRgb = track?.color,
                fallbackAccent = colors.accent,
                bgTop = colors.bgTop,
                bgBottom = colors.bgBottom,
                isLight = colors.isLight,
                extractedPalette = extractedCoverPalette,
            )
        }
        val coverScrollState = rememberScrollState()

        Box(modifier = Modifier.fillMaxSize()) {
            val allowBodySwipe = activeView == StageView.COVER && coverScrollState.value == 0

            @Composable
            fun Modifier.stageSwipeGesture(alwaysAllow: Boolean): Modifier {
                val coordsRef = remember { mutableStateOf<LayoutCoordinates?>(null) }
                return this
                    .onGloballyPositioned { coordsRef.value = it }
                    .pointerInput(alwaysAllow, allowBodySwipe) {
                        if (!alwaysAllow && !allowBodySwipe) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            fun toWindow(pos: Offset): Offset =
                                coordsRef.value?.takeIf { it.isAttached }?.localToWindow(pos) ?: pos
                            val downWin = toWindow(down.position)
                            val tracker = VelocityTracker()
                            tracker.addPosition(down.uptimeMillis, downWin)
                            var dragging = false
                            var lastWinY = downWin.y
                            var lastMoveTimeMs = down.uptimeMillis
                            var lastStepDy = 0f
                            var lastStepDtMs = 16L
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    // Check release BEFORE adding position so stationary ACTION_UP never zeroes velocity.
                                    if (!change.pressed) {
                                        break
                                    }
                                    val curWin = toWindow(change.position)
                                    tracker.addPosition(change.uptimeMillis, curWin)
                                    val dx = curWin.x - downWin.x
                                    val totalDy = curWin.y - downWin.y
                                    if (!dragging) {
                                        if (totalDy > 12f && totalDy > kotlin.math.abs(dx) * 1.2f) {
                                            dragging = true
                                            lastStepDy = totalDy
                                            lastStepDtMs = (change.uptimeMillis - down.uptimeMillis).coerceAtLeast(8L)
                                            lastMoveTimeMs = change.uptimeMillis
                                            lastWinY = curWin.y
                                            onSwipeDragStart()
                                            onSwipeDragDelta(totalDy)
                                            change.consume()
                                        } else if (kotlin.math.abs(dx) > 18f || totalDy < -18f) {
                                            break
                                        }
                                    } else {
                                        val stepDy = curWin.y - lastWinY
                                        val stepDt = (change.uptimeMillis - lastMoveTimeMs).coerceAtLeast(8L)
                                        lastWinY = curWin.y
                                        lastMoveTimeMs = change.uptimeMillis
                                        if (stepDy != 0f) {
                                            lastStepDy = stepDy
                                            lastStepDtMs = stepDt
                                            onSwipeDragDelta(stepDy)
                                        }
                                        change.consume()
                                    }
                                }
                            } finally {
                                if (dragging) {
                                    val trackerVelY = runCatching { tracker.calculateVelocity().y }.getOrDefault(0f)
                                    val totalDtMs = (lastMoveTimeMs - down.uptimeMillis).coerceAtLeast(16L)
                                    val totalDy = lastWinY - downWin.y
                                    val velY = computeEffectiveSwipeVelocityY(
                                        trackerVelYPxPerSec = trackerVelY,
                                        lastStepDyPx = lastStepDy,
                                        lastStepDtMs = lastStepDtMs,
                                        totalDyPx = totalDy,
                                        totalDtMs = totalDtMs,
                                    )
                                    onSwipeDragEnd(velY)
                                }
                            }
                        }
                    }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .liquidBackdropSource(
                        state = stageSceneBackdrop,
                        enabled = stageOverlayHost.hasActiveOverlay && useHardwareGlass,
                        freezeWhenRecorded = true,
                    ),
            ) {
                // Dedicated non-recursive background layer (cover-inspired gradient OR full-screen Canvas video)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .liquidBackdropSource(
                            state = stageBgBackdrop,
                            enabled = useHardwareGlass,
                            freezeWhenRecorded = stageOverlayHost.hasActiveOverlay || isTransitioning,
                        ),
                ) {
                    StageCoverBackdrop(palette = stageCoverPalette)
                    AnimatedVisibility(
                        visible = showVideoBackdrop,
                        enter = fadeIn(tween(320)),
                        exit = fadeOut(tween(260)),
                    ) {
                        CanvasBackdrop(
                            canvas = canvas,
                            isPlaying = snapshot.playing,
                            dimExtra = activeView != StageView.COVER,
                        )
                    }
                }

                CompositionLocalProvider(
                    LocalBackgroundBackdrop provides stageBgBackdrop,
                    LocalLiquidBackdrop provides stageBgBackdrop,
                    LocalInsideContentBackdrop provides true,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .stageSwipeGesture(alwaysAllow = false)
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Sleek Liquid Glass grab handle for intuitive swipe-down dismissal.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .stageSwipeGesture(alwaysAllow = true)
                                .padding(bottom = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 40.dp, height = 4.dp)
                                    .clip(CircleShape)
                                    .background(colors.tone(0.32f)),
                            )
                        }
                        // Top bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .stageSwipeGesture(alwaysAllow = true),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            MystifyIconButton(
                                icon = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.cancel),
                                onClick = onDismiss,
                                size = 40.dp,
                                iconSize = 22.dp,
                                floatingGlass = true,
                            )

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp),
                            ) {
                                Text(
                                    text = snapshot.contextLabel.ifEmpty { stringResource(R.string.now_playing) },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (snapshot.remoteActive && snapshot.remoteDeviceName.isNotEmpty()) {
                                    Text(
                                        text = stringResource(R.string.playing_on_device, snapshot.remoteDeviceName),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.clickable(onClick = onOpenCast),
                                    )
                                } else if (canvasEnabled && canvas?.hasCanvas == true) {
                                    Text(
                                        text = stringResource(R.string.stage_video_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accent,
                                        maxLines = 1,
                                    )
                                }
                            }

                            MystifyIconButton(
                                icon = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.action_more),
                                onClick = { showStageMenu = true },
                                size = 40.dp,
                                iconSize = 22.dp,
                                active = showStageMenu || activeView != StageView.COVER,
                                badgeDot = hasActiveStageTool,
                                floatingGlass = true,
                            )
                        }

                Spacer(modifier = Modifier.height(14.dp))

                when (activeView) {
                    StageView.LYRICS -> {
                        LyricsPanel(
                            lyrics = lyrics,
                            loading = lyricsLoading,
                            positionMs = snapshot.positionMs,
                            durationMs = snapshot.durationMs,
                            isPlaying = snapshot.playing,
                            offsetMs = lyricsOffsetMs,
                            showFurigana = showFurigana,
                            showRomanization = showRomanization,
                            onOffsetChange = onLyricsOffsetChange,
                            onToggleFurigana = onToggleFurigana,
                            onToggleRomanization = onToggleRomanization,
                            onSeekToMs = { target -> onCommand("seek", target) },
                            onRetry = { fetchLyrics(trackUri, allowCache = false) },
                            modifier = Modifier.weight(1f),
                            hideToolbar = hideLyricsToolbar,
                            inactiveLineOpacity = lyricInactiveOpacity,
                            activeGlowIntensity = lyricGlowIntensity,
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Compact transport strip so users control playback without leaving lyrics.
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 22.dp,
                            padding = 12.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val lyricsStripTitle = track?.title ?: stringResource(R.string.app_name)
                                    Text(
                                        text = lyricsStripTitle,
                                        style = MaterialTheme.typography.bodyLarge.withArabicScriptFallback(lyricsStripTitle, isTitle = true),
                                        color = colors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${formatDurationMs(snapshot.positionMs)} / ${formatDurationMs(snapshot.durationMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.muted,
                                    )
                                }
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    MystifyIconButton(
                                        icon = Icons.Rounded.SkipPrevious,
                                        contentDescription = stringResource(R.string.action_previous),
                                        onClick = { onCommand("previous", 0L) },
                                        size = 38.dp,
                                        iconSize = 22.dp,
                                    )
                                    MystifyPlayButton(
                                        playing = snapshot.playing,
                                        loading = snapshot.audioLoading,
                                        size = 44.dp,
                                        onClick = { onCommand("toggle", 0L) },
                                    )
                                    MystifyIconButton(
                                        icon = Icons.Rounded.SkipNext,
                                        contentDescription = stringResource(R.string.action_next),
                                        onClick = { onCommand("next", 0L) },
                                        size = 38.dp,
                                        iconSize = 22.dp,
                                    )
                                }
                                }
                            }
                        }
                    }

                    StageView.QUEUE -> {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    padding = 16.dp,
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.queue_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.text,
                            )
                            if (snapshot.upcoming.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.tone(0.08f))
                                        .clickable { onCommand("clear_queue", 0L) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = colors.muted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        stringResource(R.string.clear_queue),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.muted,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (snapshot.upcoming.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (snapshot.hasTrack && (snapshot.audioLoading || snapshot.playing) && !snapshot.remoteActive) {
                                        stringResource(R.string.queue_loading_next)
                                    } else {
                                        stringResource(R.string.queue_empty)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.muted,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(
                                    items = snapshot.upcoming,
                                    key = { "${it.index}-${it.track.uri}" },
                                    contentType = { "queue_row" },
                                ) { item ->
                                    val queueRowShape = if (isGlass) SquircleShape(14.dp) else RoundedCornerShape(12.dp)
                                    val queueArtShape = if (isGlass) SquircleShape(8.dp) else RoundedCornerShape(8.dp)
                                    val playable = item.track.playable
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(queueRowShape)
                                            .background(colors.tone(0.05f))
                                            .graphicsLayer { alpha = if (playable) 1f else 0.42f }
                                            .liquidPressFeedback(onClick = {
                                                if (playable) {
                                                    onCommand("play_upcoming", item.index.toLong())
                                                } else {
                                                    val msg = context.getString(R.string.track_unavailable)
                                                    if (toastHost != null) toastHost.show(msg)
                                                    else Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                }
                                            })
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(queueArtShape)
                                                .background(colors.raised)
                                                .mystifyCoverOutline(colors, queueArtShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (!item.track.artUrl.isNullOrEmpty()) {
                                                AsyncImage(
                                                    model = item.track.artUrl,
                                                    contentDescription = item.track.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(42.dp),
                                                )
                                            } else {
                                                Image(
                                                    painter = painterResource(id = R.drawable.mystify_logo),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(24.dp),
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                item.track.title,
                                                style = MaterialTheme.typography.bodyLarge.withArabicScriptFallback(item.track.title, isTitle = true),
                                                color = if (playable) colors.text else colors.muted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                item.track.artists,
                                                style = MaterialTheme.typography.bodyMedium.withArabicScriptFallback(item.track.artists),
                                                color = colors.muted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            formatDurationMs(item.track.durationMs),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.faint,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                    }

                    StageView.COVER -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .then(if (!showVideoBackdrop) Modifier.verticalScroll(coverScrollState) else Modifier),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = if (showVideoBackdrop) Arrangement.Bottom else Arrangement.Center,
                ) {
                    if (showVideoBackdrop) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    AnimatedVisibility(
                        visible = !showVideoBackdrop,
                        enter = fadeIn(tween(320)) +
                            scaleIn(initialScale = 0.84f, animationSpec = MystifySprings.bouncy()) +
                            expandVertically(animationSpec = MystifySprings.smooth()),
                        exit = fadeOut(tween(240)) +
                            scaleOut(targetScale = 0.88f, animationSpec = tween(240)) +
                            shrinkVertically(animationSpec = tween(260)),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val isVinyl = coverShapeStyle == CoverShapeStyle.VINYL
                            val coverCorner = if (isGlass) 22.dp else 10.dp
                            val coverShape = when {
                                coverShapeStyle == CoverShapeStyle.CIRCLE || isVinyl -> CircleShape
                                coverShapeStyle == CoverShapeStyle.SQUARE -> RoundedCornerShape(0.dp)
                                isGlass -> SquircleShape(coverCorner)
                                else -> RoundedCornerShape(coverCorner)
                            }
                            var vinylAngleDeg by remember(trackUri) { mutableFloatStateOf(0f) }
                            LaunchedEffect(isVinyl, snapshot.playing, reduceMotion, isTransitioning, trackUri) {
                                if (!isVinyl || !snapshot.playing || reduceMotion || isTransitioning) return@LaunchedEffect
                                var lastNanos = 0L
                                while (isActive) {
                                    androidx.compose.runtime.withFrameNanos { nanos ->
                                        if (lastNanos != 0L) {
                                            val dtMs = ((nanos - lastNanos) / 1_000_000f).coerceIn(0f, 100f)
                                            // 33 1/3 RPM = 200 deg/sec = 0.2 deg/ms (upstream v0.10.4 picture-disc).
                                            vinylAngleDeg = (vinylAngleDeg + dtMs * 0.2f) % 360f
                                        }
                                        lastNanos = nanos
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.84f)
                                    .aspectRatio(1f)
                                    .scale(artworkScale)
                                    .graphicsLayer {
                                        if (isVinyl) rotationZ = vinylAngleDeg
                                    }
                                    .shadow(24.dp, coverShape, ambientColor = Color.Black.copy(alpha = 0.5f))
                                    .clip(coverShape)
                                    .background(colors.raised)
                                    .mystifyCoverOutline(colors, coverShape)
                                    .clickable(enabled = !track?.artUrl.isNullOrEmpty()) {
                                        showArtworkLightbox = true
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!track?.artUrl.isNullOrEmpty()) {
                                    AsyncImage(
                                        model = track?.artUrl,
                                        contentDescription = track?.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.mystify_logo),
                                        contentDescription = null,
                                        modifier = Modifier.size(96.dp),
                                    )
                                }
                                if (isVinyl) {
                                    // Subtle concentric vinyl grooves & spindle ring matching upstream picture-disc.
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .border(2.dp, Color.Black.copy(alpha = 0.42f), CircleShape)
                                            .padding(14.dp)
                                            .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                            .padding(14.dp)
                                            .border(1.dp, Color.Black.copy(alpha = 0.26f), CircleShape),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(colors.bgBottom.copy(alpha = 0.90f))
                                            .border(1.5.dp, Color.White.copy(alpha = 0.30f), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.85f)),
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(26.dp))
                        }
                    }

                    val stageTitle = track?.title ?: stringResource(R.string.app_name)
                    Text(
                        text = stageTitle,
                        style = MaterialTheme.typography.headlineMedium.withArabicScriptFallback(stageTitle, isTitle = true),
                        color = colors.text,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val stageSub = listOfNotNull(
                        track?.artists?.takeIf { it.isNotEmpty() },
                        track?.album?.takeIf { it.isNotEmpty() },
                    ).joinToString(" · ")
                    Text(
                        text = stageSub,
                        style = MaterialTheme.typography.bodyLarge.withArabicScriptFallback(stageSub),
                        color = colors.muted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (!snapshot.error.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = LocalizedErrorMapper.localizeError(context, snapshot.error, LocalIsOnline.current),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.danger,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Liquid Glass LENS seek slider (always LTR for consistent playback timeline)
                    val shownFraction = if (isScrubbing) scrubFraction else snapshot.progressFraction
                    val shownPosMs = (shownFraction * snapshot.durationMs).toLong()
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            LiquidGlassSlider(
                                value = shownFraction,
                                onValueChange = {
                                    isScrubbing = true
                                    scrubFraction = it
                                },
                                onValueChangeFinished = {
                                    val target = (scrubFraction * snapshot.durationMs).toLong()
                                    isScrubbing = false
                                    onCommand("seek", target)
                                },
                                activeColor = colors.accent,
                                trackColor = colors.tone(0.18f),
                                scale = 0.92f,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    formatDurationMs(shownPosMs),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.muted,
                                )
                                Text(
                                    formatDurationMs(snapshot.durationMs),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.muted,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (visualizerEnabled) {
                        SpectrumVisualizer(
                            bars = spectrumBars,
                            isPlaying = snapshot.playing,
                            height = 36.dp,
                            style = visualizerStyle,
                            palette = visualizerPalette,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    // Main transport controls (always left-to-right even in Arabic RTL)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        MystifyIconButton(
                            icon = Icons.Rounded.Shuffle,
                            contentDescription = stringResource(R.string.action_shuffle),
                            onClick = { onCommand("toggle_shuffle", 0L) },
                            size = 44.dp,
                            iconSize = 22.dp,
                            active = snapshot.shuffle,
                            isModeToggle = true,
                            floatingGlass = true,
                            tint = colors.muted,
                        )
                        MystifyIconButton(
                            icon = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.action_previous),
                            onClick = { onCommand("previous", 0L) },
                            size = 52.dp,
                            iconSize = 28.dp,
                            floatingGlass = true,
                        )
                        MystifyPlayButton(
                            playing = snapshot.playing,
                            loading = snapshot.audioLoading,
                            size = 68.dp,
                            onClick = { onCommand("toggle", 0L) },
                        )
                        MystifyIconButton(
                            icon = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.action_next),
                            onClick = { onCommand("next", 0L) },
                            size = 52.dp,
                            iconSize = 28.dp,
                            floatingGlass = true,
                        )
                        val repeatActive = snapshot.repeat != "off"
                        MystifyIconButton(
                            icon = if (snapshot.repeat == "track") Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = stringResource(R.string.action_repeat),
                            onClick = { onCommand("cycle_repeat", 0L) },
                            size = 44.dp,
                            iconSize = 22.dp,
                            active = repeatActive,
                            isModeToggle = true,
                            floatingGlass = true,
                            tint = colors.muted,
                        )
                    }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Volume + Audio Quality footer
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        padding = 14.dp,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = colors.muted, modifier = Modifier.size(20.dp))
                                    LiquidGlassSlider(
                                        value = snapshot.volume,
                                        onValueChange = { vol ->
                                            onCommand("volume", (vol * 1000f).toLong().coerceIn(0L, 1000L))
                                        },
                                        activeColor = colors.accent,
                                        trackColor = colors.tone(0.16f),
                                        scale = 0.85f,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            val qualityRowShape = if (isGlass) SquircleShape(14.dp) else RoundedCornerShape(12.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(qualityRowShape)
                                    .background(colors.tone(0.06f))
                                    .liquidPressFeedback(onClick = { showQualityDialog = true })
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                    Text(stringResource(R.string.audio_quality_title), style = MaterialTheme.typography.bodyMedium, color = colors.text)
                                }
                                Text(stringResource(audioQuality.labelRes), style = MaterialTheme.typography.labelLarge, color = colors.accent)
                            }
                        }
                    }
                    }
                }
                }
            }
        }
            }
            // In-window overlays refract the REAL rendered Stage cover/Canvas & controls.
            CompositionLocalProvider(
                LocalLiquidBackdrop provides stageSceneBackdrop,
                LocalBackgroundBackdrop provides stageBgBackdrop,
                LocalInsideContentBackdrop provides false,
            ) {
                LiquidOverlayLayer(state = stageOverlayHost)
            }
        }
    }
}

@Composable
private fun StageMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    trailingText: String? = null,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    val tint = if (active) colors.accent else colors.text
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SquircleShape(14.dp))
            .background(if (active) colors.accent.copy(alpha = 0.14f) else Color.Transparent)
            .liquidPressFeedback(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!trailingText.isNullOrEmpty()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) colors.accent else colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun EqSettings.localizedPresetName(context: android.content.Context): String = when (presetName) {
    "Flat" -> context.getString(R.string.eq_preset_flat)
    "Custom" -> context.getString(R.string.eq_preset_custom)
    else -> presetName
}
