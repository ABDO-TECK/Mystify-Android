package com.mystify.android.ui.screens

import android.content.Context
import android.net.wifi.WifiManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.mystify.android.BuildConfig
import com.mystify.android.R
import com.mystify.android.core.APP_LANGUAGES
import com.mystify.android.core.AudioQualityOption
import com.mystify.android.core.CastSessionStatus
import com.mystify.android.core.CastSpeaker
import com.mystify.android.core.ConnectDevice
import com.mystify.android.core.CoverShapeStyle
import com.mystify.android.core.DynamicAccentScope
import com.mystify.android.core.VisualizerPalette
import com.mystify.android.core.VisualizerStyle
import com.mystify.android.core.CrashReportEntry
import com.mystify.android.core.CrashReporter
import com.mystify.android.core.COVER_CACHE_LIMIT_OPTIONS_MB
import com.mystify.android.core.ExtensionLogEntry
import com.mystify.android.core.ExtensionLogLevel
import com.mystify.android.core.JamSessionInfo
import com.mystify.android.core.LocalExportManager
import com.mystify.android.core.LocalIsOnline
import com.mystify.android.core.LocalizedErrorMapper
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.MystifyPlugin
import com.mystify.android.core.StorageBreakdown
import com.mystify.android.core.StorageCacheManager
import com.mystify.android.core.UpnpDeviceInfo
import com.mystify.android.core.fetchRemoteStyleFromUrl
import com.mystify.android.core.formatBytesReadable
import com.mystify.android.ui.components.CompactRowsGlassSkeleton
import com.mystify.android.core.mergeActivePluginCss
import com.mystify.android.core.parseRemoteCssMetadata
import com.mystify.android.playback.StatsCardRenderer
import com.mystify.android.ui.components.GlassButtonStyle
import com.mystify.android.ui.components.GlassQuality
import com.mystify.android.ui.components.LiquidGlassModal
import com.mystify.android.ui.components.LiquidGlassSegmented
import com.mystify.android.ui.components.LiquidGlassSlider
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.components.LiquidGlassTextField
import com.mystify.android.ui.components.LiquidGlassToggle
import com.mystify.android.ui.components.MystifyGlassButton
import com.mystify.android.ui.components.MystifyIconButton
import com.mystify.android.ui.components.SquircleShape
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.MYSTIFY_GALLERY_THEMES
import com.mystify.android.ui.theme.MystifyGalleryTheme
import com.mystify.android.ui.theme.MystifyPalette
import com.mystify.android.ui.theme.MystifyPreset
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.MystifySprings
import com.mystify.android.ui.theme.ThemeSettingKind
import com.mystify.android.ui.theme.applyThemeSchemeAndSettings
import com.mystify.android.ui.theme.exportPaletteToCss
import com.mystify.android.ui.theme.parseCssTheme
import com.mystify.android.ui.theme.parseThemeSchemes
import com.mystify.android.ui.theme.parseThemeSettings
import com.mystify.android.ui.theme.wcagContrastGrade
import com.mystify.android.ui.theme.wcagContrastRatio
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar
import java.util.Locale

@Composable
private fun Phase8TopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: @Composable (() -> Unit)? = null,
) {
    val colors = LocalMystifyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MystifyIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.back),
            onClick = onBack,
            size = 40.dp,
            iconSize = 20.dp,
            floatingGlass = true,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) trailing()
    }
}

// ---------------------------------------------------------------------------
// 1. Cast, UPnP/Sonos & Spotify Connect Screen

@Composable
fun CastConnectScreen(
    bottomPadding: Dp,
    initialJamLink: String = "",
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current
    val isOnline = LocalIsOnline.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var connectDevices by remember { mutableStateOf<List<ConnectDevice>>(emptyList()) }
    var castSpeakers by remember { mutableStateOf<List<CastSpeaker>>(emptyList()) }
    var upnpDevices by remember { mutableStateOf<List<UpnpDeviceInfo>>(emptyList()) }
    var castStatus by remember { mutableStateOf(CastSessionStatus()) }
    var scanningConnect by remember { mutableStateOf(false) }
    var scanningLan by remember { mutableStateOf(false) }
    var connectError by remember { mutableStateOf<String?>(null) }
    var lanError by remember { mutableStateOf<String?>(null) }
    var upnpPaused by remember { mutableStateOf(false) }
    var upnpVolume by remember { mutableFloatStateOf(1f) }

    // Spotify Jam state (upstream v0.9.9)
    var jamSession by remember { mutableStateOf<JamSessionInfo?>(null) }
    var jamBusy by remember { mutableStateOf(false) }
    var jamInput by remember(initialJamLink) { mutableStateOf(initialJamLink) }
    var jamListenOnHost by remember { mutableStateOf(false) }

    // Safely acquire/release Wi-Fi multicast lock while this screen is active.
    DisposableEffect(context) {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val lock = runCatching {
            wifi?.createMulticastLock("mystify_lan_discovery")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull()
        onDispose {
            runCatching {
                if (lock?.isHeld == true) lock.release()
            }
        }
    }

    fun scanAll() {
        scope.launch {
            scanningConnect = true
            connectError = null
            val res = MystifyNative.listConnectDevices()
            if (res.ok) connectDevices = res.devices else connectError = res.error
            scanningConnect = false
        }
        scope.launch {
            scanningLan = true
            lanError = null
            val res = MystifyNative.discoverLanDevices(timeoutMs = 2500)
            if (res.ok) {
                castSpeakers = res.cast
                upnpDevices = res.upnp
            } else {
                lanError = res.error
            }
            val st = MystifyNative.getCastStatus()
            castStatus = st
            upnpVolume = (st.volumePercent / 100f).coerceIn(0f, 1f)
            scanningLan = false
        }
        scope.launch {
            val jr = MystifyNative.jamState()
            if (jr.ok) jamSession = jr.session
        }
    }

    LaunchedEffect(Unit) { scanAll() }

    Column(modifier = Modifier.fillMaxSize()) {
        Phase8TopBar(
            title = stringResource(R.string.p8_cast_title),
            subtitle = stringResource(R.string.p8_cast_subtitle),
            onBack = onBack,
            trailing = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.tone(0.10f))
                        .clickable(enabled = !scanningConnect && !scanningLan) { scanAll() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (scanningConnect || scanningLan) {
                        CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.refresh), tint = colors.text)
                    }
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Native Spotify Jam Card (upstream v0.9.9)
            item(key = "spotify_jam") {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    padding = 16.dp,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                Icon(Icons.Rounded.Groups, contentDescription = null, tint = colors.accent)
                                Column {
                                    Text(
                                        text = stringResource(R.string.p91_jam_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.text,
                                    )
                                    Text(
                                        text = jamSession?.let {
                                            stringResource(R.string.p91_jam_active_count, it.memberCount.coerceAtLeast(1))
                                        } ?: stringResource(R.string.p91_jam_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (jamSession != null) colors.success else colors.muted,
                                    )
                                }
                            }
                            if (jamBusy) {
                                CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            }
                        }

                        val activeJam = jamSession
                        if (activeJam != null) {
                            if (activeJam.shareUrl.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(SquircleShape(12.dp))
                                        .background(colors.tone(0.06f))
                                        .clickable {
                                            clipboard.setText(AnnotatedString(activeJam.shareUrl))
                                            onShowMessage(context.getString(R.string.p91_link_copied))
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = activeJam.shareUrl,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.p91_copy_link), tint = colors.accent, modifier = Modifier.size(16.dp))
                                }
                            }

                            if (activeJam.members.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    activeJam.members.forEach { member ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier.size(30.dp).clip(CircleShape).background(colors.tone(0.12f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(member.displayName.take(1).uppercase(), style = MaterialTheme.typography.labelLarge, color = colors.text)
                                            }
                                            Text(
                                                text = member.displayName + if (member.isHost) " · Host" else "",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (member.isHost) colors.accent else colors.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (activeJam.isHost && !member.isHost && !member.isMe) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = stringResource(R.string.p91_jam_kick),
                                                    tint = colors.danger,
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .clickable(enabled = !jamBusy) {
                                                            scope.launch {
                                                                jamBusy = true
                                                                val r = MystifyNative.jamKick(activeJam.sessionId, member.id)
                                                                if (r.ok) {
                                                                    val st = MystifyNative.jamState()
                                                                    if (st.ok) jamSession = st.session
                                                                } else {
                                                                    onShowMessage(LocalizedErrorMapper.localizeError(context, r.error, isOnline))
                                                                }
                                                                jamBusy = false
                                                            }
                                                        },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (activeJam.isHost) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(stringResource(R.string.p91_jam_queue_only), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                                    LiquidGlassToggle(
                                        checked = activeJam.queueOnlyMode,
                                        onCheckedChange = { qo ->
                                            scope.launch {
                                                jamBusy = true
                                                val r = MystifyNative.jamSetQueueOnly(activeJam.sessionId, qo)
                                                if (r.ok) {
                                                    jamSession = activeJam.copy(queueOnlyMode = qo)
                                                } else {
                                                    onShowMessage(LocalizedErrorMapper.localizeError(context, r.error, isOnline))
                                                }
                                                jamBusy = false
                                            }
                                        },
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(colors.danger.copy(alpha = 0.18f))
                                    .clickable(enabled = !jamBusy) {
                                        scope.launch {
                                            jamBusy = true
                                            val r = MystifyNative.jamLeave(activeJam.sessionId, endForAll = activeJam.isHost)
                                            if (r.ok) {
                                                jamSession = null
                                                onShowMessage(
                                                    context.getString(
                                                        if (activeJam.isHost) R.string.p91_jam_ended else R.string.p91_jam_left
                                                    )
                                                )
                                            } else {
                                                onShowMessage(LocalizedErrorMapper.localizeError(context, r.error, isOnline))
                                            }
                                            jamBusy = false
                                        }
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(if (activeJam.isHost) R.string.p91_jam_end else R.string.p91_jam_leave),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.danger,
                                )
                            }
                        } else {
                            // Start or join Jam
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .clickable(enabled = !jamBusy) {
                                        scope.launch {
                                            jamBusy = true
                                            val r = MystifyNative.jamStart()
                                            if (r.ok && r.session != null) {
                                                jamSession = r.session
                                            } else {
                                                onShowMessage(LocalizedErrorMapper.localizeError(context, r.error, isOnline))
                                            }
                                            jamBusy = false
                                        }
                                    }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(stringResource(R.string.p91_jam_start), style = MaterialTheme.typography.labelLarge, color = colors.ink)
                            }

                            LiquidGlassTextField(
                                value = jamInput,
                                onValueChange = { jamInput = it },
                                placeholder = stringResource(R.string.p91_jam_link_hint),
                                showClearButton = true,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                listOf(false to R.string.p91_jam_this_device, true to R.string.p91_jam_host_speaker).forEach { (remote, labelRes) ->
                                    val sel = jamListenOnHost == remote
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .background(if (sel) colors.accent.copy(alpha = 0.22f) else colors.tone(0.06f))
                                            .border(1.dp, if (sel) colors.accent else colors.tone(0.12f), CircleShape)
                                            .clickable { jamListenOnHost = remote }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(stringResource(labelRes), style = MaterialTheme.typography.labelSmall, color = if (sel) colors.accent else colors.muted, maxLines = 1)
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(if (jamInput.isNotBlank()) colors.tone(0.14f) else colors.tone(0.06f))
                                    .clickable(enabled = !jamBusy && jamInput.isNotBlank()) {
                                        scope.launch {
                                            jamBusy = true
                                            val r = MystifyNative.jamJoin(jamInput.trim(), listenOnHost = jamListenOnHost)
                                            if (r.ok && r.session != null) {
                                                jamSession = r.session
                                                jamInput = ""
                                                if (r.fellBackToControl) {
                                                    onShowMessage(context.getString(R.string.p91_jam_fallback_control))
                                                }
                                            } else {
                                                onShowMessage(LocalizedErrorMapper.localizeError(context, r.error, isOnline))
                                            }
                                            jamBusy = false
                                        }
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(stringResource(R.string.p91_jam_join), style = MaterialTheme.typography.labelLarge, color = if (jamInput.isNotBlank()) colors.text else colors.faint)
                            }
                        }
                    }
                }
            }

            // Active UPnP / Sonos Banner
            if (castStatus.active) {
                item(key = "active_cast") {
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        padding = 16.dp,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                    Icon(Icons.Rounded.CastConnected, contentDescription = null, tint = colors.accent)
                                    Column {
                                        Text(
                                            text = castStatus.deviceName.ifEmpty { stringResource(R.string.p8_upnp_section) },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = if (castStatus.sonos) "Sonos · Active" else "UPnP / DLNA · Active",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.accent,
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(colors.accent)
                                            .clickable {
                                                val action = if (upnpPaused) "resume" else "pause"
                                                scope.launch {
                                                    val r = MystifyNative.upnpCommand(action)
                                                    if (r.ok) upnpPaused = !upnpPaused
                                                    else onShowMessage(LocalizedErrorMapper.localizeError(context, r.error, isOnline))
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            if (upnpPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                            contentDescription = null,
                                            tint = colors.ink,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(colors.tone(0.12f))
                                            .clickable {
                                                scope.launch {
                                                    MystifyNative.upnpCommand("stop")
                                                    castStatus = CastSessionStatus()
                                                    upnpPaused = false
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.p8_disconnect), tint = colors.text, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
                                    LiquidGlassSlider(
                                        value = upnpVolume,
                                        onValueChange = { upnpVolume = it },
                                        onValueChangeFinished = {
                                            val pct = (upnpVolume * 100f).toLong().coerceIn(0L, 100L)
                                            scope.launch { MystifyNative.upnpCommand("volume", pct) }
                                        },
                                        scale = 0.85f,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text("${(upnpVolume * 100f).toInt()}%", style = MaterialTheme.typography.labelLarge, color = colors.muted)
                                }
                            }
                        }
                    }
                }
            }

            // Spotify Connect Section
            item(key = "connect_header") {
                SectionHeading(Icons.Rounded.Devices, stringResource(R.string.p8_connect_section))
            }

            if (scanningConnect && connectDevices.isEmpty()) {
                item(key = "connect_loading") { LoadingRow(stringResource(R.string.p8_scanning)) }
            } else if (!connectError.isNullOrEmpty() && connectDevices.isEmpty()) {
                item(key = "connect_error") { EmptyHintCard(LocalizedErrorMapper.localizeError(context, connectError, isOnline)) }
            } else if (connectDevices.isEmpty()) {
                item(key = "connect_empty") { EmptyHintCard(stringResource(R.string.p8_connect_empty)) }
            } else {
                items(connectDevices, key = { "connect_${it.id}_${it.name}" }) { dev ->
                    LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    Icon(
                                        imageVector = if (dev.kind.equals("TV", true)) Icons.Rounded.Tv else Icons.Rounded.Speaker,
                                        contentDescription = null,
                                        tint = if (dev.isActive) colors.accent else colors.muted,
                                    )
                                    Column {
                                        Text(dev.name, style = MaterialTheme.typography.bodyLarge, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = buildString {
                                                append(dev.kind)
                                                if (dev.isActive) append(" · Active")
                                                if (dev.volumePercent > 0) append(" · ${dev.volumePercent}%")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (dev.isActive) colors.accent else colors.muted,
                                        )
                                    }
                                }
                                if (!dev.isActive && !dev.isRestricted) {
                                    val okMsg = stringResource(R.string.p8_transfer_ok, dev.name)
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colors.accent)
                                            .clickable {
                                                scope.launch {
                                                    val r = MystifyNative.transferConnect(dev.id, play = true)
                                                    if (r.ok) {
                                                        onShowMessage(okMsg)
                                                        scanAll()
                                                    } else {
                                                        onShowMessage(LocalizedErrorMapper.localizeError(context, r.error, isOnline))
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Text(stringResource(R.string.p8_transfer), style = MaterialTheme.typography.labelLarge, color = colors.ink)
                                    }
                                }
                            }

                            if (dev.isActive && !dev.isRestricted) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MiniIconBtn(Icons.Rounded.SkipPrevious) {
                                        scope.launch { MystifyNative.connectCommand("previous", deviceId = dev.id) }
                                    }
                                    MiniIconBtn(Icons.Rounded.Pause) {
                                        scope.launch { MystifyNative.connectCommand("pause", deviceId = dev.id) }
                                    }
                                    MiniIconBtn(Icons.Rounded.PlayArrow) {
                                        scope.launch { MystifyNative.connectCommand("play", deviceId = dev.id) }
                                    }
                                    MiniIconBtn(Icons.Rounded.SkipNext) {
                                        scope.launch { MystifyNative.connectCommand("next", deviceId = dev.id) }
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text("${dev.volumePercent}%", style = MaterialTheme.typography.labelSmall, color = colors.muted)
                                }
                                }
                            }
                        }
                    }
                }
            }

            // Google Cast Speakers Section
            item(key = "cast_header") {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeading(Icons.Rounded.Cast, stringResource(R.string.p8_cast_section))
            }

            if (scanningLan && castSpeakers.isEmpty() && upnpDevices.isEmpty()) {
                item(key = "lan_loading") { LoadingRow(stringResource(R.string.p8_scanning)) }
            } else if (castSpeakers.isEmpty()) {
                item(key = "cast_empty") {
    EmptyHintCard(
        if (lanError != null) LocalizedErrorMapper.localizeError(context, lanError, isOnline)
        else stringResource(R.string.p8_lan_empty),
    )
}
            } else {
                items(castSpeakers, key = { "cast_${it.id}" }) { speaker ->
                    LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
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
                                Icon(
                                    imageVector = if (speaker.video) Icons.Rounded.Tv else Icons.Rounded.Speaker,
                                    contentDescription = null,
                                    tint = colors.accent,
                                )
                                Column {
                                    Text(speaker.name, style = MaterialTheme.typography.bodyLarge, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(speaker.model.ifEmpty { "Google Cast" }, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                                }
                            }
                            val launchedMsg = stringResource(R.string.p8_cast_launched, speaker.name)
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.tone(0.12f))
                                    .border(1.dp, colors.accent.copy(alpha = 0.5f), CircleShape)
                                    .clickable {
                                        scope.launch {
                                            val r = MystifyNative.startCastSpeaker(speaker.id)
                                            if (r.ok) onShowMessage(launchedMsg)
                                            else onShowMessage(LocalizedErrorMapper.localizeError(context, r.error, isOnline))
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(stringResource(R.string.p8_cast_btn), style = MaterialTheme.typography.labelLarge, color = colors.text)
                            }
                        }
                    }
                }
            }

            // UPnP / DLNA / Sonos Section
            item(key = "upnp_header") {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeading(Icons.Rounded.Speaker, stringResource(R.string.p8_upnp_section))
            }

            if (upnpDevices.isEmpty() && !scanningLan) {
                item(key = "upnp_empty") { EmptyHintCard(stringResource(R.string.p8_upnp_empty)) }
            } else {
                items(upnpDevices, key = { "upnp_${it.id}" }) { dev ->
                    LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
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
                                Icon(Icons.Rounded.Speaker, contentDescription = null, tint = if (dev.sonos) colors.accent else colors.text)
                                Column {
                                    Text(dev.name, style = MaterialTheme.typography.bodyLarge, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        buildString {
                                            append(if (dev.sonos) "Sonos" else "Speaker")
                                            if (dev.model.isNotEmpty()) append(" · ${dev.model}")
                                            if (dev.groupMembers > 1) append(" · +${dev.groupMembers - 1}")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            val castingMsg = stringResource(R.string.p8_cast_launched, dev.name)
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .clickable {
                                        scope.launch {
                                            val st = MystifyNative.castUpnpTrack(dev.id)
                                            if (st.active) {
                                                castStatus = st
                                                upnpPaused = false
                                                upnpVolume = (st.volumePercent / 100f).coerceIn(0f, 1f)
                                                onShowMessage(castingMsg)
                                            } else {
                                                onShowMessage(LocalizedErrorMapper.localizeError(context, st.error, isOnline))
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(stringResource(R.string.p8_cast_btn), style = MaterialTheme.typography.labelLarge, color = colors.ink)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. Theme Studio Screen (12 Gallery Themes + 15 Presets + CSS Editor)

@Composable
fun ThemeStudioScreen(
    activeSkin: MystifySkin,
    selectedPresetId: String?,
    selectedGalleryId: String?,
    glassOpacity: Float,
    customCss: String,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onSkinChange: (MystifySkin) -> Unit,
    onPresetSelect: (String?) -> Unit,
    onGallerySelect: (String?) -> Unit,
    onGlassOpacityChange: (Float) -> Unit,
    onApplyCss: (String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current
    val isOnline = LocalIsOnline.current
    val scope = rememberCoroutineScope()
    var cssDraft by remember(customCss) { mutableStateOf(customCss) }
    var themeUrl by remember { mutableStateOf("") }
    var installingTheme by remember { mutableStateOf(false) }
    var selectedSchemeName by remember { mutableStateOf<String?>(null) }
    var settingOverrides by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val parsedPreview = remember(cssDraft) { parseCssTheme(cssDraft) }
    val schemes = remember(cssDraft) { parseThemeSchemes(cssDraft) }
    val themeSettings = remember(cssDraft) { parseThemeSettings(cssDraft) }
    val contrastRatio = remember(colors.text, colors.panel) { wcagContrastRatio(colors.text, colors.panel) }
    val contrastGrade = remember(contrastRatio) { wcagContrastGrade(contrastRatio) }

    Column(modifier = Modifier.fillMaxSize()) {
        Phase8TopBar(
            title = stringResource(R.string.p8_theme_studio_title),
            subtitle = stringResource(R.string.p8_theme_studio_subtitle),
            onBack = onBack,
            trailing = {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (contrastRatio >= 4.5f) colors.success.copy(alpha = 0.18f)
                            else colors.danger.copy(alpha = 0.18f)
                        )
                        .border(
                            1.dp,
                            if (contrastRatio >= 4.5f) colors.success.copy(alpha = 0.5f) else colors.danger.copy(alpha = 0.5f),
                            CircleShape,
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f:1 · %s", contrastRatio, contrastGrade),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (contrastRatio >= 4.5f) colors.success else colors.danger,
                    )
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomPadding)),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Skin & Glass Opacity
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeading(Icons.Rounded.AutoAwesome, stringResource(R.string.skin_section_title))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StudioChip(
                            label = stringResource(R.string.skin_liquid_glass),
                            selected = activeSkin == MystifySkin.LIQUID_GLASS,
                            onClick = { onSkinChange(MystifySkin.LIQUID_GLASS) },
                            modifier = Modifier.weight(1f),
                        )
                        StudioChip(
                            label = stringResource(R.string.skin_mystify_flat),
                            selected = activeSkin == MystifySkin.MYSTIFY_FLAT,
                            onClick = { onSkinChange(MystifySkin.MYSTIFY_FLAT) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.p8_glass_opacity), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                        Text("${(glassOpacity * 100f).toInt()}%", style = MaterialTheme.typography.labelLarge, color = colors.accent)
                    }
                    LiquidGlassSlider(
                        value = glassOpacity,
                        onValueChange = onGlassOpacityChange,
                        valueRange = 0.4f..1.4f,
                        scale = 0.88f,
                    )
                }
            }

            // 12 Gallery Themes
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionHeading(Icons.Rounded.Palette, stringResource(R.string.p8_gallery_title))
                        if (selectedGalleryId != null) {
                            Text(
                                text = stringResource(R.string.preset_default),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.accent,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onGallerySelect(null) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    MYSTIFY_GALLERY_THEMES.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { gallery ->
                                GalleryThemeCard(
                                    theme = gallery,
                                    selected = selectedGalleryId == gallery.id,
                                    onClick = { onGallerySelect(gallery.id) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // 15 Built-in Presets
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeading(Icons.Rounded.ColorLens, stringResource(R.string.presets_section_title))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PresetMiniCard(
                            name = stringResource(R.string.preset_default),
                            palette = MystifyPalette.resolve(activeSkin, null),
                            selected = selectedGalleryId == null && selectedPresetId == null,
                            onClick = {
                                onGallerySelect(null)
                                onPresetSelect(null)
                            },
                        )
                        MystifyPreset.All.forEach { preset ->
                            PresetMiniCard(
                                name = preset.name,
                                palette = MystifyPalette.resolve(activeSkin, preset),
                                selected = selectedGalleryId == null && selectedPresetId == preset.id,
                                onClick = {
                                    onGallerySelect(null)
                                    onPresetSelect(preset.id)
                                },
                            )
                        }
                    }
                }
            }

            // Install theme from HTTPS URL + @scheme switcher + @setting controls
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeading(Icons.Rounded.Code, stringResource(R.string.p97_install_from_url))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LiquidGlassTextField(
                            value = themeUrl,
                            onValueChange = { themeUrl = it },
                            placeholder = "https://…/theme.css",
                            modifier = Modifier.weight(1f),
                        )
                        val installedMsg = stringResource(R.string.p97_style_installed)
                        val installErrMsg = stringResource(R.string.p97_style_install_failed)
                        MystifyGlassButton(
                            label = if (installingTheme) "…" else stringResource(R.string.p97_install_btn),
                            enabled = !installingTheme && themeUrl.isNotBlank(),
                            style = GlassButtonStyle.Prominent,
                            minHeight = 42.dp,
                            onClick = {
                                val target = themeUrl.trim()
                                installingTheme = true
                                scope.launch {
                                    val res = fetchRemoteStyleFromUrl(target)
                                    installingTheme = false
                                    res.onSuccess { fetched ->
                                        cssDraft = fetched
                                        selectedSchemeName = null
                                        settingOverrides = emptyMap()
                                        onApplyCss(fetched)
                                        themeUrl = ""
                                        onShowMessage(installedMsg)
                                    }.onFailure { err ->
                                        onShowMessage("$installErrMsg: ${LocalizedErrorMapper.localizeError(context, err.message, isOnline)}".trim())
                                    }
                                }
                            },
                        )
                    }

                    if (schemes.size >= 2) {
                        Text(
                            text = stringResource(R.string.p97_color_schemes),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.muted,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            schemes.forEach { scheme ->
                                StudioChip(
                                    label = scheme.name,
                                    selected = selectedSchemeName == scheme.name,
                                    onClick = {
                                        selectedSchemeName = scheme.name
                                        onApplyCss(applyThemeSchemeAndSettings(cssDraft, scheme, settingOverrides))
                                    },
                                )
                            }
                        }
                    }

                    if (themeSettings.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.p97_theme_controls),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.muted,
                        )
                        themeSettings.forEach { setting ->
                            val activeScheme = schemes.firstOrNull { it.name == selectedSchemeName }
                            when (val kind = setting.kind) {
                                is ThemeSettingKind.Slider -> {
                                    val cur = settingOverrides[setting.key]
                                        ?.removeSuffix(kind.unit)
                                        ?.toFloatOrNull()
                                        ?: kind.defaultValue
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(setting.label, style = MaterialTheme.typography.bodySmall, color = colors.text)
                                            Text("${cur.toInt()}${kind.unit}", style = MaterialTheme.typography.labelSmall, color = colors.accent)
                                        }
                                        LiquidGlassSlider(
                                            value = cur,
                                            valueRange = kind.min..kind.max,
                                            onValueChange = { v ->
                                                val nextMap = settingOverrides + (setting.key to "${v.toInt()}${kind.unit}")
                                                settingOverrides = nextMap
                                                onApplyCss(applyThemeSchemeAndSettings(cssDraft, activeScheme, nextMap))
                                            },
                                            scale = 0.82f,
                                        )
                                    }
                                }
                                is ThemeSettingKind.Toggle -> {
                                    val cur = settingOverrides[setting.key]?.let { it == "1" || it == "true" } ?: kind.defaultValue
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(setting.label, style = MaterialTheme.typography.bodySmall, color = colors.text)
                                        LiquidGlassToggle(
                                            checked = cur,
                                            onCheckedChange = { on ->
                                                val nextMap = settingOverrides + (setting.key to if (on) "1" else "0")
                                                settingOverrides = nextMap
                                                onApplyCss(applyThemeSchemeAndSettings(cssDraft, activeScheme, nextMap))
                                            },
                                        )
                                    }
                                }
                                is ThemeSettingKind.ColorPick -> {
                                    val swatches = listOf(kind.defaultHex, "#35E6FF", "#1ED760", "#FFC27A", "#FF6B9E", "#B388FF").distinct()
                                    val cur = settingOverrides[setting.key] ?: kind.defaultHex
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(setting.label, style = MaterialTheme.typography.bodySmall, color = colors.text)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            swatches.forEach { hex ->
                                                val swatchColor = com.mystify.android.ui.theme.parseCssColor(hex) ?: colors.accent
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(swatchColor)
                                                        .border(
                                                            width = if (cur.equals(hex, ignoreCase = true)) 2.dp else 1.dp,
                                                            color = if (cur.equals(hex, ignoreCase = true)) colors.text else Color.Transparent,
                                                            shape = CircleShape,
                                                        )
                                                        .clickable {
                                                            val nextMap = settingOverrides + (setting.key to hex)
                                                            settingOverrides = nextMap
                                                            onApplyCss(applyThemeSchemeAndSettings(cssDraft, activeScheme, nextMap))
                                                        },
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

            // Inline Custom CSS Editor
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SectionHeading(Icons.Rounded.Code, stringResource(R.string.p8_css_editor_title))
                        Text(
                            text = stringResource(R.string.p8_css_vars_count, parsedPreview.rawVars.size),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent,
                        )
                    }
                    Text(
                        text = stringResource(R.string.p8_css_editor_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                    LiquidGlassTextField(
                        value = cssDraft,
                        onValueChange = { cssDraft = it },
                        placeholder = "--accent: #35E6FF;\n--bg-top: #0D1B2A;\n--panel-radius: 20px;",
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            color = colors.text,
                            fontFamily = FontFamily.Monospace,
                        ),
                        singleLine = false,
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val appliedMsg = stringResource(R.string.p8_css_applied)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(SquircleShape(12.dp))
                                .background(colors.accent)
                                .clickable {
                                    onApplyCss(cssDraft)
                                    onShowMessage(appliedMsg)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(R.string.p8_apply_css), style = MaterialTheme.typography.labelLarge, color = colors.ink)
                        }
                        Box(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(SquircleShape(12.dp))
                                .background(colors.tone(0.10f))
                                .clickable {
                                    cssDraft = ""
                                    onApplyCss("")
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(R.string.p8_reset_css), style = MaterialTheme.typography.labelLarge, color = colors.text)
                        }
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(SquircleShape(12.dp))
                                .background(colors.tone(0.10f))
                                .clickable {
                                    val cssToShare = cssDraft.ifBlank {
                                        exportPaletteToCss(
                                            name = "Mystify Custom",
                                            skin = activeSkin,
                                            palette = colors,
                                            panelRadiusDp = if (activeSkin == MystifySkin.LIQUID_GLASS) 26f else 12f,
                                        )
                                    }
                                    runCatching {
                                        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                                        val file = File(dir, "mystify_theme.css")
                                        file.writeText(cssToShare)
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                        StatsCardRenderer.shareFileUri(context, uri, "text/css", "Mystify CSS")
                                    }.onFailure { err ->
                                        onShowMessage(LocalizedErrorMapper.localizeError(context, err.message, isOnline))
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.p8_share_css), tint = colors.text, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. Plugins Sandbox Screen

@Composable
fun PluginsScreen(
    plugins: List<MystifyPlugin>,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onTogglePlugin: (String, Boolean) -> Unit,
    onAddPlugin: (MystifyPlugin) -> Unit,
    onDeletePlugin: (String) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val scope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }
    var installUrl by remember { mutableStateOf("") }
    var installing by remember { mutableStateOf(false) }
    var consoleExpanded by remember { mutableStateOf(false) }
    var consoleLogs by remember {
        mutableStateOf(
            listOf(
                ExtensionLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    level = ExtensionLogLevel.INFO,
                    source = "extensions",
                    message = "Loaded ${plugins.count { it.enabled }} active extension(s).",
                )
            )
        )
    }
    val currentHour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val mergedCss = remember(plugins, currentHour) { mergeActivePluginCss(plugins, currentHour) }

    fun appendLog(level: ExtensionLogLevel, source: String, message: String) {
        consoleLogs = (consoleLogs + ExtensionLogEntry(System.currentTimeMillis(), level, source, message)).takeLast(40)
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var cssHook by remember { mutableStateOf("--accent: #35E6FF;") }
        LiquidGlassModal(
            onDismissRequest = { showAddDialog = false },
            title = {
                Text(
                    stringResource(R.string.p8_add_plugin),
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
                        onClick = { showAddDialog = false },
                        style = GlassButtonStyle.Glass,
                        modifier = Modifier.weight(1f),
                    )
                    MystifyGlassButton(
                        label = stringResource(R.string.create),
                        enabled = name.isNotBlank() && cssHook.isNotBlank(),
                        onClick = {
                            val slug = name.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-") + "-${System.currentTimeMillis() % 10000}"
                            onAddPlugin(
                                MystifyPlugin(
                                    id = slug,
                                    name = name.trim(),
                                    version = "1.0.0",
                                    author = "Custom",
                                    description = description.trim().ifEmpty { "Custom style extension" },
                                    enabled = true,
                                    builtIn = false,
                                    cssHook = cssHook.trim(),
                                )
                            )
                            showAddDialog = false
                        },
                        style = GlassButtonStyle.Prominent,
                        modifier = Modifier.weight(1f),
                    )
                }
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidGlassTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = stringResource(R.string.p8_plugin_name),
                )
                LiquidGlassTextField(
                    value = description,
                    onValueChange = { description = it },
                    placeholder = stringResource(R.string.p8_plugin_desc),
                )
                LiquidGlassTextField(
                    value = cssHook,
                    onValueChange = { cssHook = it },
                    placeholder = stringResource(R.string.p8_plugin_css_hook),
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    singleLine = false,
                    minLines = 3,
                    maxLines = 6,
                )
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Phase8TopBar(
            title = stringResource(R.string.p8_plugins_title),
            subtitle = stringResource(R.string.p8_plugins_subtitle),
            onBack = onBack,
            trailing = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable { showAddDialog = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.p8_add_plugin), tint = colors.ink)
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "install_url") {
                LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LiquidGlassTextField(
                            value = installUrl,
                            onValueChange = { installUrl = it },
                            placeholder = "https://…/extension.css",
                            modifier = Modifier.weight(1f),
                        )
                        MystifyGlassButton(
                            label = if (installing) "…" else stringResource(R.string.p97_install_btn),
                            enabled = !installing && installUrl.isNotBlank(),
                            style = GlassButtonStyle.Prominent,
                            minHeight = 42.dp,
                            onClick = {
                                val target = installUrl.trim()
                                installing = true
                                scope.launch {
                                    val res = fetchRemoteStyleFromUrl(target)
                                    installing = false
                                    res.onSuccess { fetched ->
                                        val fallback = target.substringAfterLast('/').substringBefore('?').removeSuffix(".css")
                                        val (name, author, desc) = parseRemoteCssMetadata(fetched, fallback)
                                        val slug = name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-") + "-${System.currentTimeMillis() % 10000}"
                                        onAddPlugin(
                                            MystifyPlugin(
                                                id = slug,
                                                name = name,
                                                version = "1.0.0",
                                                author = author,
                                                description = desc.ifEmpty { "Installed from HTTPS link" },
                                                enabled = true,
                                                builtIn = false,
                                                cssHook = fetched,
                                            )
                                        )
                                        installUrl = ""
                                        appendLog(ExtensionLogLevel.INFO, name, "Installed (${fetched.length} chars)")
                                    }.onFailure { err ->
                                        appendLog(ExtensionLogLevel.ERROR, "installer", err.message ?: "Install failed")
                                        consoleExpanded = true
                                    }
                                }
                            },
                        )
                    }
                }
            }

            items(plugins, key = { it.id }) { plugin ->
                LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                Icon(Icons.Rounded.Extension, contentDescription = null, tint = if (plugin.enabled) colors.accent else colors.muted)
                                Column {
                                    Text(localizedPluginName(plugin), style = MaterialTheme.typography.bodyLarge, color = colors.text)
                                    Text(
                                        text = "v${plugin.version} · ${plugin.author} · " + stringResource(
                                            if (plugin.builtIn) R.string.plugin_tag_builtin else R.string.plugin_tag_custom
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.muted,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!plugin.builtIn) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(colors.tone(0.08f))
                                            .clickable { onDeletePlugin(plugin.id) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = colors.danger, modifier = Modifier.size(18.dp))
                                    }
                                }
                                LiquidGlassToggle(
                                    checked = plugin.enabled,
                                    onCheckedChange = { onTogglePlugin(plugin.id, it) },
                                )
                            }
                        }
                        if (plugin.description.isNotEmpty()) {
                            Text(localizedPluginDesc(plugin), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        }
                        if (plugin.cssHook.isNotEmpty()) {
                            Text(
                                text = plugin.cssHook,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = colors.faint,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            item(key = "merged_css") {
                LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeading(Icons.Rounded.Code, stringResource(R.string.p8_merged_css_title))
                        Text(
                            text = mergedCss.ifEmpty { stringResource(R.string.p8_no_active_plugin_css) },
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = if (mergedCss.isEmpty()) colors.faint else colors.accent,
                        )
                    }
                }
            }

            item(key = "console_inspector") {
                CollapsibleSettingsSection(
                    icon = Icons.Rounded.Code,
                    title = stringResource(R.string.p97_console_title, consoleLogs.size),
                    initiallyExpanded = consoleExpanded,
                    forceExpanded = consoleExpanded,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.p97_console_hooks, plugins.count { it.enabled }),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.muted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.p97_reload),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.accent,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        appendLog(
                                            ExtensionLogLevel.INFO,
                                            "inspector",
                                            "Reloaded ${plugins.count { it.enabled }} active extension(s) · ${mergedCss.length} chars",
                                        )
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                            Text(
                                text = stringResource(R.string.p96_clear_section),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.danger,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { consoleLogs = emptyList() }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (consoleLogs.isEmpty()) {
                        Text(stringResource(R.string.p97_console_empty), style = MaterialTheme.typography.bodySmall, color = colors.faint)
                    } else {
                        consoleLogs.takeLast(12).reversed().forEach { entry ->
                            val badgeColor = when (entry.level) {
                                ExtensionLogLevel.INFO -> colors.accent
                                ExtensionLogLevel.WARN -> Color(0xFFFFC27A)
                                ExtensionLogLevel.ERROR -> colors.danger
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = "[${entry.level.name}]",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = badgeColor,
                                )
                                Text(
                                    text = "${entry.source}: ${entry.message}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = colors.text,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 4. Clean Organized Settings Hub (Appearance, Audio, Connections, Language, About)

private enum class SettingsTab(val labelRes: Int) {
    ALL(R.string.filter_all),
    APPEARANCE(R.string.p8_tab_appearance),
    AUDIO(R.string.p8_tab_audio),
    STORAGE(R.string.p97_tab_storage),
    CONNECTIONS(R.string.p94_tab_connections),
    LANGUAGE(R.string.p8_tab_language),
    ABOUT(R.string.p94_tab_about),
}

@Composable
private fun CollapsibleSettingsSection(
    icon: ImageVector,
    title: String,
    initiallyExpanded: Boolean = true,
    forceExpanded: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = LocalMystifyColors.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val isOpen = forceExpanded || expanded
    LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !isOpen },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SectionHeading(icon, title)
                Icon(
                    imageVector = if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = colors.muted,
                    modifier = Modifier.size(20.dp),
                )
            }
            AnimatedVisibility(
                visible = isOpen,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
fun SettingsHubScreen(
    activeSkin: MystifySkin,
    glassQuality: GlassQuality = GlassQuality.HIGH,
    coverCacheLimitMb: Int = 100,
    audioQuality: AudioQualityOption,
    dynamicAccentEnabled: Boolean,
    dynamicAccentScope: DynamicAccentScope = DynamicAccentScope.WHOLE_APP,
    coverShapeStyle: CoverShapeStyle = CoverShapeStyle.ROUNDED,
    canvasEnabled: Boolean,
    visualizerEnabled: Boolean,
    visualizerStyle: VisualizerStyle = VisualizerStyle.BARS,
    visualizerPalette: VisualizerPalette = VisualizerPalette.COVER,
    activeDeviceLabel: String,
    eqSummary: String,
    activeLanguageTag: String,
    enabledPluginsCount: Int,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onSkinChange: (MystifySkin) -> Unit,
    onGlassQualityChange: (GlassQuality) -> Unit = {},
    onCoverCacheLimitChange: (Int) -> Unit = {},
    onSelectQuality: (AudioQualityOption) -> Unit,
    onOpenThemeStudio: () -> Unit,
    onOpenCast: () -> Unit,
    onOpenPlugins: () -> Unit,
    onDynamicAccentChange: (Boolean) -> Unit,
    onDynamicAccentScopeChange: (DynamicAccentScope) -> Unit = {},
    onCoverShapeStyleChange: (CoverShapeStyle) -> Unit = {},
    onCanvasChange: (Boolean) -> Unit,
    onVisualizerChange: (Boolean) -> Unit,
    onVisualizerStyleChange: (VisualizerStyle) -> Unit = {},
    onVisualizerPaletteChange: (VisualizerPalette) -> Unit = {},
    onSelectLanguage: (String) -> Unit,
    onCheckUpdates: () -> Unit = {},
    updateChecking: Boolean = false,
    privateSessionEnabled: Boolean = false,
    onPrivateSessionChange: (Boolean) -> Unit = {},
    hideLyricsToolbar: Boolean = false,
    onHideLyricsToolbarChange: (Boolean) -> Unit = {},
    keepQueueOnSwitch: Boolean = false,
    onKeepQueueOnSwitchChange: (Boolean) -> Unit = {},
    lyricsProvider: com.mystify.android.core.LyricsProviderOption = com.mystify.android.core.LyricsProviderOption.AUTO,
    onLyricsProviderChange: (com.mystify.android.core.LyricsProviderOption) -> Unit = {},
    lyricInactiveOpacity: Float = 0.55f,
    onLyricInactiveOpacityChange: (Float) -> Unit = {},
    lyricGlowIntensity: Float = 0.75f,
    onLyricGlowIntensityChange: (Float) -> Unit = {},
    onShowMessage: (String) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current

    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(SettingsTab.ALL) }
    var showQualityModal by remember { mutableStateOf(false) }
    var crashReports by remember { mutableStateOf<List<CrashReportEntry>>(emptyList()) }
    var expandedCrash by remember { mutableStateOf<CrashReportEntry?>(null) }

    LaunchedEffect(Unit) {
        crashReports = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            CrashReporter.listReports(context)
        }
    }

    val q = query.trim().lowercase(Locale.US)
    fun showSection(tab: SettingsTab, keywords: String): Boolean {
        val tabMatch = selectedTab == SettingsTab.ALL || selectedTab == tab
        if (!tabMatch) return false
        return q.isEmpty() || keywords.contains(q)
    }

    if (showQualityModal) {
        LiquidGlassModal(
            onDismissRequest = { showQualityModal = false },
            title = {
                Text(
                    stringResource(R.string.audio_quality_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                )
            },
            buttons = {
                MystifyGlassButton(
                    label = stringResource(R.string.cancel),
                    onClick = { showQualityModal = false },
                    style = GlassButtonStyle.Glass,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioQualityOption.entries.forEach { opt ->
                    val selected = opt == audioQuality
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SquircleShape(14.dp))
                            .background(if (selected) colors.accent.copy(alpha = 0.24f) else colors.tone(0.12f))
                            .border(
                                width = 1.dp,
                                color = if (selected) colors.accent else colors.tone(0.20f),
                                shape = SquircleShape(14.dp),
                            )
                            .clickable {
                                onSelectQuality(opt)
                                showQualityModal = false
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(opt.labelRes), style = MaterialTheme.typography.bodyLarge, color = colors.text)
                            Text(stringResource(opt.detailRes), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        }
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent)
                        }
                    }
                }
            }
        }
    }

    expandedCrash?.let { report ->
        LiquidGlassModal(
            onDismissRequest = { expandedCrash = null },
            title = {
                Text(
                    report.timestampLabel,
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
                        onClick = { expandedCrash = null },
                        style = GlassButtonStyle.Glass,
                        modifier = Modifier.weight(1f),
                    )
                    MystifyGlassButton(
                        label = stringResource(R.string.p8_share_report),
                        onClick = {
                            runCatching {
                                val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                                val out = File(dir, report.filename)
                                out.writeText(report.content)
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", out)
                                StatsCardRenderer.shareFileUri(context, uri, "text/plain", "Issue Report")
                            }
                        },
                        style = GlassButtonStyle.Prominent,
                        modifier = Modifier.weight(1.2f),
                    )
                }
            },
        ) {
            Text(
                text = report.content.take(2500),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = colors.muted,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .verticalScroll(rememberScrollState()),
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Phase8TopBar(
            title = stringResource(R.string.p8_settings_title),
            subtitle = null,
            onBack = onBack,
        )

        // Live Liquid Glass search bar
        LiquidGlassTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(R.string.p8_settings_search_hint),
            leadingIcon = Icons.Rounded.Search,
            showClearButton = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Segmented category tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SettingsTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) colors.accent else colors.tone(0.08f))
                        .clickable { selectedTab = tab }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) colors.ink else colors.text,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomPadding)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Appearance
            if (showSection(SettingsTab.APPEARANCE, "theme skin gallery accent color dynamic canvas glass appearance flat style quality square cover lyrics toolbar buttons")) {
                CollapsibleSettingsSection(
                    icon = Icons.Rounded.Palette,
                    title = stringResource(R.string.p8_tab_appearance),
                    initiallyExpanded = true,
                    forceExpanded = q.isNotEmpty() || selectedTab == SettingsTab.APPEARANCE,
                ) {
                    LiquidGlassSegmented(
                        options = listOf(
                            stringResource(R.string.skin_liquid_glass),
                            stringResource(R.string.skin_mystify_flat),
                        ),
                        selectedIndex = if (activeSkin == MystifySkin.LIQUID_GLASS) 0 else 1,
                        onSelect = { idx ->
                            onSkinChange(if (idx == 0) MystifySkin.LIQUID_GLASS else MystifySkin.MYSTIFY_FLAT)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.p97_visual_quality_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.muted,
                    )
                    LiquidGlassSegmented(
                        options = listOf(
                            stringResource(R.string.p97_quality_high),
                            stringResource(R.string.p97_quality_reduced),
                            stringResource(R.string.p97_quality_low),
                        ),
                        selectedIndex = GlassQuality.entries.indexOf(glassQuality).coerceAtLeast(0),
                        onSelect = { idx -> onGlassQualityChange(GlassQuality.entries[idx]) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LauncherRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = stringResource(R.string.p8_theme_studio_title),
                        subtitle = stringResource(R.string.p8_theme_studio_subtitle),
                        onClick = onOpenThemeStudio,
                    )
                    ToggleSettingRow(
                        icon = Icons.Rounded.ColorLens,
                        title = stringResource(R.string.dynamic_accent_title),
                        subtitle = stringResource(R.string.dynamic_accent_desc),
                        checked = dynamicAccentEnabled,
                        onCheckedChange = onDynamicAccentChange,
                    )
                    if (dynamicAccentEnabled) {
                        Text(
                            text = stringResource(R.string.p96_accent_scope_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.muted,
                        )
                        LiquidGlassSegmented(
                            options = listOf(
                                stringResource(R.string.p96_accent_whole_app),
                                stringResource(R.string.p96_accent_now_playing),
                            ),
                            selectedIndex = if (dynamicAccentScope == DynamicAccentScope.WHOLE_APP) 0 else 1,
                            onSelect = { idx ->
                                onDynamicAccentScopeChange(
                                    if (idx == 0) DynamicAccentScope.WHOLE_APP else DynamicAccentScope.NOW_PLAYING_ONLY
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text(
                        text = stringResource(R.string.p96_cover_shape_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.muted,
                    )
                    LiquidGlassSegmented(
                        options = listOf(
                            stringResource(R.string.p96_cover_rounded),
                            stringResource(R.string.p97_cover_square),
                            stringResource(R.string.p96_cover_circle),
                            stringResource(R.string.p107_cover_vinyl),
                        ),
                        selectedIndex = CoverShapeStyle.entries.indexOf(coverShapeStyle).coerceAtLeast(0),
                        onSelect = { idx -> onCoverShapeStyleChange(CoverShapeStyle.entries[idx]) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ToggleSettingRow(
                        icon = Icons.Rounded.Movie,
                        title = stringResource(R.string.canvas_toggle_title),
                        subtitle = stringResource(R.string.canvas_toggle_desc),
                        checked = canvasEnabled,
                        onCheckedChange = onCanvasChange,
                    )
                    ToggleSettingRow(
                        icon = Icons.Rounded.QueueMusic,
                        title = stringResource(R.string.p107_keep_queue_title),
                        subtitle = stringResource(R.string.p107_keep_queue_desc),
                        checked = keepQueueOnSwitch,
                        onCheckedChange = onKeepQueueOnSwitchChange,
                    )
                    ToggleSettingRow(
                        icon = Icons.Rounded.Lyrics,
                        title = stringResource(R.string.p103_hide_lyrics_bar_title),
                        subtitle = stringResource(R.string.p103_hide_lyrics_bar_desc),
                        checked = hideLyricsToolbar,
                        onCheckedChange = onHideLyricsToolbarChange,
                    )
                    Text(
                        text = stringResource(R.string.p107_lyrics_provider_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.muted,
                    )
                    LiquidGlassSegmented(
                        options = listOf(
                            stringResource(R.string.p107_lyrics_provider_auto),
                            "Spotify",
                            "LRCLIB",
                            "lrc.red",
                            "Lyrics+",
                        ),
                        selectedIndex = com.mystify.android.core.LyricsProviderOption.entries.indexOf(lyricsProvider).coerceAtLeast(0),
                        onSelect = { idx -> onLyricsProviderChange(com.mystify.android.core.LyricsProviderOption.entries[idx]) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.p107_lyric_inactive_opacity, (lyricInactiveOpacity * 100f).toInt()),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.muted,
                    )
                    com.mystify.android.ui.components.LiquidGlassSlider(
                        value = ((lyricInactiveOpacity - 0.25f) / 0.60f).coerceIn(0f, 1f),
                        onValueChange = { f -> onLyricInactiveOpacityChange((0.25f + f * 0.60f).coerceIn(0.25f, 0.85f)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.p107_lyric_glow_intensity, (lyricGlowIntensity * 100f).toInt()),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.muted,
                    )
                    com.mystify.android.ui.components.LiquidGlassSlider(
                        value = lyricGlowIntensity.coerceIn(0f, 1f),
                        onValueChange = { f -> onLyricGlowIntensityChange(f.coerceIn(0f, 1f)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Storage & Cache
            if (showSection(SettingsTab.STORAGE, "storage cache clear audio covers pages downloads history limit space")) {
                val storageScope = rememberCoroutineScope()
                var storage by remember { mutableStateOf(StorageBreakdown()) }
                val clearedMsg = stringResource(R.string.p97_cache_cleared)
                LaunchedEffect(Unit) {
                    storage = StorageCacheManager.breakdown(context)
                }
                CollapsibleSettingsSection(
                    icon = Icons.Rounded.FolderOpen,
                    title = stringResource(R.string.p97_tab_storage),
                    initiallyExpanded = false,
                    forceExpanded = q.isNotEmpty() || selectedTab == SettingsTab.STORAGE,
                ) {
                    StorageCacheRow(
                        label = stringResource(R.string.p97_cache_audio),
                        sizeText = formatBytesReadable(storage.audioBytes),
                        clearLabel = stringResource(R.string.p96_clear_section),
                        onClear = {
                            storageScope.launch {
                                StorageCacheManager.clearAudio(context)
                                storage = StorageCacheManager.breakdown(context)
                                onShowMessage(clearedMsg)
                            }
                        },
                    )
                    StorageCacheRow(
                        label = stringResource(R.string.p97_cache_covers),
                        sizeText = formatBytesReadable(storage.coverBytes),
                        clearLabel = stringResource(R.string.p96_clear_section),
                        onClear = {
                            storageScope.launch {
                                StorageCacheManager.clearCovers(context)
                                storage = StorageCacheManager.breakdown(context)
                                onShowMessage(clearedMsg)
                            }
                        },
                    )
                    StorageCacheRow(
                        label = stringResource(R.string.p97_cache_pages),
                        sizeText = formatBytesReadable(storage.pageBytes),
                        clearLabel = stringResource(R.string.p96_clear_section),
                        onClear = {
                            storageScope.launch {
                                StorageCacheManager.clearPages(context)
                                storage = StorageCacheManager.breakdown(context)
                                onShowMessage(clearedMsg)
                            }
                        },
                    )
                    InfoPairRow(
                        icon = Icons.Rounded.Memory,
                        label = stringResource(R.string.p97_storage_downloads),
                        value = formatBytesReadable(storage.downloadsBytes),
                        valueColor = colors.muted,
                    )
                    InfoPairRow(
                        icon = Icons.Rounded.Memory,
                        label = stringResource(R.string.p97_storage_history),
                        value = formatBytesReadable(storage.historyBytes),
                        valueColor = colors.muted,
                    )
                    Text(
                        text = stringResource(R.string.p97_cover_limit_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.muted,
                    )
                    val limitIdx = COVER_CACHE_LIMIT_OPTIONS_MB.indexOf(coverCacheLimitMb).takeIf { it >= 0 } ?: 1
                    LiquidGlassSegmented(
                        options = COVER_CACHE_LIMIT_OPTIONS_MB.map { "$it MB" },
                        selectedIndex = limitIdx,
                        onSelect = { idx -> onCoverCacheLimitChange(COVER_CACHE_LIMIT_OPTIONS_MB[idx]) },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Permanent local song downloads folder selector (SAF)
                    var exportFolderLabel by remember {
                        mutableStateOf(LocalExportManager.friendlyFolderLabel(LocalExportManager.getSavedTreeUri(context)))
                    }
                    var hasCustomExportFolder by remember {
                        mutableStateOf(LocalExportManager.getSavedTreeUri(context) != null)
                    }
                    val folderSavedMsg = stringResource(R.string.p910_export_folder_saved)
                    val folderResetMsg = stringResource(R.string.p910_export_folder_reset)
                    val folderErrMsg = stringResource(R.string.p910_export_folder_error)
                    val exportFolderPicker = androidx.activity.compose.rememberLauncherForActivityResult(
                        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree(),
                    ) { uri ->
                        if (uri != null) {
                            if (LocalExportManager.saveTreeUri(context, uri)) {
                                exportFolderLabel = LocalExportManager.friendlyFolderLabel(uri.toString())
                                hasCustomExportFolder = true
                                onShowMessage(folderSavedMsg)
                            } else {
                                onShowMessage(folderErrMsg)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.p910_export_folder_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.muted,
                    )
                    Text(
                        text = exportFolderLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.accent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MystifyGlassButton(
                            label = stringResource(R.string.p910_choose_folder),
                            onClick = { exportFolderPicker.launch(null) },
                            style = GlassButtonStyle.Prominent,
                            minHeight = 38.dp,
                            modifier = Modifier.weight(1f),
                        )
                        if (hasCustomExportFolder) {
                            MystifyGlassButton(
                                label = stringResource(R.string.p910_reset_folder),
                                onClick = {
                                    LocalExportManager.clearSavedTreeUri(context)
                                    exportFolderLabel = LocalExportManager.DEFAULT_FOLDER_LABEL
                                    hasCustomExportFolder = false
                                    onShowMessage(folderResetMsg)
                                },
                                style = GlassButtonStyle.Glass,
                                minHeight = 38.dp,
                            )
                        }
                    }
                }
            }

            // Playback & Audio
            if (showSection(SettingsTab.AUDIO, "audio eq visualizer sound quality streaming output device playback")) {
                LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeading(Icons.Rounded.GraphicEq, stringResource(R.string.p8_tab_audio))
                        LauncherRow(
                            icon = Icons.Rounded.VolumeUp,
                            title = stringResource(R.string.audio_quality_title),
                            subtitle = "${stringResource(audioQuality.labelRes)} · ${stringResource(audioQuality.detailRes)}",
                            onClick = { showQualityModal = true },
                        )
                        ToggleSettingRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = stringResource(R.string.visualizer_toggle_title),
                            subtitle = "$activeDeviceLabel · $eqSummary",
                            checked = visualizerEnabled,
                            onCheckedChange = onVisualizerChange,
                        )
                        if (visualizerEnabled) {
                            Text(
                                text = stringResource(R.string.p96_vis_style_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.muted,
                            )
                            LiquidGlassSegmented(
                                options = listOf(
                                    stringResource(R.string.p96_vis_bars),
                                    stringResource(R.string.p96_vis_wave),
                                    stringResource(R.string.p96_vis_mirror),
                                    stringResource(R.string.p96_vis_ring),
                                ),
                                selectedIndex = VisualizerStyle.entries.indexOf(visualizerStyle),
                                onSelect = { idx -> onVisualizerStyleChange(VisualizerStyle.entries[idx]) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = stringResource(R.string.p96_vis_palette_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.muted,
                            )
                            LiquidGlassSegmented(
                                options = listOf(
                                    stringResource(R.string.p96_pal_cover),
                                    stringResource(R.string.p96_pal_white),
                                    stringResource(R.string.p96_pal_rainbow),
                                    stringResource(R.string.p96_pal_sunset),
                                ),
                                selectedIndex = VisualizerPalette.entries.indexOf(visualizerPalette),
                                onSelect = { idx -> onVisualizerPaletteChange(VisualizerPalette.entries[idx]) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // Devices & Extensions
            if (showSection(SettingsTab.CONNECTIONS, "cast connect sonos speaker devices extensions themes plugins private session privacy history")) {
                LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeading(Icons.Rounded.Cast, stringResource(R.string.p94_tab_connections))
                        ToggleSettingRow(
                            icon = Icons.Rounded.VisibilityOff,
                            title = stringResource(R.string.private_session_title),
                            subtitle = stringResource(R.string.private_session_desc),
                            checked = privateSessionEnabled,
                            onCheckedChange = onPrivateSessionChange,
                        )
                        LauncherRow(
                            icon = Icons.Rounded.Devices,
                            title = stringResource(R.string.p8_cast_title),
                            subtitle = stringResource(R.string.p8_cast_subtitle),
                            onClick = onOpenCast,
                        )
                        LauncherRow(
                            icon = Icons.Rounded.Extension,
                            title = stringResource(R.string.p8_plugins_title),
                            subtitle = stringResource(R.string.p8_plugins_active_count, enabledPluginsCount),
                            onClick = onOpenPlugins,
                        )
                    }
                }
            }

            // Language Picker
            if (showSection(SettingsTab.LANGUAGE, "language locale arabic english spanish french german portuguese italian russian japanese korean chinese turkish")) {
                LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeading(Icons.Rounded.Language, stringResource(R.string.p8_language_title))
                        APP_LANGUAGES.forEach { lang ->
                            val selected = activeLanguageTag == lang.tag
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(SquircleShape(12.dp))
                                    .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.tone(0.04f))
                                    .border(1.dp, if (selected) colors.accent else Color.Transparent, SquircleShape(12.dp))
                                    .clickable { onSelectLanguage(lang.tag) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = if (lang.tag.isEmpty()) stringResource(R.string.lang_system_default) else lang.nativeName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colors.text,
                                    )
                                    if (lang.tag.isNotEmpty() && lang.englishName != lang.nativeName) {
                                        Text(
                                            text = lang.englishName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.muted,
                                        )
                                    }
                                }
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent)
                                }
                            }
                        }
                    }
                }
            }

            // About & Updates (clean end-user view)
            if (showSection(SettingsTab.ABOUT, "update version about help support report")) {
                val clearedMsg = stringResource(R.string.p94_issue_reports_cleared)
                LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeading(Icons.Rounded.AutoAwesome, stringResource(R.string.p94_tab_about))
                        LauncherRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = if (updateChecking) stringResource(R.string.p9_checking_updates) else stringResource(R.string.p9_check_updates),
                            subtitle = "Mystify ${BuildConfig.VERSION_NAME}",
                            onClick = { if (!updateChecking) onCheckUpdates() },
                        )
                        InfoPairRow(
                            icon = Icons.Rounded.VerifiedUser,
                            label = stringResource(R.string.p94_app_version),
                            value = BuildConfig.VERSION_NAME,
                            valueColor = colors.text,
                        )

                        if (crashReports.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                LauncherRow(
                                    icon = Icons.Rounded.BugReport,
                                    title = stringResource(R.string.p94_share_issue_report),
                                    subtitle = crashReports.first().timestampLabel,
                                    onClick = { expandedCrash = crashReports.first() },
                                )
                            }
                            Text(
                                text = stringResource(R.string.p7_clear_history),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.danger,
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .clickable {
                                        CrashReporter.clearReports(context)
                                        crashReports = emptyList()
                                        onShowMessage(clearedMsg)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Shared Phase 8 UI building blocks

@Composable
private fun localizedPluginName(plugin: MystifyPlugin): String = when (plugin.id) {
    "amoled-pure" -> stringResource(R.string.plugin_amoled_name)
    "warm-night" -> stringResource(R.string.plugin_warm_name)
    "high-contrast-rim" -> stringResource(R.string.plugin_rim_name)
    "daylight-sky" -> stringResource(R.string.plugin_daylight_name)
    else -> plugin.name
}

@Composable
private fun localizedPluginDesc(plugin: MystifyPlugin): String = when (plugin.id) {
    "amoled-pure" -> stringResource(R.string.plugin_amoled_desc)
    "warm-night" -> stringResource(R.string.plugin_warm_desc)
    "high-contrast-rim" -> stringResource(R.string.plugin_rim_desc)
    "daylight-sky" -> stringResource(R.string.plugin_daylight_desc)
    else -> plugin.description
}

@Composable
private fun SectionHeading(icon: ImageVector, title: String) {
    val colors = LocalMystifyColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.text)
    }
}

@Composable
private fun StorageCacheRow(
    label: String,
    sizeText: String,
    clearLabel: String,
    onClear: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.text)
            Text(sizeText, style = MaterialTheme.typography.labelSmall, color = colors.muted)
        }
        Text(
            text = clearLabel,
            style = MaterialTheme.typography.labelLarge,
            color = colors.accent,
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.accent.copy(alpha = 0.14f))
                .clickable(onClick = onClear)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun LoadingRow(label: String) {
    LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
        CompactRowsGlassSkeleton(rows = 2, label = label)
    }
}

@Composable
private fun EmptyHintCard(text: String) {
    val colors = LocalMystifyColors.current
    LiquidGlassSurface(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
    }
}

@Composable
private fun MiniIconBtn(icon: ImageVector, onClick: () -> Unit) {
    val colors = LocalMystifyColors.current
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(colors.tone(0.10f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = colors.text, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun StudioChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMystifyColors.current
    val bg by animateColorAsState(if (selected) colors.accent else colors.raised, MystifySprings.snap(), label = "stBg")
    val fg by animateColorAsState(if (selected) colors.ink else colors.text, MystifySprings.snap(), label = "stFg")
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(SquircleShape(14.dp))
            .background(bg)
            .border(1.dp, if (selected) colors.accent else colors.tone(0.14f), SquircleShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun GalleryThemeCard(
    theme: MystifyGalleryTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeColors = LocalMystifyColors.current
    val p = theme.palette
    val radius = (theme.panelRadiusDp / 3f).coerceIn(2f, 14f).dp
    Column(
        modifier = modifier
            .clip(SquircleShape(14.dp))
            .background(activeColors.tone(0.05f))
            .border(if (selected) 2.dp else 1.dp, if (selected) activeColors.accent else activeColors.tone(0.12f), SquircleShape(14.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(radius))
                .background(Brush.linearGradient(listOf(p.bgTop, p.bgBottom)))
                .then(
                    if (p.panelBorder != null) Modifier.border(1.dp, p.panelBorder, RoundedCornerShape(radius))
                    else Modifier
                )
                .padding(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(p.accent))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(modifier = Modifier.width(44.dp).height(5.dp).clip(CircleShape).background(p.text))
                    Box(modifier = Modifier.width(28.dp).height(4.dp).clip(CircleShape).background(p.muted.copy(alpha = 0.7f)))
                }
            }
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = activeColors.accent,
                    modifier = Modifier.align(Alignment.TopEnd).size(16.dp),
                )
            }
        }
        Text(theme.name, style = MaterialTheme.typography.labelLarge, color = activeColors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            text = if (theme.skin == MystifySkin.LIQUID_GLASS) "Glass" else "Flat",
            style = MaterialTheme.typography.labelSmall,
            color = activeColors.muted,
        )
    }
}

@Composable
private fun PresetMiniCard(
    name: String,
    palette: MystifyPalette,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val activeColors = LocalMystifyColors.current
    Column(
        modifier = Modifier
            .width(114.dp)
            .clip(SquircleShape(12.dp))
            .background(activeColors.tone(0.05f))
            .border(if (selected) 2.dp else 1.dp, if (selected) activeColors.accent else activeColors.tone(0.10f), SquircleShape(12.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(SquircleShape(8.dp))
                .background(Brush.linearGradient(listOf(palette.bgTop, palette.bgBottom)))
                .padding(6.dp),
        ) {
            Box(modifier = Modifier.size(18.dp).align(Alignment.CenterStart).clip(CircleShape).background(palette.accent))
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = activeColors.accent, modifier = Modifier.align(Alignment.TopEnd).size(14.dp))
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(name, style = MaterialTheme.typography.labelSmall, color = activeColors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun LauncherRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SquircleShape(12.dp))
            .background(colors.tone(0.05f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, contentDescription = null, tint = colors.muted, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun ToggleSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalMystifyColors.current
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
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.text)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        LiquidGlassToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun InfoPairRow(icon: ImageVector, label: String, value: String, valueColor: Color) {
    val colors = LocalMystifyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SquircleShape(10.dp))
            .background(colors.tone(0.05f))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = colors.muted, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        Text(value, style = MaterialTheme.typography.labelLarge, color = valueColor)
    }
}
