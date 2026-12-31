package com.mystify.android.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import androidx.compose.runtime.compositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pure connectivity evaluation shared by runtime [NetworkMonitor] and unit tests.
 */
fun evaluateNetworkCapabilities(
    hasInternet: Boolean,
    isValidated: Boolean,
    sdkInt: Int = Build.VERSION.SDK_INT,
): Boolean = if (sdkInt >= Build.VERSION_CODES.M) {
    hasInternet && isValidated
} else {
    hasInternet
}

val LocalIsOnline = compositionLocalOf { true }

/**
 * Real-time connectivity monitor using [ConnectivityManager.NetworkCallback] so Mystify:
 * - Instantly switches to true Offline Mode (showing only playable downloaded/local content)
 * - Instantly detects reconnection and refreshes online Home & Library automatically
 */
class NetworkMonitor(context: Context) : AutoCloseable {
    private val appContext = context.applicationContext
    private val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val _isOnline = MutableStateFlow(queryCurrentOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = queryNetworkOnline(network)
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            _isOnline.value = evaluateNetworkCapabilities(
                hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                isValidated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            )
        }

        override fun onLost(network: Network) {
            _isOnline.value = queryCurrentOnline()
        }

        override fun onUnavailable() {
            _isOnline.value = false
        }
    }

    init {
        runCatching {
            cm?.registerDefaultNetworkCallback(callback)
            registered = true
        }
    }

    private fun queryCurrentOnline(): Boolean {
        val manager = cm ?: return true
        val active = manager.activeNetwork ?: return false
        return queryNetworkOnline(active)
    }

    private fun queryNetworkOnline(network: Network): Boolean {
        val caps = cm?.getNetworkCapabilities(network) ?: return false
        return evaluateNetworkCapabilities(
            hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
        )
    }

    override fun close() {
        if (registered) {
            runCatching { cm?.unregisterNetworkCallback(callback) }
            registered = false
        }
    }
}
