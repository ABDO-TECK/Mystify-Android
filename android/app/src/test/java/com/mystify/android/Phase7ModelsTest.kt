package com.mystify.android

import com.mystify.android.core.AiDjResult
import com.mystify.android.core.FriendsResult
import com.mystify.android.core.LocalFilesResult
import com.mystify.android.core.OfflineDownloadsList
import com.mystify.android.core.PlayHistoryEvent
import com.mystify.android.core.QuickDiscoverResult
import com.mystify.android.core.SaveOfflineResult
import com.mystify.android.core.WhatsNewResult
import com.mystify.android.core.computeListeningStats
import com.mystify.android.core.formatBytesReadable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase7ModelsTest {
    @Test
    fun offlineAndSocialParsersDecodeAllPayloads() {
        val dl = OfflineDownloadsList.parse(
            """{"ok":true,"pinned_bytes":1048576,"playlists":[{"uri":"spotify:playlist:1","title":"Chill","owner":"You","total_tracks":10,"pinned_tracks":10,"total_ms":1800000}]}""",
        )
        assertTrue(dl.ok)
        assertEquals(1, dl.playlists.size)
        assertTrue(dl.playlists[0].isComplete)
        assertEquals("1.0 MB", formatBytesReadable(dl.pinnedBytes))

        val saved = SaveOfflineResult.parse("""{"ok":true,"uri":"spotify:playlist:1","title":"Chill","download_uris":["spotify:track:a","spotify:track:b"]}""")
        assertTrue(saved.ok)
        assertEquals(2, saved.downloadUris.size)

        val friends = FriendsResult.parse(
            """{"ok":true,"items":[{"timestamp_ms":1700000000000,"playing":true,"age_label":"now","user_uri":"u1","user_name":"Ali","user_avatar_url":"","track_uri":"t1","track_name":"Echoes","artist_name":"Nova","artist_uri":"","album_name":"","album_uri":"","track_art_url":"","context_uri":"","context_name":"Favorites","context_kind":"playlist"}]}""",
        )
        assertTrue(friends.ok)
        assertTrue(friends.items[0].playing)
        assertEquals("Ali", friends.items[0].userName)

        val news = WhatsNewResult.parse("""{"ok":true,"cards":[{"uri":"spotify:album:1","kind":"album","title":"Dawn","subtitle":"Nova · Single","round":false}]}""")
        assertTrue(news.ok)
        assertEquals("Dawn", news.cards[0].title)

        val dj = AiDjResult.parse("""{"ok":true,"tracks":[],"missed_voice":false,"has_next":true,"message":"DJ ready"}""")
        assertTrue(dj.ok)
        assertTrue(dj.hasNext)

        val discover = QuickDiscoverResult.parse("""{"ok":true,"title":"Radio","tracks":[{"uri":"spotify:track:x","title":"Sky","artists":"Air"}]}""")
        assertTrue(discover.ok)
        assertEquals(1, discover.tracks.size)

        val local = LocalFilesResult.parse("""{"ok":true,"count":0,"tracks":[]}""")
        assertTrue(local.ok)
        assertEquals(0, local.count)
    }

    @Test
    fun listeningStatsComputesRankingsAndTotals() {
        val empty = computeListeningStats(emptyList())
        assertEquals(0, empty.totalPlays)
        assertTrue(empty.topTracks.isEmpty())

        val events = listOf(
            PlayHistoryEvent("t1", "Song A", "Artist 1", durationMs = 180_000L, playedAtMs = 100L),
            PlayHistoryEvent("t1", "Song A", "Artist 1", durationMs = 180_000L, playedAtMs = 300L),
            PlayHistoryEvent("t2", "Song B", "Artist 2", durationMs = 240_000L, playedAtMs = 200L),
        )
        val stats = computeListeningStats(events)
        assertEquals(3, stats.totalPlays)
        assertEquals(10L, stats.totalMinutes)
        assertEquals(2, stats.uniqueTracks)
        assertEquals(2, stats.uniqueArtists)
        assertEquals("Song A", stats.topTracks[0].name)
        assertEquals(2, stats.topTracks[0].playCount)
        assertEquals("Artist 1", stats.topArtists[0].name)
        assertEquals(300L, stats.recentEvents[0].playedAtMs)
        assertFalse(stats.recentEvents.isEmpty())
    }

    @Test
    fun formatBytesReadableCoversAllUnits() {
        assertEquals("512 B", formatBytesReadable(512L))
        assertEquals("2 KB", formatBytesReadable(2048L))
        assertEquals("5.0 MB", formatBytesReadable(5L * 1024L * 1024L))
        assertEquals("2.0 GB", formatBytesReadable(2L * 1024L * 1024L * 1024L))
    }
}
