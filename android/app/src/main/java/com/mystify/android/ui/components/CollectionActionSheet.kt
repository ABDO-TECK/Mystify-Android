package com.mystify.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mystify.android.R
import com.mystify.android.core.computeDownloadCompletedPercent
import com.mystify.android.ui.theme.LocalMystifyColors

/**
 * Full 3-dot Liquid Glass options sheet for Liked Songs, Playlists, and Albums
 * mirroring upstream `crates/mystify/src/menus/options.rs`.
 */
@Composable
fun CollectionActionSheet(
    title: String,
    subtitle: String,
    isDownloading: Boolean,
    isPaused: Boolean = false,
    isDownloaded: Boolean,
    hasPendingSync: Boolean,
    downloadFraction: Float = 0f,
    downloadDone: Int = 0,
    downloadTotal: Int = 0,
    showStatsToggle: Boolean,
    statsVisible: Boolean,
    supportsDiscovery: Boolean,
    supportsSelect: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onAddAllToQueue: () -> Unit,
    onFindInList: () -> Unit,
    onOpenSort: () -> Unit,
    onDownload: () -> Unit,
    onPauseDownload: () -> Unit = {},
    onResumeDownload: () -> Unit = {},
    onCancelDownload: () -> Unit,
    onSyncDownload: () -> Unit,
    onRemoveDownload: () -> Unit,
    onToggleStats: () -> Unit,
    onQuickDiscover: () -> Unit,
    onSelectTracks: () -> Unit,
    onCopyLink: () -> Unit,
    onShare: () -> Unit,
) {
    val colors = LocalMystifyColors.current

    LiquidGlassSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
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
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            HorizontalDivider(color = colors.tone(0.10f), modifier = Modifier.padding(vertical = 6.dp))

            SheetRow(Icons.Rounded.PlayArrow, stringResource(R.string.action_play), colors.text) { onDismiss(); onPlay() }
            SheetRow(Icons.Rounded.Shuffle, stringResource(R.string.action_shuffle), colors.text) { onDismiss(); onShuffle() }
            SheetRow(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.p91_add_all_to_queue), colors.text) { onDismiss(); onAddAllToQueue() }
            SheetRow(Icons.Rounded.Search, stringResource(R.string.p91_find_in_list), colors.text) { onDismiss(); onFindInList() }
            SheetRow(Icons.AutoMirrored.Rounded.Sort, stringResource(R.string.p91_sort_order), colors.text) { onDismiss(); onOpenSort() }

            HorizontalDivider(color = colors.tone(0.10f), modifier = Modifier.padding(vertical = 6.dp))

            when {
                isDownloading || isPaused -> {
                    val completedPct = computeDownloadCompletedPercent(
                        done = downloadDone,
                        total = downloadTotal,
                        fraction = downloadFraction,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when {
                                    isPaused -> stringResource(R.string.p910_download_paused_percent, completedPct)
                                    downloadTotal > 0 -> stringResource(R.string.p910_downloading_percent, completedPct)
                                    else -> stringResource(R.string.p91_downloading_preparing)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isPaused) colors.warning else colors.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (downloadTotal > 0) {
                                Text(
                                    text = "$downloadDone/$downloadTotal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.muted,
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { downloadFraction.coerceIn(0f, 1f) },
                            color = if (isPaused) colors.warning else colors.accent,
                            trackColor = colors.tone(0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape),
                        )
                    }
                    if (isPaused) {
                        SheetRow(Icons.Rounded.PlayArrow, stringResource(R.string.p910_resume_download), colors.accent) {
                            onDismiss(); onResumeDownload()
                        }
                    } else {
                        SheetRow(Icons.Rounded.Pause, stringResource(R.string.p910_pause_download), colors.warning) {
                            onDismiss(); onPauseDownload()
                        }
                    }
                    SheetRow(Icons.Rounded.Close, stringResource(R.string.p91_cancel_download), colors.danger) {
                        onDismiss(); onCancelDownload()
                    }
                }
                isDownloaded && hasPendingSync -> {
                    SheetRow(Icons.Rounded.Sync, stringResource(R.string.p91_sync_new_tracks), colors.accent) {
                        onDismiss(); onSyncDownload()
                    }
                    SheetRow(Icons.Rounded.DeleteOutline, stringResource(R.string.p91_remove_download), colors.danger) {
                        onDismiss(); onRemoveDownload()
                    }
                }
                isDownloaded -> {
                    Text(
                        text = stringResource(R.string.p94_downloaded_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.success,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                    SheetRow(Icons.Rounded.Sync, stringResource(R.string.p91_sync_new_tracks), colors.text) {
                        onDismiss(); onSyncDownload()
                    }
                    SheetRow(Icons.Rounded.DeleteOutline, stringResource(R.string.p91_remove_download), colors.danger) {
                        onDismiss(); onRemoveDownload()
                    }
                }
                else -> {
                    SheetRow(Icons.Rounded.DownloadForOffline, stringResource(R.string.p91_download_for_offline), colors.accent) {
                        onDismiss(); onDownload()
                    }
                }
            }

            HorizontalDivider(color = colors.tone(0.10f), modifier = Modifier.padding(vertical = 6.dp))

            if (showStatsToggle) {
                SheetRow(
                    Icons.Rounded.Info,
                    stringResource(if (statsVisible) R.string.p91_hide_stats else R.string.p91_show_stats),
                    colors.text,
                ) { onDismiss(); onToggleStats() }
            }
            if (supportsDiscovery) {
                SheetRow(Icons.Rounded.AutoAwesome, stringResource(R.string.p7_quick_discover), colors.text) {
                    onDismiss(); onQuickDiscover()
                }
            }
            if (supportsSelect) {
                SheetRow(Icons.Rounded.Checklist, stringResource(R.string.p91_select_tracks), colors.text) {
                    onDismiss(); onSelectTracks()
                }
            }
            SheetRow(Icons.Rounded.Link, stringResource(R.string.p91_copy_link), colors.text) { onDismiss(); onCopyLink() }
            SheetRow(Icons.Rounded.Share, stringResource(R.string.p91_share), colors.text) { onDismiss(); onShare() }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SheetRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SquircleShape(14.dp))
            .liquidPressFeedback(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
