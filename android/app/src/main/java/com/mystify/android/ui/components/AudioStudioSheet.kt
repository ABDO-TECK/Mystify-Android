package com.mystify.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mystify.android.R
import com.mystify.android.core.AudioEffectOption
import com.mystify.android.core.BASIC_BAND_INDICES
import com.mystify.android.core.EQ_PRESETS
import com.mystify.android.core.EqSettings
import com.mystify.android.core.MIX_EQ_OPTIONS
import com.mystify.android.core.MIX_FILTER_OPTIONS
import com.mystify.android.core.MIX_FX_OPTIONS
import com.mystify.android.core.MIX_LOOP_OPTIONS
import com.mystify.android.core.MIX_PRESETS
import com.mystify.android.core.MIX_VOLUME_OPTIONS
import com.mystify.android.core.MixApplyResult
import com.mystify.android.core.MixPairSettings
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.PRO_FREQ_LABELS
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.core.SleepTimerMode
import com.mystify.android.core.TransitionsSettings
import com.mystify.android.core.formatDbValue
import com.mystify.android.core.formatRemainingTime
import com.mystify.android.playback.OutputDeviceProfile
import com.mystify.android.ui.theme.LocalMystifyColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private enum class StudioTab(val labelRes: Int) {
    EQ(R.string.studio_tab_eq),
    FX(R.string.studio_tab_fx),
    SLEEP(R.string.studio_tab_sleep),
    MIX(R.string.studio_tab_mix),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioStudioSheet(
    snapshot: PlayerSnapshot,
    activeDevice: OutputDeviceProfile,
    perDeviceEqEnabled: Boolean,
    eqSettings: EqSettings,
    appliedPreampDb: Float,
    curveDb: List<Float>,
    spectrumBars: List<Float>,
    transitions: TransitionsSettings,
    sleepTimer: SleepTimerMode,
    onDismiss: () -> Unit,
    onPerDeviceEqToggle: (Boolean) -> Unit,
    onEqChange: (EqSettings) -> Unit,
    onTransitionsChange: (TransitionsSettings) -> Unit,
    onSetSleepTimer: (SleepTimerMode) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableStateOf(StudioTab.EQ) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.popup,
        contentColor = colors.text,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = colors.accent)
                Text(stringResource(R.string.audio_studio_title), style = MaterialTheme.typography.titleMedium, color = colors.text)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 4-tab segmented bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.tone(0.06f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                StudioTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.accent else Color.Transparent)
                            .clickable { activeTab = tab }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.ink else colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (activeTab) {
                    StudioTab.EQ -> EqualizerTabContent(
                        activeDevice = activeDevice,
                        perDeviceEqEnabled = perDeviceEqEnabled,
                        eqSettings = eqSettings,
                        appliedPreampDb = appliedPreampDb,
                        curveDb = curveDb,
                        spectrumBars = spectrumBars,
                        isPlaying = snapshot.playing,
                        onPerDeviceEqToggle = onPerDeviceEqToggle,
                        onEqChange = onEqChange,
                    )
                    StudioTab.FX -> EffectsPitchTabContent(
                        eqSettings = eqSettings,
                        onEqChange = onEqChange,
                    )
                    StudioTab.SLEEP -> SleepTimerTabContent(
                        sleepTimer = sleepTimer,
                        nowPlayingUri = snapshot.nowPlaying?.uri.orEmpty(),
                        onSetSleepTimer = onSetSleepTimer,
                    )
                    StudioTab.MIX -> MixTransitionsTabContent(
                        snapshot = snapshot,
                        transitions = transitions,
                        onTransitionsChange = onTransitionsChange,
                        onStopPreview = {
                            scope.launch { MystifyNative.playerCommand("stop_mix_preview", 0L) }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EqualizerTabContent(
    activeDevice: OutputDeviceProfile,
    perDeviceEqEnabled: Boolean,
    eqSettings: EqSettings,
    appliedPreampDb: Float,
    curveDb: List<Float>,
    spectrumBars: List<Float>,
    isPlaying: Boolean,
    onPerDeviceEqToggle: (Boolean) -> Unit,
    onEqChange: (EqSettings) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val deviceIcon = when (activeDevice.kind) {
        "bluetooth" -> Icons.Rounded.BluetoothAudio
        "usb" -> Icons.Rounded.Usb
        "wired" -> Icons.Rounded.Headphones
        else -> Icons.Rounded.Speaker
    }

    // Active output device + per-device auto-save toggle
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.tone(0.06f))
            .border(1.dp, colors.tone(0.10f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(deviceIcon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
            Column {
                Text(activeDevice.label, style = MaterialTheme.typography.bodyLarge, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.eq_per_device_hint), style = MaterialTheme.typography.labelSmall, color = colors.muted)
            }
        }
        Switch(
            checked = perDeviceEqEnabled,
            onCheckedChange = onPerDeviceEqToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.ink,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.muted,
                uncheckedTrackColor = colors.raised,
            ),
        )
    }

    // Enable EQ + 6/12-band mode + Reset
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.eq_enable), style = MaterialTheme.typography.bodyLarge, color = colors.text)
            Switch(
                checked = eqSettings.enabled,
                onCheckedChange = { onEqChange(eqSettings.copy(enabled = it)) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.ink,
                    checkedTrackColor = colors.accent,
                ),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            StudioPill(
                label = stringResource(R.string.eq_mode_basic),
                selected = !eqSettings.proMode,
                onClick = { onEqChange(eqSettings.copy(proMode = false)) },
            )
            StudioPill(
                label = stringResource(R.string.eq_mode_pro),
                selected = eqSettings.proMode,
                onClick = { onEqChange(eqSettings.copy(proMode = true)) },
            )
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.tone(0.08f))
                    .clickable {
                        onEqChange(eqSettings.copy(gains12 = List(12) { 0f }, presetName = "Flat"))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = stringResource(R.string.eq_reset), tint = colors.text, modifier = Modifier.size(18.dp))
            }
        }
    }

    // Live FFT + real biquad frequency response curve
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.tone(0.05f))
            .border(1.dp, colors.tone(0.10f), RoundedCornerShape(16.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        EqResponseCurveCanvas(curveDb = curveDb, enabled = eqSettings.enabled, height = 74.dp)
        SpectrumVisualizer(bars = spectrumBars, isPlaying = isPlaying, height = 38.dp)
    }

    // 22 built-in presets strip
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        EQ_PRESETS.forEach { preset ->
            StudioPill(
                label = preset.name,
                selected = eqSettings.presetName == preset.name && eqSettings.enabled,
                onClick = { onEqChange(eqSettings.withBasicPreset(preset)) },
            )
        }
    }

    // Auto preamp / headroom control
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.eq_auto_preamp), style = MaterialTheme.typography.bodyMedium, color = colors.text)
            Text(
                text = "${formatDbValue(appliedPreampDb)} dB",
                style = MaterialTheme.typography.labelSmall,
                color = colors.accent,
            )
        }
        Switch(
            checked = eqSettings.autoPreamp,
            onCheckedChange = { onEqChange(eqSettings.copy(autoPreamp = it)) },
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.ink,
                checkedTrackColor = colors.accent,
            ),
        )
    }
    if (!eqSettings.autoPreamp) {
        Slider(
            value = eqSettings.preampDb,
            onValueChange = { onEqChange(eqSettings.copy(preampDb = it)) },
            valueRange = -18f..6f,
            colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
        )
    }

    HorizontalDivider(color = colors.tone(0.08f))

    // Band sliders (6 Basic or 12 Pro)
    val visibleBands = if (eqSettings.proMode) (0 until 12).toList() else BASIC_BAND_INDICES
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        visibleBands.forEach { bandIdx ->
            val gain = eqSettings.gains12.getOrElse(bandIdx) { 0f }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${PRO_FREQ_LABELS[bandIdx]}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.muted,
                    modifier = Modifier.size(width = 36.dp, height = 20.dp),
                )
                Slider(
                    value = gain,
                    onValueChange = { db ->
                        onEqChange(eqSettings.withBandGain(bandIdx, db).copy(enabled = true))
                    },
                    valueRange = -6f..6f,
                    colors = SliderDefaults.colors(
                        thumbColor = if (eqSettings.enabled) colors.accent else colors.faint,
                        activeTrackColor = if (eqSettings.enabled) colors.accent else colors.faint,
                        inactiveTrackColor = colors.tone(0.14f),
                    ),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatDbValue(gain),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (eqSettings.enabled) colors.text else colors.faint,
                    modifier = Modifier.size(width = 38.dp, height = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun EffectsPitchTabContent(
    eqSettings: EqSettings,
    onEqChange: (EqSettings) -> Unit,
) {
    val colors = LocalMystifyColors.current

    Text(stringResource(R.string.fx_section_title), style = MaterialTheme.typography.titleMedium, color = colors.text)

    // 2-column grid of all 8 exact upstream effects
    AudioEffectOption.entries.chunked(2).forEach { pair ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            pair.forEach { opt ->
                val selected = eqSettings.effectIndex == opt.index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) colors.accent.copy(alpha = 0.22f) else colors.tone(0.06f))
                        .border(1.dp, if (selected) colors.accent else colors.tone(0.12f), RoundedCornerShape(14.dp))
                        .clickable { onEqChange(eqSettings.copy(effectIndex = opt.index)) }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = opt.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (selected) colors.accent else colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(6.dp))
    HorizontalDivider(color = colors.tone(0.08f))
    Spacer(modifier = Modifier.height(6.dp))

    // Pitch Shifter (-12..+12 semitones)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(R.string.pitch_section_title), style = MaterialTheme.typography.titleMedium, color = colors.text)
        Text(
            text = "${if (eqSettings.pitchSemitones > 0f) "+" else ""}${String.format(Locale.US, "%.1f", eqSettings.pitchSemitones)} st",
            style = MaterialTheme.typography.labelLarge,
            color = colors.accent,
        )
    }

    Slider(
        value = eqSettings.pitchSemitones,
        onValueChange = { onEqChange(eqSettings.copy(pitchSemitones = it)) },
        valueRange = -12f..12f,
        steps = 23,
        colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StudioPill(
            label = "-1",
            selected = false,
            onClick = { onEqChange(eqSettings.copy(pitchSemitones = (eqSettings.pitchSemitones - 1f).coerceIn(-12f, 12f))) },
        )
        StudioPill(
            label = "0",
            selected = eqSettings.pitchSemitones == 0f,
            onClick = { onEqChange(eqSettings.copy(pitchSemitones = 0f)) },
        )
        StudioPill(
            label = "+1",
            selected = false,
            onClick = { onEqChange(eqSettings.copy(pitchSemitones = (eqSettings.pitchSemitones + 1f).coerceIn(-12f, 12f))) },
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(R.string.pitch_current_only), style = MaterialTheme.typography.bodyMedium, color = colors.text)
        Switch(
            checked = eqSettings.pitchCurrentOnly,
            onCheckedChange = { onEqChange(eqSettings.copy(pitchCurrentOnly = it)) },
            colors = SwitchDefaults.colors(checkedThumbColor = colors.ink, checkedTrackColor = colors.accent),
        )
    }
}

@Composable
private fun SleepTimerTabContent(
    sleepTimer: SleepTimerMode,
    nowPlayingUri: String,
    onSetSleepTimer: (SleepTimerMode) -> Unit,
) {
    val colors = LocalMystifyColors.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(sleepTimer) {
        if (sleepTimer is SleepTimerMode.Countdown) {
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(500L)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.tone(0.06f))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = colors.accent, modifier = Modifier.size(32.dp))
        when (sleepTimer) {
            SleepTimerMode.Off -> {
                Text(stringResource(R.string.sleep_off), style = MaterialTheme.typography.titleMedium, color = colors.muted)
            }
            is SleepTimerMode.Countdown -> {
                val rem = (sleepTimer.endAtMs - nowMs).coerceAtLeast(0L)
                Text(formatRemainingTime(rem), style = MaterialTheme.typography.headlineMedium, color = colors.accent)
                Text(stringResource(R.string.sleep_fade_hint), style = MaterialTheme.typography.labelSmall, color = colors.muted)
            }
            is SleepTimerMode.EndOfTrack -> {
                Text(stringResource(R.string.sleep_end_of_track), style = MaterialTheme.typography.titleMedium, color = colors.accent)
            }
        }
    }

    val presets = listOf(5, 15, 30, 45, 60)
    presets.chunked(3).forEach { row ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { mins ->
                val selected = sleepTimer is SleepTimerMode.Countdown && sleepTimer.totalMinutes == mins
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) colors.accent else colors.tone(0.08f))
                        .clickable {
                            onSetSleepTimer(
                                SleepTimerMode.Countdown(
                                    totalMinutes = mins,
                                    endAtMs = System.currentTimeMillis() + mins * 60_000L,
                                )
                            )
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.sleep_minutes, mins),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) colors.ink else colors.text,
                    )
                }
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(if (sleepTimer is SleepTimerMode.EndOfTrack) colors.accent else colors.tone(0.08f))
                .clickable(enabled = nowPlayingUri.isNotEmpty()) {
                    onSetSleepTimer(SleepTimerMode.EndOfTrack(nowPlayingUri))
                }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.sleep_end_of_track),
                style = MaterialTheme.typography.labelLarge,
                color = if (sleepTimer is SleepTimerMode.EndOfTrack) colors.ink else colors.text,
            )
        }

        if (sleepTimer !is SleepTimerMode.Off) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFFF83AC).copy(alpha = 0.2f))
                    .clickable { onSetSleepTimer(SleepTimerMode.Off) }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.cancel), style = MaterialTheme.typography.labelLarge, color = Color(0xFFFF83AC))
            }
        }
    }
}

@Composable
private fun MixTransitionsTabContent(
    snapshot: PlayerSnapshot,
    transitions: TransitionsSettings,
    onTransitionsChange: (TransitionsSettings) -> Unit,
    onStopPreview: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    val scope = rememberCoroutineScope()

    // Global playback transitions
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(R.string.mix_gapless), style = MaterialTheme.typography.bodyLarge, color = colors.text)
        Switch(
            checked = transitions.gapless,
            onCheckedChange = { onTransitionsChange(transitions.copy(gapless = it)) },
            colors = SwitchDefaults.colors(checkedThumbColor = colors.ink, checkedTrackColor = colors.accent),
        )
    }

    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.mix_crossfade), style = MaterialTheme.typography.bodyMedium, color = colors.text)
            Text("${transitions.crossfadeSecs}s", style = MaterialTheme.typography.labelLarge, color = colors.accent)
        }
        Slider(
            value = transitions.crossfadeSecs.toFloat(),
            onValueChange = { onTransitionsChange(transitions.copy(crossfadeSecs = it.toInt())) },
            valueRange = 0f..12f,
            steps = 11,
            colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(R.string.mix_smart_crossfade), style = MaterialTheme.typography.bodyMedium, color = colors.text)
        Switch(
            checked = transitions.smartCrossfade,
            onCheckedChange = { onTransitionsChange(transitions.copy(smartCrossfade = it)) },
            colors = SwitchDefaults.colors(checkedThumbColor = colors.ink, checkedTrackColor = colors.accent),
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(R.string.mix_normalize), style = MaterialTheme.typography.bodyMedium, color = colors.text)
        Switch(
            checked = transitions.normalizeAudio,
            onCheckedChange = { onTransitionsChange(transitions.copy(normalizeAudio = it)) },
            colors = SwitchDefaults.colors(checkedThumbColor = colors.ink, checkedTrackColor = colors.accent),
        )
    }

    HorizontalDivider(color = colors.tone(0.08f))

    // Pair Transition Editor (Current -> Next)
    val from = snapshot.nowPlaying
    val to = snapshot.upcoming.firstOrNull()?.track
    Text(stringResource(R.string.mix_editor_title), style = MaterialTheme.typography.titleMedium, color = colors.text)

    if (from == null || to == null) {
        Text(stringResource(R.string.mix_need_next), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
        return
    }

    var pair by remember(from.uri, to.uri) {
        mutableStateOf(
            MixPairSettings(
                contextUri = snapshot.contextUri,
                fromUri = from.uri,
                fromDurationMs = from.durationMs,
                toUri = to.uri,
                toDurationMs = to.durationMs,
            )
        )
    }
    var busy by remember { mutableStateOf(false) }
    var lastResult by remember { mutableStateOf<MixApplyResult?>(null) }

    Text(
        text = "${from.title} → ${to.title}",
        style = MaterialTheme.typography.bodyMedium,
        color = colors.accent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )

    // 10 Spotify Mix Presets
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MIX_PRESETS.forEach { preset ->
            StudioPill(
                label = preset.label,
                selected = pair.preset == preset.wire,
                onClick = { pair = pair.withPreset(preset) },
            )
        }
    }

    // Bars
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.mix_bars), style = MaterialTheme.typography.labelLarge, color = colors.muted)
        listOf(2, 4, 8, 16).forEach { bars ->
            StudioPill(label = "$bars", selected = pair.bars == bars, onClick = { pair = pair.copy(bars = bars) })
        }
    }

    MixOptionRow(label = "Vol", options = MIX_VOLUME_OPTIONS, selected = pair.volume) { pair = pair.copy(volume = it) }
    MixOptionRow(label = "EQ", options = MIX_EQ_OPTIONS, selected = pair.eq) { pair = pair.copy(eq = it) }
    MixOptionRow(label = "Filter", options = MIX_FILTER_OPTIONS, selected = pair.filter) { pair = pair.copy(filter = it) }
    MixOptionRow(label = "FX", options = MIX_FX_OPTIONS, selected = pair.effect) { pair = pair.copy(effect = it) }
    MixOptionRow(label = "Loop", options = MIX_LOOP_OPTIONS, selected = pair.looping) { pair = pair.copy(looping = it) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(CircleShape)
                .background(colors.tone(0.10f))
                .clickable(enabled = !busy) {
                    busy = true
                    scope.launch {
                        lastResult = MystifyNative.applyMixTransition(pair, preview = true)
                        busy = false
                    }
                }
                .padding(vertical = 11.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.text, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.mix_preview), style = MaterialTheme.typography.labelLarge, color = colors.text)
            }
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.tone(0.10f))
                .clickable { onStopPreview() }
                .padding(horizontal = 14.dp, vertical = 11.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Stop, contentDescription = null, tint = colors.text, modifier = Modifier.size(18.dp))
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(CircleShape)
                .background(colors.accent)
                .clickable(enabled = !busy) {
                    busy = true
                    scope.launch {
                        lastResult = MystifyNative.applyMixTransition(pair, preview = false)
                        busy = false
                    }
                }
                .padding(vertical = 11.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                CircularProgressIndicator(color = colors.ink, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            } else {
                Text(stringResource(R.string.mix_apply), style = MaterialTheme.typography.labelLarge, color = colors.ink)
            }
        }
    }

    lastResult?.let { res ->
        val summary = if (res.ok) {
            buildString {
                append("${res.lengthMs / 1000.0}s")
                if (res.beatmatched) append(" · ${res.bars} bars")
                if (res.fromBpm > 0f && res.toBpm > 0f) {
                    append(String.format(Locale.US, " · %.0f→%.0f BPM", res.fromBpm, res.toBpm))
                }
            }
        } else {
            res.error.orEmpty()
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = if (res.ok) colors.accent else Color(0xFFFF83AC), modifier = Modifier.size(16.dp))
            Text(summary, style = MaterialTheme.typography.labelLarge, color = if (res.ok) colors.accent else Color(0xFFFF83AC))
        }
    }
}

@Composable
private fun MixOptionRow(
    label: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val colors = LocalMystifyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = colors.muted)
        options.forEach { (wire, title) ->
            StudioPill(label = title, selected = wire == selected, onClick = { onSelect(wire) })
        }
    }
}

@Composable
private fun StudioPill(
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
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.ink else colors.text,
            maxLines = 1,
        )
    }
}
