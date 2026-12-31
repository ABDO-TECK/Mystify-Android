package com.mystify.android.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mystify.android.BuildConfig
import com.mystify.android.R
import com.mystify.android.core.UserProfileInfo
import com.mystify.android.ui.components.GlassButtonStyle
import com.mystify.android.ui.components.LiquidGlassModal
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.components.MystifyGlassButton
import com.mystify.android.ui.components.MystifyIconButton
import com.mystify.android.ui.components.SquircleShape
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifyLook
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifySkin

/**
 * Clean end-user Account & Shortcuts Hub (zero duplicated appearance toggles,
 * zero developer diagnostics or internal jargon).
 */
@Composable
fun AccountHubScreen(
    profile: UserProfileInfo,
    activeDeviceLabel: String,
    eqSummary: String,
    updateChecking: Boolean = false,
    privateSessionEnabled: Boolean = false,
    onTogglePrivateSession: (Boolean) -> Unit = {},
    bottomPadding: Dp,
    onOpenLikedSongs: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenLocalFiles: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCast: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    onOpenPlugins: () -> Unit,
    onCheckUpdates: () -> Unit,
    onSignOut: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    val look = LocalMystifyLook.current
    val activeSkin = LocalMystifySkin.current
    var showLogoutDialog by remember { mutableStateOf(false) }

    if (showLogoutDialog) {
        LiquidGlassModal(
            onDismissRequest = { showLogoutDialog = false },
            title = {
                Text(
                    stringResource(R.string.sign_out_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                )
            },
            buttons = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MystifyGlassButton(
                        label = stringResource(R.string.cancel),
                        onClick = { showLogoutDialog = false },
                        style = GlassButtonStyle.Glass,
                        modifier = Modifier.weight(1f),
                    )
                    MystifyGlassButton(
                        label = stringResource(R.string.sign_out),
                        onClick = {
                            showLogoutDialog = false
                            onSignOut()
                        },
                        style = GlassButtonStyle.Tinted,
                        tintColor = colors.danger,
                        modifier = Modifier.weight(1f),
                    )
                }
            },
        ) {
            Text(
                stringResource(R.string.sign_out_body),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = bottomPadding)),
        verticalArrangement = Arrangement.spacedBy(look.gap),
    ) {
        // 1. Clean Profile Header Card
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = if (activeSkin == MystifySkin.LIQUID_GLASS) 28.dp else 14.dp,
            padding = 18.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clickable { onTogglePrivateSession(!privateSessionEnabled) },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(colors.accent.copy(alpha = 0.22f))
                                .border(
                                    width = if (privateSessionEnabled) 2.dp else 1.dp,
                                    color = if (privateSessionEnabled) Color(0xFF4BA3FF) else colors.accent.copy(alpha = 0.5f),
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!profile.avatarUrl.isNullOrEmpty()) {
                                AsyncImage(
                                    model = profile.avatarUrl,
                                    contentDescription = profile.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(54.dp),
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.mystify_logo),
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                        }
                        if (privateSessionEnabled) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF4BA3FF))
                                    .border(1.5.dp, colors.popup, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.VisibilityOff,
                                    contentDescription = stringResource(R.string.private_session_title),
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                        }
                    }
                    Column {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "@${profile.username}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (profile.product.isNotEmpty()) {
                                SmallBadge(
                                    text = profile.product.replaceFirstChar { it.uppercase() },
                                    bg = colors.accent,
                                    fg = colors.ink,
                                )
                            }
                            if (profile.country.isNotEmpty()) {
                                SmallBadge(
                                    text = profile.country.uppercase(),
                                    bg = colors.tone(0.12f),
                                    fg = colors.text,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (privateSessionEnabled) Color(0xFF4BA3FF).copy(alpha = 0.24f)
                                        else colors.tone(0.10f)
                                    )
                                    .border(
                                        width = 0.8.dp,
                                        color = if (privateSessionEnabled) Color(0xFF4BA3FF).copy(alpha = 0.72f) else Color.Transparent,
                                        shape = CircleShape,
                                    )
                                    .clickable { onTogglePrivateSession(!privateSessionEnabled) }
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        if (privateSessionEnabled) R.string.private_session_active_badge
                                        else R.string.private_session_title
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (privateSessionEnabled) Color(0xFF7CC0FF) else colors.muted,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                MystifyIconButton(
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = stringResource(R.string.sign_out),
                    onClick = { showLogoutDialog = true },
                    size = 40.dp,
                    iconSize = 18.dp,
                )
            }
        }

        // 2. Liked Songs + Quick Library Shortcuts
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenLikedSongs),
            padding = 16.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(SquircleShape(10.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(if (colors.isDynamicAccentActive) colors.secondaryAccent else Color(0xFF450AF5), colors.accent)
                                )
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Text(
                        text = stringResource(R.string.open_liked_songs),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                    contentDescription = null,
                    tint = colors.muted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HubQuickCard(
                    icon = Icons.Rounded.DownloadDone,
                    label = stringResource(R.string.p7_downloads),
                    onClick = onOpenDownloads,
                    modifier = Modifier.weight(1f),
                )
                HubQuickCard(
                    icon = Icons.Rounded.Folder,
                    label = stringResource(R.string.p7_local_files),
                    onClick = onOpenLocalFiles,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HubQuickCard(
                    icon = Icons.Rounded.BarChart,
                    label = stringResource(R.string.p7_stats),
                    onClick = onOpenStats,
                    modifier = Modifier.weight(1f),
                )
                HubQuickCard(
                    icon = Icons.Rounded.Cast,
                    label = stringResource(R.string.p8_cast_title),
                    onClick = onOpenCast,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 3. Personalization, Settings & Updates List
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            padding = 8.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                AccountMenuRow(
                    icon = Icons.Rounded.Settings,
                    title = stringResource(R.string.p8_settings_title),
                    subtitle = "$activeDeviceLabel · $eqSummary",
                    onClick = onOpenSettings,
                )
                HorizontalDivider(color = colors.tone(0.08f), modifier = Modifier.padding(horizontal = 12.dp))
                AccountMenuRow(
                    icon = Icons.Rounded.Palette,
                    title = stringResource(R.string.p8_theme_studio_title),
                    subtitle = stringResource(R.string.p8_theme_studio_subtitle),
                    onClick = onOpenThemeStudio,
                )
                HorizontalDivider(color = colors.tone(0.08f), modifier = Modifier.padding(horizontal = 12.dp))
                AccountMenuRow(
                    icon = Icons.Rounded.Extension,
                    title = stringResource(R.string.p8_plugins_title),
                    subtitle = stringResource(R.string.p8_plugins_subtitle),
                    onClick = onOpenPlugins,
                )
                HorizontalDivider(color = colors.tone(0.08f), modifier = Modifier.padding(horizontal = 12.dp))
                AccountMenuRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = if (updateChecking) {
                        stringResource(R.string.p9_checking_updates)
                    } else {
                        stringResource(R.string.p9_check_updates)
                    },
                    subtitle = "Mystify ${BuildConfig.VERSION_NAME}",
                    trailing = if (updateChecking) {
                        {
                            CircularProgressIndicator(
                                color = colors.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else null,
                    onClick = { if (!updateChecking) onCheckUpdates() },
                )
            }
        }
    }
}

@Composable
private fun HubQuickCard(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMystifyColors.current
    LiquidGlassSurface(
        modifier = modifier.clickable(onClick = onClick),
        padding = 14.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AccountMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SquircleShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                contentDescription = null,
                tint = colors.muted,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun SmallBadge(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = fg)
    }
}
