package com.mystify.android.playback

import android.content.Context
import com.mystify.android.core.KeystoreManager
import com.mystify.android.core.LocaleHelper
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.PlaybackStateStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.TimeZone

/**
 * Ensures the native playback core and saved session are initialized when the user presses
 * Play/Next/Prev from Android Auto, the Notification, or the Home Screen Widget (cold start).
 */
object MystifyColdStartHelper {
    private val initMutex = Mutex()

    @Volatile
    private var nativeInitialized: Boolean = false
    @Volatile
    private var sessionRestored: Boolean = false

    fun markInitialized() {
        nativeInitialized = true
    }

    fun markSessionRestored() {
        nativeInitialized = true
        sessionRestored = true
    }

    fun resetSession() {
        sessionRestored = false
    }

    suspend fun ensureNativeSessionReady(context: Context): Boolean = initMutex.withLock {
        val appContext = context.applicationContext
        if (!MystifyNative.isLoaded) return@withLock false

        if (!nativeInitialized) {
            val masterKey = runCatching { KeystoreManager.getOrCreateMasterKey(appContext) }.getOrNull()
                ?: return@withLock false
            val tz = TimeZone.getDefault().id ?: "UTC"
            val lang = LocaleHelper.currentLanguageTag(appContext)
            val initRes = MystifyNative.init(
                dataDir = appContext.filesDir.absolutePath,
                storageKey = masterKey,
                timeZone = tz,
                acceptLanguage = lang,
            )
            if (!initRes.ok) return@withLock false
            nativeInitialized = true
            if (!initRes.hasSavedSession) return@withLock false
        }

        if (!sessionRestored) {
            val restore = MystifyNative.restoreSession()
            if (!restore.ok) return@withLock false
            sessionRestored = true
            val savedVol = PlaybackStateStore.loadVolume(appContext)
            MystifyNative.playerCommand("volume", kotlin.math.round(savedVol * 1000f).toLong())
        }
        return@withLock true
    }

    /**
     * Ensures the Rust session is live and a track/context is loaded so Android Auto
     * car-restart or post-call resume always has audio ready to play.
     */
    suspend fun ensureTrackReadyForPlayback(context: Context, autoPlay: Boolean): Boolean {
        val appContext = context.applicationContext
        if (!ensureNativeSessionReady(appContext)) return false

        val snap = MystifyNative.playerSnapshot()
        if (snap.hasTrack) return true

        val saved = PlaybackStateStore.load(appContext)
        if (saved != null) {
            val res = MystifyNative.resumeSavedPlayback(saved, autoPlay = autoPlay)
            if (res.ok) return true
        }

        // Fallback to first playable offline downloaded playlist (works even without internet).
        val downloads = MystifyNative.listOfflineDownloads()
        val firstPlayable = downloads.playlists.firstOrNull { it.pinnedTracks > 0 || it.isComplete }
        if (firstPlayable != null) {
            val page = MystifyNative.getOfflinePlaylistTracks(firstPlayable.uri)
            if (page.ok && page.tracks.isNotEmpty()) {
                val playRes = MystifyNative.playContext(page.uri, page.title, 0)
                if (playRes.ok) {
                    if (!autoPlay) MystifyNative.playerCommand("pause")
                    return true
                }
            }
        }
        return false
    }

    suspend fun handleColdStartAction(context: Context, action: String) {
        val appContext = context.applicationContext
        val svc = MystifyPlaybackService.activeInstance

        if (svc != null) {
            // Warm path: app/service is alive — execute immediately with optimistic feedback.
            when (action) {
                MystifyPlaybackService.ACTION_PREV -> {
                    svc.onImmediateControl(optimisticPlaying = true)
                    ensureTrackReadyForPlayback(appContext, autoPlay = true)
                    MystifyNative.playerCommand("previous")
                    svc.scheduleFollowUpSync()
                }
                MystifyPlaybackService.ACTION_TOGGLE -> {
                    val currentlyPlaying = svc.lastKnownPlaying()
                    if (currentlyPlaying != null) {
                        svc.onImmediateControl(optimisticPlaying = !currentlyPlaying)
                    }
                    if (currentlyPlaying != true) {
                        svc.ensureFocusForPlayback()
                    }
                    val snap = MystifyNative.playerSnapshot()
                    if (!snap.hasTrack) {
                        if (ensureTrackReadyForPlayback(appContext, autoPlay = true)) {
                            svc.scheduleFollowUpSync()
                            return
                        }
                    }
                    MystifyNative.playerCommand("toggle")
                    svc.scheduleFollowUpSync()
                }
                MystifyPlaybackService.ACTION_NEXT -> {
                    svc.onImmediateControl(optimisticPlaying = true)
                    ensureTrackReadyForPlayback(appContext, autoPlay = true)
                    MystifyNative.playerCommand("next")
                    svc.scheduleFollowUpSync()
                }
                MystifyPlaybackService.ACTION_DISMISS,
                MystifyPlaybackService.ACTION_STOP -> svc.dismissNotificationPreservingPosition()
            }
            return
        }

        // Cold path: app was completely closed — boot session & resume last saved track.
        if (action == MystifyPlaybackService.ACTION_STOP || action == MystifyPlaybackService.ACTION_DISMISS) {
            if (MystifyNative.isLoaded && nativeInitialized) {
                val live = MystifyNative.playerSnapshot()
                val cmd = NotificationDismissPolicy.nativeCommandForDismiss(live.playing)
                if (cmd != null) {
                    MystifyNative.playerCommand(cmd)
                }
            }
            val saved = PlaybackStateStore.load(appContext)?.toPausedSnapshot()
            if (saved != null) {
                MystifyPlayerWidgetProvider.updateAllWidgets(appContext, saved, force = true)
            }
            return
        }

        val ready = ensureNativeSessionReady(appContext)
        if (!ready) return

        val snap = MystifyNative.playerSnapshot()
        if (!snap.hasTrack) {
            if (!ensureTrackReadyForPlayback(appContext, autoPlay = true)) return
            when (action) {
                MystifyPlaybackService.ACTION_NEXT -> MystifyNative.playerCommand("next")
                MystifyPlaybackService.ACTION_PREV -> MystifyNative.playerCommand("previous")
            }
        } else {
            when (action) {
                MystifyPlaybackService.ACTION_PREV -> MystifyNative.playerCommand("previous")
                MystifyPlaybackService.ACTION_NEXT -> MystifyNative.playerCommand("next")
                MystifyPlaybackService.ACTION_TOGGLE -> MystifyNative.playerCommand("toggle")
            }
        }

        val updated = MystifyNative.playerSnapshot()
        if (updated.hasTrack) {
            PlaybackStateStore.save(appContext, updated, force = true)
            MystifyPlayerWidgetProvider.updateAllWidgets(appContext, updated, force = true)
            if (updated.playing || updated.audioLoading) {
                MystifyPlaybackService.startIfNeeded(appContext)
            }
        } else {
            val saved = PlaybackStateStore.load(appContext)?.toPausedSnapshot()?.copy(
                playing = action != MystifyPlaybackService.ACTION_STOP,
                paused = false,
            )
            if (saved != null) {
                MystifyPlayerWidgetProvider.updateAllWidgets(appContext, saved, force = true)
                MystifyPlaybackService.startIfNeeded(appContext)
            }
        }
    }
}
