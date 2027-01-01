package com.mystify.android.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.mystify.android.core.computeDownloadCompletedPercent
import com.mystify.android.core.OfflineArtworkStore
import com.mystify.android.ui.components.DiscoverDeckGlassSkeleton
import com.mystify.android.ui.components.FriendsGlassSkeleton
import com.mystify.android.ui.components.MediaListGlassSkeleton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import coil.compose.AsyncImage
import com.mystify.android.R
import com.mystify.android.core.AiDjResult
import com.mystify.android.core.CatalogCard
import com.mystify.android.core.FriendActivityItem
import com.mystify.android.core.ListeningStatsSummary
import com.mystify.android.core.LocalIsOnline
import com.mystify.android.core.LocalizedErrorMapper
import com.mystify.android.core.LocalAlbumGroup
import com.mystify.android.core.LocalArtistGroup
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.OfflineDownloadsList
import com.mystify.android.core.OfflinePlaylistSummary
import com.mystify.android.core.PlayHistoryEvent
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.core.StatsRankDelta
import com.mystify.android.core.TrackItem
import com.mystify.android.core.buildLocalForYouMixes
import com.mystify.android.core.buildLocalMusicLibrary
import com.mystify.android.core.computeListeningCharts
import com.mystify.android.core.computeWeeklyRecap
import com.mystify.android.core.formatBytesReadable
import com.mystify.android.core.formatDurationMs
import com.mystify.android.playback.OfflineDownloadProgress
import com.mystify.android.playback.OfflineDownloadState
import com.mystify.android.playback.OfflineDownloadWorker
import com.mystify.android.playback.StatsCardRenderer
import com.mystify.android.ui.components.CatalogCardTile
import com.mystify.android.ui.components.GlassMaterialPreset
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.components.LiquidGlassTextField
import com.mystify.android.ui.components.MystifyIconButton
import com.mystify.android.ui.components.SquircleShape
import com.mystify.android.ui.components.TrackRowItem
import com.mystify.android.ui.theme.LocalMystifyColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
private fun P7HeaderBar(
    title: String,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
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
            size = 38.dp,
            iconSize = 20.dp,
            floatingGlass = true,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
fun OfflineDownloadsScreen(
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayOfflinePlaylist: (OfflinePlaylistSummary) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<OfflineDownloadsList?>(null) }
    var loading by remember { mutableStateOf(true) }

    fun reload() {
        scope.launch {
            loading = true
            list = MystifyNative.listOfflineDownloads()
            loading = false
        }
    }

    LaunchedEffect(Unit) { reload() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            P7HeaderBar(
                title = stringResource(R.string.p7_downloads),
                onBack = onBack,
                trailing = {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.tone(0.08f))
                            .clickable(onClick = ::reload),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.refresh), tint = colors.text, modifier = Modifier.size(18.dp))
                    }
                },
            )
        }

        val data = list
        if (data != null && data.ok) {
            item {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    padding = 14.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.p7_offline_storage), style = MaterialTheme.typography.bodyLarge, color = colors.text)
                        Text(formatBytesReadable(data.pinnedBytes), style = MaterialTheme.typography.labelLarge, color = colors.accent)
                    }
                }
            }
        }

        if (loading && data == null) {
            item { MediaListGlassSkeleton(rows = 5, showHeaderCard = true) }
        } else if (data == null || data.playlists.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.p7_downloads_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.muted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
                )
            }
        } else {
            items(data.playlists, key = { it.uri }) { pl ->
                val progressFlow = remember(pl.uri) {
                    OfflineDownloadWorker.observeDownloadProgress(context, pl.uri)
                }
                val dlProgress by progressFlow.collectAsState(initial = OfflineDownloadProgress())
                LaunchedEffect(dlProgress.state) {
                    if (dlProgress.state == OfflineDownloadState.SUCCEEDED ||
                        dlProgress.state == OfflineDownloadState.CANCELLED ||
                        dlProgress.state == OfflineDownloadState.FAILED
                    ) {
                        reload()
                    }
                }
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onPlayOfflinePlaylist(pl) },
                    padding = 12.dp,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(SquircleShape(10.dp))
                                    .background(colors.raised),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!pl.artUrl.isNullOrEmpty()) {
                                    AsyncImage(model = pl.artUrl, contentDescription = pl.title, contentScale = ContentScale.Crop, modifier = Modifier.size(54.dp))
                                } else {
                                    Icon(Icons.Rounded.DownloadDone, contentDescription = null, tint = colors.accent)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.title, style = MaterialTheme.typography.bodyLarge, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val statusText = when {
                                    dlProgress.isPaused ->
                                        stringResource(
                                            R.string.p910_download_paused_percent,
                                            computeDownloadCompletedPercent(dlProgress.done, dlProgress.total, dlProgress.fraction),
                                        )
                                    dlProgress.isActive && dlProgress.total > 0 ->
                                        stringResource(
                                            R.string.p910_downloading_percent,
                                            computeDownloadCompletedPercent(dlProgress.done, dlProgress.total, dlProgress.fraction),
                                        )
                                    dlProgress.isActive ->
                                        stringResource(R.string.p91_downloading_preparing)
                                    else ->
                                        stringResource(
                                            if (pl.isComplete) R.string.p917_offline_ready_count
                                            else R.string.p917_offline_incomplete_count,
                                            pl.pinnedTracks,
                                            pl.totalTracks,
                                        )
                                }
                                Text(
                                    statusText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = when {
                                        dlProgress.isPaused -> colors.warning
                                        dlProgress.isActive -> colors.accent
                                        pl.isComplete -> colors.success
                                        else -> colors.muted
                                    },
                                )
                            }
                            if (dlProgress.isActive) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(colors.warning.copy(alpha = 0.22f))
                                        .clickable {
                                            scope.launch {
                                                val saved = MystifyNative.saveOfflinePlaylist(pl.uri)
                                                val uris = if (saved.ok) saved.downloadUris else emptyList()
                                                OfflineDownloadWorker.pause(
                                                    context = context,
                                                    playlistUri = pl.uri,
                                                    playlistTitle = pl.title,
                                                    trackUris = uris,
                                                    done = dlProgress.done,
                                                    total = dlProgress.total,
                                                )
                                                onShowMessage(context.getString(R.string.p910_download_paused_toast))
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Pause,
                                        contentDescription = stringResource(R.string.p910_pause_download),
                                        tint = colors.warning,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(colors.danger.copy(alpha = 0.20f))
                                        .clickable {
                                            OfflineDownloadWorker.cancel(context, pl.uri)
                                            onShowMessage(context.getString(R.string.p91_download_canceled))
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Cancel,
                                        contentDescription = stringResource(R.string.p91_cancel_download),
                                        tint = colors.danger,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else if (dlProgress.isPaused) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent.copy(alpha = 0.24f))
                                        .clickable {
                                            val resumed = OfflineDownloadWorker.resume(context, pl.uri)
                                            if (!resumed) {
                                                scope.launch {
                                                    val saved = MystifyNative.saveOfflinePlaylist(pl.uri)
                                                    if (saved.ok && saved.downloadUris.isNotEmpty()) {
                                                        OfflineDownloadWorker.enqueue(context, saved.uri, saved.title, saved.downloadUris)
                                                    }
                                                }
                                            }
                                            onShowMessage(context.getString(R.string.p910_download_resumed_toast))
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(R.string.p910_resume_download),
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else if (!pl.isComplete) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent.copy(alpha = 0.2f))
                                        .clickable {
                                            scope.launch {
                                                val saved = MystifyNative.saveOfflinePlaylist(pl.uri)
                                                if (saved.ok && saved.downloadUris.isNotEmpty()) {
                                                    OfflineDownloadWorker.enqueue(context, saved.uri, saved.title, saved.downloadUris)
                                                    onShowMessage(context.getString(R.string.p7_download_started, saved.title))
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Sync", tint = colors.accent, modifier = Modifier.size(18.dp))
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(colors.danger.copy(alpha = 0.16f))
                                    .clickable {
                                        scope.launch {
                                            OfflineDownloadWorker.cancel(context, pl.uri)
                                            MystifyNative.removeOfflinePlaylist(pl.uri)
                                            runCatching {
                                                val remaining = MystifyNative.listOfflineDownloads()
                                                val keepUrls = mutableListOf<String>()
                                                remaining.playlists.forEach { item ->
                                                    val page = MystifyNative.getOfflinePlaylistTracks(item.uri)
                                                    if (page.ok) {
                                                        page.artUrl?.takeIf { it.isNotBlank() }?.let(keepUrls::add)
                                                        page.tracks.forEach { t -> t.artUrl?.takeIf { it.isNotBlank() }?.let(keepUrls::add) }
                                                    }
                                                }
                                                OfflineArtworkStore.pruneOrphans(context, keepUrls)
                                            }
                                            reload()
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = colors.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (dlProgress.isActive || dlProgress.isPaused) {
                            LinearProgressIndicator(
                                progress = { if (dlProgress.total > 0) dlProgress.fraction else 0f },
                                color = if (dlProgress.isPaused) colors.warning else colors.accent,
                                trackColor = colors.tone(0.14f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape),
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class LocalMusicTab(val labelRes: Int) {
    OVERVIEW(R.string.p91_local_tab_overview),
    FOR_YOU(R.string.p96_local_for_you),
    SONGS(R.string.filter_songs),
    ALBUMS(R.string.filter_albums),
    ARTISTS(R.string.filter_artists),
}

@Composable
fun LocalFilesScreen(
    snapshot: PlayerSnapshot,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayContext: (String, String, Int, Boolean) -> Unit,
    onTrackMore: (TrackItem) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localDir = remember { File(context.filesDir, "local_music").apply { mkdirs() } }

    var tracks by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var scanning by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(LocalMusicTab.OVERVIEW) }
    var foldersExpanded by remember { mutableStateOf(false) }
    var selectedAlbum by remember { mutableStateOf<LocalAlbumGroup?>(null) }
    var selectedArtist by remember { mutableStateOf<LocalArtistGroup?>(null) }

    val library = remember(tracks) { buildLocalMusicLibrary(tracks) }
    val forYouMixes = remember(library.songs) { buildLocalForYouMixes(library.songs) }

    fun scan() {
        scope.launch {
            scanning = true
            val res = MystifyNative.scanLocalFolders(listOf(localDir.absolutePath))
            if (res.ok) tracks = res.tracks
            scanning = false
        }
    }

    LaunchedEffect(Unit) { scan() }

    val audioExts = setOf("mp3", "flac", "ogg", "oga", "wav", "m4a", "aac")

    val importFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            scanning = true
            val copied = withContext(Dispatchers.IO) {
                var count = 0
                for (uri in uris) {
                    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                        ?: "track_${System.currentTimeMillis()}.mp3"
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (ext !in audioExts) continue
                    val target = File(localDir, name.replace(Regex("[^a-zA-Z0-9._() -]"), "_"))
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        }
                        count++
                    }
                }
                count
            }
            onShowMessage(context.getString(R.string.p7_imported_count, copied))
            scan()
        }
    }

    val importFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri == null) return@rememberLauncherForActivityResult
        scope.launch {
            scanning = true
            val copied = withContext(Dispatchers.IO) {
                var count = 0
                val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext 0
                val queue = ArrayDeque<DocumentFile>()
                queue.add(root)
                while (queue.isNotEmpty() && count < 200) {
                    val doc = queue.removeFirst()
                    if (doc.isDirectory) {
                        doc.listFiles().forEach { queue.add(it) }
                    } else if (doc.isFile) {
                        val name = doc.name ?: continue
                        val ext = name.substringAfterLast('.', "").lowercase()
                        if (ext !in audioExts) continue
                        val target = File(localDir, name.replace(Regex("[^a-zA-Z0-9._() -]"), "_"))
                        runCatching {
                            context.contentResolver.openInputStream(doc.uri)?.use { input ->
                                target.outputStream().use { output -> input.copyTo(output) }
                            }
                            count++
                        }
                    }
                }
                count
            }
            onShowMessage(context.getString(R.string.p7_imported_count, copied))
            scan()
        }
    }

    val trackIndexMap = remember(library.songs) {
        library.songs.mapIndexed { idx, t -> t.uri to idx }.toMap()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        P7HeaderBar(
            title = when {
                selectedAlbum != null -> selectedAlbum!!.name
                selectedArtist != null -> selectedArtist!!.name
                else -> stringResource(R.string.p7_local_files)
            },
            onBack = {
                when {
                    selectedAlbum != null -> selectedAlbum = null
                    selectedArtist != null -> selectedArtist = null
                    else -> onBack()
                }
            },
            trailing = {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.tone(0.08f))
                        .clickable(enabled = !scanning, onClick = ::scan),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.refresh), tint = colors.text, modifier = Modifier.size(18.dp))
                }
            },
        )

        if (selectedAlbum == null && selectedArtist == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LocalMusicTab.entries.forEach { tab ->
                    FacetPill(
                        label = stringResource(tab.labelRes),
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                    )
                }
            }
        }

        if (scanning && tracks.isEmpty()) {
            MediaListGlassSkeleton(rows = 6, showHeaderCard = false)
        } else if (selectedAlbum != null) {
            val album = selectedAlbum!!
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item {
                    LiquidGlassSurface(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(album.name, style = MaterialTheme.typography.titleMedium, color = colors.text)
                            Text(
                                "${album.artist} · ${album.tracks.size} · ${formatDurationMs(album.totalDurationMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        }
                    }
                }
                items(album.tracks, key = { "alb_t:${it.uri}" }) { track ->
                    val idx = trackIndexMap[track.uri] ?: 0
                    TrackRowItem(
                        track = track,
                        isCurrent = snapshot.nowPlaying?.uri == track.uri,
                        onClick = { onPlayContext("mystify:local:files", album.name, idx, false) },
                        onMoreClick = { onTrackMore(track) },
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                }
            }
        } else if (selectedArtist != null) {
            val artist = selectedArtist!!
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item {
                    LiquidGlassSurface(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(artist.name, style = MaterialTheme.typography.titleMedium, color = colors.text)
                            Text(
                                stringResource(R.string.local_artist_counts, artist.tracks.size, artist.albumCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        }
                    }
                }
                items(artist.tracks, key = { "art_t:${it.uri}" }) { track ->
                    val idx = trackIndexMap[track.uri] ?: 0
                    TrackRowItem(
                        track = track,
                        isCurrent = snapshot.nowPlaying?.uri == track.uri,
                        onClick = { onPlayContext("mystify:local:files", artist.name, idx, false) },
                        onMoreClick = { onTrackMore(track) },
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                }
            }
        } else {
            when (activeTab) {
                LocalMusicTab.FOR_YOU -> {
                    if (forYouMixes.isEmpty()) {
                        Text(stringResource(R.string.p7_local_empty), style = MaterialTheme.typography.bodyLarge, color = colors.muted, modifier = Modifier.padding(20.dp))
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(forYouMixes, key = { "loc_mix:${it.id}" }) { mix ->
                                val startIdx = mix.tracks.firstOrNull()?.uri?.let { trackIndexMap[it] } ?: 0
                                LiquidGlassSurface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onPlayContext("mystify:local:files", mix.title, startIdx, mix.id == "all_mix")
                                        },
                                    material = GlassMaterialPreset.CLEAR,
                                    cornerRadius = 16.dp,
                                    padding = 10.dp,
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                                .clip(SquircleShape(12.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(colors.accent.copy(alpha = 0.42f), colors.raised)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (!mix.artUrl.isNullOrEmpty()) {
                                                AsyncImage(
                                                    model = mix.artUrl,
                                                    contentDescription = mix.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.accent, modifier = Modifier.size(34.dp))
                                            }
                                        }
                                        Text(mix.title, style = MaterialTheme.typography.bodyMedium, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(mix.subtitle, style = MaterialTheme.typography.labelSmall, color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
                LocalMusicTab.ALBUMS -> {
                    if (library.albums.isEmpty()) {
                        Text(stringResource(R.string.p7_local_empty), style = MaterialTheme.typography.bodyLarge, color = colors.muted, modifier = Modifier.padding(20.dp))
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(library.albums, key = { "loc_alb:${it.key}" }) { album ->
                                LiquidGlassSurface(
                                    modifier = Modifier.fillMaxWidth().clickable { selectedAlbum = album },
                                    material = GlassMaterialPreset.CLEAR,
                                    cornerRadius = 16.dp,
                                    padding = 10.dp,
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(SquircleShape(12.dp)).background(colors.raised),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (!album.artUrl.isNullOrEmpty()) {
                                                AsyncImage(model = album.artUrl, contentDescription = album.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                            } else {
                                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = colors.accent, modifier = Modifier.size(36.dp))
                                            }
                                        }
                                        Text(album.name, style = MaterialTheme.typography.bodyMedium, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${album.artist} · ${album.tracks.size}", style = MaterialTheme.typography.labelSmall, color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
                LocalMusicTab.ARTISTS -> {
                    if (library.artists.isEmpty()) {
                        Text(stringResource(R.string.p7_local_empty), style = MaterialTheme.typography.bodyLarge, color = colors.muted, modifier = Modifier.padding(20.dp))
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(library.artists, key = { "loc_art:${it.key}" }) { artist ->
                                LiquidGlassSurface(
                                    modifier = Modifier.fillMaxWidth().clickable { selectedArtist = artist },
                                    material = GlassMaterialPreset.CLEAR,
                                    cornerRadius = 16.dp,
                                    padding = 12.dp,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth(0.78f).aspectRatio(1f).clip(CircleShape).background(colors.raised),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (!artist.artUrl.isNullOrEmpty()) {
                                                AsyncImage(model = artist.artUrl, contentDescription = artist.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                            } else {
                                                Text(artist.name.take(1).uppercase(), style = MaterialTheme.typography.headlineMedium, color = colors.accent)
                                            }
                                        }
                                        Text(artist.name, style = MaterialTheme.typography.bodyMedium, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                                        Text(
                                            stringResource(R.string.local_artist_short, artist.tracks.size, artist.albumCount),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.muted,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                LocalMusicTab.SONGS -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (library.songs.isEmpty()) {
                            item {
                                Text(stringResource(R.string.p7_local_empty), style = MaterialTheme.typography.bodyLarge, color = colors.muted, modifier = Modifier.padding(20.dp))
                            }
                        } else {
                            itemsIndexed(library.songs, key = { idx, t -> "loc_s:${t.uri}:$idx" }) { index, track ->
                                TrackRowItem(
                                    track = track,
                                    isCurrent = snapshot.nowPlaying?.uri == track.uri,
                                    onClick = { onPlayContext("mystify:local:files", "Local Files", index, false) },
                                    onMoreClick = { onTrackMore(track) },
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                )
                            }
                        }
                    }
                }
                LocalMusicTab.OVERVIEW -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Stats summary strip
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                StatTile("${library.songs.size}", stringResource(R.string.filter_songs), Modifier.weight(1f))
                                StatTile("${library.albums.size}", stringResource(R.string.filter_albums), Modifier.weight(1f))
                                StatTile("${library.artists.size}", stringResource(R.string.filter_artists), Modifier.weight(1f))
                            }
                        }
                        // Collapsible Folders manager
                        item {
                            LiquidGlassSurface(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                padding = 12.dp,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable { foldersExpanded = !foldersExpanded },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                            Text(stringResource(R.string.p91_local_folders), style = MaterialTheme.typography.titleSmall, color = colors.text)
                                        }
                                        Icon(
                                            if (foldersExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = colors.muted,
                                        )
                                    }
                                    if (foldersExpanded || library.songs.isEmpty()) {
                                        Text(localDir.name, style = MaterialTheme.typography.labelSmall, color = colors.muted)
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(SquircleShape(12.dp))
                                                    .background(colors.accent)
                                                    .clickable(enabled = !scanning) { importFolderLauncher.launch(null) }
                                                    .padding(vertical = 10.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = colors.ink, modifier = Modifier.size(16.dp))
                                                    Text(stringResource(R.string.p7_import_folder), style = MaterialTheme.typography.labelLarge, color = colors.ink)
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(SquircleShape(12.dp))
                                                    .background(colors.tone(0.10f))
                                                    .border(1.dp, colors.tone(0.16f), SquircleShape(12.dp))
                                                    .clickable(enabled = !scanning) { importFilesLauncher.launch(arrayOf("audio/*")) }
                                                    .padding(vertical = 10.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = colors.text, modifier = Modifier.size(16.dp))
                                                    Text(stringResource(R.string.p7_import_files), style = MaterialTheme.typography.labelLarge, color = colors.text)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (library.songs.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.p7_local_empty),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.muted,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                                )
                            }
                        } else {
                            itemsIndexed(library.songs.take(30), key = { idx, t -> "loc_ov:${t.uri}:$idx" }) { index, track ->
                                TrackRowItem(
                                    track = track,
                                    isCurrent = snapshot.nowPlaying?.uri == track.uri,
                                    onClick = { onPlayContext("mystify:local:files", "Local Files", index, false) },
                                    onMoreClick = { onTrackMore(track) },
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickDiscoverScreen(
    seedUri: String = "",
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayTrack: (TrackItem) -> Unit,
    onQueueTrack: (TrackItem) -> Unit,
    onLikeTrack: (TrackItem) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val scope = rememberCoroutineScope()
    var deck by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var title by remember { mutableStateOf("Quick Discover") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun loadMore() {
        scope.launch {
            loading = true
            error = null
            val res = MystifyNative.loadQuickDiscover(seedUri)
            if (res.ok) {
                title = res.title
                deck = deck + res.tracks.filter { cand -> deck.none { it.uri == cand.uri } }
            } else {
                error = res.error
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadMore() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        P7HeaderBar(
            title = title,
            onBack = onBack,
            trailing = {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.tone(0.08f))
                        .clickable { loadMore() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.refresh), tint = colors.text, modifier = Modifier.size(18.dp))
                }
            },
        )

        val current = deck.firstOrNull()
        if (loading && current == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                DiscoverDeckGlassSkeleton()
            }
        } else if (current == null) {
            val ctx = LocalContext.current
            val online = LocalIsOnline.current
            Box(Modifier.weight(1f).padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (error != null) LocalizedErrorMapper.localizeError(ctx, error, online)
                    else stringResource(R.string.p7_discover_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Spacer(modifier = Modifier.weight(0.5f))
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                padding = 20.dp,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.raised)
                            .clickable { onPlayTrack(current) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!current.artUrl.isNullOrEmpty()) {
                            AsyncImage(model = current.artUrl, contentDescription = current.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Image(painter = painterResource(R.drawable.mystify_logo), contentDescription = null, modifier = Modifier.size(72.dp))
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(colors.playBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.action_play), tint = colors.playColor, modifier = Modifier.size(30.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(current.title, style = MaterialTheme.typography.headlineMedium, color = colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(current.artists, style = MaterialTheme.typography.bodyLarge, color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                DiscoverActionButton(
                    icon = Icons.Rounded.Close,
                    tint = colors.danger,
                    bg = colors.danger.copy(alpha = 0.16f),
                    size = 58.dp,
                ) {
                    deck = deck.drop(1)
                    if (deck.size < 3 && !loading) loadMore()
                }
                DiscoverActionButton(
                    icon = Icons.Rounded.QueueMusic,
                    tint = colors.text,
                    bg = colors.tone(0.12f),
                    size = 52.dp,
                ) {
                    onQueueTrack(current)
                    deck = deck.drop(1)
                    if (deck.size < 3 && !loading) loadMore()
                }
                DiscoverActionButton(
                    icon = Icons.Rounded.Favorite,
                    tint = colors.ink,
                    bg = colors.accent,
                    size = 58.dp,
                ) {
                    onLikeTrack(current)
                    deck = deck.drop(1)
                    if (deck.size < 3 && !loading) loadMore()
                }
            }
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun DiscoverActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bg: Color,
    size: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
    }
}

@Composable
fun AiDjScreen(
    snapshot: PlayerSnapshot,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onTrackMore: (TrackItem) -> Unit,
    onPlayTrack: (TrackItem) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var lastDj by remember { mutableStateOf<AiDjResult?>(null) }

    fun launchDj(query: String) {
        scope.launch {
            busy = true
            lastDj = MystifyNative.startAiDj(query)
            busy = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { P7HeaderBar(title = stringResource(R.string.p7_ai_dj), onBack = onBack) }
        item {
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                padding = 18.dp,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Color(0xFF1352F7), Color(0xFF43E89C)))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Spotify DJ", style = MaterialTheme.typography.titleMedium, color = colors.text)
                            Text(stringResource(R.string.p7_ai_dj_desc), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        LiquidGlassTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            placeholder = stringResource(R.string.p7_ai_dj_hint),
                            showClearButton = true,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .clickable(enabled = !busy) { launchDj(prompt) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (busy) CircularProgressIndicator(color = colors.ink, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            else Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, tint = colors.ink)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(colors.playBg)
                                .clickable(enabled = !busy) { launchDj("") }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(R.string.p7_ai_dj_start), style = MaterialTheme.typography.labelLarge, color = colors.playColor)
                        }
                        if (lastDj?.hasNext == true) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(colors.tone(0.12f))
                                    .clickable(enabled = !busy) {
                                        scope.launch {
                                            busy = true
                                            val next = MystifyNative.loadNextAiDj()
                                            if (next.ok) lastDj = next
                                            busy = false
                                        }
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(stringResource(R.string.p7_ai_dj_next), style = MaterialTheme.typography.labelLarge, color = colors.text)
                            }
                        }
                    }
                }
            }
        }

        lastDj?.let { res ->
            item {
                val ctx = LocalContext.current
                val online = LocalIsOnline.current
                Text(
                    text = if (res.ok) res.message else LocalizedErrorMapper.localizeError(ctx, res.error, online),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (res.ok) colors.accent else colors.danger,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            itemsIndexed(res.tracks, key = { idx, t -> "${t.uri}:$idx" }) { _, track ->
                TrackRowItem(
                    track = track,
                    isCurrent = snapshot.nowPlaying?.uri == track.uri,
                    onClick = { onPlayTrack(track) },
                    onMoreClick = { onTrackMore(track) },
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
            }
        }
    }
}

@Composable
fun FriendsActivityScreen(
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayTrackUri: (String) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<FriendActivityItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            val res = MystifyNative.loadFriends()
            if (res.ok) items = res.items else error = res.error
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            P7HeaderBar(
                title = stringResource(R.string.p7_friends),
                onBack = onBack,
                trailing = {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.tone(0.08f))
                            .clickable(onClick = ::load),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.refresh), tint = colors.text, modifier = Modifier.size(18.dp))
                    }
                },
            )
        }
        if (loading && items.isEmpty()) {
            item { FriendsGlassSkeleton(rows = 5) }
        } else if (items.isEmpty()) {
            item {
                val ctx = LocalContext.current
                val online = LocalIsOnline.current
                Text(
                    text = if (error != null) LocalizedErrorMapper.localizeError(ctx, error, online)
                    else stringResource(R.string.p7_friends_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (error != null) colors.danger else colors.muted,
                    modifier = Modifier.padding(20.dp),
                )
            }
        } else {
            items(items, key = { "${it.userUri}:${it.trackUri}:${it.timestampMs}" }) { item ->
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable(enabled = item.trackUri.isNotEmpty()) { onPlayTrackUri(item.trackUri) },
                    padding = 12.dp,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(modifier = Modifier.size(48.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(colors.raised),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (item.userAvatarUrl.isNotEmpty()) {
                                    AsyncImage(model = item.userAvatarUrl, contentDescription = item.userName, contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp))
                                } else {
                                    Text(item.userName.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = colors.text)
                                }
                            }
                            if (item.playing) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(colors.success)
                                        .border(2.dp, colors.bgBottom, CircleShape),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(item.userName, style = MaterialTheme.typography.bodyLarge, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(
                                    text = if (item.playing) stringResource(R.string.p7_listening_now) else item.ageLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.playing) colors.success else colors.faint,
                                )
                            }
                            Text(item.trackName, style = MaterialTheme.typography.bodyMedium, color = colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOfNotNull(item.artistName.takeIf { it.isNotEmpty() }, item.contextName.takeIf { it.isNotEmpty() }).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (item.playing) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = colors.success, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WhatsNewScreen(
    bottomPadding: Dp,
    onBack: () -> Unit,
    onOpenCard: (CatalogCard) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val scope = rememberCoroutineScope()
    var days by remember { mutableIntStateOf(60) }
    var cards by remember { mutableStateOf<List<CatalogCard>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(days) {
        loading = true
        error = null
        val res = MystifyNative.loadWhatsNew(days)
        if (res.ok) cards = res.cards else error = res.error
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        P7HeaderBar(title = stringResource(R.string.p7_whats_new), onBack = onBack)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(30, 60, 90).forEach { d ->
                FacetPill(label = "${d}d", selected = days == d, onClick = { days = d })
            }
        }
        if (loading && cards.isEmpty()) {
            MediaListGlassSkeleton(rows = 6, showHeaderCard = false)
        } else if (cards.isEmpty()) {
            val ctx = LocalContext.current
            val online = LocalIsOnline.current
            Text(
                if (error != null) LocalizedErrorMapper.localizeError(ctx, error, online)
                else stringResource(R.string.p7_whats_new_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.muted,
                modifier = Modifier.padding(20.dp),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = bottomPadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(cards, key = { it.uri }) { card ->
                    CatalogCardTile(card = card, onClick = { onOpenCard(card) }, width = 166.dp)
                }
            }
        }
    }
}

@Composable
fun ListeningStatsScreen(
    username: String,
    stats: ListeningStatsSummary,
    allEvents: List<PlayHistoryEvent> = emptyList(),
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayTrackUri: (String) -> Unit,
    onClearHistory: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    var weeklyMode by remember { mutableStateOf(allEvents.isNotEmpty()) }
    var weekOffset by remember { mutableIntStateOf(0) }
    var topLimit by remember { mutableIntStateOf(5) }

    val recap = remember(allEvents, weekOffset) {
        computeWeeklyRecap(allEvents, weekOffset = weekOffset)
    }
    val charts = remember(allEvents) { computeListeningCharts(allEvents) }
    val activeSummary = if (weeklyMode && allEvents.isNotEmpty()) recap.toSummary() else stats

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            P7HeaderBar(
                title = stringResource(R.string.p7_stats),
                onBack = onBack,
                trailing = {
                    if (activeSummary.totalPlays > 0) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .clickable(enabled = !sharing) {
                                    sharing = true
                                    scope.launch {
                                        val uri = StatsCardRenderer.renderAndGetUri(context, username, activeSummary)
                                        if (uri != null) {
                                            StatsCardRenderer.shareFileUri(context, uri, "image/png", context.getString(R.string.p7_share_stats))
                                        } else {
                                            onShowMessage(context.getString(R.string.error_generic_retry))
                                        }
                                        sharing = false
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.p7_share_stats), tint = colors.ink, modifier = Modifier.size(18.dp))
                        }
                    }
                },
            )
        }

        // Mode & week selector (Weekly Recaps vs All Time)
        if (allEvents.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FacetPill(
                        label = stringResource(R.string.p91_stats_weekly),
                        selected = weeklyMode,
                        onClick = { weeklyMode = true },
                    )
                    FacetPill(
                        label = stringResource(R.string.p91_stats_all_time),
                        selected = !weeklyMode,
                        onClick = { weeklyMode = false },
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (weeklyMode) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (recap.hasOlderWeek) colors.tone(0.10f) else colors.tone(0.03f))
                                .clickable(enabled = recap.hasOlderWeek) { weekOffset++ },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = if (recap.hasOlderWeek) colors.text else colors.faint, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = if (weekOffset == 0) stringResource(R.string.p91_stats_this_week) else stringResource(R.string.p91_stats_weeks_ago, weekOffset),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.muted,
                        )
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (weekOffset > 0) colors.tone(0.10f) else colors.tone(0.03f))
                                .clickable(enabled = weekOffset > 0) { weekOffset = (weekOffset - 1).coerceAtLeast(0) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = if (weekOffset > 0) colors.text else colors.faint, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatTile(
                    value = "${activeSummary.totalPlays}",
                    label = stringResource(R.string.p7_stat_plays),
                    deltaPct = if (weeklyMode && allEvents.isNotEmpty()) recap.playsDeltaPct else null,
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    value = "${activeSummary.totalMinutes}m",
                    label = stringResource(R.string.p7_stat_minutes),
                    deltaPct = if (weeklyMode && allEvents.isNotEmpty()) recap.minutesDeltaPct else null,
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    value = "${activeSummary.uniqueArtists}",
                    label = stringResource(R.string.p7_stat_artists),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Weekly Insights cards
        if (weeklyMode && allEvents.isNotEmpty() && recap.insights.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    recap.insights.forEach { insight ->
                        LiquidGlassSurface(
                            material = GlassMaterialPreset.CLEAR,
                            cornerRadius = 14.dp,
                            padding = 12.dp,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(insight.label, style = MaterialTheme.typography.labelSmall, color = colors.muted)
                                Text(insight.value, style = MaterialTheme.typography.titleSmall, color = colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(insight.detail, style = MaterialTheme.typography.labelSmall, color = colors.faint, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        if (allEvents.isNotEmpty() && charts.daily.isNotEmpty()) {
            item {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    padding = 16.dp,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.p96_daily_activity), style = MaterialTheme.typography.titleMedium, color = colors.text)
                            Text(
                                text = stringResource(R.string.p96_daily_avg, charts.dailyAverageMinutes.toInt()),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent,
                            )
                        }
                        val maxDaily = charts.daily.maxOfOrNull { it.minutes }?.coerceAtLeast(1L) ?: 1L
                        val avgFrac = (charts.dailyAverageMinutes / maxDaily.toFloat()).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp),
                        ) {
                            // Subtle average line across the daily activity bars.
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = (18 + (avgFrac * 72)).dp)
                                    .height(1.dp)
                                    .align(Alignment.BottomCenter)
                                    .background(colors.accent.copy(alpha = 0.45f)),
                            )
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                charts.daily.forEach { day ->
                                    val barFrac = (day.minutes.toFloat() / maxDaily.toFloat()).coerceIn(0f, 1f)
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Bottom,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 16.dp, height = (4 + barFrac * 72).dp)
                                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                                .background(
                                                    if (day.minutes > 0L) colors.accent.copy(alpha = 0.85f) else colors.tone(0.10f)
                                                ),
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(day.label, style = MaterialTheme.typography.labelSmall, color = colors.muted)
                                    }
                                }
                            }
                        }

                        // Time of Day proportional circles
                        Text(stringResource(R.string.p96_time_of_day), style = MaterialTheme.typography.titleSmall, color = colors.text)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            charts.timeOfDay.forEach { bucket ->
                                val labelRes = when (bucket.key) {
                                    "morning" -> R.string.p96_tod_morning
                                    "afternoon" -> R.string.p96_tod_afternoon
                                    "evening" -> R.string.p96_tod_evening
                                    else -> R.string.p96_tod_night
                                }
                                val circleSize = (22f + bucket.fraction * 30f).dp
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier.size(54.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(circleSize)
                                                .clip(CircleShape)
                                                .background(colors.accent.copy(alpha = 0.25f + bucket.fraction * 0.60f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("${bucket.plays}", style = MaterialTheme.typography.labelSmall, color = colors.text)
                                        }
                                    }
                                    Text(stringResource(labelRes), style = MaterialTheme.typography.labelSmall, color = colors.muted)
                                }
                            }
                        }

                        // Day of Week distribution bars
                        Text(stringResource(R.string.p96_day_of_week), style = MaterialTheme.typography.titleSmall, color = colors.text)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            charts.dayOfWeek.forEach { dow ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(dow.label, style = MaterialTheme.typography.labelSmall, color = colors.muted, modifier = Modifier.size(width = 30.dp, height = 16.dp))
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(8.dp)
                                            .clip(CircleShape)
                                            .background(colors.tone(0.08f)),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(dow.fraction.coerceIn(0f, 1f))
                                                .height(8.dp)
                                                .clip(CircleShape)
                                                .background(colors.accent.copy(alpha = 0.85f)),
                                        )
                                    }
                                    Text("${dow.plays}", style = MaterialTheme.typography.labelSmall, color = colors.faint, modifier = Modifier.size(width = 24.dp, height = 16.dp), textAlign = TextAlign.End)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeSummary.topTracks.isNotEmpty()) {
            item {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    padding = 16.dp,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.p7_top_tracks), style = MaterialTheme.typography.titleMedium, color = colors.text)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FacetPill(
                                    label = stringResource(R.string.p96_top_5),
                                    selected = topLimit == 5,
                                    onClick = { topLimit = 5 },
                                )
                                FacetPill(
                                    label = stringResource(R.string.p96_top_10),
                                    selected = topLimit == 10,
                                    onClick = { topLimit = 10 },
                                )
                            }
                        }
                        if (weeklyMode && allEvents.isNotEmpty()) {
                            recap.topTracks.take(topLimit).forEach { entry ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("${entry.rank}", style = MaterialTheme.typography.titleMedium, color = colors.accent)
                                    Column(Modifier.weight(1f)) {
                                        Text(entry.name, style = MaterialTheme.typography.bodyLarge, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(entry.subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    RankDeltaBadge(entry.deltaKind, entry.deltaSteps)
                                    Text("${entry.playCount}×", style = MaterialTheme.typography.labelLarge, color = colors.accent)
                                }
                            }
                        } else {
                            activeSummary.topTracks.take(topLimit).forEachIndexed { idx, entry ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("${idx + 1}", style = MaterialTheme.typography.titleMedium, color = colors.accent)
                                    Column(Modifier.weight(1f)) {
                                        Text(entry.name, style = MaterialTheme.typography.bodyLarge, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(entry.subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text("${entry.playCount}×", style = MaterialTheme.typography.labelLarge, color = colors.accent)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Past weeks summaries
        if (weeklyMode && allEvents.isNotEmpty() && recap.pastWeeks.size > 1) {
            item {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    padding = 14.dp,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.p91_stats_past_weeks), style = MaterialTheme.typography.titleSmall, color = colors.text)
                        recap.pastWeeks.forEach { bucket ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (bucket.weekOffset == weekOffset) colors.accent.copy(alpha = 0.14f) else Color.Transparent)
                                    .clickable { weekOffset = bucket.weekOffset }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (bucket.weekOffset == 0) stringResource(R.string.p91_stats_this_week) else stringResource(R.string.p91_stats_weeks_ago, bucket.weekOffset),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.text,
                                    )
                                    if (bucket.topTrack.isNotEmpty()) {
                                        Text(bucket.topTrack, style = MaterialTheme.typography.labelSmall, color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Text(
                                    stringResource(R.string.stats_plays_minutes_short, bucket.plays, bucket.minutes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accent,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeSummary.recentEvents.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.p7_recent_history), style = MaterialTheme.typography.titleMedium, color = colors.text)
                    Text(
                        text = stringResource(R.string.p7_clear_history),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.danger,
                        modifier = Modifier.clickable(onClick = onClearHistory),
                    )
                }
            }
            items(activeSummary.recentEvents, key = { "${it.trackUri}:${it.playedAtMs}" }) { ev ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlayTrackUri(ev.trackUri) }
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(ev.title, style = MaterialTheme.typography.bodyLarge, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(ev.artist, style = MaterialTheme.typography.bodyMedium, color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(formatDurationMs(ev.durationMs), style = MaterialTheme.typography.labelLarge, color = colors.faint)
                }
            }
        } else {
            item {
                Text(stringResource(R.string.p7_stats_empty), style = MaterialTheme.typography.bodyLarge, color = colors.muted, modifier = Modifier.padding(20.dp))
            }
        }
    }
}

@Composable
private fun RankDeltaBadge(kind: StatsRankDelta, steps: Int) {
    val colors = LocalMystifyColors.current
    when (kind) {
        StatsRankDelta.NEW -> Text(stringResource(R.string.stats_badge_new), style = MaterialTheme.typography.labelSmall, color = colors.success)
        StatsRankDelta.UP -> Text("+$steps", style = MaterialTheme.typography.labelSmall, color = colors.success)
        StatsRankDelta.DOWN -> Text("-$steps", style = MaterialTheme.typography.labelSmall, color = colors.danger)
        StatsRankDelta.SAME -> Unit
    }
}

@Composable
private fun StatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    deltaPct: Int? = null,
) {
    val colors = LocalMystifyColors.current
    LiquidGlassSurface(modifier = modifier, padding = 12.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = colors.accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.muted, maxLines = 1)
            if (deltaPct != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Icon(
                        imageVector = if (deltaPct >= 0) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,
                        contentDescription = null,
                        tint = if (deltaPct >= 0) colors.success else colors.danger,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "${if (deltaPct > 0) "+" else ""}$deltaPct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (deltaPct >= 0) colors.success else colors.danger,
                    )
                }
            }
        }
    }
}
