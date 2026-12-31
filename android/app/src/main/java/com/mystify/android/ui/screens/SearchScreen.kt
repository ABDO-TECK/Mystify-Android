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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import com.mystify.android.ui.components.GlassButtonStyle
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.components.LiquidGlassTextField
import com.mystify.android.ui.components.MystifyGlassButton
import com.mystify.android.ui.components.SearchGlassSkeleton
import com.mystify.android.ui.components.SquircleShape
import com.mystify.android.ui.components.TrackRowItem
import com.mystify.android.ui.theme.LocalMystifyColors
import kotlinx.coroutines.delay

enum class SearchFilter(val labelRes: Int) {
    ALL(R.string.filter_all),
    SONGS(R.string.filter_songs),
    ALBUMS(R.string.filter_albums),
    ARTISTS(R.string.filter_artists),
    PLAYLISTS(R.string.filter_playlists),
    SHOWS(R.string.filter_shows),
}

enum class SearchSectionKind {
    TOP_RESULT,
    SONGS,
    ARTISTS,
    ALBUMS,
    PLAYLISTS,
    SHOWS,
}

/**
 * Deterministic section ordering for Search results across all filter pills.
 */
fun visibleSearchSections(data: SearchPageData, filter: SearchFilter): List<SearchSectionKind> = buildList {
    when (filter) {
        SearchFilter.ALL -> {
            if (data.topTrack != null || data.topCard != null) add(SearchSectionKind.TOP_RESULT)
            if (data.tracks.isNotEmpty()) add(SearchSectionKind.SONGS)
            if (data.artists.isNotEmpty()) add(SearchSectionKind.ARTISTS)
            if (data.albums.isNotEmpty()) add(SearchSectionKind.ALBUMS)
            if (data.playlists.isNotEmpty()) add(SearchSectionKind.PLAYLISTS)
            if (data.podcasts.isNotEmpty()) add(SearchSectionKind.SHOWS)
        }
        SearchFilter.SONGS -> if (data.tracks.isNotEmpty()) add(SearchSectionKind.SONGS)
        SearchFilter.ARTISTS -> if (data.artists.isNotEmpty()) add(SearchSectionKind.ARTISTS)
        SearchFilter.ALBUMS -> if (data.albums.isNotEmpty()) add(SearchSectionKind.ALBUMS)
        SearchFilter.PLAYLISTS -> if (data.playlists.isNotEmpty()) add(SearchSectionKind.PLAYLISTS)
        SearchFilter.SHOWS -> if (data.podcasts.isNotEmpty()) add(SearchSectionKind.SHOWS)
    }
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
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SearchFilter.ALL) }
    var results by remember { mutableStateOf<SearchPageData?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var submitNonce by remember { mutableIntStateOf(0) }
    var lastSubmittedNonce by remember { mutableIntStateOf(0) }

    val detectedJamLink = remember(query) { JamLinkParser.extract(query) }

    fun dismissKeyboard() {
        keyboardController?.hide()
        focusManager.clearFocus()
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            dismissKeyboard()
        }
    }

    LaunchedEffect(query, submitNonce) {
        val q = query.trim()
        if (q.isEmpty() || detectedJamLink != null) {
            results = null
            error = null
            loading = false
            return@LaunchedEffect
        }
        val immediate = submitNonce != lastSubmittedNonce
        lastSubmittedNonce = submitNonce
        if (!immediate) {
            delay(450L)
        }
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
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(key = "search_header") {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = stringResource(R.string.nav_search),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.text,
                )
                Spacer(modifier = Modifier.height(12.dp))
                LiquidGlassTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = stringResource(R.string.search_placeholder),
                    leadingIcon = Icons.Rounded.Search,
                    showClearButton = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            dismissKeyboard()
                            if (query.trim().isNotEmpty()) {
                                submitNonce++
                            }
                        },
                    ),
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
                            onClick = {
                                dismissKeyboard()
                                filter = f
                            },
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
                        .clickable {
                            dismissKeyboard()
                            onOpenJamLink(detectedJamLink)
                        },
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
                        MystifyGlassButton(
                            label = stringResource(R.string.p91_jam_join),
                            onClick = {
                                dismissKeyboard()
                                onOpenJamLink(detectedJamLink)
                            },
                            style = GlassButtonStyle.Prominent,
                            minHeight = 36.dp,
                        )
                    }
                }
            }
        } else if (query.isBlank()) {
            item(key = "search_prompt") {
                Text(
                    text = stringResource(R.string.search_empty_prompt),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.muted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
                )
            }
        } else if (loading && results == null) {
            item(key = "search_glass_skeleton") {
                SearchGlassSkeleton()
            }
        } else if (!error.isNullOrEmpty() && results == null) {
            item(key = "search_error") {
                Text(
                    text = error!!,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.danger,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        } else if (results != null && results!!.isEmpty) {
            item(key = "search_no_results") {
                Text(
                    text = stringResource(R.string.search_no_results, query.trim()),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.muted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                )
            }
        } else if (results != null) {
            val data = results!!
            val sections = visibleSearchSections(data, filter)

            sections.forEach { sectionKind ->
                when (sectionKind) {
                    SearchSectionKind.TOP_RESULT -> item(key = "top_result") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.top_result),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.text,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                            TopResultCard(
                                topTrack = data.topTrack,
                                topCard = data.topCard,
                                onPlayTrack = {
                                    dismissKeyboard()
                                    onPlayTrack(it)
                                },
                                onOpenCard = {
                                    dismissKeyboard()
                                    onOpenCard(it)
                                },
                            )
                        }
                    }

                    SearchSectionKind.SONGS -> item(key = "songs_group_${filter.name}") {
                        val isAll = filter == SearchFilter.ALL
                        val tracksToShow = if (isAll) data.tracks.take(5) else data.tracks
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.filter_songs),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.text,
                                )
                                if (isAll && data.tracks.size > 5) {
                                    Text(
                                        text = stringResource(R.string.search_see_all),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.accent,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                dismissKeyboard()
                                                filter = SearchFilter.SONGS
                                            }
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            LiquidGlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                padding = 6.dp,
                            ) {
                                Column {
                                    tracksToShow.forEachIndexed { idx, track ->
                                        TrackRowItem(
                                            track = track,
                                            isCurrent = snapshot.nowPlaying?.uri == track.uri,
                                            onClick = {
                                                dismissKeyboard()
                                                onPlayTrack(track)
                                            },
                                            onMoreClick = {
                                                dismissKeyboard()
                                                onTrackMore(track)
                                            },
                                        )
                                        if (idx < tracksToShow.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                thickness = 0.6.dp,
                                                color = colors.tone(0.10f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SearchSectionKind.ARTISTS -> item(key = "artists_${filter.name}") {
                        SearchCardsSection(
                            title = stringResource(R.string.filter_artists),
                            cards = data.artists,
                            asGrid = filter == SearchFilter.ARTISTS,
                            onOpenCard = {
                                dismissKeyboard()
                                onOpenCard(it)
                            },
                        )
                    }

                    SearchSectionKind.ALBUMS -> item(key = "albums_${filter.name}") {
                        SearchCardsSection(
                            title = stringResource(R.string.filter_albums),
                            cards = data.albums,
                            asGrid = filter == SearchFilter.ALBUMS,
                            onOpenCard = {
                                dismissKeyboard()
                                onOpenCard(it)
                            },
                        )
                    }

                    SearchSectionKind.PLAYLISTS -> item(key = "playlists_${filter.name}") {
                        SearchCardsSection(
                            title = stringResource(R.string.filter_playlists),
                            cards = data.playlists,
                            asGrid = filter == SearchFilter.PLAYLISTS,
                            onOpenCard = {
                                dismissKeyboard()
                                onOpenCard(it)
                            },
                        )
                    }

                    SearchSectionKind.SHOWS -> item(key = "shows_${filter.name}") {
                        SearchCardsSection(
                            title = stringResource(R.string.filter_shows),
                            cards = data.podcasts,
                            asGrid = filter == SearchFilter.SHOWS,
                            onOpenCard = {
                                dismissKeyboard()
                                onOpenCard(it)
                            },
                        )
                    }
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
) {
    val colors = LocalMystifyColors.current
    val title = topTrack?.title ?: topCard?.title.orEmpty()
    val subtitle = topTrack?.artists ?: topCard?.subtitle.orEmpty()
    val artUrl = topTrack?.artUrl ?: topCard?.artUrl
    val round = topCard?.round == true || topCard?.kind == "artist"
    val badgeRes = when {
        topTrack != null || topCard?.kind == "track" -> R.string.filter_songs
        topCard?.kind == "artist" -> R.string.filter_artists
        topCard?.kind == "album" -> R.string.filter_albums
        topCard?.kind == "playlist" -> R.string.filter_playlists
        else -> R.string.top_result
    }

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
                    .size(76.dp)
                    .clip(if (round) CircleShape else SquircleShape(14.dp))
                    .background(colors.raised),
                contentAlignment = Alignment.Center,
            ) {
                if (!artUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = artUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(76.dp),
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.mystify_logo),
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.accent.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = stringResource(badgeRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accent,
                        maxLines = 1,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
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
private fun SearchCardsSection(
    title: String,
    cards: List<CatalogCard>,
    asGrid: Boolean,
    onOpenCard: (CatalogCard) -> Unit,
) {
    val colors = LocalMystifyColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.text,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        when {
            asGrid || cards.size == 2 -> {
                val rows = remember(cards) { cards.chunked(2) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { card ->
                                SearchGridCard(
                                    card = card,
                                    onClick = { onOpenCard(card) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            cards.size == 1 -> {
                val card = cards.first()
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    TopResultCard(
                        topTrack = card.track,
                        topCard = card,
                        onPlayTrack = { onOpenCard(card) },
                        onOpenCard = onOpenCard,
                    )
                }
            }
            else -> {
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
    }
}

@Composable
private fun SearchGridCard(
    card: CatalogCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMystifyColors.current
    val cardShape = remember { SquircleShape(18.dp) }
    val isRound = card.round || card.kind == "artist"
    val artShape = remember(isRound) { if (isRound) CircleShape else SquircleShape(13.dp) }

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(colors.tone(if (colors.isLight) 0.55f else 0.06f))
            .border(0.8.dp, colors.tone(0.14f), cardShape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(artShape)
                .background(colors.raised),
            contentAlignment = Alignment.Center,
        ) {
            if (!card.artUrl.isNullOrEmpty()) {
                AsyncImage(
                    model = card.artUrl,
                    contentDescription = card.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.mystify_logo),
                    contentDescription = null,
                    modifier = Modifier.size(38.dp),
                )
            }
        }
        Text(
            text = card.title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (card.subtitle.isNotEmpty()) {
            Text(
                text = card.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
