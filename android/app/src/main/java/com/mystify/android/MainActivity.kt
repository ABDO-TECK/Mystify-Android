package com.mystify.android

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mystify.android.core.MystifyNative
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.components.MystifyBackground
import com.mystify.android.ui.components.MystifyEqualizerHeader
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifyLook
import com.mystify.android.ui.theme.MystifyPalette
import com.mystify.android.ui.theme.MystifyPreset
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.MystifySprings
import com.mystify.android.ui.theme.MystifyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        val coreVersion = MystifyNative.coreVersion()
        val nativeLoaded = MystifyNative.isLoaded

        setContent {
            var activeSkin by remember { mutableStateOf(MystifySkin.LIQUID_GLASS) }
            var selectedPresetId by remember { mutableStateOf<String?>(null) }
            val activePreset = MystifyPreset.find(selectedPresetId)

            MystifyTheme(skin = activeSkin, preset = activePreset) {
                MystifyPhaseOneScreen(
                    activeSkin = activeSkin,
                    selectedPresetId = selectedPresetId,
                    nativeLoaded = nativeLoaded,
                    coreVersion = coreVersion,
                    onSkinChange = { activeSkin = it },
                    onPresetSelect = { selectedPresetId = it },
                )
            }
        }
    }
}

@Composable
private fun MystifyPhaseOneScreen(
    activeSkin: MystifySkin,
    selectedPresetId: String?,
    nativeLoaded: Boolean,
    coreVersion: String?,
    onSkinChange: (MystifySkin) -> Unit,
    onPresetSelect: (String?) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val look = LocalMystifyLook.current

    MystifyBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Hero panel mirroring Mystify's welcome_panel (36dp continuous radius).
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = if (activeSkin == MystifySkin.LIQUID_GLASS) 36.dp else 12.dp,
                padding = 24.dp,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MystifyEqualizerHeader()

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = stringResource(R.string.welcome_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.text,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = stringResource(R.string.welcome_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(
                            text = stringResource(R.string.phase_badge),
                            accent = colors.accent,
                            textColor = colors.ink,
                            filled = true,
                        )
                        StatusPill(
                            text = "v${BuildConfig.VERSION_NAME}",
                            accent = colors.tone(0.14f),
                            textColor = colors.text,
                            filled = false,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(look.gap))

            // Rust JNI Core verification card.
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                padding = 18.dp,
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
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = colors.accent,
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.rust_core_title),
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.text,
                            )
                            Text(
                                text = if (nativeLoaded && coreVersion != null) {
                                    "${stringResource(R.string.rust_core_loaded)} · $coreVersion"
                                } else {
                                    stringResource(R.string.rust_core_fallback)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.muted,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (nativeLoaded) Color(0xFF1ED760) else Color(0xFFFF83AC)),
                    )
                }
            }

            Spacer(modifier = Modifier.height(look.gap))

            // Skin selector (Liquid Glass vs Mystify Flat).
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

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SkinChip(
                            label = stringResource(R.string.skin_liquid_glass),
                            selected = activeSkin == MystifySkin.LIQUID_GLASS,
                            onClick = { onSkinChange(MystifySkin.LIQUID_GLASS) },
                            modifier = Modifier.weight(1f),
                        )
                        SkinChip(
                            label = stringResource(R.string.skin_mystify_flat),
                            selected = activeSkin == MystifySkin.MYSTIFY_FLAT,
                            onClick = { onSkinChange(MystifySkin.MYSTIFY_FLAT) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(look.gap))

            // All 15 extracted Mystify presets + Default.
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

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ThemePreviewCard(
                            name = stringResource(R.string.preset_default),
                            palette = MystifyPalette.resolve(activeSkin, null),
                            selected = selectedPresetId == null,
                            onClick = { onPresetSelect(null) },
                        )
                        MystifyPreset.All.forEach { preset ->
                            ThemePreviewCard(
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

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    accent: Color,
    textColor: Color,
    filled: Boolean,
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (filled) accent else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (filled) Color.Transparent else accent,
                shape = CircleShape,
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
        )
    }
}

@Composable
private fun SkinChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMystifyColors.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.raised,
        animationSpec = MystifySprings.snap(),
        label = "skinBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colors.ink else colors.text,
        animationSpec = MystifySprings.snap(),
        label = "skinFg",
    )

    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(
                width = 1.dp,
                color = if (selected) colors.accent else colors.tone(0.14f),
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ThemePreviewCard(
    name: String,
    palette: MystifyPalette,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val activeColors = LocalMystifyColors.current
    val borderColor by animateColorAsState(
        targetValue = if (selected) activeColors.accent else activeColors.tone(0.10f),
        animationSpec = MystifySprings.snap(),
        label = "cardBorder",
    )

    Column(
        modifier = Modifier
            .width(126.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(activeColors.tone(0.05f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(palette.bgTop, palette.bgBottom),
                    )
                )
                .padding(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.accent),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(palette.text),
                    )
                    Box(
                        modifier = Modifier
                            .width(30.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(palette.muted.copy(alpha = 0.7f)),
                    )
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(palette.raised),
                    )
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
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = activeColors.accent,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            color = activeColors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
