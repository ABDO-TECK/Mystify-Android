package com.mystify.android.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mystify.android.R
import com.mystify.android.core.COLLECTION_TRACKS_URI
import com.mystify.android.core.LibraryItemData
import com.mystify.android.core.LibraryPageData
import com.mystify.android.ui.theme.LocalMystifyColors

private enum class LibraryFilter(val labelRes: Int) {
    ALL(R.string.filter_all),
    PLAYLISTS(R.string.filter_playlists),
    ARTISTS(R.string.filter_artists),
    ALBUMS(R.string.filter_albums),
    SHOWS(R.string.filter_shows),
}

@Composable
fun LibraryScreen(
    library: LibraryPageData?,
    loading: Boolean,
    bottomPadding: Dp,
    onRefresh: () -> Unit,
    onNewPlaylist: () -> Unit,
    onOpenItem: (LibraryItemData) -> Unit,
    onOpenLikedSongs: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    var filter by remember { mutableStateOf(LibraryFilter.ALL) }

    val filteredItems = remember(library, filter) {
        val raw = library?.items.orEmpty()
        when (filter) {
            LibraryFilter.ALL -> raw
            LibraryFilter.PLAYLISTS -> raw.filter { it.kind == "playlist" || it.kind == "liked_songs" }
            LibraryFilter.ARTISTS -> raw.filter { it.kind == "artist" }
            LibraryFilter.ALBUMS -> raw.filter { it.kind == "album" }
            LibraryFilter.SHOWS -> raw.filter { it.kind == "show" || it.kind == "audiobook" }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.nav_library),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.text,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .clickable(onClick = onNewPlaylist),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.new_playlist),
                                tint = colors.ink,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.tone(0.08f))
                                .border(1.dp, colors.tone(0.14f), CircleShape)
                                .clickable(enabled = !loading, onClick = onRefresh),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (loading && library != null) {
                                CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.refresh), tint = colors.text, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                if (library?.cached == true) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.cached_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.faint,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LibraryFilter.entries.forEach { f ->
                        FacetPill(
                            label = stringResource(f.labelRes),
                            selected = filter == f,
                            onClick = { filter = f },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        val hasLikedEntry = filteredItems.any { it.kind == "liked_songs" || it.uri == COLLECTION_TRACKS_URI }
        if (!hasLikedEntry && (filter == LibraryFilter.ALL || filter == LibraryFilter.PLAYLISTS)) {
            item(key = "quick_liked") {
                LikedSongsShortcutRow(onClick = onOpenLikedSongs)
            }
        }

        if (loading && library == null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 64.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = colors.accent)
                }
            }
        } else if (filteredItems.isEmpty()) {
            item {
                Text(
                    text = library?.error ?: stringResource(R.string.library_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (library?.error != null) Color(0xFFFF83AC) else colors.muted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
                )
            }
        } else {
            items(filteredItems, key = { "${it.kind}:${it.uri}:${it.name}" }) { item ->
                LibraryRow(
                    item = item,
                    onClick = {
                        if (item.kind == "liked_songs" || item.uri == COLLECTION_TRACKS_URI) {
                            onOpenLikedSongs()
                        } else {
                            onOpenItem(item)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun LikedSongsShortcutRow(onClick: () -> Unit) {
    val colors = LocalMystifyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.tone(0.05f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF450AF5), colors.accent))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.liked_songs_title), style = MaterialTheme.typography.bodyLarge, color = colors.text)
            Text(stringResource(R.string.filter_playlists), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        }
    }
}

@Composable
private fun LibraryRow(
    item: LibraryItemData,
    onClick: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    val isArtist = item.kind == "artist"
    val isLiked = item.kind == "liked_songs" || item.uri == COLLECTION_TRACKS_URI
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(if (isArtist) CircleShape else RoundedCornerShape(10.dp))
                .background(
                    if (isLiked) Brush.linearGradient(listOf(Color(0xFF450AF5), colors.accent))
                    else Brush.linearGradient(listOf(colors.raised, colors.raised))
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isLiked) {
                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
            } else if (!item.artUrl.isNullOrEmpty()) {
                AsyncImage(
                    model = item.artUrl,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(54.dp),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (item.pinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = stringResource(R.string.pinned),
                        tint = colors.accent,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val sub = buildString {
                if (item.subtitle.isNotEmpty()) append(item.subtitle)
                if (item.count != null && item.count > 0) {
                    if (isNotEmpty()) append(" · ")
                    append(item.count)
                }
            }
            if (sub.isNotEmpty()) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
