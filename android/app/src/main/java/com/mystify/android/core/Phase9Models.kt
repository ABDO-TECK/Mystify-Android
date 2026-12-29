package com.mystify.android.core

import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// 1. Native Spotify Jam Models & Safe Link Parser (upstream v0.9.9)

data class JamMember(
    val id: String,
    val username: String = "",
    val displayName: String,
    val avatarUrl: String? = null,
    val isHost: Boolean = false,
    val isMe: Boolean = false,
) {
    companion object {
        fun fromJson(obj: JSONObject): JamMember = JamMember(
            id = obj.optString("id", ""),
            username = obj.optString("username", ""),
            displayName = obj.optString("display_name", obj.optString("username", "Guest")),
            avatarUrl = obj.optString("avatar_url", "").takeIf { it.isNotBlank() && it != "null" },
            isHost = obj.optBoolean("is_host", false),
            isMe = obj.optBoolean("is_me", false),
        )
    }
}

data class JamSessionInfo(
    val sessionId: String,
    val joinToken: String = "",
    val shareUrl: String = "",
    val hostName: String = "",
    val isHost: Boolean = false,
    val queueOnlyMode: Boolean = false,
    val memberCount: Int = 0,
    val members: List<JamMember> = emptyList(),
) {
    companion object {
        fun fromJson(obj: JSONObject): JamSessionInfo {
            val arr = obj.optJSONArray("members")
            val members = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(JamMember.fromJson(it)) }
                    }
                }
            }
            return JamSessionInfo(
                sessionId = obj.optString("session_id", ""),
                joinToken = obj.optString("join_token", ""),
                shareUrl = obj.optString("share_url", ""),
                hostName = obj.optString("host_name", "Spotify host"),
                isHost = obj.optBoolean("is_host", false),
                queueOnlyMode = obj.optBoolean("queue_only_mode", false),
                memberCount = obj.optInt("member_count", members.size),
                members = members,
            )
        }
    }
}

data class JamStateResult(
    val ok: Boolean,
    val active: Boolean = false,
    val session: JamSessionInfo? = null,
    val fellBackToControl: Boolean = false,
    val token: String = "",
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): JamStateResult = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching JamStateResult(
                    ok = false,
                    error = obj.optString("error", "Jam request failed").takeIf { it.isNotBlank() },
                )
            }
            val sessionObj = obj.optJSONObject("session")
            val session = sessionObj?.let { JamSessionInfo.fromJson(it) }
            JamStateResult(
                ok = true,
                active = obj.optBoolean("active", session != null),
                session = session,
                fellBackToControl = obj.optBoolean("fell_back_to_control", false),
                token = obj.optString("token", ""),
            )
        }.getOrElse {
            JamStateResult(ok = false, error = it.message ?: "Invalid Jam payload")
        }
    }
}

/**
 * Pure Kotlin mirror of upstream `jam::parse_jam_link` for instant UI detection in Search & Paste fields.
 * Strictly accepts official Spotify HTTPS hosts and `spotify:` URIs only.
 */
object JamLinkParser {
    private val TOKEN_REGEX = Regex("^[A-Za-z0-9._~-]{4,256}$")
    private val INTL_REGEX = Regex("^intl-[a-z0-9-]+$", RegexOption.IGNORE_CASE)

    fun extract(raw: String): String? {
        val trimmed = raw.trim().trim('<', '>', '"', '\'')
        if (trimmed.isEmpty()) return null

        // Direct Spotify URIs
        for (prefix in listOf(
            "spotify:socialsession:",
            "spotify://socialsession/",
            "spotify:jam:",
            "spotify://jam/",
        )) {
            if (trimmed.startsWith(prefix, ignoreCase = true) && trimmed.length > prefix.length) {
                val token = trimmed.substring(prefix.length).substringBefore('?').substringBefore('#').substringBefore('/')
                if (isSafeToken(token)) return trimmed
            }
        }

        // Web / short links (allow bare host prefix without scheme)
        val candidate = when {
            trimmed.contains("://") -> trimmed
            trimmed.startsWith("open.spotify.com/", ignoreCase = true) ||
                trimmed.startsWith("spotify.link/", ignoreCase = true) ||
                trimmed.startsWith("spotify.app.link/", ignoreCase = true) -> "https://$trimmed"
            else -> return null
        }

        val schemeEnd = candidate.indexOf("://")
        if (schemeEnd <= 0) return null
        val scheme = candidate.substring(0, schemeEnd).lowercase(Locale.ROOT)
        if (scheme != "https" && scheme != "http") return null

        val afterScheme = candidate.substring(schemeEnd + 3)
        val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        if (authority.contains('@')) return null // Reject embedded credentials
        val host = authority.substringBefore(':').lowercase(Locale.ROOT)
        val path = afterScheme.substringAfter('/', "").substringBefore('?').substringBefore('#')
        val segments = path.split('/').filter { it.isNotEmpty() }

        return when (host) {
            "spotify.link", "spotify.app.link" -> if (segments.isNotEmpty()) candidate else null
            "open.spotify.com" -> {
                val rest = if (segments.firstOrNull()?.let { INTL_REGEX.matches(it) } == true) {
                    segments.drop(1)
                } else {
                    segments
                }
                if (rest.size == 2 &&
                    (rest[0].equals("socialsession", true) || rest[0].equals("jam", true)) &&
                    isSafeToken(rest[1])
                ) {
                    candidate
                } else {
                    null
                }
            }
            else -> null
        }
    }

    fun isJamLink(raw: String): Boolean = extract(raw) != null

    fun isSafeToken(token: String): Boolean =
        token != "." && token != ".." && TOKEN_REGEX.matches(token)
}

// ---------------------------------------------------------------------------
// 2. Pitch Key / Camelot Wheel Math (upstream v0.9.9 PitchKeyPopup)

object PitchKeyMath {
    val NOTE_NAMES: List<String> = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    val BLACK_KEY_INDICES: Set<Int> = setOf(1, 3, 6, 8, 10)
    val WHITE_KEY_INDICES: List<Int> = listOf(0, 2, 4, 5, 7, 9, 11)

    // Camelot codes indexed by semitone (0 = C, 1 = C#, ..., 11 = B)
    private val MAJOR_CAMELOT = listOf("8B", "3B", "10B", "5B", "12B", "7B", "2B", "9B", "4B", "11B", "6B", "1B")
    private val MINOR_CAMELOT = listOf("5A", "12A", "7A", "2A", "9A", "4A", "11A", "6A", "1A", "8A", "3A", "10A")

    fun normalizeSemitone(semitones: Float): Int {
        val rounded = semitones.roundToInt().coerceIn(-12, 12)
        return ((rounded % 12) + 12) % 12
    }

    fun keyLabel(semitones: Float, minor: Boolean = false): String {
        val idx = normalizeSemitone(semitones)
        val note = NOTE_NAMES[idx]
        return if (minor) "${note}m" else note
    }

    fun camelotCode(semitones: Float, minor: Boolean = false): String {
        val idx = normalizeSemitone(semitones)
        return if (minor) MINOR_CAMELOT[idx] else MAJOR_CAMELOT[idx]
    }

    fun formatOffset(semitones: Float): String {
        val rounded = semitones.roundToInt().coerceIn(-12, 12)
        return when {
            rounded > 0 -> "+$rounded st"
            rounded < 0 -> "$rounded st"
            else -> "0 st"
        }
    }

    fun step(current: Float, delta: Int): Float =
        (current.roundToInt() + delta).coerceIn(-12, 12).toFloat()

    /** Maps a piano key index (0..11) to the closest signed shift in [-6..+6] or [-11..+11]. */
    fun semitoneShiftForPianoKey(keyIndex: Int): Float {
        val wrapped = ((keyIndex % 12) + 12) % 12
        return if (wrapped <= 6) wrapped.toFloat() else (wrapped - 12).toFloat()
    }
}

// ---------------------------------------------------------------------------
// 3. Dedicated Local Music Library Grouping & Dedup (upstream v0.9.9)

data class LocalAlbumGroup(
    val key: String,
    val name: String,
    val artist: String,
    val artUrl: String?,
    val tracks: List<TrackItem>,
    val totalDurationMs: Long,
)

data class LocalArtistGroup(
    val key: String,
    val name: String,
    val artUrl: String?,
    val albumCount: Int,
    val tracks: List<TrackItem>,
)

data class LocalMusicLibrary(
    val songs: List<TrackItem> = emptyList(),
    val albums: List<LocalAlbumGroup> = emptyList(),
    val artists: List<LocalArtistGroup> = emptyList(),
)

fun buildLocalMusicLibrary(rawTracks: List<TrackItem>): LocalMusicLibrary {
    if (rawTracks.isEmpty()) return LocalMusicLibrary()
    val seen = LinkedHashMap<String, TrackItem>(rawTracks.size)
    for (track in rawTracks) {
        val key = track.uri.trim().lowercase(Locale.ROOT)
            .ifEmpty { "${track.title.trim().lowercase(Locale.ROOT)}|${track.artists.trim().lowercase(Locale.ROOT)}|${track.durationMs}" }
        if (!seen.containsKey(key)) {
            seen[key] = track
        }
    }
    val songs = seen.values.toList()

    val albumGroups = songs
        .groupBy { t ->
            val albumName = t.album.trim().ifEmpty { "Unknown Album" }
            val artistKey = t.artists.trim().lowercase(Locale.ROOT).ifEmpty { "unknown" }
            "${albumName.lowercase(Locale.ROOT)}|$artistKey"
        }
        .map { (key, list) ->
            val first = list.first()
            LocalAlbumGroup(
                key = key,
                name = first.album.trim().ifEmpty { "Unknown Album" },
                artist = first.artists.trim().ifEmpty { "Unknown Artist" },
                artUrl = list.firstOrNull { !it.artUrl.isNullOrBlank() }?.artUrl,
                tracks = list,
                totalDurationMs = list.sumOf { it.durationMs.coerceAtLeast(0L) },
            )
        }
        .sortedBy { it.name.lowercase(Locale.ROOT) }

    val artistGroups = songs
        .groupBy { t -> t.artists.trim().lowercase(Locale.ROOT).ifEmpty { "unknown artist" } }
        .map { (key, list) ->
            val first = list.first()
            val albums = list.map { it.album.trim().lowercase(Locale.ROOT) }.toSet().size
            LocalArtistGroup(
                key = key,
                name = first.artists.trim().ifEmpty { "Unknown Artist" },
                artUrl = list.firstOrNull { !it.artUrl.isNullOrBlank() }?.artUrl,
                albumCount = albums.coerceAtLeast(1),
                tracks = list,
            )
        }
        .sortedBy { it.name.lowercase(Locale.ROOT) }

    return LocalMusicLibrary(
        songs = songs,
        albums = albumGroups,
        artists = artistGroups,
    )
}

// ---------------------------------------------------------------------------
// 4. Weekly Listening Stats, Deltas & Insights (upstream v0.9.9)

enum class StatsRankDelta {
    UP, DOWN, SAME, NEW
}

data class RankedItemWithDelta(
    val name: String,
    val subtitle: String,
    val playCount: Int,
    val totalMs: Long,
    val rank: Int,
    val deltaKind: StatsRankDelta,
    val deltaSteps: Int = 0,
)

data class WeeklyInsight(
    val key: String,
    val label: String,
    val value: String,
    val detail: String,
)

data class WeekBucketSummary(
    val weekOffset: Int,
    val startMs: Long,
    val endMs: Long,
    val plays: Int,
    val minutes: Long,
    val topTrack: String,
    val topArtist: String,
)

data class WeeklyListeningRecap(
    val weekOffset: Int,
    val startMs: Long,
    val endMs: Long,
    val totalPlays: Int,
    val totalMinutes: Long,
    val uniqueArtists: Int,
    val uniqueTracks: Int,
    val playsDeltaPct: Int?,
    val minutesDeltaPct: Int?,
    val topTracks: List<RankedItemWithDelta>,
    val topArtists: List<RankedItemWithDelta>,
    val insights: List<WeeklyInsight>,
    val pastWeeks: List<WeekBucketSummary>,
    val recentEvents: List<PlayHistoryEvent>,
    val hasOlderWeek: Boolean,
) {
    fun toSummary(): ListeningStatsSummary = ListeningStatsSummary(
        totalPlays = totalPlays,
        totalMinutes = totalMinutes,
        uniqueTracks = uniqueTracks,
        uniqueArtists = uniqueArtists,
        topTracks = topTracks.map { TopRankedEntry(it.name, it.subtitle, it.playCount, it.totalMs) },
        topArtists = topArtists.map { TopRankedEntry(it.name, it.subtitle, it.playCount, it.totalMs) },
        recentEvents = recentEvents,
    )
}

private const val DAY_MS = 86_400_000L
private const val WEEK_MS = 7L * DAY_MS

private fun weekStartUtcMs(nowMs: Long, weekOffset: Int): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = nowMs
        firstDayOfWeek = Calendar.MONDAY
        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.WEEK_OF_YEAR, -weekOffset.coerceAtLeast(0))
    }
    return cal.timeInMillis
}

private fun percentDelta(current: Long, previous: Long): Int? {
    if (previous <= 0L) return null
    return (((current - previous).toDouble() / previous.toDouble()) * 100.0).roundToInt()
}

private fun rankMap(items: List<TopRankedEntry>): Map<String, Int> =
    items.mapIndexed { idx, entry -> entry.name.lowercase(Locale.ROOT) to (idx + 1) }.toMap()

private fun mergeRankDeltas(
    current: List<TopRankedEntry>,
    previous: List<TopRankedEntry>,
): List<RankedItemWithDelta> {
    val prevRanks = rankMap(previous)
    return current.mapIndexed { idx, item ->
        val curRank = idx + 1
        val prevRank = prevRanks[item.name.lowercase(Locale.ROOT)]
        val (kind, steps) = when {
            prevRank == null -> StatsRankDelta.NEW to 0
            curRank < prevRank -> StatsRankDelta.UP to (prevRank - curRank)
            curRank > prevRank -> StatsRankDelta.DOWN to (curRank - prevRank)
            else -> StatsRankDelta.SAME to 0
        }
        RankedItemWithDelta(
            name = item.name,
            subtitle = item.subtitle,
            playCount = item.playCount,
            totalMs = item.totalMs,
            rank = curRank,
            deltaKind = kind,
            deltaSteps = steps,
        )
    }
}

private fun computeStreakDays(events: List<PlayHistoryEvent>): Int {
    if (events.isEmpty()) return 0
    val cal = Calendar.getInstance()
    val days = events.map { ev ->
        cal.timeInMillis = ev.playedAtMs
        cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }.toSet().sortedDescending()
    if (days.isEmpty()) return 0
    var streak = 1
    for (i in 1 until days.size) {
        val prev = days[i - 1]
        val cur = days[i]
        if (prev - cur == 1) {
            streak++
        } else {
            break
        }
    }
    return streak
}

private fun computePeakHour(events: List<PlayHistoryEvent>): Pair<Int, Int>? {
    if (events.isEmpty()) return null
    val cal = Calendar.getInstance()
    val counts = IntArray(24)
    for (ev in events) {
        if (ev.playedAtMs <= 0L) continue
        cal.timeInMillis = ev.playedAtMs
        counts[cal.get(Calendar.HOUR_OF_DAY)]++
    }
    var bestHour = 0
    var bestCount = 0
    for (h in 0 until 24) {
        if (counts[h] > bestCount) {
            bestCount = counts[h]
            bestHour = h
        }
    }
    return if (bestCount > 0) bestHour to bestCount else null
}

fun computeWeeklyRecap(
    allEvents: List<PlayHistoryEvent>,
    weekOffset: Int = 0,
    nowMs: Long = System.currentTimeMillis(),
): WeeklyListeningRecap {
    val safeOffset = weekOffset.coerceIn(0, 52)
    val startMs = weekStartUtcMs(nowMs, safeOffset)
    val endMs = startMs + WEEK_MS
    val prevStartMs = startMs - WEEK_MS

    val currentEvents = allEvents.filter { it.playedAtMs in startMs until endMs }
    val prevEvents = allEvents.filter { it.playedAtMs in prevStartMs until startMs }
    val hasOlderWeek = allEvents.any { it.playedAtMs < startMs }

    val curSummary = computeListeningStats(currentEvents)
    val prevSummary = computeListeningStats(prevEvents)

    val topTracks = mergeRankDeltas(curSummary.topTracks, prevSummary.topTracks)
    val topArtists = mergeRankDeltas(curSummary.topArtists, prevSummary.topArtists)

    val insights = buildList {
        val obsession = topTracks.firstOrNull()
        if (obsession != null) {
            add(
                WeeklyInsight(
                    key = "obsession",
                    label = "Top Obsession",
                    value = obsession.name,
                    detail = "${obsession.subtitle} · ${obsession.playCount}×",
                ),
            )
        }
        computePeakHour(currentEvents)?.let { (hour, count) ->
            val label = String.format(Locale.ROOT, "%02d:00", hour)
            add(
                WeeklyInsight(
                    key = "peak_hour",
                    label = "Peak Hour",
                    value = label,
                    detail = "$count plays",
                ),
            )
        }
        val streak = computeStreakDays(currentEvents)
        if (streak > 0) {
            add(
                WeeklyInsight(
                    key = "streak",
                    label = "Active Streak",
                    value = "$streak ${if (streak == 1) "day" else "days"}",
                    detail = "This week",
                ),
            )
        }
        if (curSummary.totalPlays > 0) {
            val varietyPct = ((curSummary.uniqueArtists.toDouble() / curSummary.totalPlays.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
            add(
                WeeklyInsight(
                    key = "variety",
                    label = "Artist Variety",
                    value = "$varietyPct%",
                    detail = "${curSummary.uniqueArtists} artists",
                ),
            )
        }
    }

    val pastWeeks = (0..5).mapNotNull { offset ->
        val wStart = weekStartUtcMs(nowMs, offset)
        val wEnd = wStart + WEEK_MS
        val slice = allEvents.filter { it.playedAtMs in wStart until wEnd }
        if (slice.isEmpty() && offset > 0) return@mapNotNull null
        val s = computeListeningStats(slice)
        WeekBucketSummary(
            weekOffset = offset,
            startMs = wStart,
            endMs = wEnd,
            plays = s.totalPlays,
            minutes = s.totalMinutes,
            topTrack = s.topTracks.firstOrNull()?.name.orEmpty(),
            topArtist = s.topArtists.firstOrNull()?.name.orEmpty(),
        )
    }

    return WeeklyListeningRecap(
        weekOffset = safeOffset,
        startMs = startMs,
        endMs = endMs,
        totalPlays = curSummary.totalPlays,
        totalMinutes = curSummary.totalMinutes,
        uniqueArtists = curSummary.uniqueArtists,
        uniqueTracks = curSummary.uniqueTracks,
        playsDeltaPct = percentDelta(curSummary.totalPlays.toLong(), prevSummary.totalPlays.toLong()),
        minutesDeltaPct = percentDelta(curSummary.totalMinutes, prevSummary.totalMinutes),
        topTracks = topTracks,
        topArtists = topArtists,
        insights = insights,
        pastWeeks = pastWeeks,
        recentEvents = curSummary.recentEvents,
        hasOlderWeek = hasOlderWeek,
    )
}
