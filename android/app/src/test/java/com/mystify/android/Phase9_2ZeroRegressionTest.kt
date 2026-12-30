package com.mystify.android

import android.media.AudioManager
import com.mystify.android.core.UpdatePolicy
import com.mystify.android.playback.AudioFocusStateMachine
import com.mystify.android.ui.components.GlassMaterialPreset
import com.mystify.android.ui.components.resolveRealGlassConfig
import com.mystify.android.ui.screens.shouldRenderAsQuickAccessGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 9.2 (v0.9.2-beta.1) Zero-Regression & Bug-Fix Verification Suite.
 * Covers persistent-signing certificate matching, AudioFocus duck/unduck state machine,
 * real-backdrop rust-glass configuration clamping, and Mystify Home Quick Access grid logic.
 */
class Phase9_2ZeroRegressionTest {

    @Test
    fun certificatesMatchHandlesValidMismatchAndEmpty() {
        val certA = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
        val certB = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
        assertTrue(UpdatePolicy.certificatesMatch(setOf(certA), setOf(certA.uppercase())))
        assertFalse(UpdatePolicy.certificatesMatch(setOf(certA), setOf(certB)))
        assertFalse(UpdatePolicy.certificatesMatch(emptySet(), setOf(certA)))
        assertFalse(UpdatePolicy.certificatesMatch(setOf(certA), emptySet()))
    }

    @Test
    fun audioFocusStateMachineRestoresExactVolumeAfterSingleAndRepeatedDuck() {
        val sm = AudioFocusStateMachine(duckRatio = 0.25f)
        sm.onFocusGranted()
        assertTrue(sm.hasFocus)

        // First notification ducks from 0.80 -> 0.20
        val d1 = sm.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK, currentVolume = 0.80f, isPlaying = true)
        assertTrue(sm.isDucked)
        assertTrue(d1.startDuckWatchdog)
        assertNotNull(d1.setVolume)
        assertEquals(0.20f, d1.setVolume!!, 0.001f)

        // Second back-to-back notification MUST NOT double-attenuate or overwrite saved volume
        val d2 = sm.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK, currentVolume = 0.20f, isPlaying = true)
        assertTrue(sm.isDucked)
        assertNull(d2.setVolume)
        assertEquals(0.80f, sm.savedVolumeBeforeDuck, 0.001f)

        // AUDIOFOCUS_GAIN restores exact original 0.80 volume
        val gain = sm.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, currentVolume = 0.20f, isPlaying = true)
        assertFalse(sm.isDucked)
        assertTrue(gain.cancelDuckWatchdog)
        assertNotNull(gain.setVolume)
        assertEquals(0.80f, gain.setVolume!!, 0.001f)
    }

    @Test
    fun audioFocusWatchdogAndTransientPauseBehaveCleanly() {
        val sm = AudioFocusStateMachine(duckRatio = 0.25f)
        sm.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK, currentVolume = 0.72f, isPlaying = true)
        assertEquals(0.72f, sm.onWatchdogRestore()!!, 0.001f)
        assertFalse(sm.isDucked)
        assertNull(sm.onWatchdogRestore())

        val paused = sm.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, currentVolume = 0.72f, isPlaying = true)
        assertTrue(paused.pause)
        val resumed = sm.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, currentVolume = 0.72f, isPlaying = false)
        assertTrue(resumed.resume)

        sm.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, currentVolume = 0.72f, isPlaying = true)
        val perm = sm.onFocusChange(AudioManager.AUDIOFOCUS_LOSS, currentVolume = 0.72f, isPlaying = true)
        assertTrue(perm.pause)
        assertFalse(sm.resumeOnGain)
    }

    @Test
    fun realLiquidGlassConfigClampsUnsafeInputsAndHonorsPresets() {
        val dark = resolveRealGlassConfig(
            widthPx = Float.NaN,
            heightPx = 120f,
            cornerRadiusPx = 999f,
            preset = GlassMaterialPreset.REGULAR,
            isCapsule = true,
            isLight = false,
        )
        assertEquals(1f, dark.widthPx, 0.001f)
        assertEquals(0.5f, dark.cornerRadiusPx, 0.001f)
        assertEquals(2.18f, dark.cornerPower, 0.01f)
        assertTrue(dark.faceLo < dark.faceHi)

        val panel = resolveRealGlassConfig(
            widthPx = 300f,
            heightPx = 200f,
            cornerRadiusPx = 26f,
            preset = GlassMaterialPreset.THICK,
            isCapsule = false,
            isLight = true,
        )
        assertEquals(2.83f, panel.cornerPower, 0.01f)
        assertTrue(panel.blurPx > dark.blurPx)
    }

    @Test
    fun homeQuickAccessGridAppliesOnlyToOpeningSectionWithAtLeastFourCards() {
        assertTrue(shouldRenderAsQuickAccessGrid(sectionIndex = 0, cardCount = 6))
        assertTrue(shouldRenderAsQuickAccessGrid(sectionIndex = 0, cardCount = 4))
        assertFalse(shouldRenderAsQuickAccessGrid(sectionIndex = 0, cardCount = 3))
        assertFalse(shouldRenderAsQuickAccessGrid(sectionIndex = 1, cardCount = 6))
    }
}
