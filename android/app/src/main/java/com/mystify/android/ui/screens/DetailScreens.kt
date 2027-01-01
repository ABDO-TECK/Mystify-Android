package com.mystify.android.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import com.mystify.android.ui.components.DetailPageGlassSkeleton
import com.mystify.android.core.ArtistPageData
import com.mystify.android.core.CatalogCard
import com.mystify.android.core.LocalIsOnline
import com.mystify.android.core.LocalizedErrorMapper
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.OfflineArtworkStore
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.core.PlaylistPageData
import com.mystify.android.core.PlaylistSortKey
import com.mystify.android.core.PlaylistSortOption
import com.mystify.android.core.cycleSortOption
import com.mystify.android.core.ShowPageData
import com.mystify.android.core.TrackItem
import com.mystify.android.core.computePlaylistStats
import com.mystify.android.core.computeDownloadCompletedPercent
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
import com.mystify.android.ui.components.DownloadProgressRing
import com.mystify.android.ui.components.GlassButtonStyle
import com.mystify.android.ui.components.GlassMaterialPreset
import com.mystify.android.ui.components.LiquidGlassModal
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.components.LiquidGlassTextField
import com.mystify.android.ui.components.LocalGlassQuality
import com.mystify.android.ui.components.LocalInsideContentBackdrop
import com.mystify.android.ui.components.LocalLiquidBackdrop
import com.mystify.android.ui.components.LocalLiquidOverlayHost
import com.mystify.android.ui.components.LocalLiquidToastHost
import com.mystify.android.ui.components.shouldUseHardwareGlassShader
import com.mystify.android.ui.components.MystifyGlassButton
import com.mystify.android.ui.components.MystifyIconButton
import com.mystify.android.ui.components.MystifyPlayButton
import com.mystify.android.ui.components.SquircleShape
import com.mystify.android.ui.components.TrackRowItem
import com.mystify.android.ui.components.liquidBackdropSource
import com.mystify.android.ui.components.liquidOuterShadow
import com.mystify.android.ui.components.liquidPressFeedback
import com.mystify.android.ui.components.mystifyCoverOutline
import com.mystify.android.ui.components.rememberLiquidBackdropState
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifySkin
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Computes whether a downloaded playlist actually needs an online sync.
 * Returns `false` while offline (cannot sync without internet) and compares
 * only playable downloadable tracks against `offlineTotalCount`.
 */
fun computeHasPendingOfflineSync(
    isOnline: Boolean,
    isDownloaded: Boolean,
    pinnedCount: Int,
    offlineTotalCount: Int,
    playableTrackCount: Int,
): Boolean {
    if (!isOnline || !isDownloaded) return false
    return (offlineTotalCount > 0 && pinnedCount < offlineTotalCount) ||
        playableTrackCount > offlineTotalCount
}

@Composable
private fun DetailTopWash(
    rawColor: Int?,
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = LocalMystifyColors.current
    val detailBackdrop = rememberLiquidBackdropState()
    val quality = LocalGlassQuality.current
    val useHardwareGlass = shouldUseHardwareGlassShader(Build.VERSION.SDK_INT, quality)
    val overlayActive = LocalLiquidOverlayHost.current?.hasActiveOverlay == true
    val washBrush = remember(rawColor, colors.accent, colors.secondaryAccent, colors.isDynamicAccentActive) {
        when {
            colors.isDynamicAccentActive -> Brush.verticalGradient(
                listOf(
                    colors.accent.copy(alpha = 0.30f),
                    colors.secondaryAccent.copy(alpha = 0.14f),
                    Color.Transparent,
                )
            )
            rawColor != null -> Brush.verticalGradient(
                listOf(
                    Color(0xFF000000.toInt() or (rawColor and 0xFFFFFF)).copy(alpha = 0.30f),
                    Color.Transparent,
                )
            )
            else -> Brush.verticalGradient(
                listOf(colors.accent.copy(alpha = 0.16f), Color.Transparent)
            )
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidBackdropSource(
                    state = detailBackdrop,
                    enabled = useHardwareGlass,
                    freezeWhenRecorded = overlayActive,
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .background(washBrush)
            )
            CompositionLocalProvider(LocalInsideContentBackdrop provides true) {
                content()
            }
        }
        // Floating header refracting real scrolling cover art & track rows underneath.
        CompositionLocalProvider(
            LocalLiquidBackdrop provides detailBackdrop,
            LocalInsideContentBackdrop provides false,
        ) {
            BackHeaderBar(title = title, onBack = onBack)
        }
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
        MystifyIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.back),
            onClick = onBack,
            size = 40.dp,
            iconSize = 20.dp,
            floatingGlass = true,
        )
        if (title.isNotBlank()) {
            LiquidGlassSurface(
                modifier = Modifier.weight(1f, fill = false),
                cornerRadius = 999.dp,
                isCapsule = true,
                padding = 0.dp,
                material = GlassMaterialPreset.REGULAR,
                useBackdrop = true,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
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
    onTogglePlay: () -> Unit = {},
    onToggleShuffle: () -> Unit = {},
) {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current
    val isOnline = LocalIsOnline.current
    var album by remember(uri) { mutableStateOf<AlbumPageData?>(null) }
    var loading by remember(uri) { mutableStateOf(true) }

    LaunchedEffect(uri, isOnline) {
        val cached = MystifyNative.loadAlbum(uri, useCache = true)
        if (cached.ok) {
            album = cached
        }
        if (isOnline) {
            val fresh = MystifyNative.loadAlbum(uri, useCache = false)
            if (fresh.ok || album == null) {
                album = fresh
            }
        }
        loading = false
    }

    DetailTopWash(
        rawColor = album?.color,
        title = album?.title?.ifEmpty { titleHint } ?: titleHint,
        onBack = onBack,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 64.dp, bottom = bottomPadding),
        ) {
            val data = album
            if (loading && data == null) {
                item { LoadingSpinner() }
            } else if (data == null || !data.ok) {
                item {
                    ErrorMessage(
                        if (!isOnline) stringResource(R.string.error_offline_unavailable)
                        else LocalizedErrorMapper.localizeError(context, data?.error, isOnline),
                    )
                }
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
                        val isAlbumActive = snapshot.contextUri == data.uri
                        DetailActionRow(
                            isSaved = isSaved,
                            isPlaying = isAlbumActive && snapshot.playing,
                            isShuffleActive = snapshot.shuffle,
                            onSaveClick = { onToggleSave(data.uri, data.title, !(isSaved ?: false)) },
                            onPlay = {
                                if (isAlbumActive) onTogglePlay()
                                else onPlayContext(data.uri, data.title, 0, false)
                            },
                            onShuffle = {
                                if (isAlbumActive) onToggleShuffle()
                                else onPlayContext(data.uri, data.title, 0, true)
                            },
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
                itemsIndexed(
                    items = data.tracks,
                    key = { idx, t -> "${t.uri}:$idx" },
                    contentType = { _, _ -> "track_row" },
                ) { index, track ->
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
    onTogglePlay: () -> Unit = {},
    onToggleShuffle: () -> Unit = {},
    onBatchAddToPlaylist: (List<String>) -> Unit = {},
    onBatchRemoveTracks: (PlaylistPageData, List<TrackItem>) -> Unit = { _, _ -> },
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val context = LocalContext.current
    val toastHost = LocalLiquidToastHost.current
    val scope = rememberCoroutineScope()

    fun notifyToast(msg: String) {
        if (toastHost != null) toastHost.show(msg)
        else Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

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

    val isOnline = LocalIsOnline.current
    LaunchedEffect(uri, refreshSignal, isOnline) {
        if (refreshSignal == 0 || !isOnline) {
            val cached = MystifyNative.loadPlaylist(uri, useCache = true)
            if (cached.ok) playlist = cached
        }
        if (!isOnline) {
            if (playlist == null || !playlist!!.ok) {
                val offline = MystifyNative.getOfflinePlaylistTracks(uri)
                if (offline.ok) playlist = offline
            }
            loading = false
            refreshOfflineState(uri)
            return@LaunchedEffect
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
    val playableTrackCount = remember(baseTracks) {
        baseTracks.count {
            it.playable && (it.uri.startsWith("spotify:track:") || it.uri.startsWith("spotify:episode:"))
        }
    }
    val hasPendingSync = computeHasPendingOfflineSync(
        isOnline = isOnline,
        isDownloaded = offlineDownloaded,
        pinnedCount = offlinePinnedCount,
        offlineTotalCount = offlineTotalCount,
        playableTrackCount = playableTrackCount,
    )

    // Lazily backfill persistent offline covers for previously downloaded playlists when online.
    LaunchedEffect(uri, isOnline, offlineDownloaded, currentData?.tracks?.size) {
        val data = currentData ?: return@LaunchedEffect
        if (!isOnline || !offlineDownloaded) return@LaunchedEffect
        val artUrls = buildList {
            data.artUrl?.takeIf { it.isNotBlank() }?.let(::add)
            data.tracks.forEach { t -> t.artUrl?.takeIf { it.isNotBlank() }?.let(::add) }
        }
        if (artUrls.isNotEmpty()) {
            OfflineArtworkStore.prefetchUrls(context, artUrls)
        }
    }

    fun copyShareLink(targetUri: String) {
        val url = spotifyShareUrl(targetUri)
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText("Spotify Link", url))
        notifyToast(context.getString(R.string.p91_link_copied))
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
        LiquidGlassModal(
            onDismissRequest = { showSortDialog = false },
            title = {
                Text(
                    stringResource(R.string.p91_sort_order),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                )
            },
            buttons = {
                MystifyGlassButton(
                    label = stringResource(R.string.p91_done),
                    onClick = { showSortDialog = false },
                    style = GlassButtonStyle.Prominent,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val itemShape = if (isGlass) SquircleShape(12.dp) else RoundedCornerShape(12.dp)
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
                            .clip(itemShape)
                            .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.tone(0.05f))
                            .liquidPressFeedback(onClick = {
                                sortOption = cycleSortOption(sortOption, key)
                                showSortDialog = false
                            })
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
        }
    }

    if (showRemoveDialog && currentData != null) {
        LiquidGlassModal(
            onDismissRequest = { showRemoveDialog = false },
            title = {
                Text(
                    stringResource(R.string.p91_remove_download),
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
                        onClick = { showRemoveDialog = false },
                        style = GlassButtonStyle.Glass,
                        modifier = Modifier.weight(1f),
                    )
                    MystifyGlassButton(
                        label = stringResource(R.string.p91_remove_download),
                        onClick = {
                            showRemoveDialog = false
                            scope.launch {
                                MystifyNative.removeOfflinePlaylist(currentData.uri)
                                offlineDownloaded = false
                                offlinePinnedCount = 0
                                offlineTotalCount = 0
                                notifyToast(context.getString(R.string.p91_download_removed))
                                withContext(Dispatchers.IO) {
                                    runCatching {
                                        val remaining = MystifyNative.listOfflineDownloads()
                                        val keepUrls = mutableListOf<String>()
                                        remaining.playlists.forEach { pl ->
                                            val page = MystifyNative.getOfflinePlaylistTracks(pl.uri)
                                            if (page.ok) {
                                                page.artUrl?.takeIf { it.isNotBlank() }?.let(keepUrls::add)
                                                page.tracks.forEach { t -> t.artUrl?.takeIf { it.isNotBlank() }?.let(keepUrls::add) }
                                            }
                                        }
                                        OfflineArtworkStore.pruneOrphans(context, keepUrls)
                                    }
                                }
                            }
                        },
                        style = GlassButtonStyle.Tinted,
                        tintColor = colors.danger,
                        modifier = Modifier.weight(1.3f),
                    )
                }
            },
        ) {
            Text(
                stringResource(R.string.p91_remove_download_confirm, currentData.title),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
            )
        }
    }

    if (showMenu && currentData != null) {
        CollectionActionSheet(
            title = currentData.title,
            subtitle = "${baseTracks.size} · ${formatTotalDuration(currentData.totalMs)}",
            isDownloading = dlProgress.isActive,
            isPaused = dlProgress.isPaused,
            isDownloaded = offlineDownloaded,
            hasPendingSync = hasPendingSync,
            downloadFraction = dlProgress.fraction,
            downloadDone = dlProgress.done,
            downloadTotal = dlProgress.total,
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
                    notifyToast(context.getString(R.string.p91_queued_count, queued))
                }
            },
            onFindInList = { searchOpen = true },
            onOpenSort = { showSortDialog = true },
            onDownload = { onDownloadOffline(currentData) },
            onPauseDownload = {
                val uris = baseTracks.mapNotNull { it.uri.takeIf(String::isNotBlank) }
                OfflineDownloadWorker.pause(
                    context = context,
                    playlistUri = currentData.uri,
                    playlistTitle = currentData.title,
                    trackUris = uris,
                    done = dlProgress.done,
                    total = dlProgress.total.takeIf { it > 0 } ?: uris.size,
                )
                notifyToast(context.getString(R.string.p910_download_paused_toast))
            },
            onResumeDownload = {
                if (!OfflineDownloadWorker.resume(context, currentData.uri)) {
                    onDownloadOffline(currentData)
                } else {
                    notifyToast(context.getString(R.string.p910_download_resumed_toast))
                }
            },
            onCancelDownload = {
                OfflineDownloadWorker.cancel(context, currentData.uri)
                notifyToast(context.getString(R.string.p91_download_canceled))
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

    DetailTopWash(
        rawColor = currentData?.color,
        title = currentData?.title?.ifEmpty { titleHint } ?: titleHint,
        onBack = onBack,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 64.dp, bottom = bottomPadding),
        ) {
            val data = currentData
            if (loading && data == null) {
                item { LoadingSpinner() }
            } else if (data == null || !data.ok) {
                item {
                    ErrorMessage(
                        if (!isOnline) stringResource(R.string.error_offline_unavailable)
                        else LocalizedErrorMapper.localizeError(context, data?.error, isOnline),
                    )
                }
            } else {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (data.isLikedSongs && data.artUrl.isNullOrEmpty()) {
                            val likedShape = if (isGlass) SquircleShape(22.dp) else RoundedCornerShape(16.dp)
                            Box(
                                modifier = Modifier
                                    .size(180.dp)
                                    .clip(likedShape)
                                    .background(
                                    Brush.linearGradient(
                                        listOf(if (colors.isDynamicAccentActive) colors.secondaryAccent else Color(0xFF450AF5), colors.accent)
                                    )
                                )
                                    .mystifyCoverOutline(colors, likedShape),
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

                        // Action bar: 4-state Download ring, Play/Shuffle, 3-dot Menu
                        val isPlaylistActive = snapshot.contextUri == data.uri
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DownloadProgressRing(
                                isDownloading = dlProgress.isActive,
                                isPaused = dlProgress.isPaused,
                                isDownloaded = offlineDownloaded,
                                hasPendingSync = hasPendingSync,
                                progressFraction = dlProgress.fraction,
                                totalKnown = dlProgress.total > 0,
                                doneCount = dlProgress.done,
                                totalCount = dlProgress.total,
                                onClick = {
                                    when {
                                        dlProgress.isActive -> {
                                            val uris = baseTracks.mapNotNull { it.uri.takeIf(String::isNotBlank) }
                                            OfflineDownloadWorker.pause(
                                                context = context,
                                                playlistUri = data.uri,
                                                playlistTitle = data.title,
                                                trackUris = uris,
                                                done = dlProgress.done,
                                                total = dlProgress.total.takeIf { it > 0 } ?: uris.size,
                                            )
                                            notifyToast(context.getString(R.string.p910_download_paused_toast))
                                        }
                                        dlProgress.isPaused -> {
                                            if (!OfflineDownloadWorker.resume(context, data.uri)) {
                                                onDownloadOffline(data)
                                            } else {
                                                notifyToast(context.getString(R.string.p910_download_resumed_toast))
                                            }
                                        }
                                        offlineDownloaded && !hasPendingSync -> showRemoveDialog = true
                                        !isOnline && !offlineDownloaded -> notifyToast(context.getString(R.string.error_offline_unavailable))
                                        else -> onDownloadOffline(data)
                                    }
                                },
                            )
                            PlayShuffleButtons(
                                isPlaying = isPlaylistActive && snapshot.playing,
                                isShuffleActive = snapshot.shuffle,
                                onPlay = {
                                    if (isPlaylistActive) onTogglePlay()
                                    else onPlayContext(data.uri, data.title, 0, false)
                                },
                                onShuffle = {
                                    if (isPlaylistActive) onToggleShuffle()
                                    else onPlayContext(data.uri, data.title, 0, true)
                                },
                            )
                            MystifyIconButton(
                                icon = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.action_more),
                                onClick = { showMenu = true },
                                size = 46.dp,
                                iconSize = 22.dp,
                                floatingGlass = true,
                            )
                        }

                        // Live Download Progress Banner + Pause/Resume/Cancel
                        AnimatedVisibility(visible = dlProgress.isActive || dlProgress.isPaused) {
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                cornerRadius = 18.dp,
                                padding = 12.dp,
                                borderColor = (if (dlProgress.isPaused) colors.warning else colors.accent).copy(alpha = 0.4f),
                                material = GlassMaterialPreset.REGULAR,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        val completedPct = computeDownloadCompletedPercent(
                                            done = dlProgress.done,
                                            total = dlProgress.total,
                                            fraction = dlProgress.fraction,
                                        )
                                        Text(
                                            text = when {
                                                dlProgress.isPaused -> stringResource(
                                                    R.string.p910_download_paused_count,
                                                    dlProgress.done,
                                                    dlProgress.total,
                                                    completedPct,
                                                )
                                                dlProgress.total > 0 -> stringResource(
                                                    R.string.p910_downloading_count,
                                                    dlProgress.done,
                                                    dlProgress.total,
                                                    completedPct,
                                                )
                                                else -> stringResource(R.string.p91_downloading_preparing)
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.text,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = stringResource(
                                                if (dlProgress.isPaused) R.string.p910_resume_short else R.string.p910_pause_short
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (dlProgress.isPaused) colors.accent else colors.warning,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background((if (dlProgress.isPaused) colors.accent else colors.warning).copy(alpha = 0.16f))
                                                .clickable {
                                                    if (dlProgress.isPaused) {
                                                        if (!OfflineDownloadWorker.resume(context, data.uri)) {
                                                            onDownloadOffline(data)
                                                        } else {
                                                            notifyToast(context.getString(R.string.p910_download_resumed_toast))
                                                        }
                                                    } else {
                                                        val uris = baseTracks.mapNotNull { it.uri.takeIf(String::isNotBlank) }
                                                        OfflineDownloadWorker.pause(
                                                            context = context,
                                                            playlistUri = data.uri,
                                                            playlistTitle = data.title,
                                                            trackUris = uris,
                                                            done = dlProgress.done,
                                                            total = dlProgress.total.takeIf { it > 0 } ?: uris.size,
                                                        )
                                                        notifyToast(context.getString(R.string.p910_download_paused_toast))
                                                    }
                                                }
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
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
                                                    notifyToast(context.getString(R.string.p91_download_canceled))
                                                }
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { dlProgress.fraction },
                                        color = if (dlProgress.isPaused) colors.warning else colors.accent,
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
                                        text = stringResource(
                                            R.string.playlist_stats_summary,
                                            stats.uniqueArtists,
                                            stats.duplicates,
                                            formatDurationMs(stats.avgDurationMs),
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.text,
                                    )
                                    if (stats.topArtistName.isNotEmpty()) {
                                        Text(
                                            text = stringResource(
                                                R.string.playlist_top_artist,
                                                stats.topArtistName,
                                                stats.topArtistCount,
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.muted,
                                        )
                                    }
                                }
                            }
                        }

                        // Inline Search Filter Bar
                        AnimatedVisibility(visible = searchOpen) {
                            LiquidGlassTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = stringResource(R.string.p91_find_in_list),
                                leadingIcon = Icons.Rounded.Search,
                                trailingIcon = {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cancel),
                                        tint = colors.muted,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .liquidPressFeedback(onClick = {
                                                searchQuery = ""
                                                searchOpen = false
                                            }),
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                            )
                        }

                        // Multi-select batch action bar
                        AnimatedVisibility(visible = selectMode) {
                            val batchShape = if (isGlass) SquircleShape(14.dp) else RoundedCornerShape(14.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .clip(batchShape)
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
                                        Icons.Rounded.FavoriteBorder,
                                        contentDescription = stringResource(R.string.action_like),
                                        tint = colors.accent,
                                        modifier = Modifier.clickable(enabled = selectedUris.isNotEmpty()) {
                                            val uris = selectedUris.toList()
                                            scope.launch {
                                                val res = MystifyNative.setSaved(uris, true)
                                                if (res.ok) {
                                                    notifyToast(context.getString(R.string.p10_batch_saved_count, uris.size))
                                                } else {
                                                    notifyToast(
                                                        context.getString(
                                                            R.string.toast_action_failed,
                                                            LocalizedErrorMapper.localizeError(context, res.error, isOnline),
                                                        ),
                                                    )
                                                }
                                                selectMode = false
                                                selectedUris = emptySet()
                                            }
                                        },
                                    )
                                    Icon(
                                        Icons.Rounded.PlaylistAdd,
                                        contentDescription = stringResource(R.string.action_add_to_playlist),
                                        tint = colors.accent,
                                        modifier = Modifier.clickable(enabled = selectedUris.isNotEmpty()) {
                                            val uris = selectedUris.toList()
                                            selectMode = false
                                            selectedUris = emptySet()
                                            onBatchAddToPlaylist(uris)
                                        },
                                    )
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
                                                notifyToast(context.getString(R.string.p91_queued_count, n))
                                                selectMode = false
                                                selectedUris = emptySet()
                                            }
                                        },
                                    )
                                    val ownedPl = playlist?.takeIf { it.isOwned }
                                    if (ownedPl != null) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.p103_batch_remove_desc),
                                            tint = colors.danger,
                                            modifier = Modifier.clickable(enabled = selectedUris.isNotEmpty()) {
                                                val targets = visibleTracks.filter {
                                                    it.uri in selectedUris && !it.uid.isNullOrEmpty()
                                                }
                                                selectMode = false
                                                selectedUris = emptySet()
                                                if (targets.isNotEmpty()) {
                                                    onBatchRemoveTracks(ownedPl, targets)
                                                }
                                            },
                                        )
                                    }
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
                itemsIndexed(
                    items = visibleTracks,
                    key = { idx, t -> "${t.uid ?: t.uri}:$idx" },
                    contentType = { _, _ -> "track_row" },
                ) { index, track ->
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
    val context = LocalContext.current
    val isOnline = LocalIsOnline.current
    var artist by remember(uri) { mutableStateOf<ArtistPageData?>(null) }
    var loading by remember(uri) { mutableStateOf(true) }

    LaunchedEffect(uri, isOnline) {
        val cached = MystifyNative.loadArtist(uri, useCache = true)
        if (cached.ok) artist = cached
        if (isOnline) {
            val fresh = MystifyNative.loadArtist(uri, useCache = false)
            if (fresh.ok || artist == null) artist = fresh
        }
        loading = false
    }

    DetailTopWash(
        rawColor = artist?.color,
        title = artist?.name?.ifEmpty { titleHint } ?: titleHint,
        onBack = onBack,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 64.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val data = artist
            if (loading && data == null) {
                item { LoadingSpinner() }
            } else if (data == null || !data.ok) {
                item {
                    ErrorMessage(
                        if (!isOnline) stringResource(R.string.error_offline_unavailable)
                        else LocalizedErrorMapper.localizeError(context, data?.error, isOnline),
                    )
                }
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
                            MystifyGlassButton(
                                label = stringResource(if (isFollowing == true) R.string.following else R.string.follow),
                                onClick = { onToggleFollow(data.uri, data.name, !(isFollowing ?: false)) },
                                style = if (isFollowing == true) GlassButtonStyle.Tinted else GlassButtonStyle.Glass,
                                minHeight = 42.dp,
                            )
                            val isArtistActive = snapshot.contextUri == data.uri
                            PlayShuffleButtons(
                                isPlaying = isArtistActive && snapshot.playing,
                                isShuffleActive = snapshot.shuffle,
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
                    itemsIndexed(
                        items = data.topTracks,
                        key = { idx, t -> "${t.uri}:$idx" },
                        contentType = { _, _ -> "track_row" },
                    ) { index, track ->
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
    val context = LocalContext.current
    val isOnline = LocalIsOnline.current
    val scope = rememberCoroutineScope()
    var show by remember(uri) { mutableStateOf<ShowPageData?>(null) }
    var loading by remember(uri) { mutableStateOf(true) }
    var loadingMore by remember(uri) { mutableStateOf(false) }

    LaunchedEffect(uri, isOnline) {
        val cached = MystifyNative.loadShow(uri, offset = 0, limit = 30, useCache = true)
        if (cached.ok) show = cached
        if (isOnline) {
            val fresh = MystifyNative.loadShow(uri, offset = 0, limit = 30, useCache = false)
            if (fresh.ok || show == null) show = fresh
        }
        loading = false
    }

    DetailTopWash(
        rawColor = show?.color,
        title = show?.name?.ifEmpty { titleHint } ?: titleHint,
        onBack = onBack,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 64.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val data = show
            if (loading && data == null) {
                item { LoadingSpinner() }
            } else if (data == null || !data.ok) {
                item {
                    ErrorMessage(
                        if (!isOnline) stringResource(R.string.error_offline_unavailable)
                        else LocalizedErrorMapper.localizeError(context, data?.error, isOnline),
                    )
                }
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
                        val isShowActive = snapshot.contextUri == data.uri
                        DetailActionRow(
                            isSaved = isSaved,
                            isPlaying = isShowActive && snapshot.playing,
                            isShuffleActive = snapshot.shuffle,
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
                itemsIndexed(
                    items = data.tracks,
                    key = { idx, t -> "${t.uri}:$idx" },
                    contentType = { _, _ -> "episode_row" },
                ) { index, track ->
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
    val skin = LocalMystifySkin.current
    val density = LocalDensity.current
    val shape = remember(round, skin) {
        when {
            round -> CircleShape
            skin == MystifySkin.LIQUID_GLASS -> SquircleShape(18.dp)
            else -> RoundedCornerShape(10.dp)
        }
    }
    Box(
        modifier = Modifier
            .size(size)
            .liquidOuterShadow(
                shape = shape,
                shadowColor = colors.scrim,
                alpha = 0.36f,
                radiusPx = with(density) { 16.dp.toPx() },
                offsetYPx = with(density) { 8.dp.toPx() },
            )
            .clip(shape)
            .background(colors.raised)
            .mystifyCoverOutline(colors, shape),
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
    isPlaying: Boolean = false,
    isShuffleActive: Boolean = false,
    onSaveClick: (() -> Unit)?,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (onSaveClick != null) {
            MystifyGlassButton(
                label = stringResource(if (isSaved == true) R.string.saved else R.string.save),
                onClick = onSaveClick,
                style = if (isSaved == true) GlassButtonStyle.Tinted else GlassButtonStyle.Glass,
                leadingIcon = if (isSaved == true) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                minHeight = 42.dp,
            )
        }
        PlayShuffleButtons(
            isPlaying = isPlaying,
            isShuffleActive = isShuffleActive,
            onPlay = onPlay,
            onShuffle = onShuffle,
        )
    }
}

@Composable
private fun PlayShuffleButtons(
    isPlaying: Boolean = false,
    isShuffleActive: Boolean = false,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    MystifyIconButton(
        icon = Icons.Rounded.Shuffle,
        contentDescription = stringResource(R.string.action_shuffle),
        onClick = onShuffle,
        size = 46.dp,
        iconSize = 22.dp,
        active = isShuffleActive,
        isModeToggle = true,
        floatingGlass = true,
    )
    MystifyPlayButton(
        playing = isPlaying,
        size = 52.dp,
        onClick = onPlay,
    )
}

@Composable
private fun LoadingSpinner() {
    DetailPageGlassSkeleton()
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
