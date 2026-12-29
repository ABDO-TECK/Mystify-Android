package com.mystify.android.playback

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.mystify.android.core.COLLECTION_TRACKS_URI
import com.mystify.android.core.LIKED_SONGS_URI
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.urisToJsonArray
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

enum class OfflineDownloadState {
    IDLE,
    QUEUED,
    RUNNING,
    SUCCEEDED,
    CANCELLED,
    FAILED,
}

data class OfflineDownloadProgress(
    val state: OfflineDownloadState = OfflineDownloadState.IDLE,
    val done: Int = 0,
    val total: Int = 0,
    val failed: Int = 0,
    val currentUri: String = "",
) {
    val isActive: Boolean
        get() = state == OfflineDownloadState.QUEUED || state == OfflineDownloadState.RUNNING

    val fraction: Float
        get() = if (total > 0) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
}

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
            if (isStopped) {
                return Result.failure(
                    workDataOf(
                        KEY_CANCELLED to true,
                        KEY_DONE to done,
                        KEY_TOTAL to total,
                        KEY_FAILED to failed,
                    )
                )
            }
            setProgress(
                workDataOf(
                    KEY_DONE to done,
                    KEY_TOTAL to total,
                    KEY_FAILED to failed,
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
        const val KEY_CANCELLED = "cancelled"
        const val KEY_CURRENT_URI = "current_uri"

        fun canonicalOfflineUri(uri: String): String =
            if (uri == LIKED_SONGS_URI || uri == "liked") COLLECTION_TRACKS_URI else uri

        fun uniqueWorkName(playlistUri: String): String =
            "offline_dl_${canonicalOfflineUri(playlistUri).hashCode()}"

        fun enqueue(
            context: Context,
            playlistUri: String,
            playlistTitle: String,
            trackUris: List<String>,
        ) {
            val clean = trackUris.filter { it.isNotBlank() }.distinct()
            if (clean.isEmpty()) return
            val canonical = canonicalOfflineUri(playlistUri)
            val request = OneTimeWorkRequestBuilder<OfflineDownloadWorker>()
                .setInputData(
                    workDataOf(
                        KEY_PLAYLIST_URI to canonical,
                        KEY_PLAYLIST_TITLE to playlistTitle,
                        KEY_TRACK_URIS to urisToJsonArray(clean),
                    )
                )
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(
                    uniqueWorkName(canonical),
                    ExistingWorkPolicy.REPLACE,
                    request,
                )
        }

        fun cancel(context: Context, playlistUri: String) {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(uniqueWorkName(playlistUri))
        }

        fun observeDownloadProgress(
            context: Context,
            playlistUri: String,
        ): Flow<OfflineDownloadProgress> {
            return WorkManager.getInstance(context.applicationContext)
                .getWorkInfosForUniqueWorkFlow(uniqueWorkName(playlistUri))
                .map { infos ->
                    val info = infos.firstOrNull() ?: return@map OfflineDownloadProgress()
                    when (info.state) {
                        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> OfflineDownloadProgress(
                            state = OfflineDownloadState.QUEUED,
                            done = info.progress.getInt(KEY_DONE, 0),
                            total = info.progress.getInt(KEY_TOTAL, 0),
                        )
                        WorkInfo.State.RUNNING -> OfflineDownloadProgress(
                            state = OfflineDownloadState.RUNNING,
                            done = info.progress.getInt(KEY_DONE, 0),
                            total = info.progress.getInt(KEY_TOTAL, 0),
                            failed = info.progress.getInt(KEY_FAILED, 0),
                            currentUri = info.progress.getString(KEY_CURRENT_URI).orEmpty(),
                        )
                        WorkInfo.State.SUCCEEDED -> OfflineDownloadProgress(
                            state = OfflineDownloadState.SUCCEEDED,
                            done = info.outputData.getInt(KEY_DONE, 0),
                            total = info.outputData.getInt(KEY_TOTAL, 0),
                            failed = info.outputData.getInt(KEY_FAILED, 0),
                        )
                        WorkInfo.State.CANCELLED -> OfflineDownloadProgress(
                            state = OfflineDownloadState.CANCELLED,
                            done = info.progress.getInt(KEY_DONE, 0),
                            total = info.progress.getInt(KEY_TOTAL, 0),
                        )
                        WorkInfo.State.FAILED -> OfflineDownloadProgress(
                            state = if (info.outputData.getBoolean(KEY_CANCELLED, false)) {
                                OfflineDownloadState.CANCELLED
                            } else {
                                OfflineDownloadState.FAILED
                            },
                            done = info.outputData.getInt(KEY_DONE, 0),
                            total = info.outputData.getInt(KEY_TOTAL, 0),
                            failed = info.outputData.getInt(KEY_FAILED, 0),
                        )
                    }
                }
        }
    }
}
