package com.mystify.android.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.mystify.android.R
import com.mystify.android.core.CatalogCard
import com.mystify.android.core.HomePageData
import com.mystify.android.core.MystifyNative
import com.mystify.android.ui.components.AppRoute
import com.mystify.android.ui.components.CatalogCardTile
import com.mystify.android.ui.components.GlassButtonStyle
import com.mystify.android.ui.components.HomeGlassSkeleton
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.components.MystifyGlassButton
import com.mystify.android.ui.components.MystifyIconButton
import com.mystify.android.ui.components.SquircleShape
import com.mystify.android.ui.components.liquidPressFeedback
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifySkin
import androidx.compose.ui.graphics.Brush
import kotlinx.coroutines.launch

/**
 * Pure helper mirroring upstream `crates/mystify/src/home.rs`:
 * the opening shelf renders as Mystify's signature 2-column compact Quick Access grid.
 */
fun shouldRenderAsQuickAccessGrid(sectionIndex: Int, cardCount: Int): Boolean =
    sectionIndex == 0 && cardCount >= 4

@Composable
fun HomeScreen(
    bottomPadding: Dp,
    sessionReady: Boolean = true,
    onOpenCard: (CatalogCard) -> Unit,
    onOpenRoute: (AppRoute) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val scope = rememberCoroutineScope()

    var selectedFacet by remember { mutableStateOf("") }
    var homeData by remember { mutableStateOf<HomePageData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load(facet: String, allowCache: Boolean) {
        scope.launch {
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
        }
    }

    LaunchedEffect(selectedFacet, sessionReady) {
        if (!sessionReady) {
            loading = true
            return@LaunchedEffect
        }
        load(selectedFacet, allowCache = true)
    }

    val data = homeData

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = data?.greeting?.takeIf { it.isNotEmpty() }
                            ?: stringResource(R.string.nav_home),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.text,
                        modifier = Modifier.weight(1f),
                    )
                    if (loading && data != null) {
                        Box(
                            modifier = Modifier.size(38.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = colors.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        MystifyIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.refresh),
                            onClick = { load(selectedFacet, allowCache = false) },
                            size = 38.dp,
                            iconSize = 18.dp,
                            enabled = !loading,
                        )
                    }
                }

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

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FacetPill(label = stringResource(R.string.p7_quick_discover), selected = false) { onOpenRoute(AppRoute.QuickDiscover()) }
                    FacetPill(label = stringResource(R.string.p7_ai_dj), selected = false) { onOpenRoute(AppRoute.AiDj) }
                    FacetPill(label = stringResource(R.string.p7_whats_new), selected = false) { onOpenRoute(AppRoute.WhatsNew) }
                    FacetPill(label = stringResource(R.string.p7_friends), selected = false) { onOpenRoute(AppRoute.Friends) }
                    FacetPill(label = stringResource(R.string.p7_downloads), selected = false) { onOpenRoute(AppRoute.Downloads) }
                    FacetPill(label = stringResource(R.string.p7_local_files), selected = false) { onOpenRoute(AppRoute.LocalFiles) }
                    FacetPill(label = stringResource(R.string.p7_stats), selected = false) { onOpenRoute(AppRoute.ListeningStats) }
                }
            }
        }

        if ((!sessionReady || loading) && data == null) {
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
            itemsIndexed(
                items = data.sections,
                key = { idx, s -> "${s.uri.ifEmpty { s.title }}:$idx" },
                contentType = { idx, s -> if (shouldRenderAsQuickAccessGrid(idx, s.cards.size)) "quick_grid" else "shelf" },
            ) { sectionIndex, section ->
                if (shouldRenderAsQuickAccessGrid(sectionIndex, section.cards.size)) {
                    QuickAccessGrid(
                        cards = section.cards.take(6),
                        onOpenCard = onOpenCard,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

/**
 * Mystify's signature 2-column compact Quick Access grid matching upstream `home.rs`.
 * Uses crisp translucent squircle pills with zero inner shadow bleed-through for 60/120fps scrolling.
 */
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
    val context = LocalContext.current
    val shape = remember { SquircleShape(12.dp) }
    val imageRequest = remember(card.artUrl, context) {
        card.artUrl?.takeIf { it.isNotEmpty() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(168, 168)
                .crossfade(100)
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
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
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
    val bgBrush = when {
        selected -> Brush.verticalGradient(listOf(colors.accent, colors.accent.copy(alpha = 0.88f)))
        isGlass -> Brush.verticalGradient(listOf(colors.tone(0.14f), colors.tone(0.065f)))
        else -> Brush.verticalGradient(listOf(colors.tone(0.08f), colors.tone(0.08f)))
    }
    val borderColor = when {
        selected && isGlass -> Color.White.copy(alpha = 0.36f)
        selected -> colors.accent
        isGlass -> colors.tone(0.20f)
        else -> colors.tone(0.14f)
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
