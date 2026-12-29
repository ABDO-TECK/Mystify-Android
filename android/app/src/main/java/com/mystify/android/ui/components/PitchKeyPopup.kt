package com.mystify.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mystify.android.R
import com.mystify.android.core.EqSettings
import com.mystify.android.core.PitchKeyMath
import com.mystify.android.ui.theme.LocalMystifyColors
import kotlin.math.roundToInt

/**
 * Upstream Mystify v0.9.9 Pitch & Key Control Popup.
 * Provides an interactive 12-key piano keyboard, Camelot wheel code readout,
 * Major/Minor toggle, `-1` / `+1` semitone stepping, Reset, and All-tracks / Current-track scope.
 */
@Composable
fun PitchKeyPopup(
    eqSettings: EqSettings,
    onEqChange: (EqSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    var isMinor by remember { mutableStateOf(false) }

    val currentSemitone = eqSettings.pitchSemitones.roundToInt().coerceIn(-12, 12)
    val activeKeyIndex = PitchKeyMath.normalizeSemitone(eqSettings.pitchSemitones)
    val keyName = PitchKeyMath.keyLabel(eqSettings.pitchSemitones, isMinor)
    val camelot = PitchKeyMath.camelotCode(eqSettings.pitchSemitones, isMinor)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            material = GlassMaterialPreset.THICK,
            padding = 18.dp,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Piano, contentDescription = null, tint = colors.accent)
                        Text(
                            text = stringResource(R.string.p91_pitch_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.tone(0.10f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cancel),
                            tint = colors.text,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // Readout row: Key + Camelot + Semitone offset
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(SquircleShape(14.dp))
                        .background(colors.tone(0.06f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "$keyName · $camelot",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.accent,
                        )
                        Text(
                            text = stringResource(R.string.p91_pitch_offset, PitchKeyMath.formatOffset(eqSettings.pitchSemitones)),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                    }
                    // Major / Minor toggle
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.tone(0.08f))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        listOf(false to R.string.p91_pitch_major, true to R.string.p91_pitch_minor).forEach { (minorOpt, labelRes) ->
                            val selected = isMinor == minorOpt
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) colors.accent else Color.Transparent)
                                    .clickable { isMinor = minorOpt }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) colors.ink else colors.muted,
                                )
                            }
                        }
                    }
                }

                // Interactive 12-key piano keyboard
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp),
                ) {
                    // 7 white keys
                    Row(
                        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        PitchKeyMath.WHITE_KEY_INDICES.forEach { keyIdx ->
                            val selected = activeKeyIndex == keyIdx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp, topStart = 4.dp, topEnd = 4.dp))
                                    .background(if (selected) colors.accent else Color(0xFFF0F2F5))
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) colors.accent else Color.Black.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp, topStart = 4.dp, topEnd = 4.dp),
                                    )
                                    .clickable {
                                        onEqChange(eqSettings.copy(pitchSemitones = PitchKeyMath.semitoneShiftForPianoKey(keyIdx)))
                                    },
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                Text(
                                    text = PitchKeyMath.NOTE_NAMES[keyIdx],
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) colors.ink else Color(0xFF1A1D24),
                                    modifier = Modifier.padding(bottom = 8.dp),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    // 5 black keys positioned over white-key gaps
                    Row(
                        modifier = Modifier.fillMaxWidth().height(66.dp),
                    ) {
                        val blackSlots = listOf(1, 3, null, 6, 8, 10)
                        Spacer(modifier = Modifier.weight(0.6f))
                        blackSlots.forEach { keyIdx ->
                            if (keyIdx == null) {
                                Spacer(modifier = Modifier.weight(1f))
                            } else {
                                val selected = activeKeyIndex == keyIdx
                                Box(
                                    modifier = Modifier
                                        .weight(0.72f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
                                        .background(if (selected) colors.accent else Color(0xFF181B22))
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp),
                                        )
                                        .clickable {
                                            onEqChange(eqSettings.copy(pitchSemitones = PitchKeyMath.semitoneShiftForPianoKey(keyIdx)))
                                        },
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    Text(
                                        text = PitchKeyMath.NOTE_NAMES[keyIdx],
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) colors.ink else Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(bottom = 6.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.weight(0.28f))
                            }
                        }
                        Spacer(modifier = Modifier.weight(0.4f))
                    }
                }

                // Step buttons: -1 | Reset | +1
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PitchStepButton(
                        icon = Icons.Rounded.Remove,
                        label = "-1",
                        enabled = currentSemitone > -12,
                        modifier = Modifier.weight(1f),
                    ) {
                        onEqChange(eqSettings.copy(pitchSemitones = PitchKeyMath.step(eqSettings.pitchSemitones, -1)))
                    }
                    PitchStepButton(
                        icon = Icons.Rounded.RestartAlt,
                        label = stringResource(R.string.p91_reset),
                        enabled = currentSemitone != 0,
                        modifier = Modifier.weight(1f),
                    ) {
                        onEqChange(eqSettings.copy(pitchSemitones = 0f))
                    }
                    PitchStepButton(
                        icon = Icons.Rounded.Add,
                        label = "+1",
                        enabled = currentSemitone < 12,
                        modifier = Modifier.weight(1f),
                    ) {
                        onEqChange(eqSettings.copy(pitchSemitones = PitchKeyMath.step(eqSettings.pitchSemitones, +1)))
                    }
                }

                // Scope toggle: Current track vs All tracks
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(SquircleShape(12.dp))
                        .background(colors.tone(0.05f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                if (eqSettings.pitchCurrentOnly) R.string.p91_pitch_current_only else R.string.p91_pitch_all_tracks
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.text,
                        )
                        Text(
                            text = stringResource(R.string.p91_pitch_scope_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.muted,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = eqSettings.pitchCurrentOnly,
                        onCheckedChange = { onEqChange(eqSettings.copy(pitchCurrentOnly = it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.ink,
                            checkedTrackColor = colors.accent,
                            uncheckedTrackColor = colors.tone(0.14f),
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun PitchStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(if (enabled) colors.tone(0.11f) else colors.tone(0.04f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) colors.text else colors.faint,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) colors.text else colors.faint,
        )
    }
}
