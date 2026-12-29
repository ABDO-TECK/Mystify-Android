package com.mystify.android.ui.screens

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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.mystify.android.core.ShowPageData
import com.mystify.android.core.TrackItem
import com.mystify.android.core.formatCompactCount
import com.mystify.android.core.formatDurationMs
import com.mystify.android.core.formatTotalDuration
import com.mystify.android.ui.components.CatalogCardTile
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
) {
    val colors = LocalMystifyColors.current
    var playlist by remember(uri) { mutableStateOf<PlaylistPageData?>(null) }
    var loading by remember(uri) { mutableStateOf(true) }

    LaunchedEffect(uri, refreshSignal) {
        if (refreshSignal == 0) {
            val cached = MystifyNative.loadPlaylist(uri, useCache = true)
            if (cached.ok) playlist = cached
        }
        val fresh = MystifyNative.loadPlaylist(uri, useCache = false)
        if (fresh.ok || playlist == null) playlist = fresh
        loading = false
    }

    DetailTopWash(rawColor = playlist?.color) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            item {
                BackHeaderBar(title = playlist?.title?.ifEmpty { titleHint } ?: titleHint, onBack = onBack)
            }
            val data = playlist
            if (loading && data == null) {
                item { LoadingSpinner() }
            } else if (data == null || !data.ok) {
                item { ErrorMessage(data?.error ?: "Failed loading playlist") }
            } else {
                val visibleTracks = data.tracks.filter { t ->
                    t.uid == null || t.uid !in removedUids
                }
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
                                    .clip(RoundedCornerShape(18.dp))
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
                            append("${visibleTracks.size}")
                            if (data.totalMs > 0) {
                                append(" · ")
                                append(formatTotalDuration(data.totalMs))
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(meta, style = MaterialTheme.typography.bodyMedium, color = colors.faint)
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(colors.tone(0.10f))
                                    .clickable { onDownloadOffline(data) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DownloadForOffline,
                                    contentDescription = stringResource(R.string.p7_download_offline),
                                    tint = colors.accent,
                                )
                            }
                            PlayShuffleButtons(
                                onPlay = { onPlayContext(data.uri, data.title, 0, false) },
                                onShuffle = { onPlayContext(data.uri, data.title, 0, true) },
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
                itemsIndexed(visibleTracks, key = { idx, t -> "${t.uid ?: t.uri}:$idx" }) { index, track ->
                    TrackRowItem(
                        track = track,
                        isCurrent = snapshot.nowPlaying?.uri == track.uri,
                        onClick = { onPlayContext(data.uri, data.title, index, false) },
                        onMoreClick = { onTrackMore(track, data) },
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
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
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = Color(0xFFFF83AC),
        modifier = Modifier.padding(20.dp),
    )
}
