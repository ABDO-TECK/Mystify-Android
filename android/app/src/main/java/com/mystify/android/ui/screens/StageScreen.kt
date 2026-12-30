package com.mystify.android.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mystify.android.R
import com.mystify.android.core.AudioQualityOption
import com.mystify.android.core.CanvasData
import com.mystify.android.core.EqSettings
import com.mystify.android.core.LyricsData
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.core.SleepTimerMode
import com.mystify.android.core.TransitionsSettings
import com.mystify.android.core.formatDurationMs
import com.mystify.android.playback.OutputDeviceProfile
import com.mystify.android.ui.components.AudioStudioSheet
import com.mystify.android.ui.components.CanvasBackdrop
import com.mystify.android.ui.components.ContextualIconSwap
import com.mystify.android.ui.components.mystifyCoverOutline
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.components.LyricsPanel
import com.mystify.android.ui.components.MystifyBackground
import com.mystify.android.ui.components.PitchKeyPopup
import com.mystify.android.ui.components.SpectrumVisualizer
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.MystifySprings
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private enum class StageView {
    COVER,
    LYRICS,
    QUEUE,
}

@Composable
fun StageScreen(
    snapshot: PlayerSnapshot,
    audioQuality: AudioQualityOption,
    canvasEnabled: Boolean,
    visualizerEnabled: Boolean,
    showFurigana: Boolean,
    showRomanization: Boolean,
    lyricsOffsetMs: Long,
    activeDevice: OutputDeviceProfile,
    perDeviceEqEnabled: Boolean,
    eqSettings: EqSettings,
    appliedPreampDb: Float,
    curveDb: List<Float>,
    transitions: TransitionsSettings,
    sleepTimer: SleepTimerMode,
    onDismiss: () -> Unit,
    onOpenCast: () -> Unit,
    onCommand: (String, Long) -> Unit,
    onSelectQuality: (AudioQualityOption) -> Unit,
    onToggleFurigana: () -> Unit,
    onToggleRomanization: () -> Unit,
    onLyricsOffsetChange: (Long) -> Unit,
    onPerDeviceEqToggle: (Boolean) -> Unit,
    onEqChange: (EqSettings) -> Unit,
    onTransitionsChange: (TransitionsSettings) -> Unit,
    onSetSleepTimer: (SleepTimerMode) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val scope = rememberCoroutineScope()
    val track = snapshot.nowPlaying
    val trackUri = track?.uri.orEmpty()

    var activeView by remember { mutableStateOf(StageView.COVER) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showAudioStudio by remember { mutableStateOf(false) }
    var showPitchPopup by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var spectrumBars by remember { mutableStateOf(List(32) { 0f }) }

    // Poll FFT spectrum ONLY while Stage or Audio Studio is open and playing.
    LaunchedEffect(snapshot.playing, visualizerEnabled, showAudioStudio) {
        if (!snapshot.playing || (!visualizerEnabled && !showAudioStudio)) {
            spectrumBars = List(32) { 0f }
            return@LaunchedEffect
        }
        while (isActive) {
            spectrumBars = MystifyNative.sampleSpectrum().bars
            delay(42L)
        }
    }

    if (showPitchPopup) {
        PitchKeyPopup(
            eqSettings = eqSettings,
            onEqChange = onEqChange,
            onDismiss = { showPitchPopup = false },
        )
    }

    if (showAudioStudio) {
        AudioStudioSheet(
            snapshot = snapshot,
            activeDevice = activeDevice,
            perDeviceEqEnabled = perDeviceEqEnabled,
            eqSettings = eqSettings,
            appliedPreampDb = appliedPreampDb,
            curveDb = curveDb,
            spectrumBars = spectrumBars,
            transitions = transitions,
            sleepTimer = sleepTimer,
            onDismiss = { showAudioStudio = false },
            onPerDeviceEqToggle = onPerDeviceEqToggle,
            onEqChange = onEqChange,
            onTransitionsChange = onTransitionsChange,
            onSetSleepTimer = onSetSleepTimer,
        )
    }

    var lyrics by remember(trackUri) { mutableStateOf<LyricsData?>(null) }
    var lyricsLoading by remember(trackUri) { mutableStateOf(false) }
    var canvas by remember(trackUri, canvasEnabled) { mutableStateOf<CanvasData?>(null) }

    fun fetchLyrics(uri: String, allowCache: Boolean) {
        if (uri.isEmpty()) return
        scope.launch {
            if (allowCache) {
                val cached = MystifyNative.loadLyrics(uri, useCache = true)
                if (cached.ok) lyrics = cached
            }
            lyricsLoading = true
            val fresh = MystifyNative.loadLyrics(uri, useCache = false)
            if (fresh.ok || lyrics == null) lyrics = fresh
            lyricsLoading = false
        }
    }

    LaunchedEffect(trackUri) {
        if (trackUri.isEmpty()) {
            lyrics = null
            return@LaunchedEffect
        }
        val cached = MystifyNative.loadLyrics(trackUri, useCache = true)
        if (cached.ok) lyrics = cached
        lyricsLoading = true
        val fresh = MystifyNative.loadLyrics(trackUri, useCache = false)
        if (fresh.ok || lyrics == null) lyrics = fresh
        lyricsLoading = false
    }

    LaunchedEffect(trackUri, canvasEnabled) {
        if (!canvasEnabled || trackUri.isEmpty()) {
            canvas = null
            return@LaunchedEffect
        }
        val res = MystifyNative.loadCanvas(trackUri)
        canvas = if (res.ok && res.hasCanvas) res else null
    }

    if (showQualityDialog) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            containerColor = colors.popup,
            titleContentColor = colors.text,
            textContentColor = colors.muted,
            title = { Text(stringResource(R.string.audio_quality_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioQualityOption.entries.forEach { opt ->
                        val selected = opt == audioQuality
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.tone(0.04f))
                                .border(
                                    width = 1.dp,
                                    color = if (selected) colors.accent else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable {
                                    onSelectQuality(opt)
                                    showQualityDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(opt.label, style = MaterialTheme.typography.bodyLarge, color = colors.text)
                                Text(opt.detail, style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                            }
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQualityDialog = false }) {
                    Text(stringResource(R.string.cancel), color = colors.text)
                }
            },
        )
    }

    val artworkScale by animateFloatAsState(
        targetValue = if (snapshot.playing) 1.0f else 0.93f,
        animationSpec = MystifySprings.smooth(),
        label = "artScale",
    )

    MystifyBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            if (canvasEnabled && canvas?.hasCanvas == true) {
                CanvasBackdrop(
                    canvas = canvas,
                    isPlaying = snapshot.playing,
                    dimExtra = activeView != StageView.COVER,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.tone(0.10f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.cancel),
                            tint = colors.text,
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                    ) {
                        Text(
                            text = snapshot.contextLabel.ifEmpty { stringResource(R.string.now_playing) },
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val badge = buildString {
                            if (snapshot.formatLabel.isNotEmpty()) append(snapshot.formatLabel)
                            if (snapshot.audioBackend.isNotEmpty()) {
                                if (isNotEmpty()) append(" · ")
                                append(snapshot.audioBackend)
                            }
                            if (canvasEnabled && canvas?.hasCanvas == true) {
                                if (isNotEmpty()) append(" · ")
                                append("Canvas")
                            }
                        }
                        if (badge.isNotEmpty()) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent,
                                maxLines = 1,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val pitchActive = kotlin.math.abs(eqSettings.pitchSemitones) >= 0.05f
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (showPitchPopup || pitchActive) colors.accent.copy(alpha = 0.24f) else colors.tone(0.10f))
                                .clickable { showPitchPopup = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Piano,
                                contentDescription = stringResource(R.string.p91_pitch_title),
                                tint = if (pitchActive) colors.accent else colors.text,
                                modifier = Modifier.size(18.dp),
                            )
                            if (pitchActive) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (showAudioStudio || eqSettings.enabled || eqSettings.effectIndex != 0 || sleepTimer !is SleepTimerMode.Off) colors.accent.copy(alpha = 0.24f) else colors.tone(0.10f))
                                .clickable { showAudioStudio = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.audio_studio_title),
                                tint = if (eqSettings.enabled || eqSettings.effectIndex != 0 || sleepTimer !is SleepTimerMode.Off) colors.accent else colors.text,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.tone(0.10f))
                                .clickable(onClick = onOpenCast),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cast,
                                contentDescription = stringResource(R.string.p8_cast_title),
                                tint = colors.text,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (activeView == StageView.LYRICS) colors.accent else colors.tone(0.10f))
                                .clickable {
                                    activeView = if (activeView == StageView.LYRICS) StageView.COVER else StageView.LYRICS
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lyrics,
                                contentDescription = stringResource(R.string.lyrics_title),
                                tint = if (activeView == StageView.LYRICS) colors.ink else colors.text,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (activeView == StageView.QUEUE) colors.accent else colors.tone(0.10f))
                                .clickable {
                                    activeView = if (activeView == StageView.QUEUE) StageView.COVER else StageView.QUEUE
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QueueMusic,
                                contentDescription = stringResource(R.string.queue_title),
                                tint = if (activeView == StageView.QUEUE) colors.ink else colors.text,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                when (activeView) {
                    StageView.LYRICS -> {
                        LyricsPanel(
                            lyrics = lyrics,
                            loading = lyricsLoading,
                            positionMs = snapshot.positionMs,
                            durationMs = snapshot.durationMs,
                            isPlaying = snapshot.playing,
                            offsetMs = lyricsOffsetMs,
                            showFurigana = showFurigana,
                            showRomanization = showRomanization,
                            onOffsetChange = onLyricsOffsetChange,
                            onToggleFurigana = onToggleFurigana,
                            onToggleRomanization = onToggleRomanization,
                            onSeekToMs = { target -> onCommand("seek", target) },
                            onRetry = { fetchLyrics(trackUri, allowCache = false) },
                            modifier = Modifier.weight(1f),
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Compact transport strip so users control playback without leaving lyrics.
                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 22.dp,
                            padding = 12.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track?.title ?: stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${formatDurationMs(snapshot.positionMs)} / ${formatDurationMs(snapshot.durationMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.muted,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(colors.tone(0.08f))
                                            .clickable { onCommand("previous", 0L) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.action_previous), tint = colors.text, modifier = Modifier.size(22.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(colors.playBg)
                                            .clickable { onCommand("toggle", 0L) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (snapshot.audioLoading) {
                                            CircularProgressIndicator(color = colors.playColor, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                        } else {
                                            ContextualIconSwap(
                                                icon = if (snapshot.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = stringResource(if (snapshot.playing) R.string.action_pause else R.string.action_play),
                                                tint = colors.playColor,
                                                modifier = Modifier.size(24.dp),
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(colors.tone(0.08f))
                                            .clickable { onCommand("next", 0L) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.action_next), tint = colors.text, modifier = Modifier.size(22.dp))
                                    }
                                }
                            }
                        }
                    }

                    StageView.QUEUE -> {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    padding = 16.dp,
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.queue_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.text,
                            )
                            if (snapshot.upcoming.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.tone(0.08f))
                                        .clickable { onCommand("clear_queue", 0L) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = colors.muted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        stringResource(R.string.clear_queue),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.muted,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (snapshot.upcoming.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.queue_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.muted,
                                )
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(snapshot.upcoming, key = { "${it.index}-${it.track.uri}" }) { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colors.tone(0.04f))
                                            .clickable { onCommand("play_upcoming", item.index.toLong()) }
                                            .padding(8.dp),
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
                                            if (!item.track.artUrl.isNullOrEmpty()) {
                                                AsyncImage(
                                                    model = item.track.artUrl,
                                                    contentDescription = item.track.title,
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
                                                item.track.title,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = colors.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                item.track.artists,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.muted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            formatDurationMs(item.track.durationMs),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.faint,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                    }

                    StageView.COVER -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val coverCorner = if (skin == MystifySkin.LIQUID_GLASS) 22.dp else 10.dp
                    val coverShape = RoundedCornerShape(coverCorner)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .aspectRatio(1f)
                            .scale(artworkScale)
                            .shadow(24.dp, coverShape, ambientColor = Color.Black.copy(alpha = 0.5f))
                            .clip(coverShape)
                            .background(colors.raised)
                            .mystifyCoverOutline(colors, coverShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!track?.artUrl.isNullOrEmpty()) {
                            AsyncImage(
                                model = track?.artUrl,
                                contentDescription = track?.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.mystify_logo),
                                contentDescription = null,
                                modifier = Modifier.size(96.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(26.dp))

                    Text(
                        text = track?.title ?: stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.text,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = listOfNotNull(
                            track?.artists?.takeIf { it.isNotEmpty() },
                            track?.album?.takeIf { it.isNotEmpty() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.muted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (!snapshot.error.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = snapshot.error,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFFF83AC),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Seek slider
                    val shownFraction = if (isScrubbing) scrubFraction else snapshot.progressFraction
                    val shownPosMs = (shownFraction * snapshot.durationMs).toLong()
                    Slider(
                        value = shownFraction,
                        onValueChange = {
                            isScrubbing = true
                            scrubFraction = it
                        },
                        onValueChangeFinished = {
                            val target = (scrubFraction * snapshot.durationMs).toLong()
                            isScrubbing = false
                            onCommand("seek", target)
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accent,
                            activeTrackColor = colors.accent,
                            inactiveTrackColor = colors.tone(0.18f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            formatDurationMs(shownPosMs),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.muted,
                        )
                        Text(
                            formatDurationMs(snapshot.durationMs),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.muted,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (visualizerEnabled) {
                        SpectrumVisualizer(
                            bars = spectrumBars,
                            isPlaying = snapshot.playing,
                            height = 36.dp,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    // Main transport controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (snapshot.shuffle) colors.accent.copy(alpha = 0.18f) else Color.Transparent)
                                .clickable { onCommand("toggle_shuffle", 0L) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = stringResource(R.string.action_shuffle),
                                tint = if (snapshot.shuffle) colors.accent else colors.muted,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(colors.tone(0.08f))
                                .clickable { onCommand("previous", 0L) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = stringResource(R.string.action_previous),
                                tint = colors.text,
                                modifier = Modifier.size(28.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(colors.playBg)
                                .clickable { onCommand("toggle", 0L) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (snapshot.audioLoading) {
                                CircularProgressIndicator(
                                    color = colors.playColor,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(28.dp),
                                )
                            } else {
                                ContextualIconSwap(
                                    icon = if (snapshot.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(if (snapshot.playing) R.string.action_pause else R.string.action_play),
                                    tint = colors.playColor,
                                    modifier = Modifier.size(36.dp),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(colors.tone(0.08f))
                                .clickable { onCommand("next", 0L) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = stringResource(R.string.action_next),
                                tint = colors.text,
                                modifier = Modifier.size(28.dp),
                            )
                        }

                        val repeatActive = snapshot.repeat != "off"
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (repeatActive) colors.accent.copy(alpha = 0.18f) else Color.Transparent)
                                .clickable { onCommand("cycle_repeat", 0L) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (snapshot.repeat == "track") Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                contentDescription = stringResource(R.string.action_repeat),
                                tint = if (repeatActive) colors.accent else colors.muted,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Volume + Audio Quality footer
                    LiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        padding = 14.dp,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = colors.muted, modifier = Modifier.size(20.dp))
                                Slider(
                                    value = snapshot.volume,
                                    onValueChange = { vol ->
                                        onCommand("volume", (vol * 1000f).toLong().coerceIn(0L, 1000L))
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = colors.text,
                                        activeTrackColor = colors.accent,
                                        inactiveTrackColor = colors.tone(0.16f),
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.tone(0.06f))
                                    .clickable { showQualityDialog = true }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                    Text(stringResource(R.string.audio_quality_title), style = MaterialTheme.typography.bodyMedium, color = colors.text)
                                }
                                Text(audioQuality.label, style = MaterialTheme.typography.labelLarge, color = colors.accent)
                            }
                        }
                    }
                    }
                }
                }
            }
        }
    }
}
