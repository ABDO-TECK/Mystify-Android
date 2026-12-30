package com.mystify.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mystify.android.R
import com.mystify.android.core.AppUpdater
import com.mystify.android.core.UpdateOffer
import com.mystify.android.core.UpdatePolicy
import com.mystify.android.core.UpdateProgress
import com.mystify.android.ui.theme.LocalMystifyColors
import java.io.File

/**
 * Liquid Glass Beta Update Sheet showing:
 * - Version & Beta channel lock badge
 * - Release notes
 * - Binary Delta size vs Full APK size (savings %)
 * - Live download/patch verification progress bar
 * - Permission-aware Install trigger
 */
@Composable
fun LiquidGlassUpdateSheet(
    offer: UpdateOffer,
    downloading: Boolean,
    progress: UpdateProgress?,
    readyApk: File?,
    errorMessage: String?,
    onStartDownload: () -> Unit,
    onInstallReady: (File) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current
    val signatureMismatch = readyApk != null && !AppUpdater.checkSigningCompatibility(context, readyApk)

    Dialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(SquircleShape(28.dp))
                .background(colors.popup.copy(alpha = 0.94f))
                .border(
                    width = 1.dp,
                    color = colors.tone(0.22f),
                    shape = SquircleShape(28.dp),
                )
                .padding(20.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.accent.copy(alpha = 0.20f))
                                .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.accent)
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.p9_update_title, offer.version),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.accent.copy(alpha = 0.18f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "BETA",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accent,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                if (offer.usesDelta) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xFF1ED760).copy(alpha = 0.18f))
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.p9_delta_savings, offer.savingsPercent.toString()),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF1ED760),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!downloading) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.tone(0.10f))
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel), tint = colors.text, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Size comparison card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.tone(0.06f))
                        .border(1.dp, colors.tone(0.12f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = if (offer.usesDelta) stringResource(R.string.p9_update_delta_size) else stringResource(R.string.p9_update_full_size),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.muted,
                        )
                        Text(
                            text = UpdatePolicy.formatBytes(offer.downloadSize),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (offer.usesDelta) Color(0xFF1ED760) else colors.text,
                        )
                    }
                    if (offer.usesDelta) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stringResource(R.string.p9_update_full_size),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.muted,
                            )
                            Text(
                                text = UpdatePolicy.formatBytes(offer.fullSize),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.faint,
                            )
                        }
                    } else {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                    }
                }

                // Release Notes
                if (offer.releaseNotes.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.tone(0.04f))
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    ) {
                        Text(
                            text = offer.releaseNotes.take(2000),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                    }
                }

                // Progress / Status
                if (downloading && progress != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(progress.stageLabel, style = MaterialTheme.typography.labelLarge, color = colors.text)
                            Text("${(progress.fraction * 100f).toInt()}%", style = MaterialTheme.typography.labelLarge, color = colors.accent)
                        }
                        LinearProgressIndicator(
                            progress = { progress.fraction },
                            color = colors.accent,
                            trackColor = colors.tone(0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                        )
                        Text(
                            text = "${UpdatePolicy.formatBytes(progress.downloadedBytes)} / ${UpdatePolicy.formatBytes(progress.totalBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.muted,
                        )
                    }
                }

                if (signatureMismatch) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFFB74D).copy(alpha = 0.14f))
                            .border(1.dp, Color(0xFFFFB74D).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.p92_sig_mismatch_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFFD180),
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFF83AC),
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!downloading) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(colors.tone(0.10f))
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(R.string.cancel), style = MaterialTheme.typography.labelLarge, color = colors.text)
                        }
                    }

                    val primaryModifier = Modifier
                        .weight(1.4f)
                        .height(46.dp)
                        .clip(CircleShape)
                        .background(if (downloading) colors.raised else colors.accent)
                        .clickable(enabled = !downloading) {
                            if (readyApk != null) onInstallReady(readyApk)
                            else onStartDownload()
                        }

                    Box(modifier = primaryModifier, contentAlignment = Alignment.Center) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (readyApk != null) Icons.Rounded.InstallMobile else Icons.Rounded.Download,
                                contentDescription = null,
                                tint = if (downloading) colors.muted else colors.ink,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = when {
                                    readyApk != null -> stringResource(R.string.p9_update_install)
                                    downloading -> stringResource(R.string.p9_update_preparing)
                                    else -> stringResource(R.string.p9_update_download)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (downloading) colors.muted else colors.ink,
                            )
                        }
                    }
                }
            }
        }
    }
}
