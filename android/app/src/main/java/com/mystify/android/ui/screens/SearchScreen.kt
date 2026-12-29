package com.mystify.android.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mystify.android.R
import com.mystify.android.core.CatalogCard
import com.mystify.android.core.JamLinkParser
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.core.SearchPageData
import com.mystify.android.core.TrackItem
import com.mystify.android.ui.components.CatalogCardTile
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.components.TrackRowItem
import com.mystify.android.ui.theme.LocalMystifyColors
import kotlinx.coroutines.delay

private enum class SearchFilter(val labelRes: Int) {
    ALL(R.string.filter_all),
    SONGS(R.string.filter_songs),
    ALBUMS(R.string.filter_albums),
    ARTISTS(R.string.filter_artists),
    PLAYLISTS(R.string.filter_playlists),
    SHOWS(R.string.filter_shows),
}

@Composable
fun SearchScreen(
    snapshot: PlayerSnapshot,
    bottomPadding: Dp,
    onPlayTrack: (TrackItem) -> Unit,
    onTrackMore: (TrackItem) -> Unit,
    onOpenCard: (CatalogCard) -> Unit,
    onOpenJamLink: (String) -> Unit = {},
) {
    val colors = LocalMystifyColors.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SearchFilter.ALL) }
    var results by remember { mutableStateOf<SearchPageData?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val detectedJamLink = remember(query) { JamLinkParser.extract(query) }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.isEmpty() || detectedJamLink != null) {
            results = null
            error = null
            loading = false
            return@LaunchedEffect
        }
        delay(450L)
        loading = true
        error = null
        val res = MystifyNative.search(q)
        if (res.ok) {
            results = res
        } else {
            error = res.error
        }
        loading = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = stringResource(R.string.nav_search),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.text,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.search_placeholder)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.muted) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cancel),
                                tint = colors.muted,
                                modifier = Modifier.clickable { query = "" },
                            )
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.tone(0.16f),
                        focusedTextColor = colors.text,
                        unfocusedTextColor = colors.text,
                        cursorColor = colors.accent,
                        focusedContainerColor = colors.tone(0.06f),
                        unfocusedContainerColor = colors.tone(0.04f),
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SearchFilter.entries.forEach { f ->
                        FacetPill(
                            label = stringResource(f.labelRes),
                            selected = filter == f,
                            onClick = { filter = f },
                        )
                    }
                }
            }
        }

        if (detectedJamLink != null) {
            item(key = "jam_link_banner") {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clickable { onOpenJamLink(detectedJamLink) },
                    padding = 16.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(colors.accent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, tint = colors.accent)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.p91_jam_detected_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.text,
                            )
                            Text(
                                text = stringResource(R.string.p91_jam_detected_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.accent)
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.p91_jam_join),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.ink,
                            )
                        }
                    }
                }
            }
        } else if (query.isBlank()) {
            item {
                Text(
                    text = stringResource(R.string.search_empty_prompt),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.muted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
                )
            }
        } else if (loading && results == null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 56.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = colors.accent)
                }
            }
        } else if (!error.isNullOrEmpty() && results == null) {
            item {
                Text(
                    text = error!!,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFFFF83AC),
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        } else if (results != null && results!!.isEmpty) {
            item {
                Text(
                    text = stringResource(R.string.search_no_results, query.trim()),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.muted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                )
            }
        } else if (results != null) {
            val data = results!!
            if (filter == SearchFilter.ALL && (data.topTrack != null || data.topCard != null)) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Text(
                            text = stringResource(R.string.top_result),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TopResultCard(
                            topTrack = data.topTrack,
                            topCard = data.topCard,
                            onPlayTrack = onPlayTrack,
                            onOpenCard = onOpenCard,
                        )
                    }
                }
            }

            if ((filter == SearchFilter.ALL || filter == SearchFilter.SONGS) && data.tracks.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.filter_songs),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
                val tracksToShow = if (filter == SearchFilter.ALL) data.tracks.take(8) else data.tracks
                items(tracksToShow, key = { "search:${it.uri}" }) { track ->
                    TrackRowItem(
                        track = track,
                        isCurrent = snapshot.nowPlaying?.uri == track.uri,
                        onClick = { onPlayTrack(track) },
                        onMoreClick = { onTrackMore(track) },
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                }
            }

            if ((filter == SearchFilter.ALL || filter == SearchFilter.ARTISTS) && data.artists.isNotEmpty()) {
                item {
                    SearchCardShelf(
                        title = stringResource(R.string.filter_artists),
                        cards = data.artists,
                        onOpenCard = onOpenCard,
                    )
                }
            }

            if ((filter == SearchFilter.ALL || filter == SearchFilter.ALBUMS) && data.albums.isNotEmpty()) {
                item {
                    SearchCardShelf(
                        title = stringResource(R.string.filter_albums),
                        cards = data.albums,
                        onOpenCard = onOpenCard,
                    )
                }
            }

            if ((filter == SearchFilter.ALL || filter == SearchFilter.PLAYLISTS) && data.playlists.isNotEmpty()) {
                item {
                    SearchCardShelf(
                        title = stringResource(R.string.filter_playlists),
                        cards = data.playlists,
                        onOpenCard = onOpenCard,
                    )
                }
            }

            if ((filter == SearchFilter.ALL || filter == SearchFilter.SHOWS) && data.podcasts.isNotEmpty()) {
                item {
                    SearchCardShelf(
                        title = stringResource(R.string.filter_shows),
                        cards = data.podcasts,
                        onOpenCard = onOpenCard,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopResultCard(
    topTrack: TrackItem?,
    topCard: CatalogCard?,
    onPlayTrack: (TrackItem) -> Unit,
    onOpenCard: (CatalogCard) -> Unit,
    onOpenJamLink: (String) -> Unit = {},
) {
    val colors = LocalMystifyColors.current
    val title = topTrack?.title ?: topCard?.title.orEmpty()
    val subtitle = topTrack?.artists ?: topCard?.subtitle.orEmpty()
    val artUrl = topTrack?.artUrl ?: topCard?.artUrl
    val round = topCard?.round == true || topCard?.kind == "artist"

    LiquidGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (topTrack != null) onPlayTrack(topTrack) else if (topCard != null) onOpenCard(topCard)
            },
        padding = 16.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(if (round) CircleShape else RoundedCornerShape(12.dp))
                    .background(colors.raised),
                contentAlignment = Alignment.Center,
            ) {
                if (!artUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = artUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(72.dp),
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.mystify_logo),
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (topTrack != null || topCard?.kind == "track") {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.playBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.action_play), tint = colors.playColor)
                }
            }
        }
    }
}

@Composable
private fun SearchCardShelf(
    title: String,
    cards: List<CatalogCard>,
    onOpenCard: (CatalogCard) -> Unit,
    onOpenJamLink: (String) -> Unit = {},
) {
    val colors = LocalMystifyColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.text,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(cards, key = { "${title}:${it.uri}" }) { card ->
                CatalogCardTile(card = card, onClick = { onOpenCard(card) })
            }
        }
    }
}
