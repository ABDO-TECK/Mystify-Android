package com.mystify.android

import android.media.AudioDeviceInfo
import com.mystify.android.core.AudioEffectOption
import com.mystify.android.core.EQ_PRESETS
import com.mystify.android.core.EqSettings
import com.mystify.android.core.MixApplyResult
import com.mystify.android.core.TransitionsSettings
import com.mystify.android.core.computeSleepFadeGain
import com.mystify.android.core.expandBasicTo12
import com.mystify.android.core.formatDbValue
import com.mystify.android.core.formatRemainingTime
import com.mystify.android.playback.resolveDeviceKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioStudioModelsTest {
    @Test
    fun all22PresetsExpandAndRoundTripJson() {
        assertEquals(22, EQ_PRESETS.size)
        for (preset in EQ_PRESETS) {
            val expanded = expandBasicTo12(preset.basic6)
            assertEquals(12, expanded.size)
            assertTrue(expanded.all { it in -6f..6f })
        }

        val rock = EQ_PRESETS.first { it.name == "Rock" }
        val original = EqSettings()
            .withBasicPreset(rock)
            .copy(
                proMode = true,
                autoPreamp = false,
                preampDb = -2.5f,
                effectIndex = AudioEffectOption.REVERB.index,
                pitchSemitones = 3f,
                pitchCurrentOnly = true,
            )
        val parsed = EqSettings.parse(original.toJson())
        assertEquals(original, parsed)
    }

    @Test
    fun transitionsAndMixResultsParseCleanly() {
        val tr = TransitionsSettings(gapless = false, crossfadeSecs = 6, smartCrossfade = true, normalizeAudio = true, targetLufs = -14f)
        assertEquals(tr, TransitionsSettings.parse(tr.toJson()))

        val mix = MixApplyResult.parse("""{"ok":true,"length_ms":12500,"bars":8,"speed":1.02,"beatmatched":true,"from_bpm":120.0,"to_bpm":122.4}""")
        assertTrue(mix.ok)
        assertEquals(12_500L, mix.lengthMs)
        assertEquals(8, mix.bars)
        assertTrue(mix.beatmatched)
    }

    @Test
    fun sleepFadeGainAndRemainingTimeFormatProperly() {
        assertEquals(1f, computeSleepFadeGain(30_000L, 20_000L), 0.001f)
        assertEquals(0.5f, computeSleepFadeGain(10_000L, 20_000L), 0.01f)
        assertEquals(0f, computeSleepFadeGain(0L, 20_000L), 0.001f)

        assertEquals("00:05", formatRemainingTime(5_000L))
        assertEquals("14:30", formatRemainingTime(870_000L))
        assertEquals("1:05:00", formatRemainingTime(3_900_000L))
        assertEquals("+3.5", formatDbValue(3.5f))
        assertEquals("0.0", formatDbValue(0f))
        assertEquals("-2.0", formatDbValue(-2f))
    }

    @Test
    fun resolveDeviceKeyCategorizesBluetoothUsbWiredAndSpeaker() {
        val bt = resolveDeviceKey(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "WH-1000XM5")
        assertEquals("bt:wh_1000xm5", bt.key)
        assertEquals("bluetooth", bt.kind)

        val usb = resolveDeviceKey(AudioDeviceInfo.TYPE_USB_HEADSET, "FiiO KA13")
        assertEquals("usb:fiio_ka13", usb.key)

        val wired = resolveDeviceKey(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, "")
        assertEquals("wired", wired.key)

        val speaker = resolveDeviceKey(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "Speaker")
        assertEquals("speaker", speaker.key)
    }
}
