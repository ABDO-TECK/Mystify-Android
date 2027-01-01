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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.mystify.android.R
import com.mystify.android.core.COLLECTION_TRACKS_URI
import com.mystify.android.core.LibraryItemData
import com.mystify.android.core.LibraryPageData
import com.mystify.android.core.LocalIsOnline
import com.mystify.android.core.LocalizedErrorMapper
import com.mystify.android.ui.theme.LocalMystifyColors

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.LaunchedEffect
import com.mystify.android.core.MystifyNative
import com.mystify.android.ui.components.GlassMaterialPreset
import com.mystify.android.ui.components.GlassQuality
import com.mystify.android.ui.components.LibraryGlassSkeleton
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.components.LocalGlassQuality
import com.mystify.android.ui.components.MystifyIconButton
import com.mystify.android.ui.components.SquircleShape

private enum class LibraryFilter(val labelRes: Int) {
    ALL(R.string.filter_all),
    PLAYLISTS(R.string.filter_playlists),
    ARTISTS(R.string.filter_artists),
    ALBUMS(R.string.filter_albums),
    SHOWS(R.string.filter_shows),
    DOWNLOADED(R.string.p91_filter_downloaded),
}

@Composable
fun LibraryScreen(
    library: LibraryPageData?,
    loading: Boolean,
    bottomPadding: Dp,
    initialGridMode: Boolean = false,
    onGridModeChange: (Boolean) -> Unit = {},
    onRefresh: () -> Unit,
    onNewPlaylist: () -> Unit,
    onOpenItem: (LibraryItemData) -> Unit,
    onOpenLikedSongs: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    val isOnline = LocalIsOnline.current
    var filter by remember { mutableStateOf(LibraryFilter.ALL) }
    var gridMode by remember(initialGridMode) { mutableStateOf(initialGridMode) }
    var downloadedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var wasOffline by remember { mutableStateOf(!isOnline) }

    LaunchedEffect(library, isOnline) {
        val dl = MystifyNative.listOfflineDownloads()
        if (dl.ok) {
            downloadedUris = dl.playlists.filter { it.isComplete || it.pinnedTracks > 0 }.map { it.uri }.toSet()
        }
        if (!isOnline) {
            wasOffline = true
        } else if (wasOffline) {
            wasOffline = false
            onRefresh()
        }
    }

    val filteredItems = remember(library, filter, downloadedUris, isOnline) {
        val raw = library?.items.orEmpty()
        val offlineScoped = if (isOnline) raw else raw.filter { it.uri in downloadedUris }
        when (filter) {
            LibraryFilter.ALL -> offlineScoped
            LibraryFilter.PLAYLISTS -> offlineScoped.filter { it.kind == "playlist" || it.kind == "liked_songs" }
            LibraryFilter.ARTISTS -> offlineScoped.filter { it.kind == "artist" }
            LibraryFilter.ALBUMS -> offlineScoped.filter { it.kind == "album" }
            LibraryFilter.SHOWS -> offlineScoped.filter { it.kind == "show" || it.kind == "audiobook" }
            LibraryFilter.DOWNLOADED -> offlineScoped.filter { it.uri in downloadedUris }
        }
    }

    val hasLikedEntry = filteredItems.any { it.kind == "liked_songs" || it.uri == COLLECTION_TRACKS_URI }
    val showQuickLiked = !hasLikedEntry && (
        if (!isOnline) {
            COLLECTION_TRACKS_URI in downloadedUris
        } else {
            filter == LibraryFilter.ALL ||
                filter == LibraryFilter.PLAYLISTS ||
                (filter == LibraryFilter.DOWNLOADED && COLLECTION_TRACKS_URI in downloadedUris)
        }
        )

    Column(modifier = Modifier.fillMaxSize()) {
        // Header + filters (shared between List and Grid views)
        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp)) {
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
                    MystifyIconButton(
                        icon = if (gridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                        contentDescription = stringResource(
                            if (gridMode) R.string.p91_view_list else R.string.p91_view_grid
                        ),
                        onClick = {
                            val next = !gridMode
                            gridMode = next
                            onGridModeChange(next)
                        },
                        size = 38.dp,
                        iconSize = 18.dp,
                        active = gridMode,
                    )
                    MystifyIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.new_playlist),
                        onClick = onNewPlaylist,
                        size = 38.dp,
                        iconSize = 20.dp,
                        prominent = true,
                    )
                    if (loading && library != null) {
                        Box(
                            modifier = Modifier.size(38.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        }
                    } else {
                        MystifyIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.refresh),
                            onClick = onRefresh,
                            size = 38.dp,
                            iconSize = 18.dp,
                            enabled = !loading,
                        )
                    }
                }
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
        }

        if (loading && library == null) {
            LibraryGlassSkeleton(gridMode = gridMode)
        } else if (filteredItems.isEmpty() && !showQuickLiked) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val emptyMessage = when {
                !isOnline -> stringResource(R.string.p917_library_offline_empty)
                library?.error != null -> LocalizedErrorMapper.localizeError(context, library.error, isOnline)
                else -> stringResource(R.string.library_empty)
            }
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isOnline && library?.error != null) colors.danger else colors.muted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
            )
        } else if (gridMode) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = bottomPadding),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showQuickLiked) {
                    item(key = "quick_liked_grid", contentType = "quick_liked") {
                        LibraryGridTile(
                            name = stringResource(R.string.liked_songs_title),
                            subtitle = stringResource(R.string.filter_playlists),
                            artUrl = null,
                            isArtist = false,
                            isLiked = true,
                            pinned = false,
                            isDownloaded = COLLECTION_TRACKS_URI in downloadedUris,
                            onClick = onOpenLikedSongs,
                        )
                    }
                }
                gridItems(
                    items = filteredItems,
                    key = { "g:${it.kind}:${it.uri}:${it.name}" },
                    contentType = { it.kind },
                ) { item ->
                    val isLiked = item.kind == "liked_songs" || item.uri == COLLECTION_TRACKS_URI
                    LibraryGridTile(
                        name = item.name,
                        subtitle = item.subtitle.ifEmpty {
                            when (item.kind) {
                                "playlist" -> stringResource(R.string.kind_playlist)
                                "album" -> stringResource(R.string.kind_album)
                                "artist" -> stringResource(R.string.kind_artist)
                                "show", "audiobook" -> stringResource(R.string.kind_show)
                                "liked_songs" -> stringResource(R.string.liked_songs_title)
                                else -> item.kind.replaceFirstChar { c -> c.uppercase() }
                            }
                        },
                        artUrl = item.artUrl,
                        isArtist = item.kind == "artist",
                        isLiked = isLiked,
                        pinned = item.pinned,
                        isDownloaded = item.uri in downloadedUris,
                        onClick = { if (isLiked) onOpenLikedSongs() else onOpenItem(item) },
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (showQuickLiked) {
                    item(key = "quick_liked", contentType = "quick_liked") {
                        LikedSongsShortcutRow(
                            isDownloaded = COLLECTION_TRACKS_URI in downloadedUris,
                            onClick = onOpenLikedSongs,
                        )
                    }
                }
                items(
                    items = filteredItems,
                    key = { "${it.kind}:${it.uri}:${it.name}" },
                    contentType = { it.kind },
                ) { item ->
                    LibraryRow(
                        item = item,
                        isDownloaded = item.uri in downloadedUris,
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
}

@Composable
private fun LibraryGridTile(
    name: String,
    subtitle: String,
    artUrl: String?,
    isArtist: Boolean,
    isLiked: Boolean,
    pinned: Boolean,
    isDownloaded: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current
    val allowCrossfade = LocalGlassQuality.current == GlassQuality.HIGH
    val artRequest = remember(artUrl, context, allowCrossfade) {
        artUrl?.takeIf { it.isNotEmpty() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(300, 300)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .crossfade(if (allowCrossfade) 100 else 0)
                .build()
        }
    }
    LiquidGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        material = GlassMaterialPreset.CLEAR,
        cornerRadius = 16.dp,
        padding = 10.dp,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(if (isArtist) CircleShape else SquircleShape(12.dp))
                    .background(
                        if (isLiked) Brush.linearGradient(
                            listOf(if (colors.isDynamicAccentActive) colors.secondaryAccent else Color(0xFF450AF5), colors.accent)
                        )
                        else Brush.linearGradient(listOf(colors.raised, colors.raised))
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (isLiked) {
                    Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
                } else if (artRequest != null) {
                    AsyncImage(
                        model = artRequest,
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.mystify_logo),
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                    )
                }
                if (isDownloaded) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0A0F14).copy(alpha = 0.82f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = stringResource(R.string.p91_filter_downloaded),
                            tint = if (colors.isDynamicAccentActive) colors.accent else colors.success,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (pinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = stringResource(R.string.pinned),
                            tint = colors.accent,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LikedSongsShortcutRow(
    isDownloaded: Boolean = false,
    onClick: () -> Unit,
) {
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
                .background(
                    Brush.linearGradient(
                        listOf(if (colors.isDynamicAccentActive) colors.secondaryAccent else Color(0xFF450AF5), colors.accent)
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.liked_songs_title), style = MaterialTheme.typography.bodyLarge, color = colors.text)
                if (isDownloaded) {
                    Icon(
                        imageVector = Icons.Rounded.DownloadDone,
                        contentDescription = stringResource(R.string.p91_filter_downloaded),
                        tint = if (colors.isDynamicAccentActive) colors.accent else colors.success,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Text(stringResource(R.string.filter_playlists), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        }
    }
}

@Composable
private fun LibraryRow(
    item: LibraryItemData,
    isDownloaded: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current
    val allowCrossfade = LocalGlassQuality.current == GlassQuality.HIGH
    val artRequest = remember(item.artUrl, context, allowCrossfade) {
        item.artUrl?.takeIf { it.isNotEmpty() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(160, 160)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .crossfade(if (allowCrossfade) 100 else 0)
                .build()
        }
    }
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
                    if (isLiked) Brush.linearGradient(
                        listOf(if (colors.isDynamicAccentActive) colors.secondaryAccent else Color(0xFF450AF5), colors.accent)
                    )
                    else Brush.linearGradient(listOf(colors.raised, colors.raised))
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isLiked) {
                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
            } else if (artRequest != null) {
                AsyncImage(
                    model = artRequest,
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
                if (isDownloaded) {
                    Icon(
                        imageVector = Icons.Rounded.DownloadDone,
                        contentDescription = stringResource(R.string.p91_filter_downloaded),
                        tint = if (colors.isDynamicAccentActive) colors.accent else colors.success,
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
