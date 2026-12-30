package com.mystify.android.core

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

const val COLLECTION_TRACKS_URI = "spotify:collection:tracks"
const val LIKED_SONGS_URI = "spotify:playlist:37i9dQZF1F5p3rmiWPIYgZ"

private fun JSONObject.optNullableString(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

private fun JSONObject.optNullableInt(key: String): Int? =
    if (!has(key) || isNull(key)) null else optInt(key)

private fun JSONObject.optNullableLong(key: String): Long? =
    if (!has(key) || isNull(key)) null else optLong(key)

private fun parseTrackArray(arr: JSONArray?): List<TrackItem> = buildList {
    if (arr != null) {
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { add(TrackItem.fromJson(it)) }
        }
    }
}

private fun parseCardArray(arr: JSONArray?): List<CatalogCard> = buildList {
    if (arr != null) {
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { add(CatalogCard.fromJson(it)) }
        }
    }
}

@Immutable
data class CatalogCard(
    val uri: String,
    val kind: String,
    val title: String,
    val subtitle: String = "",
    val artUrl: String? = null,
    val color: Int? = null,
    val round: Boolean = false,
    val track: TrackItem? = null,
) {
    companion object {
        fun fromJson(obj: JSONObject): CatalogCard = CatalogCard(
            uri = obj.optString("uri", ""),
            kind = obj.optString("kind", "other"),
            title = obj.optString("title", ""),
            subtitle = obj.optString("subtitle", ""),
            artUrl = obj.optNullableString("art_url"),
            color = obj.optNullableInt("color"),
            round = obj.optBoolean("round", false),
            track = obj.optJSONObject("track")?.let(TrackItem::fromJson),
        )
    }
}

@Immutable
data class HomeChip(
    val id: String,
    val label: String,
)

@Immutable
data class HomeSection(
    val uri: String,
    val title: String,
    val subtitle: String,
    val cards: List<CatalogCard>,
)

@Immutable
data class HomePageData(
    val ok: Boolean,
    val cached: Boolean = false,
    val cacheMiss: Boolean = false,
    val greeting: String = "",
    val chips: List<HomeChip> = emptyList(),
    val sections: List<HomeSection> = emptyList(),
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): HomePageData = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching HomePageData(
                    ok = false,
                    cacheMiss = obj.optBoolean("cache_miss", false),
                    error = obj.optNullableString("error"),
                )
            }
            val chips = buildList {
                val arr = obj.optJSONArray("chips")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val c = arr.optJSONObject(i) ?: continue
                        add(HomeChip(c.optString("id", ""), c.optString("label", "")))
                    }
                }
            }
            val sections = buildList {
                val arr = obj.optJSONArray("sections")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val s = arr.optJSONObject(i) ?: continue
                        val cards = parseCardArray(s.optJSONArray("cards"))
                        if (cards.isNotEmpty()) {
                            add(
                                HomeSection(
                                    uri = s.optString("uri", ""),
                                    title = s.optString("title", ""),
                                    subtitle = s.optString("subtitle", ""),
                                    cards = cards,
                                )
                            )
                        }
                    }
                }
            }
            HomePageData(
                ok = true,
                cached = obj.optBoolean("cached", false),
                greeting = obj.optString("greeting", ""),
                chips = chips,
                sections = sections,
            )
        }.getOrElse { HomePageData(ok = false, error = it.message ?: "Invalid home response") }
    }
}

data class SearchPageData(
    val ok: Boolean,
    val query: String = "",
    val topTrack: TrackItem? = null,
    val topCard: CatalogCard? = null,
    val tracks: List<TrackItem> = emptyList(),
    val albums: List<CatalogCard> = emptyList(),
    val artists: List<CatalogCard> = emptyList(),
    val playlists: List<CatalogCard> = emptyList(),
    val profiles: List<CatalogCard> = emptyList(),
    val podcasts: List<CatalogCard> = emptyList(),
    val audiobooks: List<CatalogCard> = emptyList(),
    val episodes: List<CatalogCard> = emptyList(),
    val authors: List<CatalogCard> = emptyList(),
    val error: String? = null,
) {
    val isEmpty: Boolean
        get() = topTrack == null && topCard == null && tracks.isEmpty() &&
            albums.isEmpty() && artists.isEmpty() && playlists.isEmpty() &&
            podcasts.isEmpty() && episodes.isEmpty() && audiobooks.isEmpty() && profiles.isEmpty()

    companion object {
        fun parse(raw: String): SearchPageData = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching SearchPageData(ok = false, error = obj.optNullableString("error"))
            }
            SearchPageData(
                ok = true,
                query = obj.optString("query", ""),
                topTrack = obj.optJSONObject("top_track")?.let(TrackItem::fromJson),
                topCard = obj.optJSONObject("top_card")?.let(CatalogCard::fromJson),
                tracks = parseTrackArray(obj.optJSONArray("tracks")),
                albums = parseCardArray(obj.optJSONArray("albums")),
                artists = parseCardArray(obj.optJSONArray("artists")),
                playlists = parseCardArray(obj.optJSONArray("playlists")),
                profiles = parseCardArray(obj.optJSONArray("profiles")),
                podcasts = parseCardArray(obj.optJSONArray("podcasts")),
                audiobooks = parseCardArray(obj.optJSONArray("audiobooks")),
                episodes = parseCardArray(obj.optJSONArray("episodes")),
                authors = parseCardArray(obj.optJSONArray("authors")),
            )
        }.getOrElse { SearchPageData(ok = false, error = it.message ?: "Invalid search response") }
    }
}

data class LibraryItemData(
    val uri: String,
    val kind: String,
    val name: String,
    val subtitle: String = "",
    val artUrl: String? = null,
    val color: Int? = null,
    val pinned: Boolean = false,
    val count: Long? = null,
    val addedAt: String = "",
    val playedAt: String = "",
) {
    companion object {
        fun fromJson(obj: JSONObject): LibraryItemData = LibraryItemData(
            uri = obj.optString("uri", ""),
            kind = obj.optString("kind", "other"),
            name = obj.optString("name", ""),
            subtitle = obj.optString("subtitle", ""),
            artUrl = obj.optNullableString("art_url"),
            color = obj.optNullableInt("color"),
            pinned = obj.optBoolean("pinned", false),
            count = obj.optNullableLong("count"),
            addedAt = obj.optString("added_at", ""),
            playedAt = obj.optString("played_at", ""),
        )
    }
}

data class LibraryPageData(
    val ok: Boolean,
    val cached: Boolean = false,
    val cacheMiss: Boolean = false,
    val totalCount: Long = 0L,
    val items: List<LibraryItemData> = emptyList(),
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): LibraryPageData = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching LibraryPageData(
                    ok = false,
                    cacheMiss = obj.optBoolean("cache_miss", false),
                    error = obj.optNullableString("error"),
                )
            }
            val items = buildList {
                val arr = obj.optJSONArray("items")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(LibraryItemData.fromJson(it)) }
                    }
                }
            }
            LibraryPageData(
                ok = true,
                cached = obj.optBoolean("cached", false),
                totalCount = obj.optLong("total_count", items.size.toLong()),
                items = items,
            )
        }.getOrElse { LibraryPageData(ok = false, error = it.message ?: "Invalid library response") }
    }
}

data class AlbumPageData(
    val ok: Boolean,
    val cached: Boolean = false,
    val cacheMiss: Boolean = false,
    val uri: String = "",
    val title: String = "",
    val artistNames: String = "",
    val artistUri: String = "",
    val artUrl: String? = null,
    val color: Int? = null,
    val tracks: List<TrackItem> = emptyList(),
    val totalMs: Long = 0L,
    val year: String = "",
    val releaseDate: String = "",
    val albumType: String = "",
    val label: String = "",
    val copyright: String = "",
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): AlbumPageData = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching AlbumPageData(
                    ok = false,
                    cacheMiss = obj.optBoolean("cache_miss", false),
                    error = obj.optNullableString("error"),
                )
            }
            AlbumPageData(
                ok = true,
                cached = obj.optBoolean("cached", false),
                uri = obj.optString("uri", ""),
                title = obj.optString("title", ""),
                artistNames = obj.optString("artist_names", ""),
                artistUri = obj.optString("artist_uri", ""),
                artUrl = obj.optNullableString("art_url"),
                color = obj.optNullableInt("color"),
                tracks = parseTrackArray(obj.optJSONArray("tracks")),
                totalMs = obj.optLong("total_ms", 0L),
                year = obj.optString("year", ""),
                releaseDate = obj.optString("release_date", ""),
                albumType = obj.optString("album_type", ""),
                label = obj.optString("label", ""),
                copyright = obj.optString("copyright", ""),
            )
        }.getOrElse { AlbumPageData(ok = false, error = it.message ?: "Invalid album response") }
    }
}

data class PlaylistPageData(
    val ok: Boolean,
    val cached: Boolean = false,
    val cacheMiss: Boolean = false,
    val uri: String = "",
    val title: String = "",
    val description: String = "",
    val owner: String = "",
    val ownerId: String = "",
    val artUrl: String? = null,
    val color: Int? = null,
    val isLikedSongs: Boolean = false,
    val isOwned: Boolean = false,
    val tracks: List<TrackItem> = emptyList(),
    val totalTracks: Long = 0L,
    val totalMs: Long = 0L,
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): PlaylistPageData = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching PlaylistPageData(
                    ok = false,
                    cacheMiss = obj.optBoolean("cache_miss", false),
                    error = obj.optNullableString("error"),
                )
            }
            val tracks = parseTrackArray(obj.optJSONArray("tracks"))
            PlaylistPageData(
                ok = true,
                cached = obj.optBoolean("cached", false),
                uri = obj.optString("uri", ""),
                title = obj.optString("title", ""),
                description = obj.optString("description", ""),
                owner = obj.optString("owner", ""),
                ownerId = obj.optString("owner_id", ""),
                artUrl = obj.optNullableString("art_url"),
                color = obj.optNullableInt("color"),
                isLikedSongs = obj.optBoolean("is_liked_songs", false),
                isOwned = obj.optBoolean("is_owned", false),
                tracks = tracks,
                totalTracks = obj.optLong("total_tracks", tracks.size.toLong()),
                totalMs = obj.optLong("total_ms", 0L),
            )
        }.getOrElse { PlaylistPageData(ok = false, error = it.message ?: "Invalid playlist response") }
    }
}

data class ArtistPageData(
    val ok: Boolean,
    val cached: Boolean = false,
    val cacheMiss: Boolean = false,
    val uri: String = "",
    val name: String = "",
    val bio: String = "",
    val monthlyListeners: Long = 0L,
    val followers: Long = 0L,
    val artUrl: String? = null,
    val headerArtUrl: String? = null,
    val color: Int? = null,
    val verified: Boolean = false,
    val topTracks: List<TrackItem> = emptyList(),
    val albums: List<CatalogCard> = emptyList(),
    val singles: List<CatalogCard> = emptyList(),
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): ArtistPageData = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching ArtistPageData(
                    ok = false,
                    cacheMiss = obj.optBoolean("cache_miss", false),
                    error = obj.optNullableString("error"),
                )
            }
            ArtistPageData(
                ok = true,
                cached = obj.optBoolean("cached", false),
                uri = obj.optString("uri", ""),
                name = obj.optString("name", ""),
                bio = obj.optString("bio", ""),
                monthlyListeners = obj.optLong("monthly_listeners", 0L),
                followers = obj.optLong("followers", 0L),
                artUrl = obj.optNullableString("art_url"),
                headerArtUrl = obj.optNullableString("header_art_url"),
                color = obj.optNullableInt("color"),
                verified = obj.optBoolean("verified", false),
                topTracks = parseTrackArray(obj.optJSONArray("top_tracks")),
                albums = parseCardArray(obj.optJSONArray("albums")),
                singles = parseCardArray(obj.optJSONArray("singles")),
            )
        }.getOrElse { ArtistPageData(ok = false, error = it.message ?: "Invalid artist response") }
    }
}

data class EpisodeItem(
    val uri: String,
    val name: String,
    val showUri: String = "",
    val showName: String = "",
    val publisher: String = "",
    val description: String = "",
    val durationMs: Long = 0L,
    val releaseDate: String = "",
    val artUrl: String? = null,
    val color: Int? = null,
    val explicit: Boolean = false,
    val playable: Boolean = true,
    val isVideo: Boolean = false,
) {
    companion object {
        fun fromJson(obj: JSONObject): EpisodeItem = EpisodeItem(
            uri = obj.optString("uri", ""),
            name = obj.optString("name", ""),
            showUri = obj.optString("show_uri", ""),
            showName = obj.optString("show_name", ""),
            publisher = obj.optString("publisher", ""),
            description = obj.optString("description", ""),
            durationMs = obj.optLong("duration_ms", 0L),
            releaseDate = obj.optString("release_date", ""),
            artUrl = obj.optNullableString("art_url"),
            color = obj.optNullableInt("color"),
            explicit = obj.optBoolean("explicit", false),
            playable = obj.optBoolean("playable", true),
            isVideo = obj.optBoolean("is_video", false),
        )
    }
}

data class ShowPageData(
    val ok: Boolean,
    val cached: Boolean = false,
    val cacheMiss: Boolean = false,
    val uri: String = "",
    val name: String = "",
    val publisher: String = "",
    val description: String = "",
    val artUrl: String? = null,
    val color: Int? = null,
    val isAudiobook: Boolean = false,
    val isPodcast: Boolean = true,
    val totalEpisodes: Long = 0L,
    val nextOffset: Long? = null,
    val episodes: List<EpisodeItem> = emptyList(),
    val tracks: List<TrackItem> = emptyList(),
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): ShowPageData = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching ShowPageData(
                    ok = false,
                    cacheMiss = obj.optBoolean("cache_miss", false),
                    error = obj.optNullableString("error"),
                )
            }
            val episodes = buildList {
                val arr = obj.optJSONArray("episodes")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(EpisodeItem.fromJson(it)) }
                    }
                }
            }
            ShowPageData(
                ok = true,
                cached = obj.optBoolean("cached", false),
                uri = obj.optString("uri", ""),
                name = obj.optString("name", ""),
                publisher = obj.optString("publisher", ""),
                description = obj.optString("description", ""),
                artUrl = obj.optNullableString("art_url"),
                color = obj.optNullableInt("color"),
                isAudiobook = obj.optBoolean("is_audiobook", false),
                isPodcast = obj.optBoolean("is_podcast", true),
                totalEpisodes = obj.optLong("total_episodes", episodes.size.toLong()),
                nextOffset = obj.optNullableLong("next_offset"),
                episodes = episodes,
                tracks = parseTrackArray(obj.optJSONArray("tracks")),
            )
        }.getOrElse { ShowPageData(ok = false, error = it.message ?: "Invalid show response") }
    }
}

data class SavedMapResult(
    val ok: Boolean,
    val saved: Map<String, Boolean> = emptyMap(),
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): SavedMapResult = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching SavedMapResult(ok = false, error = obj.optNullableString("error"))
            }
            val savedObj = obj.optJSONObject("saved")
            val map = buildMap {
                if (savedObj != null) {
                    val keys = savedObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k, savedObj.optBoolean(k, false))
                    }
                }
            }
            SavedMapResult(ok = true, saved = map)
        }.getOrElse { SavedMapResult(ok = false, error = it.message ?: "Invalid saved map response") }
    }
}

data class CreatePlaylistResult(
    val ok: Boolean,
    val uri: String = "",
    val name: String = "",
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): CreatePlaylistResult = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching CreatePlaylistResult(ok = false, error = obj.optNullableString("error"))
            }
            CreatePlaylistResult(
                ok = true,
                uri = obj.optString("uri", ""),
                name = obj.optString("name", ""),
            )
        }.getOrElse { CreatePlaylistResult(ok = false, error = it.message ?: "Invalid create playlist response") }
    }
}

fun formatCompactCount(count: Long): String = when {
    count >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM", count / 1_000_000.0).replace(".0M", "M")
    count >= 1_000L -> String.format(java.util.Locale.US, "%.1fK", count / 1_000.0).replace(".0K", "K")
    else -> count.coerceAtLeast(0L).toString()
}

fun formatTotalDuration(ms: Long): String {
    val totalMin = (ms.coerceAtLeast(0L)) / 60_000L
    val hours = totalMin / 60L
    val mins = totalMin % 60L
    return when {
        hours > 0 -> "${hours}h ${mins}m"
        mins > 0 -> "${mins}m"
        else -> "<1m"
    }
}

fun urisToJsonArray(items: List<String>): String = JSONArray(items).toString()
