package com.mystify.android

import com.mystify.android.core.CatalogCard
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.core.SearchPageData
import com.mystify.android.core.TrackItem
import com.mystify.android.playback.NotificationDismissPolicy
import com.mystify.android.ui.screens.HomeSectionLayout
import com.mystify.android.ui.screens.SearchFilter
import com.mystify.android.ui.screens.SearchSectionKind
import com.mystify.android.ui.screens.classifyHomeSectionLayout
import com.mystify.android.ui.screens.visibleSearchSections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase9_9UxSyncNotifSkeletonTest {

    private fun sampleTrack(uri: String = "spotify:track:3zOYmiNOuyDL0ClxJcEJ0T") = TrackItem(
        uri = uri,
        title = "Midnight",
        artists = "Luna",
        album = "Skies",
        durationMs = 210_000L,
    )

    private fun sampleCard(uri: String, kind: String = "album") = CatalogCard(
        uri = uri,
        kind = kind,
        title = "Card $uri",
        subtitle = "Subtitle",
        artUrl = null,
        round = kind == "artist",
    )

    @Test
    fun notification_dismiss_policy_never_stops_and_preserves_position_under_stress() {
        assertEquals("pause", NotificationDismissPolicy.nativeCommandForDismiss(isCurrentlyPlaying = true))
        assertNull(NotificationDismissPolicy.nativeCommandForDismiss(isCurrentlyPlaying = false))

        repeat(10_000) { i ->
            val pos = (i * 17L) % 210_000L
            val playing = (i % 2 == 0)
            val before = PlayerSnapshot(
                hasTrack = true,
                nowPlaying = sampleTrack(),
                contextUri = "spotify:playlist:test",
                contextLabel = "Mix",
                playing = playing,
                paused = !playing,
                audioLoading = playing && i % 5 == 0,
                positionMs = pos,
                durationMs = 210_000L,
            )
            val cmd = NotificationDismissPolicy.nativeCommandForDismiss(before.playing)
            assertNotEquals("stop", cmd)
            val after = NotificationDismissPolicy.preservedSnapshotAfterDismiss(before)
            assertEquals(pos, after.positionMs)
            assertEquals(before.nowPlaying, after.nowPlaying)
            assertEquals(before.contextUri, after.contextUri)
            assertEquals(before.durationMs, after.durationMs)
            assertFalse(after.playing)
            assertTrue(after.paused)
            assertFalse(after.audioLoading)
        }
    }

    @Test
    fun player_snapshot_parses_remote_connect_fields_with_backward_compatible_defaults() {
        val remoteJson = """
            {
              "has_track": true,
              "now_playing": { "uri": "spotify:track:1", "title": "Remote", "artists": "Artist", "duration_ms": 180000 },
              "playing": true,
              "paused": false,
              "position_ms": 42000,
              "duration_ms": 180000,
              "remote_active": true,
              "remote_device_id": "desktop-abc",
              "remote_device_name": "Mystify Desktop"
            }
        """.trimIndent()
        val parsed = PlayerSnapshot.parse(remoteJson)
        assertTrue(parsed.hasTrack)
        assertTrue(parsed.remoteActive)
        assertEquals("desktop-abc", parsed.remoteDeviceId)
        assertEquals("Mystify Desktop", parsed.remoteDeviceName)
        assertEquals(42_000L, parsed.positionMs)

        val legacyJson = """
            {
              "has_track": true,
              "now_playing": { "uri": "spotify:track:2", "title": "Local", "artists": "Artist", "duration_ms": 180000 },
              "playing": false,
              "paused": true,
              "position_ms": 15000,
              "duration_ms": 180000
            }
        """.trimIndent()
        val legacy = PlayerSnapshot.parse(legacyJson)
        assertFalse(legacy.remoteActive)
        assertEquals("", legacy.remoteDeviceId)
        assertEquals("", legacy.remoteDeviceName)
        assertEquals(15_000L, legacy.positionMs)
    }

    @Test
    fun home_section_layout_prevents_single_card_horizontal_shelves() {
        assertEquals(HomeSectionLayout.EMPTY, classifyHomeSectionLayout(0, 0))
        assertEquals(HomeSectionLayout.EMPTY, classifyHomeSectionLayout(3, 0))
        assertEquals(HomeSectionLayout.QUICK_ACCESS_GRID, classifyHomeSectionLayout(0, 6))
        assertEquals(HomeSectionLayout.FEATURED_BANNER, classifyHomeSectionLayout(0, 1))
        assertEquals(HomeSectionLayout.FEATURED_BANNER, classifyHomeSectionLayout(2, 1))
        assertEquals(HomeSectionLayout.TWO_COLUMN_PAIR, classifyHomeSectionLayout(1, 2))
        assertEquals(HomeSectionLayout.TWO_COLUMN_PAIR, classifyHomeSectionLayout(0, 2))
        assertEquals(HomeSectionLayout.HORIZONTAL_SHELF, classifyHomeSectionLayout(1, 3))
        assertEquals(HomeSectionLayout.HORIZONTAL_SHELF, classifyHomeSectionLayout(2, 8))
    }

    @Test
    fun search_sections_order_is_deterministic_across_filters() {
        val data = SearchPageData(
            ok = true,
            topTrack = sampleTrack(),
            topCard = null,
            tracks = listOf(sampleTrack()),
            artists = listOf(sampleCard("spotify:artist:1", "artist")),
            albums = listOf(sampleCard("spotify:album:1", "album")),
            playlists = listOf(sampleCard("spotify:playlist:1", "playlist")),
            podcasts = listOf(sampleCard("spotify:show:1", "show")),
        )
        assertEquals(
            listOf(
                SearchSectionKind.TOP_RESULT,
                SearchSectionKind.SONGS,
                SearchSectionKind.ARTISTS,
                SearchSectionKind.ALBUMS,
                SearchSectionKind.PLAYLISTS,
                SearchSectionKind.SHOWS,
            ),
            visibleSearchSections(data, SearchFilter.ALL),
        )
        assertEquals(listOf(SearchSectionKind.SONGS), visibleSearchSections(data, SearchFilter.SONGS))
        assertEquals(listOf(SearchSectionKind.ARTISTS), visibleSearchSections(data, SearchFilter.ARTISTS))
        assertEquals(listOf(SearchSectionKind.ALBUMS), visibleSearchSections(data, SearchFilter.ALBUMS))
        assertEquals(listOf(SearchSectionKind.PLAYLISTS), visibleSearchSections(data, SearchFilter.PLAYLISTS))
        assertEquals(listOf(SearchSectionKind.SHOWS), visibleSearchSections(data, SearchFilter.SHOWS))
    }

    @Test
    fun source_guards_for_notification_dismiss_keyboard_actions_and_skeletons() {
        val base = sequenceOf(
            File("src/main/java/com/mystify/android"),
            File("app/src/main/java/com/mystify/android"),
            File("android/app/src/main/java/com/mystify/android"),
        ).firstOrNull { it.isDirectory }
            ?: error("Could not locate Android source root")

        val svc = File(base, "playback/MystifyPlaybackService.kt").readText()
        assertTrue(svc.contains("actionBroadcastIntent(4, ACTION_DISMISS)"))
        assertTrue(svc.contains("fun dismissNotificationPreservingPosition()"))
        assertFalse(svc.contains("MystifyNative.playerCommand(\"stop\")"))

        val cold = File(base, "playback/MystifyColdStartHelper.kt").readText()
        assertFalse(cold.contains("MystifyNative.playerCommand(\"stop\")"))

        val controls = File(base, "ui/components/LiquidGlassControls.kt").readText()
        assertTrue(controls.contains("keyboardActions: KeyboardActions = KeyboardActions.Default"))

        val search = File(base, "ui/screens/SearchScreen.kt").readText()
        assertTrue(search.contains("ImeAction.Search"))
        assertTrue(search.contains("SearchGlassSkeleton()"))
        assertFalse(search.contains("CircularProgressIndicator"))

        val library = File(base, "ui/screens/LibraryScreen.kt").readText()
        assertTrue(library.contains("LibraryGlassSkeleton(gridMode = gridMode)"))

        val details = File(base, "ui/screens/DetailScreens.kt").readText()
        assertTrue(details.contains("DetailPageGlassSkeleton()"))

        val lyrics = File(base, "ui/components/LyricsPanel.kt").readText()
        assertTrue(lyrics.contains("LyricsGlassSkeleton()"))
        assertFalse(lyrics.contains("CircularProgressIndicator"))

        val sheets = File(base, "ui/components/ActionSheets.kt").readText()
        assertTrue(sheets.contains("CompactRowsGlassSkeleton("))
        assertFalse(sheets.contains("CircularProgressIndicator"))
    }
}
