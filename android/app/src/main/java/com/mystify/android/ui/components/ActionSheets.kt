package com.mystify.android.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import android.widget.Toast
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.mystify.android.R
import com.mystify.android.core.CatalogCard
import com.mystify.android.core.LibraryItemData
import com.mystify.android.core.TrackItem
import com.mystify.android.core.formatDurationMs
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifyLook
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.withArabicScriptFallback

@Composable
fun CatalogCardTile(
    card: CatalogCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp? = null,
) {
    val colors = LocalMystifyColors.current
    val look = LocalMystifyLook.current
    val quality = LocalGlassQuality.current
    val context = LocalContext.current
    val cardWidth = width ?: look.cardWidth
    val imgShape = remember(card.round, card.kind) {
        if (card.round || card.kind == "artist") CircleShape else SquircleShape(12.dp)
    }
    val allowCrossfade = quality == GlassQuality.HIGH
    val imageRequest = remember(card.artUrl, context, allowCrossfade) {
        card.artUrl?.takeIf { it.isNotEmpty() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(360, 360)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .crossfade(if (allowCrossfade) 120 else 0)
                .build()
        }
    }

    Column(
        modifier = modifier
            .width(cardWidth)
            .clip(SquircleShape(14.dp))
            .clickable(onClick = onClick)
            .padding(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(cardWidth - 8.dp)
                .clip(imgShape)
                .background(colors.raised)
                .mystifyCoverOutline(colors, imgShape),
            contentAlignment = Alignment.Center,
        ) {
            if (imageRequest != null) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = card.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(cardWidth - 8.dp),
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.mystify_logo),
                    contentDescription = null,
                    modifier = Modifier.size(44.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = card.title,
            style = MaterialTheme.typography.bodyLarge.withArabicScriptFallback(card.title, isTitle = true),
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (card.subtitle.isNotEmpty()) {
            Text(
                text = card.subtitle,
                style = MaterialTheme.typography.bodyMedium.withArabicScriptFallback(card.subtitle),
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

fun isTrackPlayable(track: TrackItem): Boolean = track.playable

@Composable
fun TrackRowItem(
    track: TrackItem,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    indexNumber: Int? = null,
    showArtwork: Boolean = true,
    isPlaying: Boolean = true,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val quality = LocalGlassQuality.current
    val context = LocalContext.current
    val toastHost = LocalLiquidToastHost.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val playable = isTrackPlayable(track)
    val rowAlpha = if (playable) 1f else 0.42f
    val rowShape = remember(isGlass) { if (isGlass) SquircleShape(14.dp) else RoundedCornerShape(12.dp) }
    val artShape = remember(isGlass) { if (isGlass) SquircleShape(8.dp) else RoundedCornerShape(6.dp) }
    val artRequest = remember(track.artUrl, context, quality) {
        track.artUrl?.takeIf { it.isNotEmpty() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(160, 160)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .crossfade(if (quality == GlassQuality.HIGH) 90 else 0)
                .build()
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(if (isCurrent) colors.accent.copy(alpha = 0.16f) else Color.Transparent)
            .liquidPressFeedback(onClick = {
                if (playable) {
                    onClick()
                } else {
                    val msg = context.getString(R.string.track_unavailable)
                    if (toastHost != null) toastHost.show(msg)
                    else Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            })
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (indexNumber != null && !showArtwork) {
            Box(
                modifier = Modifier
                    .width(26.dp)
                    .graphicsLayer { alpha = rowAlpha },
                contentAlignment = Alignment.Center,
            ) {
                if (isCurrent) {
                    NowPlayingBars(isPlaying = isPlaying, size = 18.dp, color = colors.accent)
                } else {
                    Text(
                        text = indexNumber.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.faint,
                    )
                }
            }
        } else if (showArtwork) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .graphicsLayer { alpha = rowAlpha }
                    .clip(artShape)
                    .background(colors.raised)
                    .mystifyCoverOutline(colors, artShape),
                contentAlignment = Alignment.Center,
            ) {
                if (artRequest != null) {
                    AsyncImage(
                        model = artRequest,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(46.dp),
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.mystify_logo),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .graphicsLayer { alpha = rowAlpha },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyLarge.withArabicScriptFallback(track.title, isTitle = true),
                    color = when {
                        !playable -> colors.muted
                        isCurrent -> colors.accent
                        else -> colors.text
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (track.explicit) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.tone(0.16f))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = "E",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.muted,
                        )
                    }
                }
            }
            if (track.artists.isNotEmpty()) {
                Text(
                    text = track.artists,
                    style = MaterialTheme.typography.bodyMedium.withArabicScriptFallback(track.artists),
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (isCurrent && showArtwork) {
            NowPlayingBars(isPlaying = isPlaying, size = 18.dp, color = colors.accent)
        } else {
            Text(
                text = formatDurationMs(track.durationMs),
                style = MaterialTheme.typography.labelLarge,
                color = colors.faint,
                modifier = Modifier.graphicsLayer { alpha = rowAlpha },
            )
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .graphicsLayer { alpha = if (playable) 1f else 0.72f }
                .clip(CircleShape)
                .liquidPressFeedback(onClick = onMoreClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.action_more),
                tint = colors.muted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun TrackContextMenuSheet(
    track: TrackItem,
    isSaved: Boolean?,
    canRemoveFromPlaylist: Boolean,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleSave: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)?,
    onExportTrack: (() -> Unit)? = null,
    onGoToAlbum: (() -> Unit)?,
    onGoToArtist: (() -> Unit)?,
) {
    val colors = LocalMystifyColors.current
    val artShape = SquircleShape(10.dp)
    LiquidGlassSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(artShape)
                        .background(colors.raised)
                        .mystifyCoverOutline(colors, artShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!track.artUrl.isNullOrEmpty()) {
                        AsyncImage(
                            model = track.artUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp),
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
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium.withArabicScriptFallback(track.title, isTitle = true),
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artists,
                        style = MaterialTheme.typography.bodyMedium.withArabicScriptFallback(track.artists),
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            HorizontalDivider(color = colors.tone(0.10f), modifier = Modifier.padding(vertical = 6.dp))

            SheetActionRow(
                icon = Icons.Rounded.SkipNext,
                label = stringResource(R.string.action_play_next),
                onClick = {
                    onPlayNext()
                    onDismiss()
                },
            )
            SheetActionRow(
                icon = Icons.Rounded.QueueMusic,
                label = stringResource(R.string.action_add_to_queue),
                onClick = {
                    onAddToQueue()
                    onDismiss()
                },
            )
            SheetActionRow(
                icon = if (isSaved == true) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                label = if (isSaved == true) stringResource(R.string.action_unlike) else stringResource(R.string.action_like),
                iconTint = if (isSaved == true) colors.accent else colors.text,
                onClick = {
                    onToggleSave()
                    onDismiss()
                },
            )
            SheetActionRow(
                icon = Icons.Rounded.PlaylistAdd,
                label = stringResource(R.string.action_add_to_playlist),
                onClick = {
                    onDismiss()
                    onAddToPlaylist()
                },
            )
            if (canRemoveFromPlaylist && onRemoveFromPlaylist != null) {
                SheetActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = stringResource(R.string.action_remove_from_playlist),
                    iconTint = colors.danger,
                    textColor = colors.danger,
                    onClick = {
                        onRemoveFromPlaylist()
                        onDismiss()
                    },
                )
            }
            if (onExportTrack != null) {
                SheetActionRow(
                    icon = Icons.Rounded.Download,
                    label = stringResource(R.string.p7_export_audio),
                    onClick = {
                        onDismiss()
                        onExportTrack()
                    },
                )
            }
            if (onGoToAlbum != null) {
                SheetActionRow(
                    icon = Icons.Rounded.Album,
                    label = stringResource(R.string.action_go_to_album),
                    onClick = {
                        onDismiss()
                        onGoToAlbum()
                    },
                )
            }
            if (onGoToArtist != null) {
                SheetActionRow(
                    icon = Icons.Rounded.Person,
                    label = stringResource(R.string.action_go_to_artist),
                    onClick = {
                        onDismiss()
                        onGoToArtist()
                    },
                )
            }
        }
    }
}

@Composable
fun SaveToPlaylistSheet(
    playlists: List<LibraryItemData>,
    loading: Boolean,
    onDismiss: () -> Unit,
    onSelectPlaylist: (LibraryItemData) -> Unit,
    onCreateNew: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    LiquidGlassSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.save_to_playlist_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.text,
            )
            Spacer(modifier = Modifier.height(10.dp))

            val itemShape = SquircleShape(14.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(itemShape)
                    .background(colors.accent.copy(alpha = 0.14f))
                    .liquidPressFeedback(onClick = {
                        onDismiss()
                        onCreateNew()
                    })
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.accent)
                Text(
                    text = stringResource(R.string.new_playlist),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.accent,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (loading) {
                CompactRowsGlassSkeleton(
                    rows = 4,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else if (playlists.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_playlists_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                    modifier = Modifier.padding(vertical = 18.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(playlists, key = { it.uri }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(SquircleShape(12.dp))
                                .liquidPressFeedback(onClick = {
                                    onSelectPlaylist(item)
                                    onDismiss()
                                })
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val plArtShape = SquircleShape(8.dp)
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(plArtShape)
                                    .background(colors.raised)
                                    .mystifyCoverOutline(colors, plArtShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!item.artUrl.isNullOrEmpty()) {
                                    AsyncImage(
                                        model = item.artUrl,
                                        contentDescription = item.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(40.dp),
                                    )
                                } else {
                                    Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = colors.muted, modifier = Modifier.size(20.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.bodyLarge.withArabicScriptFallback(item.name, isTitle = true), color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (item.subtitle.isNotEmpty()) {
                                    Text(item.subtitle, style = MaterialTheme.typography.bodyMedium.withArabicScriptFallback(item.subtitle), color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    val colors = LocalMystifyColors.current
    var name by remember { mutableStateOf("") }
    LiquidGlassModal(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(R.string.new_playlist),
                style = MaterialTheme.typography.titleMedium,
                color = colors.text,
            )
        },
        buttons = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MystifyGlassButton(
                    label = stringResource(R.string.cancel),
                    onClick = onDismiss,
                    style = GlassButtonStyle.Glass,
                    modifier = Modifier.weight(1f),
                )
                MystifyGlassButton(
                    label = stringResource(R.string.create),
                    onClick = { onCreate(name.trim()) },
                    enabled = name.isNotBlank(),
                    style = GlassButtonStyle.Prominent,
                    modifier = Modifier.weight(1.2f),
                )
            }
        },
    ) {
        LiquidGlassTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = stringResource(R.string.playlist_name_hint),
            showClearButton = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    iconTint: Color? = null,
    textColor: Color? = null,
    onClick: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SquircleShape(14.dp))
            .liquidPressFeedback(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = iconTint ?: colors.text, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = textColor ?: colors.text)
    }
}
