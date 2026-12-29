package com.mystify.android

import com.mystify.android.core.CanvasData
import com.mystify.android.core.LyricLineItem
import com.mystify.android.core.LyricRuby
import com.mystify.android.core.LyricSyllable
import com.mystify.android.core.LyricsData
import com.mystify.android.core.RubySegment
import com.mystify.android.core.computeSyllableProgress
import com.mystify.android.core.findActiveLyricLineIndex
import com.mystify.android.core.formatTimingOffset
import com.mystify.android.core.splitRubySegments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsCanvasModelsTest {
    @Test
    fun lyricsParserHandlesWordSyncReadingsBackgroundAndRtl() {
        val raw = """
            {
              "ok": true,
              "cached": true,
              "track_uri": "spotify:track:1",
              "sync_type": "SYLLABLE_SYNCED",
              "is_synced": true,
              "has_word_sync": true,
              "provider_display_name": "Musixmatch",
              "language": "ja",
              "is_rtl": true,
              "has_furigana": true,
              "has_romanization": true,
              "lines": [
                {
                  "start_ms": 1000,
                  "end_ms": 3000,
                  "words": "春が来た",
                  "syllables": [
                    {"start_u16": 0, "start_ms": 1000, "end_ms": 1500},
                    {"start_u16": 2, "start_ms": 1600, "end_ms": 2400}
                  ],
                  "background_words": "(la la)",
                  "translation": "Spring has come",
                  "is_background": false,
                  "ruby": [{"start_u16": 0, "end_u16": 1, "text": "はる"}],
                  "roman": "haru ga kita"
                }
              ]
            }
        """.trimIndent()
        val parsed = LyricsData.parse(raw)
        assertTrue(parsed.ok)
        assertTrue(parsed.cached)
        assertTrue(parsed.isSynced)
        assertTrue(parsed.hasWordSync)
        assertTrue(parsed.isRtl)
        assertTrue(parsed.hasFurigana)
        assertTrue(parsed.hasRomanization)
        assertEquals("Musixmatch", parsed.providerDisplayName)
        assertEquals(1, parsed.lines.size)
        assertEquals("はる", parsed.lines[0].ruby[0].text)
        assertEquals("(la la)", parsed.lines[0].backgroundWords)
        assertEquals("Spring has come", parsed.lines[0].translation)
        assertEquals(2, parsed.lines[0].syllables.size)
    }

    @Test
    fun lyricsParserHandlesCacheMiss() {
        val miss = LyricsData.parse("""{"ok":false,"cache_miss":true}""")
        assertFalse(miss.ok)
        assertTrue(miss.cacheMiss)
        assertNull(miss.error)
    }

    @Test
    fun canvasParserCoversVideoImageAndMissing() {
        val video = CanvasData.parse(
            """{"ok":true,"has_canvas":true,"track_uri":"spotify:track:1","kind":"VIDEO_LOOPING","is_video":true,"url":"https://cdn/a.mp4","local_path":"/data/a.mp4"}""",
        )
        assertTrue(video.ok)
        assertTrue(video.hasCanvas)
        assertTrue(video.isVideo)
        assertEquals("/data/a.mp4", video.localPath)

        val empty = CanvasData.parse("""{"ok":true,"has_canvas":false,"track_uri":"spotify:track:2"}""")
        assertTrue(empty.ok)
        assertFalse(empty.hasCanvas)
        assertNull(empty.url)
    }

    @Test
    fun findActiveLyricLineIndexHandlesBoundaries() {
        val lines = listOf(
            LyricLineItem(startMs = 1000L, words = "One"),
            LyricLineItem(startMs = 3000L, words = "Two"),
            LyricLineItem(startMs = 5500L, words = "Three"),
        )
        assertEquals(-1, findActiveLyricLineIndex(emptyList(), 2000L))
        assertEquals(-1, findActiveLyricLineIndex(lines, 500L))
        assertEquals(0, findActiveLyricLineIndex(lines, 1000L))
        assertEquals(0, findActiveLyricLineIndex(lines, 2999L))
        assertEquals(1, findActiveLyricLineIndex(lines, 3000L))
        assertEquals(2, findActiveLyricLineIndex(lines, 9999L))
    }

    @Test
    fun computeSyllableProgressInterpolatesCleanly() {
        val line = LyricLineItem(
            startMs = 1000L,
            endMs = 3000L,
            words = "Hello world",
            syllables = listOf(
                LyricSyllable(startU16 = 0, startMs = 1000L, endMs = 2000L),
                LyricSyllable(startU16 = 6, startMs = 2000L, endMs = null),
            ),
        )
        assertEquals(0f, computeSyllableProgress(line, 0, 900L), 0.001f)
        assertEquals(0.5f, computeSyllableProgress(line, 0, 1500L), 0.001f)
        assertEquals(1f, computeSyllableProgress(line, 0, 2100L), 0.001f)
        // Open-ended second syllable falls back to line.endMs (3000ms).
        assertEquals(0.5f, computeSyllableProgress(line, 1, 2500L), 0.001f)
        assertEquals(0f, computeSyllableProgress(line, 99, 2500L), 0.001f)
    }

    @Test
    fun splitRubySegmentsAndOffsetFormatterAreSafe() {
        val segments = splitRubySegments(
            "春が来た",
            listOf(
                LyricRuby(0, 1, "はる"),
                LyricRuby(0, 2, "bad-overlap"),
                LyricRuby(2, 3, "き"),
                LyricRuby(10, 20, "out-of-bounds"),
            ),
        )
        assertEquals(
            listOf(
                RubySegment("春", "はる"),
                RubySegment("が"),
                RubySegment("来", "き"),
                RubySegment("た"),
            ),
            segments,
        )

        assertEquals("0.0s", formatTimingOffset(0L))
        assertEquals("+0.3s", formatTimingOffset(300L))
        assertEquals("-1.2s", formatTimingOffset(-1200L))
    }
}
