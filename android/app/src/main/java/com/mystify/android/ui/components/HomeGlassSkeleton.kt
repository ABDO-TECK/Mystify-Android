package com.mystify.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Silky 120fps shimmering Liquid Glass skeleton mirroring `HomeScreen`'s exact layout
 * (chips row, 2-column Quick Access grid, and horizontal album/playlist shelves).
 * Uses the shared [rememberGlassSkeletonPalette] for zero duplicate transitions.
 */
@Composable
fun HomeGlassSkeleton(
    modifier: Modifier = Modifier,
) {
    val palette = rememberGlassSkeletonPalette("homeGlassShimmer")
    val shimmerBrush = palette.brush
    val rimColor = palette.rimColor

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
