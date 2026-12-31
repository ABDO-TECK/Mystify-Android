package com.mystify.android.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import com.mystify.android.R
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.MystifySprings

enum class MainTab(val icon: ImageVector, val labelRes: Int) {
    HOME(Icons.Rounded.Home, R.string.nav_home),
    SEARCH(Icons.Rounded.Search, R.string.nav_search),
    LIBRARY(Icons.Rounded.LibraryMusic, R.string.nav_library),
    ACCOUNT(Icons.Rounded.Person, R.string.nav_account),
}

/**
 * iOS 26-inspired split navigation bar layout:
 * Primary tabs merged inside one unified Liquid Glass pill; Search separated as a circle.
 */
val PRIMARY_BOTTOM_TABS: List<MainTab> = listOf(MainTab.HOME, MainTab.LIBRARY, MainTab.ACCOUNT)

fun resolvePrimaryBarSlot(activeTab: MainTab): Int = PRIMARY_BOTTOM_TABS.indexOf(activeTab)

sealed class AppRoute {
    data class Album(val uri: String, val titleHint: String = "") : AppRoute()
    data class Playlist(val uri: String, val titleHint: String = "") : AppRoute()
    data class Artist(val uri: String, val titleHint: String = "") : AppRoute()
    data class Show(val uri: String, val titleHint: String = "") : AppRoute()
    data object Downloads : AppRoute()
    data object LocalFiles : AppRoute()
    data class QuickDiscover(val seedUri: String = "") : AppRoute()
    data object AiDj : AppRoute()
    data object Friends : AppRoute()
    data object WhatsNew : AppRoute()
    data object ListeningStats : AppRoute()
    data class CastConnect(val initialJamLink: String = "") : AppRoute()
    data object ThemeStudio : AppRoute()
    data object Plugins : AppRoute()
    data object Settings : AppRoute()
}

data class PendingUndo(
    val id: Long,
    val message: String,
    val secondsLeft: Int,
    val onUndo: () -> Unit,
)

/**
 * Floating Liquid Glass tab bar with an animated sliding `BLOB` selection pill
 * matching `vendor/rust-glass/src/widgets/tab_bar.rs`.
 */
/**
 * Exact layout-space geometry for the held Liquid Glass bottom-bar droplet so coordinates stay
 * sub-pixel aligned with `barSurfaceBackdrop` (no `graphicsLayer` scale desync).
 */
data class DropletGeometry(
    val leftPx: Float,
    val topPx: Float,
    val widthPx: Float,
    val heightPx: Float,
)

/**
 * Maps a physical touch X coordinate (always left-to-right in Compose `pointerInput`)
 * to the logical tab index, mirroring cleanly when [isRtl] is true (Arabic).
 */
fun resolveTabSlotFromX(
    xPx: Float,
    totalWidthPx: Float,
    padPx: Float,
    slotCount: Int,
    isRtl: Boolean,
): Float {
    val safeCount = slotCount.coerceAtLeast(1)
    if (safeCount == 1) return 0f
    val safeX = if (xPx.isFinite()) xPx else 0f
    val safeW = if (totalWidthPx.isFinite()) totalWidthPx.coerceAtLeast(1f) else 1f
    val safePad = if (padPx.isFinite()) padPx.coerceIn(0f, safeW * 0.45f) else 0f
    val usable = (safeW - safePad * 2f).coerceAtLeast(1f)
    val visual = (((safeX - safePad) / usable) * safeCount - 0.5f)
        .coerceIn(0f, (safeCount - 1).toFloat())
    return if (isRtl) (safeCount - 1).toFloat() - visual else visual
}

fun computeDropletGeometry(
    slotWidthPx: Float,
    barHeightPx: Float,
    slotFraction: Float,
    slotCount: Int,
    swell: Float,
    dragVelocityRatio: Float,
    padPx: Float,
    isRtl: Boolean = false,
): DropletGeometry {
    val safeCount = slotCount.coerceAtLeast(1)
    val safeSlotW = if (slotWidthPx.isFinite()) slotWidthPx.coerceAtLeast(1f) else 1f
    val safeBarH = if (barHeightPx.isFinite()) barHeightPx.coerceAtLeast(1f) else 1f
    val safePad = if (padPx.isFinite()) padPx.coerceAtLeast(0f) else 0f
    val safeSwell = if (swell.isFinite()) swell.coerceIn(0f, 1f) else 0f
    val safeVel = if (dragVelocityRatio.isFinite()) dragVelocityRatio.coerceIn(0f, 1f) else 0f
    val safeSlot = if (slotFraction.isFinite()) slotFraction.coerceIn(0f, (safeCount - 1).toFloat()) else 0f
    val visualSlot = if (isRtl) (safeCount - 1).toFloat() - safeSlot else safeSlot

    val totalW = safePad * 2f + safeSlotW * safeCount
    val edgePad = safePad * 0.4f
    val maxAvailW = (totalW - edgePad * 2f).coerceAtLeast(1f)

    val extraW = (safeSlotW * (0.14f * safeSwell + 0.16f * safeVel)).coerceAtMost(safeSlotW * 0.34f)
    val width = (safeSlotW + extraW).coerceAtMost(maxAvailW)
    val centerX = safePad + safeSlotW * (visualSlot + 0.5f)
    val left = (centerX - width * 0.5f).coerceIn(edgePad, (totalW - edgePad - width).coerceAtLeast(edgePad))

    val basePadY = (safeBarH * 0.085f).coerceAtLeast(2f)
    val padY = (basePadY * (1f - 0.65f * safeSwell)).coerceAtLeast(1f)
    val height = (safeBarH - padY * 2f).coerceAtLeast(1f)

    return DropletGeometry(
        leftPx = left,
        topPx = padY,
        widthPx = width,
        heightPx = height,
    )
}

/**
 * Velocity-aware target slot resolver for bottom-bar droplet flings.
 * Mirrors horizontal velocity in Arabic RTL so right-to-left flicks advance naturally.
 */
fun resolveFlingTargetSlot(
    currentSlotFraction: Float,
    velocityXPxPerSec: Float,
    slotCount: Int,
    isRtl: Boolean = false,
): Int {
    val safeCount = slotCount.coerceAtLeast(1)
    val safeSlot = if (currentSlotFraction.isFinite()) {
        currentSlotFraction.coerceIn(0f, (safeCount - 1).toFloat())
    } else {
        0f
    }
    val safeVel = if (velocityXPxPerSec.isFinite()) velocityXPxPerSec else 0f
    val logicalVel = if (isRtl) -safeVel else safeVel
    val projected = when {
        logicalVel > 550f -> kotlin.math.ceil(safeSlot + 0.15f)
        logicalVel < -550f -> kotlin.math.floor(safeSlot - 0.15f)
        else -> kotlin.math.round(safeSlot)
    }
    return projected.toInt().coerceIn(0, safeCount - 1)
}

@Composable
fun MystifyBottomBar(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val barShape = remember(isGlass) {
        if (isGlass) SquircleShape(30.dp, isCapsule = true) else RoundedCornerShape(12.dp)
    }
    val pillShape = remember(isGlass) {
        if (isGlass) SquircleShape(24.dp, isCapsule = true) else RoundedCornerShape(10.dp)
    }
    val dropletShape = remember(isGlass) {
        SquircleShape(28.dp, isCapsule = true)
    }
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()
    val backdrop = LocalLiquidBackdrop.current
    val barSurfaceBackdrop = rememberLiquidBackdropState()
    val quality = LocalGlassQuality.current
    val useRealBackdrop = isGlass && backdrop != null && shouldUseHardwareGlassShader(Build.VERSION.SDK_INT, quality)

    // Draggable liquid BLOB state mirroring `vendor/rust-glass/src/widgets/tab_bar.rs`.
    var held by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(-1f) }
    var dragVelocityRatio by remember { mutableFloatStateOf(0f) }
    var glowPos by remember { mutableStateOf(Offset.Zero) }
    var searchPressed by remember { mutableStateOf(false) }
    var lastPrimarySlot by remember { mutableStateOf(0) }
    val currentPrimarySlot = resolvePrimaryBarSlot(activeTab)
    val isSearchActive = activeTab == MainTab.SEARCH
    if (currentPrimarySlot >= 0) {
        lastPrimarySlot = currentPrimarySlot
    }

    val swell by animateFloatAsState(
        targetValue = if (held && isGlass) 1f else 0f,
        animationSpec = MystifySprings.press(),
        label = "navBarSwell",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (held && isGlass) 0.42f else 0f,
        animationSpec = MystifySprings.smooth(),
        label = "navBarGlow",
    )
    val smoothVelocity by animateFloatAsState(
        targetValue = if (held && isGlass) dragVelocityRatio else 0f,
        animationSpec = MystifySprings.snap(),
        label = "navBarStretch",
    )
    val activePillVisibility by animateFloatAsState(
        targetValue = if (currentPrimarySlot >= 0 || held) 1f else 0f,
        animationSpec = MystifySprings.smooth(),
        label = "navActivePillVis",
    )
    val searchScale by animateFloatAsState(
        targetValue = if (searchPressed) 0.92f else 1f,
        animationSpec = MystifySprings.press(),
        label = "navSearchScale",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val pillOuterModifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(barShape)
            .then(
                if (isGlass) {
                    val painted = if (useRealBackdrop) {
                        Modifier
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Modifier.agslLiquidGlassSurface(
                            cornerRadiusPx = with(density) { 30.dp.toPx() },
                            panelColor = colors.popup.copy(alpha = 0.72f),
                            accentColor = colors.accent,
                            rimColor = colors.tone(0.95f),
                            opacity = 0.74f,
                            refractionStrength = 0.40f,
                            rimIntensity = GlassMaterialPreset.REGULAR.rim,
                            preset = GlassMaterialPreset.REGULAR,
                            isCapsule = true,
                            isLight = colors.isLight,
                        )
                    } else {
                        Modifier.background(
                            Brush.verticalGradient(
                                listOf(
                                    colors.popup.copy(alpha = 0.88f),
                                    colors.bgBottom.copy(alpha = 0.94f),
                                )
                            ),
                            barShape,
                        )
                    }
                    painted.border(
                        width = 0.9.dp,
                        brush = Brush.verticalGradient(listOf(colors.tone(0.32f), colors.tone(0.10f), colors.accent.copy(alpha = 0.16f))),
                        shape = barShape,
                    )
                } else {
                    Modifier
                        .background(colors.panel, barShape)
                        .border(1.dp, colors.tone(0.08f), barShape)
                }
            )

        BoxWithConstraints(modifier = pillOuterModifier) {
            val tabs = PRIMARY_BOTTOM_TABS
            val count = tabs.size
            val padPx = with(density) { 6.dp.toPx() }
            val innerWidth = (maxWidth - 12.dp).coerceAtLeast(1.dp)
            val slotWidth = innerWidth / count
            val slotWidthPx = with(density) { slotWidth.toPx() }
            val barHeightPx = with(density) { maxHeight.toPx() }
            val targetIndex = if (currentPrimarySlot >= 0) currentPrimarySlot else lastPrimarySlot
            val rawTargetFraction = if (dragFraction >= 0f) dragFraction else targetIndex.toFloat()
            val animSlot by animateFloatAsState(
                targetValue = rawTargetFraction,
                animationSpec = MystifySprings.smooth(),
                label = "navBlobSlot",
            )
            val clampedSlot = animSlot.coerceIn(0f, (count - 1).toFloat())
            val pillOffsetX = slotWidth * clampedSlot

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(count, isRtl) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val tracker = VelocityTracker()
                            tracker.addPosition(down.uptimeMillis, down.position)
                            held = true
                            dragVelocityRatio = 0f
                            fun xToSlot(x: Float): Float =
                                resolveTabSlotFromX(
                                    xPx = x,
                                    totalWidthPx = size.width.toFloat(),
                                    padPx = padPx,
                                    slotCount = count,
                                    isRtl = isRtl,
                                )
                            glowPos = down.position
                            var lastX = down.position.x
                            var moved = false
                            val startX = down.position.x
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                tracker.addPosition(change.uptimeMillis, change.position)
                                glowPos = change.position
                                if (!change.pressed) {
                                    val velX = runCatching { tracker.calculateVelocity().x }.getOrDefault(0f)
                                    val finalSlot = resolveFlingTargetSlot(
                                        currentSlotFraction = xToSlot(change.position.x),
                                        velocityXPxPerSec = velX,
                                        slotCount = count,
                                        isRtl = isRtl,
                                    )
                                    val targetTab = tabs[finalSlot]
                                    lastPrimarySlot = finalSlot
                                    if (targetTab != activeTab) {
                                        // Let the droplet finish its initial glide before target page composes.
                                        scope.launch {
                                            delay(36L)
                                            onSelectTab(targetTab)
                                        }
                                    } else {
                                        onSelectTab(targetTab)
                                    }
                                    break
                                }
                                val stepDx = abs(change.position.x - lastX)
                                lastX = change.position.x
                                dragVelocityRatio = (stepDx / 28f).coerceIn(0f, 1f)
                                if (abs(change.position.x - startX) > 10f || moved) {
                                    moved = true
                                    dragFraction = xToSlot(change.position.x).coerceIn(0f, (count - 1).toFloat())
                                    change.consume()
                                }
                            }
                            dragVelocityRatio = 0f
                            dragFraction = -1f
                            held = false
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (useRealBackdrop) Modifier.liquidBackdropSource(barSurfaceBackdrop) else Modifier),
                ) {
                    if (useRealBackdrop) {
                        RealLiquidGlassBackdropLayer(
                            modifier = Modifier.matchParentSize(),
                            cornerRadiusPx = with(density) { 30.dp.toPx() },
                            tintColor = colors.popup.copy(alpha = 0.34f),
                            opacity = 0.86f,
                            preset = GlassMaterialPreset.REGULAR,
                            isCapsule = true,
                            isLight = colors.isLight,
                            glow = 0f,
                            glowPos = null,
                        )
                    }
                    if (isGlass && glowAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .drawBehind {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                Color.White.copy(alpha = glowAlpha * 0.24f),
                                                Color.Transparent,
                                            ),
                                            center = glowPos,
                                            radius = size.height * 1.15f,
                                        ),
                                        center = glowPos,
                                        radius = size.height * 1.15f,
                                    )
                                },
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .offset(x = pillOffsetX)
                                .width(slotWidth)
                                .fillMaxHeight()
                                .padding(horizontal = 2.dp)
                                .graphicsLayer {
                                    alpha = activePillVisibility * (if (isGlass) (1f - swell).coerceIn(0f, 1f) else 1f)
                                }
                                .clip(pillShape)
                                .background(
                                    colors.accent.copy(alpha = if (isGlass) 0.20f else 0.14f),
                                    pillShape,
                                )
                                .border(
                                    width = if (isGlass) 0.8.dp else 0.dp,
                                    color = if (isGlass) colors.tone(0.24f) else Color.Transparent,
                                    shape = pillShape,
                                ),
                        )

                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val visualIndex = clampedSlot.roundToInt().coerceIn(0, count - 1)
                            tabs.forEachIndexed { idx, tab ->
                                val selected = (currentPrimarySlot >= 0 || held) && idx == visualIndex
                                val tint = if (selected) colors.accent else colors.muted
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = stringResource(tab.labelRes),
                                        tint = tint,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tint,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                if (isGlass && swell > 0.01f) {
                    val geom = computeDropletGeometry(
                        slotWidthPx = slotWidthPx,
                        barHeightPx = barHeightPx,
                        slotFraction = clampedSlot,
                        slotCount = count,
                        swell = swell,
                        dragVelocityRatio = smoothVelocity,
                        padPx = padPx,
                        isRtl = isRtl,
                    )
                    // Keep fixed layout size so RealLiquidGlassBackdropLayer never rebuilds its
                    // RenderEffect shader during drag/fling; animate stretch purely via graphicsLayer.
                    val baseDropletW = slotWidth.coerceAtLeast(1.dp)
                    val baseDropletH = (this@BoxWithConstraints.maxHeight - 4.dp).coerceAtLeast(1.dp)
                    val baseDropletWPx = with(density) { baseDropletW.toPx() }.coerceAtLeast(1f)
                    val baseDropletHPx = with(density) { baseDropletH.toPx() }.coerceAtLeast(1f)
                    val sx = (geom.widthPx / baseDropletWPx).coerceIn(0.92f, 1.34f)
                    val sy = (geom.heightPx / baseDropletHPx).coerceIn(0.88f, 1.12f)
                    val centerLeftPx = geom.leftPx + geom.widthPx * 0.5f - baseDropletWPx * 0.5f
                    val topOffsetPx = (barHeightPx - baseDropletHPx) * 0.5f
                    Box(
                        modifier = Modifier
                            .align(AbsoluteAlignment.TopLeft)
                            .absoluteOffset { IntOffset(centerLeftPx.roundToInt(), topOffsetPx.roundToInt()) }
                            .width(baseDropletW)
                            .height(baseDropletH)
                            .graphicsLayer {
                                scaleX = sx
                                scaleY = sy
                                alpha = swell.coerceIn(0f, 1f)
                            }
                            .clip(dropletShape)
                            .then(
                                if (useRealBackdrop) {
                                    Modifier
                                } else {
                                    Modifier.background(colors.tone(0.14f), dropletShape)
                                }
                            )
                            .border(
                                width = 0.9.dp,
                                brush = Brush.verticalGradient(
                                    listOf(colors.tone(0.46f), colors.tone(0.14f), colors.accent.copy(alpha = 0.24f))
                                ),
                                shape = dropletShape,
                            ),
                    ) {
                        if (useRealBackdrop) {
                            RealLiquidGlassBackdropLayer(
                                modifier = Modifier.matchParentSize(),
                                cornerRadiusPx = with(density) { 28.dp.toPx() },
                                tintColor = colors.tone(0.06f),
                                opacity = 0.88f,
                                preset = GlassMaterialPreset.BLOB,
                                isCapsule = true,
                                isLight = colors.isLight,
                                glow = 0f,
                                glowPos = null,
                                explicitBackdrop = barSurfaceBackdrop,
                            )
                        }
                        if (glowAlpha > 0.01f) {
                            val localGlow = Offset(glowPos.x - centerLeftPx, glowPos.y - topOffsetPx)
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .drawBehind {
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    Color.White.copy(alpha = glowAlpha * 0.30f),
                                                    Color.Transparent,
                                                ),
                                                center = localGlow,
                                                radius = size.height * 0.95f,
                                            ),
                                            center = localGlow,
                                            radius = size.height * 0.95f,
                                        )
                                    },
                            )
                        }
                    }
                }
            }
        }

        // Separated standalone circular Liquid Glass Search button (iOS 26 style).
        val searchShape = CircleShape
        Box(
            modifier = Modifier
                .size(64.dp)
                .graphicsLayer {
                    scaleX = searchScale
                    scaleY = searchScale
                }
                .clip(searchShape)
                .then(
                    if (isGlass && useRealBackdrop) {
                        Modifier
                    } else if (isGlass) {
                        Modifier.background(
                            colors.popup.copy(alpha = if (isSearchActive) 0.92f else 0.84f),
                            searchShape,
                        )
                    } else {
                        Modifier.background(
                            if (isSearchActive) colors.accent.copy(alpha = 0.20f) else colors.panel,
                            searchShape,
                        )
                    }
                )
                .border(
                    width = if (isSearchActive) 1.35.dp else 0.9.dp,
                    brush = if (isSearchActive) {
                        Brush.verticalGradient(
                            listOf(colors.accent.copy(alpha = 0.90f), colors.accent.copy(alpha = 0.48f)),
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(colors.tone(0.36f), colors.tone(0.12f), colors.accent.copy(alpha = 0.16f)),
                        )
                    },
                    shape = searchShape,
                )
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        searchPressed = true
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                onSelectTab(MainTab.SEARCH)
                                break
                            }
                        }
                        searchPressed = false
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (isGlass && useRealBackdrop) {
                RealLiquidGlassBackdropLayer(
                    modifier = Modifier.matchParentSize(),
                    cornerRadiusPx = with(density) { 32.dp.toPx() },
                    tintColor = if (isSearchActive) {
                        colors.accent.copy(alpha = 0.24f)
                    } else {
                        colors.popup.copy(alpha = 0.34f)
                    },
                    opacity = 0.88f,
                    preset = GlassMaterialPreset.REGULAR,
                    isCapsule = true,
                    isLight = colors.isLight,
                )
            }
            if (isSearchActive && isGlass) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(colors.accent.copy(alpha = 0.16f)),
                )
            }
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.nav_search),
                tint = if (isSearchActive) colors.accent else colors.text,
                modifier = Modifier.size(25.dp),
            )
        }
    }
}

@Composable
fun UndoBanner(
    pending: PendingUndo?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMystifyColors.current
    AnimatedVisibility(
        visible = pending != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier,
    ) {
        if (pending != null) {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                padding = 12.dp,
                borderColor = colors.accent.copy(alpha = 0.45f),
                material = GlassMaterialPreset.REGULAR,
                useBackdrop = true,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = pending.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accent)
                            .clickable { pending.onUndo() }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = null,
                            tint = colors.ink,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.undo_countdown, pending.secondsLeft),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.ink,
                        )
                    }
                }
            }
        }
    }
}
