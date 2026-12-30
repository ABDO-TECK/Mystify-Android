package com.mystify.android.core

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI
import java.util.Locale

data class ArtworkFormat(
    val extension: String,
    val mimeType: String,
)

private const val MAX_ARTWORK_BYTES = 15 * 1024 * 1024 // 15 MiB
private const val ARTWORK_TIMEOUT_MS = 10_000

/**
 * Validates that [rawUrl] is a strict HTTPS URL without user-info, localhost, or private IP literals.
 */
fun validateArtworkUrl(rawUrl: String): Result<URI> = runCatching {
    val trimmed = rawUrl.trim()
    require(trimmed.isNotEmpty()) { "Empty artwork URL" }
    val uri = URI(trimmed)
    require(uri.scheme.equals("https", ignoreCase = true)) { "Only HTTPS artwork URLs are allowed" }
    require(uri.rawUserInfo.isNullOrEmpty()) { "URL userInfo is not allowed" }
    val host = uri.host?.lowercase(Locale.US)?.trim().orEmpty()
    require(host.isNotEmpty()) { "Missing host" }
    require(host != "localhost" && !host.endsWith(".localhost") && !host.endsWith(".local")) {
        "Local hosts are not allowed"
    }
    require(!isPrivateOrLoopbackLiteral(host)) { "Private or loopback addresses are not allowed" }
    uri
}

private fun isPrivateOrLoopbackLiteral(host: String): Boolean {
    val clean = host.removePrefix("[").removeSuffix("]")
    val looksIpv4 = clean.all { it.isDigit() || it == '.' }
    val looksIpv6 = clean.contains(':')
    if (!looksIpv4 && !looksIpv6) return false
    return runCatching {
        val addr = InetAddress.getByName(clean)
        addr.isLoopbackAddress ||
            addr.isAnyLocalAddress ||
            addr.isLinkLocalAddress ||
            addr.isSiteLocalAddress ||
            addr.isMulticastAddress
    }.getOrDefault(true)
}

/**
 * Detects JPEG, PNG, or WEBP strictly from file header magic bytes.
 */
fun detectArtworkFormat(bytes: ByteArray): ArtworkFormat? {
    if (bytes.size >= 3 &&
        bytes[0] == 0xFF.toByte() &&
        bytes[1] == 0xD8.toByte() &&
        bytes[2] == 0xFF.toByte()
    ) {
        return ArtworkFormat(extension = "jpg", mimeType = "image/jpeg")
    }
    if (bytes.size >= 8 &&
        bytes[0] == 0x89.toByte() &&
        bytes[1] == 0x50.toByte() &&
        bytes[2] == 0x4E.toByte() &&
        bytes[3] == 0x47.toByte() &&
        bytes[4] == 0x0D.toByte() &&
        bytes[5] == 0x0A.toByte() &&
        bytes[6] == 0x1A.toByte() &&
        bytes[7] == 0x0A.toByte()
    ) {
        return ArtworkFormat(extension = "png", mimeType = "image/png")
    }
    if (bytes.size >= 12 &&
        bytes[0] == 'R'.code.toByte() &&
        bytes[1] == 'I'.code.toByte() &&
        bytes[2] == 'F'.code.toByte() &&
        bytes[3] == 'F'.code.toByte() &&
        bytes[8] == 'W'.code.toByte() &&
        bytes[9] == 'E'.code.toByte() &&
        bytes[10] == 'B'.code.toByte() &&
        bytes[11] == 'P'.code.toByte()
    ) {
        return ArtworkFormat(extension = "webp", mimeType = "image/webp")
    }
    return null
}

/**
 * Sanitizes a track/album title into a safe base filename without path separators or control chars.
 */
fun sanitizeArtworkFilename(title: String, ext: String): String {
    val safeExt = ext.lowercase(Locale.US).filter { it in 'a'..'z' || it in '0'..'9' }.ifEmpty { "jpg" }
    val stem = title
        .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+"), "_")
        .replace(Regex("\\s+"), "_")
        .trim('_', '.', ' ')
        .take(64)
        .ifEmpty { "mystify_artwork" }
    return "mystify_${stem}.$safeExt"
}

object ArtworkDownloader {
    suspend fun saveArtwork(
        context: Context,
        rawUrl: String,
        title: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = validateArtworkUrl(rawUrl).getOrThrow()
            val conn = (uri.toURL().openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = ARTWORK_TIMEOUT_MS
                readTimeout = ARTWORK_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", "image/webp,image/png,image/jpeg,*/*;q=0.5")
            }
            val bytes = try {
                conn.connect()
                val code = conn.responseCode
                check(code in 200..299) { "Could not fetch artwork ($code)" }
                val finalUrl = conn.url?.toString().orEmpty()
                if (finalUrl.isNotEmpty()) {
                    validateArtworkUrl(finalUrl).getOrThrow()
                }
                val contentLength = conn.contentLengthLong
                check(contentLength <= MAX_ARTWORK_BYTES) { "Artwork is too large" }
                conn.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        total += n
                        check(total <= MAX_ARTWORK_BYTES) { "Artwork exceeds 15 MB limit" }
                        out.write(buf, 0, n)
                    }
                    out.toByteArray()
                }
            } finally {
                conn.disconnect()
            }

            val format = detectArtworkFormat(bytes)
                ?: throw IllegalStateException("Unsupported image format")
            val filename = sanitizeArtworkFilename(title, format.extension)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Mystify")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Unable to create image entry")
                try {
                    resolver.openOutputStream(itemUri)?.use { it.write(bytes) }
                        ?: throw IllegalStateException("Unable to write image")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                } catch (e: Exception) {
                    resolver.delete(itemUri, null, null)
                    throw e
                }
                filename
            } else {
                val dir = File(context.cacheDir, "shared_artwork").apply { mkdirs() }
                val file = File(dir, filename)
                file.writeBytes(bytes)
                val shareUri: Uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file,
                )
                withContext(Dispatchers.Main) {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = format.mimeType
                        putExtra(Intent.EXTRA_STREAM, shareUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(
                        Intent.createChooser(intent, filename).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
                filename
            }
        }
    }
}
