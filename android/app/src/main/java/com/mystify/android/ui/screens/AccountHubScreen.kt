package com.mystify.android.ui.screens

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mystify.android.BuildConfig
import com.mystify.android.R
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.core.TrackItem
import com.mystify.android.core.UserProfileInfo
import com.mystify.android.core.formatDurationMs
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.components.MiniPlayerBar
import com.mystify.android.ui.components.MystifyBackground
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifyLook
import com.mystify.android.ui.theme.MystifyPalette
import com.mystify.android.ui.theme.MystifyPreset
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.MystifySprings
import kotlinx.coroutines.launch

@Composable
fun AccountHubScreen(
    profile: UserProfileInfo,
    activeSkin: MystifySkin,
    selectedPresetId: String?,
    coreVersion: String?,
    snapshot: PlayerSnapshot,
    likedTracks: List<TrackItem>,
    likedLoading: Boolean,
    likedError: String?,
    onLoadLiked: () -> Unit,
    onPlayLikedAt: (Int) -> Unit,
    onPlayUri: (String) -> Unit,
    onOpenStage: () -> Unit,
    onCommand: (String, Long) -> Unit,
    onSkinChange: (MystifySkin) -> Unit,
    onPresetSelect: (String?) -> Unit,
    onSignOut: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    val look = LocalMystifyLook.current
    val scope = rememberCoroutineScope()

    var showLogoutDialog by remember { mutableStateOf(false) }
    var playplayChecking by remember { mutableStateOf(false) }
    var playplayStatus by remember { mutableStateOf<String?>(null) }
    var playplayOk by remember { mutableStateOf<Boolean?>(null) }
    var uriDraft by remember { mutableStateOf("") }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = colors.popup,
            titleContentColor = colors.text,
            textContentColor = colors.muted,
            title = { Text(stringResource(R.string.sign_out_title)) },
            text = { Text(stringResource(R.string.sign_out_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    onSignOut()
                }) {
                    Text(stringResource(R.string.sign_out), color = Color(0xFFFF83AC))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(stringResource(R.string.cancel), color = colors.text)
                }
            },
        )
    }

    MystifyBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            val bottomSpace = if (snapshot.hasTrack) 92.dp else 18.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = bottomSpace)),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Account Header Card
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = if (activeSkin == MystifySkin.LIQUID_GLASS) 30.dp else 12.dp,
                    padding = 20.dp,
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
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent.copy(alpha = 0.22f))
                                    .border(1.dp, colors.accent.copy(alpha = 0.5f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!profile.avatarUrl.isNullOrEmpty()) {
                                    AsyncImage(
                                        model = profile.avatarUrl,
                                        contentDescription = profile.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(52.dp),
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.mystify_logo),
                                        contentDescription = null,
                                        modifier = Modifier.size(34.dp),
                                    )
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
                                    SmallBadge(
                                        text = "v${BuildConfig.VERSION_NAME}",
                                        bg = colors.tone(0.10f),
                                        fg = colors.muted,
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.tone(0.08f))
                                .border(1.dp, colors.tone(0.14f), CircleShape)
                                .clickable { showLogoutDialog = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = stringResource(R.string.sign_out),
                                tint = colors.text,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(look.gap))

                // Liked Songs Quick Play Card (Phase 3)
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    padding = 18.dp,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.liked_songs_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.text,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colors.tone(0.08f))
                                    .clickable(enabled = !likedLoading, onClick = onLoadLiked),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (likedLoading) {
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

                        if (!likedError.isNullOrEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(likedError, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFFF83AC))
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (likedTracks.isEmpty() && !likedLoading) {
                            Text(
                                text = stringResource(R.string.liked_songs_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.muted,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                likedTracks.take(15).forEachIndexed { index, track ->
                                    val isCurrent = snapshot.nowPlaying?.uri == track.uri
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isCurrent) colors.accent.copy(alpha = 0.16f) else colors.tone(0.04f))
                                            .clickable { onPlayLikedAt(index) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(colors.raised),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (!track.artUrl.isNullOrEmpty()) {
                                                AsyncImage(
                                                    model = track.artUrl,
                                                    contentDescription = track.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(42.dp),
                                                )
                                            } else {
                                                Image(
                                                    painter = painterResource(id = R.drawable.mystify_logo),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(24.dp),
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = if (isCurrent) colors.accent else colors.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = track.artists,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.muted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (isCurrent) {
                                            Icon(
                                                Icons.Rounded.GraphicEq,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        } else {
                                            Text(
                                                formatDurationMs(track.durationMs),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = colors.faint,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = uriDraft,
                                onValueChange = { uriDraft = it },
                                placeholder = { Text("spotify:track:…") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.accent,
                                    unfocusedBorderColor = colors.tone(0.16f),
                                    focusedTextColor = colors.text,
                                    unfocusedTextColor = colors.text,
                                    cursorColor = colors.accent,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (uriDraft.isNotBlank()) colors.accent else colors.raised)
                                    .clickable(enabled = uriDraft.isNotBlank()) {
                                        onPlayUri(uriDraft.trim())
                                        uriDraft = ""
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.action_play),
                                    tint = if (uriDraft.isNotBlank()) colors.ink else colors.muted,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(look.gap))

                // Core Diagnostics & PlayPlay v5 Self-Test Card
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    padding = 18.dp,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.core_diagnostics_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.text,
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        DiagnosticRow(
                            icon = Icons.Rounded.Lock,
                            label = stringResource(R.string.keystore_status_label),
                            value = stringResource(R.string.keystore_status_ok),
                            valueColor = Color(0xFF1ED760),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        DiagnosticRow(
                            icon = Icons.Rounded.VerifiedUser,
                            label = stringResource(R.string.rust_core_title),
                            value = coreVersion ?: stringResource(R.string.rust_core_fallback),
                            valueColor = if (coreVersion != null) colors.text else Color(0xFFFF83AC),
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val passedLabel = stringResource(R.string.playplay_ok)
                            val failedLabel = stringResource(R.string.playplay_fail)
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .clickable(enabled = !playplayChecking) {
                                        playplayChecking = true
                                        scope.launch {
                                            val res = MystifyNative.verifyPlayPlay()
                                            playplayOk = res.ok
                                            playplayStatus = if (res.ok) {
                                                "$passedLabel (${res.detail ?: "PlayPlay v5"})"
                                            } else {
                                                "$failedLabel: ${res.error ?: ""}"
                                            }
                                            playplayChecking = false
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (playplayChecking) {
                                    CircularProgressIndicator(
                                        color = colors.ink,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp),
                                    )
                                } else {
                                    Text(
                                        text = stringResource(R.string.verify_playplay),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.ink,
                                    )
                                }
                            }

                            if (playplayStatus != null) {
                                Text(
                                    text = playplayStatus!!,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (playplayOk == true) Color(0xFF1ED760) else Color(0xFFFF83AC),
                                    maxLines = 2,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 10.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(look.gap))

                // Skin & Theme Studio
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    padding = 18.dp,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.skin_section_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.text,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SkinToggleChip(
                                label = stringResource(R.string.skin_liquid_glass),
                                selected = activeSkin == MystifySkin.LIQUID_GLASS,
                                onClick = { onSkinChange(MystifySkin.LIQUID_GLASS) },
                                modifier = Modifier.weight(1f),
                            )
                            SkinToggleChip(
                                label = stringResource(R.string.skin_mystify_flat),
                                selected = activeSkin == MystifySkin.MYSTIFY_FLAT,
                                onClick = { onSkinChange(MystifySkin.MYSTIFY_FLAT) },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.presets_section_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.text,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ThemeSwatchCard(
                                name = stringResource(R.string.preset_default),
                                palette = MystifyPalette.resolve(activeSkin, null),
                                selected = selectedPresetId == null,
                                onClick = { onPresetSelect(null) },
                            )
                            MystifyPreset.All.forEach { preset ->
                                ThemeSwatchCard(
                                    name = preset.name,
                                    palette = MystifyPalette.resolve(activeSkin, preset),
                                    selected = selectedPresetId == preset.id,
                                    onClick = { onPresetSelect(preset.id) },
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.next_phase_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.faint,
                    textAlign = TextAlign.Center,
                )
            }

            if (snapshot.hasTrack) {
                MiniPlayerBar(
                    snapshot = snapshot,
                    onOpenStage = onOpenStage,
                    onTogglePlay = { onCommand("toggle", 0L) },
                    onNext = { onCommand("next", 0L) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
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

@Composable
private fun DiagnosticRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    valueColor: Color,
) {
    val colors = LocalMystifyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.tone(0.05f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = colors.muted, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        }
        Text(value, style = MaterialTheme.typography.labelLarge, color = valueColor)
    }
}

@Composable
private fun SkinToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMystifyColors.current
    val bg by animateColorAsState(if (selected) colors.accent else colors.raised, MystifySprings.snap(), label = "skinBg")
    val fg by animateColorAsState(if (selected) colors.ink else colors.text, MystifySprings.snap(), label = "skinFg")

    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, if (selected) colors.accent else colors.tone(0.14f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ThemeSwatchCard(
    name: String,
    palette: MystifyPalette,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val activeColors = LocalMystifyColors.current
    val borderColor by animateColorAsState(
        if (selected) activeColors.accent else activeColors.tone(0.10f),
        MystifySprings.snap(),
        label = "swatchBorder",
    )

    Column(
        modifier = Modifier
            .width(126.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(activeColors.tone(0.05f))
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Brush.linearGradient(listOf(palette.bgTop, palette.bgBottom)))
                .padding(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(palette.accent))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.width(42.dp).height(6.dp).clip(CircleShape).background(palette.text))
                    Box(modifier = Modifier.width(28.dp).height(4.dp).clip(CircleShape).background(palette.muted.copy(alpha = 0.7f)))
                    Box(modifier = Modifier.width(34.dp).height(4.dp).clip(CircleShape).background(palette.raised))
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = activeColors.accent, modifier = Modifier.size(12.dp))
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(name, style = MaterialTheme.typography.labelLarge, color = activeColors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
