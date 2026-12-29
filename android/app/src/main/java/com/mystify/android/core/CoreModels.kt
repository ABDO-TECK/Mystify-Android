package com.mystify.android.core

import org.json.JSONObject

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
