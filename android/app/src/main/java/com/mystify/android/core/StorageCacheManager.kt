package com.mystify.android.core

import android.content.Context
import coil.Coil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

val COVER_CACHE_LIMIT_OPTIONS_MB: List<Int> = listOf(50, 100, 250, 500)

fun clampCoverCacheLimitMb(mb: Int): Int =
    when {
        mb <= 0 -> 100
        else -> mb.coerceIn(50, 500)
    }

/**
 * Storage & Cache breakdown matching upstream Mystify v0.10.0 Settings -> System.
 */
data class StorageBreakdown(
    val audioBytes: Long = 0L,
    val coverBytes: Long = 0L,
    val pageBytes: Long = 0L,
    val downloadsBytes: Long = 0L,
    val historyBytes: Long = 0L,
) {
    val totalCacheBytes: Long
        get() = (audioBytes + coverBytes + pageBytes).coerceAtLeast(0L)

    val totalBytes: Long
        get() = (totalCacheBytes + downloadsBytes + historyBytes).coerceAtLeast(0L)
}

private fun isSymbolicLinkSafe(file: File): Boolean =
    runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)

private fun isContainedIn(rootCanonical: File, candidate: File): Boolean {
    val candCanonical = runCatching { candidate.canonicalFile }.getOrNull() ?: return false
    val rootPath = rootCanonical.path
    val candPath = candCanonical.path
    return candPath == rootPath || candPath.startsWith(rootPath + File.separator)
}

private fun dirSizeSafe(dir: File, skipSubdirName: String? = null): Long {
    if (!dir.exists() || !dir.isDirectory || isSymbolicLinkSafe(dir)) return 0L
    val rootCanonical = runCatching { dir.canonicalFile }.getOrNull() ?: return 0L
    var total = 0L
    val stack = ArrayDeque<File>()
    stack.add(dir)
    while (stack.isNotEmpty()) {
        val current = stack.removeLast()
        val children = current.listFiles() ?: continue
        for (child in children) {
            if (isSymbolicLinkSafe(child)) continue
            if (!isContainedIn(rootCanonical, child)) continue
            if (child.isDirectory) {
                if (skipSubdirName != null && child.name == skipSubdirName && current == dir) {
                    continue
                }
                stack.add(child)
            } else if (child.isFile) {
                total += child.length().coerceAtLeast(0L)
            }
        }
    }
    return total
}

private fun clearDirContentsSafe(dir: File, skipSubdirName: String? = null): Long {
    if (!dir.exists() || !dir.isDirectory || isSymbolicLinkSafe(dir)) return 0L
    val rootCanonical = runCatching { dir.canonicalFile }.getOrNull() ?: return 0L
    var freed = 0L
    val children = dir.listFiles() ?: return 0L
    for (child in children) {
        if (skipSubdirName != null && child.name == skipSubdirName) continue
        if (isSymbolicLinkSafe(child)) continue
        if (!isContainedIn(rootCanonical, child)) continue
        if (child.isDirectory) {
            freed += clearDirContentsSafe(child, skipSubdirName = null)
            runCatching { child.delete() }
        } else if (child.isFile) {
            val size = child.length().coerceAtLeast(0L)
            if (runCatching { child.delete() }.getOrDefault(false)) {
                freed += size
            }
        }
    }
    return freed
}

/**
 * Pure filesystem breakdown calculator separating temporary caches from read-only user data.
 */
fun computeStorageBreakdown(filesDir: File, cacheDir: File): StorageBreakdown {
    val audioDir = File(filesDir, "cache/audio")
    val pinnedDir = File(audioDir, "pinned")
    val coverDir = File(cacheDir, "cover_cache")
    val pageDir = File(filesDir, "cache/pages")
    val downloadsJson = File(filesDir, "downloads.json")
    val historyJson = File(filesDir, "listening_history.json")

    val audioBytes = dirSizeSafe(audioDir, skipSubdirName = "pinned")
    val coverBytes = dirSizeSafe(coverDir)
    val pageBytes = dirSizeSafe(pageDir)
    val downloadsBytes = dirSizeSafe(pinnedDir) +
        (if (downloadsJson.isFile && !isSymbolicLinkSafe(downloadsJson)) downloadsJson.length().coerceAtLeast(0L) else 0L)
    val historyBytes = if (historyJson.isFile && !isSymbolicLinkSafe(historyJson)) {
        historyJson.length().coerceAtLeast(0L)
    } else {
        0L
    }
    return StorageBreakdown(
        audioBytes = audioBytes,
        coverBytes = coverBytes,
        pageBytes = pageBytes,
        downloadsBytes = downloadsBytes,
        historyBytes = historyBytes,
    )
}

/** Clears non-pinned streaming audio files while preserving offline downloads in `pinned/`. */
fun clearAudioStreamCache(filesDir: File): Long =
    clearDirContentsSafe(File(filesDir, "cache/audio"), skipSubdirName = "pinned")

/** Clears artwork disk cache directory under `cacheDir/cover_cache`. */
fun clearCoverDiskCache(cacheDir: File): Long =
    clearDirContentsSafe(File(cacheDir, "cover_cache"))

/** Clears cached catalog pages under `filesDir/cache/pages`. */
fun clearPageDiskCache(filesDir: File): Long =
    clearDirContentsSafe(File(filesDir, "cache/pages"))

object StorageCacheManager {
    suspend fun breakdown(context: Context): StorageBreakdown = withContext(Dispatchers.IO) {
        computeStorageBreakdown(context.filesDir, context.cacheDir)
    }

    suspend fun clearAudio(context: Context): Long = withContext(Dispatchers.IO) {
        clearAudioStreamCache(context.filesDir)
    }

    suspend fun clearCovers(context: Context): Long = withContext(Dispatchers.IO) {
        runCatching {
            val loader = Coil.imageLoader(context)
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        }
        clearCoverDiskCache(context.cacheDir)
    }

    suspend fun clearPages(context: Context): Long = withContext(Dispatchers.IO) {
        clearPageDiskCache(context.filesDir)
    }
}
