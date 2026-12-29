package com.mystify.android.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mystify.android.R
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifySkin

/**
 * Floating Mini-Player bar styled for both Liquid Glass and Mystify Flat.
 */
@Composable
fun MiniPlayerBar(
    snapshot: PlayerSnapshot,
    onOpenStage: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = snapshot.nowPlaying ?: return
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val radius = if (skin == MystifySkin.LIQUID_GLASS) 22.dp else 10.dp
    val shape = RoundedCornerShape(radius)

    val containerBg = if (skin == MystifySkin.LIQUID_GLASS) {
        Brush.verticalGradient(
            listOf(
                colors.popup.copy(alpha = 0.86f),
                colors.bgBottom.copy(alpha = 0.90f),
            )
        )
    } else {
        Brush.verticalGradient(listOf(colors.raised, colors.raised))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(16.dp, shape, ambientColor = Color.Black.copy(alpha = 0.45f))
            .clip(shape)
            .background(containerBg, shape)
            .border(1.dp, colors.tone(if (skin == MystifySkin.LIQUID_GLASS) 0.22f else 0.10f), shape)
            .clickable(onClick = onOpenStage),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.raised),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!track.artUrl.isNullOrEmpty()) {
                        AsyncImage(
                            model = track.artUrl,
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

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artists.ifEmpty { track.album },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.playBg)
                        .clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center,
                ) {
                    if (snapshot.audioLoading) {
                        CircularProgressIndicator(
                            color = colors.playColor,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (snapshot.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(if (snapshot.playing) R.string.action_pause else R.string.action_play),
                            tint = colors.playColor,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.tone(0.08f))
                        .clickable(onClick = onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.action_next),
                        tint = colors.text,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Thin playback progress track along the bottom edge.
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
                        .background(colors.accent),
                )
            }
        }
    }
}
