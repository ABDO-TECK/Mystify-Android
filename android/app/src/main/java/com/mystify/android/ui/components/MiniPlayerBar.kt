package com.mystify.android.ui.components

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.mystify.android.ui.theme.withArabicScriptFallback
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.mystify.android.R
import com.mystify.android.core.CoverShapeStyle
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.ui.theme.LocalGlassOpacityScale
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifySkin

/**
 * Floating Mini-Player bar reproducing Mystify's Liquid Glass `REGULAR` squircle bar
 * with subtle cover-color ambient bleed and spring press feedback.
 */
@Composable
fun MiniPlayerBar(
    snapshot: PlayerSnapshot,
    onOpenStage: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    coverShapeStyle: CoverShapeStyle = CoverShapeStyle.ROUNDED,
    onPrevious: () -> Unit = {},
    onSwipeUpStart: () -> Unit = {},
    onSwipeUpDelta: (Float) -> Unit = {},
    onSwipeUpEnd: (Float) -> Unit = {},
) {
    val track = snapshot.nowPlaying ?: return
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val glassOpacityScale = LocalGlassOpacityScale.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val shape = remember(isGlass) {
        if (isGlass) SquircleShape(24.dp) else RoundedCornerShape(10.dp)
    }
    val density = LocalDensity.current
    val context = LocalContext.current
    val barInteraction = remember { MutableInteractionSource() }

    val coverTint = remember(track.color, colors.accent) {
        val raw = track.color
        if (raw != null) Color(0xFF000000.toInt() or (raw and 0xFFFFFF)) else colors.accent
    }

    val backdrop = LocalLiquidBackdrop.current
    val quality = LocalGlassQuality.current
    val useRealBackdrop = isGlass && backdrop != null && shouldUseHardwareGlassShader(Build.VERSION.SDK_INT, quality)
    val scaledTintAlpha = computeScaledGlassTintAlpha(0.42f, glassOpacityScale, minAlpha = 0.12f, maxAlpha = 0.84f)
    val scaledShaderOpacity = computeScaledGlassShaderOpacity(0.86f, glassOpacityScale)
    val frostBaseColor = computeGlassFrostTintColor(colors.panel, colors.raised, colors.isLight, glassOpacityScale)
    val miniCoords = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val swipeUpModifier = Modifier
        .onGloballyPositioned { miniCoords.value = it }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                fun toWindow(pos: androidx.compose.ui.geometry.Offset): androidx.compose.ui.geometry.Offset =
                    miniCoords.value?.takeIf { it.isAttached }?.localToWindow(pos) ?: pos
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
                        // Check release BEFORE adding position so stationary ACTION_UP never zeroes flick velocity.
                        if (!change.pressed) break
                        val curWin = toWindow(change.position)
                        tracker.addPosition(change.uptimeMillis, curWin)
                        val dx = curWin.x - downWin.x
                        val totalDy = curWin.y - downWin.y
                        if (!dragging) {
                            if (totalDy < -10f && kotlin.math.abs(totalDy) > kotlin.math.abs(dx) * 0.9f) {
                                dragging = true
                                lastStepDy = totalDy
                                lastStepDtMs = (change.uptimeMillis - down.uptimeMillis).coerceAtLeast(8L)
                                lastMoveTimeMs = change.uptimeMillis
                                lastWinY = curWin.y
                                onSwipeUpStart()
                                onSwipeUpDelta(totalDy)
                                change.consume()
                            } else if (kotlin.math.abs(dx) > 36f || totalDy > 24f) {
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
                                onSwipeUpDelta(stepDy)
                            }
                            change.consume()
                        }
                    }
                } finally {
                    if (dragging) {
                        val trackerVelY = runCatching { tracker.calculateVelocity().y }.getOrDefault(0f)
                        val totalDtMs = (lastMoveTimeMs - down.uptimeMillis).coerceAtLeast(16L)
                        val totalDy = lastWinY - downWin.y
                        val velY = com.mystify.android.ui.screens.computeEffectiveSwipeVelocityY(
                            trackerVelYPxPerSec = trackerVelY,
                            lastStepDyPx = lastStepDy,
                            lastStepDtMs = lastStepDtMs,
                            totalDyPx = totalDy,
                            totalDtMs = totalDtMs,
                        )
                        onSwipeUpEnd(velY)
                    }
                }
            }
        }

    val containerModifier = if (isGlass) {
        val base = modifier
            .fillMaxWidth()
            .then(swipeUpModifier)
            .liquidPressFeedback(interactionSource = barInteraction)
            .clip(shape)

        val painted = if (useRealBackdrop) {
            base
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            base.agslLiquidGlassSurface(
                cornerRadiusPx = with(density) { 24.dp.toPx() },
                panelColor = coverTint.copy(alpha = 0.16f).let {
                    androidx.compose.ui.graphics.lerp(frostBaseColor, it, 0.24f)
                },
                accentColor = coverTint,
                rimColor = colors.tone(0.95f),
                opacity = scaledTintAlpha,
                refractionStrength = 0.42f,
                rimIntensity = GlassMaterialPreset.REGULAR.rim,
                preset = GlassMaterialPreset.REGULAR,
                isLight = colors.isLight,
            )
        } else {
            base.background(
                Brush.horizontalGradient(
                    listOf(
                        coverTint.copy(alpha = (scaledTintAlpha * 0.42f).coerceIn(0.06f, 0.45f)),
                        frostBaseColor.copy(alpha = (scaledTintAlpha + 0.08f).coerceIn(0.14f, 0.92f)),
                        colors.bgBottom.copy(alpha = (scaledTintAlpha + 0.10f).coerceIn(0.18f, 0.94f)),
                    )
                ),
                shape,
            )
        }
        painted
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(listOf(colors.tone(0.32f), colors.tone(0.10f), coverTint.copy(alpha = 0.22f))),
                shape = shape,
            )
            .clickable(interactionSource = barInteraction, indication = null, onClick = onOpenStage)
    } else {
        modifier
            .fillMaxWidth()
            .then(swipeUpModifier)
            .clip(shape)
            .background(colors.raised, shape)
            .border(1.dp, colors.tone(0.10f), shape)
            .clickable(onClick = onOpenStage)
    }

    Box(modifier = containerModifier) {
        if (useRealBackdrop) {
            RealLiquidGlassBackdropLayer(
                modifier = Modifier.matchParentSize(),
                cornerRadiusPx = with(density) { 24.dp.toPx() },
                tintColor = androidx.compose.ui.graphics.lerp(frostBaseColor, coverTint, 0.20f).copy(alpha = scaledTintAlpha),
                opacity = scaledShaderOpacity,
                preset = GlassMaterialPreset.REGULAR,
                isCapsule = false,
                isLight = colors.isLight,
            )
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            val fullBleedCover = isGlass && coverShapeStyle == CoverShapeStyle.ROUNDED
            val allowCrossfade = quality == GlassQuality.HIGH
            val miniArtRequest = remember(track.artUrl, context, allowCrossfade) {
                track.artUrl?.takeIf { it.isNotEmpty() }?.let { url ->
                    ImageRequest.Builder(context)
                        .data(url)
                        .size(160, 160)
                        .precision(Precision.INEXACT)
                        .allowRgb565(true)
                        .crossfade(if (allowCrossfade) 100 else 0)
                        .build()
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (fullBleedCover) {
                    val leftEdgeShape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 4.dp, bottomEnd = 4.dp)
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .fillMaxHeight()
                            .clip(leftEdgeShape)
                            .background(colors.raised),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (miniArtRequest != null) {
                            AsyncImage(
                                model = miniArtRequest,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxHeight().width(64.dp),
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.mystify_logo),
                                contentDescription = null,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                } else {
                    val coverShape = when {
                        coverShapeStyle == CoverShapeStyle.CIRCLE || coverShapeStyle == CoverShapeStyle.VINYL -> CircleShape
                        coverShapeStyle == CoverShapeStyle.SQUARE -> RoundedCornerShape(0.dp)
                        isGlass -> SquircleShape(10.dp)
                        else -> RoundedCornerShape(6.dp)
                    }
                    Box(
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .size(44.dp)
                            .clip(coverShape)
                            .background(colors.raised)
                            .mystifyCoverOutline(colors, coverShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (miniArtRequest != null) {
                            AsyncImage(
                                model = miniArtRequest,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(44.dp),
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.mystify_logo),
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyLarge.withArabicScriptFallback(track.title, isTitle = true),
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (snapshot.remoteActive && snapshot.remoteDeviceName.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speaker,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = stringResource(R.string.playing_on_device, snapshot.remoteDeviceName),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        val sub = track.artists.ifEmpty { track.album }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodyMedium.withArabicScriptFallback(sub),
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        MystifyIconButton(
                            icon = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.action_previous),
                            onClick = onPrevious,
                            size = 32.dp,
                            iconSize = 18.dp,
                        )

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(colors.playBg, if (isGlass) colors.playBg.copy(alpha = 0.88f) else colors.playBg)
                                    ),
                                    CircleShape,
                                )
                                .then(
                                    if (isGlass) {
                                        Modifier.border(
                                            1.dp,
                                            Brush.linearGradient(
                                                listOf(Color.White.copy(alpha = 0.70f), colors.accent.copy(alpha = 0.35f))
                                            ),
                                            CircleShape,
                                        )
                                    } else Modifier
                                )
                                .liquidPressFeedback(onClick = onTogglePlay),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isGlass) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color.White.copy(alpha = 0.32f), Color.Transparent)
                                            ),
                                            CircleShape,
                                        ),
                                )
                            }
                            if (snapshot.audioLoading) {
                                CircularProgressIndicator(
                                    color = colors.playColor,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                ContextualIconSwap(
                                    icon = if (snapshot.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(if (snapshot.playing) R.string.action_pause else R.string.action_play),
                                    tint = colors.playColor,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        MystifyIconButton(
                            icon = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.action_next),
                            onClick = onNext,
                            size = 32.dp,
                            iconSize = 18.dp,
                        )
                    }
                }
            }

            // Thin playback progress track along the bottom edge (always LTR).
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(colors.tone(0.10f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(snapshot.progressFraction)
                            .height(2.5.dp)
                            .background(
                                Brush.horizontalGradient(listOf(colors.accent.copy(alpha = 0.78f), colors.accent))
                            ),
                    )
                }
            }
        }
    }
}
