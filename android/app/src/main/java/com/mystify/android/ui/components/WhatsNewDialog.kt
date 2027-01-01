package com.mystify.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mystify.android.R
import com.mystify.android.ui.theme.LocalMystifyColors

data class WhatsNewItem(
    val icon: ImageVector,
    val title: String,
    val description: String,
)

@Composable
fun defaultWhatsNewHighlights(versionName: String): List<WhatsNewItem> = listOf(
    WhatsNewItem(
        icon = Icons.Rounded.PauseCircle,
        title = stringResource(R.string.wn_0913_focus_title),
        description = stringResource(R.string.wn_0913_focus_desc),
    ),
    WhatsNewItem(
        icon = Icons.Rounded.Visibility,
        title = stringResource(R.string.wn_0913_glass_title),
        description = stringResource(R.string.wn_0913_glass_desc),
    ),
    WhatsNewItem(
        icon = Icons.Rounded.Link,
        title = stringResource(R.string.wn_0913_upstream_title),
        description = stringResource(R.string.wn_0913_upstream_desc),
    ),
    WhatsNewItem(
        icon = Icons.Rounded.Speed,
        title = stringResource(R.string.wn_0913_perf_title),
        description = stringResource(R.string.wn_0913_perf_desc),
    ),
    WhatsNewItem(
        icon = Icons.Rounded.TouchApp,
        title = stringResource(R.string.wn_0913_swipe_updater_title),
        description = stringResource(R.string.wn_0913_swipe_updater_desc),
    ),
)

/**
 * Post-update Liquid Glass "What's New" modal displayed once automatically after installing
 * a newer version so users see all new features and fixes right away.
 */
@Composable
fun LiquidGlassWhatsNewModal(
    versionName: String,
    highlights: List<WhatsNewItem>,
    customNotes: String? = null,
    onDismiss: () -> Unit,
) {
    val colors = LocalMystifyColors.current

    LiquidGlassModal(
        onDismissRequest = onDismiss,
        maxWidth = 440.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(SquircleShape(14.dp))
                            .background(colors.accent.copy(alpha = 0.22f))
                            .border(1.dp, colors.accent.copy(alpha = 0.45f), SquircleShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.accent)
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.wn_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.text,
                        )
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .clip(CircleShape)
                                .background(colors.accent.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "v$versionName",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                MystifyIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cancel),
                    onClick = onDismiss,
                    size = 34.dp,
                    iconSize = 18.dp,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 310.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                highlights.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SquircleShape(14.dp))
                            .background(colors.raised.copy(alpha = if (colors.isLight) 0.68f else 0.82f))
                            .border(1.dp, colors.tone(0.20f), SquircleShape(14.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.accent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(item.icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.text,
                            )
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.text.copy(alpha = 0.82f),
                            )
                        }
                    }
                }

                if (!customNotes.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SquircleShape(12.dp))
                            .background(colors.raised.copy(alpha = if (colors.isLight) 0.64f else 0.72f))
                            .border(1.dp, colors.tone(0.16f), SquircleShape(12.dp))
                            .padding(12.dp),
                    ) {
                        Text(
                            text = customNotes.take(1200),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.text.copy(alpha = 0.82f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            MystifyGlassButton(
                label = stringResource(R.string.wn_got_it),
                onClick = onDismiss,
                style = GlassButtonStyle.Prominent,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
