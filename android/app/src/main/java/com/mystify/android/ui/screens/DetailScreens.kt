package com.mystify.android.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.mystify.android.R
import com.mystify.android.core.AlbumPageData
import com.mystify.android.core.ArtistPageData
import com.mystify.android.core.CatalogCard
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.core.PlaylistPageData
import com.mystify.android.core.PlaylistSortKey
import com.mystify.android.core.PlaylistSortOption
import com.mystify.android.core.ShowPageData
import com.mystify.android.core.TrackItem
import com.mystify.android.core.computePlaylistStats
import com.mystify.android.core.filterTracks
import com.mystify.android.core.formatCompactCount
import com.mystify.android.core.formatDurationMs
import com.mystify.android.core.formatTotalDuration
import com.mystify.android.core.sortTracks
import com.mystify.android.core.spotifyShareUrl
import com.mystify.android.playback.OfflineDownloadProgress
import com.mystify.android.playback.OfflineDownloadState
import com.mystify.android.playback.OfflineDownloadWorker
import com.mystify.android.ui.components.CatalogCardTile
import com.mystify.android.ui.components.CollectionActionSheet
import com.mystify.android.ui.components.GlassMaterialPreset
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.components.TrackRowItem
import com.mystify.android.ui.theme.LocalMystifyColors
import kotlinx.coroutines.launch

@Composable
private fun DetailTopWash(rawColor: Int?, content: @Composable () -> Unit) {
    val colors = LocalMystifyColors.current
    val washColor = remember(rawColor, colors.accent) {
        if (rawColor != null) Color(0xFF000000.toInt() or (rawColor and 0xFFFFFF)).copy(alpha = 0.30f)
        else colors.accent.copy(alpha = 0.16f)
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(Brush.verticalGradient(listOf(washColor, Color.Transparent)))
        )
        content()
    }
}

@Composable
private fun BackHeaderBar(title: String, onBack: () -> Unit) {
    val colors = LocalMystifyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.tone(0.10f))
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back), tint = colors.text)
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun AlbumDetailScreen(
    uri: String,
    titleHint: String,
    snapshot: PlayerSnapshot,
    isSaved: Boolean?,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayContext: (String, String, Int, Boolean) -> Unit,
    onToggleSave: (String, String, Boolean) -> Unit,
    onTrackMore: (TrackItem) -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val colors = LocalMystifyColors.current
    var album by remember(uri) { mutableStateOf<AlbumPageData?>(null) }
    var loading by remember(uri) { mutableStateOf(true) }

    LaunchedEffect(uri) {
        val cached = MystifyNative.loadAlbum(uri, useCache = true)
        if (cached.ok) {
            album = cached
        }
        val fresh = MystifyNative.loadAlbum(uri, useCache = false)
        if (fresh.ok || album == null) {
            album = fresh
        }
        loading = false
    }

    DetailTopWash(rawColor = album?.color) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            item {
                BackHeaderBar(title = album?.title?.ifEmpty { titleHint } ?: titleHint, onBack = onBack)
            }
            val data = album
            if (loading && data == null) {
                item { LoadingSpinner() }
            } else if (data == null || !data.ok) {
                item { ErrorMessage(data?.error ?: "Failed loading album") }
            } else {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CoverArtBox(artUrl = data.artUrl, size = 210.dp, round = false)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = data.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.text,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = data.artistNames,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.accent,
                            modifier = if (data.artistUri.isNotEmpty()) {
                                Modifier.clickable { onOpenArtist(data.artistUri) }
                            } else Modifier,
                        )
                        val meta = buildString {
                            if (data.albumType.isNotEmpty()) append(data.albumType.replaceFirstChar { it.uppercase() })
                            if (data.year.isNotEmpty()) {
                                if (isNotEmpty()) append(" · ")
                                append(data.year)
                            }
                            if (data.totalMs > 0) {
                                if (isNotEmpty()) append(" · ")
                                append(formatTotalDuration(data.totalMs))
                            }
                        }
                        if (meta.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(meta, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        DetailActionRow(
                            isSaved = isSaved,
                            onSaveClick = { onToggleSave(data.uri, data.title, !(isSaved ?: false)) },
                            onPlay = { onPlayContext(data.uri, data.title, 0, false) },
                            onShuffle = { onPlayContext(data.uri, data.title, 0, true) },
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
                itemsIndexed(data.tracks, key = { idx, t -> "${t.uri}:$idx" }) { index, track ->
                    TrackRowItem(
                        track = track,
                        isCurrent = snapshot.nowPlaying?.uri == track.uri,
                        indexNumber = index + 1,
                        showArtwork = false,
                        onClick = { onPlayContext(data.uri, data.title, index, false) },
                        onMoreClick = { onTrackMore(track) },
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                }
                if (data.copyright.isNotEmpty()) {
                    item {
                        Text(
                            text = data.copyright,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.faint,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistDetailScreen(
    uri: String,
    titleHint: String,
    snapshot: PlayerSnapshot,
    removedUids: Set<String>,
    refreshSignal: Int,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayContext: (String, String, Int, Boolean) -> Unit,
    onDownloadOffline: (PlaylistPageData) -> Unit,
    onTrackMore: (TrackItem, PlaylistPageData) -> Unit,
    onQuickDiscoverSeed: (String) -> Unit = {},
) {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var playlist by remember(uri) { mutableStateOf<PlaylistPageData?>(null) }
    var loading by remember(uri) { mutableStateOf(true) }
    var showMenu by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showRemoveDialog by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOption by remember(uri) { mutableStateOf(PlaylistSortOption()) }
    var showStats by remember { mutableStateOf(false) }
    var selectMode by remember { mutableStateOf(false) }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var offlineDownloaded by remember(uri) { mutableStateOf(false) }
    var offlinePinnedCount by remember(uri) { mutableStateOf(0) }
    var offlineTotalCount by remember(uri) { mutableStateOf(0) }

    val dlProgressFlow = remember(uri) { OfflineDownloadWorker.observeDownloadProgress(context, uri) }
    val dlProgress by dlProgressFlow.collectAsState(initial = OfflineDownloadProgress())

    fun refreshOfflineState(targetUri: String) {
        scope.launch {
            val list = MystifyNative.listOfflineDownloads()
            val canonical = OfflineDownloadWorker.canonicalOfflineUri(targetUri)
            val match = list.playlists.firstOrNull {
                OfflineDownloadWorker.canonicalOfflineUri(it.uri) == canonical
            }
            offlineDownloaded = match != null
            offlinePinnedCount = match?.pinnedTracks ?: 0
            offlineTotalCount = match?.totalTracks ?: 0
        }
    }

    LaunchedEffect(uri, refreshSignal) {
        if (refreshSignal == 0) {
            val cached = MystifyNative.loadPlaylist(uri, useCache = true)
            if (cached.ok) playlist = cached
        }
        val fresh = MystifyNative.loadPlaylist(uri, useCache = false)
        if (fresh.ok || playlist == null) playlist = fresh
        loading = false
        refreshOfflineState(uri)
    }

    LaunchedEffect(dlProgress.state) {
        if (dlProgress.state == OfflineDownloadState.SUCCEEDED ||
            dlProgress.state == OfflineDownloadState.CANCELLED ||
            dlProgress.state == OfflineDownloadState.FAILED
        ) {
            refreshOfflineState(uri)
        }
    }

    val currentData = playlist
    val baseTracks = remember(currentData?.tracks, removedUids) {
        currentData?.tracks.orEmpty().filter { t -> t.uid == null || t.uid !in removedUids }
    }
    val visibleTracks = remember(baseTracks, searchQuery, sortOption) {
        sortTracks(filterTracks(baseTracks, searchQuery), sortOption)
    }
    val hasPendingSync = offlineDownloaded && (
        offlinePinnedCount < offlineTotalCount ||
            (currentData != null && baseTracks.size > offlineTotalCount)
        )

    fun copyShareLink(targetUri: String) {
        val url = spotifyShareUrl(targetUri)
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText("Spotify Link", url))
        Toast.makeText(context, context.getString(R.string.p91_link_copied), Toast.LENGTH_SHORT).show()
    }

    fun shareLink(targetUri: String, label: String) {
        val url = spotifyShareUrl(targetUri)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, label)
            putExtra(Intent.EXTRA_TEXT, "$label\n$url")
        }
        runCatching { context.startActivity(Intent.createChooser(send, label)) }
    }

    if (showSortDialog) {
        AlertDialog(
            onDismissRequest = { showSortDialog = false },
            containerColor = colors.popup,
            titleContentColor = colors.text,
            textContentColor = colors.muted,
            title = { Text(stringResource(R.string.p91_sort_order)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        PlaylistSortKey.CUSTOM to R.string.p91_sort_custom,
                        PlaylistSortKey.TITLE to R.string.p91_sort_title,
                        PlaylistSortKey.ARTIST to R.string.p91_sort_artist,
                        PlaylistSortKey.ALBUM to R.string.p91_sort_album,
                        PlaylistSortKey.DURATION to R.string.p91_sort_duration,
                    ).forEach { (key, labelRes) ->
                        val selected = sortOption.key == key
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.tone(0.05f))
                                .clickable {
                                    sortOption = if (selected) {
                                        sortOption.copy(ascending = !sortOption.ascending)
                                    } else {
                                        PlaylistSortOption(key = key, ascending = true)
                                    }
                                    showSortDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(labelRes), color = colors.text, style = MaterialTheme.typography.bodyLarge)
                            if (selected) {
                                Text(
                                    text = if (sortOption.ascending) "↑" else "↓",
                                    color = colors.accent,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSortDialog = false }) {
                    Text(stringResource(R.string.p91_done), color = colors.accent)
                }
            },
        )
    }

    if (showRemoveDialog && currentData != null) {
        AlertDialog(
            onDismissRequest = { showRemoveDialog = false },
            containerColor = colors.popup,
            titleContentColor = colors.text,
            textContentColor = colors.muted,
            title = { Text(stringResource(R.string.p91_remove_download)) },
            text = { Text(stringResource(R.string.p91_remove_download_confirm, currentData.title)) },
            confirmButton = {
                TextButton(onClick = {
                    showRemoveDialog = false
                    scope.launch {
                        MystifyNative.removeOfflinePlaylist(currentData.uri)
                        offlineDownloaded = false
                        offlinePinnedCount = 0
                        offlineTotalCount = 0
                        Toast.makeText(context, context.getString(R.string.p91_download_removed), Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text(stringResource(R.string.p91_remove_download), color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveDialog = false }) {
                    Text(stringResource(R.string.cancel), color = colors.text)
                }
            },
        )
    }

    if (showMenu && currentData != null) {
        CollectionActionSheet(
            title = currentData.title,
            subtitle = "${baseTracks.size} · ${formatTotalDuration(currentData.totalMs)}",
            isDownloading = dlProgress.isActive,
            isDownloaded = offlineDownloaded,
            hasPendingSync = hasPendingSync,
            showStatsToggle = baseTracks.isNotEmpty(),
            statsVisible = showStats,
            supportsDiscovery = true,
            supportsSelect = baseTracks.size > 1,
            onDismiss = { showMenu = false },
            onPlay = { onPlayContext(currentData.uri, currentData.title, 0, false) },
            onShuffle = { onPlayContext(currentData.uri, currentData.title, 0, true) },
            onAddAllToQueue = {
                scope.launch {
                    val toQueue = visibleTracks.take(50)
                    var queued = 0
                    for (t in toQueue) {
                        if (t.uri.isNotEmpty() && MystifyNative.queueTrack(t.uri, playNext = false).ok) queued++
                    }
                    Toast.makeText(context, context.getString(R.string.p91_queued_count, queued), Toast.LENGTH_SHORT).show()
                }
            },
            onFindInList = { searchOpen = true },
            onOpenSort = { showSortDialog = true },
            onDownload = { onDownloadOffline(currentData) },
            onCancelDownload = {
                OfflineDownloadWorker.cancel(context, currentData.uri)
                Toast.makeText(context, context.getString(R.string.p91_download_canceled), Toast.LENGTH_SHORT).show()
            },
            onSyncDownload = { onDownloadOffline(currentData) },
            onRemoveDownload = { showRemoveDialog = true },
            onToggleStats = { showStats = !showStats },
            onQuickDiscover = { onQuickDiscoverSeed(currentData.uri) },
            onSelectTracks = {
                selectMode = true
                selectedUris = emptySet()
            },
            onCopyLink = { copyShareLink(currentData.uri) },
            onShare = { shareLink(currentData.uri, currentData.title) },
        )
    }

    DetailTopWash(rawColor = currentData?.color) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            item {
                BackHeaderBar(title = currentData?.title?.ifEmpty { titleHint } ?: titleHint, onBack = onBack)
            }
            val data = currentData
            if (loading && data == null) {
                item { LoadingSpinner() }
            } else if (data == null || !data.ok) {
                item { ErrorMessage(data?.error ?: "Failed loading playlist") }
            } else {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (data.isLikedSongs && data.artUrl.isNullOrEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(180.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(Brush.linearGradient(listOf(Color(0xFF450AF5), colors.accent))),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(72.dp))
                            }
                        } else {
                            CoverArtBox(artUrl = data.artUrl, size = 190.dp, round = false)
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(data.title, style = MaterialTheme.typography.headlineMedium, color = colors.text)
                        if (data.description.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = data.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.muted,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val meta = buildString {
                            if (data.owner.isNotEmpty()) append(data.owner)
                            if (isNotEmpty()) append(" · ")
                            append("${baseTracks.size}")
                            if (data.totalMs > 0) {
                                append(" · ")
                                append(formatTotalDuration(data.totalMs))
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(meta, style = MaterialTheme.typography.bodyMedium, color = colors.faint)
                        Spacer(modifier = Modifier.height(14.dp))

                        // Action bar: 4-state Download, Play/Shuffle, 3-dot Menu
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            // 4-state offline download button
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            dlProgress.isActive -> colors.accent.copy(alpha = 0.22f)
                                            offlineDownloaded && !hasPendingSync -> colors.accent
                                            else -> colors.tone(0.10f)
                                        }
                                    )
                                    .border(
                                        width = if (hasPendingSync || dlProgress.isActive) 1.5.dp else 0.dp,
                                        color = if (hasPendingSync || dlProgress.isActive) colors.accent else Color.Transparent,
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        when {
                                            dlProgress.isActive -> {
                                                OfflineDownloadWorker.cancel(context, data.uri)
                                                Toast.makeText(context, context.getString(R.string.p91_download_canceled), Toast.LENGTH_SHORT).show()
                                            }
                                            offlineDownloaded && !hasPendingSync -> showRemoveDialog = true
                                            else -> onDownloadOffline(data)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    dlProgress.isActive -> Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.p91_cancel_download), tint = colors.accent)
                                    offlineDownloaded && !hasPendingSync -> Icon(Icons.Rounded.DownloadDone, contentDescription = stringResource(R.string.p91_remove_download), tint = colors.ink)
                                    offlineDownloaded && hasPendingSync -> Icon(Icons.Rounded.Sync, contentDescription = stringResource(R.string.p91_sync_new_tracks), tint = colors.accent)
                                    else -> Icon(Icons.Rounded.DownloadForOffline, contentDescription = stringResource(R.string.p7_download_offline), tint = colors.accent)
                                }
                            }
                            PlayShuffleButtons(
                                onPlay = { onPlayContext(data.uri, data.title, 0, false) },
                                onShuffle = { onPlayContext(data.uri, data.title, 0, true) },
                            )
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(colors.tone(0.10f))
                                    .clickable { showMenu = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.action_more),
                                    tint = colors.text,
                                )
                            }
                        }

                        // Live Download Progress Banner + Cancel Button
                        AnimatedVisibility(visible = dlProgress.isActive) {
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                cornerRadius = 18.dp,
                                padding = 12.dp,
                                borderColor = colors.accent.copy(alpha = 0.4f),
                                material = GlassMaterialPreset.REGULAR,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = if (dlProgress.total > 0) {
                                                stringResource(R.string.p91_downloading_progress, dlProgress.done, dlProgress.total)
                                            } else {
                                                stringResource(R.string.p91_downloading_preparing)
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.text,
                                        )
                                        Text(
                                            text = stringResource(R.string.cancel),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.danger,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(colors.danger.copy(alpha = 0.14f))
                                                .clickable {
                                                    OfflineDownloadWorker.cancel(context, data.uri)
                                                    Toast.makeText(context, context.getString(R.string.p91_download_canceled), Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { dlProgress.fraction },
                                        color = colors.accent,
                                        trackColor = colors.tone(0.14f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(CircleShape),
                                    )
                                }
                            }
                        }

                        // Expandable Playlist Stats Card
                        AnimatedVisibility(visible = showStats && baseTracks.isNotEmpty()) {
                            val stats = remember(baseTracks) { computePlaylistStats(baseTracks) }
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                cornerRadius = 18.dp,
                                padding = 12.dp,
                                material = GlassMaterialPreset.REGULAR,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(stringResource(R.string.p91_show_stats), style = MaterialTheme.typography.labelLarge, color = colors.accent)
                                    Text(
                                        text = "${stats.uniqueArtists} artists · ${stats.duplicates} duplicates · avg ${formatDurationMs(stats.avgDurationMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.text,
                                    )
                                    if (stats.topArtistName.isNotEmpty()) {
                                        Text(
                                            text = "Top artist: ${stats.topArtistName} (${stats.topArtistCount})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.muted,
                                        )
                                    }
                                }
                            }
                        }

                        // Inline Search Filter Bar
                        AnimatedVisibility(visible = searchOpen) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text(stringResource(R.string.p91_find_in_list), color = colors.faint) },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.muted) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cancel),
                                        tint = colors.muted,
                                        modifier = Modifier.clickable {
                                            searchQuery = ""
                                            searchOpen = false
                                        },
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.accent,
                                    unfocusedBorderColor = colors.tone(0.16f),
                                    focusedTextColor = colors.text,
                                    unfocusedTextColor = colors.text,
                                    focusedContainerColor = colors.tone(0.06f),
                                    unfocusedContainerColor = colors.tone(0.04f),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                            )
                        }

                        // Multi-select batch action bar
                        AnimatedVisibility(visible = selectMode) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.accent.copy(alpha = 0.14f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.p91_selected_count, selectedUris.size),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.text,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = stringResource(R.string.action_add_to_queue),
                                        tint = colors.accent,
                                        modifier = Modifier.clickable(enabled = selectedUris.isNotEmpty()) {
                                            scope.launch {
                                                var n = 0
                                                for (u in selectedUris) {
                                                    if (MystifyNative.queueTrack(u, playNext = false).ok) n++
                                                }
                                                Toast.makeText(context, context.getString(R.string.p91_queued_count, n), Toast.LENGTH_SHORT).show()
                                                selectMode = false
                                                selectedUris = emptySet()
                                            }
                                        },
                                    )
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cancel),
                                        tint = colors.text,
                                        modifier = Modifier.clickable {
                                            selectMode = false
                                            selectedUris = emptySet()
                                        },
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
                itemsIndexed(visibleTracks, key = { idx, t -> "${t.uid ?: t.uri}:$idx" }) { index, track ->
                    val isSelected = track.uri in selectedUris
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selectMode) {
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isSelected) colors.accent else colors.muted,
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .size(22.dp)
                                    .clickable {
                                        selectedUris = if (isSelected) selectedUris - track.uri else selectedUris + track.uri
                                    },
                            )
                        }
                        TrackRowItem(
                            track = track,
                            isCurrent = snapshot.nowPlaying?.uri == track.uri,
                            onClick = {
                                if (selectMode) {
                                    selectedUris = if (isSelected) selectedUris - track.uri else selectedUris + track.uri
                                } else {
                                    val origIdx = data.tracks.indexOfFirst { it.uri == track.uri && (it.uid == null || it.uid == track.uid) }.coerceAtLeast(index)
                                    onPlayContext(data.uri, data.title, origIdx, false)
                                }
                            },
                            onMoreClick = { onTrackMore(track, data) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ArtistDetailScreen(
    uri: String,
    titleHint: String,
    snapshot: PlayerSnapshot,
    isFollowing: Boolean?,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayContext: (String, String, Int, Boolean) -> Unit,
    onToggleFollow: (String, String, Boolean) -> Unit,
    onTrackMore: (TrackItem) -> Unit,
    onOpenCard: (CatalogCard) -> Unit,
) {
    val colors = LocalMystifyColors.current
    var artist by remember(uri) { mutableStateOf<ArtistPageData?>(null) }
    var loading by remember(uri) { mutableStateOf(true) }

    LaunchedEffect(uri) {
        val cached = MystifyNative.loadArtist(uri, useCache = true)
        if (cached.ok) artist = cached
        val fresh = MystifyNative.loadArtist(uri, useCache = false)
        if (fresh.ok || artist == null) artist = fresh
        loading = false
    }

    DetailTopWash(rawColor = artist?.color) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                BackHeaderBar(title = artist?.name?.ifEmpty { titleHint } ?: titleHint, onBack = onBack)
            }
            val data = artist
            if (loading && data == null) {
                item { LoadingSpinner() }
            } else if (data == null || !data.ok) {
                item { ErrorMessage(data?.error ?: "Failed loading artist") }
            } else {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CoverArtBox(artUrl = data.artUrl ?: data.headerArtUrl, size = 168.dp, round = true)
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(data.name, style = MaterialTheme.typography.headlineMedium, color = colors.text)
                            if (data.verified) {
                                Icon(Icons.Rounded.Verified, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                            }
                        }
                        if (data.monthlyListeners > 0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.monthly_listeners, formatCompactCount(data.monthlyListeners)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.muted,
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isFollowing == true) colors.accent.copy(alpha = 0.2f) else colors.tone(0.10f))
                                    .border(1.dp, if (isFollowing == true) colors.accent else colors.tone(0.2f), CircleShape)
                                    .clickable { onToggleFollow(data.uri, data.name, !(isFollowing ?: false)) }
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = stringResource(if (isFollowing == true) R.string.following else R.string.follow),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isFollowing == true) colors.accent else colors.text,
                                )
                            }
                            PlayShuffleButtons(
                                onPlay = { onPlayContext(data.uri, data.name, 0, false) },
                                onShuffle = { onPlayContext(data.uri, data.name, 0, true) },
                            )
                        }
                    }
                }
                if (data.topTracks.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.top_tracks),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                    itemsIndexed(data.topTracks, key = { idx, t -> "${t.uri}:$idx" }) { index, track ->
                        TrackRowItem(
                            track = track,
                            isCurrent = snapshot.nowPlaying?.uri == track.uri,
                            onClick = { onPlayContext(data.uri, data.name, index, false) },
                            onMoreClick = { onTrackMore(track) },
                            modifier = Modifier.padding(horizontal = 10.dp),
                        )
                    }
                }
                if (data.albums.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.section_albums),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.text,
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(data.albums, key = { "album:${it.uri}" }) { card ->
                                    CatalogCardTile(card = card, onClick = { onOpenCard(card) })
                                }
                            }
                        }
                    }
                }
                if (data.singles.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.section_singles),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.text,
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(data.singles, key = { "single:${it.uri}" }) { card ->
                                    CatalogCardTile(card = card, onClick = { onOpenCard(card) })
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
fun ShowDetailScreen(
    uri: String,
    titleHint: String,
    snapshot: PlayerSnapshot,
    isSaved: Boolean?,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayContext: (String, String, Int, Boolean) -> Unit,
    onToggleSave: (String, String, Boolean) -> Unit,
    onTrackMore: (TrackItem) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val scope = rememberCoroutineScope()
    var show by remember(uri) { mutableStateOf<ShowPageData?>(null) }
    var loading by remember(uri) { mutableStateOf(true) }
    var loadingMore by remember(uri) { mutableStateOf(false) }

    LaunchedEffect(uri) {
        val cached = MystifyNative.loadShow(uri, offset = 0, limit = 30, useCache = true)
        if (cached.ok) show = cached
        val fresh = MystifyNative.loadShow(uri, offset = 0, limit = 30, useCache = false)
        if (fresh.ok || show == null) show = fresh
        loading = false
    }

    DetailTopWash(rawColor = show?.color) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                BackHeaderBar(title = show?.name?.ifEmpty { titleHint } ?: titleHint, onBack = onBack)
            }
            val data = show
            if (loading && data == null) {
                item { LoadingSpinner() }
            } else if (data == null || !data.ok) {
                item { ErrorMessage(data?.error ?: "Failed loading show") }
            } else {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CoverArtBox(artUrl = data.artUrl, size = 180.dp, round = false)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(data.name, style = MaterialTheme.typography.headlineMedium, color = colors.text)
                        if (data.publisher.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(data.publisher, style = MaterialTheme.typography.bodyLarge, color = colors.muted)
                        }
                        if (data.description.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = data.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.faint,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        DetailActionRow(
                            isSaved = isSaved,
                            onSaveClick = { onToggleSave(data.uri, data.name, !(isSaved ?: false)) },
                            onPlay = { onPlayContext(data.uri, data.name, 0, false) },
                            onShuffle = { onPlayContext(data.uri, data.name, 0, true) },
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
                item {
                    Text(
                        text = stringResource(R.string.section_episodes),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
                itemsIndexed(data.tracks, key = { idx, t -> "${t.uri}:$idx" }) { index, track ->
                    val ep = data.episodes.getOrNull(index)
                    Column(modifier = Modifier.padding(horizontal = 10.dp)) {
                        TrackRowItem(
                            track = track,
                            isCurrent = snapshot.nowPlaying?.uri == track.uri,
                            onClick = { onPlayContext(data.uri, data.name, index, false) },
                            onMoreClick = { onTrackMore(track) },
                        )
                        if (ep != null && ep.releaseDate.isNotEmpty()) {
                            Text(
                                text = "${ep.releaseDate.take(10)} · ${formatDurationMs(ep.durationMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.faint,
                                modifier = Modifier.padding(start = 66.dp, bottom = 6.dp),
                            )
                        }
                    }
                }
                if (data.nextOffset != null) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.tone(0.10f))
                                    .clickable(enabled = !loadingMore) {
                                        loadingMore = true
                                        scope.launch {
                                            val more = MystifyNative.loadShow(
                                                uri = data.uri,
                                                offset = data.nextOffset.toInt(),
                                                limit = 30,
                                                useCache = false,
                                            )
                                            if (more.ok) {
                                                show = data.copy(
                                                    episodes = data.episodes + more.episodes,
                                                    tracks = data.tracks + more.tracks,
                                                    nextOffset = more.nextOffset,
                                                )
                                            }
                                            loadingMore = false
                                        }
                                    }
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                            ) {
                                if (loadingMore) {
                                    CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                } else {
                                    Text(stringResource(R.string.load_more), style = MaterialTheme.typography.labelLarge, color = colors.text)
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
private fun CoverArtBox(artUrl: String?, size: Dp, round: Boolean) {
    val colors = LocalMystifyColors.current
    Box(
        modifier = Modifier
            .size(size)
            .clip(if (round) CircleShape else RoundedCornerShape(18.dp))
            .background(colors.raised),
        contentAlignment = Alignment.Center,
    ) {
        if (!artUrl.isNullOrEmpty()) {
            AsyncImage(
                model = artUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size),
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.mystify_logo),
                contentDescription = null,
                modifier = Modifier.size(size * 0.4f),
            )
        }
    }
}

@Composable
private fun DetailActionRow(
    isSaved: Boolean?,
    onSaveClick: (() -> Unit)?,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (onSaveClick != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isSaved == true) colors.accent.copy(alpha = 0.2f) else colors.tone(0.10f))
                    .border(1.dp, if (isSaved == true) colors.accent else colors.tone(0.18f), CircleShape)
                    .clickable(onClick = onSaveClick)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (isSaved == true) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = null,
                        tint = if (isSaved == true) colors.accent else colors.text,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(if (isSaved == true) R.string.saved else R.string.save),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSaved == true) colors.accent else colors.text,
                    )
                }
            }
        }
        PlayShuffleButtons(onPlay = onPlay, onShuffle = onShuffle)
    }
}

@Composable
private fun PlayShuffleButtons(onPlay: () -> Unit, onShuffle: () -> Unit) {
    val colors = LocalMystifyColors.current
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(colors.tone(0.10f))
            .clickable(onClick = onShuffle),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Shuffle, contentDescription = stringResource(R.string.action_shuffle), tint = colors.text)
    }
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(colors.playBg)
            .clickable(onClick = onPlay),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.action_play), tint = colors.playColor, modifier = Modifier.size(30.dp))
    }
}

@Composable
private fun LoadingSpinner() {
    val colors = LocalMystifyColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 72.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = colors.accent)
    }
}

@Composable
private fun ErrorMessage(text: String) {
    val colors = LocalMystifyColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = colors.danger,
        modifier = Modifier.padding(20.dp),
    )
}
