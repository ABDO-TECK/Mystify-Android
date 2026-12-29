package com.mystify.android.playback

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.urisToJsonArray
import org.json.JSONArray

/**
 * Background WorkManager worker pinning decrypted Spotify audio files into `cache/audio/pinned/`
 * so downloaded playlists play offline without counting against the streaming LRU cache.
 */
class OfflineDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val rawUris = inputData.getString(KEY_TRACK_URIS) ?: return Result.failure()
        val uris = runCatching {
            val arr = JSONArray(rawUris)
            List(arr.length()) { arr.optString(it, "") }.filter { it.isNotEmpty() }
        }.getOrElse { return Result.failure() }

        val total = uris.size
        var done = 0
        var failed = 0

        for (uri in uris) {
            if (isStopped) return Result.retry()
            setProgress(
                workDataOf(
                    KEY_DONE to done,
                    KEY_TOTAL to total,
                    KEY_CURRENT_URI to uri,
                )
            )
            val res = MystifyNative.downloadTrackPin(uri)
            if (res.ok) {
                done++
            } else {
                failed++
            }
        }

        val out = Data.Builder()
            .putInt(KEY_DONE, done)
            .putInt(KEY_TOTAL, total)
            .putInt(KEY_FAILED, failed)
            .build()
        return if (done == 0 && total > 0 && failed > 0) Result.failure(out) else Result.success(out)
    }

    companion object {
        const val KEY_PLAYLIST_URI = "playlist_uri"
        const val KEY_PLAYLIST_TITLE = "playlist_title"
        const val KEY_TRACK_URIS = "track_uris"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KEY_FAILED = "failed"
        const val KEY_CURRENT_URI = "current_uri"

        fun enqueue(
            context: Context,
            playlistUri: String,
            playlistTitle: String,
            trackUris: List<String>,
        ) {
            if (trackUris.isEmpty()) return
            val request = OneTimeWorkRequestBuilder<OfflineDownloadWorker>()
                .setInputData(
                    workDataOf(
                        KEY_PLAYLIST_URI to playlistUri,
                        KEY_PLAYLIST_TITLE to playlistTitle,
                        KEY_TRACK_URIS to urisToJsonArray(trackUris),
                    )
                )
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(
                    "offline_dl_${playlistUri.hashCode()}",
                    ExistingWorkPolicy.REPLACE,
                    request,
                )
        }
    }
}
