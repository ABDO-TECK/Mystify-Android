package com.mystify.android.core

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class LocalExportResult(
    val ok: Boolean,
    val fileName: String = "",
    val folderLabel: String = "",
    val error: String? = null,
)

/**
 * Exports decrypted song files (`.ogg` / `.flac`) to a permanent user-chosen folder via Android SAF
 * (`OpenDocumentTree` + persistable permission) or defaults to `Music/Mystify` (`MediaStore`).
 */
object LocalExportManager {
    private const val PREFS_NAME = "mystify_export_prefs"
    private const val KEY_TREE_URI = "export_tree_uri"
    const val DEFAULT_FOLDER_LABEL = "Music/Mystify"

    fun getSavedTreeUri(context: Context): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TREE_URI, null)
            ?.takeIf { it.isNotBlank() }

    fun saveTreeUri(context: Context, uri: Uri): Boolean {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val persisted = runCatching {
            context.contentResolver.takePersistableUriPermission(uri, flags)
        }.isSuccess
        if (!persisted) return false
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TREE_URI, uri.toString())
            .apply()
        return true
    }

    fun clearSavedTreeUri(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_TREE_URI)
            .apply()
    }

    /**
     * Converts a raw SAF tree URI into a clean human-readable folder name (e.g. `Music/MySongs`).
     */
    fun friendlyFolderLabel(treeUriString: String?): String {
        val raw = treeUriString?.trim().orEmpty()
        if (raw.isEmpty()) return DEFAULT_FOLDER_LABEL
        val marker = "/tree/"
        val encoded = if (raw.contains(marker)) {
            raw.substringAfter(marker).substringBefore('?').substringBefore('#')
        } else {
            return DEFAULT_FOLDER_LABEL
        }
        val decoded = runCatching {
            URLDecoder.decode(encoded, StandardCharsets.UTF_8.name())
        }.getOrDefault(encoded)
        val clean = when {
            decoded.startsWith("primary:", ignoreCase = true) -> decoded.substringAfter(':')
            decoded.contains(':') -> decoded.substringAfter(':')
            else -> decoded
        }.trim().trim('/')
        return clean.ifEmpty { DEFAULT_FOLDER_LABEL }
    }

    /**
     * Sanitizes an audio export filename while preserving Unicode/Arabic letters and blocking traversal.
     */
    fun sanitizeAudioExportName(raw: String): String {
        val stripped = raw
            .replace("..", "")
            .replace('/', ' ')
            .replace('\\', ' ')
            .replace('\u0000', ' ')
            .replace(Regex("[<>:\"|?*\\x00-\\x1F]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.')
        val bounded = stripped.take(120).trim()
        return bounded.ifEmpty { "Mystify Track" }
    }

    fun mimeTypeForFileName(fileName: String): String = when {
        fileName.endsWith(".flac", ignoreCase = true) -> "audio/flac"
        fileName.endsWith(".mp3", ignoreCase = true) -> "audio/mpeg"
        fileName.endsWith(".m4a", ignoreCase = true) -> "audio/mp4"
        else -> "audio/ogg"
    }

    suspend fun exportTrackToPermanentFolder(
        context: Context,
        track: TrackItem,
    ): LocalExportResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val tempDir = File(appContext.cacheDir, "export_tmp")
        tempDir.mkdirs()

        val staged = MystifyNative.exportTrack(track.uri, tempDir.absolutePath)
        if (!staged.ok || staged.path.isBlank()) {
            return@withContext LocalExportResult(
                ok = false,
                error = staged.error?.takeIf { it.isNotBlank() } ?: "Could not export track",
            )
        }

        val srcFile = File(staged.path)
        try {
            if (!srcFile.isFile || srcFile.length() <= 0L) {
                return@withContext LocalExportResult(ok = false, error = "Exported audio file is empty")
            }
            val ext = srcFile.extension.lowercase().ifEmpty { "ogg" }
            val safeBase = sanitizeAudioExportName(
                if (track.artists.isNotBlank()) "${track.artists} - ${track.title}" else track.title
            )
            val displayName = "$safeBase.$ext"
            val mime = mimeTypeForFileName(displayName)
            val savedTree = getSavedTreeUri(appContext)

            if (savedTree != null) {
                val treeUri = runCatching { Uri.parse(savedTree) }.getOrNull()
                    ?: return@withContext LocalExportResult(ok = false, error = "Invalid export folder")
                val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                    ?: return@withContext LocalExportResult(ok = false, error = "Folder permission expired. Please choose folder again.")
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                val targetUri = runCatching {
                    DocumentsContract.createDocument(appContext.contentResolver, parentUri, mime, displayName)
                }.getOrNull()
                    ?: return@withContext LocalExportResult(
                        ok = false,
                        error = "Cannot write to selected folder. Please pick it again in Settings.",
                    )
                val copied = runCatching {
                    appContext.contentResolver.openOutputStream(targetUri)?.use { out ->
                        FileInputStream(srcFile).use { input -> input.copyTo(out) }
                    } ?: error("Output stream unavailable")
                }.isSuccess
                if (!copied) {
                    runCatching { DocumentsContract.deleteDocument(appContext.contentResolver, targetUri) }
                    return@withContext LocalExportResult(ok = false, error = "Failed writing file to selected folder")
                }
                return@withContext LocalExportResult(
                    ok = true,
                    fileName = displayName,
                    folderLabel = friendlyFolderLabel(savedTree),
                )
            }

            // Default permanent storage: Music/Mystify
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Audio.Media.MIME_TYPE, mime)
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Mystify")
                    put(MediaStore.Audio.Media.IS_MUSIC, 1)
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val resolver = appContext.contentResolver
                val itemUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext LocalExportResult(ok = false, error = "Could not create audio file in Music/Mystify")
                val copied = runCatching {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        FileInputStream(srcFile).use { input -> input.copyTo(out) }
                    } ?: error("Output stream unavailable")
                    values.clear()
                    values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                }.isSuccess
                if (!copied) {
                    runCatching { resolver.delete(itemUri, null, null) }
                    return@withContext LocalExportResult(ok = false, error = "Failed saving audio file to Music/Mystify")
                }
                return@withContext LocalExportResult(
                    ok = true,
                    fileName = displayName,
                    folderLabel = DEFAULT_FOLDER_LABEL,
                )
            } else {
                val dir = File(appContext.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "Mystify")
                dir.mkdirs()
                val dst = File(dir, displayName)
                FileInputStream(srcFile).use { input ->
                    FileOutputStream(dst).use { out -> input.copyTo(out) }
                }
                return@withContext LocalExportResult(
                    ok = true,
                    fileName = displayName,
                    folderLabel = DEFAULT_FOLDER_LABEL,
                )
            }
        } finally {
            runCatching { srcFile.delete() }
        }
    }
}
