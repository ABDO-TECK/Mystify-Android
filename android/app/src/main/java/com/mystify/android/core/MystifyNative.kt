package com.mystify.android.core

/**
 * JNI gateway to the shared Rust library (`libmystify_android.so`).
 *
 * Loading is guarded so host JVM unit tests and preview environments never crash when the
 * Android native `.so` is absent.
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
}
