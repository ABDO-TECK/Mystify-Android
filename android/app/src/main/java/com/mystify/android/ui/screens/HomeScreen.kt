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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mystify.android.R
import com.mystify.android.core.CatalogCard
import com.mystify.android.core.HomePageData
import com.mystify.android.core.MystifyNative
import com.mystify.android.ui.components.AppRoute
import com.mystify.android.ui.components.CatalogCardTile
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.theme.LocalMystifyColors
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    bottomPadding: Dp,
    onOpenCard: (CatalogCard) -> Unit,
    onOpenRoute: (AppRoute) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val scope = rememberCoroutineScope()

    var selectedFacet by remember { mutableStateOf("") }
    var homeData by remember { mutableStateOf<HomePageData?>(null) }
    var loading by remember { mutableStateOf(false) }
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

    LaunchedEffect(selectedFacet) {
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
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.tone(0.08f))
                            .border(1.dp, colors.tone(0.14f), CircleShape)
                            .clickable(enabled = !loading) { load(selectedFacet, allowCache = false) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (loading && data != null) {
                            CircularProgressIndicator(
                                color = colors.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.refresh),
                                tint = colors.text,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                if (data?.cached == true) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.cached_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.faint,
                    )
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

        if (loading && data == null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 72.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = colors.accent)
                }
            }
        } else if (!error.isNullOrEmpty() && data == null) {
            item {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    padding = 20.dp,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(error!!, style = MaterialTheme.typography.bodyLarge, color = Color(0xFFFF83AC))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.accent)
                                .clickable { load(selectedFacet, allowCache = false) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text(stringResource(R.string.retry), style = MaterialTheme.typography.labelLarge, color = colors.ink)
                        }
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
            items(data.sections, key = { it.uri.ifEmpty { it.title } }) { section ->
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
                        items(section.cards, key = { "${section.uri}:${it.uri}:${it.title}" }) { card ->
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

@Composable
fun FacetPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colors.accent else colors.tone(0.08f))
            .border(1.dp, if (selected) colors.accent else colors.tone(0.14f), CircleShape)
            .clickable(onClick = onClick)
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
