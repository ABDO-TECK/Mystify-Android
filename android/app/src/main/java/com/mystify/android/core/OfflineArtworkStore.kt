package com.mystify.android.core

import android.content.Context
import coil.intercept.Interceptor
import coil.request.ImageResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Persistent offline artwork storage under `filesDir/offline_art/<sha256>.img`.
 * Survives full offline restarts and temporary `cacheDir` clears so downloaded
 * playlists (including Liked Songs) keep their cover artwork everywhere offline.
 */
object OfflineArtworkStore {
    private const val DIR_NAME = "offline_art"
    private const val MAX_URL_LEN = 2048
    private const val MAX_ART_BYTES = 2 * 1024 * 1024
    private const val CONNECT_TIMEOUT_MS = 5000
    private const val READ_TIMEOUT_MS = 8000

    /**
     * Pure deterministic filename mapper: accepts only `https://` URLs within length limits
     * and returns a lowercase SHA-256 hex digest with `.img` suffix (zero path traversal risk).
     */
    fun artFileNameForUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://") || trimmed.length > MAX_URL_LEN) return null
        val digest = MessageDigest.getInstance("SHA-256").digest(trimmed.toByteArray(Charsets.UTF_8))
        val hex = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xFF
            hex.append(HEX_CHARS[v ushr 4])
            hex.append(HEX_CHARS[v and 0x0F])
        }
        hex.append(".img")
        return hex.toString()
    }

    private fun storeDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_NAME)

    fun fileForUrl(context: Context, url: String?): File? {
        val name = artFileNameForUrl(url) ?: return null
        val file = File(storeDir(context), name)
        return if (file.isFile && file.length() > 0L) file else null
    }

    fun prefetchUrl(context: Context, url: String): Boolean {
        val name = artFileNameForUrl(url) ?: return false
        val dir = storeDir(context)
        if (!dir.exists() && !dir.mkdirs()) return false
        val target = File(dir, name)
        if (target.isFile && target.length() > 0L) return true
        val tmp = File(dir, "$name.tmp")

        return runCatching {
            val conn = (URL(url.trim()).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("Accept", "image/webp,image/png,image/jpeg,*/*;q=0.5")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching false
                val bytes = conn.inputStream.use { stream ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val n = stream.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_ART_BYTES) return@use null
                        out.write(buf, 0, n)
                    }
                    out.toByteArray()
                } ?: return@runCatching false
                if (bytes.isEmpty()) return@runCatching false
                tmp.writeBytes(bytes)
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    target.writeBytes(bytes)
                    tmp.delete()
                }
                true
            } finally {
                conn.disconnect()
            }
        }.getOrElse {
            runCatching { tmp.delete() }
            false
        }
    }

    suspend fun prefetchUrls(context: Context, urls: Collection<String>): Int = withContext(Dispatchers.IO) {
        val unique = urls
            .asSequence()
            .map { it.trim() }
            .filter { artFileNameForUrl(it) != null }
            .distinct()
            .toList()
        var saved = 0
        val appContext = context.applicationContext
        for (url in unique) {
            if (prefetchUrl(appContext, url)) saved++
        }
        saved
    }

    fun pruneOrphans(context: Context, retainedUrls: Collection<String>): Int {
        val dir = storeDir(context)
        if (!dir.isDirectory) return 0
        val retainedNames = retainedUrls.mapNotNull { artFileNameForUrl(it) }.toSet()
        var deleted = 0
        val files = dir.listFiles() ?: return 0
        for (f in files) {
            if (!f.isFile) continue
            val isStaleTmp = f.name.endsWith(".tmp")
            val isOrphanImg = f.name.endsWith(".img") && f.name !in retainedNames
            if (isStaleTmp || isOrphanImg) {
                if (runCatching { f.delete() }.getOrDefault(false)) deleted++
            }
        }
        return deleted
    }

    private const val HEX_CHARS = "0123456789abcdef"
}

/**
 * Coil interceptor that transparently serves persisted offline cover artwork from
 * `filesDir/offline_art/` before touching memory/disk cache or the network.
 */
class OfflineArtworkCoilInterceptor(
    private val context: Context,
) : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val data = chain.request.data
        if (data is String && data.startsWith("https://")) {
            val localFile = OfflineArtworkStore.fileForUrl(context, data)
            if (localFile != null) {
                val localRequest = chain.request.newBuilder()
                    .data(localFile)
                    .build()
                return chain.proceed(localRequest)
            }
        }
        return chain.proceed(chain.request)
    }
}
