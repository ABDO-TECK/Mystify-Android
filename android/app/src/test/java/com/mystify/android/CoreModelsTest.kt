package com.mystify.android

import com.mystify.android.core.AudioQualityOption
import com.mystify.android.core.DeviceCodeResult
import com.mystify.android.core.InitResult
import com.mystify.android.core.LikedTracksResult
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.core.PollResult
import com.mystify.android.core.PollStatus
import com.mystify.android.core.ProxyConfig
import com.mystify.android.core.ProxyMode
import com.mystify.android.core.RestoreResult
import com.mystify.android.core.SimpleResult
import com.mystify.android.core.formatDurationMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreModelsTest {

    @Test
    fun parsesInitResult() {
        val ok = InitResult.parse("""{"ok":true,"has_saved_session":true}""")
        assertTrue(ok.ok)
        assertTrue(ok.hasSavedSession)

        val err = InitResult.parse("""{"ok":false,"error":"bad key"}""")
        assertFalse(err.ok)
        assertEquals("bad key", err.error)
    }

    @Test
    fun parsesRestoreResultWithProfile() {
        val json = """
            {
              "ok": true,
              "has_saved_session": true,
              "product": "premium",
              "country": "EG",
              "profile": {
                "uri": "spotify:user:abdo",
                "username": "abdo",
                "display_name": "ABDO",
                "avatar_url": "https://i.scdn.co/image/123"
              }
            }
        """.trimIndent()
        val res = RestoreResult.parse(json)
        assertTrue(res.ok)
        assertNotNull(res.profile)
        assertEquals("ABDO", res.profile?.displayName)
        assertEquals("premium", res.profile?.product)
        assertEquals("EG", res.profile?.country)
    }

    @Test
    fun parsesDeviceCodeAndPollStates() {
        val code = DeviceCodeResult.parse(
            """{"ok":true,"device_code":"dev1","user_code":"ABCD-EFGH","verification_uri":"https://spotify.com/pair","verification_uri_complete":"https://spotify.com/pair?code=ABCD-EFGH","expires_in":300,"interval":5}"""
        )
        assertTrue(code.ok)
        assertEquals("ABCD-EFGH", code.userCode)
        assertEquals("https://spotify.com/pair?code=ABCD-EFGH", code.openUrl)

        assertEquals(PollStatus.PENDING, PollResult.parse("""{"status":"pending"}""").status)
        assertEquals(PollStatus.SLOW_DOWN, PollResult.parse("""{"status":"slow_down"}""").status)
        assertEquals(PollStatus.EXPIRED, PollResult.parse("""{"status":"expired"}""").status)
        assertEquals(PollStatus.DENIED, PollResult.parse("""{"status":"denied"}""").status)

        val approved = PollResult.parse(
            """{"status":"approved","product":"free","country":"US","profile":{"uri":"spotify:user:u1","username":"u1","display_name":"User One","avatar_url":null}}"""
        )
        assertEquals(PollStatus.APPROVED, approved.status)
        assertEquals("User One", approved.profile?.displayName)
        assertEquals(null, approved.profile?.avatarUrl)
    }

    @Test
    fun proxyConfigRoundTripsAndValidates() {
        val manual = ProxyConfig(ProxyMode.SOCKS5, "127.0.0.1", 1080, "user", "pass")
        assertTrue(manual.isReady)
        val parsed = ProxyConfig.parse(manual.toJson())
        assertEquals(manual, parsed)

        val incomplete = ProxyConfig(ProxyMode.HTTP, "", 0)
        assertFalse(incomplete.isReady)
    }

    @Test
    fun parsesSimpleResultWithDetail() {
        val ok = SimpleResult.parse("""{"ok":true,"protocol":"PlayPlay v5"}""", detailKey = "protocol")
        assertTrue(ok.ok)
        assertEquals("PlayPlay v5", ok.detail)
    }

    @Test
    fun parsesPlayerSnapshotAndUpcomingQueue() {
        val json = """
            {
              "has_track": true,
              "context_uri": "spotify:collection:tracks",
              "context_label": "Liked Songs",
              "playing": true,
              "paused": false,
              "audio_loading": false,
              "position_ms": 60000,
              "duration_ms": 180000,
              "volume": 0.75,
              "shuffle": true,
              "repeat": "context",
              "format_label": "Ogg 320 kbps",
              "sample_rate": 44100,
              "audio_backend": "AAudio",
              "error": null,
              "can_undo": false,
              "playback_generation": 4,
              "now_playing": {
                "uri": "spotify:track:1",
                "title": "Midnight Song",
                "artists": "Artist A",
                "album": "Night Album",
                "album_uri": "spotify:album:1",
                "duration_ms": 180000,
                "art_url": "https://i.scdn.co/image/abc",
                "playable": true
              },
              "upcoming": [
                {
                  "index": 0,
                  "source": "queue",
                  "track": {
                    "uri": "spotify:track:2",
                    "title": "Next Song",
                    "artists": "Artist B",
                    "album": "Album B",
                    "album_uri": "spotify:album:2",
                    "duration_ms": 200000,
                    "art_url": null,
                    "playable": true
                  }
                }
              ]
            }
        """.trimIndent()
        val snap = PlayerSnapshot.parse(json)
        assertTrue(snap.hasTrack)
        assertTrue(snap.playing)
        assertEquals("AAudio", snap.audioBackend)
        assertEquals("Midnight Song", snap.nowPlaying?.title)
        assertEquals(1f / 3f, snap.progressFraction, 0.01f)
        assertEquals(1, snap.upcoming.size)
        assertEquals("Next Song", snap.upcoming[0].track.title)
        assertEquals("1:00", formatDurationMs(60_000L))
    }

    @Test
    fun parsesLikedTracksAndAudioQuality() {
        val liked = LikedTracksResult.parse(
            """{"ok":true,"total":2,"tracks":[{"uri":"spotify:track:1","title":"One","artists":"A","duration_ms":120000,"playable":true}]}"""
        )
        assertTrue(liked.ok)
        assertEquals(2, liked.total)
        assertEquals(1, liked.tracks.size)
        assertEquals(AudioQualityOption.LOSSLESS, AudioQualityOption.fromIndex(5))
        assertEquals(AudioQualityOption.AUTO, AudioQualityOption.fromIndex(99))
    }
}
