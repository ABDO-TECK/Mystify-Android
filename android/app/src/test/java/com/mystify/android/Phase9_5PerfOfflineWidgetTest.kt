package com.mystify.android

import android.media.AudioManager
import com.mystify.android.core.AuthProfileCache
import com.mystify.android.core.PlaybackStateStore
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.core.SavedPlaybackState
import com.mystify.android.core.TrackItem
import com.mystify.android.core.UserProfileInfo
import com.mystify.android.playback.AudioFocusStateMachine
import com.mystify.android.playback.computeVolumeRampSteps
import com.mystify.android.ui.components.GlassMaterialPreset
import com.mystify.android.ui.components.buildGlassEffectCacheKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression & stress suite for v0.9.5-beta.1 (Issues #24, #25, #26, #27, #28):
 * - Liquid Glass RenderEffect cache key stability & invalidation
 * - SavedPlaybackState & AuthProfileCache round-trip persistence
 * - Smooth notification AudioFocus ducking (no pause on notification pings)
 * - Volume ramp monotonicity & bounds
 */
class Phase9_5PerfOfflineWidgetTest {

    @Test
    fun glassEffectCacheKey_reusesIdenticalAndInvalidatesOnVisualChange() {
        val base = buildGlassEffectCacheKey(
            width = 400,
            height = 200,
            cornerRadiusPx = 28f,
            tintArgb = 0x5518162E,
            opacity = 0.84f,
            glow = 0f,
            glowX = 200f,
            glowY = 100f,
            preset = GlassMaterialPreset.THICK,
            isCapsule = false,
            isLight = false,
        )
        val same = buildGlassEffectCacheKey(
            width = 400,
            height = 200,
            cornerRadiusPx = 28f,
            tintArgb = 0x5518162E,
            opacity = 0.84f,
            glow = 0f,
            glowX = 200f,
            glowY = 100f,
            preset = GlassMaterialPreset.THICK,
            isCapsule = false,
            isLight = false,
        )
        assertEquals(base, same)

        val resized = buildGlassEffectCacheKey(
            width = 401,
            height = 200,
            cornerRadiusPx = 28f,
            tintArgb = 0x5518162E,
            opacity = 0.84f,
            glow = 0f,
            glowX = 200f,
            glowY = 100f,
            preset = GlassMaterialPreset.THICK,
            isCapsule = false,
            isLight = false,
        )
        assertNotEquals(base, resized)

        val recolored = buildGlassEffectCacheKey(
            width = 400,
            height = 200,
            cornerRadiusPx = 28f,
            tintArgb = 0x6618162E,
            opacity = 0.84f,
            glow = 0f,
            glowX = 200f,
            glowY = 100f,
            preset = GlassMaterialPreset.THICK,
            isCapsule = false,
            isLight = false,
        )
        assertNotEquals(base, recolored)

        val glowing = buildGlassEffectCacheKey(
            width = 400,
            height = 200,
            cornerRadiusPx = 28f,
            tintArgb = 0x5518162E,
            opacity = 0.84f,
            glow = 0.4f,
            glowX = 200f,
            glowY = 100f,
            preset = GlassMaterialPreset.THICK,
            isCapsule = false,
            isLight = false,
        )
        assertNotEquals(base, glowing)
    }

    @Test
    fun savedPlaybackState_roundTripsAndHandlesMalformedInput() {
        val track = TrackItem(
            uri = "spotify:track:abc123",
            title = "Night Drive",
            artists = "Synth Artist",
            artistUri = "spotify:artist:1",
            album = "Neon",
            albumUri = "spotify:album:2",
            durationMs = 240_000L,
            artUrl = "https://i.scdn.co/image/test",
            color = 0xFF8E8AFF.toInt(),
        )
        val snap = PlayerSnapshot(
            hasTrack = true,
            nowPlaying = track,
            contextUri = "spotify:playlist:xyz",
            contextLabel = "Chill Mix",
            playing = true,
            paused = false,
            positionMs = 65_000L,
            durationMs = 240_000L,
            shuffle = true,
            repeat = "context",
        )
        assertTrue(PlaybackStateStore.shouldPersist(snap))
        assertFalse(PlaybackStateStore.shouldPersist(PlayerSnapshot()))

        val saved = SavedPlaybackState.fromSnapshot(snap, nowMs = 123456L)
        assertNotNull(saved)
        val parsed = SavedPlaybackState.parse(saved!!.toJson())
        assertNotNull(parsed)
        assertEquals("spotify:track:abc123", parsed!!.track.uri)
        assertEquals("Night Drive", parsed.track.title)
        assertEquals("spotify:playlist:xyz", parsed.contextUri)
        assertEquals("Chill Mix", parsed.contextLabel)
        assertEquals(65_000L, parsed.positionMs)
        assertTrue(parsed.shuffle)
        assertEquals("context", parsed.repeat)

        val pausedSnap = parsed.toPausedSnapshot()
        assertTrue(pausedSnap.hasTrack)
        assertFalse(pausedSnap.playing)
        assertTrue(pausedSnap.paused)
        assertEquals(65_000L, pausedSnap.positionMs)

        assertNull(SavedPlaybackState.parse(null))
        assertNull(SavedPlaybackState.parse(""))
        assertNull(SavedPlaybackState.parse("{bad json"))
        assertNull(SavedPlaybackState.parse("""{"track":{"uri":""}}"""))
    }

    @Test
    fun authProfileCache_roundTripsCleanly() {
        val profile = UserProfileInfo(
            uri = "spotify:user:abdo",
            username = "abdo",
            displayName = "Abdo",
            avatarUrl = "https://i.scdn.co/image/avatar",
            product = "premium",
            country = "EG",
        )
        val encoded = AuthProfileCache.encodeProfile(profile)
        val decoded = AuthProfileCache.decodeProfile(encoded)
        assertEquals(profile, decoded)
        assertNull(AuthProfileCache.decodeProfile(null))
        assertNull(AuthProfileCache.decodeProfile("{}"))
    }

    @Test
    fun notificationTransientLoss_ducksWithoutPausingWhileCallsPause() {
        val sm = AudioFocusStateMachine(duckRatio = 0.25f)
        sm.onFocusGranted()

        // Notification pings send AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> smooth duck without pausing.
        val notifDuck = sm.onFocusChange(
            change = AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
            currentVolume = 0.80f,
            isPlaying = true,
            isVoiceCallOrRingtone = false,
        )
        assertFalse(notifDuck.pause)
        assertTrue(notifDuck.startDuckWatchdog)
        assertEquals(0.20f, notifDuck.setVolume!!, 0.001f)
        assertTrue(sm.isDucked)

        // Back-to-back notification must NOT double-duck.
        val second = sm.onFocusChange(
            change = AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
            currentVolume = 0.20f,
            isPlaying = true,
            isVoiceCallOrRingtone = false,
        )
        assertFalse(second.pause)
        assertNull(second.setVolume)
        assertEquals(0.80f, sm.savedVolumeBeforeDuck, 0.001f)

        // AUDIOFOCUS_GAIN restores exact pre-duck volume smoothly.
        val gain = sm.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, currentVolume = 0.20f, isPlaying = true)
        assertFalse(sm.isDucked)
        assertEquals(0.80f, gain.setVolume!!, 0.001f)

        // Competing media (AUDIOFOCUS_LOSS_TRANSIENT with isVoiceCallOrRingtone = false) MUST pause & resume!
        val competing = sm.onFocusChange(
            change = AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            currentVolume = 0.80f,
            isPlaying = true,
            isVoiceCallOrRingtone = false,
        )
        assertTrue(competing.pause)
        assertTrue(competing.cancelDuckWatchdog)
        val afterCompeting = sm.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, currentVolume = 0.80f, isPlaying = false)
        assertTrue(afterCompeting.resume)

        // Phone call MUST still pause & resume.
        val call = sm.onFocusChange(
            change = AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            currentVolume = 0.80f,
            isPlaying = true,
            isVoiceCallOrRingtone = true,
        )
        assertTrue(call.pause)
        val afterCall = sm.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, currentVolume = 0.80f, isPlaying = false)
        assertTrue(afterCall.resume)
    }

    @Test
    fun volumeRampSteps_areMonotonicAndClamped() {
        val down = computeVolumeRampSteps(from = 0.80f, to = 0.20f, steps = 6)
        assertEquals(6, down.size)
        assertEquals(0.20f, down.last(), 0.001f)
        for (i in 1 until down.size) {
            assertTrue(down[i] <= down[i - 1] + 0.0001f)
        }

        val up = computeVolumeRampSteps(from = 0.20f, to = 0.80f, steps = 8)
        assertEquals(8, up.size)
        assertEquals(0.80f, up.last(), 0.001f)
        for (i in 1 until up.size) {
            assertTrue(up[i] >= up[i - 1] - 0.0001f)
        }

        val safe = computeVolumeRampSteps(from = Float.NaN, to = 2.0f, steps = 4)
        assertTrue(safe.all { it in 0f..1f })
    }

    @Test
    fun phase95Helpers_stressLoop10kIterations() {
        for (i in 0 until 10_000) {
            val k = buildGlassEffectCacheKey(
                width = 300 + (i % 50),
                height = 120 + (i % 20),
                cornerRadiusPx = 24f,
                tintArgb = 0x5518162E,
                opacity = 0.84f,
                glow = (i % 10) / 10f,
                glowX = 100f,
                glowY = 60f,
                preset = GlassMaterialPreset.REGULAR,
                isCapsule = (i % 2) == 0,
                isLight = false,
            )
            assertTrue(k.width >= 300)
            val steps = computeVolumeRampSteps(0.8f, 0.2f, 6)
            assertEquals(6, steps.size)
            assertTrue(steps.all { it in 0f..1f })
        }
    }
}
