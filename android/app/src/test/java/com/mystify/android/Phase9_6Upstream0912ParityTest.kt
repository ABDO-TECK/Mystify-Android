package com.mystify.android

import com.mystify.android.core.CoverShapeStyle
import com.mystify.android.core.DynamicAccentScope
import com.mystify.android.core.PlayHistoryEvent
import com.mystify.android.core.PlaylistSortKey
import com.mystify.android.core.PlaylistSortOption
import com.mystify.android.core.SongSectionLoop
import com.mystify.android.core.TrackItem
import com.mystify.android.core.TransitionsSettings
import com.mystify.android.core.VisualizerPalette
import com.mystify.android.core.VisualizerStyle
import com.mystify.android.core.buildLocalForYouMixes
import com.mystify.android.core.computeListeningCharts
import com.mystify.android.core.cycleSortOption
import com.mystify.android.core.detectArtworkFormat
import com.mystify.android.core.sanitizeArtworkFilename
import com.mystify.android.core.validateArtworkUrl
import com.mystify.android.ui.theme.findGalleryTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 9.6 regression & stress tests covering upstream Mystify v0.9.10–v0.9.12 parity.
 */
class Phase9_6Upstream0912ParityTest {

    @Test
    fun transitions_settings_round_trip_manual_crossfade() {
        val cfg = TransitionsSettings(
            gapless = true,
            crossfadeSecs = 6,
            smartCrossfade = true,
            manualCrossfade = true,
            normalizeAudio = true,
            targetLufs = -14f,
        )
        val parsed = TransitionsSettings.parse(cfg.toJson())
        assertTrue(parsed.manualCrossfade)
        assertEquals(6, parsed.crossfadeSecs)
        assertTrue(parsed.smartCrossfade)
        assertTrue(parsed.normalizeAudio)

        // Legacy JSON without manual_crossfade defaults cleanly to false.
        val legacy = TransitionsSettings.parse("""{"gapless":true,"crossfade_ms":4000}""")
        assertFalse(legacy.manualCrossfade)
        assertEquals(4, legacy.crossfadeSecs)
    }

    @Test
    fun song_section_loop_enforces_range_and_jumps_back() {
        var loop = SongSectionLoop()
        assertNull(loop.shouldLoopSectionBack(5_000L))

        loop = loop.withStart(10_000L)
        assertFalse(loop.hasValidRange)
        // Too-short B point (< 1s) must be ignored.
        assertEquals(loop, loop.withEnd(10_500L, 180_000L))

        loop = loop.withEnd(25_000L, 180_000L)
        assertTrue(loop.hasValidRange)
        assertTrue(loop.enabled)
        assertNull(loop.shouldLoopSectionBack(24_999L))
        assertEquals(10_000L, loop.shouldLoopSectionBack(25_000L))
        assertEquals(10_000L, loop.shouldLoopSectionBack(30_000L))

        loop = loop.toggleEnabled()
        assertFalse(loop.enabled)
        assertNull(loop.shouldLoopSectionBack(30_000L))

        loop = loop.clear()
        assertNull(loop.startMs)
        assertNull(loop.endMs)
    }

    @Test
    fun artwork_url_validator_blocks_unsafe_targets() {
        assertTrue(validateArtworkUrl("https://i.scdn.co/image/ab67616d000082c11234567890abcdef").isSuccess)
        assertTrue(validateArtworkUrl("http://i.scdn.co/image/123").isFailure)
        assertTrue(validateArtworkUrl("https://user:pass@i.scdn.co/image/123").isFailure)
        assertTrue(validateArtworkUrl("https://localhost/image.jpg").isFailure)
        assertTrue(validateArtworkUrl("https://127.0.0.1/image.jpg").isFailure)
        assertTrue(validateArtworkUrl("https://192.168.1.10/image.jpg").isFailure)
        assertTrue(validateArtworkUrl("https://10.0.0.1/image.jpg").isFailure)
        assertTrue(validateArtworkUrl("https://[::1]/image.jpg").isFailure)
    }

    @Test
    fun artwork_magic_bytes_and_filename_sanitizer() {
        val jpg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val webp = "RIFF1234WEBP".toByteArray(Charsets.US_ASCII)
        val bad = "<html>not an image</html>".toByteArray(Charsets.US_ASCII)

        assertEquals("jpg", detectArtworkFormat(jpg)?.extension)
        assertEquals("png", detectArtworkFormat(png)?.extension)
        assertEquals("webp", detectArtworkFormat(webp)?.extension)
        assertNull(detectArtworkFormat(bad))

        val safe = sanitizeArtworkFilename("../Track: Name?*\"<>| \u0007", "jpg")
        assertFalse(safe.contains('/'))
        assertFalse(safe.contains('\\'))
        assertFalse(safe.contains(':'))
        assertTrue(safe.endsWith(".jpg"))
        assertTrue(safe.startsWith("mystify_"))
    }

    @Test
    fun adwaita_themes_and_visual_enum_round_trips() {
        assertNotNull(findGalleryTheme("adwaita"))
        assertNotNull(findGalleryTheme("adwaita-light"))
        assertEquals(VisualizerStyle.RING, VisualizerStyle.fromId("ring"))
        assertEquals(VisualizerStyle.BARS, VisualizerStyle.fromId("unknown"))
        assertEquals(VisualizerPalette.SUNSET, VisualizerPalette.fromId("sunset"))
        assertEquals(DynamicAccentScope.NOW_PLAYING_ONLY, DynamicAccentScope.fromId("now_playing"))
        assertEquals(CoverShapeStyle.CIRCLE, CoverShapeStyle.fromId("circle"))
    }

    @Test
    fun sort_option_cycles_asc_desc_custom() {
        var opt = PlaylistSortOption()
        opt = cycleSortOption(opt, PlaylistSortKey.TITLE)
        assertEquals(PlaylistSortKey.TITLE, opt.key)
        assertTrue(opt.ascending)

        opt = cycleSortOption(opt, PlaylistSortKey.TITLE)
        assertEquals(PlaylistSortKey.TITLE, opt.key)
        assertFalse(opt.ascending)

        opt = cycleSortOption(opt, PlaylistSortKey.TITLE)
        assertEquals(PlaylistSortKey.CUSTOM, opt.key)
        assertTrue(opt.ascending)
    }

    @Test
    fun local_for_you_mixes_and_listening_charts() {
        val tracks = listOf(
            TrackItem(uri = "spotify:local:::t1:100", title = "One", artists = "Aria", album = "Dawn", durationMs = 180_000L),
            TrackItem(uri = "spotify:local:::t2:100", title = "Two", artists = "Aria", album = "Dawn", durationMs = 200_000L),
            TrackItem(uri = "spotify:local:::t3:100", title = "Three", artists = "Sol", album = "Dusk", durationMs = 210_000L),
        )
        val mixes = buildLocalForYouMixes(tracks)
        assertTrue(mixes.any { it.id == "all_mix" })
        assertTrue(mixes.any { it.title == "Aria Mix" })
        assertTrue(mixes.any { it.title == "Dawn" })

        val now = 1_760_000_000_000L
        val events = List(12) { idx ->
            PlayHistoryEvent(
                trackUri = "spotify:track:$idx",
                title = "Track $idx",
                artist = "Artist ${idx % 4}",
                durationMs = 180_000L,
                playedAtMs = now - (idx % 7) * 86_400_000L,
            )
        }
        val charts = computeListeningCharts(events, nowMs = now)
        assertEquals(7, charts.daily.size)
        assertEquals(4, charts.timeOfDay.size)
        assertEquals(7, charts.dayOfWeek.size)
        assertEquals(12, charts.dayOfWeek.sumOf { it.plays })
        assertTrue(charts.dailyAverageMinutes > 0f)
    }

    @Test
    fun stress_10000_iterations_song_section_sort_and_url_validation() {
        val safeUrl = "https://i.scdn.co/image/ab67616d000082c1deadbeef"
        var opt = PlaylistSortOption()
        val loop = SongSectionLoop(startMs = 5_000L, endMs = 15_000L, enabled = true)
        for (i in 0 until 10_000) {
            opt = cycleSortOption(opt, PlaylistSortKey.entries[i % PlaylistSortKey.entries.size])
            val jump = loop.shouldLoopSectionBack((i % 20_000).toLong())
            if (i % 20_000 >= 15_000) assertEquals(5_000L, jump) else assertNull(jump)
            if (i % 100 == 0) {
                assertTrue(validateArtworkUrl(safeUrl).isSuccess)
                assertTrue(validateArtworkUrl("http://127.0.0.1/$i").isFailure)
            }
        }
    }
}
