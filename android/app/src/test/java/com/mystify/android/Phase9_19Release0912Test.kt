package com.mystify.android

import com.mystify.android.core.OfflineArtworkStore
import com.mystify.android.core.PlaybackStateStore
import com.mystify.android.core.clampPersistedVolume
import com.mystify.android.ui.screens.computeHasPendingOfflineSync
import com.mystify.android.ui.screens.computeStageDropletMorph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs

class Phase9_19Release0912Test {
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
    fun volumePersistenceClampHandlesBoundsAndNonFinite() {
        assertEquals(0.0f, clampPersistedVolume(-0.5f), 0.0001f)
        assertEquals(0.0f, clampPersistedVolume(0.0f), 0.0001f)
        assertEquals(0.42f, clampPersistedVolume(0.42f), 0.0001f)
        assertEquals(1.0f, clampPersistedVolume(1.0f), 0.0001f)
        assertEquals(1.0f, clampPersistedVolume(2.5f), 0.0001f)
        assertEquals(PlaybackStateStore.DEFAULT_VOLUME, clampPersistedVolume(Float.NaN), 0.0001f)
        assertEquals(PlaybackStateStore.DEFAULT_VOLUME, clampPersistedVolume(Float.POSITIVE_INFINITY), 0.0001f)
        assertEquals(PlaybackStateStore.DEFAULT_VOLUME, clampPersistedVolume(Float.NEGATIVE_INFINITY), 0.0001f)
    }

    @Test
    fun offlineSyncBadgeNeverShowsOfflineAndIgnoresUnplayableTracks() {
        // Offline MUST never show "Needs Sync" regardless of counts.
        assertFalse(computeHasPendingOfflineSync(isOnline = false, isDownloaded = true, pinnedCount = 0, offlineTotalCount = 10, playableTrackCount = 20))
        assertFalse(computeHasPendingOfflineSync(isOnline = false, isDownloaded = true, pinnedCount = 5, offlineTotalCount = 5, playableTrackCount = 5))
        // Not downloaded never shows "Needs Sync".
        assertFalse(computeHasPendingOfflineSync(isOnline = true, isDownloaded = false, pinnedCount = 0, offlineTotalCount = 10, playableTrackCount = 10))
        // Online + downloaded + matching playable count -> fully synced!
        assertFalse(computeHasPendingOfflineSync(isOnline = true, isDownloaded = true, pinnedCount = 10, offlineTotalCount = 10, playableTrackCount = 10))
        // Online + fewer playable tracks than cached offline total -> no false sync!
        assertFalse(computeHasPendingOfflineSync(isOnline = true, isDownloaded = true, pinnedCount = 10, offlineTotalCount = 10, playableTrackCount = 8))
        // Online + missing pins -> needs sync.
        assertTrue(computeHasPendingOfflineSync(isOnline = true, isDownloaded = true, pinnedCount = 7, offlineTotalCount = 10, playableTrackCount = 10))
        // Online + newly added playable tracks -> needs sync.
        assertTrue(computeHasPendingOfflineSync(isOnline = true, isDownloaded = true, pinnedCount = 10, offlineTotalCount = 10, playableTrackCount = 12))
    }

    @Test
    fun offlineArtworkStoreHashesHttpsOnlyRejectsUnsafeUrlsAnd10kStress() {
        val valid = "https://i.scdn.co/image/ab67616d0000b2731234567890abcdef"
        val fileA = OfflineArtworkStore.artFileNameForUrl(valid)
        val fileB = OfflineArtworkStore.artFileNameForUrl(valid)
        assertNotNull(fileA)
        assertEquals(fileA, fileB)
        assertTrue("Expected 64-char SHA-256 hex + .img", Regex("^[0-9a-f]{64}\\.img$").matches(fileA!!))

        // Reject unsafe schemes, traversal, blanks, oversized URLs.
        assertNull(OfflineArtworkStore.artFileNameForUrl(null))
        assertNull(OfflineArtworkStore.artFileNameForUrl(""))
        assertNull(OfflineArtworkStore.artFileNameForUrl("http://i.scdn.co/image/abc"))
        assertNull(OfflineArtworkStore.artFileNameForUrl("file:///etc/passwd"))
        assertNull(OfflineArtworkStore.artFileNameForUrl("content://media/external/images/1"))
        assertNull(OfflineArtworkStore.artFileNameForUrl("../../../secret.key"))
        assertNull(OfflineArtworkStore.artFileNameForUrl("https://example.com/" + "a".repeat(2050)))

        // 10k-iteration latency & uniqueness sanity stress test.
        val startMs = System.currentTimeMillis()
        repeat(10_000) { i ->
            val name = OfflineArtworkStore.artFileNameForUrl("https://i.scdn.co/image/cover_$i")
            assertNotNull(name)
            assertTrue(name!!.endsWith(".img") && !name.contains("/") && !name.contains("\\"))
        }
        val elapsedMs = System.currentTimeMillis() - startMs
        assertTrue("10k artwork hash stress took too long: ${elapsedMs}ms", elapsedMs < 1500L)
    }

    @Test
    fun stageDropletMorphIsProportionalNoPancakeSquashAndAboveBottomBar() {
        val rw = 1080f
        val rh = 2400f
        val miniLeft = 36f
        val miniTop = 2010f
        val miniWidth = 1008f
        val miniHeight = 176f
        val miniBottom = miniTop + miniHeight

        // Collapsed state rests EXACTLY on MiniPlayerBar bottom (above MystifyBottomBar).
        val collapsed = computeStageDropletMorph(0f, rw, rh, miniLeft, miniTop, miniWidth, miniHeight)
        val stageBottomY = (rh * 0.5f + collapsed.translationYPx) + (rh * collapsed.scaleY) * 0.5f
        assertTrue("Stage bottom $stageBottomY must equal MiniPlayer bottom $miniBottom", abs(stageBottomY - miniBottom) < 2f)

        // Sweep progress 0..1: aspect ratio stays strictly proportional (NO flat pancake squash!).
        val startMs = System.currentTimeMillis()
        repeat(10_000) { i ->
            val p = (i % 101) / 100f
            val m = computeStageDropletMorph(p, rw, rh, miniLeft, miniTop, miniWidth, miniHeight)
            assertTrue("Non-finite morph at p=$p", m.scaleX.isFinite() && m.scaleY.isFinite() && m.translationYPx.isFinite())
            assertTrue("scaleY too small (squashed) at p=$p: ${m.scaleY}", m.scaleY >= 0.60f)
            assertTrue("scaleX too small at p=$p: ${m.scaleX}", m.scaleX >= 0.60f)
            val ratio = m.scaleY / m.scaleX
            assertTrue("Aspect ratio distorted at p=$p: $ratio", abs(ratio - 1f) < 0.08f)
        }
        val elapsedMs = System.currentTimeMillis() - startMs
        assertTrue("10k proportional droplet morph stress took too long: ${elapsedMs}ms", elapsedMs < 250L)
    }

    @Test
    fun sourceGuardsVerifyV0912BetaGlassVolumeAccentArtworkAndReleaseLock() {
        val root = findRepoRoot()

        val gradle = File(root, "android/app/build.gradle.kts").readText()
        val vc = Regex("""versionCode\s*=\s*(\d+)""").find(gradle)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("Expected versionCode >= 21 on Beta channel, got $vc", vc >= 21)
        assertTrue(
            "Expected Beta versionName (0.9.x-beta.x)",
            Regex("""versionName\s*=\s*"0\.9\.\d+-beta\.\d+"""").containsMatchIn(gradle),
        )

        val backdrop = File(root, "android/app/src/main/java/com/mystify/android/ui/components/LiquidBackdrop.kt").readText()
        assertTrue("liquidBackdropSource must wait for 2 settled frames", backdrop.contains("state.recordedFrames >= 2"))
        assertTrue("RealLiquidGlassBackdropLayer must track settledOverlayOffset", backdrop.contains("settledOverlayOffset"))
        assertTrue("RealLiquidGlassBackdropLayer must keep OffsetRef for scrolling", backdrop.contains("val localOffsetRef = remember { OffsetRef() }"))

        val store = File(root, "android/app/src/main/java/com/mystify/android/core/PlaybackStateStore.kt").readText()
        assertTrue("PlaybackStateStore must expose saveVolume", store.contains("fun saveVolume("))
        assertTrue("PlaybackStateStore must expose loadVolume", store.contains("fun loadVolume("))

        val main = File(root, "android/app/src/main/java/com/mystify/android/MainActivity.kt").readText()
        assertTrue("MainActivity must persist volume on command", main.contains("PlaybackStateStore.saveVolume("))
        assertTrue("MainActivity must load saved volume", main.contains("PlaybackStateStore.loadVolume("))

        val cold = File(root, "android/app/src/main/java/com/mystify/android/playback/MystifyColdStartHelper.kt").readText()
        assertTrue("ColdStartHelper must restore volume", cold.contains("PlaybackStateStore.loadVolume("))

        val colors = File(root, "android/app/src/main/java/com/mystify/android/ui/theme/MystifyColors.kt").readText()
        assertTrue("MystifyPalette must expose isDynamicAccentActive", colors.contains("val isDynamicAccentActive: Boolean"))

        val controls = File(root, "android/app/src/main/java/com/mystify/android/ui/components/LiquidGlassControls.kt").readText()
        assertFalse("MystifyPlayButton must not hardcode 0xFFD0C4FF", controls.contains("0xFFD0C4FF"))

        val details = File(root, "android/app/src/main/java/com/mystify/android/ui/screens/DetailScreens.kt").readText()
        assertTrue("DetailScreens must use computeHasPendingOfflineSync", details.contains("computeHasPendingOfflineSync("))
        assertTrue("DetailScreens must backfill offline artwork", details.contains("OfflineArtworkStore.prefetchUrls("))

        val worker = File(root, "android/app/src/main/java/com/mystify/android/playback/OfflineDownloadWorker.kt").readText()
        assertTrue("OfflineDownloadWorker must prefetch artwork", worker.contains("OfflineArtworkStore.prefetchUrls("))

        val app = File(root, "android/app/src/main/java/com/mystify/android/MystifyApplication.kt").readText()
        assertTrue("MystifyApplication must register OfflineArtworkCoilInterceptor", app.contains("OfflineArtworkCoilInterceptor("))

        val svc = File(root, "android/app/src/main/java/com/mystify/android/playback/MystifyPlaybackService.kt").readText()
        assertTrue("MystifyPlaybackService must read OfflineArtworkStore", svc.contains("OfflineArtworkStore.fileForUrl("))

        val wn = File(root, "android/app/src/main/java/com/mystify/android/ui/components/WhatsNewDialog.kt").readText()
        assertTrue("WhatsNewDialog must show current Beta highlights", Regex("""R\.string\.wn_09\d+_""").containsMatchIn(wn))
    }

    @Test
    fun allTwelveStringsXmlHaveIdenticalKeysAndNoBom() {
        val root = findRepoRoot()
        val resDir = File(root, "android/app/src/main/res")
        val folders = listOf(
            "values", "values-ar", "values-de", "values-es", "values-fr", "values-it",
            "values-ja", "values-ko", "values-pt", "values-ru", "values-tr", "values-zh",
        )
        val dbf = DocumentBuilderFactory.newInstance()
        val baseKeys = mutableSetOf<String>()
        folders.forEach { folder ->
            val file = File(resDir, "$folder/strings.xml")
            val bytes = file.readBytes()
            val hasBom = bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
            assertFalse("UTF-8 BOM detected in $folder/strings.xml", hasBom)
            val doc = dbf.newDocumentBuilder().parse(file)
            val nodes = doc.getElementsByTagName("string")
            val keys = mutableSetOf<String>()
            for (i in 0 until nodes.length) {
                val name = nodes.item(i).attributes.getNamedItem("name")?.nodeValue
                if (!name.isNullOrBlank()) keys.add(name)
            }
            if (folder == "values") baseKeys.addAll(keys)
            else assertEquals("Key parity mismatch in $folder/strings.xml", baseKeys, keys)
        }
        assertTrue("Expected wn_0912_morph_title in values/strings.xml", "wn_0912_morph_title" in baseKeys)
    }
}
