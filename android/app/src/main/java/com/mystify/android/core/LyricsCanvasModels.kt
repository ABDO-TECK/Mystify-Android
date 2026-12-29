package com.mystify.android.core

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private fun JSONObject.optNullableStr(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

private fun JSONObject.optNullableLongVal(key: String): Long? =
    if (!has(key) || isNull(key)) null else optLong(key)

data class LyricSyllable(
    val startU16: Int,
    val startMs: Long,
    val endMs: Long? = null,
)

data class LyricRuby(
    val startU16: Int,
    val endU16: Int,
    val text: String,
)

data class RubySegment(
    val text: String,
    val furigana: String? = null,
)

data class LyricLineItem(
    val startMs: Long,
    val endMs: Long? = null,
    val words: String,
    val syllables: List<LyricSyllable> = emptyList(),
    val translation: String? = null,
    val backgroundWords: String? = null,
    val backgroundSyllables: List<LyricSyllable> = emptyList(),
    val isBackground: Boolean = false,
    val ruby: List<LyricRuby> = emptyList(),
    val roman: String = "",
)

data class LyricsData(
    val ok: Boolean,
    val cached: Boolean = false,
    val cacheMiss: Boolean = false,
    val trackUri: String = "",
    val syncType: String = "UNSYNCED",
    val isSynced: Boolean = false,
    val hasWordSync: Boolean = false,
    val providerDisplayName: String? = null,
    val language: String? = null,
    val isRtl: Boolean = false,
    val hasFurigana: Boolean = false,
    val hasRomanization: Boolean = false,
    val lines: List<LyricLineItem> = emptyList(),
    val error: String? = null,
) {
    companion object {
        private fun parseSyllables(arr: JSONArray?): List<LyricSyllable> = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val s = arr.optJSONObject(i) ?: continue
                    add(
                        LyricSyllable(
                            startU16 = s.optInt("start_u16", 0),
                            startMs = s.optLong("start_ms", 0L),
                            endMs = s.optNullableLongVal("end_ms"),
                        )
                    )
                }
            }
        }

        private fun parseRuby(arr: JSONArray?): List<LyricRuby> = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val r = arr.optJSONObject(i) ?: continue
                    val start = r.optInt("start_u16", 0)
                    val end = r.optInt("end_u16", start)
                    val text = r.optString("text", "")
                    if (end > start && text.isNotEmpty()) {
                        add(LyricRuby(startU16 = start, endU16 = end, text = text))
                    }
                }
            }
        }

        fun parse(raw: String): LyricsData = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching LyricsData(
                    ok = false,
                    cacheMiss = obj.optBoolean("cache_miss", false),
                    error = obj.optNullableStr("error"),
                )
            }
            val linesArr = obj.optJSONArray("lines")
            val lines = buildList {
                if (linesArr != null) {
                    for (i in 0 until linesArr.length()) {
                        val l = linesArr.optJSONObject(i) ?: continue
                        add(
                            LyricLineItem(
                                startMs = l.optLong("start_ms", 0L),
                                endMs = l.optNullableLongVal("end_ms"),
                                words = l.optString("words", ""),
                                syllables = parseSyllables(l.optJSONArray("syllables")),
                                translation = l.optNullableStr("translation"),
                                backgroundWords = l.optNullableStr("background_words"),
                                backgroundSyllables = parseSyllables(l.optJSONArray("background_syllables")),
                                isBackground = l.optBoolean("is_background", false),
                                ruby = parseRuby(l.optJSONArray("ruby")),
                                roman = l.optString("roman", ""),
                            )
                        )
                    }
                }
            }
            LyricsData(
                ok = true,
                cached = obj.optBoolean("cached", false),
                trackUri = obj.optString("track_uri", ""),
                syncType = obj.optString("sync_type", "UNSYNCED"),
                isSynced = obj.optBoolean("is_synced", false),
                hasWordSync = obj.optBoolean("has_word_sync", false),
                providerDisplayName = obj.optNullableStr("provider_display_name")
                    ?: obj.optNullableStr("provider"),
                language = obj.optNullableStr("language"),
                isRtl = obj.optBoolean("is_rtl", false),
                hasFurigana = obj.optBoolean("has_furigana", false),
                hasRomanization = obj.optBoolean("has_romanization", false),
                lines = lines,
            )
        }.getOrElse { LyricsData(ok = false, error = it.message ?: "Invalid lyrics response") }
    }
}

data class CanvasData(
    val ok: Boolean,
    val hasCanvas: Boolean = false,
    val trackUri: String = "",
    val uri: String = "",
    val kind: String = "",
    val isVideo: Boolean = false,
    val url: String? = null,
    val localPath: String? = null,
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): CanvasData = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching CanvasData(ok = false, error = obj.optNullableStr("error"))
            }
            CanvasData(
                ok = true,
                hasCanvas = obj.optBoolean("has_canvas", false),
                trackUri = obj.optString("track_uri", ""),
                uri = obj.optString("uri", ""),
                kind = obj.optString("kind", ""),
                isVideo = obj.optBoolean("is_video", false),
                url = obj.optNullableStr("url"),
                localPath = obj.optNullableStr("local_path"),
            )
        }.getOrElse { CanvasData(ok = false, error = it.message ?: "Invalid canvas response") }
    }
}

/**
 * Returns the index of the active synced lyric line (`startMs <= effectivePosMs`), or `-1`
 * when playback is before the first line or the list is empty.
 */
fun findActiveLyricLineIndex(lines: List<LyricLineItem>, effectivePosMs: Long): Int {
    if (lines.isEmpty()) return -1
    var lo = 0
    var hi = lines.size - 1
    var answer = -1
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (lines[mid].startMs <= effectivePosMs) {
            answer = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    return answer
}

/**
 * Computes sweep progress (`0f..1f`) for a single syllable in a word-synced karaoke line.
 */
fun computeSyllableProgress(
    line: LyricLineItem,
    syllableIndex: Int,
    effectivePosMs: Long,
): Float {
    val syl = line.syllables.getOrNull(syllableIndex) ?: return 0f
    if (effectivePosMs < syl.startMs) return 0f
    val nextStart = line.syllables.getOrNull(syllableIndex + 1)?.startMs
    val endMs = syl.endMs ?: nextStart ?: line.endMs ?: (syl.startMs + 450L)
    if (endMs <= syl.startMs) return 1f
    if (effectivePosMs >= endMs) return 1f
    return ((effectivePosMs - syl.startMs).toFloat() / (endMs - syl.startMs).toFloat()).coerceIn(0f, 1f)
}

/**
 * Safely splits a lyric line into plain and furigana-annotated segments using UTF-16 ranges.
 * Out-of-bounds or overlapping ranges are ignored so rendering never throws.
 */
fun splitRubySegments(words: String, ruby: List<LyricRuby>): List<RubySegment> {
    if (words.isEmpty()) return emptyList()
    if (ruby.isEmpty()) return listOf(RubySegment(words))

    val sorted = ruby.sortedBy { it.startU16 }
    val out = mutableListOf<RubySegment>()
    var cursor = 0
    for (rb in sorted) {
        val start = rb.startU16.coerceIn(cursor, words.length)
        val end = rb.endU16.coerceIn(start, words.length)
        if (rb.startU16 < cursor || end <= start || rb.text.isEmpty()) continue
        if (start > cursor) {
            out.add(RubySegment(words.substring(cursor, start)))
        }
        out.add(RubySegment(words.substring(start, end), rb.text))
        cursor = end
    }
    if (cursor < words.length) {
        out.add(RubySegment(words.substring(cursor)))
    }
    return out
}

/**
 * Formats a lyrics timing offset in milliseconds into a signed seconds string (`+0.3s`, `-1.2s`, `0.0s`).
 */
fun formatTimingOffset(offsetMs: Long): String {
    val sec = offsetMs / 1000.0
    return when {
        offsetMs > 0L -> String.format(Locale.US, "+%.1fs", sec)
        offsetMs < 0L -> String.format(Locale.US, "%.1fs", sec)
        else -> "0.0s"
    }
}
