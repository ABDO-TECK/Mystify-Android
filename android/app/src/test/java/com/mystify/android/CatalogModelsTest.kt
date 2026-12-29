package com.mystify.android

import androidx.compose.ui.graphics.Color
import com.mystify.android.core.AlbumPageData
import com.mystify.android.core.ArtistPageData
import com.mystify.android.core.CreatePlaylistResult
import com.mystify.android.core.HomePageData
import com.mystify.android.core.LibraryPageData
import com.mystify.android.core.PlaylistPageData
import com.mystify.android.core.SavedMapResult
import com.mystify.android.core.SearchPageData
import com.mystify.android.core.ShowPageData
import com.mystify.android.core.formatCompactCount
import com.mystify.android.core.formatTotalDuration
import com.mystify.android.ui.theme.MystifyPalette
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.deriveReadableAccent
import com.mystify.android.ui.theme.perceivedLuma
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogModelsTest {
    @Test
    fun homePageParserHandlesCachedFlagAndEmptySections() {
        val raw = """
            {
              "ok": true,
              "cached": true,
              "greeting": "Good evening",
              "chips": [{"id": "music", "label": "Music"}],
              "sections": [
                {"uri": "sec:empty", "title": "Empty", "subtitle": "", "cards": []},
                {"uri": "sec:1", "title": "Made for you", "subtitle": "Daily", "cards": [
                  {"uri": "spotify:playlist:p1", "kind": "playlist", "title": "Mix 1", "subtitle": "Chill", "art_url": "https://img/1", "color": 1947988, "round": false}
                ]}
              ]
            }
        """.trimIndent()
        val parsed = HomePageData.parse(raw)
        assertTrue(parsed.ok)
        assertTrue(parsed.cached)
        assertEquals("Good evening", parsed.greeting)
        assertEquals(1, parsed.chips.size)
        assertEquals(1, parsed.sections.size)
        assertEquals("Mix 1", parsed.sections[0].cards[0].title)
        assertEquals(1947988, parsed.sections[0].cards[0].color)
    }

    @Test
    fun searchAndLibraryParsersDecodeAllFields() {
        val searchRaw = """
            {
              "ok": true,
              "query": "lofi",
              "top_track": {"uri": "spotify:track:t1", "title": "Rain", "artists": "Cloud", "artist_uri": "spotify:artist:a1", "duration_ms": 180000, "color": 8388863, "explicit": true},
              "tracks": [],
              "albums": [{"uri": "spotify:album:al1", "kind": "album", "title": "Night", "subtitle": "Cloud", "round": false}],
              "artists": [],
              "playlists": [],
              "profiles": [],
              "podcasts": [],
              "audiobooks": [],
              "episodes": [],
              "authors": []
            }
        """.trimIndent()
        val search = SearchPageData.parse(searchRaw)
        assertTrue(search.ok)
        assertFalse(search.isEmpty)
        assertNotNull(search.topTrack)
        assertTrue(search.topTrack!!.explicit)
        assertEquals("spotify:artist:a1", search.topTrack!!.artistUri)
        assertEquals(1, search.albums.size)

        val libRaw = """
            {
              "ok": true,
              "cached": false,
              "total_count": 2,
              "items": [
                {"uri": "spotify:collection:tracks", "kind": "liked_songs", "name": "Liked Songs", "pinned": true, "count": 42}
              ]
            }
        """.trimIndent()
        val lib = LibraryPageData.parse(libRaw)
        assertTrue(lib.ok)
        assertEquals(1, lib.items.size)
        assertTrue(lib.items[0].pinned)
        assertEquals(42L, lib.items[0].count)
    }

    @Test
    fun detailPageParsersDecodeAlbumPlaylistArtistAndShow() {
        val album = AlbumPageData.parse(
            """{"ok":true,"uri":"spotify:album:1","title":"Pulse","artist_names":"Nova","artist_uri":"spotify:artist:1","year":"2026","total_ms":4200000,"tracks":[]}""",
        )
        assertTrue(album.ok)
        assertEquals("1h 10m", formatTotalDuration(album.totalMs))

        val playlist = PlaylistPageData.parse(
            """{"ok":true,"uri":"spotify:playlist:1","title":"Road","owner":"You","is_owned":true,"tracks":[{"uri":"spotify:track:t1","title":"Go","artists":"Nova","uid":"u123"}]}""",
        )
        assertTrue(playlist.ok)
        assertTrue(playlist.isOwned)
        assertEquals("u123", playlist.tracks[0].uid)

        val artist = ArtistPageData.parse(
            """{"ok":true,"uri":"spotify:artist:1","name":"Nova","monthly_listeners":1250000,"verified":true,"top_tracks":[],"albums":[],"singles":[]}""",
        )
        assertTrue(artist.ok)
        assertTrue(artist.verified)
        assertEquals("1.3M", formatCompactCount(artist.monthlyListeners))

        val show = ShowPageData.parse(
            """{"ok":true,"uri":"spotify:show:1","name":"Tech Cast","publisher":"Studio","next_offset":30,"episodes":[{"uri":"spotify:episode:e1","name":"Ep 1","duration_ms":600000}],"tracks":[]}""",
        )
        assertTrue(show.ok)
        assertEquals(30L, show.nextOffset)
        assertEquals(1, show.episodes.size)
    }

    @Test
    fun savedMapAndCreatePlaylistParsersWork() {
        val saved = SavedMapResult.parse("""{"ok":true,"saved":{"spotify:track:1":true,"spotify:album:2":false}}""")
        assertTrue(saved.ok)
        assertEquals(true, saved.saved["spotify:track:1"])
        assertEquals(false, saved.saved["spotify:album:2"])

        val created = CreatePlaylistResult.parse("""{"ok":true,"uri":"spotify:playlist:new1","name":"Favorites"}""")
        assertTrue(created.ok)
        assertEquals("spotify:playlist:new1", created.uri)
    }

    @Test
    fun deriveReadableAccentMaintainsContrastOnDarkAndLightBackgrounds() {
        val darkAccent = deriveReadableAccent(0x050510, Color(0xFF090911))
        assertTrue("Expected bright readable accent on dark bg, got luma=${darkAccent.perceivedLuma()}", darkAccent.perceivedLuma() > 0.4f)

        val lightAccent = deriveReadableAccent(0xFAF9FF, Color(0xFFF5F5F7))
        assertTrue("Expected darker readable accent on light bg, got luma=${lightAccent.perceivedLuma()}", lightAccent.perceivedLuma() < 0.6f)

        val palette = MystifyPalette.resolve(MystifySkin.LIQUID_GLASS, null, dynamicAccentColor = 0x1ED760)
        assertTrue(palette.bgGlow.alpha > 0f)
        assertEquals(palette.accent, palette.playBg)
    }
}
