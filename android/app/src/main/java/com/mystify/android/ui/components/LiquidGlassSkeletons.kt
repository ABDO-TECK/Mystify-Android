package com.mystify.android.ui.components

import android.os.PowerManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mystify.android.ui.theme.LocalMystifyColors

/**
 * Shared immutable shimmer palette for all Liquid Glass loading skeletons.
 * Uses a single lightweight `InfiniteTransition` per skeleton screen and zero per-tile
 * `RenderEffect` shaders for locked 60/120fps scrolling and instant first-frame painting.
 */
@Immutable
data class GlassSkeletonPalette(
    val brush: Brush,
    val rimColor: Color,
    val surfaceColor: Color,
)

@Composable
fun rememberGlassSkeletonPalette(label: String = "glassSkeletonShimmer"): GlassSkeletonPalette {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
    }

    val phase = if (!reduceMotion) {
        val transition = rememberInfiniteTransition(label = label)
        val value by transition.animateFloat(
            initialValue = -0.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "${label}_offset",
        )
        value
    } else {
        0.5f
    }

    val base = colors.tone(0.06f)
    val peak = colors.tone(if (colors.isLight) 0.24f else 0.16f)
    val brush = Brush.linearGradient(
        colors = listOf(base, peak, base),
        start = Offset(phase * 420f - 160f, 0f),
        end = Offset(phase * 420f + 160f, 180f),
    )
    return GlassSkeletonPalette(
        brush = brush,
        rimColor = colors.tone(0.14f),
        surfaceColor = colors.tone(if (colors.isLight) 0.35f else 0.05f),
    )
}

@Composable
fun GlassSkeletonBar(
    widthFraction: Float,
    height: Dp,
    palette: GlassSkeletonPalette,
    modifier: Modifier = Modifier,
) {
    val barShape = remember(height) { SquircleShape(height / 2f) }
    Box(
        modifier = modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .clip(barShape)
            .background(palette.brush),
    )
}

@Composable
private fun GlassSkeletonMediaRow(
    palette: GlassSkeletonPalette,
    artSize: Dp = 52.dp,
    circularArt: Boolean = false,
    showTrailingPill: Boolean = true,
) {
    val rowShape = remember { SquircleShape(14.dp) }
    val artShape = remember(circularArt) { if (circularArt) CircleShape else SquircleShape(10.dp) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(palette.surfaceColor)
            .border(0.7.dp, palette.rimColor, rowShape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(artSize)
                .clip(artShape)
                .background(palette.brush)
                .border(0.6.dp, palette.rimColor, artShape),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            GlassSkeletonBar(widthFraction = 0.72f, height = 12.dp, palette = palette)
            GlassSkeletonBar(widthFraction = 0.46f, height = 9.dp, palette = palette)
        }
        if (showTrailingPill) {
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(12.dp)
                    .clip(CircleShape)
                    .background(palette.brush),
            )
        }
    }
}

/**
 * Tailored Liquid Glass skeleton matching `LibraryScreen` in both Grid and List modes.
 */
@Composable
fun LibraryGlassSkeleton(
    gridMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = rememberGlassSkeletonPalette("librarySkeleton")
    if (gridMode) {
        val cardShape = remember { SquircleShape(16.dp) }
        val artShape = remember { SquircleShape(12.dp) }
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            repeat(3) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    repeat(2) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(cardShape)
                                .background(palette.surfaceColor)
                                .border(0.75.dp, palette.rimColor, cardShape)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(artShape)
                                    .background(palette.brush)
                                    .border(0.6.dp, palette.rimColor, artShape),
                            )
                            GlassSkeletonBar(widthFraction = 0.78f, height = 11.dp, palette = palette)
                            GlassSkeletonBar(widthFraction = 0.50f, height = 9.dp, palette = palette)
                        }
                    }
                }
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(8) { idx ->
                GlassSkeletonMediaRow(
                    palette = palette,
                    artSize = 54.dp,
                    circularArt = idx % 4 == 2,
                    showTrailingPill = idx % 2 == 0,
                )
            }
        }
    }
}

/**
 * Tailored Liquid Glass skeleton matching `SearchScreen` results hierarchy:
 * Top Result hero card, grouped Songs glass container, and horizontal card shelf.
 */
@Composable
fun SearchGlassSkeleton(
    modifier: Modifier = Modifier,
) {
    val palette = rememberGlassSkeletonPalette("searchSkeleton")
    val cardShape = remember { SquircleShape(20.dp) }
    val artShape = remember { SquircleShape(12.dp) }
    val shelfCardShape = remember { SquircleShape(18.dp) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Top Result hero card
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassSkeletonBar(widthFraction = 0.34f, height = 16.dp, palette = palette, modifier = Modifier.padding(horizontal = 4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.surfaceColor)
                    .border(0.8.dp, palette.rimColor, cardShape)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(artShape)
                        .background(palette.brush)
                        .border(0.6.dp, palette.rimColor, artShape),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlassSkeletonBar(widthFraction = 0.30f, height = 10.dp, palette = palette)
                    GlassSkeletonBar(widthFraction = 0.78f, height = 14.dp, palette = palette)
                    GlassSkeletonBar(widthFraction = 0.54f, height = 10.dp, palette = palette)
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.brush),
                )
            }
        }

        // Grouped songs card
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassSkeletonBar(widthFraction = 0.24f, height = 16.dp, palette = palette, modifier = Modifier.padding(horizontal = 4.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.surfaceColor)
                    .border(0.75.dp, palette.rimColor, cardShape)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(4) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(SquircleShape(10.dp))
                                .background(palette.brush),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            GlassSkeletonBar(widthFraction = 0.70f, height = 12.dp, palette = palette)
                            GlassSkeletonBar(widthFraction = 0.44f, height = 9.dp, palette = palette)
                        }
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(palette.brush),
                        )
                    }
                }
            }
        }

        // Horizontal shelf preview
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassSkeletonBar(widthFraction = 0.30f, height = 16.dp, palette = palette, modifier = Modifier.padding(horizontal = 4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                repeat(3) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(shelfCardShape)
                            .background(palette.surfaceColor)
                            .border(0.7.dp, palette.rimColor, shelfCardShape)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(artShape)
                                .background(palette.brush),
                        )
                        GlassSkeletonBar(widthFraction = 0.80f, height = 10.dp, palette = palette)
                    }
                }
            }
        }
    }
}

/**
 * Tailored Liquid Glass skeleton for Playlist, Album, Artist, and Show detail pages.
 */
@Composable
fun DetailPageGlassSkeleton(
    modifier: Modifier = Modifier,
) {
    val palette = rememberGlassSkeletonPalette("detailSkeleton")
    val artShape = remember { SquircleShape(24.dp) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(196.dp)
                .clip(artShape)
                .background(palette.brush)
                .border(0.9.dp, palette.rimColor, artShape),
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassSkeletonBar(widthFraction = 0.62f, height = 20.dp, palette = palette)
            GlassSkeletonBar(widthFraction = 0.40f, height = 12.dp, palette = palette)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 4.dp),
        ) {
            Box(modifier = Modifier.size(44.dp).clip(CircleShape).background(palette.brush))
            Box(modifier = Modifier.size(44.dp).clip(CircleShape).background(palette.brush))
            Box(modifier = Modifier.size(56.dp).clip(CircleShape).background(palette.brush))
        }
        Spacer(modifier = Modifier.height(2.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(6) {
                GlassSkeletonMediaRow(palette = palette, artSize = 48.dp)
            }
        }
    }
}

/**
 * Reusable Liquid Glass list skeleton for Downloads, Local Files, and What's New screens.
 */
@Composable
fun MediaListGlassSkeleton(
    rows: Int = 6,
    showHeaderCard: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = rememberGlassSkeletonPalette("mediaListSkeleton")
    val cardShape = remember { SquircleShape(18.dp) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (showHeaderCard) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(palette.surfaceColor)
                    .border(0.8.dp, palette.rimColor, cardShape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassSkeletonBar(widthFraction = 0.48f, height = 15.dp, palette = palette)
                GlassSkeletonBar(widthFraction = 0.85f, height = 10.dp, palette = palette)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(palette.brush),
                )
            }
        }
        repeat(rows) {
            GlassSkeletonMediaRow(palette = palette, artSize = 52.dp)
        }
    }
}

/**
 * Tailored Liquid Glass skeleton matching the Quick Discover swipe deck.
 */
@Composable
fun DiscoverDeckGlassSkeleton(
    modifier: Modifier = Modifier,
) {
    val palette = rememberGlassSkeletonPalette("discoverSkeleton")
    val deckShape = remember { SquircleShape(26.dp) }
    val artShape = remember { SquircleShape(18.dp) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
                .clip(deckShape)
                .background(palette.surfaceColor)
                .border(0.9.dp, palette.rimColor, deckShape)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(artShape)
                    .background(palette.brush)
                    .border(0.7.dp, palette.rimColor, artShape),
            )
            GlassSkeletonBar(widthFraction = 0.72f, height = 18.dp, palette = palette)
            GlassSkeletonBar(widthFraction = 0.48f, height = 12.dp, palette = palette)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(56.dp).clip(CircleShape).background(palette.brush))
            Box(modifier = Modifier.size(66.dp).clip(CircleShape).background(palette.brush))
            Box(modifier = Modifier.size(56.dp).clip(CircleShape).background(palette.brush))
        }
    }
}

/**
 * Tailored Liquid Glass skeleton matching the Friends Activity feed.
 */
@Composable
fun FriendsGlassSkeleton(
    rows: Int = 5,
    modifier: Modifier = Modifier,
) {
    val palette = rememberGlassSkeletonPalette("friendsSkeleton")
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(rows) {
            GlassSkeletonMediaRow(
                palette = palette,
                artSize = 46.dp,
                circularArt = true,
                showTrailingPill = true,
            )
        }
    }
}

/**
 * Tailored Liquid Glass skeleton matching synced lyrics lines.
 */
@Composable
fun LyricsGlassSkeleton(
    modifier: Modifier = Modifier,
) {
    val palette = rememberGlassSkeletonPalette("lyricsSkeleton")
    val widths = remember {
        listOf(0.72f, 0.88f, 0.56f, 0.82f, 0.64f, 0.90f, 0.52f, 0.78f, 0.60f)
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        widths.forEach { w ->
            GlassSkeletonBar(
                widthFraction = w,
                height = 22.dp,
                palette = palette,
            )
        }
    }
}

/**
 * Compact Liquid Glass skeleton for Bottom Sheets (playlist picker) and inline status cards.
 */
@Composable
fun CompactRowsGlassSkeleton(
    rows: Int = 3,
    label: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMystifyColors.current
    val palette = rememberGlassSkeletonPalette("compactSkeleton")
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!label.isNullOrEmpty()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = colors.muted,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
        repeat(rows) {
            GlassSkeletonMediaRow(
                palette = palette,
                artSize = 42.dp,
                showTrailingPill = false,
            )
        }
    }
}
