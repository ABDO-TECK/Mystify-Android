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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    val density = LocalDensity.current
    val backdrop = LocalLiquidBackdrop.current
    val useRealBackdrop = isGlass && backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    // Draggable liquid BLOB state mirroring `vendor/rust-glass/src/widgets/tab_bar.rs`.
    var held by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(-1f) }
    var glowPos by remember { mutableStateOf(Offset.Zero) }

    val swell by animateFloatAsState(
        targetValue = if (held && isGlass) 1f else 0f,
        animationSpec = MystifySprings.press(),
        label = "navBarSwell",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (held && isGlass) 0.52f else 0f,
        animationSpec = MystifySprings.smooth(),
        label = "navBarGlow",
    )

    val outerModifier = modifier
        .fillMaxWidth()
        .height(64.dp)
        .graphicsLayer {
            scaleX = 1f + 0.032f * swell
            scaleY = 1f + 0.024f * swell
        }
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
                        refractionStrength = 0.45f,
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

    BoxWithConstraints(modifier = outerModifier) {
        if (useRealBackdrop) {
            RealLiquidGlassBackdropLayer(
                modifier = Modifier.matchParentSize(),
                cornerRadiusPx = with(density) { 30.dp.toPx() },
                tintColor = colors.popup.copy(alpha = 0.34f),
                opacity = 0.86f,
                preset = GlassMaterialPreset.REGULAR,
                isCapsule = true,
                isLight = colors.isLight,
                glow = glowAlpha,
                glowPos = glowPos,
            )
        }

        val count = MainTab.entries.size
        val padPx = with(density) { 6.dp.toPx() }
        val innerWidth = (maxWidth - 12.dp).coerceAtLeast(1.dp)
        val slotWidth = innerWidth / count
        val targetIndex = MainTab.entries.indexOf(activeTab).coerceAtLeast(0)
        val rawTargetFraction = if (dragFraction >= 0f) dragFraction else targetIndex.toFloat()
        val animSlot by animateFloatAsState(
            targetValue = rawTargetFraction,
            animationSpec = MystifySprings.smooth(),
            label = "navBlobSlot",
        )
        val pillOffsetX = slotWidth * animSlot.coerceIn(0f, (count - 1).toFloat())

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .pointerInput(count) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        held = true
                        val usable = (size.width - padPx * 2f).coerceAtLeast(1f)
                        fun xToSlot(x: Float): Float =
                            (((x - padPx) / usable) * count - 0.5f).coerceIn(0f, (count - 1).toFloat())
                        glowPos = down.position
                        var moved = false
                        val startX = down.position.x
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            glowPos = change.position
                            if (!change.pressed) {
                                val finalSlot = xToSlot(change.position.x).roundToInt().coerceIn(0, count - 1)
                                onSelectTab(MainTab.entries[finalSlot])
                                break
                            }
                            if (kotlin.math.abs(change.position.x - startX) > 10f || moved) {
                                moved = true
                                dragFraction = xToSlot(change.position.x)
                                change.consume()
                            }
                        }
                        dragFraction = -1f
                        held = false
                    }
                }
                .padding(horizontal = 6.dp, vertical = 5.dp),
        ) {
            // Animated Liquid Blob Selection Indicator (real optical BLOB refraction when available)
            Box(
                modifier = Modifier
                    .offset(x = pillOffsetX)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val lift = swell
                        scaleX = 1f + 0.08f * lift
                        scaleY = 1f + 0.14f * lift
                    }
                    .padding(horizontal = 2.dp)
                    .clip(pillShape)
                    .then(
                        if (useRealBackdrop) {
                            Modifier
                        } else if (isGlass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Modifier.agslLiquidGlassSurface(
                                cornerRadiusPx = with(density) { 24.dp.toPx() },
                                panelColor = colors.accent.copy(alpha = 0.22f + 0.08f * swell),
                                accentColor = colors.accent,
                                rimColor = Color.White,
                                opacity = 0.28f + 0.14f * swell,
                                refractionStrength = 0.72f,
                                rimIntensity = GlassMaterialPreset.BLOB.rim,
                                preset = GlassMaterialPreset.BLOB,
                                isCapsule = true,
                                isLight = colors.isLight,
                                pressGlow = glowAlpha * 0.6f,
                            )
                        } else {
                            Modifier.background(
                                colors.accent.copy(alpha = if (isGlass) 0.22f else 0.14f),
                                pillShape,
                            )
                        }
                    )
                    .border(
                        width = if (isGlass) 0.85.dp else 0.dp,
                        color = if (isGlass) colors.tone(0.28f + 0.16f * swell) else Color.Transparent,
                        shape = pillShape,
                    ),
            ) {
                if (useRealBackdrop) {
                    RealLiquidGlassBackdropLayer(
                        modifier = Modifier.matchParentSize(),
                        cornerRadiusPx = with(density) { 24.dp.toPx() },
                        tintColor = colors.accent.copy(alpha = 0.20f + 0.10f * swell),
                        opacity = 0.90f,
                        preset = GlassMaterialPreset.BLOB,
                        isCapsule = true,
                        isLight = colors.isLight,
                        glow = glowAlpha * 0.65f,
                        glowPos = Offset(glowPos.x - with(density) { pillOffsetX.toPx() }, glowPos.y),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val visualIndex = animSlot.roundToInt().coerceIn(0, count - 1)
                MainTab.entries.forEachIndexed { idx, tab ->
                    val selected = idx == visualIndex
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
