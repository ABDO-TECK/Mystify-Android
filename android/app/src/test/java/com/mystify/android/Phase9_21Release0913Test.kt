package com.mystify.android

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mystify.android.core.SpotifyDeepLink
import com.mystify.android.core.SpotifyLinkParser
import com.mystify.android.ui.components.GlassQuality
import com.mystify.android.ui.components.SquircleShape
import com.mystify.android.ui.screens.computeSpectrumPollDelayMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class Phase9_21Release0913Test {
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
    fun spotifyLinkParserAcceptsValidAndBlocksUnsafeLinks10kStress() {
        assertEquals(
            SpotifyDeepLink.Track("spotify:track:3zOYmiNOuyDL0ClxJcEJ0T"),
            SpotifyLinkParser.parse("spotify:track:3zOYmiNOuyDL0ClxJcEJ0T"),
        )
        assertEquals(
            SpotifyDeepLink.Album("spotify:album:4aawyAB9vmqN3uQ7FjRGTy"),
            SpotifyLinkParser.parse("https://open.spotify.com/album/4aawyAB9vmqN3uQ7FjRGTy?si=abc123"),
        )
        assertEquals(
            SpotifyDeepLink.Playlist("spotify:playlist:37i9dQZF1DXcBWIGoYBM5M"),
            SpotifyLinkParser.parse("https://open.spotify.com/intl-ar/playlist/37i9dQZF1DXcBWIGoYBM5M?si=xyz"),
        )
        assertEquals(
            SpotifyDeepLink.Artist("spotify:artist:1vCWHaC5f2uS3yhpwWbIA6"),
            SpotifyLinkParser.parse("https://open.spotify.com/artist/1vCWHaC5f2uS3yhpwWbIA6"),
        )
        assertEquals(
            SpotifyDeepLink.Show("spotify:show:5CfCWKI5pZ28U0uOzXkDHe"),
            SpotifyLinkParser.parse("spotify:show:5CfCWKI5pZ28U0uOzXkDHe"),
        )
        assertEquals(
            SpotifyDeepLink.Episode("spotify:episode:512ojhOuo1ktJprKbVcKyQ"),
            SpotifyLinkParser.parse("https://open.spotify.com/episode/512ojhOuo1ktJprKbVcKyQ"),
        )
        assertTrue(SpotifyLinkParser.parse("https://open.spotify.com/socialsession/7AbCdEfGhIjKlMnOp") is SpotifyDeepLink.Jam)
        assertTrue(SpotifyLinkParser.parse("spotify:jam:7AbCdEfGhIjKlMnOp") is SpotifyDeepLink.Jam)

        // Security rejections:
        assertNull(SpotifyLinkParser.parse(null))
        assertNull(SpotifyLinkParser.parse(""))
        assertNull(SpotifyLinkParser.parse("http://open.spotify.com/track/3zOYmiNOuyDL0ClxJcEJ0T"))
        assertNull(SpotifyLinkParser.parse("https://evil.example.com/track/3zOYmiNOuyDL0ClxJcEJ0T"))
        assertNull(SpotifyLinkParser.parse("https://open.spotify.com.evil.com/track/3zOYmiNOuyDL0ClxJcEJ0T"))
        assertNull(SpotifyLinkParser.parse("https://open.spotify.com@evil.com/track/3zOYmiNOuyDL0ClxJcEJ0T"))
        assertNull(SpotifyLinkParser.parse("https://open.spotify.com:8443/track/3zOYmiNOuyDL0ClxJcEJ0T"))
        assertNull(SpotifyLinkParser.parse("https://open.spotify.com/track/../playlist/3zOYmiNOuyDL0ClxJcEJ0T"))
        assertNull(SpotifyLinkParser.parse("spotify:track:short"))
        assertNull(SpotifyLinkParser.parse("javascript:alert(1)"))
        assertNull(SpotifyLinkParser.parse("file:///etc/passwd"))
        assertNull(SpotifyLinkParser.parse("https://open.spotify.com/track/3zOYmiNOuyDL\n0ClxJcEJ0T"))
        assertNull(SpotifyLinkParser.parse("https://open.spotify.com/track/" + "a".repeat(520)))

        val samples = listOf(
            "spotify:track:3zOYmiNOuyDL0ClxJcEJ0T",
            "https://open.spotify.com/intl-ar/playlist/37i9dQZF1DXcBWIGoYBM5M",
            "http://evil.example.com/track/3zOYmiNOuyDL0ClxJcEJ0T",
            "https://open.spotify.com/album/4aawyAB9vmqN3uQ7FjRGTy",
        )
        val startMs = System.currentTimeMillis()
        repeat(10_000) { i ->
            val parsed = SpotifyLinkParser.parse(samples[i % samples.size])
            if (i % 4 == 2) assertNull(parsed) else assertTrue(parsed != null)
        }
        assertTrue("10k SpotifyLinkParser stress too slow", System.currentTimeMillis() - startMs < 400L)
    }

    @Test
    fun lowEndPerformanceHelpersAndSquircleOutlineCache() {
        assertEquals(0.12, computeCoilMemoryCachePercent(isLowRamDevice = true, maxHeapMb = 1024L), 0.001)
        assertEquals(0.12, computeCoilMemoryCachePercent(isLowRamDevice = false, maxHeapMb = 192L), 0.001)
        assertEquals(0.15, computeCoilMemoryCachePercent(isLowRamDevice = false, maxHeapMb = 384L), 0.001)
        assertEquals(0.18, computeCoilMemoryCachePercent(isLowRamDevice = false, maxHeapMb = 1024L), 0.001)

        assertEquals(60L, computeSpectrumPollDelayMs(GlassQuality.LOW, reduceMotion = false))
        assertEquals(60L, computeSpectrumPollDelayMs(GlassQuality.HIGH, reduceMotion = true))
        assertEquals(45L, computeSpectrumPollDelayMs(GlassQuality.REDUCED, reduceMotion = false))
        assertEquals(33L, computeSpectrumPollDelayMs(GlassQuality.HIGH, reduceMotion = false))

        assertEquals(80L to 0L, computeSnapshotPollCadence(stageOpen = true, isPlayingOrLoading = true, quality = GlassQuality.REDUCED))
        assertEquals(250L to 450L, computeSnapshotPollCadence(stageOpen = false, isPlayingOrLoading = true, quality = GlassQuality.HIGH))
        assertEquals(400L to 900L, computeSnapshotPollCadence(stageOpen = false, isPlayingOrLoading = true, quality = GlassQuality.REDUCED))
        assertEquals(1000L to 0L, computeSnapshotPollCadence(stageOpen = false, isPlayingOrLoading = false, quality = GlassQuality.HIGH))

        // Exercise SquircleShape's real CachedOutline hit/miss path on host JVM without android.graphics.Path stub.
        val shape = SquircleShape(0.dp)
        val density = Density(3f)
        val sz = Size(600f, 180f)
        val first = shape.createOutline(sz, LayoutDirection.Ltr, density)
        val second = shape.createOutline(sz, LayoutDirection.Ltr, density)
        assertSame("SquircleShape should return cached Outline for identical bounds", first, second)

        val startMs = System.currentTimeMillis()
        repeat(10_000) {
            assertSame(first, shape.createOutline(sz, LayoutDirection.Ltr, density))
        }
        assertTrue("10k SquircleShape cache stress too slow", System.currentTimeMillis() - startMs < 250L)
    }

    @Test
    fun sourceGuardsVerifyV0913UpstreamSyncPerfAndReleaseMetadata() {
        val root = findRepoRoot()

        val gradle = File(root, "android/app/build.gradle.kts").readText()
        val vc = Regex("""versionCode\s*=\s*(\d+)""").find(gradle)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("Expected versionCode >= 22 on Beta channel, got $vc", vc >= 22)
        assertTrue(
            "Expected Beta versionName (0.9.x-beta.x)",
            Regex("""versionName\s*=\s*"0\.9\.\d+-beta\.\d+"""").containsMatchIn(gradle),
        )

        val manifest = File(root, "android/app/src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("""android:scheme="spotify""""))
        assertTrue(manifest.contains("""android:host="open.spotify.com""""))

        val main = File(root, "android/app/src/main/java/com/mystify/android/MainActivity.kt").readText()
        assertTrue(main.contains("override fun onNewIntent"))
        assertTrue(main.contains("setIntent(intent)"))
        assertTrue(main.contains("SpotifyLinkParser.parse("))
        assertTrue(main.contains("removeTracksBatchOptimistic"))
        assertTrue(main.contains("hide_lyrics_toolbar"))
        assertTrue(main.contains("val browseSnapshot = remember("))
        assertTrue(main.contains("computeSnapshotPollCadence("))
        assertTrue(main.contains("bgBackdropState.invalidateCapture()"))

        val details = File(root, "android/app/src/main/java/com/mystify/android/ui/screens/DetailScreens.kt").readText()
        assertTrue(details.contains("onBatchRemoveTracks"))
        assertTrue(details.contains("""contentType = { _, _ -> "track_row" }"""))

        val lyrics = File(root, "android/app/src/main/java/com/mystify/android/ui/components/LyricsPanel.kt").readText()
        assertTrue(lyrics.contains("hideToolbar: Boolean = false"))
        assertTrue(lyrics.contains("if (!hideToolbar &&"))

        val settings = File(root, "android/app/src/main/java/com/mystify/android/ui/screens/Phase8Screens.kt").readText()
        assertTrue(settings.contains("hideLyricsToolbar: Boolean = false"))
        assertTrue(settings.contains("R.string.p103_hide_lyrics_bar_title"))

        val app = File(root, "android/app/src/main/java/com/mystify/android/MystifyApplication.kt").readText()
        assertTrue(app.contains(""""mystify_ui_prefs""""))
        assertTrue(app.contains(".allowRgb565(true)"))
        assertTrue(app.contains("computeCoilMemoryCachePercent"))

        val spec = File(root, "android/app/src/main/java/com/mystify/android/ui/components/SpectrumVisualizer.kt").readText()
        assertTrue(spec.contains("strokePath.rewind()"))
        assertTrue(spec.contains("fillPath.rewind()"))

        val shader = File(root, "android/app/src/main/java/com/mystify/android/ui/components/LiquidGlassShader.kt").readText()
        assertTrue(shader.contains("private class CachedOutline"))
        assertTrue(shader.contains("return hit.outline"))

        val lib = File(root, "android/app/src/main/java/com/mystify/android/ui/screens/LibraryScreen.kt").readText()
        assertTrue(lib.contains("contentType = { it.kind }"))

        val offArt = File(root, "android/app/src/main/java/com/mystify/android/core/OfflineArtworkStore.kt").readText()
        assertTrue(offArt.contains("image/webp"))

        val svc = File(root, "android/app/src/main/java/com/mystify/android/playback/MystifyPlaybackService.kt").readText()
        assertTrue(svc.contains("image/webp"))

        val rustLib = File(root, "rust/crates/mystify-android/src/lib.rs").readText()
        assertTrue(rustLib.contains("struct SpectrumResponse"))
        assertTrue(rustLib.contains("stress_spectrum_serialization_latency_budget"))
        assertTrue(rustLib.contains("nativePlayerSnapshot") && rustLib.contains("catch_unwind"))

        val wn = File(root, "android/app/src/main/java/com/mystify/android/ui/components/WhatsNewDialog.kt").readText()
        assertTrue(
            "WhatsNewDialog must show current Beta highlights",
            Regex("""R\.string\.wn_09\d+_""").containsMatchIn(wn),
        )
    }

    @Test
    fun allTwelveStringsXmlHave593KeysAndNoBom() {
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
            assertFalse("BOM found in $folder/strings.xml", hasBom)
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
        assertTrue("Expected at least 593 keys, got ${baseKeys.size}", baseKeys.size >= 593)
        assertTrue("p103_hide_lyrics_bar_title" in baseKeys)
        assertTrue("wn_0913_perf_title" in baseKeys)
    }
}
