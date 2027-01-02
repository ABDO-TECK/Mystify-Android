package com.mystify.android

import android.content.Intent
import com.mystify.android.core.PlaybackRestorePolicy
import com.mystify.android.core.SavedPlaybackState
import com.mystify.android.core.TrackItem
import com.mystify.android.playback.MainActivityLaunchPolicy
import com.mystify.android.ui.components.canDrawGlassBackdropContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase9_22NotificationAndRestoreTest {
    private fun findRepoRoot(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir.parentFile != null) {
            if (File(dir, "android/app/src/main/AndroidManifest.xml").exists()) {
                return dir
            }
            dir = dir.parentFile
        }
        error("Could not locate repository root from ${System.getProperty("user.dir")}")
    }

    @Test
    fun mainActivityLaunchPolicyHasRequiredResumeFlags() {
        val flags = MainActivityLaunchPolicy.REQUIRED_RESUME_FLAGS
        assertTrue((flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
        assertTrue((flags and Intent.FLAG_ACTIVITY_SINGLE_TOP) != 0)
        assertTrue((flags and Intent.FLAG_ACTIVITY_REORDER_TO_FRONT) != 0)
        assertTrue((flags and Intent.FLAG_ACTIVITY_CLEAR_TOP) != 0)
    }

    @Test
    fun canDrawGlassBackdropContentGuardsDegenerateAndMissingEffect10kStress() {
        assertTrue(canDrawGlassBackdropContent(backdropReady = true, width = 200, height = 80, hasEffect = true))
        assertFalse(canDrawGlassBackdropContent(backdropReady = false, width = 200, height = 80, hasEffect = true))
        assertFalse(canDrawGlassBackdropContent(backdropReady = true, width = 0, height = 80, hasEffect = true))
        assertFalse(canDrawGlassBackdropContent(backdropReady = true, width = 1, height = 80, hasEffect = true))
        assertFalse(canDrawGlassBackdropContent(backdropReady = true, width = 200, height = 1, hasEffect = true))
        assertFalse(canDrawGlassBackdropContent(backdropReady = true, width = -10, height = 80, hasEffect = true))
        assertFalse(canDrawGlassBackdropContent(backdropReady = true, width = 200, height = 80, hasEffect = false))

        var allowed = 0
        for (i in 0 until 10_000) {
            val ready = (i and 1) == 0
            val hasEff = (i and 2) == 0
            val w = (i % 5)
            val h = ((i / 5) % 5)
            val ok = canDrawGlassBackdropContent(ready, w, h, hasEff)
            assertEquals(ready && hasEff && w > 1 && h > 1, ok)
            if (ok) allowed++
        }
        assertTrue(allowed > 0)
    }

    @Test
    fun playbackRestorePolicyEnforcesTtlOfflineAndHydration10kStress() {
        val now = 1_760_000_000_000L
        val maxAge = PlaybackRestorePolicy.MAX_RESTORE_AGE_MS

        // Freshness boundaries
        assertFalse(PlaybackRestorePolicy.isFreshForRestore(savedAtMs = 0L, nowMs = now))
        assertFalse(PlaybackRestorePolicy.isFreshForRestore(savedAtMs = -100L, nowMs = now))
        assertFalse(PlaybackRestorePolicy.isFreshForRestore(savedAtMs = now + maxAge, nowMs = now))
        assertFalse(
            PlaybackRestorePolicy.isFreshForRestore(
                savedAtMs = now + PlaybackRestorePolicy.MAX_FUTURE_SKEW_MS + 1L,
                nowMs = now,
            ),
        )
        assertTrue(
            PlaybackRestorePolicy.isFreshForRestore(
                savedAtMs = now + PlaybackRestorePolicy.MAX_FUTURE_SKEW_MS,
                nowMs = now,
            ),
        )
        assertTrue(PlaybackRestorePolicy.isFreshForRestore(savedAtMs = now, nowMs = now))
        assertTrue(PlaybackRestorePolicy.isFreshForRestore(savedAtMs = now - maxAge, nowMs = now))
        assertFalse(PlaybackRestorePolicy.isFreshForRestore(savedAtMs = now - maxAge - 1L, nowMs = now))
        assertFalse(PlaybackRestorePolicy.isFreshForRestore(savedAtMs = now, nowMs = now, maxAgeMs = 0L))

        val sampleTrack = TrackItem(
            uri = "spotify:track:3zOYmiNOuyDL0ClxJcEJ0T",
            title = "Night Drive",
            artists = "Mystify Artist",
            artistUri = "spotify:artist:1vCWHaC5f2uS3yhpwWbIA6",
            album = "Afterglow",
            albumUri = "spotify:album:4aawyAB9vmqN3uQ7FjRGTy",
            durationMs = 215_000L,
            artUrl = "https://i.scdn.co/image/test",
            color = 0xFF7B61FF.toInt(),
            playable = true,
            explicit = false,
        )
        val freshSaved = SavedPlaybackState(
            track = sampleTrack,
            contextUri = "spotify:playlist:37i9dQZF1DXcBWIGoYBM5M",
            contextLabel = "Favorites",
            positionMs = 45_000L,
            shuffle = true,
            repeat = "context",
            savedAtMs = now - 30_000L,
        )
        val staleSaved = freshSaved.copy(savedAtMs = now - maxAge - 10_000L)

        // JSON round-trip preserves savedAtMs and core metadata (zero regression)
        val parsed = SavedPlaybackState.parse(freshSaved.toJson())
        assertNotNull(parsed)
        assertEquals(freshSaved.savedAtMs, parsed!!.savedAtMs)
        assertEquals(freshSaved.track.uri, parsed.track.uri)
        assertEquals(freshSaved.positionMs, parsed.positionMs)
        assertEquals(freshSaved.shuffle, parsed.shuffle)
        assertEquals(freshSaved.repeat, parsed.repeat)

        // Initial snapshot resolution
        val restoredFresh = PlaybackRestorePolicy.resolveInitialRestoredSnapshot(freshSaved, volume = 0.65f, nowMs = now)
        assertTrue(restoredFresh.hasTrack)
        assertFalse(restoredFresh.playing)
        assertTrue(restoredFresh.paused)
        assertEquals(0.65f, restoredFresh.volume, 0.0001f)
        assertEquals(sampleTrack.uri, restoredFresh.nowPlaying?.uri)

        val clearedStale = PlaybackRestorePolicy.resolveInitialRestoredSnapshot(staleSaved, volume = 0.55f, nowMs = now)
        assertFalse(clearedStale.hasTrack)
        assertNull(clearedStale.nowPlaying)
        assertEquals(0.55f, clearedStale.volume, 0.0001f)

        val clearedNull = PlaybackRestorePolicy.resolveInitialRestoredSnapshot(null, volume = Float.NaN, nowMs = now)
        assertFalse(clearedNull.hasTrack)
        assertEquals(0.8f, clearedNull.volume, 0.0001f)

        // Offline playability checks
        val offlineSet = setOf("spotify:track:pinned1", "spotify:track:pinned2")
        assertTrue(PlaybackRestorePolicy.isTrackPlayableOffline("spotify:track:pinned1", offlineSet))
        assertTrue(PlaybackRestorePolicy.isTrackPlayableOffline("local:/music/song.flac", offlineSet))
        assertTrue(PlaybackRestorePolicy.isTrackPlayableOffline("spotify:local:::song:180", offlineSet))
        assertFalse(PlaybackRestorePolicy.isTrackPlayableOffline(sampleTrack.uri, offlineSet))

        // Hydration guard across actions
        for (action in listOf("toggle", "play", "next", "previous", "seek")) {
            assertTrue(PlaybackRestorePolicy.shouldHydrateNativePlayerBeforeCommand(action, nativeHasTrack = false))
            assertFalse(PlaybackRestorePolicy.shouldHydrateNativePlayerBeforeCommand(action, nativeHasTrack = true))
        }
        assertFalse(PlaybackRestorePolicy.shouldHydrateNativePlayerBeforeCommand("pause", nativeHasTrack = false))
        assertFalse(PlaybackRestorePolicy.shouldHydrateNativePlayerBeforeCommand("volume", nativeHasTrack = false))

        // 10,000-iteration stress test
        for (i in 0 until 10_000) {
            val delta = (i.toLong() - 2_000L) * 1_500L
            val savedAt = now - delta
            val expectedFresh = savedAt > 0L &&
                savedAt <= now + PlaybackRestorePolicy.MAX_FUTURE_SKEW_MS &&
                (now - savedAt).coerceAtLeast(0L) <= maxAge
            assertEquals(expectedFresh, PlaybackRestorePolicy.isFreshForRestore(savedAt, now, maxAge))
        }
    }

    @Test
    fun sourceGuardsVerifySingleTaskBackdropClippingAndSafeRestore() {
        val root = findRepoRoot()

        val manifest = File(root, "android/app/src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("""android:launchMode="singleTask""""))

        val service = File(root, "android/app/src/main/java/com/mystify/android/playback/MystifyPlaybackService.kt").readText()
        assertTrue(service.contains("object MainActivityLaunchPolicy"))
        assertTrue(service.contains("MainActivityLaunchPolicy.buildResumeAppIntent(this)"))

        val widget = File(root, "android/app/src/main/java/com/mystify/android/playback/MystifyPlayerWidgetProvider.kt").readText()
        assertTrue(widget.contains("MainActivityLaunchPolicy.buildResumeAppIntent(context)"))

        val tile = File(root, "android/app/src/main/java/com/mystify/android/playback/MystifyQuickTileService.kt").readText()
        assertTrue(tile.contains("MainActivityLaunchPolicy.buildResumeAppIntent("))

        val backdrop = File(root, "android/app/src/main/java/com/mystify/android/ui/components/LiquidBackdrop.kt").readText()
        assertTrue(backdrop.contains("fun canDrawGlassBackdropContent("))
        assertTrue(backdrop.contains("runCatching {"))
        assertTrue(backdrop.contains("clipRect(0f, 0f, size.width, size.height)"))
        assertTrue(backdrop.contains("clip = true\n                val sz = localSize.value"))

        val store = File(root, "android/app/src/main/java/com/mystify/android/core/PlaybackStateStore.kt").readText()
        assertTrue(store.contains("object PlaybackRestorePolicy"))
        assertTrue(store.contains("fun loadFresh("))

        val main = File(root, "android/app/src/main/java/com/mystify/android/MainActivity.kt").readText()
        assertTrue(main.contains("Lifecycle.Event.ON_STOP"))
        assertTrue(main.contains("Lifecycle.Event.ON_RESUME"))
        assertTrue(main.contains("resumeSurfaceEpochState"))
        assertTrue(main.contains("contentLayerOffsetRef = remember { OffsetWindowRef() }"))
        assertTrue(main.contains("hasLiveEngineSnapshot"))
        assertTrue(main.contains("PlaybackRestorePolicy.shouldHydrateNativePlayerBeforeCommand("))
        assertTrue(main.contains("PlaybackStateStore.loadFresh("))
        assertTrue(main.contains("withContext(Dispatchers.IO) { pluginStore.load() }"))
        assertTrue(main.contains("isWindowResumed && useHardwareGlass"))
    }
}
