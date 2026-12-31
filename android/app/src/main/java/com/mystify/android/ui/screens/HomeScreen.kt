package com.mystify.android.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.mystify.android.ui.components.GlassQuality
import com.mystify.android.ui.components.LocalGlassQuality
import com.mystify.android.R
import com.mystify.android.core.CatalogCard
import com.mystify.android.core.HomePageData
import com.mystify.android.core.HomeSection
import com.mystify.android.core.LocalIsOnline
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.OfflinePlaylistSummary
import com.mystify.android.ui.components.AppRoute
import com.mystify.android.ui.components.CatalogCardTile
import com.mystify.android.ui.components.GlassButtonStyle
import com.mystify.android.ui.components.GlassMaterialPreset
import com.mystify.android.ui.components.HomeGlassSkeleton
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.components.MystifyGlassButton
import com.mystify.android.ui.components.SquircleShape
import com.mystify.android.ui.components.liquidPressFeedback
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.withArabicScriptFallback
import androidx.compose.ui.graphics.Brush
import kotlinx.coroutines.launch

/**
 * Pure helper mirroring upstream `crates/mystify/src/home.rs`:
 * the opening shelf renders as Mystify's signature 2-column compact Quick Access grid.
 */
fun shouldRenderAsQuickAccessGrid(sectionIndex: Int, cardCount: Int): Boolean =
    sectionIndex == 0 && cardCount >= 4

/**
 * Prevents lonely single-card horizontal shelves while scrolling Home:
 * - `EMPTY` (0 cards): skipped completely
 * - `QUICK_ACCESS_GRID` (section 0, 4+ cards): signature 2-column compact grid
 * - `FEATURED_BANNER` (1 card): full-width Liquid Glass horizontal hero banner
 * - `TWO_COLUMN_PAIR` (2 cards): balanced 2-column card row spanning full width
 * - `HORIZONTAL_SHELF` (3+ cards): smooth scrollable horizontal shelf
 */
enum class HomeSectionLayout {
    EMPTY,
    QUICK_ACCESS_GRID,
    FEATURED_BANNER,
    TWO_COLUMN_PAIR,
    HORIZONTAL_SHELF,
}

fun classifyHomeSectionLayout(sectionIndex: Int, cardCount: Int): HomeSectionLayout = when {
    cardCount <= 0 -> HomeSectionLayout.EMPTY
    shouldRenderAsQuickAccessGrid(sectionIndex, cardCount) -> HomeSectionLayout.QUICK_ACCESS_GRID
    cardCount == 1 -> HomeSectionLayout.FEATURED_BANNER
    cardCount == 2 -> HomeSectionLayout.TWO_COLUMN_PAIR
    else -> HomeSectionLayout.HORIZONTAL_SHELF
}

/**
 * Pure visual model for Home's floating Liquid Glass pull-to-refresh arrow indicator.
 */
data class PullRefreshVisual(
    val visible: Boolean,
    val progress: Float,
    val offsetFraction: Float,
    val alpha: Float,
    val scale: Float,
    val rotationDegrees: Float,
)

fun computePullRefreshVisual(
    distanceFraction: Float,
    isRefreshing: Boolean,
): PullRefreshVisual {
    val safeDist = if (distanceFraction.isFinite()) distanceFraction else 0f
    val progress = safeDist.coerceIn(0f, 1.4f)
    if (isRefreshing) {
        return PullRefreshVisual(
            visible = true,
            progress = 1f,
            offsetFraction = 1f,
            alpha = 1f,
            scale = 1f,
            rotationDegrees = 0f,
        )
    }
    if (progress <= 0.02f) {
        return PullRefreshVisual(
            visible = false,
            progress = 0f,
            offsetFraction = 0f,
            alpha = 0f,
            scale = 0.65f,
            rotationDegrees = 0f,
        )
    }
    val norm = progress.coerceIn(0f, 1f)
    return PullRefreshVisual(
        visible = true,
        progress = progress,
        offsetFraction = progress.coerceIn(0f, 1.2f),
        alpha = (norm * 1.25f).coerceIn(0f, 1f),
        scale = (0.65f + 0.35f * norm).coerceIn(0.65f, 1f),
        rotationDegrees = (norm * 270f).coerceIn(0f, 270f),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    bottomPadding: Dp,
    sessionReady: Boolean = true,
    onOpenCard: (CatalogCard) -> Unit,
    onOpenRoute: (AppRoute) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val isOnline = LocalIsOnline.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val pullState = rememberPullToRefreshState()

    var selectedFacet by remember { mutableStateOf("") }
    var homeData by remember { mutableStateOf<HomePageData?>(null) }
    var offlinePlaylists by remember { mutableStateOf<List<OfflinePlaylistSummary>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var isUserRefreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var wasOffline by remember { mutableStateOf(!isOnline) }

    fun load(facet: String, allowCache: Boolean, fromPull: Boolean = false) {
        if (fromPull) isUserRefreshing = true
        scope.launch {
            try {
                if (!isOnline) {
                    val dl = MystifyNative.listOfflineDownloads()
                    offlinePlaylists = if (dl.ok) dl.playlists.filter { it.isComplete || it.pinnedTracks > 0 } else emptyList()
                    loading = false
                    error = null
                    return@launch
                }
                if (allowCache) {
                    val cached = MystifyNative.loadHome(facet = facet, useCache = true)
                    if (cached.ok) {
                        homeData = cached
                    }
                }
                loading = true
                error = null
                val fresh = MystifyNative.loadHome(facet = facet, useCache = false)
                if (fresh.ok) {
                    homeData = fresh
                } else if (homeData == null) {
                    error = fresh.error
                }
                loading = false
            } finally {
                if (fromPull) isUserRefreshing = false
            }
        }
    }

    LaunchedEffect(isOnline, selectedFacet, sessionReady) {
        if (!isOnline) {
            wasOffline = true
            val dl = MystifyNative.listOfflineDownloads()
            offlinePlaylists = if (dl.ok) dl.playlists.filter { it.isComplete || it.pinnedTracks > 0 } else emptyList()
            loading = false
            return@LaunchedEffect
        }
        val reconnected = wasOffline
        wasOffline = false
        if (!sessionReady) {
            loading = true
            return@LaunchedEffect
        }
        load(selectedFacet, allowCache = !reconnected)
    }

    val data = homeData
    val visibleSections = remember(data) { data?.sections?.filter { it.cards.isNotEmpty() }.orEmpty() }
    val spinDeg = if (isUserRefreshing) {
        val tr = rememberInfiniteTransition(label = "homePullSpin")
        tr.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 750, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "homePullSpinDeg",
        ).value
    } else {
        0f
    }

    PullToRefreshBox(
        isRefreshing = isUserRefreshing,
        onRefresh = { load(selectedFacet, allowCache = false, fromPull = true) },
        state = pullState,
        modifier = Modifier.fillMaxSize(),
        indicator = {
            val visual = computePullRefreshVisual(
                distanceFraction = pullState.distanceFraction,
                isRefreshing = isUserRefreshing,
            )
            if (visual.visible) {
                val maxDropPx = with(density) { 64.dp.toPx() }
                val baseHidePx = with(density) { -52.dp.toPx() }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer {
                            translationY = baseHidePx + maxDropPx * visual.offsetFraction
                            alpha = visual.alpha
                            scaleX = visual.scale
                            scaleY = visual.scale
                        },
                ) {
                    LiquidGlassSurface(
                        modifier = Modifier.size(46.dp),
                        cornerRadius = 999.dp,
                        isCapsule = true,
                        padding = 0.dp,
                        material = GlassMaterialPreset.REGULAR,
                        useBackdrop = true,
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.refresh),
                                tint = colors.accent,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        rotationZ = if (isUserRefreshing) spinDeg else visual.rotationDegrees
                                    },
                            )
                        }
                    }
                }
            }
        },
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = data?.greeting?.takeIf { it.isNotEmpty() }
                        ?: stringResource(R.string.nav_home),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.text,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!data?.chips.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FacetPill(
                            label = stringResource(R.string.filter_all),
                            selected = selectedFacet.isEmpty(),
                            onClick = { selectedFacet = "" },
                        )
                        data!!.chips.forEach { chip ->
                            FacetPill(
                                label = chip.label,
                                selected = selectedFacet == chip.id,
                                onClick = {
                                    selectedFacet = if (selectedFacet == chip.id) "" else chip.id
                                },
                            )
                        }
                    }
                }
            }
        }

        if (!isOnline) {
            item(key = "home_offline_mode_banner") {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    padding = 18.dp,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MystifyGlassButton(
                                label = stringResource(R.string.p7_downloads),
                                onClick = { onOpenRoute(AppRoute.Downloads) },
                                style = GlassButtonStyle.Prominent,
                                minHeight = 40.dp,
                                modifier = Modifier.weight(1f),
                            )
                            MystifyGlassButton(
                                label = stringResource(R.string.p7_local_files),
                                onClick = { onOpenRoute(AppRoute.LocalFiles) },
                                style = GlassButtonStyle.Glass,
                                minHeight = 40.dp,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            if (offlinePlaylists.isNotEmpty()) {
                item(key = "home_offline_playlists") {
                    val cards = offlinePlaylists.map { pl ->
                        CatalogCard(
                            uri = pl.uri,
                            kind = if (pl.uri.startsWith("spotify:album:")) "album" else "playlist",
                            title = pl.title,
                            subtitle = stringResource(R.string.tracks_fraction_count, pl.pinnedTracks, pl.totalTracks),
                            artUrl = pl.artUrl,
                            color = pl.color,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.p910_playable_offline),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        QuickAccessGrid(cards = cards, onOpenCard = onOpenCard)
                    }
                }
            }
        } else if ((!sessionReady || loading) && data == null) {
            item(key = "home_glass_skeleton") {
                HomeGlassSkeleton()
            }
        } else if (!error.isNullOrEmpty() && data == null) {
            item(key = "home_offline_card") {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    padding = 20.dp,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = stringResource(R.string.p95_offline_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text,
                        )
                        Text(
                            text = stringResource(R.string.p95_offline_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MystifyGlassButton(
                                label = stringResource(R.string.p7_downloads),
                                onClick = { onOpenRoute(AppRoute.Downloads) },
                                style = GlassButtonStyle.Prominent,
                                minHeight = 40.dp,
                                modifier = Modifier.weight(1f),
                            )
                            MystifyGlassButton(
                                label = stringResource(R.string.p7_local_files),
                                onClick = { onOpenRoute(AppRoute.LocalFiles) },
                                style = GlassButtonStyle.Glass,
                                minHeight = 40.dp,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        MystifyGlassButton(
                            label = stringResource(R.string.retry),
                            onClick = { load(selectedFacet, allowCache = false) },
                            style = GlassButtonStyle.Glass,
                            minHeight = 38.dp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        } else if (data != null && data.sections.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.home_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.muted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 32.dp),
                )
            }
        } else if (data != null) {
            if (visibleSections.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.home_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.muted,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 32.dp),
                    )
                }
            } else {
                itemsIndexed(
                    items = visibleSections,
                    key = { idx, s -> "${s.uri.ifEmpty { s.title }}:$idx" },
                    contentType = { idx, s -> classifyHomeSectionLayout(idx, s.cards.size).name },
                ) { sectionIndex, section ->
                    when (classifyHomeSectionLayout(sectionIndex, section.cards.size)) {
                        HomeSectionLayout.EMPTY -> Unit
                        HomeSectionLayout.QUICK_ACCESS_GRID -> QuickAccessGrid(
                            cards = section.cards.take(6),
                            onOpenCard = onOpenCard,
                        )
                        HomeSectionLayout.FEATURED_BANNER -> HomeFeaturedBannerCard(
                            section = section,
                            card = section.cards.first(),
                            onOpenCard = onOpenCard,
                        )
                        HomeSectionLayout.TWO_COLUMN_PAIR -> HomeTwoColumnSection(
                            section = section,
                            cards = section.cards.take(2),
                            onOpenCard = onOpenCard,
                        )
                        HomeSectionLayout.HORIZONTAL_SHELF -> Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                                if (section.subtitle.isNotEmpty()) {
                                    Text(
                                        text = section.subtitle,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.faint,
                                    )
                                }
                                Text(
                                    text = section.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.text,
                                )
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(
                                    items = section.cards,
                                    key = { "${section.uri}:${it.uri}:${it.title}" },
                                    contentType = { "card" },
                                ) { card ->
                                    CatalogCardTile(
                                        card = card,
                                        onClick = { onOpenCard(card) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

/**
 * Mystify's signature 2-column compact Quick Access grid matching upstream `home.rs`.
 * Uses crisp translucent squircle pills with zero inner shadow bleed-through for 60/120fps scrolling.
 */
@Composable
private fun HomeFeaturedBannerCard(
    section: HomeSection,
    card: CatalogCard,
    onOpenCard: (CatalogCard) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current
    val isRound = card.round || card.kind == "artist"
    val artShape = remember(isRound) { if (isRound) CircleShape else SquircleShape(14.dp) }
    val imageRequest = remember(card.artUrl, context) {
        card.artUrl?.takeIf { it.isNotEmpty() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(264, 264)
                .crossfade(120)
                .build()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (section.title.isNotEmpty()) {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                if (section.subtitle.isNotEmpty()) {
                    Text(
                        text = section.subtitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.faint,
                    )
                }
                Text(
                    text = section.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                )
            }
        }
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenCard(card) },
            padding = 12.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(artShape)
                        .background(colors.raised),
                    contentAlignment = Alignment.Center,
                ) {
                    if (imageRequest != null) {
                        AsyncImage(
                            model = imageRequest,
                            contentDescription = card.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(84.dp),
                        )
                    } else {
                        androidx.compose.foundation.Image(
                            painter = painterResource(R.drawable.mystify_logo),
                            contentDescription = null,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold).withArabicScriptFallback(card.title, isTitle = true),
                        color = colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (card.subtitle.isNotEmpty()) {
                        Text(
                            text = card.subtitle,
                            style = MaterialTheme.typography.bodySmall.withArabicScriptFallback(card.subtitle),
                            color = colors.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(colors.playBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.action_play),
                        tint = colors.playColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeTwoColumnSection(
    section: HomeSection,
    cards: List<CatalogCard>,
    onOpenCard: (CatalogCard) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val quality = LocalGlassQuality.current
    val context = LocalContext.current
    val cardShape = remember { SquircleShape(18.dp) }
    val allowCrossfade = quality == GlassQuality.HIGH
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (section.title.isNotEmpty()) {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                if (section.subtitle.isNotEmpty()) {
                    Text(
                        text = section.subtitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.faint,
                    )
                }
                Text(
                    text = section.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            cards.forEach { card ->
                val isRound = card.round || card.kind == "artist"
                val artShape = remember(isRound) { if (isRound) CircleShape else SquircleShape(13.dp) }
                val imageRequest = remember(card.artUrl, context, allowCrossfade) {
                    card.artUrl?.takeIf { it.isNotEmpty() }?.let { url ->
                        ImageRequest.Builder(context)
                            .data(url)
                            .size(360, 360)
                            .precision(Precision.INEXACT)
                            .allowRgb565(true)
                            .crossfade(if (allowCrossfade) 120 else 0)
                            .build()
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(cardShape)
                        .background(colors.tone(if (colors.isLight) 0.55f else 0.06f))
                        .border(0.8.dp, colors.tone(0.14f), cardShape)
                        .clickable { onOpenCard(card) }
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
                        if (imageRequest != null) {
                            AsyncImage(
                                model = imageRequest,
                                contentDescription = card.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            androidx.compose.foundation.Image(
                                painter = painterResource(R.drawable.mystify_logo),
                                contentDescription = null,
                                modifier = Modifier.size(40.dp),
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
        }
    }
}

@Composable
private fun QuickAccessGrid(
    cards: List<CatalogCard>,
    onOpenCard: (CatalogCard) -> Unit,
) {
    val rows = remember(cards) { cards.chunked(2) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { card ->
                    QuickAccessTile(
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

@Composable
private fun QuickAccessTile(
    card: CatalogCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMystifyColors.current
    val quality = LocalGlassQuality.current
    val context = LocalContext.current
    val shape = remember { SquircleShape(12.dp) }
    val allowCrossfade = quality == GlassQuality.HIGH
    val imageRequest = remember(card.artUrl, context, allowCrossfade) {
        card.artUrl?.takeIf { it.isNotEmpty() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(168, 168)
                .precision(Precision.INEXACT)
                .allowRgb565(true)
                .crossfade(if (allowCrossfade) 100 else 0)
                .build()
        }
    }

    Row(
        modifier = modifier
            .height(56.dp)
            .clip(shape)
            .background(colors.tone(if (colors.isLight) 0.55f else 0.08f))
            .border(0.8.dp, colors.tone(0.14f), shape)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(colors.raised),
            contentAlignment = Alignment.Center,
        ) {
            if (imageRequest != null) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = card.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp),
                )
            } else {
                androidx.compose.foundation.Image(
                    painter = painterResource(R.drawable.mystify_logo),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Text(
            text = card.title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold).withArabicScriptFallback(card.title, isTitle = true),
            color = colors.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
        )
    }
}

@Composable
fun FacetPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val shape = remember(isGlass) { if (isGlass) SquircleShape(999.dp, isCapsule = true) else CircleShape }
    val bgBrush = remember(selected, isGlass, colors.accent, colors.isLight) {
        when {
            selected -> Brush.verticalGradient(listOf(colors.accent, colors.accent.copy(alpha = 0.88f)))
            isGlass -> Brush.verticalGradient(listOf(colors.tone(0.14f), colors.tone(0.065f)))
            else -> Brush.verticalGradient(listOf(colors.tone(0.08f), colors.tone(0.08f)))
        }
    }
    val borderColor = remember(selected, isGlass, colors.accent, colors.isLight) {
        when {
            selected && isGlass -> Color.White.copy(alpha = 0.36f)
            selected -> colors.accent
            isGlass -> colors.tone(0.20f)
            else -> colors.tone(0.14f)
        }
    }
    Box(
        modifier = Modifier
            .clip(shape)
            .background(bgBrush, shape)
            .border(0.85.dp, borderColor, shape)
            .liquidPressFeedback(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.ink else colors.text,
            maxLines = 1,
        )
    }
}
