package com.mystify.android

import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.core.TrackItem
import com.mystify.android.core.applyOptimisticPlayerCommand
import com.mystify.android.core.computeRemainingDownloadPercent
import com.mystify.android.ui.components.canDrawBackdropLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression & stress suite for v0.9.4-beta.1 fixes (Issues #20, #21, #22, #23):
 * - Non-recursive backdrop recording guard (fixes Account tab release crash)
 * - Instant optimistic player command state transitions (fixes Play/Pause lag)
 * - Consistent remaining download percentage across ring, banner, and 3-dot sheet
 */
class Phase9_4FixesRegressionTest {

    @Test
    fun backdropLayerGuard_blocksRecursionAndDegenerateSizes() {
        assertFalse(canDrawBackdropLayer(width = 0, height = 100, hasRecorded = true, isRecording = false))
        assertFalse(canDrawBackdropLayer(width = 100, height = 0, hasRecorded = true, isRecording = false))
        assertFalse(canDrawBackdropLayer(width = -10, height = 100, hasRecorded = true, isRecording = false))
        assertFalse(canDrawBackdropLayer(width = 1080, height = 2400, hasRecorded = false, isRecording = false))
        assertFalse(canDrawBackdropLayer(width = 1080, height = 2400, hasRecorded = true, isRecording = true))
        assertTrue(canDrawBackdropLayer(width = 1080, height = 2400, hasRecorded = true, isRecording = false))
    }

    @Test
    fun optimisticPlayerCommand_handlesTransportModesAndBounds() {
        val sample = TrackItem(
            uri = "spotify:track:test",
            title = "Test Song",
            artists = "Artist",
            album = "Album",
            durationMs = 180_000L,
        )
        val idle = PlayerSnapshot()
        assertEquals(idle, applyOptimisticPlayerCommand(idle, "toggle"))
        assertEquals(idle, applyOptimisticPlayerCommand(idle, "play"))
        assertEquals(idle, applyOptimisticPlayerCommand(idle, "pause"))
        assertEquals(idle, applyOptimisticPlayerCommand(idle, "next"))

        val playing = PlayerSnapshot(
            hasTrack = true,
            nowPlaying = sample,
            playing = true,
            paused = false,
            durationMs = 180_000L,
            volume = 0.7f,
            shuffle = false,
            repeat = "off",
        )

        val paused = applyOptimisticPlayerCommand(playing, "toggle")
        assertFalse(paused.playing)
        assertTrue(paused.paused)

        val resumed = applyOptimisticPlayerCommand(paused, "toggle")
        assertTrue(resumed.playing)
        assertFalse(resumed.paused)

        assertTrue(applyOptimisticPlayerCommand(playing, "toggle_shuffle").shuffle)
        assertFalse(applyOptimisticPlayerCommand(playing.copy(shuffle = true), "toggle_shuffle").shuffle)

        val r1 = applyOptimisticPlayerCommand(playing, "cycle_repeat")
        assertEquals("context", r1.repeat)
        val r2 = applyOptimisticPlayerCommand(r1, "cycle_repeat")
        assertEquals("track", r2.repeat)
        val r3 = applyOptimisticPlayerCommand(r2, "cycle_repeat")
        assertEquals("off", r3.repeat)

        assertEquals(0L, applyOptimisticPlayerCommand(playing, "seek", -500L).positionMs)
        assertEquals(90_000L, applyOptimisticPlayerCommand(playing, "seek", 90_000L).positionMs)
        assertEquals(180_000L, applyOptimisticPlayerCommand(playing, "seek", 999_999L).positionMs)

        assertEquals(0f, applyOptimisticPlayerCommand(playing, "volume", -50L).volume, 0.0001f)
        assertEquals(0.5f, applyOptimisticPlayerCommand(playing, "volume", 500L).volume, 0.0001f)
        assertEquals(1f, applyOptimisticPlayerCommand(playing, "volume", 5000L).volume, 0.0001f)

        assertTrue(applyOptimisticPlayerCommand(playing, "next").audioLoading)
        assertTrue(applyOptimisticPlayerCommand(playing, "previous").audioLoading)
    }

    @Test
    fun remainingDownloadPercent_isConsistentAndSafe() {
        assertEquals(100, computeRemainingDownloadPercent(done = 0, total = 10, fraction = 0f))
        assertEquals(70, computeRemainingDownloadPercent(done = 3, total = 10, fraction = 0.9f))
        assertEquals(0, computeRemainingDownloadPercent(done = 10, total = 10, fraction = 0.5f))
        assertEquals(0, computeRemainingDownloadPercent(done = 15, total = 10, fraction = 1f))
        assertEquals(36, computeRemainingDownloadPercent(done = 0, total = 0, fraction = 0.64f))
        assertEquals(100, computeRemainingDownloadPercent(done = 0, total = 0, fraction = Float.NaN))
        assertEquals(100, computeRemainingDownloadPercent(done = 0, total = 0, fraction = Float.NEGATIVE_INFINITY))
        assertEquals(100, computeRemainingDownloadPercent(done = 0, total = 0, fraction = Float.POSITIVE_INFINITY))
    }

    @Test
    fun phase94Helpers_stressLoop10kIterations() {
        var state = PlayerSnapshot(
            hasTrack = true,
            nowPlaying = TrackItem(uri = "spotify:track:s", title = "S", artists = "A", album = "B", durationMs = 200_000L),
            playing = true,
            paused = false,
            durationMs = 200_000L,
        )
        for (i in 0 until 10_000) {
            state = applyOptimisticPlayerCommand(state, "toggle")
            state = applyOptimisticPlayerCommand(state, "toggle_shuffle")
            state = applyOptimisticPlayerCommand(state, "cycle_repeat")
            state = applyOptimisticPlayerCommand(state, "seek", (i * 37L) - 1000L)
            state = applyOptimisticPlayerCommand(state, "volume", (i % 1500) - 200L)
            val pct = computeRemainingDownloadPercent(i % 11, 10, (i % 100) / 100f)
            assertTrue(pct in 0..100)
            assertTrue(state.positionMs in 0L..200_000L)
            assertTrue(state.volume in 0f..1f)
            assertFalse(canDrawBackdropLayer(1080, 2400, true, isRecording = true))
            assertTrue(canDrawBackdropLayer(1080, 2400, true, isRecording = false))
        }
    }
}
