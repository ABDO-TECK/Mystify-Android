package com.mystify.android.core

import android.content.Context
import org.json.JSONObject

/**
 * Clamps persisted user volume into `[0f, 1f]`, returning `0.8f` for non-finite values.
 */
fun clampPersistedVolume(volume: Float): Float =
    if (volume.isFinite()) volume.coerceIn(0f, 1f) else PlaybackStateStore.DEFAULT_VOLUME

/**
 * Pure policy governing when a saved playback snapshot should be restored on app launch,
 * cleared offline, or hydrated into an empty native Rust player before running a command.
 */
object PlaybackRestorePolicy {
    const val MAX_RESTORE_AGE_MS: Long = 2L * 60L * 60L * 1000L
    const val MAX_FUTURE_SKEW_MS: Long = 60_000L

    fun isFreshForRestore(
        savedAtMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        maxAgeMs: Long = MAX_RESTORE_AGE_MS,
    ): Boolean {
        if (savedAtMs <= 0L || maxAgeMs <= 0L) return false
        if (savedAtMs > nowMs + MAX_FUTURE_SKEW_MS) return false
        val ageMs = (nowMs - savedAtMs).coerceAtLeast(0L)
        return ageMs <= maxAgeMs
    }

    fun isTrackPlayableOffline(
        trackUri: String,
        offlineTrackUris: Set<String>,
    ): Boolean = trackUri.startsWith("local:") ||
        trackUri.startsWith("spotify:local:") ||
        trackUri in offlineTrackUris

    fun resolveInitialRestoredSnapshot(
        saved: SavedPlaybackState?,
        volume: Float,
        nowMs: Long = System.currentTimeMillis(),
        maxAgeMs: Long = MAX_RESTORE_AGE_MS,
    ): PlayerSnapshot {
        val safeVol = clampPersistedVolume(volume)
        return if (saved != null && isFreshForRestore(saved.savedAtMs, nowMs, maxAgeMs)) {
            saved.toPausedSnapshot(safeVol)
        } else {
            PlayerSnapshot(volume = safeVol)
        }
    }

    fun shouldHydrateNativePlayerBeforeCommand(
        action: String,
        nativeHasTrack: Boolean,
    ): Boolean = !nativeHasTrack && action in setOf("toggle", "play", "next", "previous", "seek")
}

/**
 * Persisted non-sensitive playback state allowing instant restoration of the last played
 * track, playlist context, position, shuffle, and repeat mode across full app restarts
 * and cold-starts from the Home Screen Widget.
 */
data class SavedPlaybackState(
    val track: TrackItem,
    val contextUri: String = "",
    val contextLabel: String = "",
    val positionMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeat: String = "off",
    val savedAtMs: Long = System.currentTimeMillis(),
) {
    fun trackToJson(): String = JSONObject()
        .put("uri", track.uri)
        .put("title", track.title)
        .put("artists", track.artists)
        .put("artist_uri", track.artistUri)
        .put("album", track.album)
        .put("album_uri", track.albumUri)
        .put("duration_ms", track.durationMs)
        .put("art_url", track.artUrl ?: JSONObject.NULL)
        .put("color", track.color ?: JSONObject.NULL)
        .put("playable", track.playable)
        .put("explicit", track.explicit)
        .toString()

    fun toJson(): String = JSONObject()
        .put("track", JSONObject(trackToJson()))
        .put("context_uri", contextUri)
        .put("context_label", contextLabel)
        .put("position_ms", positionMs.coerceAtLeast(0L))
        .put("shuffle", shuffle)
        .put("repeat", repeat)
        .put("saved_at_ms", savedAtMs)
        .toString()

    fun toPausedSnapshot(volume: Float = PlaybackStateStore.DEFAULT_VOLUME): PlayerSnapshot = PlayerSnapshot(
        hasTrack = true,
        nowPlaying = track,
        contextUri = contextUri,
        contextLabel = contextLabel,
        playing = false,
        paused = true,
        audioLoading = false,
        positionMs = positionMs.coerceIn(0L, track.durationMs.coerceAtLeast(positionMs.coerceAtLeast(0L))),
        durationMs = track.durationMs.coerceAtLeast(0L),
        volume = clampPersistedVolume(volume),
        shuffle = shuffle,
        repeat = if (repeat in setOf("off", "context", "track")) repeat else "off",
    )

    companion object {
        fun fromSnapshot(snapshot: PlayerSnapshot, nowMs: Long = System.currentTimeMillis()): SavedPlaybackState? {
            val t = snapshot.nowPlaying ?: return null
            if (!snapshot.hasTrack || t.uri.isBlank()) return null
            val dur = if (t.durationMs > 0L) t.durationMs else snapshot.durationMs.coerceAtLeast(0L)
            return SavedPlaybackState(
                track = t.copy(durationMs = dur),
                contextUri = snapshot.contextUri,
                contextLabel = snapshot.contextLabel,
                positionMs = snapshot.positionMs.coerceIn(0L, dur.coerceAtLeast(snapshot.positionMs.coerceAtLeast(0L))),
                shuffle = snapshot.shuffle,
                repeat = if (snapshot.repeat in setOf("off", "context", "track")) snapshot.repeat else "off",
                savedAtMs = nowMs,
            )
        }

        fun parse(raw: String?): SavedPlaybackState? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val obj = JSONObject(raw)
                val trackObj = obj.optJSONObject("track") ?: return@runCatching null
                val track = TrackItem.fromJson(trackObj)
                if (track.uri.isBlank()) return@runCatching null
                val rep = obj.optString("repeat", "off")
                SavedPlaybackState(
                    track = track,
                    contextUri = obj.optString("context_uri", ""),
                    contextLabel = obj.optString("context_label", ""),
                    positionMs = obj.optLong("position_ms", 0L).coerceAtLeast(0L),
                    shuffle = obj.optBoolean("shuffle", false),
                    repeat = if (rep in setOf("off", "context", "track")) rep else "off",
                    savedAtMs = obj.optLong("saved_at_ms", 0L),
                )
            }.getOrNull()
        }
    }
}

object PlaybackStateStore {
    private const val PREFS_NAME = "mystify_playback_state"
    private const val KEY_STATE_JSON = "last_playback_json"
    private const val KEY_VOLUME = "last_user_volume"
    const val DEFAULT_VOLUME = 0.8f

    @Volatile
    private var lastSavedKey: String = ""
    @Volatile
    private var lastSavedPositionMs: Long = -1L

    fun saveVolume(context: Context, volume: Float) {
        val clamped = clampPersistedVolume(volume)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_VOLUME, clamped)
            .apply()
    }

    fun loadVolume(context: Context): Float {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_VOLUME, DEFAULT_VOLUME)
        return clampPersistedVolume(raw)
    }

    fun shouldPersist(snapshot: PlayerSnapshot): Boolean =
        snapshot.hasTrack && snapshot.nowPlaying != null && snapshot.nowPlaying.uri.isNotBlank()

    fun shouldWriteThrottled(snapshot: PlayerSnapshot, force: Boolean = false): Boolean {
        if (!shouldPersist(snapshot)) return false
        if (force) return true
        val track = snapshot.nowPlaying ?: return false
        val key = "${track.uri}|${snapshot.contextUri}|${snapshot.playing}|${snapshot.shuffle}|${snapshot.repeat}"
        if (key != lastSavedKey) return true
        return kotlin.math.abs(snapshot.positionMs - lastSavedPositionMs) >= 3_000L
    }

    fun save(context: Context, snapshot: PlayerSnapshot, force: Boolean = false) {
        if (!shouldWriteThrottled(snapshot, force)) return
        val state = SavedPlaybackState.fromSnapshot(snapshot) ?: return
        lastSavedKey = "${state.track.uri}|${state.contextUri}|${snapshot.playing}|${state.shuffle}|${state.repeat}"
        lastSavedPositionMs = state.positionMs
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STATE_JSON, state.toJson())
            .apply()
    }

    fun load(context: Context): SavedPlaybackState? {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_STATE_JSON, null)
        return SavedPlaybackState.parse(raw)
    }

    fun loadFresh(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
        maxAgeMs: Long = PlaybackRestorePolicy.MAX_RESTORE_AGE_MS,
    ): SavedPlaybackState? {
        val state = load(context) ?: return null
        if (!PlaybackRestorePolicy.isFreshForRestore(state.savedAtMs, nowMs, maxAgeMs)) {
            clear(context)
            return null
        }
        return state
    }

    fun clear(context: Context) {
        lastSavedKey = ""
        lastSavedPositionMs = -1L
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_STATE_JSON)
            .apply()
    }
}

/**
 * Caches ONLY non-sensitive display profile metadata so the app launches instantaneously
 * into the user's saved session even with zero internet connection.
 * Never stores tokens, keys, or credentials.
 */
object AuthProfileCache {
    private const val PREFS_NAME = "mystify_auth_profile_cache"
    private const val KEY_PROFILE_JSON = "profile_json"

    fun encodeProfile(profile: UserProfileInfo): String = JSONObject()
        .put("uri", profile.uri)
        .put("username", profile.username)
        .put("display_name", profile.displayName)
        .put("avatar_url", profile.avatarUrl ?: JSONObject.NULL)
        .put("product", profile.product)
        .put("country", profile.country)
        .toString()

    fun decodeProfile(raw: String?): UserProfileInfo? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val username = obj.optString("username", "")
            if (username.isBlank()) return@runCatching null
            val display = obj.optString("display_name", username).ifBlank { username }
            UserProfileInfo(
                uri = obj.optString("uri", "spotify:user:$username"),
                username = username,
                displayName = display,
                avatarUrl = if (obj.isNull("avatar_url")) null else obj.optString("avatar_url").takeIf { it.isNotBlank() },
                product = obj.optString("product", ""),
                country = obj.optString("country", ""),
            )
        }.getOrNull()
    }

    fun save(context: Context, profile: UserProfileInfo) {
        if (profile.username.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PROFILE_JSON, encodeProfile(profile))
            .apply()
    }

    fun load(context: Context): UserProfileInfo? {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PROFILE_JSON, null)
        return decodeProfile(raw)
    }

    fun clear(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PROFILE_JSON)
            .apply()
    }
}
