package com.mystify.android

import android.app.Application
import android.content.ComponentCallbacks2
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.mystify.android.core.AppUpdater
import com.mystify.android.core.CrashReporter
import com.mystify.android.core.LocaleHelper
import com.mystify.android.core.clampCoverCacheLimitMb

/**
 * Application entry point configuring crash reporting, temp-file pruning, memory trimming,
 * and a shared Coil image loader backed by a 100 MiB disk cache (`cacheDir/cover_cache`)
 * and 20% heap memory cache tuned for lower battery/RAM footprint.
 */
class MystifyApplication : Application(), ImageLoaderFactory {
    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(base))
    }

    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        AppUpdater.pruneTempFiles(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            runCatching { Coil.imageLoader(this).memoryCache?.clear() }
        }
    }

    override fun newImageLoader(): ImageLoader {
        val prefs = getSharedPreferences("mystify_prefs", MODE_PRIVATE)
        val limitMb = clampCoverCacheLimitMb(prefs.getInt("cover_cache_limit_mb", 100))
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("cover_cache"))
                    .maxSizeBytes(limitMb * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
    }
}
