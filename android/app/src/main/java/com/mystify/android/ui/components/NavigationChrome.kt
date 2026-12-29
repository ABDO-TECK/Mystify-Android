package com.mystify.android.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mystify.android.R
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifySkin

enum class MainTab(val icon: ImageVector, val labelRes: Int) {
    HOME(Icons.Rounded.Home, R.string.nav_home),
    SEARCH(Icons.Rounded.Search, R.string.nav_search),
    LIBRARY(Icons.Rounded.LibraryMusic, R.string.nav_library),
    ACCOUNT(Icons.Rounded.Person, R.string.nav_account),
}

sealed class AppRoute {
    data class Album(val uri: String, val titleHint: String = "") : AppRoute()
    data class Playlist(val uri: String, val titleHint: String = "") : AppRoute()
    data class Artist(val uri: String, val titleHint: String = "") : AppRoute()
    data class Show(val uri: String, val titleHint: String = "") : AppRoute()
    data object Downloads : AppRoute()
    data object LocalFiles : AppRoute()
    data object QuickDiscover : AppRoute()
    data object AiDj : AppRoute()
    data object Friends : AppRoute()
    data object WhatsNew : AppRoute()
    data object ListeningStats : AppRoute()
    data object CastConnect : AppRoute()
    data object ThemeStudio : AppRoute()
    data object Plugins : AppRoute()
    data object Settings : AppRoute()
}

data class PendingUndo(
    val id: Long,
    val message: String,
    val secondsLeft: Int,
    val onUndo: () -> Unit,
)

@Composable
fun MystifyBottomBar(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val shape = RoundedCornerShape(if (skin == MystifySkin.LIQUID_GLASS) 26.dp else 10.dp)
    val bg = if (skin == MystifySkin.LIQUID_GLASS) {
        Brush.verticalGradient(
            listOf(
                colors.popup.copy(alpha = 0.86f),
                colors.bgBottom.copy(alpha = 0.94f),
            )
        )
    } else {
        Brush.verticalGradient(listOf(colors.panel, colors.panel))
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, colors.tone(if (skin == MystifySkin.LIQUID_GLASS) 0.16f else 0.08f), shape)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MainTab.entries.forEach { tab ->
            val selected = tab == activeTab
            val tint = if (selected) colors.accent else colors.muted
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (selected) colors.accent.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelectTab(tab) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = stringResource(tab.labelRes),
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(tab.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun UndoBanner(
    pending: PendingUndo?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMystifyColors.current
    AnimatedVisibility(
        visible = pending != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier,
    ) {
        if (pending != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.popup.copy(alpha = 0.96f))
                    .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = pending.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable { pending.onUndo() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Undo,
                        contentDescription = null,
                        tint = colors.ink,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.undo_countdown, pending.secondsLeft),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.ink,
                    )
                }
            }
        }
    }
}
