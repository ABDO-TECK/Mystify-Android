package com.mystify.android

import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.mystify.android.core.AppUpdater
import com.mystify.android.core.CrashReporter
import com.mystify.android.core.LocaleHelper
import com.mystify.android.core.OfflineArtworkCoilInterceptor
import com.mystify.android.core.clampCoverCacheLimitMb
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Computes a RAM-safe Coil memory cache fraction so low-RAM / older phones never hit OOM
 * or GC thrash while scrolling image-heavy feeds.
 */
fun computeCoilMemoryCachePercent(isLowRamDevice: Boolean, maxHeapMb: Long): Double = when {
    isLowRamDevice || maxHeapMb <= 256L -> 0.12
    maxHeapMb <= 512L -> 0.15
    else -> 0.18
}

/**
 * Application entry point configuring crash reporting, background temp-file pruning,
 * locale persistence across Car Mode / telephony configuration changes, memory trimming,
 * and a self-healing Coil image loader tuned for weak cellular networks.
 */
class MystifyApplication : Application(), ImageLoaderFactory {
    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(base))
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        LocaleHelper.applyLocaleToApplication(this)
    }

    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        Thread({
            runCatching { AppUpdater.pruneTempFiles(this) }
        }, "mystify-prune-tmp").apply {
            isDaemon = true
            start()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            runCatching { Coil.imageLoader(this).memoryCache?.clear() }
        }
    }

    private fun buildSafeCoverDiskCache(coverDir: File, maxBytes: Long): DiskCache? {
        runCatching {
            return DiskCache.Builder()
                .directory(coverDir)
                .maxSizeBytes(maxBytes)
                .build()
        }
        // Journal corruption after an abrupt OOM/call kill: reset cache directory cleanly.
        runCatching { coverDir.deleteRecursively() }
        return runCatching {
            DiskCache.Builder()
                .directory(coverDir)
                .maxSizeBytes(maxBytes)
                .build()
        }.getOrNull()
    }

    override fun newImageLoader(): ImageLoader {
        // Read from mystify_ui_prefs (matching SettingsHubScreen), falling back to legacy mystify_prefs.
        val uiPrefs = getSharedPreferences("mystify_ui_prefs", MODE_PRIVATE)
        val legacyPrefs = getSharedPreferences("mystify_prefs", MODE_PRIVATE)
        val rawLimit = if (uiPrefs.contains("cover_cache_limit_mb")) {
            uiPrefs.getInt("cover_cache_limit_mb", 100)
        } else {
            legacyPrefs.getInt("cover_cache_limit_mb", 100)
        }
        val limitMb = clampCoverCacheLimitMb(rawLimit)
        val am = getSystemService(ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = am?.isLowRamDevice == true
        val maxHeapMb = (Runtime.getRuntime().maxMemory() / (1024L * 1024L)).coerceAtLeast(128L)
        val memCachePercent = computeCoilMemoryCachePercent(isLowRam, maxHeapMb)
        val coverDir = cacheDir.resolve("cover_cache")
        val httpClient = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(httpClient)
            .components {
                add(OfflineArtworkCoilInterceptor(this@MystifyApplication))
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(memCachePercent)
                    .build()
            }
            .diskCache { buildSafeCoverDiskCache(coverDir, limitMb * 1024L * 1024L) }
            .allowRgb565(true)
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
    }
}
