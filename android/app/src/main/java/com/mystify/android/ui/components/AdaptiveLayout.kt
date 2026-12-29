package com.mystify.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mystify.android.R
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifySkin

/**
 * Window width breakpoints following Material 3 Adaptive guidelines:
 * - Compact (< 600dp): phone portrait → bottom navigation bar
 * - Medium (600..839dp): foldables / small tablets → navigation rail
 * - Expanded (>= 840dp): large tablets / landscape foldables → navigation rail + two-pane stage sidebar
 */
enum class WindowWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED,
}

fun classifyWindowWidth(widthDp: Float): WindowWidthClass = when {
    !widthDp.isFinite() || widthDp < 600f -> WindowWidthClass.COMPACT
    widthDp < 840f -> WindowWidthClass.MEDIUM
    else -> WindowWidthClass.EXPANDED
}

@Composable
fun MystifyNavigationRail(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val shape = RoundedCornerShape(if (skin == MystifySkin.LIQUID_GLASS) 26.dp else 10.dp)
    val bg = if (skin == MystifySkin.LIQUID_GLASS) {
        Brush.verticalGradient(
            listOf(colors.popup.copy(alpha = 0.84f), colors.bgBottom.copy(alpha = 0.92f))
        )
    } else {
        Brush.verticalGradient(listOf(colors.panel, colors.panel))
    }

    Column(
        modifier = modifier
            .width(84.dp)
            .fillMaxHeight()
            .clip(shape)
            .background(bg)
            .border(1.dp, colors.tone(if (skin == MystifySkin.LIQUID_GLASS) 0.18f else 0.08f), shape)
            .padding(vertical = 16.dp, horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MainTab.entries.forEach { tab ->
            val selected = tab == activeTab
            val tint = if (selected) colors.accent else colors.muted
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (selected) colors.accent.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { onSelectTab(tab) }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = stringResource(tab.labelRes),
                    tint = tint,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = stringResource(tab.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Side pane shown on Expanded tablets/foldables (>= 840dp) giving instant Now Playing controls.
 */
@Composable
fun ExpandedNowPlayingPane(
    snapshot: PlayerSnapshot,
    onOpenStage: () -> Unit,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMystifyColors.current
    val track = snapshot.nowPlaying

    LiquidGlassSurface(
        modifier = modifier
            .width(268.dp)
            .fillMaxHeight(),
        cornerRadius = 28.dp,
        padding = 18.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.now_playing),
                style = MaterialTheme.typography.labelLarge,
                color = colors.accent,
            )
            Box(
                modifier = Modifier
                    .size(210.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.raised)
                    .clickable(enabled = track != null, onClick = onOpenStage),
                contentAlignment = Alignment.Center,
            ) {
                if (!track?.artUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = track?.artUrl,
                        contentDescription = track?.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(210.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = colors.muted,
                        modifier = Modifier.size(56.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = track?.title?.ifBlank { stringResource(R.string.app_name) }
                        ?: stringResource(R.string.notification_ready),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track?.artists.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            androidx.compose.foundation.layout.Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.tone(0.10f))
                        .clickable(enabled = track != null, onClick = onPrev),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.action_previous), tint = colors.text)
                }
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable(enabled = track != null, onClick = onTogglePlay),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (snapshot.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (snapshot.playing) R.string.action_pause else R.string.action_play),
                        tint = colors.ink,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.tone(0.10f))
                        .clickable(enabled = track != null, onClick = onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.action_next), tint = colors.text)
                }
            }
        }
    }
}
