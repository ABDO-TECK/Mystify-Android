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
import com.mystify.android.core.OfflineArtworkStore
import com.mystify.android.core.urisToJsonArray
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import org.json.JSONArray
import org.json.JSONObject

enum class OfflineDownloadState {
    IDLE,
    QUEUED,
    RUNNING,
    PAUSED,
    SUCCEEDED,
    CANCELLED,
    FAILED,
}

data class PausedDownloadEntry(
    val playlistUri: String,
    val playlistTitle: String,
    val trackUris: List<String>,
    val done: Int,
    val total: Int,
)

data class OfflineDownloadProgress(
    val state: OfflineDownloadState = OfflineDownloadState.IDLE,
    val done: Int = 0,
    val total: Int = 0,
    val failed: Int = 0,
    val currentUri: String = "",
) {
    val isActive: Boolean
        get() = state == OfflineDownloadState.QUEUED || state == OfflineDownloadState.RUNNING

    val isPaused: Boolean
        get() = state == OfflineDownloadState.PAUSED

    val fraction: Float
        get() = if (total > 0) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Persists paused offline downloads so users can pause and resume at any time
 * (even across app restarts) without losing already-downloaded tracks.
 */
object PausedDownloadStore {
    private const val PREFS_NAME = "mystify_paused_downloads"
    private const val KEY_ENTRIES = "entries_json"
    private val _paused = MutableStateFlow<Map<String, PausedDownloadEntry>>(emptyMap())
    val pausedFlow: StateFlow<Map<String, PausedDownloadEntry>> = _paused.asStateFlow()

    @Volatile
    private var loaded = false

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val raw = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ENTRIES, null)
            val map = linkedMapOf<String, PausedDownloadEntry>()
            if (!raw.isNullOrBlank()) {
                runCatching {
                    val obj = JSONObject(raw)
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val item = obj.optJSONObject(k) ?: continue
                        val arr = item.optJSONArray("track_uris")
                        val uris = if (arr != null) {
                            List(arr.length()) { arr.optString(it, "") }.filter { it.isNotEmpty() }
                        } else emptyList()
                        map[k] = PausedDownloadEntry(
                            playlistUri = item.optString("uri", k),
                            playlistTitle = item.optString("title", ""),
                            trackUris = uris,
                            done = item.optInt("done", 0),
                            total = item.optInt("total", uris.size),
                        )
                    }
                }
            }
            _paused.value = map
            loaded = true
        }
    }

    private fun persist(context: Context, map: Map<String, PausedDownloadEntry>) {
        val root = JSONObject()
        for ((k, v) in map) {
            val arr = JSONArray()
            v.trackUris.forEach { arr.put(it) }
            root.put(
                k,
                JSONObject()
                    .put("uri", v.playlistUri)
                    .put("title", v.playlistTitle)
                    .put("track_uris", arr)
                    .put("done", v.done)
                    .put("total", v.total),
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ENTRIES, root.toString())
            .apply()
    }

    fun put(context: Context, entry: PausedDownloadEntry) {
        ensureLoaded(context)
        val next = LinkedHashMap(_paused.value)
        next[entry.playlistUri] = entry
        _paused.value = next
        persist(context, next)
    }

    fun get(context: Context, canonicalUri: String): PausedDownloadEntry? {
        ensureLoaded(context)
        return _paused.value[canonicalUri]
    }

    fun remove(context: Context, canonicalUri: String) {
        ensureLoaded(context)
        if (canonicalUri !in _paused.value) return
        val next = LinkedHashMap(_paused.value)
        next.remove(canonicalUri)
        _paused.value = next
        persist(context, next)
    }

    fun ensureInitialized(context: Context) {
        ensureLoaded(context)
    }
}

/**
 * Background WorkManager worker pinning decrypted Spotify audio files into `cache/audio/pinned/`
 * so downloaded playlists play offline without counting against the streaming LRU cache.
 * Supports full Pause / Resume / Cancel preserving already-pinned tracks.
 */
class OfflineDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val rawUris = inputData.getString(KEY_TRACK_URIS) ?: return Result.failure()
        val playlistUri = inputData.getString(KEY_PLAYLIST_URI).orEmpty()
        val uris = runCatching {
            val arr = JSONArray(rawUris)
            List(arr.length()) { arr.optString(it, "") }.filter { it.isNotEmpty() }
        }.getOrElse { return Result.failure() }

        val total = uris.size
        var done = 0
        var failed = 0

        if (playlistUri.isNotBlank()) {
            runCatching {
                val page = MystifyNative.getOfflinePlaylistTracks(playlistUri)
                if (page.ok) {
                    val artUrls = buildList {
                        page.artUrl?.takeIf { it.isNotBlank() }?.let(::add)
                        page.tracks.forEach { t -> t.artUrl?.takeIf { it.isNotBlank() }?.let(::add) }
                    }
                    if (artUrls.isNotEmpty()) {
                        OfflineArtworkStore.prefetchUrls(applicationContext, artUrls)
                    }
                }
            }
        }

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
            PausedDownloadStore.remove(context, canonical)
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

        fun pause(
            context: Context,
            playlistUri: String,
            playlistTitle: String,
            trackUris: List<String>,
            done: Int,
            total: Int,
        ) {
            val canonical = canonicalOfflineUri(playlistUri)
            val clean = trackUris.filter { it.isNotBlank() }.distinct()
            if (clean.isNotEmpty()) {
                PausedDownloadStore.put(
                    context,
                    PausedDownloadEntry(
                        playlistUri = canonical,
                        playlistTitle = playlistTitle,
                        trackUris = clean,
                        done = done.coerceIn(0, total.coerceAtLeast(clean.size)),
                        total = total.coerceAtLeast(clean.size),
                    ),
                )
            }
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(uniqueWorkName(canonical))
        }

        fun resume(context: Context, playlistUri: String): Boolean {
            val canonical = canonicalOfflineUri(playlistUri)
            val entry = PausedDownloadStore.get(context, canonical) ?: return false
            if (entry.trackUris.isEmpty()) {
                PausedDownloadStore.remove(context, canonical)
                return false
            }
            enqueue(context, entry.playlistUri, entry.playlistTitle, entry.trackUris)
            return true
        }

        fun cancel(context: Context, playlistUri: String) {
            val canonical = canonicalOfflineUri(playlistUri)
            PausedDownloadStore.remove(context, canonical)
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(uniqueWorkName(canonical))
        }

        fun observeAllPaused(context: Context): StateFlow<Map<String, PausedDownloadEntry>> {
            PausedDownloadStore.ensureInitialized(context)
            return PausedDownloadStore.pausedFlow
        }

        fun observeDownloadProgress(
            context: Context,
            playlistUri: String,
        ): Flow<OfflineDownloadProgress> {
            val canonical = canonicalOfflineUri(playlistUri)
            PausedDownloadStore.ensureInitialized(context)
            val wmFlow = WorkManager.getInstance(context.applicationContext)
                .getWorkInfosForUniqueWorkFlow(uniqueWorkName(canonical))
            return combine(wmFlow, PausedDownloadStore.pausedFlow) { infos, pausedMap ->
                val paused = pausedMap[canonical]
                if (paused != null) {
                    return@combine OfflineDownloadProgress(
                        state = OfflineDownloadState.PAUSED,
                        done = paused.done,
                        total = paused.total,
                    )
                }
                val info = infos.firstOrNull() ?: return@combine OfflineDownloadProgress()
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
