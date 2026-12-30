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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mystify.android.ui.theme.LocalMystifyColors

/**
 * Silky 120fps shimmering Liquid Glass skeleton mirroring `HomeScreen`'s exact layout
 * (chips row, 2-column Quick Access grid, and horizontal album/playlist shelves).
 * Uses a single shared shimmer phase with lightweight translucent gradients — zero heavy
 * per-tile RenderEffects.
 */
@Composable
fun HomeGlassSkeleton(
    modifier: Modifier = Modifier,
) {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
    }

    val phase = if (!reduceMotion) {
        val transition = rememberInfiniteTransition(label = "homeGlassShimmer")
        val value by transition.animateFloat(
            initialValue = -0.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "shimmerOffset",
        )
        value
    } else {
        0.5f
    }

    val base = colors.tone(0.06f)
    val peak = colors.tone(if (colors.isLight) 0.24f else 0.16f)
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(base, peak, base),
        start = Offset(phase * 420f - 160f, 0f),
        end = Offset(phase * 420f + 160f, 180f),
    )
    val rimColor = colors.tone(0.14f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // 2-column Quick Access Liquid Glass tiles (3 rows)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(2) {
                        QuickAccessSkeletonTile(
                            shimmerBrush = shimmerBrush,
                            rimColor = rimColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // 2 horizontal Liquid Glass shelf rows
        repeat(2) { shelfIdx ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .width(if (shelfIdx == 0) 156.dp else 132.dp)
                        .height(18.dp)
                        .clip(SquircleShape(8.dp))
                        .background(shimmerBrush)
                        .border(0.6.dp, rimColor, SquircleShape(8.dp)),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    repeat(3) {
                        ShelfCardSkeleton(
                            shimmerBrush = shimmerBrush,
                            rimColor = rimColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAccessSkeletonTile(
    shimmerBrush: Brush,
    rimColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val tileShape = remember { SquircleShape(14.dp) }
    val artShape = remember { SquircleShape(10.dp) }
    Row(
        modifier = modifier
            .height(58.dp)
            .clip(tileShape)
            .background(shimmerBrush)
            .border(0.75.dp, rimColor, tileShape)
            .padding(end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(artShape)
                .background(shimmerBrush)
                .border(0.6.dp, rimColor, artShape),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SkeletonBar(widthFraction = 0.85f, height = 10.dp, brush = shimmerBrush)
            SkeletonBar(widthFraction = 0.52f, height = 8.dp, brush = shimmerBrush)
        }
    }
}

@Composable
private fun ShelfCardSkeleton(
    shimmerBrush: Brush,
    rimColor: androidx.compose.ui.graphics.Color,
) {
    val cardShape = remember { SquircleShape(18.dp) }
    val artShape = remember { SquircleShape(14.dp) }
    Column(
        modifier = Modifier
            .width(148.dp)
            .clip(cardShape)
            .background(shimmerBrush)
            .border(0.75.dp, rimColor, cardShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(128.dp)
                .clip(artShape)
                .background(shimmerBrush)
                .border(0.6.dp, rimColor, artShape),
        )
        SkeletonBar(widthFraction = 0.82f, height = 11.dp, brush = shimmerBrush)
        SkeletonBar(widthFraction = 0.56f, height = 9.dp, brush = shimmerBrush)
    }
}

@Composable
private fun SkeletonBar(
    widthFraction: Float,
    height: Dp,
    brush: Brush,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .clip(CircleShape)
            .background(brush),
    )
}
