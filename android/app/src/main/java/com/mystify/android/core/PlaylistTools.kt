package com.mystify.android.core

import java.util.Locale

/**
 * Sort keys matching upstream Mystify `pages.rs` (`PLAYLIST_SORTS` / `LIKED_SORTS`).
 */
enum class PlaylistSortKey {
    CUSTOM,
    TITLE,
    ARTIST,
    ALBUM,
    DURATION,
}

data class PlaylistSortOption(
    val key: PlaylistSortKey = PlaylistSortKey.CUSTOM,
    val ascending: Boolean = true,
)

/**
 * 3-state sort cycle matching upstream Mystify v0.9.10–v0.9.12:
 * clicking an unselected key sorts ascending; clicking again sorts descending;
 * clicking a third time resets back to [PlaylistSortKey.CUSTOM].
 */
fun cycleSortOption(current: PlaylistSortOption, tappedKey: PlaylistSortKey): PlaylistSortOption {
    if (tappedKey == PlaylistSortKey.CUSTOM) {
        return if (current.key == PlaylistSortKey.CUSTOM) {
            current.copy(ascending = !current.ascending)
        } else {
            PlaylistSortOption(key = PlaylistSortKey.CUSTOM, ascending = true)
        }
    }
    return when {
        current.key != tappedKey -> PlaylistSortOption(key = tappedKey, ascending = true)
        current.ascending -> current.copy(ascending = false)
        else -> PlaylistSortOption(key = PlaylistSortKey.CUSTOM, ascending = true)
    }
}

data class PlaylistStatsSummary(
    val trackCount: Int,
    val uniqueArtists: Int,
    val duplicates: Int,
    val avgDurationMs: Long,
    val topArtistName: String,
    val topArtistCount: Int,
)

/**
 * Pure filtering helper for Find-in-playlist / Find-in-Liked-Songs.
 */
fun filterTracks(tracks: List<TrackItem>, query: String): List<TrackItem> {
    val q = query.trim().lowercase(Locale.ROOT)
    if (q.isEmpty()) return tracks
    return tracks.filter { t ->
        t.title.lowercase(Locale.ROOT).contains(q) ||
            t.artists.lowercase(Locale.ROOT).contains(q) ||
            t.album.lowercase(Locale.ROOT).contains(q)
    }
}

/**
 * Pure sorting helper keeping custom/recently-added order intact when `PlaylistSortKey.CUSTOM`.
 */
fun sortTracks(tracks: List<TrackItem>, option: PlaylistSortOption): List<TrackItem> {
    if (option.key == PlaylistSortKey.CUSTOM) {
        return if (option.ascending) tracks else tracks.asReversed()
    }
    val comparator: Comparator<TrackItem> = when (option.key) {
        PlaylistSortKey.TITLE -> compareBy { it.title.lowercase(Locale.ROOT) }
        PlaylistSortKey.ARTIST -> compareBy { it.artists.lowercase(Locale.ROOT) }
        PlaylistSortKey.ALBUM -> compareBy { it.album.lowercase(Locale.ROOT) }
        PlaylistSortKey.DURATION -> compareBy { it.durationMs }
        PlaylistSortKey.CUSTOM -> compareBy { 0 }
    }
    return if (option.ascending) tracks.sortedWith(comparator) else tracks.sortedWith(comparator.reversed())
}

/**
 * Computes playlist statistics mirroring upstream `crates/mystify/src/collection_tools.rs::playlist_stats`.
 */
fun computePlaylistStats(tracks: List<TrackItem>): PlaylistStatsSummary {
    val artistCounts = HashMap<String, Int>()
    val seenUris = HashSet<String>()
    var duplicates = 0
    var totalMs = 0L

    for (t in tracks) {
        totalMs += t.durationMs.coerceAtLeast(0L)
        if (t.uri.isNotEmpty() && !seenUris.add(t.uri)) {
            duplicates++
        }
        val names = t.artists.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (names.isEmpty()) continue
        for (name in names) {
            artistCounts[name] = (artistCounts[name] ?: 0) + 1
        }
    }

    val top = artistCounts.entries.maxWithOrNull(compareBy<Map.Entry<String, Int>> { it.value }.thenByDescending { it.key })
    val avgMs = if (tracks.isNotEmpty()) totalMs / tracks.size else 0L
    return PlaylistStatsSummary(
        trackCount = tracks.size,
        uniqueArtists = artistCounts.size,
        duplicates = duplicates,
        avgDurationMs = avgMs,
        topArtistName = top?.key.orEmpty(),
        topArtistCount = top?.value ?: 0,
    )
}

/**
 * Converts a Spotify URI into a safe canonical `https://open.spotify.com/...` share URL.
 */
fun spotifyShareUrl(uri: String): String {
    val clean = uri.trim()
    if (clean == COLLECTION_TRACKS_URI || clean == LIKED_SONGS_URI || clean == "liked") {
        return "https://open.spotify.com/collection/tracks"
    }
    val parts = clean.split(':')
    if (parts.size == 3 && parts[0] == "spotify" && parts[1] in setOf("track", "album", "playlist", "artist", "show", "episode")) {
        return "https://open.spotify.com/${parts[1]}/${parts[2]}"
    }
    return "https://open.spotify.com/"
}
