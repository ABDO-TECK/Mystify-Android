package com.mystify.android.core

import android.content.Context
import com.mystify.android.R

/**
 * Classifies raw Rust/HTTP/network/platform error messages into user-safe categories so
 * Arabic and all other locales never display raw English diagnostic text (especially offline).
 */
enum class UserErrorKind {
    OFFLINE,
    NETWORK,
    AUTH,
    RATE_LIMITED,
    UNAVAILABLE,
    PLAYBACK,
    OUTPUT_DEVICE,
    GENERIC,
}

object LocalizedErrorMapper {
    fun classifyErrorMessage(raw: String?, isOnline: Boolean): UserErrorKind {
        val msg = raw?.trim().orEmpty().lowercase()
        if (!isOnline) {
            // Audio/device errors remain specific even while offline.
            if (msg.contains("keeps disconnecting") || msg.contains("audio output") || msg.contains("output device")) {
                return UserErrorKind.OUTPUT_DEVICE
            }
            if (msg.contains("not signed in") || msg.contains("no saved session") || msg.contains("http 401")) {
                return UserErrorKind.AUTH
            }
            if (msg.contains("not available") || msg.contains("no playable tracks") || msg.contains("http 403")) {
                return UserErrorKind.UNAVAILABLE
            }
            if (msg.contains("decode error") || msg.contains("playback error")) {
                return UserErrorKind.PLAYBACK
            }
            return UserErrorKind.OFFLINE
        }
        if (msg.isEmpty()) return UserErrorKind.GENERIC
        return when {
            msg.contains("429") || msg.contains("rate limit") || msg.contains("too many requests") ->
                UserErrorKind.RATE_LIMITED
            msg.contains("not signed in") || msg.contains("no saved session") || msg.contains("http 401") ||
                msg.contains("unauthorized") || msg.contains("token expired") ||
                msg.contains("session expired") || msg.contains("invalid session") ||
                msg.contains("login required") ->
                UserErrorKind.AUTH
            msg.contains("keeps disconnecting") || msg.contains("audio output") || msg.contains("output device") ||
                msg.contains("aaudio") ->
                UserErrorKind.OUTPUT_DEVICE
            msg.contains("not cached") || msg.contains("cache miss") ||
                msg.contains("not downloaded") || msg.contains("not pinned") ->
                UserErrorKind.UNAVAILABLE
            msg.contains("network error") || msg.contains("error sending request") || msg.contains("dns") ||
                msg.contains("unable to resolve host") || msg.contains("no address associated") ||
                msg.contains("failed to connect") || msg.contains("cannot connect") ||
                msg.contains("connect failed") || msg.contains("network is unreachable") ||
                msg.contains("software caused connection abort") || msg.contains("socket closed") ||
                msg.contains("unexpected end of stream") || msg.contains("handshake") ||
                msg.contains("certificate") || msg.contains("ssl") || msg.contains("tls") ||
                msg.contains("not connected") || msg.contains("no network") ||
                msg.contains("update check failed") ||
                msg.contains("timed out") || msg.contains("timeout") || msg.contains("connection reset") ||
                msg.contains("connection refused") || msg.contains("connection aborted") ||
                msg.contains("broken pipe") || msg.contains("unreachable") || msg.contains("failed to lookup") ||
                msg.contains("eof while parsing") || msg.contains("http 502") || msg.contains("http 503") ||
                msg.contains("http 504") || msg.contains("offline") || msg.contains("no internet") ->
                UserErrorKind.NETWORK
            msg.contains("http 403") || msg.contains("http 404") || msg.contains("not available") ||
                msg.contains("no playable tracks") || msg.contains("unavailable") || msg.contains("restricted") ->
                UserErrorKind.UNAVAILABLE
            msg.contains("playback error") || msg.contains("decode error") || msg.contains("unrecognized cached audio") ||
                msg.contains("stream") || msg.contains("playback failed") ->
                UserErrorKind.PLAYBACK
            else -> UserErrorKind.GENERIC
        }
    }

    fun localizeError(context: Context, raw: String?, isOnline: Boolean): String {
        val kind = classifyErrorMessage(raw, isOnline)
        return when (kind) {
            UserErrorKind.OFFLINE -> context.getString(R.string.error_offline_unavailable)
            UserErrorKind.NETWORK -> context.getString(R.string.error_network_slow)
            UserErrorKind.AUTH -> context.getString(R.string.error_auth_required)
            UserErrorKind.RATE_LIMITED -> context.getString(R.string.error_rate_limited)
            UserErrorKind.UNAVAILABLE -> context.getString(R.string.track_unavailable)
            UserErrorKind.PLAYBACK -> context.getString(R.string.error_playback_retry)
            UserErrorKind.OUTPUT_DEVICE -> context.getString(R.string.error_output_reconnecting)
            // Never leak raw English backend/exception text in Arabic or any other locale.
            UserErrorKind.GENERIC -> context.getString(R.string.error_generic_retry)
        }
    }
}
