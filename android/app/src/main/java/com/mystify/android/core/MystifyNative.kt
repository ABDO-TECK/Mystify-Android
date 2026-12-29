package com.mystify.android.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * JNI gateway to the shared Rust library (`libmystify_android.so`).
 *
 * All blocking network/crypto calls run on [Dispatchers.IO]. Loading is guarded so host JVM
 * unit tests and Compose previews never crash when the Android native `.so` is absent.
 */
object MystifyNative {
    private const val LIBRARY_NAME = "mystify_android"

    val isLoaded: Boolean = try {
        System.loadLibrary(LIBRARY_NAME)
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    } catch (_: SecurityException) {
        false
    }

    @JvmStatic
    private external fun nativeCoreVersion(): String

    @JvmStatic
    private external fun nativeEngineInfoJson(): String

    @JvmStatic
    private external fun nativeInit(
        dataDir: String,
        storageKey: ByteArray,
        timeZone: String,
        acceptLanguage: String,
    ): String

    @JvmStatic
    private external fun nativeRestoreSession(): String

    @JvmStatic
    private external fun nativeStartDeviceLogin(): String

    @JvmStatic
    private external fun nativePollDeviceLogin(deviceCode: String): String

    @JvmStatic
    private external fun nativeLogout(): String

    @JvmStatic
    private external fun nativeGetProxy(): String

    @JvmStatic
    private external fun nativeSetProxy(settingsJson: String): String

    @JvmStatic
    private external fun nativeVerifyPlayPlay(): String

    fun coreVersion(): String? = if (isLoaded) {
        runCatching { nativeCoreVersion() }.getOrNull()
    } else {
        null
    }

    fun engineInfoJson(): String? = if (isLoaded) {
        runCatching { nativeEngineInfoJson() }.getOrNull()
    } else {
        null
    }

    suspend fun init(
        dataDir: String,
        storageKey: ByteArray,
        timeZone: String,
        acceptLanguage: String,
    ): InitResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext InitResult(ok = false, error = "Rust core not loaded")
        runCatching {
            InitResult.parse(nativeInit(dataDir, storageKey, timeZone, acceptLanguage))
        }.getOrElse { InitResult(ok = false, error = it.message ?: "Init failed") }
    }

    suspend fun restoreSession(): RestoreResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext RestoreResult(ok = false, error = "Rust core not loaded")
        runCatching {
            RestoreResult.parse(nativeRestoreSession())
        }.getOrElse { RestoreResult(ok = false, error = it.message ?: "Restore failed") }
    }

    suspend fun startDeviceLogin(): DeviceCodeResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext DeviceCodeResult(ok = false, error = "Rust core not loaded")
        runCatching {
            DeviceCodeResult.parse(nativeStartDeviceLogin())
        }.getOrElse { DeviceCodeResult(ok = false, error = it.message ?: "Device login failed") }
    }

    suspend fun pollDeviceLogin(deviceCode: String): PollResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext PollResult(status = PollStatus.ERROR, error = "Rust core not loaded")
        runCatching {
            PollResult.parse(nativePollDeviceLogin(deviceCode))
        }.getOrElse { PollResult(status = PollStatus.ERROR, retryable = true, error = it.message) }
    }

    suspend fun logout(): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching {
            SimpleResult.parse(nativeLogout())
        }.getOrElse { SimpleResult(ok = false, error = it.message ?: "Logout failed") }
    }

    suspend fun getProxy(): ProxyConfig = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext ProxyConfig()
        runCatching {
            ProxyConfig.parse(nativeGetProxy())
        }.getOrDefault(ProxyConfig())
    }

    suspend fun setProxy(config: ProxyConfig): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching {
            SimpleResult.parse(nativeSetProxy(config.toJson()))
        }.getOrElse { SimpleResult(ok = false, error = it.message ?: "Failed saving proxy") }
    }

    suspend fun verifyPlayPlay(): SimpleResult = withContext(Dispatchers.IO) {
        if (!isLoaded) return@withContext SimpleResult(ok = false, error = "Rust core not loaded")
        runCatching {
            SimpleResult.parse(nativeVerifyPlayPlay(), detailKey = "protocol")
        }.getOrElse { SimpleResult(ok = false, error = it.message ?: "PlayPlay check failed") }
    }
}
