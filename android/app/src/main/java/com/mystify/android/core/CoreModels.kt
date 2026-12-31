package com.mystify.android.core

import androidx.compose.runtime.Immutable
import com.mystify.android.R
import org.json.JSONObject
import kotlin.math.roundToInt

data class InitResult(
    val ok: Boolean,
    val hasSavedSession: Boolean = false,
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): InitResult = runCatching {
            val obj = JSONObject(raw)
            InitResult(
                ok = obj.optBoolean("ok", false),
                hasSavedSession = obj.optBoolean("has_saved_session", false),
                error = obj.optString("error").takeIf { it.isNotEmpty() },
            )
        }.getOrElse { InitResult(ok = false, error = it.message ?: "Invalid init response") }
    }
}

data class UserProfileInfo(
    val uri: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val product: String = "",
    val country: String = "",
) {
    companion object {
        fun fromEnvelope(obj: JSONObject): UserProfileInfo? {
            val profile = obj.optJSONObject("profile") ?: return null
            val username = profile.optString("username", "")
            val display = profile.optString("display_name", username).ifEmpty { username }
            return UserProfileInfo(
                uri = profile.optString("uri", ""),
                username = username,
                displayName = display,
                avatarUrl = if (profile.isNull("avatar_url")) null else profile.optString("avatar_url").takeIf { it.isNotEmpty() },
                product = obj.optString("product", ""),
                country = obj.optString("country", ""),
            )
        }
    }
}

data class RestoreResult(
    val ok: Boolean,
    val profile: UserProfileInfo? = null,
    val error: String? = null,
    val retryable: Boolean = false,
    val hasSavedSession: Boolean = false,
) {
    companion object {
        fun parse(raw: String): RestoreResult = runCatching {
            val obj = JSONObject(raw)
            val ok = obj.optBoolean("ok", false)
            RestoreResult(
                ok = ok,
                profile = if (ok) UserProfileInfo.fromEnvelope(obj) else null,
                error = obj.optString("error").takeIf { it.isNotEmpty() },
                retryable = obj.optBoolean("retryable", false),
                hasSavedSession = obj.optBoolean("has_saved_session", false),
            )
        }.getOrElse { RestoreResult(ok = false, error = it.message ?: "Invalid restore response") }
    }
}

data class DeviceCodeResult(
    val ok: Boolean,
    val deviceCode: String = "",
    val userCode: String = "",
    val verificationUri: String = "https://spotify.com/pair",
    val verificationUriComplete: String = "",
    val expiresIn: Long = 300,
    val interval: Long = 5,
    val error: String? = null,
) {
    val openUrl: String
        get() = verificationUriComplete.ifEmpty { verificationUri }

    companion object {
        fun parse(raw: String): DeviceCodeResult = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching DeviceCodeResult(
                    ok = false,
                    error = obj.optString("error").ifEmpty { "Failed starting device login" },
                )
            }
            DeviceCodeResult(
                ok = true,
                deviceCode = obj.optString("device_code", ""),
                userCode = obj.optString("user_code", ""),
                verificationUri = obj.optString("verification_uri", "https://spotify.com/pair"),
                verificationUriComplete = obj.optString("verification_uri_complete", ""),
                expiresIn = obj.optLong("expires_in", 300).coerceIn(30, 3600),
                interval = obj.optLong("interval", 5).coerceIn(1, 60),
            )
        }.getOrElse { DeviceCodeResult(ok = false, error = it.message ?: "Invalid device code response") }
    }
}

enum class PollStatus {
    PENDING,
    SLOW_DOWN,
    EXPIRED,
    DENIED,
    APPROVED,
    ERROR,
}

data class PollResult(
    val status: PollStatus,
    val profile: UserProfileInfo? = null,
    val retryable: Boolean = false,
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): PollResult = runCatching {
            val obj = JSONObject(raw)
            val status = when (obj.optString("status", "error")) {
                "pending" -> PollStatus.PENDING
                "slow_down" -> PollStatus.SLOW_DOWN
                "expired" -> PollStatus.EXPIRED
                "denied" -> PollStatus.DENIED
                "approved" -> PollStatus.APPROVED
                else -> PollStatus.ERROR
            }
            PollResult(
                status = status,
                profile = if (status == PollStatus.APPROVED) UserProfileInfo.fromEnvelope(obj) else null,
                retryable = obj.optBoolean("retryable", false),
                error = obj.optString("error").takeIf { it.isNotEmpty() },
            )
        }.getOrElse { PollResult(status = PollStatus.ERROR, error = it.message ?: "Invalid poll response") }
    }
}

enum class ProxyMode(val wireValue: String, val label: String) {
    AUTO("auto", "Auto"),
    OFF("off", "No proxy"),
    HTTP("http", "HTTP"),
    SOCKS4("socks4", "SOCKS4"),
    SOCKS5("socks5", "SOCKS5");

    val isManual: Boolean
        get() = this != AUTO && this != OFF

    val hasLogin: Boolean
        get() = this == HTTP || this == SOCKS5

    companion object {
        fun fromWire(value: String?): ProxyMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: AUTO
    }
}

data class ProxyConfig(
    val mode: ProxyMode = ProxyMode.AUTO,
    val host: String = "",
    val port: Int = 0,
    val username: String = "",
    val password: String = "",
) {
    val isReady: Boolean
        get() = !mode.isManual || (host.isNotBlank() && port in 1..65535)

    fun toJson(): String = JSONObject()
        .put("mode", mode.wireValue)
        .put("host", host.trim())
        .put("port", port.coerceIn(0, 65535))
        .put("username", username)
        .put("password", password)
        .toString()

    companion object {
        fun parse(raw: String): ProxyConfig = runCatching {
            val obj = JSONObject(raw)
            ProxyConfig(
                mode = ProxyMode.fromWire(obj.optString("mode", "auto")),
                host = obj.optString("host", ""),
                port = obj.optInt("port", 0),
                username = obj.optString("username", ""),
                password = obj.optString("password", ""),
            )
        }.getOrDefault(ProxyConfig())
    }
}

data class SimpleResult(
    val ok: Boolean,
    val detail: String? = null,
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String, detailKey: String? = null): SimpleResult = runCatching {
            val obj = JSONObject(raw)
            SimpleResult(
                ok = obj.optBoolean("ok", false),
                detail = detailKey?.let { key -> obj.optString(key).takeIf { it.isNotEmpty() } },
                error = obj.optString("error").takeIf { it.isNotEmpty() },
            )
        }.getOrElse { SimpleResult(ok = false, error = it.message ?: "Invalid response") }
    }
}

enum class AudioQualityOption(
    val index: Int,
    val label: String,
    val detail: String,
    val labelRes: Int,
    val detailRes: Int,
) {
    AUTO(0, "Automatic", "Adapts quality to your connection", R.string.quality_auto, R.string.quality_auto_detail),
    LOW(1, "Low", "24 kbps", R.string.quality_low, R.string.quality_low_detail),
    NORMAL(2, "Normal", "96 kbps", R.string.quality_normal, R.string.quality_normal_detail),
    HIGH(3, "High", "160 kbps", R.string.quality_high, R.string.quality_high_detail),
    VERY_HIGH(4, "Very High", "320 kbps", R.string.quality_very_high, R.string.quality_very_high_detail),
    LOSSLESS(5, "Lossless", "Up to 24-bit FLAC", R.string.quality_lossless, R.string.quality_lossless_detail);

    companion object {
        fun fromIndex(index: Int): AudioQualityOption =
            entries.firstOrNull { it.index == index } ?: AUTO
    }
}

@Immutable
data class TrackItem(
    val uri: String,
    val title: String,
    val artists: String,
    val artistUri: String = "",
    val album: String = "",
    val albumUri: String = "",
    val durationMs: Long = 0L,
    val artUrl: String? = null,
    val color: Int? = null,
    val playable: Boolean = true,
    val explicit: Boolean = false,
    val uid: String? = null,
) {
    companion object {
        fun fromJson(obj: JSONObject): TrackItem = TrackItem(
            uri = obj.optString("uri", ""),
            title = obj.optString("title", ""),
            artists = obj.optString("artists", ""),
            artistUri = obj.optString("artist_uri", ""),
            album = obj.optString("album", ""),
            albumUri = obj.optString("album_uri", ""),
            durationMs = obj.optLong("duration_ms", 0L),
            artUrl = if (obj.isNull("art_url")) null else obj.optString("art_url").takeIf { it.isNotEmpty() },
            color = if (obj.has("color") && !obj.isNull("color")) obj.optInt("color") else null,
            playable = obj.optBoolean("playable", true),
            explicit = obj.optBoolean("explicit", false),
            uid = if (obj.has("uid") && !obj.isNull("uid")) obj.optString("uid").takeIf { it.isNotEmpty() } else null,
        )
    }
}

data class UpcomingTrack(
    val index: Int,
    val source: String,
    val track: TrackItem,
)

@Immutable
data class PlayerSnapshot(
    val hasTrack: Boolean = false,
    val nowPlaying: TrackItem? = null,
    val contextUri: String = "",
    val contextLabel: String = "",
    val playing: Boolean = false,
    val paused: Boolean = false,
    val audioLoading: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 0.8f,
    val shuffle: Boolean = false,
    val repeat: String = "off",
    val formatLabel: String = "",
    val sampleRate: Int = 0,
    val audioBackend: String = "",
    val error: String? = null,
    val canUndo: Boolean = false,
    val playbackGeneration: Long = 0L,
    val upcoming: List<UpcomingTrack> = emptyList(),
    val remoteActive: Boolean = false,
    val remoteDeviceId: String = "",
    val remoteDeviceName: String = "",
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    companion object {
        fun parse(raw: String): PlayerSnapshot = runCatching {
            val obj = JSONObject(raw)
            val nowObj = obj.optJSONObject("now_playing")
            val upcomingArr = obj.optJSONArray("upcoming")
            val upcoming = buildList {
                if (upcomingArr != null) {
                    for (i in 0 until upcomingArr.length()) {
                        val item = upcomingArr.optJSONObject(i) ?: continue
                        val trackObj = item.optJSONObject("track") ?: continue
                        add(
                            UpcomingTrack(
                                index = item.optInt("index", i),
                                source = item.optString("source", "context"),
                                track = TrackItem.fromJson(trackObj),
                            )
                        )
                    }
                }
            }
            PlayerSnapshot(
                hasTrack = obj.optBoolean("has_track", false) && nowObj != null,
                nowPlaying = nowObj?.let(TrackItem::fromJson),
                contextUri = obj.optString("context_uri", ""),
                contextLabel = obj.optString("context_label", ""),
                playing = obj.optBoolean("playing", false),
                paused = obj.optBoolean("paused", false),
                audioLoading = obj.optBoolean("audio_loading", false),
                positionMs = obj.optLong("position_ms", 0L),
                durationMs = obj.optLong("duration_ms", 0L),
                volume = obj.optDouble("volume", 0.8).toFloat().coerceIn(0f, 1f),
                shuffle = obj.optBoolean("shuffle", false),
                repeat = obj.optString("repeat", "off"),
                formatLabel = obj.optString("format_label", ""),
                sampleRate = obj.optInt("sample_rate", 0),
                audioBackend = obj.optString("audio_backend", ""),
                error = if (obj.isNull("error")) null else obj.optString("error").takeIf { it.isNotEmpty() },
                canUndo = obj.optBoolean("can_undo", false),
                playbackGeneration = obj.optLong("playback_generation", 0L),
                upcoming = upcoming,
                remoteActive = obj.optBoolean("remote_active", false),
                remoteDeviceId = obj.optString("remote_device_id", ""),
                remoteDeviceName = obj.optString("remote_device_name", ""),
            )
        }.getOrDefault(PlayerSnapshot())
    }
}

data class LikedTracksResult(
    val ok: Boolean,
    val total: Int = 0,
    val tracks: List<TrackItem> = emptyList(),
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): LikedTracksResult = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching LikedTracksResult(
                    ok = false,
                    error = obj.optString("error").ifEmpty { "Failed loading Liked Songs" },
                )
            }
            val arr = obj.optJSONArray("tracks")
            val tracks = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val t = arr.optJSONObject(i) ?: continue
                        add(TrackItem.fromJson(t))
                    }
                }
            }
            LikedTracksResult(
                ok = true,
                total = obj.optInt("total", tracks.size),
                tracks = tracks,
            )
        }.getOrElse { LikedTracksResult(ok = false, error = it.message ?: "Invalid liked tracks response") }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L)) / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}

/**
 * Pure optimistic state transition matching `mystify-android`'s `nativePlayerCommand`
 * so transport buttons flip instantaneously before the next snapshot round-trip.
 */
fun applyOptimisticPlayerCommand(
    snapshot: PlayerSnapshot,
    action: String,
    value: Long = 0L,
): PlayerSnapshot = when (action) {
    "toggle" -> if (!snapshot.hasTrack) snapshot else {
        val nextPlaying = !snapshot.playing
        snapshot.copy(playing = nextPlaying, paused = !nextPlaying)
    }
    "play" -> if (!snapshot.hasTrack) snapshot else snapshot.copy(playing = true, paused = false)
    "pause" -> if (!snapshot.hasTrack) snapshot else snapshot.copy(playing = false, paused = true)
    "toggle_shuffle" -> snapshot.copy(shuffle = !snapshot.shuffle)
    "cycle_repeat" -> {
        val next = when (snapshot.repeat) {
            "off" -> "context"
            "context" -> "track"
            else -> "off"
        }
        snapshot.copy(repeat = next)
    }
    "seek" -> snapshot.copy(
        positionMs = value.coerceIn(0L, snapshot.durationMs.coerceAtLeast(0L)),
    )
    "volume" -> snapshot.copy(
        volume = (value.toFloat() / 1000f).coerceIn(0f, 1f),
    )
    "next", "previous" -> if (!snapshot.hasTrack) snapshot else snapshot.copy(audioLoading = true)
    else -> snapshot
}

/**
 * Computes remaining download percentage (0..100) consistently across the circular
 * download ring, inline banner, and 3-dot collection menu sheet.
 */
fun computeRemainingDownloadPercent(done: Int, total: Int, fraction: Float): Int {
    val f = when {
        total > 0 -> (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        fraction.isFinite() -> fraction.coerceIn(0f, 1f)
        else -> 0f
    }
    return ((1f - f) * 100f).roundToInt().coerceIn(0, 100)
}

/**
 * Computes forward download completion percentage counting **upward `0% → 100%`**.
 */
fun computeDownloadCompletedPercent(done: Int, total: Int, fraction: Float): Int {
    val f = when {
        total > 0 -> (done.coerceIn(0, total).toFloat() / total.toFloat()).coerceIn(0f, 1f)
        fraction.isFinite() -> fraction.coerceIn(0f, 1f)
        else -> 0f
    }
    return (f * 100f).roundToInt().coerceIn(0, 100)
}
