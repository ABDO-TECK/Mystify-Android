package com.mystify.android

import com.mystify.android.core.COLLECTION_TRACKS_URI
import com.mystify.android.core.JamLinkParser
import com.mystify.android.core.JamStateResult
import com.mystify.android.core.LIKED_SONGS_URI
import com.mystify.android.core.LyricLineItem
import com.mystify.android.core.PitchKeyMath
import com.mystify.android.core.PlayHistoryEvent
import com.mystify.android.core.PlaylistSortKey
import com.mystify.android.core.PlaylistSortOption
import com.mystify.android.core.StatsRankDelta
import com.mystify.android.core.TrackItem
import com.mystify.android.core.UpdatePolicy
import com.mystify.android.core.buildLocalMusicLibrary
import com.mystify.android.core.computePlaylistStats
import com.mystify.android.core.computeWeeklyRecap
import com.mystify.android.core.filterTracks
import com.mystify.android.core.sortTracks
import com.mystify.android.core.spotifyShareUrl
import com.mystify.android.playback.OfflineDownloadWorker
import com.mystify.android.ui.components.GlassMaterialPreset
import com.mystify.android.ui.components.LyricDisplayRow
import com.mystify.android.ui.components.WindowWidthClass
import com.mystify.android.ui.components.buildLyricDisplayRows
import com.mystify.android.ui.components.classifyWindowWidth
import com.mystify.android.ui.components.computeEstimatedWords
import com.mystify.android.ui.components.sanitizeLiquidGlassUniforms
import com.mystify.android.ui.components.steadyLyricClock
import com.mystify.android.ui.theme.parseCssTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 9.1 (v0.9.1-beta.1) Zero-Regression & Feature Verification Suite.
 * Covers authentic Liquid Glass uniforms, Verse/Sung lyrics timing, Liked Songs tools,
 * offline download canonicalization, Pitch/Camelot math, Spotify Jam security/parser,
 * local music dedup/grouping, weekly listening recaps, and Phase 1–9 smoke checks.
 */
class Phase9_1ZeroRegressionTest {

    @Test
    fun liquidGlassPresetsAndSanitizerClampUnsafeInputs() {
        val u = sanitizeLiquidGlassUniforms(
            widthPx = Float.NaN,
            heightPx = Float.POSITIVE_INFINITY,
            cornerRadiusPx = 999f,
            refractionStrength = -5f,
            rimIntensity = 9f,
            panelOpacity = 0.001f,
            preset = GlassMaterialPreset.THICK,
            isCapsule = true,
            pressGlow = Float.NaN,
        )
        assertEquals(1f, u.widthPx, 0.001f)
        assertEquals(1f, u.heightPx, 0.001f)
        assertEquals(0.5f, u.cornerRadiusPx, 0.001f)
        assertEquals(0f, u.refractionStrength, 0.001f)
        assertEquals(1f, u.rimIntensity, 0.001f)
        assertEquals(0.05f, u.panelOpacity, 0.001f)
        assertEquals(0f, u.pressGlow, 0.001f)
        assertEquals(2.18f, u.cornerPower, 0.01f)
    }

    @Test
    fun lyricsClockWordsAndInstrumentalGapsWorkCleanly() {
        // Small drift smooths gradually without snapping backwards
        val smooth = steadyLyricClock(shownMs = 1000.0, elapsedMs = 16.0, reportedMs = 1050.0)
        assertTrue(smooth > 1016.0 && smooth < 1050.0)
        // Large seek (> 250ms) snaps immediately
        assertEquals(5000.0, steadyLyricClock(shownMs = 1000.0, elapsedMs = 16.0, reportedMs = 5000.0), 0.001)

        val lines = listOf(
            LyricLineItem(startMs = 0L, words = "Hello world"),
            LyricLineItem(startMs = 9000L, words = "Second line here"),
        )
        val rows = buildLyricDisplayRows(lines, isSynced = true, durationMs = 15_000L)
        assertTrue(rows.any { it is LyricDisplayRow.Instrumental })

        val words = computeEstimatedWords(lines[0], lineDurationMs = 2000L)
        assertEquals(2, words.size)
        assertTrue(words[0].fromMs <= words[1].fromMs)
        assertTrue(words[0].untilMs > words[0].fromMs)
    }

    @Test
    fun playlistToolsSortFilterStatsAndShareUrl() {
        val tracks = listOf(
            TrackItem(uri = "spotify:track:1", title = "Zebra", artists = "Beta", album = "X", durationMs = 200_000L),
            TrackItem(uri = "spotify:track:2", title = "Alpha", artists = "Gamma", album = "A", durationMs = 100_000L),
            TrackItem(uri = "spotify:track:3", title = "Middle", artists = "Alpha", album = "M", durationMs = 150_000L),
        )
        val sortedTitle = sortTracks(tracks, PlaylistSortOption(PlaylistSortKey.TITLE, ascending = true))
        assertEquals("Alpha", sortedTitle.first().title)

        val sortedDurDesc = sortTracks(tracks, PlaylistSortOption(PlaylistSortKey.DURATION, ascending = false))
        assertEquals("Zebra", sortedDurDesc.first().title)

        val filtered = filterTracks(tracks, "gamma")
        assertEquals(1, filtered.size)
        assertEquals("Alpha", filtered.first().title)

        val stats = computePlaylistStats(tracks)
        assertEquals(3, stats.trackCount)
        assertEquals(150_000L, stats.avgDurationMs)
        assertEquals(3, stats.uniqueArtists)
        assertEquals(0, stats.duplicates)

        assertEquals(
            "https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M",
            spotifyShareUrl("spotify:playlist:37i9dQZF1DXcBWIGoYBM5M"),
        )
        assertEquals(
            "https://open.spotify.com/collection/tracks",
            spotifyShareUrl(LIKED_SONGS_URI),
        )
    }

    @Test
    fun offlineWorkerCanonicalizesLikedSongsUri() {
        assertEquals(COLLECTION_TRACKS_URI, OfflineDownloadWorker.canonicalOfflineUri(LIKED_SONGS_URI))
        assertEquals(COLLECTION_TRACKS_URI, OfflineDownloadWorker.canonicalOfflineUri("liked"))
        assertEquals(
            OfflineDownloadWorker.uniqueWorkName(LIKED_SONGS_URI),
            OfflineDownloadWorker.uniqueWorkName(COLLECTION_TRACKS_URI),
        )
    }

    @Test
    fun pitchKeyMathHandlesCamelotMinorAndBounds() {
        assertEquals("C", PitchKeyMath.keyLabel(0f, minor = false))
        assertEquals("8B", PitchKeyMath.camelotCode(0f, minor = false))
        assertEquals("A", PitchKeyMath.keyLabel(-3f, minor = false))
        assertEquals("Am", PitchKeyMath.keyLabel(-3f, minor = true))
        assertEquals("8A", PitchKeyMath.camelotCode(-3f, minor = true))
        assertEquals("+2 st", PitchKeyMath.formatOffset(2f))
        assertEquals(-12f, PitchKeyMath.step(-12f, -1), 0.001f)
        assertEquals(12f, PitchKeyMath.step(12f, 1), 0.001f)
    }

    @Test
    fun jamLinkParserEnforcesSpotifyHttpsAndParsesJson() {
        assertNotNull(JamLinkParser.extract("https://open.spotify.com/socialsession/abc_123"))
        assertNotNull(JamLinkParser.extract("https://open.spotify.com/intl-de/jam/tok-99"))
        assertNotNull(JamLinkParser.extract("spotify.link/abc123"))
        assertNotNull(JamLinkParser.extract("spotify:socialsession:token42"))

        assertNull(JamLinkParser.extract("https://evil.example/socialsession/abc_123"))
        assertNull(JamLinkParser.extract("https://user:pass@open.spotify.com/socialsession/abc_123"))
        assertNull(JamLinkParser.extract("https://open.spotify.com/socialsession/.."))
        assertFalse(JamLinkParser.isJamLink("daft punk instant crush"))

        val parsed = JamStateResult.parse(
            """{"ok":true,"active":true,"session":{"session_id":"s1","join_token":"t1","share_url":"https://spotify.link/x","host_name":"Ali","is_host":true,"queue_only_mode":false,"member_count":2,"members":[{"id":"m1","display_name":"Ali","is_host":true,"is_me":true}]}}""",
        )
        assertTrue(parsed.ok)
        assertTrue(parsed.active)
        assertEquals("s1", parsed.session?.sessionId)
        assertEquals(1, parsed.session?.members?.size)
    }

    @Test
    fun localMusicLibraryDedupsAndGroupsAlbumsArtists() {
        val t1 = TrackItem(uri = "spotify:local:a:alb:t1:100", title = "T1", artists = "Artist A", album = "Alb 1", durationMs = 100_000L)
        val t1Dup = t1.copy(uri = "SPOTIFY:LOCAL:A:ALB:T1:100")
        val t2 = TrackItem(uri = "spotify:local:a:alb:t2:200", title = "T2", artists = "Artist A", album = "Alb 1", durationMs = 200_000L)
        val t3 = TrackItem(uri = "spotify:local:b:alb2:t3:150", title = "T3", artists = "Artist B", album = "Alb 2", durationMs = 150_000L)

        val lib = buildLocalMusicLibrary(listOf(t1, t1Dup, t2, t3))
        assertEquals(3, lib.songs.size)
        assertEquals(2, lib.albums.size)
        assertEquals(2, lib.artists.size)
    }

    @Test
    fun weeklyListeningRecapComputesDeltasAndInsights() {
        val now = 1_767_000_000_000L // Deterministic anchor (Mon 2025-12-29)
        val day = 86_400_000L
        val events = listOf(
            PlayHistoryEvent("spotify:track:1", "Track One", "Artist A", "Alb", null, 180_000L, now - 1_000L),
            PlayHistoryEvent("spotify:track:1", "Track One", "Artist A", "Alb", null, 180_000L, now - 2_000L),
            PlayHistoryEvent("spotify:track:2", "Track Two", "Artist B", "Alb2", null, 120_000L, now - day),
            PlayHistoryEvent("spotify:track:2", "Track Two", "Artist B", "Alb2", null, 120_000L, now - 7L * day - 1_000L),
        )
        val recap = computeWeeklyRecap(events, weekOffset = 0, nowMs = now)
        assertTrue(recap.totalPlays >= 1)
        assertTrue(recap.uniqueArtists >= 1)
        assertTrue(recap.hasOlderWeek)
        assertNotNull(recap.topTracks.firstOrNull())
        assertTrue(recap.insights.isNotEmpty())
        assertTrue(recap.topTracks.any { it.deltaKind in StatsRankDelta.entries })
    }

    @Test
    fun priorPhasesZeroRegressionSmoke() {
        assertNotNull(UpdatePolicy.validateAllowedHttpsUrl("https://github.com/ABDO-TECK/Mystify-Android/releases/download/v0.9.1-beta.1/app.apk"))
        assertNull(UpdatePolicy.validateAllowedHttpsUrl("http://evil.com/app.apk"))
        assertFalse(UpdatePolicy.isSafeAssetFileName("../evil.apk"))
        val css = parseCssTheme("--accent: #43E89C;")
        assertNotNull(css)
        assertEquals(WindowWidthClass.COMPACT, classifyWindowWidth(390f))
        assertEquals(WindowWidthClass.MEDIUM, classifyWindowWidth(700f))
        assertEquals(WindowWidthClass.EXPANDED, classifyWindowWidth(1000f))
    }
}
