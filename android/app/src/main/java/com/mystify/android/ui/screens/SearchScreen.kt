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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Spa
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import coil.request.ImageRequest
import coil.size.Precision
import com.mystify.android.R
import com.mystify.android.core.CatalogCard
import com.mystify.android.core.HomePageData
import com.mystify.android.core.JamLinkParser
import com.mystify.android.core.LocalIsOnline
import com.mystify.android.core.LocalizedErrorMapper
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
import com.mystify.android.ui.theme.withArabicScriptFallback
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

/**
 * Vibrant Spotify-style browse categories shown on Search before the user types a query.
 */
data class SearchBrowseCategory(
    val id: String,
    val labelRes: Int,
    val query: String,
    val targetFilter: SearchFilter,
    val colorStart: Long,
    val colorEnd: Long,
    val icon: ImageVector,
)

val SEARCH_BROWSE_CATEGORIES: List<SearchBrowseCategory> = listOf(
    SearchBrowseCategory("music", R.string.search_cat_music, "Top Hits", SearchFilter.ALL, 0xFFE91E63L, 0xFFAD1457L, Icons.Rounded.MusicNote),
    SearchBrowseCategory("podcasts", R.string.search_cat_podcasts, "Podcast", SearchFilter.SHOWS, 0xFF00897BL, 0xFF004D40L, Icons.Rounded.Podcasts),
    SearchBrowseCategory("arabic", R.string.search_cat_arabic, "Arabic Hits", SearchFilter.ALL, 0xFF1E88E5L, 0xFF0D47A1L, Icons.Rounded.GraphicEq),
    SearchBrowseCategory("pop", R.string.search_cat_pop, "Pop", SearchFilter.ALL, 0xFF8E24AAL, 0xFF4A148CL, Icons.Rounded.AutoAwesome),
    SearchBrowseCategory("hiphop", R.string.search_cat_hiphop, "Hip Hop", SearchFilter.ALL, 0xFFF4511EL, 0xFFBF360CL, Icons.Rounded.Headphones),
    SearchBrowseCategory("chill", R.string.search_cat_chill, "Chill", SearchFilter.ALL, 0xFF00ACC1L, 0xFF006064L, Icons.Rounded.Spa),
    SearchBrowseCategory("workout", R.string.search_cat_workout, "Workout", SearchFilter.ALL, 0xFFD32F2FL, 0xFF8E0000L, Icons.Rounded.FitnessCenter),
    SearchBrowseCategory("focus", R.string.search_cat_focus, "Focus", SearchFilter.ALL, 0xFF43A047L, 0xFF1B5E20L, Icons.Rounded.SelfImprovement),
)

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
    val isOnline = LocalIsOnline.current
    val context = LocalContext.current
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
    var discoverData by remember { mutableStateOf<HomePageData?>(null) }

    val detectedJamLink = remember(query) { JamLinkParser.extract(query) }

    LaunchedEffect(isOnline) {
        if (!isOnline) return@LaunchedEffect
        val cached = MystifyNative.loadHome(facet = "", useCache = true)
        if (cached.ok && cached.sections.isNotEmpty()) {
            discoverData = cached
        } else {
            val fresh = MystifyNative.loadHome(facet = "", useCache = false)
            if (fresh.ok && fresh.sections.isNotEmpty()) {
                discoverData = fresh
            }
        }
    }

    val discoverCards = remember(discoverData) {
        discoverData?.sections.orEmpty()
            .flatMap { it.cards }
            .filter { !it.artUrl.isNullOrEmpty() }
            .distinctBy { it.uri }
    }
    val featuredPortraitCards = remember(discoverCards) { discoverCards.take(10) }
    val exploreShelfCards = remember(discoverCards) { discoverCards.drop(10).take(12).ifEmpty { discoverCards.take(8) } }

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
        if (!isOnline) {
            results = null
            error = null
            loading = false
            return@LaunchedEffect
        }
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
                if (query.isNotBlank()) {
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
            item(key = "search_browse_categories") {
                val categoryRows = remember { SEARCH_BROWSE_CATEGORIES.chunked(2) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    categoryRows.forEachIndexed { rowIdx, pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEachIndexed { colIdx, cat ->
                                val previewArt = discoverCards.getOrNull((rowIdx * 2 + colIdx) % maxOf(1, discoverCards.size))?.artUrl
                                SearchCategoryTile(
                                    category = cat,
                                    artUrl = previewArt,
                                    onClick = {
                                        dismissKeyboard()
                                        filter = cat.targetFilter
                                        query = cat.query
                                        submitNonce++
                                    },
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

            if (featuredPortraitCards.isNotEmpty()) {
                item(key = "search_discover_playlists") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.search_discover_playlists),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.text,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(featuredPortraitCards, key = { "dp_${it.uri}" }) { card ->
                                val accentHex = SEARCH_BROWSE_CATEGORIES[
                                    kotlin.math.abs(card.uri.hashCode()) % SEARCH_BROWSE_CATEGORIES.size
                                ].colorStart
                                SearchPortraitDiscoveryCard(
                                    card = card,
                                    edgeColor = Color(accentHex),
                                    onClick = {
                                        dismissKeyboard()
                                        onOpenCard(card)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (exploreShelfCards.isNotEmpty()) {
                item(key = "search_explore_shelf") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.search_explore_for_you),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.text,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(exploreShelfCards, key = { "ex_${it.uri}" }) { card ->
                                CatalogCardTile(
                                    card = card,
                                    onClick = {
                                        dismissKeyboard()
                                        onOpenCard(card)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        } else if (!isOnline && query.isNotBlank()) {
            item(key = "search_offline_card") {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    padding = 18.dp,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.p910_offline_mode_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.accent,
                        )
                        Text(
                            text = stringResource(R.string.p910_offline_mode_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted,
                        )
                    }
                }
            }
        } else if (loading && results == null) {
            item(key = "search_glass_skeleton") {
                SearchGlassSkeleton()
            }
        } else if (!error.isNullOrEmpty() && results == null) {
            item(key = "search_error") {
                Text(
                    text = LocalizedErrorMapper.localizeError(context, error, isOnline),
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
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold).withArabicScriptFallback(card.title, isTitle = true),
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (card.subtitle.isNotEmpty()) {
            Text(
                text = card.subtitle,
                style = MaterialTheme.typography.bodySmall.withArabicScriptFallback(card.subtitle),
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SearchCategoryTile(
    category: SearchBrowseCategory,
    artUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val shape = remember { SquircleShape(14.dp) }
    val bgBrush = remember(category.colorStart, category.colorEnd) {
        Brush.linearGradient(listOf(Color(category.colorStart), Color(category.colorEnd)))
    }
    val previewRequest = remember(artUrl, context) {
        artUrl?.takeIf { it.isNotEmpty() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(160, 160)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .build()
        }
    }

    Box(
        modifier = modifier
            .height(92.dp)
            .clip(shape)
            .background(bgBrush, shape)
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), shape)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = stringResource(category.labelRes),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 12.dp, end = 64.dp),
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 4.dp, bottom = 2.dp)
                .size(58.dp)
                .graphicsLayer {
                    rotationZ = 20f
                    translationX = 10f
                    translationY = 12f
                }
                .shadow(8.dp, SquircleShape(10.dp))
                .clip(SquircleShape(10.dp))
                .background(Color.White.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            if (previewRequest != null) {
                AsyncImage(
                    model = previewRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = category.icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.90f),
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchPortraitDiscoveryCard(
    card: CatalogCard,
    edgeColor: Color,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val shape = remember { SquircleShape(16.dp) }
    val imgRequest = remember(card.artUrl, context) {
        card.artUrl?.takeIf { it.isNotEmpty() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(320, 420)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .build()
        }
    }

    Box(
        modifier = Modifier
            .width(156.dp)
            .height(210.dp)
            .clickable(onClick = onClick),
    ) {
        // Signature tilted colored backing card peeking from the end side (Spotify-style).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 8.dp, bottom = 8.dp, start = 10.dp)
                .graphicsLayer { rotationZ = 2.5f }
                .clip(shape)
                .background(edgeColor.copy(alpha = 0.85f)),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(end = 8.dp)
                .clip(shape)
                .background(Color(0xFF14141C))
                .border(0.75.dp, Color.White.copy(alpha = 0.14f), shape),
        ) {
            if (imgRequest != null) {
                AsyncImage(
                    model = imgRequest,
                    contentDescription = card.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.48f to Color.Black.copy(alpha = 0.10f),
                            1.0f to Color.Black.copy(alpha = 0.86f),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold).withArabicScriptFallback(card.title, isTitle = true),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (card.subtitle.isNotEmpty()) {
                    Text(
                        text = card.subtitle,
                        style = MaterialTheme.typography.labelSmall.withArabicScriptFallback(card.subtitle),
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
