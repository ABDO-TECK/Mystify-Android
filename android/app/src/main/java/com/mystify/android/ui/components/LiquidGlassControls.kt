package com.mystify.android.ui.components

import android.os.Build
import android.os.PowerManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.mystify.android.core.computeDownloadCompletedPercent
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.MystifySprings
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure physics helper matching `vendor/rust-glass/src/widgets/press.rs::rubber_band`.
 * Always returns a finite value strictly bounded within `[-limit, +limit]`.
 */
fun rubberBandOffset(overshoot: Float, limit: Float): Float {
    if (!overshoot.isFinite() || !limit.isFinite() || limit <= 0f) return 0f
    if (overshoot == 0f) return 0f
    val mag = abs(overshoot)
    val clamped = limit * (1f - 1f / (mag / limit + 1f))
    return (sign(overshoot) * clamped).coerceIn(-limit, limit)
}

/**
 * Pure area-conserving droplet stretch math matching `vendor/rust-glass/src/widgets/thumb.rs`.
 * Returns `(scaleX, scaleY)` such that `scaleX * scaleY == 1f`.
 */
fun computeDropletThumbScale(
    velocityPxPerSec: Float,
    lift: Float,
    amount: Float = 0.159f,
    atK: Float = 2.4f,
): Pair<Float, Float> {
    if (!velocityPxPerSec.isFinite() || !lift.isFinite() || !amount.isFinite() || !atK.isFinite() || atK <= 0f) {
        return 1f to 1f
    }
    val l = lift.coerceIn(0f, 1f)
    val u = abs(velocityPxPerSec) / 1000f
    val s = amount.coerceIn(0f, 0.45f) * tanh(u / atK)
    val sx = (1f + s * (0.2f + 0.8f * l)).coerceIn(0.82f, 1.25f)
    val sy = (1f / sx).coerceIn(0.80f, 1.22f)
    return sx to sy
}

/**
 * Pure NaN-safe slider fraction mapping with optional discrete step snapping and RTL mirroring.
 */
fun resolveSliderFraction(
    pointerX: Float,
    trackStart: Float,
    trackEnd: Float,
    steps: Int = 0,
    isRtl: Boolean = false,
): Float {
    if (!pointerX.isFinite() || !trackStart.isFinite() || !trackEnd.isFinite()) return 0f
    val span = trackEnd - trackStart
    if (span <= 0.001f) return 0f
    val raw = if (isRtl) {
        ((trackEnd - pointerX) / span).coerceIn(0f, 1f)
    } else {
        ((pointerX - trackStart) / span).coerceIn(0f, 1f)
    }
    if (steps <= 0) return raw
    val intervals = (steps + 1).toFloat()
    return ((raw * intervals).roundToInt() / intervals).coerceIn(0f, 1f)
}

/**
 * Liquid Glass `Slider` mirroring `vendor/rust-glass/src/widgets/slider.rs`:
 * - Resting opaque capsule thumb that lifts into a clear refractive `LENS` droplet while held.
 * - Area-conserving velocity stretch + rubber-band edge overshoot.
 * - Clean flat knob fallback in `MystifySkin.MYSTIFY_FLAT`.
 */
@Composable
fun LiquidGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    activeColor: Color? = null,
    trackColor: Color? = null,
    scale: Float = 0.90f,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val backdrop = resolveActiveLiquidBackdrop()
    val canRefract = isGlass &&
        backdrop != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val safeScale = scale.coerceIn(0.6f, 1.35f)
    val restW = if (isGlass) (34f * safeScale).dp else 14.dp
    val restH = if (isGlass) (22f * safeScale).dp else 14.dp
    val liftW = (46f * safeScale).dp
    val liftH = (31f * safeScale).dp
    val trackH = if (isGlass) (7.dp * safeScale) else 4.dp
    val boxH = (liftH + 4.dp).coerceAtLeast(36.dp)

    val rangeStart = valueRange.start
    val rangeSpan = (valueRange.endInclusive - rangeStart).coerceAtLeast(1e-6f)
    val normalized = ((value - rangeStart) / rangeSpan).coerceIn(0f, 1f)

    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentValueRange by rememberUpdatedState(valueRange)
    val currentSteps by rememberUpdatedState(steps)

    var held by remember { mutableStateOf(false) }
    var overshootPx by remember { mutableFloatStateOf(0f) }
    var velocityPx by remember { mutableFloatStateOf(0f) }
    var lastDragX by remember { mutableFloatStateOf(0f) }
    var lastDragTime by remember { mutableLongStateOf(0L) }

    val animFraction by animateFloatAsState(
        targetValue = normalized,
        animationSpec = if (held) MystifySprings.snap() else MystifySprings.smooth(),
        label = "glassSliderFrac",
    )
    val lift by animateFloatAsState(
        targetValue = if (held && isGlass && enabled) 1f else 0f,
        animationSpec = MystifySprings.press(),
        label = "glassSliderLift",
    )
    val animOvershoot by animateFloatAsState(
        targetValue = if (held) overshootPx else 0f,
        animationSpec = MystifySprings.press(),
        label = "glassSliderOver",
    )
    val animVel by animateFloatAsState(
        targetValue = if (held) velocityPx else 0f,
        animationSpec = MystifySprings.smooth(),
        label = "glassSliderVel",
    )

    val activeTint = activeColor ?: colors.accent
    val inactiveTint = trackColor ?: colors.tone(if (colors.isLight) 0.14f else 0.18f)
    val thumbShape = remember(isGlass) { if (isGlass) SquircleShape(999.dp, isCapsule = true) else CircleShape }
    val trackShape = CircleShape

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(boxH)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .pointerInput(enabled, isRtl) {
                if (!enabled) return@pointerInput
                val halfRestPx = with(density) { (restW * 0.5f).toPx() }
                val overLimitPx = with(density) { (10.dp * safeScale).toPx() }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val trackStart = halfRestPx
                    val trackEnd = (size.width - halfRestPx).coerceAtLeast(trackStart + 1f)
                    held = true
                    lastDragX = down.position.x
                    lastDragTime = down.uptimeMillis
                    velocityPx = 0f

                    fun emitAt(x: Float) {
                        val frac = resolveSliderFraction(x, trackStart, trackEnd, currentSteps, isRtl = isRtl)
                        val vr = currentValueRange
                        currentOnValueChange(vr.start + frac * (vr.endInclusive - vr.start))
                        val rawOver = when {
                            x < trackStart -> x - trackStart
                            x > trackEnd -> x - trackEnd
                            else -> 0f
                        }
                        val over = if (isRtl) -rawOver else rawOver
                        overshootPx = rubberBandOffset(over, overLimitPx)
                    }

                    emitAt(down.position.x)
                    var dragged = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            break
                        }
                        val dtMs = (change.uptimeMillis - lastDragTime).coerceAtLeast(1L)
                        val rawDx = change.position.x - lastDragX
                        val dx = if (isRtl) -rawDx else rawDx
                        if (abs(change.position.x - down.position.x) > 4f || dragged) {
                            dragged = true
                            velocityPx = (dx / (dtMs / 1000f)).coerceIn(-4000f, 4000f)
                            lastDragX = change.position.x
                            lastDragTime = change.uptimeMillis
                            emitAt(change.position.x)
                            change.consume()
                        }
                    }
                    held = false
                    overshootPx = 0f
                    velocityPx = 0f
                    currentOnFinished?.invoke()
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val totalW = maxWidth
        val usableW = (totalW - restW).coerceAtLeast(1.dp)
        val curThumbW = androidx.compose.ui.unit.lerp(restW, liftW, lift)
        val curThumbH = androidx.compose.ui.unit.lerp(restH, liftH, lift)
        val centerX = restW * 0.5f + usableW * animFraction.coerceIn(0f, 1f) + with(density) { animOvershoot.toDp() }
        val (stretchX, stretchY) = computeDropletThumbScale(animVel, lift)

        // Track background & filled progress bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackH)
                .clip(trackShape)
                .background(inactiveTint),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((animFraction).coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(trackShape)
                    .background(activeTint),
            )
            if (steps in 1..12) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = restW * 0.5f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(steps + 2) {
                        Box(
                            modifier = Modifier
                                .size((2.5.dp * safeScale))
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.22f)),
                        )
                    }
                }
            }
        }

        // Droplet Thumb (`solid knob` at rest -> `clear LENS` while held)
        val knobColor = if (colors.isLight) Color.White else Color(0xFFF6F7FC)
        val knobOpacity = (1f - lift * 0.88f).coerceIn(0.08f, 1f)
        val thumbCornerPx = with(density) { (curThumbH * 0.5f).toPx() }
        val thumbOffsetPx = with(density) { (centerX - curThumbW * 0.5f).toPx() }.roundToInt()

        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffsetPx, 0) }
                .size(width = curThumbW, height = curThumbH)
                .graphicsLayer {
                    scaleX = stretchX
                    scaleY = stretchY
                }
                .liquidOuterShadow(
                    shape = thumbShape,
                    shadowColor = colors.scrim,
                    alpha = if (isGlass) 0.22f + 0.10f * lift else 0.18f,
                    radiusPx = with(density) { (6.dp + 4.dp * lift).toPx() },
                    offsetYPx = with(density) { (2.dp + 3.dp * lift).toPx() },
                )
                .clip(thumbShape)
                .then(
                    if (canRefract && lift > 0.05f) {
                        Modifier
                    } else if (isGlass) {
                        Modifier.background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = (knobOpacity + 0.06f).coerceAtMost(1f)),
                                    knobColor.copy(alpha = knobOpacity),
                                )
                            ),
                            thumbShape,
                        )
                    } else {
                        Modifier.background(activeTint, thumbShape)
                    }
                )
                .border(
                    width = if (isGlass) 0.85.dp else 0.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (isGlass) 0.88f else 0f),
                            Color.White.copy(alpha = if (isGlass) 0.30f else 0f),
                            colors.scrim.copy(alpha = if (isGlass) 0.18f else 0f),
                        )
                    ),
                    shape = thumbShape,
                ),
        ) {
            if (canRefract && lift > 0.05f) {
                RealLiquidGlassBackdropLayer(
                    modifier = Modifier.matchParentSize(),
                    cornerRadiusPx = thumbCornerPx,
                    tintColor = knobColor.copy(alpha = knobOpacity * 0.45f),
                    opacity = 0.94f,
                    preset = GlassMaterialPreset.LENS,
                    isCapsule = true,
                    isLight = colors.isLight,
                    glow = lift * 0.38f,
                    explicitBackdrop = backdrop,
                )
            }
        }
    }
}

/**
 * Liquid Glass `Toggle` mirroring `vendor/rust-glass/src/widgets/toggle.rs`.
 */
@Composable
fun LiquidGlassToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tintColor: Color? = null,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val backdrop = resolveActiveLiquidBackdrop()
    val canRefract = isGlass &&
        backdrop != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val trackW = if (isGlass) 54.dp else 44.dp
    val trackH = if (isGlass) 28.dp else 24.dp
    val restW = if (isGlass) 30.dp else 20.dp
    val restH = if (isGlass) 22.dp else 20.dp
    val liftW = 38.dp
    val liftH = 28.dp
    val pad = if (isGlass) 3.dp else 2.dp

    val isRtlToggle = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentChecked by rememberUpdatedState(checked)
    val currentOnChange by rememberUpdatedState(onCheckedChange)

    var held by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(-1f) }

    val targetPos = when {
        dragFrac >= 0f -> dragFrac
        checked -> 1f
        else -> 0f
    }
    val animPos by animateFloatAsState(
        targetValue = targetPos,
        animationSpec = if (held) MystifySprings.snap() else MystifySprings.smooth(),
        label = "glassTogglePos",
    )
    val lift by animateFloatAsState(
        targetValue = if (held && isGlass && enabled) 1f else 0f,
        animationSpec = MystifySprings.press(),
        label = "glassToggleLift",
    )

    val onColor = tintColor ?: colors.accent
    val offColor = colors.tone(if (colors.isLight) 0.16f else 0.18f)
    val trackColor = lerp(offColor, onColor, animPos.coerceIn(0f, 1f))
    val thumbShape = remember(isGlass) { if (isGlass) SquircleShape(999.dp, isCapsule = true) else CircleShape }

    val travelPx = with(density) { (trackW - pad * 2 - restW).toPx() }.coerceAtLeast(1f)
    val curW = androidx.compose.ui.unit.lerp(restW, liftW, lift)
    val curH = androidx.compose.ui.unit.lerp(restH, liftH, lift)
    val centerX = pad + restW * 0.5f + with(density) { (travelPx * animPos.coerceIn(0f, 1f)).toDp() }

    Box(
        modifier = modifier
            .size(width = trackW, height = trackH)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .semantics {
                role = Role.Switch
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
            }
            .pointerInput(enabled, isRtlToggle) {
                if (!enabled) return@pointerInput
                val minX = with(density) { (pad + restW * 0.5f).toPx() }
                val maxX = (size.width - minX).coerceAtLeast(minX + 1f)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    held = true
                    var moved = false
                    var lastFrac = if (currentChecked) 1f else 0f
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (abs(change.position.x - down.position.x) > 5f || moved) {
                            moved = true
                            lastFrac = if (isRtlToggle) {
                                ((maxX - change.position.x) / (maxX - minX)).coerceIn(0f, 1f)
                            } else {
                                ((change.position.x - minX) / (maxX - minX)).coerceIn(0f, 1f)
                            }
                            dragFrac = lastFrac
                            change.consume()
                        }
                    }
                    val next = if (moved) lastFrac >= 0.5f else !currentChecked
                    held = false
                    dragFrac = -1f
                    if (next != currentChecked) {
                        currentOnChange(next)
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        // Capsule track
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(trackColor)
                .border(
                    width = if (isGlass) 0.75.dp else 0.dp,
                    color = if (isGlass) colors.tone(0.18f) else Color.Transparent,
                    shape = CircleShape,
                ),
        )

        val knobColor = Color.White
        val knobOpacity = (1f - lift * 0.85f).coerceIn(0.12f, 1f)
        val thumbCornerPx = with(density) { (curH * 0.5f).toPx() }
        val offsetXPx = with(density) { (centerX - curW * 0.5f).toPx() }.roundToInt()

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetXPx, 0) }
                .size(width = curW, height = curH)
                .liquidOuterShadow(
                    shape = thumbShape,
                    shadowColor = colors.scrim,
                    alpha = 0.22f,
                    radiusPx = with(density) { 5.dp.toPx() },
                    offsetYPx = with(density) { 2.dp.toPx() },
                )
                .clip(thumbShape)
                .then(
                    if (canRefract && lift > 0.08f) {
                        Modifier
                    } else {
                        Modifier.background(knobColor.copy(alpha = knobOpacity), thumbShape)
                    }
                )
                .border(
                    width = if (isGlass) 0.8.dp else 0.dp,
                    color = if (isGlass) Color.White.copy(alpha = 0.72f) else Color.Transparent,
                    shape = thumbShape,
                ),
        ) {
            if (canRefract && lift > 0.08f) {
                RealLiquidGlassBackdropLayer(
                    modifier = Modifier.matchParentSize(),
                    cornerRadiusPx = thumbCornerPx,
                    tintColor = knobColor.copy(alpha = knobOpacity * 0.35f),
                    opacity = 0.92f,
                    preset = GlassMaterialPreset.LENS,
                    isCapsule = true,
                    isLight = colors.isLight,
                    glow = lift * 0.3f,
                    explicitBackdrop = backdrop,
                )
            }
        }
    }
}

/**
 * Liquid Glass `Segmented` control mirroring `vendor/rust-glass/src/widgets/segmented.rs`.
 */
@Composable
fun LiquidGlassSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    if (options.isEmpty()) return
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val density = LocalDensity.current
    val insideGlass = LocalInsideGlassSurface.current
    val backdrop = resolveActiveLiquidBackdrop()
    val canRefract = isGlass &&
        !insideGlass &&
        backdrop != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val count = options.size
    val safeIndex = selectedIndex.coerceIn(0, count - 1)
    val trackHeight = if (compact) 32.dp else 38.dp
    val trackShape = remember(isGlass) {
        if (isGlass) SquircleShape(999.dp, isCapsule = true) else RoundedCornerShape(12.dp)
    }
    val thumbShape = remember(isGlass) {
        if (isGlass) SquircleShape(999.dp, isCapsule = true) else RoundedCornerShape(9.dp)
    }

    var held by remember { mutableStateOf(false) }
    var dragSlot by remember { mutableFloatStateOf(-1f) }

    val targetSlot = if (dragSlot >= 0f) dragSlot else safeIndex.toFloat()
    val animSlot by animateFloatAsState(
        targetValue = targetSlot,
        animationSpec = MystifySprings.smooth(),
        label = "glassSegSlot",
    )
    val lift by animateFloatAsState(
        targetValue = if (held && isGlass) 1f else 0f,
        animationSpec = MystifySprings.press(),
        label = "glassSegLift",
    )
    val isRtlSeg = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentOnSelect by rememberUpdatedState(onSelect)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight)
            .clip(trackShape)
            .background(colors.tone(if (colors.isLight) 0.10f else 0.08f))
            .border(
                width = if (isGlass) 0.75.dp else 0.dp,
                color = if (isGlass) colors.tone(0.14f) else Color.Transparent,
                shape = trackShape,
            )
            .pointerInput(count, isRtlSeg) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    held = true
                    fun xToSlot(x: Float): Float {
                        val visual = ((x / size.width.coerceAtLeast(1)) * count - 0.5f)
                            .coerceIn(0f, (count - 1).toFloat())
                        return if (isRtlSeg) (count - 1).toFloat() - visual else visual
                    }
                    var moved = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            val pick = xToSlot(change.position.x).roundToInt().coerceIn(0, count - 1)
                            currentOnSelect(pick)
                            break
                        }
                        if (abs(change.position.x - down.position.x) > 8f || moved) {
                            moved = true
                            dragSlot = xToSlot(change.position.x)
                            change.consume()
                        }
                    }
                    held = false
                    dragSlot = -1f
                }
            }
            .padding(3.dp),
    ) {
        val slotW = (maxWidth / count).coerceAtLeast(1.dp)
        val offsetX = slotW * animSlot.coerceIn(0f, (count - 1).toFloat())
        val thumbCornerPx = with(density) { (trackHeight * 0.5f).toPx() }

        // Sliding LENS thumb
        Box(
            modifier = Modifier
                .offset(x = offsetX)
                .width(slotW)
                .fillMaxHeight()
                .graphicsLayer {
                    scaleX = 1f + 0.04f * lift
                    scaleY = 1f + 0.12f * lift
                }
                .liquidOuterShadow(
                    shape = thumbShape,
                    shadowColor = colors.scrim,
                    alpha = if (isGlass) 0.20f else 0f,
                    radiusPx = with(density) { 6.dp.toPx() },
                    offsetYPx = with(density) { 2.dp.toPx() },
                )
                .clip(thumbShape)
                .then(
                    if (canRefract && lift > 0.1f) {
                        Modifier
                    } else if (isGlass) {
                        Modifier.background(
                            Brush.verticalGradient(
                                listOf(
                                    colors.accent.copy(alpha = 0.28f + 0.08f * lift),
                                    colors.accent.copy(alpha = 0.18f),
                                )
                            ),
                            thumbShape,
                        )
                    } else {
                        Modifier.background(colors.accent, thumbShape)
                    }
                )
                .border(
                    width = if (isGlass) 0.85.dp else 0.dp,
                    color = if (isGlass) colors.tone(0.30f).copy(alpha = 0.30f + 0.2f * lift) else Color.Transparent,
                    shape = thumbShape,
                ),
        ) {
            if (canRefract && lift > 0.1f) {
                RealLiquidGlassBackdropLayer(
                    modifier = Modifier.matchParentSize(),
                    cornerRadiusPx = thumbCornerPx,
                    tintColor = colors.accent.copy(alpha = 0.20f),
                    opacity = 0.90f,
                    preset = GlassMaterialPreset.LENS,
                    isCapsule = true,
                    isLight = colors.isLight,
                    glow = lift * 0.35f,
                    explicitBackdrop = backdrop,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val activeVisualIdx = animSlot.roundToInt().coerceIn(0, count - 1)
            options.forEachIndexed { idx, label ->
                val selected = idx == activeVisualIdx
                val labelScale by animateFloatAsState(
                    targetValue = if (selected && held && isGlass) 1.09f else 1f,
                    animationSpec = MystifySprings.press(),
                    label = "segLabelScale",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                        color = when {
                            selected && !isGlass -> colors.ink
                            selected -> colors.text
                            else -> colors.muted
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer {
                            scaleX = labelScale
                            scaleY = labelScale
                        },
                    )
                }
            }
        }
    }
}

/**
 * Liquid Glass `TextEdit` mirroring `vendor/rust-glass/src/widgets/text_edit.rs`:
 * continuous capsule for single-line inputs, `16dp` squircle for multi-line inputs.
 */
@Composable
fun LiquidGlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    showClearButton: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    textStyle: TextStyle? = null,
    enabled: Boolean = true,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val insideGlass = LocalInsideGlassSurface.current
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val backdrop = resolveActiveLiquidBackdrop()
    val quality = LocalGlassQuality.current
    val canRefract = isGlass &&
        !insideGlass &&
        singleLine &&
        backdrop != null &&
        shouldUseHardwareGlassShader(Build.VERSION.SDK_INT, quality)

    val shape = remember(isGlass, singleLine) {
        when {
            isGlass && singleLine -> SquircleShape(999.dp, isCapsule = true)
            isGlass -> SquircleShape(16.dp)
            else -> RoundedCornerShape(if (singleLine) 14.dp else 12.dp)
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = when {
            focused -> colors.accent.copy(alpha = 0.92f)
            insideGlass && isGlass -> colors.tone(0.32f)
            isGlass -> colors.tone(0.18f)
            else -> colors.tone(0.14f)
        },
        animationSpec = MystifySprings.snap(),
        label = "glassFieldBorder",
    )
    val borderWidth by animateDpAsState(
        targetValue = when {
            focused -> 1.5.dp
            insideGlass && isGlass -> 1.1.dp
            else -> 0.9.dp
        },
        animationSpec = MystifySprings.snap(),
        label = "glassFieldBorderW",
    )

    val effectiveTextStyle = (textStyle ?: MaterialTheme.typography.bodyLarge).copy(
        color = if (enabled) colors.text else colors.faint,
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (singleLine) 46.dp else 64.dp)
            .clip(shape)
            .then(
                if (canRefract) Modifier
                else Modifier.background(
                    color = when {
                        insideGlass && isGlass && colors.isLight ->
                            Color.Black.copy(alpha = if (focused) 0.10f else 0.06f)
                        insideGlass && isGlass ->
                            lerp(colors.popup, Color.White, if (focused) 0.14f else 0.08f)
                                .copy(alpha = if (focused) 0.90f else 0.78f)
                        focused -> colors.tone(if (colors.isLight) 0.70f else 0.10f)
                        else -> colors.tone(if (colors.isLight) 0.55f else 0.06f)
                    },
                    shape = shape,
                )
            )
            .border(width = borderWidth, color = borderColor, shape = shape),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
    ) {
        if (canRefract) {
            RealLiquidGlassBackdropLayer(
                modifier = Modifier.matchParentSize(),
                cornerRadiusPx = with(density) { 23.dp.toPx() },
                tintColor = colors.panel.copy(alpha = if (focused) 0.42f else 0.30f),
                opacity = 0.88f,
                preset = GlassMaterialPreset.REGULAR,
                isCapsule = true,
                isLight = colors.isLight,
                explicitBackdrop = backdrop,
            )
        }

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            textStyle = effectiveTextStyle,
            cursorBrush = SolidColor(colors.accent),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = interactionSource,
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (singleLine) 16.dp else 14.dp,
                            vertical = if (singleLine) 11.dp else 12.dp,
                        ),
                    verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = if (focused) colors.accent else colors.muted,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
                    ) {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(
                                text = placeholder,
                                style = effectiveTextStyle,
                                color = if (insideGlass && isGlass) colors.muted.copy(alpha = 0.85f) else colors.faint,
                                maxLines = if (singleLine) 1 else 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                    if (showClearButton && value.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = colors.muted,
                            modifier = Modifier
                                .size(18.dp)
                                .liquidPressFeedback(onClick = { onValueChange("") }),
                        )
                    } else if (trailingIcon != null) {
                        trailingIcon()
                    }
                }
            },
        )
    }
}

/**
 * Icon button mirroring `crates/mystify/src/ui_kit.rs::icon_hover`:
 * - Supports `isModeToggle` gradient + accent rim (Shuffle/Repeat).
 * - Supports `floatingGlass` real backdrop refraction over artwork/lists.
 * - Uses `liquidPressFeedback` and optional indicator `badgeDot`.
 */
@Composable
fun MystifyIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    active: Boolean = false,
    enabled: Boolean = true,
    isModeToggle: Boolean = false,
    floatingGlass: Boolean = false,
    prominent: Boolean = false,
    badgeDot: Boolean = false,
    tint: Color? = null,
    activeTint: Color? = null,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val insideGlass = LocalInsideGlassSurface.current
    val quality = LocalGlassQuality.current
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val backdrop = resolveActiveLiquidBackdrop()
    val useRealBackdrop = floatingGlass &&
        isGlass &&
        !insideGlass &&
        !prominent &&
        backdrop != null &&
        shouldUseHardwareGlassShader(Build.VERSION.SDK_INT, quality)

    val shape = remember(isGlass) { if (isGlass) SquircleShape(999.dp, isCapsule = true) else CircleShape }
    val resolvedTint = when {
        prominent -> colors.ink
        active -> activeTint ?: colors.accent
        tint != null -> tint
        isModeToggle -> if (colors.isDynamicAccentActive) lerp(colors.muted, colors.accent, 0.35f) else colors.muted
        else -> if (colors.isDynamicAccentActive) lerp(colors.text, colors.accent, 0.38f) else colors.text
    }.let { if (enabled) it else it.copy(alpha = 0.4f) }

    val bgBrush = when {
        prominent -> Brush.verticalGradient(listOf(colors.accent, colors.accent.copy(alpha = 0.88f)))
        active -> Brush.verticalGradient(
            listOf(
                colors.accent.copy(alpha = 0.40f),
                colors.accent.copy(alpha = 0.18f),
            )
        )
        isModeToggle && isGlass -> Brush.verticalGradient(
            listOf(colors.tone(0.16f), colors.tone(0.06f))
        )
        isModeToggle -> Brush.verticalGradient(
            listOf(colors.tone(0.08f), colors.tone(0.04f))
        )
        isGlass -> Brush.verticalGradient(
            listOf(colors.tone(0.20f), colors.tone(0.07f))
        )
        else -> Brush.verticalGradient(listOf(colors.tone(0.08f), colors.tone(0.08f)))
    }

    val specularSheen = if (isGlass && !prominent) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (active) 0.34f else (if (colors.isLight) 0.55f else 0.22f)),
                Color.White.copy(alpha = 0.04f),
                Color.Transparent,
            ),
            start = Offset.Zero,
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
        )
    } else null

    val borderWidth = when {
        active && isGlass -> 1.35.dp
        isModeToggle && active -> 1.25.dp
        isGlass -> 0.95.dp
        else -> 0.85.dp
    }
    val borderBrush = when {
        prominent -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.48f), Color.White.copy(alpha = 0.12f)))
        active && isGlass -> Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.62f),
                (activeTint ?: colors.accent).copy(alpha = 0.92f),
                (activeTint ?: colors.accent).copy(alpha = 0.46f),
            )
        )
        isModeToggle && active -> Brush.verticalGradient(
            listOf(colors.accent.copy(alpha = 0.85f), colors.accent.copy(alpha = 0.50f))
        )
        isGlass -> Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (colors.isLight) 0.72f else 0.38f),
                if (colors.isDynamicAccentActive) lerp(colors.tone(0.10f), colors.accent.copy(alpha = 0.42f), 0.55f) else colors.tone(0.10f),
                colors.accent.copy(alpha = if (colors.isDynamicAccentActive) 0.46f else 0.18f),
            )
        )
        else -> null
    }

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (isGlass && active && quality == GlassQuality.HIGH) {
                    Modifier.liquidOuterShadow(
                        shape = shape,
                        shadowColor = activeTint ?: colors.accent,
                        alpha = 0.36f,
                        radiusPx = with(density) { 8.dp.toPx() },
                        offsetYPx = with(density) { 2.dp.toPx() },
                    )
                } else Modifier
            )
            .clip(shape)
            .then(if (useRealBackdrop) Modifier else Modifier.background(bgBrush, shape))
            .then(
                if (borderBrush != null) Modifier.border(borderWidth, borderBrush, shape)
                else Modifier
            )
            .liquidPressFeedback(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (useRealBackdrop) {
            RealLiquidGlassBackdropLayer(
                modifier = Modifier.matchParentSize(),
                cornerRadiusPx = with(density) { (size * 0.5f).toPx() },
                tintColor = if (active) (activeTint ?: colors.accent).copy(alpha = 0.34f) else colors.panel.copy(alpha = 0.34f),
                opacity = if (active) 0.90f else 0.84f,
                preset = GlassMaterialPreset.REGULAR,
                isCapsule = true,
                isLight = colors.isLight,
                explicitBackdrop = backdrop,
            )
        }

        if (specularSheen != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(specularSheen, shape),
            )
        }

        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = resolvedTint,
            modifier = Modifier.size(iconSize),
        )

        if (isModeToggle && active) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.5.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(activeTint ?: colors.accent),
            )
        }

        if (badgeDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
            )
        }
    }
}

/**
 * Primary circular Play/Pause button mirroring `crates/mystify/src/ui_kit.rs::play_in`.
 */
@Composable
fun MystifyPlayButton(
    playing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    loading: Boolean = false,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val quality = LocalGlassQuality.current
    val density = LocalDensity.current
    val bottomTint = remember(colors.playBg, colors.secondaryAccent, isGlass) {
        if (isGlass) lerp(colors.playBg, colors.secondaryAccent, 0.25f) else colors.playBg
    }

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (quality == GlassQuality.HIGH) {
                    Modifier.liquidOuterShadow(
                        shape = CircleShape,
                        shadowColor = lerp(colors.scrim, colors.accent, 0.28f),
                        alpha = 0.34f,
                        radiusPx = with(density) { 12.dp.toPx() },
                        offsetYPx = with(density) { 4.dp.toPx() },
                    )
                } else Modifier
            )
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(colors.playBg, bottomTint),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY * 0.25f, Float.POSITIVE_INFINITY),
                ),
                CircleShape,
            )
            .then(
                if (isGlass) {
                    Modifier.border(
                        width = 1.15.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.72f),
                                Color.White.copy(alpha = 0.16f),
                                colors.accent.copy(alpha = 0.38f),
                            )
                        ),
                        shape = CircleShape,
                    )
                } else Modifier
            )
            .liquidPressFeedback(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (isGlass) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.34f),
                                Color.White.copy(alpha = 0.04f),
                                Color.Transparent,
                            ),
                            start = Offset.Zero,
                            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                        ),
                        CircleShape,
                    ),
            )
        }
        if (loading) {
            CircularProgressIndicator(
                color = colors.playColor,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(size * 0.42f),
            )
        } else {
            ContextualIconSwap(
                icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = colors.playColor,
                modifier = Modifier.size(size * 0.54f),
            )
        }
    }
}

/**
 * 4-state circular offline download button with arc progress ring mirroring `ui_kit.rs::download_ring`.
 */
@Composable
fun DownloadProgressRing(
    isDownloading: Boolean,
    isDownloaded: Boolean,
    hasPendingSync: Boolean,
    progressFraction: Float,
    totalKnown: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    doneCount: Int = 0,
    totalCount: Int = 0,
    isPaused: Boolean = false,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val context = LocalContext.current
    val powerSaver = remember(context) {
        context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
    }
    val smoothProgress by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 220),
        label = "dlSweep",
    )
    // Counts UPWARD 0% → 100% matching user expectation!
    val completedPct = computeDownloadCompletedPercent(
        done = doneCount,
        total = totalCount,
        fraction = progressFraction,
    )
    val spinDeg = if (isDownloading && !isPaused && !totalKnown && !powerSaver) {
        val tr = rememberInfiniteTransition(label = "dlRingSpin")
        val deg by tr.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
            label = "dlDeg",
        )
        deg
    } else {
        -90f
    }

    val showRing = isDownloading || isPaused
    Box(
        modifier = modifier.size(size + if (showRing && totalKnown) 6.dp else 0.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    when {
                        isDownloading -> Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.30f), colors.accent.copy(alpha = 0.14f)))
                        isPaused -> Brush.verticalGradient(listOf(colors.warning.copy(alpha = 0.30f), colors.warning.copy(alpha = 0.14f)))
                        isDownloaded && !hasPendingSync -> Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.28f), colors.accent.copy(alpha = 0.16f)))
                        isDownloaded && hasPendingSync -> Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.32f), colors.accent.copy(alpha = 0.16f)))
                        isGlass -> Brush.verticalGradient(listOf(colors.tone(0.18f), colors.tone(0.06f)))
                        else -> Brush.verticalGradient(listOf(colors.tone(0.08f), colors.tone(0.08f)))
                    }
                )
                .border(
                    width = when {
                        showRing -> 0.dp
                        hasPendingSync -> 1.4.dp
                        isDownloaded -> 0.85.dp
                        else -> 0.95.dp
                    },
                    brush = when {
                        hasPendingSync -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.50f), colors.accent))
                        isDownloaded -> Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.62f), colors.accent.copy(alpha = 0.38f)))
                        isGlass && colors.isDynamicAccentActive -> Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.42f), lerp(colors.tone(0.10f), colors.accent.copy(alpha = 0.48f), 0.55f))
                        )
                        isGlass -> Brush.linearGradient(listOf(Color.White.copy(alpha = 0.36f), colors.tone(0.10f)))
                        else -> Brush.verticalGradient(listOf(colors.tone(0.18f), colors.tone(0.18f)))
                    },
                    shape = CircleShape,
                )
                .liquidPressFeedback(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (showRing) {
                Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
                    val strokeW = 3.4.dp.toPx()
                    val inset = strokeW * 0.5f
                    val arcSize = Size(this.size.width - strokeW, this.size.height - strokeW)
                    drawArc(
                        color = colors.tone(0.26f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                    )
                    val sweep = if (totalKnown) (smoothProgress.coerceIn(0.03f, 1f) * 356f) else 92f
                    drawArc(
                        color = if (isPaused) colors.warning else colors.accent,
                        startAngle = if (totalKnown) -90f else spinDeg,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                    )
                }
            }

            val icon = when {
                isDownloading -> Icons.Rounded.Pause
                isPaused -> Icons.Rounded.PlayArrow
                isDownloaded && !hasPendingSync -> Icons.Rounded.DownloadDone
                isDownloaded && hasPendingSync -> Icons.Rounded.Sync
                else -> Icons.Rounded.DownloadForOffline
            }
            val iconTint = when {
                isDownloading -> colors.accent
                isPaused -> colors.warning
                isDownloaded && !hasPendingSync -> colors.accent
                isDownloaded && hasPendingSync -> colors.accent
                colors.isDynamicAccentActive -> lerp(colors.text, colors.accent, 0.45f)
                else -> colors.text
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(if (showRing) 19.dp else 22.dp),
            )
        }

        if (showRing && totalKnown) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .clip(CircleShape)
                    .background(if (isPaused) colors.warning else colors.accent)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "$completedPct%",
                    color = colors.ink,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * 5-bar animated now-playing equalizer indicator mirroring `crates/mystify/src/ui_kit.rs::bars`.
 */
@Composable
fun NowPlayingBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    color: Color? = null,
) {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val powerSaver = remember(context) {
        context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
    }
    val animate = isPlaying && !powerSaver && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    val time = if (animate) {
        val tr = rememberInfiniteTransition(label = "npBars")
        val phase by tr.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(1250, easing = LinearEasing), RepeatMode.Restart),
            label = "npBarsPhase",
        )
        phase
    } else {
        0f
    }
    val barColor = color ?: colors.accent
    val restHeights = remember { floatArrayOf(0.35f, 0.73f, 1.0f, 0.62f, 0.34f) }

    Canvas(modifier = modifier.size(size)) {
        val barW = this.size.width * 0.12f
        val cy = this.size.height * 0.5f
        val cx = this.size.width * 0.5f
        val step = this.size.width * 0.20f
        for (i in 0 until 5) {
            val rest = restHeights[i]
            val k = if (animate) {
                rest * (0.62f + 0.38f * sin(time * 2f + i * 1.7f))
            } else {
                rest * 0.78f
            }
            val h = (this.size.height * k).coerceAtLeast(barW)
            val x = cx + (i - 2) * step - barW * 0.5f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, cy - h * 0.5f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f),
            )
        }
    }
}
