package com.mystify.android.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mystify.android.R
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.MystifySprings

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
    data class QuickDiscover(val seedUri: String = "") : AppRoute()
    data object AiDj : AppRoute()
    data object Friends : AppRoute()
    data object WhatsNew : AppRoute()
    data object ListeningStats : AppRoute()
    data class CastConnect(val initialJamLink: String = "") : AppRoute()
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

/**
 * Floating Liquid Glass tab bar with an animated sliding `BLOB` selection pill
 * matching `vendor/rust-glass/src/widgets/tab_bar.rs`.
 */
@Composable
fun MystifyBottomBar(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val barShape = remember(isGlass) {
        if (isGlass) SquircleShape(30.dp, isCapsule = true) else RoundedCornerShape(12.dp)
    }
    val density = LocalDensity.current

    val outerModifier = if (isGlass) {
        val base = modifier
            .fillMaxWidth()
            .height(64.dp)
            .shadow(18.dp, barShape, ambientColor = Color.Black.copy(alpha = 0.42f), spotColor = colors.accent.copy(alpha = 0.22f))
            .clip(barShape)
        val painted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            base.agslLiquidGlassSurface(
                cornerRadiusPx = with(density) { 30.dp.toPx() },
                panelColor = colors.popup.copy(alpha = 0.72f),
                accentColor = colors.accent,
                rimColor = colors.tone(0.95f),
                opacity = 0.74f,
                refractionStrength = 0.45f,
                rimIntensity = GlassMaterialPreset.REGULAR.rim,
                preset = GlassMaterialPreset.REGULAR,
                isCapsule = true,
                isLight = colors.isLight,
            )
        } else {
            base.background(
                Brush.verticalGradient(
                    listOf(
                        colors.popup.copy(alpha = 0.88f),
                        colors.bgBottom.copy(alpha = 0.94f),
                    )
                ),
                barShape,
            )
        }
        painted
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(listOf(colors.tone(0.32f), colors.tone(0.10f), colors.accent.copy(alpha = 0.16f))),
                shape = barShape,
            )
            .padding(horizontal = 6.dp, vertical = 5.dp)
    } else {
        modifier
            .fillMaxWidth()
            .height(62.dp)
            .clip(barShape)
            .background(colors.panel, barShape)
            .border(1.dp, colors.tone(0.08f), barShape)
            .padding(horizontal = 6.dp, vertical = 5.dp)
    }

    BoxWithConstraints(modifier = outerModifier) {
        val count = MainTab.entries.size
        val slotWidth = maxWidth / count
        val targetIndex = MainTab.entries.indexOf(activeTab).coerceAtLeast(0)
        val pillOffsetX by animateDpAsState(
            targetValue = slotWidth * targetIndex,
            animationSpec = MystifySprings.smooth(),
            label = "navBlobOffset",
        )
        val pillShape = remember(isGlass) {
            if (isGlass) SquircleShape(24.dp, isCapsule = true) else RoundedCornerShape(10.dp)
        }

        // Animated Liquid Blob Selection Indicator
        Box(
            modifier = Modifier
                .offset(x = pillOffsetX)
                .width(slotWidth)
                .fillMaxHeight()
                .padding(horizontal = 2.dp)
                .clip(pillShape)
                .then(
                    if (isGlass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Modifier.agslLiquidGlassSurface(
                            cornerRadiusPx = with(density) { 24.dp.toPx() },
                            panelColor = colors.accent.copy(alpha = 0.24f),
                            accentColor = colors.accent,
                            rimColor = Color.White,
                            opacity = 0.30f,
                            refractionStrength = 0.65f,
                            rimIntensity = GlassMaterialPreset.BLOB.rim,
                            preset = GlassMaterialPreset.BLOB,
                            isCapsule = true,
                            isLight = colors.isLight,
                        )
                    } else {
                        Modifier.background(
                            colors.accent.copy(alpha = if (isGlass) 0.20f else 0.14f),
                            pillShape,
                        )
                    }
                )
                .border(
                    width = if (isGlass) 0.8.dp else 0.dp,
                    color = if (isGlass) colors.tone(0.28f) else Color.Transparent,
                    shape = pillShape,
                ),
        )

        Row(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val tint = if (selected) colors.accent else colors.muted
                val interaction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(pillShape)
                        .liquidPressFeedback(interactionSource = interaction)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                        ) { onSelectTab(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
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
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                padding = 12.dp,
                borderColor = colors.accent.copy(alpha = 0.45f),
                material = GlassMaterialPreset.REGULAR,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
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
}
