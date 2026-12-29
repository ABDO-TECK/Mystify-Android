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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.OfflineDownloadsList
import com.mystify.android.core.OfflinePlaylistSummary
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.core.TrackItem
import com.mystify.android.core.formatBytesReadable
import com.mystify.android.core.formatDurationMs
import com.mystify.android.playback.OfflineDownloadWorker
import com.mystify.android.playback.StatsCardRenderer
import com.mystify.android.ui.components.CatalogCardTile
import com.mystify.android.ui.components.LiquidGlassSurface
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
            item { Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = colors.accent) } }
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
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onPlayOfflinePlaylist(pl) },
                    padding = 12.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(10.dp))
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
                            Text(
                                "${pl.pinnedTracks}/${pl.totalTracks} tracks" + if (pl.isComplete) " · Ready" else " · Incomplete",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (pl.isComplete) Color(0xFF1ED760) else colors.muted,
                            )
                        }
                        if (!pl.isComplete) {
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
                                .background(Color(0xFFFF83AC).copy(alpha = 0.16f))
                                .clickable {
                                    scope.launch {
                                        MystifyNative.removeOfflinePlaylist(pl.uri)
                                        reload()
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = Color(0xFFFF83AC), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            P7HeaderBar(title = stringResource(R.string.p7_local_files), onBack = onBack)
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.accent)
                        .clickable(enabled = !scanning) { importFolderLauncher.launch(null) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = colors.ink, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.p7_import_folder), style = MaterialTheme.typography.labelLarge, color = colors.ink)
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.tone(0.10f))
                        .border(1.dp, colors.tone(0.16f), RoundedCornerShape(14.dp))
                        .clickable(enabled = !scanning) { importFilesLauncher.launch(arrayOf("audio/*")) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = colors.text, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.p7_import_files), style = MaterialTheme.typography.labelLarge, color = colors.text)
                    }
                }
            }
        }

        if (scanning) {
            item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = colors.accent) } }
        } else if (tracks.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.p7_local_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.muted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
                )
            }
        } else {
            itemsIndexed(tracks, key = { idx, t -> "${t.uri}:$idx" }) { index, track ->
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

@Composable
fun QuickDiscoverScreen(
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
            val res = MystifyNative.loadQuickDiscover("")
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
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = colors.accent) }
        } else if (current == null) {
            Box(Modifier.weight(1f).padding(24.dp), contentAlignment = Alignment.Center) {
                Text(error ?: stringResource(R.string.p7_discover_empty), style = MaterialTheme.typography.bodyLarge, color = colors.muted, textAlign = TextAlign.Center)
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
                    tint = Color(0xFFFF83AC),
                    bg = Color(0xFFFF83AC).copy(alpha = 0.16f),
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
                        OutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            placeholder = { Text(stringResource(R.string.p7_ai_dj_hint)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = colors.tone(0.16f),
                                focusedTextColor = colors.text,
                                unfocusedTextColor = colors.text,
                            ),
                            shape = RoundedCornerShape(12.dp),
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
                Text(
                    text = if (res.ok) res.message else res.error.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (res.ok) colors.accent else Color(0xFFFF83AC),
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
            item { Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = colors.accent) } }
        } else if (items.isEmpty()) {
            item {
                Text(
                    text = error ?: stringResource(R.string.p7_friends_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (error != null) Color(0xFFFF83AC) else colors.muted,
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
                                        .background(Color(0xFF1ED760))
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
                                    color = if (item.playing) Color(0xFF1ED760) else colors.faint,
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
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color(0xFF1ED760), modifier = Modifier.size(18.dp))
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
            Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = colors.accent) }
        } else if (cards.isEmpty()) {
            Text(error ?: stringResource(R.string.p7_whats_new_empty), style = MaterialTheme.typography.bodyLarge, color = colors.muted, modifier = Modifier.padding(20.dp))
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
                    if (stats.totalPlays > 0) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .clickable(enabled = !sharing) {
                                    sharing = true
                                    scope.launch {
                                        val uri = StatsCardRenderer.renderAndGetUri(context, username, stats)
                                        if (uri != null) {
                                            StatsCardRenderer.shareFileUri(context, uri, "image/png", context.getString(R.string.p7_share_stats))
                                        } else {
                                            onShowMessage("Failed rendering stats card")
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

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatTile("${stats.totalPlays}", stringResource(R.string.p7_stat_plays), Modifier.weight(1f))
                StatTile("${stats.totalMinutes}m", stringResource(R.string.p7_stat_minutes), Modifier.weight(1f))
                StatTile("${stats.uniqueArtists}", stringResource(R.string.p7_stat_artists), Modifier.weight(1f))
            }
        }

        if (stats.topTracks.isNotEmpty()) {
            item {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    padding = 16.dp,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.p7_top_tracks), style = MaterialTheme.typography.titleMedium, color = colors.text)
                        stats.topTracks.forEachIndexed { idx, entry ->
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

        if (stats.recentEvents.isNotEmpty()) {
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
                        color = Color(0xFFFF83AC),
                        modifier = Modifier.clickable(onClick = onClearHistory),
                    )
                }
            }
            items(stats.recentEvents, key = { "${it.trackUri}:${it.playedAtMs}" }) { ev ->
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
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    val colors = LocalMystifyColors.current
    LiquidGlassSurface(modifier = modifier, padding = 14.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = colors.accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.muted, maxLines = 1)
        }
    }
}
