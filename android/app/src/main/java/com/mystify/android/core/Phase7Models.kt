package com.mystify.android.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

private fun JSONObject.optNullableStringP7(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

private fun parseTrackListP7(arr: JSONArray?): List<TrackItem> = buildList {
    if (arr != null) {
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { add(TrackItem.fromJson(it)) }
        }
    }
}

data class OfflinePlaylistSummary(
    val uri: String,
    val title: String,
    val owner: String = "",
    val artUrl: String? = null,
    val color: Int? = null,
    val totalTracks: Int = 0,
    val pinnedTracks: Int = 0,
    val totalMs: Long = 0L,
) {
    val isComplete: Boolean
        get() = totalTracks > 0 && pinnedTracks >= totalTracks

    companion object {
        fun fromJson(obj: JSONObject): OfflinePlaylistSummary = OfflinePlaylistSummary(
            uri = obj.optString("uri", ""),
            title = obj.optString("title", ""),
            owner = obj.optString("owner", ""),
            artUrl = obj.optNullableStringP7("art_url"),
            color = if (obj.has("color") && !obj.isNull("color")) obj.optInt("color") else null,
            totalTracks = obj.optInt("total_tracks", 0),
            pinnedTracks = obj.optInt("pinned_tracks", 0),
            totalMs = obj.optLong("total_ms", 0L),
        )
    }
}

data class OfflineDownloadsList(
    val ok: Boolean,
    val playlists: List<OfflinePlaylistSummary> = emptyList(),
    val pinnedBytes: Long = 0L,
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): OfflineDownloadsList = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching OfflineDownloadsList(ok = false, error = obj.optNullableStringP7("error"))
            }
            val arr = obj.optJSONArray("playlists")
            val list = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(OfflinePlaylistSummary.fromJson(it)) }
                    }
                }
            }
            OfflineDownloadsList(
                ok = true,
                playlists = list,
                pinnedBytes = obj.optLong("pinned_bytes", 0L),
            )
        }.getOrElse { OfflineDownloadsList(ok = false, error = it.message ?: "Invalid downloads response") }
    }
}

data class SaveOfflineResult(
    val ok: Boolean,
    val uri: String = "",
    val title: String = "",
    val downloadUris: List<String> = emptyList(),
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): SaveOfflineResult = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching SaveOfflineResult(ok = false, error = obj.optNullableStringP7("error"))
            }
            val arr = obj.optJSONArray("download_uris")
            val uris = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val u = arr.optString(i, "")
                        if (u.isNotEmpty()) add(u)
                    }
                }
            }
            SaveOfflineResult(
                ok = true,
                uri = obj.optString("uri", ""),
                title = obj.optString("title", ""),
                downloadUris = uris,
            )
        }.getOrElse { SaveOfflineResult(ok = false, error = it.message ?: "Invalid save offline response") }
    }
}

data class DownloadPinResult(
    val ok: Boolean,
    val alreadyPinned: Boolean = false,
    val bytes: Long = 0L,
    val format: Int = 0,
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): DownloadPinResult = runCatching {
            val obj = JSONObject(raw)
            DownloadPinResult(
                ok = obj.optBoolean("ok", false),
                alreadyPinned = obj.optBoolean("already_pinned", false),
                bytes = obj.optLong("bytes", 0L),
                format = obj.optInt("format", 0),
                error = obj.optNullableStringP7("error"),
            )
        }.getOrElse { DownloadPinResult(ok = false, error = it.message ?: "Invalid pin response") }
    }
}

data class ExportTrackResult(
    val ok: Boolean,
    val path: String = "",
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): ExportTrackResult = runCatching {
            val obj = JSONObject(raw)
            ExportTrackResult(
                ok = obj.optBoolean("ok", false),
                path = obj.optString("path", ""),
                error = obj.optNullableStringP7("error"),
            )
        }.getOrElse { ExportTrackResult(ok = false, error = it.message ?: "Invalid export response") }
    }
}

data class LocalFilesResult(
    val ok: Boolean,
    val count: Int = 0,
    val tracks: List<TrackItem> = emptyList(),
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): LocalFilesResult = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching LocalFilesResult(ok = false, error = obj.optNullableStringP7("error"))
            }
            val tracks = parseTrackListP7(obj.optJSONArray("tracks"))
            LocalFilesResult(
                ok = true,
                count = obj.optInt("count", tracks.size),
                tracks = tracks,
            )
        }.getOrElse { LocalFilesResult(ok = false, error = it.message ?: "Invalid local files response") }
    }
}

data class QuickDiscoverResult(
    val ok: Boolean,
    val title: String = "Quick Discover",
    val tracks: List<TrackItem> = emptyList(),
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): QuickDiscoverResult = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching QuickDiscoverResult(ok = false, error = obj.optNullableStringP7("error"))
            }
            QuickDiscoverResult(
                ok = true,
                title = obj.optString("title", "Quick Discover"),
                tracks = parseTrackListP7(obj.optJSONArray("tracks")),
            )
        }.getOrElse { QuickDiscoverResult(ok = false, error = it.message ?: "Invalid discover response") }
    }
}

data class AiDjResult(
    val ok: Boolean,
    val tracks: List<TrackItem> = emptyList(),
    val missedVoice: Boolean = false,
    val hasNext: Boolean = false,
    val message: String = "",
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): AiDjResult = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching AiDjResult(ok = false, error = obj.optNullableStringP7("error"))
            }
            AiDjResult(
                ok = true,
                tracks = parseTrackListP7(obj.optJSONArray("tracks")),
                missedVoice = obj.optBoolean("missed_voice", false),
                hasNext = obj.optBoolean("has_next", false),
                message = obj.optString("message", ""),
            )
        }.getOrElse { AiDjResult(ok = false, error = it.message ?: "Invalid DJ response") }
    }
}

data class FriendActivityItem(
    val timestampMs: Long,
    val playing: Boolean,
    val ageLabel: String,
    val userUri: String,
    val userName: String,
    val userAvatarUrl: String,
    val trackUri: String,
    val trackName: String,
    val artistName: String,
    val artistUri: String,
    val albumName: String,
    val albumUri: String,
    val trackArtUrl: String,
    val contextUri: String,
    val contextName: String,
    val contextKind: String,
) {
    companion object {
        fun fromJson(obj: JSONObject): FriendActivityItem = FriendActivityItem(
            timestampMs = obj.optLong("timestamp_ms", 0L),
            playing = obj.optBoolean("playing", false),
            ageLabel = obj.optString("age_label", ""),
            userUri = obj.optString("user_uri", ""),
            userName = obj.optString("user_name", ""),
            userAvatarUrl = obj.optString("user_avatar_url", ""),
            trackUri = obj.optString("track_uri", ""),
            trackName = obj.optString("track_name", ""),
            artistName = obj.optString("artist_name", ""),
            artistUri = obj.optString("artist_uri", ""),
            albumName = obj.optString("album_name", ""),
            albumUri = obj.optString("album_uri", ""),
            trackArtUrl = obj.optString("track_art_url", ""),
            contextUri = obj.optString("context_uri", ""),
            contextName = obj.optString("context_name", ""),
            contextKind = obj.optString("context_kind", "other"),
        )
    }
}

data class FriendsResult(
    val ok: Boolean,
    val items: List<FriendActivityItem> = emptyList(),
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): FriendsResult = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching FriendsResult(ok = false, error = obj.optNullableStringP7("error"))
            }
            val arr = obj.optJSONArray("items")
            val items = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(FriendActivityItem.fromJson(it)) }
                    }
                }
            }
            FriendsResult(ok = true, items = items)
        }.getOrElse { FriendsResult(ok = false, error = it.message ?: "Invalid friends response") }
    }
}

data class WhatsNewResult(
    val ok: Boolean,
    val cards: List<CatalogCard> = emptyList(),
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): WhatsNewResult = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching WhatsNewResult(ok = false, error = obj.optNullableStringP7("error"))
            }
            val arr = obj.optJSONArray("cards")
            val cards = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(CatalogCard.fromJson(it)) }
                    }
                }
            }
            WhatsNewResult(ok = true, cards = cards)
        }.getOrElse { WhatsNewResult(ok = false, error = it.message ?: "Invalid releases response") }
    }
}

// ---------------------------------------------------------------------------
// Local Listening History & Stats

data class PlayHistoryEvent(
    val trackUri: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val artUrl: String? = null,
    val durationMs: Long = 0L,
    val playedAtMs: Long = 0L,
) {
    fun toJsonObject(): JSONObject = JSONObject()
        .put("track_uri", trackUri)
        .put("title", title)
        .put("artist", artist)
        .put("album", album)
        .put("art_url", artUrl ?: JSONObject.NULL)
        .put("duration_ms", durationMs)
        .put("played_at_ms", playedAtMs)

    companion object {
        fun fromJson(obj: JSONObject): PlayHistoryEvent = PlayHistoryEvent(
            trackUri = obj.optString("track_uri", ""),
            title = obj.optString("title", ""),
            artist = obj.optString("artist", ""),
            album = obj.optString("album", ""),
            artUrl = obj.optNullableStringP7("art_url"),
            durationMs = obj.optLong("duration_ms", 0L),
            playedAtMs = obj.optLong("played_at_ms", 0L),
        )
    }
}

data class TopRankedEntry(
    val name: String,
    val subtitle: String,
    val playCount: Int,
    val totalMs: Long,
)

data class ListeningStatsSummary(
    val totalPlays: Int = 0,
    val totalMinutes: Long = 0L,
    val uniqueTracks: Int = 0,
    val uniqueArtists: Int = 0,
    val topTracks: List<TopRankedEntry> = emptyList(),
    val topArtists: List<TopRankedEntry> = emptyList(),
    val recentEvents: List<PlayHistoryEvent> = emptyList(),
)

fun computeListeningStats(events: List<PlayHistoryEvent>): ListeningStatsSummary {
    if (events.isEmpty()) return ListeningStatsSummary()

    val totalMs = events.sumOf { it.durationMs.coerceAtLeast(0L) }
    val trackGroups = events.groupBy { it.trackUri.ifEmpty { "${it.title}|${it.artist}" } }
    val artistGroups = events.filter { it.artist.isNotBlank() }.groupBy { it.artist }

    val topTracks = trackGroups.values
        .map { list ->
            val first = list.first()
            TopRankedEntry(
                name = first.title,
                subtitle = first.artist,
                playCount = list.size,
                totalMs = list.sumOf { it.durationMs.coerceAtLeast(0L) },
            )
        }
        .sortedWith(compareByDescending<TopRankedEntry> { it.playCount }.thenByDescending { it.totalMs })
        .take(5)

    val topArtists = artistGroups.entries
        .map { (artist, list) ->
            TopRankedEntry(
                name = artist,
                subtitle = "${list.size} plays",
                playCount = list.size,
                totalMs = list.sumOf { it.durationMs.coerceAtLeast(0L) },
            )
        }
        .sortedWith(compareByDescending<TopRankedEntry> { it.playCount }.thenByDescending { it.totalMs })
        .take(5)

    return ListeningStatsSummary(
        totalPlays = events.size,
        totalMinutes = totalMs / 60_000L,
        uniqueTracks = trackGroups.size,
        uniqueArtists = artistGroups.size,
        topTracks = topTracks,
        topArtists = topArtists,
        recentEvents = events.sortedByDescending { it.playedAtMs }.take(25),
    )
}

class HistoryStore(private val file: File) {
    private val maxEvents = 1500

    fun load(): List<PlayHistoryEvent> = runCatching {
        if (!file.exists()) return@runCatching emptyList()
        val arr = JSONArray(file.readText())
        buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(PlayHistoryEvent.fromJson(it)) }
            }
        }
    }.getOrDefault(emptyList())

    fun record(event: PlayHistoryEvent): List<PlayHistoryEvent> {
        val current = load().toMutableList()
        current.add(0, event)
        val trimmed = current.take(maxEvents)
        runCatching {
            val arr = JSONArray()
            trimmed.forEach { arr.put(it.toJsonObject()) }
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(arr.toString())
            tmp.renameTo(file)
        }
        return trimmed
    }

    fun clear() {
        runCatching { if (file.exists()) file.delete() }
    }
}

fun formatBytesReadable(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f GB", safe / (1024.0 * 1024.0 * 1024.0))
        safe >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
        safe >= 1024L -> String.format(Locale.US, "%.0f KB", safe / 1024.0)
        else -> "$safe B"
    }
}
