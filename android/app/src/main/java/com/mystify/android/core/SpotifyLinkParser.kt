package com.mystify.android.core

import java.net.URI
import java.util.Locale

/**
 * Validated incoming Spotify deep links (`spotify:...` or `https://open.spotify.com/...`).
 * Every untrusted external Intent URI MUST pass through [SpotifyLinkParser.parse] before
 * navigating or triggering playback.
 */
sealed class SpotifyDeepLink {
    data class Track(val uri: String) : SpotifyDeepLink()
    data class Episode(val uri: String) : SpotifyDeepLink()
    data class Album(val uri: String) : SpotifyDeepLink()
    data class Playlist(val uri: String) : SpotifyDeepLink()
    data class Artist(val uri: String) : SpotifyDeepLink()
    data class Show(val uri: String) : SpotifyDeepLink()
    data class Jam(val rawUrl: String) : SpotifyDeepLink()
}

object SpotifyLinkParser {
    private const val MAX_URL_LEN = 512
    private val ID_REGEX = Regex("^[A-Za-z0-9_-]{8,64}$")
    private val INTL_SEGMENT_REGEX = Regex("^intl-[a-zA-Z-]{2,8}$")

    fun parse(raw: String?): SpotifyDeepLink? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        if (trimmed.length > MAX_URL_LEN) return null
        if (trimmed.contains("..")) return null
        if (trimmed.any { it.code < 0x20 || it.isWhitespace() }) return null

        if (trimmed.startsWith("spotify:", ignoreCase = true)) {
            return parseSpotifyScheme(trimmed)
        }
        return parseHttpsOpenSpotify(trimmed)
    }

    private fun parseSpotifyScheme(trimmed: String): SpotifyDeepLink? {
        val parts = trimmed.split(':')
        if (parts.size != 3) return null
        val kind = parts[1].lowercase(Locale.US)
        val id = parts[2].substringBefore('?').substringBefore('#')
        if (!ID_REGEX.matches(id)) return null
        return when (kind) {
            "track" -> SpotifyDeepLink.Track("spotify:track:$id")
            "episode" -> SpotifyDeepLink.Episode("spotify:episode:$id")
            "album" -> SpotifyDeepLink.Album("spotify:album:$id")
            "playlist" -> SpotifyDeepLink.Playlist("spotify:playlist:$id")
            "artist" -> SpotifyDeepLink.Artist("spotify:artist:$id")
            "show" -> SpotifyDeepLink.Show("spotify:show:$id")
            "jam" -> SpotifyDeepLink.Jam("spotify:jam:$id")
            else -> null
        }
    }

    private fun parseHttpsOpenSpotify(trimmed: String): SpotifyDeepLink? {
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (!"https".equals(uri.scheme, ignoreCase = true)) return null
        if (uri.rawUserInfo != null) return null
        val host = uri.host?.lowercase(Locale.US) ?: return null
        if (host != "open.spotify.com") return null
        val port = uri.port
        if (port != -1 && port != 443) return null

        val rawSegments = uri.rawPath.orEmpty()
            .split('/')
            .filter { it.isNotEmpty() }
        if (rawSegments.isEmpty()) return null

        val segments = if (INTL_SEGMENT_REGEX.matches(rawSegments[0])) {
            rawSegments.drop(1)
        } else {
            rawSegments
        }
        if (segments.size < 2) return null

        val kind = segments[0].lowercase(Locale.US)
        val id = segments[1]
        if (!ID_REGEX.matches(id)) return null

        return when (kind) {
            "track" -> SpotifyDeepLink.Track("spotify:track:$id")
            "episode" -> SpotifyDeepLink.Episode("spotify:episode:$id")
            "album" -> SpotifyDeepLink.Album("spotify:album:$id")
            "playlist" -> SpotifyDeepLink.Playlist("spotify:playlist:$id")
            "artist" -> SpotifyDeepLink.Artist("spotify:artist:$id")
            "show" -> SpotifyDeepLink.Show("spotify:show:$id")
            "socialsession" -> SpotifyDeepLink.Jam(trimmed)
            else -> null
        }
    }
}
