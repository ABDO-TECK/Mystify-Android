package com.mystify.android.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaDescriptionCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media.MediaBrowserServiceCompat
import androidx.media.app.NotificationCompat.MediaStyle
import androidx.media.session.MediaButtonReceiver
import com.mystify.android.MainActivity
import com.mystify.android.R
import com.mystify.android.core.COLLECTION_TRACKS_URI
import com.mystify.android.core.LocaleHelper
import com.mystify.android.core.LocalizedErrorMapper
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.OfflineArtworkStore
import com.mystify.android.core.PlaybackStateStore
import com.mystify.android.core.PlayerSnapshot
import com.mystify.android.core.evaluateNetworkCapabilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pure state machine governing Android AudioFocus transitions so notification sounds NEVER
 * leave music permanently attenuated (ducked) or double-attenuated across back-to-back alerts.
 */
data class AudioFocusDecision(
    val setVolume: Float? = null,
    val pause: Boolean = false,
    val resume: Boolean = false,
    val startDuckWatchdog: Boolean = false,
    val cancelDuckWatchdog: Boolean = false,
)

/**
 * Computes smooth volume ramp steps from [from] to [to] clamped to `0f..1f`.
 */
fun computeVolumeRampSteps(from: Float, to: Float, steps: Int): List<Float> {
    val safeFrom = if (from.isFinite()) from.coerceIn(0f, 1f) else 0.8f
    val safeTo = if (to.isFinite()) to.coerceIn(0f, 1f) else 0.8f
    val count = steps.coerceAtLeast(1)
    return List(count) { i ->
        val t = (i + 1).toFloat() / count.toFloat()
        (safeFrom + (safeTo - safeFrom) * t).coerceIn(0f, 1f)
    }
}

/**
 * Pure helper detecting whether another app besides Mystify is actively playing competing media,
 * game audio, video, speech, or voice communication audio. Ignores brief notification/sonification pings.
 */
fun hasCompetingMediaPlayback(
    usages: List<Int>,
    contentTypes: List<Int>,
): Boolean {
    var mediaCount = 0
    for (usage in usages) {
        when (usage) {
            AudioAttributes.USAGE_MEDIA -> mediaCount++
            AudioAttributes.USAGE_GAME,
            AudioAttributes.USAGE_VOICE_COMMUNICATION,
            AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING,
            AudioAttributes.USAGE_ASSISTANT -> return true
        }
    }
    if (mediaCount >= 2) return true
    for (ct in contentTypes) {
        when (ct) {
            AudioAttributes.CONTENT_TYPE_MOVIE,
            AudioAttributes.CONTENT_TYPE_SPEECH -> return true
        }
    }
    return false
}

class AudioFocusStateMachine(
    private val duckRatio: Float = 0.25f,
) {
    var hasFocus: Boolean = false
        private set
    var isDucked: Boolean = false
        private set
    var resumeOnGain: Boolean = false
        private set
    var savedVolumeBeforeDuck: Float = 0.8f
        private set

    fun onFocusGranted() {
        hasFocus = true
    }

    fun onFocusChange(
        change: Int,
        currentVolume: Float,
        isPlaying: Boolean,
        isVoiceCallOrRingtone: Boolean = true,
    ): AudioFocusDecision {
        return when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasFocus = false
                resumeOnGain = false
                val restoreVol = if (isDucked) {
                    isDucked = false
                    savedVolumeBeforeDuck
                } else {
                    null
                }
                AudioFocusDecision(
                    setVolume = restoreVol,
                    pause = true,
                    cancelDuckWatchdog = true,
                )
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasFocus = false
                // ALWAYS pause for transient losses (phone calls AND competing media such as
                // Reels, TikTok, YouTube, voice notes, games) instead of playing quietly (ducked).
                resumeOnGain = isPlaying || resumeOnGain
                val restoreVol = if (isDucked) {
                    isDucked = false
                    savedVolumeBeforeDuck
                } else {
                    null
                }
                AudioFocusDecision(
                    setVolume = restoreVol,
                    pause = isPlaying,
                    cancelDuckWatchdog = true,
                )
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                hasFocus = false
                if (!isDucked) {
                    // Save real pre-duck volume once; never overwrite on back-to-back alerts.
                    savedVolumeBeforeDuck = if (currentVolume > 0.05f) currentVolume.coerceIn(0f, 1f) else 0.8f
                    isDucked = true
                    AudioFocusDecision(
                        setVolume = (savedVolumeBeforeDuck * duckRatio).coerceIn(0f, 1f),
                        startDuckWatchdog = true,
                    )
                } else {
                    AudioFocusDecision(startDuckWatchdog = true)
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasFocus = true
                val restoreVol = if (isDucked) {
                    isDucked = false
                    savedVolumeBeforeDuck
                } else {
                    null
                }
                val shouldResume = resumeOnGain
                resumeOnGain = false
                AudioFocusDecision(
                    setVolume = restoreVol,
                    resume = shouldResume,
                    cancelDuckWatchdog = true,
                )
            }
            else -> AudioFocusDecision()
        }
    }

    /**
     * Escalates an active duck into a clean transient pause when another app is actually playing
     * competing media/video/speech/game audio while holding `CAN_DUCK` focus.
     */
    fun onCompetingMediaDetectedDuringDuck(isPlaying: Boolean): AudioFocusDecision {
        if (!isDucked) return AudioFocusDecision()
        val restoreVol = savedVolumeBeforeDuck
        isDucked = false
        resumeOnGain = isPlaying || resumeOnGain
        return AudioFocusDecision(
            setVolume = restoreVol,
            pause = isPlaying,
            cancelDuckWatchdog = true,
        )
    }

    /** Restores volume if an OEM notification sound dropped the matching `AUDIOFOCUS_GAIN`. */
    fun onWatchdogRestore(): Float? {
        if (!isDucked) return null
        isDucked = false
        return savedVolumeBeforeDuck
    }

    fun onExplicitPlay(): Float? {
        resumeOnGain = false
        return if (isDucked) {
            isDucked = false
            savedVolumeBeforeDuck
        } else {
            null
        }
    }

    fun onExplicitPause() {
        resumeOnGain = false
    }

    fun onRelease(): Float? {
        hasFocus = false
        resumeOnGain = false
        return if (isDucked) {
            isDucked = false
            savedVolumeBeforeDuck
        } else {
            null
        }
    }
}

/**
 * Pure lifecycle helper governing when `MystifyPlaybackService` should be started, re-ensured,
 * or kept in the foreground during transient interruptions such as phone calls.
 */
object NotificationLifecyclePolicy {
    fun shouldStartService(
        isPlaying: Boolean,
        isLoading: Boolean,
        hasTrack: Boolean,
        serviceRunning: Boolean,
    ): Boolean = !serviceRunning && (isPlaying || isLoading) && hasTrack

    fun shouldEnsureServiceOnCommand(action: String, currentlyPlaying: Boolean): Boolean = when (action) {
        "play", "next", "previous", "play_upcoming" -> true
        "toggle" -> !currentlyPlaying
        else -> false
    }

    fun shouldKeepForegroundWhilePaused(
        isPlaying: Boolean,
        isLoading: Boolean,
        pausedByTransientFocus: Boolean,
    ): Boolean = isPlaying || isLoading || pausedByTransientFocus
}

/**
 * Unified launcher-equivalent resume intent policy so tapping the Notification, Home Screen Widget,
 * or Quick Settings Tile always brings the single existing `MainActivity` task to front cleanly.
 */
object MainActivityLaunchPolicy {
    const val REQUIRED_RESUME_FLAGS: Int =
        Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
            Intent.FLAG_ACTIVITY_CLEAR_TOP

    fun buildResumeAppIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            flags = REQUIRED_RESUME_FLAGS
        }
}

/**
 * Pure policy governing swipe-dismiss of the media notification:
 * dismissing MUST NEVER call native `"stop"` or reset playback position to `0:00`.
 */
object NotificationDismissPolicy {
    fun nativeCommandForDismiss(isCurrentlyPlaying: Boolean): String? =
        if (isCurrentlyPlaying) "pause" else null

    fun preservedSnapshotAfterDismiss(current: PlayerSnapshot): PlayerSnapshot =
        current.copy(
            playing = false,
            paused = current.hasTrack,
            audioLoading = false,
        )
}

/**
 * Foreground playback service connecting the Rust `mystify-player` engine to:
 * - Android `MediaSessionCompat` (lock screen, Bluetooth controls, Wear/Android Auto)
 * - Full async Android Auto `MediaBrowserServiceCompat` tree (Now Playing, Downloads, Library)
 * - Persistent `MediaStyle` notification using broadcast actions (`MystifyMediaActionReceiver`)
 * - Hardened `AudioFocusStateMachine` that keeps the foreground service alive during phone calls
 *   so Android never OOM-kills Mystify mid-call leaving an orphaned notification behind
 * - Zero main-thread `runBlocking` calls and non-blocking bounded artwork fetching
 */
class MystifyPlaybackService : MediaBrowserServiceCompat() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        LocaleHelper.applyLocaleToApplication(this)
    }

    companion object {
        private const val CHANNEL_ID = "mystify_playback"
        private const val NOTIFICATION_ID = 1001
        private const val AUTO_ROOT_ID = "mystify_root"
        private const val AUTO_NOW_PLAYING_ID = "mystify_now_playing"
        private const val AUTO_OFFLINE_FOLDER_ID = "mystify_offline_folder"
        private const val AUTO_LIBRARY_FOLDER_ID = "mystify_library_folder"
        private const val AUTO_LIKED_ID = "mystify_liked_songs"
        private const val AUTO_OFFLINE_PREFIX = "auto_offline:"
        private const val AUTO_CTX_PREFIX = "auto_ctx:"
        private const val MAX_ART_PX = 512
        const val ACTION_PREV = "com.mystify.android.action.PREV"
        const val ACTION_TOGGLE = "com.mystify.android.action.TOGGLE"
        const val ACTION_NEXT = "com.mystify.android.action.NEXT"
        const val ACTION_STOP = "com.mystify.android.action.STOP"
        const val ACTION_DISMISS = "com.mystify.android.action.DISMISS"

        @Volatile
        var activeInstance: MystifyPlaybackService? = null
            private set

        val isRunning: Boolean
            get() = activeInstance != null

        fun startIfNeeded(context: Context) {
            val intent = Intent(context, MystifyPlaybackService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        /**
         * Ensures the playback service and notification are alive whenever playback begins or
         * resumes from inside the app (even after a previous pause + swipe-dismiss destroyed it).
         */
        fun ensureActiveForPlayback(context: Context) {
            val existing = activeInstance
            if (existing != null) {
                existing.onAppPlaybackStarted()
            } else {
                startIfNeeded(context)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, MystifyPlaybackService::class.java))
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var audioManager: AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var syncJob: Job? = null
    private var followUpJob: Job? = null
    private var duckWatchdogJob: Job? = null
    private var competingMediaCheckJob: Job? = null
    private var volumeRampJob: Job? = null
    private var artFetchJob: Job? = null
    private val focusMachine = AudioFocusStateMachine()

    @Volatile
    private var lastSnapshot: PlayerSnapshot = PlayerSnapshot()
    @Volatile
    private var pausedByTransientFocus: Boolean = false
    private var isInForeground: Boolean = false
    private var lastNotificationKey: String = ""
    private var lastArtUrl: String? = null
    private var cachedArtBitmap: Bitmap? = null
    private var lastGeneration: Long = -1L

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                pausedByTransientFocus = false
                focusMachine.onExplicitPause()
                onImmediateControl(optimisticPlaying = false)
                serviceScope.launch { MystifyNative.playerCommand("pause") }
            }
        }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        serviceScope.launch {
            val snap = if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK ||
                change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
            ) {
                MystifyNative.playerSnapshot().also {
                    if (it.hasTrack) lastSnapshot = it
                }
            } else {
                lastSnapshot
            }
            val mode = audioManager.mode
            val isVoiceCall = mode == AudioManager.MODE_IN_CALL ||
                mode == AudioManager.MODE_IN_COMMUNICATION ||
                mode == AudioManager.MODE_RINGTONE
            val decision = focusMachine.onFocusChange(
                change = change,
                currentVolume = snap.volume,
                isPlaying = snap.playing,
                isVoiceCallOrRingtone = isVoiceCall,
            )
            if (decision.cancelDuckWatchdog) {
                duckWatchdogJob?.cancel()
                duckWatchdogJob = null
                competingMediaCheckJob?.cancel()
                competingMediaCheckJob = null
            }
            if (decision.pause) {
                volumeRampJob?.cancel()
                volumeRampJob = null
                decision.setVolume?.let { restoreVol ->
                    val scaled = (restoreVol * 1000f).toLong().coerceIn(0L, 1000L)
                    MystifyNative.playerCommand("volume", scaled)
                }
                if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    // Keep the foreground service alive across calls & competing media so Android
                    // does not kill Mystify and we cleanly auto-resume on AUDIOFOCUS_GAIN.
                    pausedByTransientFocus = true
                    PlaybackStateStore.save(applicationContext, snap, force = true)
                } else {
                    pausedByTransientFocus = false
                }
                onImmediateControl(optimisticPlaying = false)
                MystifyNative.playerCommand("pause")
            } else {
                decision.setVolume?.let { target ->
                    val durationMs = if (target < snap.volume) 160L else 300L
                    val steps = if (target < snap.volume) 6 else 8
                    rampVolumeSmoothly(fromVol = snap.volume, toVol = target, durationMs = durationMs, steps = steps)
                }
            }
            if (decision.resume) {
                pausedByTransientFocus = false
                onImmediateControl(optimisticPlaying = true)
                MystifyColdStartHelper.ensureTrackReadyForPlayback(applicationContext, autoPlay = true)
                MystifyNative.playerCommand("play")
                scheduleFollowUpSync()
            }
            if (decision.startDuckWatchdog) {
                scheduleDuckSafetyRestore()
                if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK && focusMachine.isDucked) {
                    scheduleCompetingMediaEscalationCheck()
                }
            }
        }
    }

    private fun isCurrentlyOnline(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return evaluateNetworkCapabilities(
            hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
        )
    }

    private fun buildContentPendingIntent(): PendingIntent {
        val openAppIntent = MainActivityLaunchPolicy.buildResumeAppIntent(this)
        return PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun rampVolumeSmoothly(fromVol: Float, toVol: Float, durationMs: Long, steps: Int) {
        volumeRampJob?.cancel()
        volumeRampJob = serviceScope.launch {
            val values = computeVolumeRampSteps(from = fromVol, to = toVol, steps = steps)
            val stepDelayMs = (durationMs / values.size.coerceAtLeast(1)).coerceAtLeast(12L)
            for (v in values) {
                val scaled = (v * 1000f).toLong().coerceIn(0L, 1000L)
                MystifyNative.playerCommand("volume", scaled)
                delay(stepDelayMs)
            }
        }
    }

    private fun scheduleDuckSafetyRestore() {
        duckWatchdogJob?.cancel()
        duckWatchdogJob = serviceScope.launch {
            // Safety fallback for OEM notification sounds that never emit AUDIOFOCUS_GAIN.
            delay(5_500L)
            val restoreVol = focusMachine.onWatchdogRestore() ?: return@launch
            val fromVol = MystifyNative.playerSnapshot().volume
            rampVolumeSmoothly(fromVol = fromVol, toVol = restoreVol, durationMs = 300L, steps = 8)
        }
    }

    private fun scheduleCompetingMediaEscalationCheck() {
        competingMediaCheckJob?.cancel()
        competingMediaCheckJob = serviceScope.launch {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@launch
            delay(350L)
            if (!focusMachine.isDucked) return@launch
            val competing = runCatching {
                val configs = audioManager.activePlaybackConfigurations
                val usages = configs.map { it.audioAttributes.usage }
                val contentTypes = configs.map { it.audioAttributes.contentType }
                hasCompetingMediaPlayback(usages, contentTypes)
            }.getOrDefault(false)
            if (!competing || !focusMachine.isDucked) return@launch
            val escalation = focusMachine.onCompetingMediaDetectedDuringDuck(isPlaying = lastSnapshot.playing)
            if (escalation.cancelDuckWatchdog) {
                duckWatchdogJob?.cancel()
                duckWatchdogJob = null
            }
            if (escalation.pause) {
                volumeRampJob?.cancel()
                volumeRampJob = null
                escalation.setVolume?.let { restoreVol ->
                    val scaled = (restoreVol * 1000f).toLong().coerceIn(0L, 1000L)
                    MystifyNative.playerCommand("volume", scaled)
                }
                pausedByTransientFocus = true
                PlaybackStateStore.save(applicationContext, lastSnapshot, force = true)
                onImmediateControl(optimisticPlaying = false)
                MystifyNative.playerCommand("pause")
            }
        }
    }

    fun lastKnownPlaying(): Boolean? = if (lastSnapshot.hasTrack) lastSnapshot.playing else null

    fun ensureFocusForPlayback() {
        serviceScope.launch {
            val restoreVol = focusMachine.onExplicitPlay()
            if (restoreVol != null) {
                duckWatchdogJob?.cancel()
                duckWatchdogJob = null
                MystifyNative.playerCommand("volume", (restoreVol * 1000f).toLong().coerceIn(0L, 1000L))
            }
            requestFocus()
        }
    }

    /**
     * Optimistically updates MediaSession, Notification, and Widget in < 50ms when the user
     * taps a control button instead of waiting for the next polling tick.
     */
    fun onImmediateControl(optimisticPlaying: Boolean) {
        serviceScope.launch {
            val optimistic = lastSnapshot.copy(playing = optimisticPlaying, paused = !optimisticPlaying)
            lastSnapshot = optimistic
            updatePlaybackState(optimistic)
            updateNotification(optimistic, force = true)
            MystifyPlayerWidgetProvider.updateAllWidgets(applicationContext, optimistic, force = true)
        }
    }

    fun scheduleFollowUpSync() {
        followUpJob?.cancel()
        followUpJob = serviceScope.launch {
            delay(120L)
            syncOnce(force = false)
            delay(330L)
            syncOnce(force = false)
        }
    }

    fun stopPlaybackAndDismiss() {
        pausedByTransientFocus = false
        dismissNotificationPreservingPosition()
    }

    /**
     * Cleanly pauses playback (if playing) and removes the notification while strictly preserving
     * the exact playback position (`positionMs`) — NEVER sends `"stop"` to the native engine.
     */
    fun dismissNotificationPreservingPosition() {
        pausedByTransientFocus = false
        serviceScope.launch {
            val live = MystifyNative.playerSnapshot()
            val current = if (live.hasTrack) live else lastSnapshot
            val cmd = NotificationDismissPolicy.nativeCommandForDismiss(current.playing)
            volumeRampJob?.cancel()
            volumeRampJob = null
            val restoreVol = focusMachine.onRelease()
            duckWatchdogJob?.cancel()
            duckWatchdogJob = null
            competingMediaCheckJob?.cancel()
            competingMediaCheckJob = null
            if (restoreVol != null) {
                MystifyNative.playerCommand("volume", (restoreVol * 1000f).toLong().coerceIn(0L, 1000L))
            }
            if (cmd != null) {
                MystifyNative.playerCommand(cmd)
            }
            val preserved = NotificationDismissPolicy.preservedSnapshotAfterDismiss(current)
            PlaybackStateStore.save(applicationContext, preserved, force = true)
            abandonFocus()
            lastSnapshot = preserved
            updatePlaybackState(preserved)
            MystifyPlayerWidgetProvider.updateAllWidgets(applicationContext, preserved, force = true)
            dismissNotificationAndStop()
        }
    }

    fun onAppPlaybackStarted() {
        pausedByTransientFocus = false
        serviceScope.launch {
            lastNotificationKey = ""
            ensureFocusForPlayback()
            syncOnce(force = true)
            scheduleFollowUpSync()
        }
    }

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        isInForeground = false
        pausedByTransientFocus = false
        lastNotificationKey = ""
        createChannel()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        mediaSession = MediaSessionCompat(this, "MystifyMediaSession").apply {
            setSessionActivity(buildContentPendingIntent())
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPrepare() {
                    serviceScope.launch {
                        MystifyColdStartHelper.ensureTrackReadyForPlayback(applicationContext, autoPlay = false)
                        syncOnce(force = true)
                    }
                }

                override fun onPlay() {
                    pausedByTransientFocus = false
                    ensureFocusForPlayback()
                    onImmediateControl(optimisticPlaying = true)
                    serviceScope.launch {
                        val ready = MystifyColdStartHelper.ensureTrackReadyForPlayback(applicationContext, autoPlay = true)
                        if (ready) {
                            MystifyNative.playerCommand("play")
                        }
                        scheduleFollowUpSync()
                    }
                }

                override fun onPause() {
                    pausedByTransientFocus = false
                    focusMachine.onExplicitPause()
                    onImmediateControl(optimisticPlaying = false)
                    serviceScope.launch {
                        MystifyNative.playerCommand("pause")
                        scheduleFollowUpSync()
                    }
                }

                override fun onSkipToNext() {
                    pausedByTransientFocus = false
                    onImmediateControl(optimisticPlaying = true)
                    serviceScope.launch {
                        val snap = MystifyNative.playerSnapshot()
                        if (!snap.hasTrack) {
                            MystifyColdStartHelper.ensureTrackReadyForPlayback(applicationContext, autoPlay = true)
                        }
                        MystifyNative.playerCommand("next")
                        scheduleFollowUpSync()
                    }
                }

                override fun onSkipToPrevious() {
                    pausedByTransientFocus = false
                    onImmediateControl(optimisticPlaying = true)
                    serviceScope.launch {
                        val snap = MystifyNative.playerSnapshot()
                        if (!snap.hasTrack) {
                            MystifyColdStartHelper.ensureTrackReadyForPlayback(applicationContext, autoPlay = true)
                        }
                        MystifyNative.playerCommand("previous")
                        scheduleFollowUpSync()
                    }
                }

                override fun onSeekTo(pos: Long) {
                    serviceScope.launch {
                        MystifyNative.playerCommand("seek", pos)
                        scheduleFollowUpSync()
                    }
                }

                override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
                    val id = mediaId?.trim().orEmpty()
                    if (id.isEmpty() || id == AUTO_NOW_PLAYING_ID) {
                        onPlay()
                        return
                    }
                    pausedByTransientFocus = false
                    ensureFocusForPlayback()
                    onImmediateControl(optimisticPlaying = true)
                    serviceScope.launch {
                        if (!MystifyColdStartHelper.ensureNativeSessionReady(applicationContext)) {
                            scheduleFollowUpSync()
                            return@launch
                        }
                        when {
                            id == AUTO_LIKED_ID -> {
                                val cached = MystifyNative.loadPlaylist(COLLECTION_TRACKS_URI, useCache = true)
                                val page = if (cached.ok && cached.tracks.isNotEmpty()) {
                                    cached
                                } else {
                                    MystifyNative.loadPlaylist(COLLECTION_TRACKS_URI, useCache = false)
                                }
                                if (page.ok && page.tracks.isNotEmpty()) {
                                    MystifyNative.playContext(
                                        COLLECTION_TRACKS_URI,
                                        getString(R.string.liked_songs_title),
                                        0,
                                    )
                                }
                            }
                            id.startsWith(AUTO_OFFLINE_PREFIX) -> {
                                val uri = id.removePrefix(AUTO_OFFLINE_PREFIX)
                                val page = MystifyNative.getOfflinePlaylistTracks(uri)
                                if (page.ok && page.tracks.isNotEmpty()) {
                                    MystifyNative.playContext(page.uri, page.title, 0)
                                }
                            }
                            id.startsWith(AUTO_CTX_PREFIX) -> {
                                val uri = id.removePrefix(AUTO_CTX_PREFIX)
                                MystifyNative.playContext(uri, "", 0)
                            }
                            id.startsWith("spotify:track:") || id.startsWith("spotify:episode:") -> {
                                MystifyNative.playTrackUri(id)
                            }
                            else -> {
                                MystifyColdStartHelper.ensureTrackReadyForPlayback(applicationContext, autoPlay = true)
                            }
                        }
                        scheduleFollowUpSync()
                    }
                }

                override fun onPlayFromSearch(query: String?, extras: Bundle?) {
                    val q = query?.trim()?.take(160).orEmpty()
                    if (q.isEmpty()) {
                        onPlay()
                        return
                    }
                    pausedByTransientFocus = false
                    ensureFocusForPlayback()
                    serviceScope.launch {
                        if (!MystifyColdStartHelper.ensureNativeSessionReady(applicationContext)) {
                            scheduleFollowUpSync()
                            return@launch
                        }
                        if (!isCurrentlyOnline()) {
                            // Offline voice search: match saved offline playlists cleanly.
                            val dl = MystifyNative.listOfflineDownloads()
                            val match = dl.playlists.firstOrNull {
                                it.title.contains(q, ignoreCase = true)
                            } ?: dl.playlists.firstOrNull { it.pinnedTracks > 0 || it.isComplete }
                            if (match != null) {
                                val page = MystifyNative.getOfflinePlaylistTracks(match.uri)
                                if (page.ok && page.tracks.isNotEmpty()) {
                                    MystifyNative.playContext(page.uri, page.title, 0)
                                }
                            } else {
                                MystifyColdStartHelper.ensureTrackReadyForPlayback(applicationContext, autoPlay = true)
                            }
                            scheduleFollowUpSync()
                            return@launch
                        }
                        val results = MystifyNative.search(q)
                        val firstTrackUri = results.topTrack?.uri ?: results.tracks.firstOrNull()?.uri
                        if (!firstTrackUri.isNullOrEmpty()) {
                            MystifyNative.playTrackUri(firstTrackUri)
                        } else {
                            MystifyColdStartHelper.ensureTrackReadyForPlayback(applicationContext, autoPlay = true)
                        }
                        scheduleFollowUpSync()
                    }
                }

                override fun onStop() {
                    stopPlaybackAndDismiss()
                }
            })
            isActive = true
        }
        sessionToken = mediaSession.sessionToken

        val noisyFilter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(noisyReceiver, noisyFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(noisyReceiver, noisyFilter)
        }

        promoteToForeground(buildNotification(PlayerSnapshot()))
        startSyncLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PREV -> {
                pausedByTransientFocus = false
                onImmediateControl(optimisticPlaying = true)
                serviceScope.launch {
                    if (!lastSnapshot.hasTrack) {
                        MystifyColdStartHelper.ensureTrackReadyForPlayback(applicationContext, autoPlay = true)
                    }
                    MystifyNative.playerCommand("previous")
                    scheduleFollowUpSync()
                }
            }
            ACTION_TOGGLE -> {
                val target = !lastSnapshot.playing
                pausedByTransientFocus = false
                if (target) ensureFocusForPlayback() else focusMachine.onExplicitPause()
                onImmediateControl(optimisticPlaying = target)
                serviceScope.launch {
                    if (target && !lastSnapshot.hasTrack) {
                        MystifyColdStartHelper.ensureTrackReadyForPlayback(applicationContext, autoPlay = true)
                    } else {
                        MystifyNative.playerCommand("toggle")
                    }
                    scheduleFollowUpSync()
                }
            }
            ACTION_NEXT -> {
                pausedByTransientFocus = false
                onImmediateControl(optimisticPlaying = true)
                serviceScope.launch {
                    if (!lastSnapshot.hasTrack) {
                        MystifyColdStartHelper.ensureTrackReadyForPlayback(applicationContext, autoPlay = true)
                    }
                    MystifyNative.playerCommand("next")
                    scheduleFollowUpSync()
                }
            }
            ACTION_DISMISS, ACTION_STOP -> dismissNotificationPreservingPosition()
            else -> {
                if (intent?.action == null) {
                    lastNotificationKey = ""
                    serviceScope.launch { syncOnce(force = true) }
                } else {
                    MediaButtonReceiver.handleIntent(mediaSession, intent)
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // When user swipes Mystify away from Recents, stop playback cleanly & remove notification.
        stopPlaybackAndDismiss()
        super.onTaskRemoved(rootIntent)
    }

    override fun onGetRoot(
        clientPackageName: String,
        clientUid: Int,
        rootHints: Bundle?,
    ): BrowserRoot {
        return BrowserRoot(AUTO_ROOT_ID, null)
    }

    override fun onLoadChildren(
        parentId: String,
        result: Result<MutableList<MediaBrowserCompat.MediaItem>>,
    ) {
        result.detach()
        serviceScope.launch(Dispatchers.IO) {
            val items = mutableListOf<MediaBrowserCompat.MediaItem>()
            try {
                when (parentId) {
                    AUTO_ROOT_ID -> {
                        val saved = PlaybackStateStore.load(applicationContext)
                        val title = lastSnapshot.nowPlaying?.title?.ifBlank { null }
                            ?: saved?.track?.title?.ifBlank { null }
                            ?: getString(R.string.auto_resume_last)
                        val subtitle = lastSnapshot.nowPlaying?.artists?.ifBlank { null }
                            ?: saved?.track?.artists?.ifBlank { null }
                            ?: getString(R.string.app_name)
                        val nowDesc = MediaDescriptionCompat.Builder()
                            .setMediaId(AUTO_NOW_PLAYING_ID)
                            .setTitle(title)
                            .setSubtitle(subtitle)
                            .build()
                        items.add(MediaBrowserCompat.MediaItem(nowDesc, MediaBrowserCompat.MediaItem.FLAG_PLAYABLE))

                        val offlineDesc = MediaDescriptionCompat.Builder()
                            .setMediaId(AUTO_OFFLINE_FOLDER_ID)
                            .setTitle(getString(R.string.p7_downloads))
                            .setSubtitle(getString(R.string.p910_playable_offline))
                            .build()
                        items.add(MediaBrowserCompat.MediaItem(offlineDesc, MediaBrowserCompat.MediaItem.FLAG_BROWSABLE))

                        val libDesc = MediaDescriptionCompat.Builder()
                            .setMediaId(AUTO_LIBRARY_FOLDER_ID)
                            .setTitle(getString(R.string.nav_library))
                            .build()
                        items.add(MediaBrowserCompat.MediaItem(libDesc, MediaBrowserCompat.MediaItem.FLAG_BROWSABLE))
                    }
                    AUTO_OFFLINE_FOLDER_ID -> {
                        if (MystifyColdStartHelper.ensureNativeSessionReady(applicationContext)) {
                            val dl = MystifyNative.listOfflineDownloads()
                            if (dl.ok) {
                                dl.playlists.filter { it.pinnedTracks > 0 || it.isComplete }.take(40).forEach { pl ->
                                    val desc = MediaDescriptionCompat.Builder()
                                        .setMediaId("$AUTO_OFFLINE_PREFIX${pl.uri}")
                                        .setTitle(pl.title)
                                        .setSubtitle(
                                            getString(
                                                if (pl.isComplete) R.string.p917_offline_ready_count
                                                else R.string.p917_offline_incomplete_count,
                                                pl.pinnedTracks,
                                                pl.totalTracks,
                                            ),
                                        )
                                        .build()
                                    items.add(MediaBrowserCompat.MediaItem(desc, MediaBrowserCompat.MediaItem.FLAG_PLAYABLE))
                                }
                            }
                        }
                    }
                    AUTO_LIBRARY_FOLDER_ID -> {
                        val likedDesc = MediaDescriptionCompat.Builder()
                            .setMediaId(AUTO_LIKED_ID)
                            .setTitle(getString(R.string.liked_songs_title))
                            .build()
                        items.add(MediaBrowserCompat.MediaItem(likedDesc, MediaBrowserCompat.MediaItem.FLAG_PLAYABLE))
                        if (MystifyColdStartHelper.ensureNativeSessionReady(applicationContext)) {
                            val lib = MystifyNative.loadLibrary(useCache = true)
                            if (lib.ok) {
                                lib.items
                                    .filter { it.kind == "playlist" || it.kind == "album" }
                                    .take(40)
                                    .forEach { entry ->
                                        val desc = MediaDescriptionCompat.Builder()
                                            .setMediaId("$AUTO_CTX_PREFIX${entry.uri}")
                                            .setTitle(entry.name)
                                            .setSubtitle(entry.subtitle)
                                            .build()
                                        items.add(MediaBrowserCompat.MediaItem(desc, MediaBrowserCompat.MediaItem.FLAG_PLAYABLE))
                                    }
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
                // Always complete detached result cleanly so Android Auto never stalls.
            } finally {
                result.sendResult(items)
            }
        }
    }

    override fun onDestroy() {
        if (activeInstance === this) activeInstance = null
        syncJob?.cancel()
        followUpJob?.cancel()
        duckWatchdogJob?.cancel()
        competingMediaCheckJob?.cancel()
        volumeRampJob?.cancel()
        artFetchJob?.cancel()
        PlaybackStateStore.save(applicationContext, lastSnapshot, force = true)
        val restoreVol = focusMachine.onRelease()
        if (restoreVol != null) {
            val scaled = (restoreVol * 1000f).toLong().coerceIn(0L, 1000L)
            // Non-blocking immediate JNI send — zero main-thread runBlocking ANR risk.
            MystifyNative.playerCommandImmediate("volume", scaled)
        }
        serviceScope.cancel()
        abandonFocus()
        cancelNotification()
        runCatching { unregisterReceiver(noisyReceiver) }
        mediaSession.isActive = false
        mediaSession.release()
        super.onDestroy()
    }

    private fun startSyncLoop() {
        syncJob?.cancel()
        syncJob = serviceScope.launch {
            while (isActive) {
                val snap = syncOnce(force = false)
                delay(if (snap.playing || snap.audioLoading) 1200L else 3000L)
            }
        }
    }

    private suspend fun syncOnce(force: Boolean): PlayerSnapshot {
        val wasPlaying = lastSnapshot.playing
        val snap = MystifyNative.playerSnapshot()
        lastSnapshot = snap
        PlaybackStateStore.save(applicationContext, snap)

        // Only request focus on transition to playing when not already holding focus, ducked, or transiently paused.
        if (snap.playing && !wasPlaying && !focusMachine.hasFocus && !focusMachine.isDucked && !pausedByTransientFocus) {
            requestFocus()
        }

        val track = snap.nowPlaying
        if (track != null && (track.artUrl != lastArtUrl || snap.playbackGeneration != lastGeneration)) {
            lastGeneration = snap.playbackGeneration
            updateMetadata(snap)
            val newArtUrl = track.artUrl
            if (newArtUrl != lastArtUrl) {
                lastArtUrl = newArtUrl
                artFetchJob?.cancel()
                if (newArtUrl.isNullOrBlank()) {
                    cachedArtBitmap = null
                } else {
                    artFetchJob = serviceScope.launch {
                        val bmp = fetchArtwork(newArtUrl)
                        if (lastArtUrl == newArtUrl) {
                            cachedArtBitmap = bmp
                            updateMetadata(lastSnapshot)
                            updateNotification(lastSnapshot, force = true)
                        }
                    }
                }
            }
        }
        updatePlaybackState(snap)
        updateNotification(snap, force = force)
        MystifyPlayerWidgetProvider.updateAllWidgets(applicationContext, snap, force = force)
        return snap
    }

    private fun updateMetadata(snap: PlayerSnapshot) {
        val track = snap.nowPlaying ?: return
        val builder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_MEDIA_ID, track.uri)
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, track.title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, track.artists)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, track.album)
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, snap.durationMs)
        cachedArtBitmap?.let { bmp ->
            builder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, bmp)
        }
        mediaSession.setMetadata(builder.build())
    }

    private fun updatePlaybackState(snap: PlayerSnapshot) {
        val state = when {
            snap.audioLoading -> PlaybackStateCompat.STATE_BUFFERING
            snap.playing -> PlaybackStateCompat.STATE_PLAYING
            !snap.error.isNullOrBlank() && !snap.playing && !snap.audioLoading -> PlaybackStateCompat.STATE_ERROR
            snap.hasTrack -> PlaybackStateCompat.STATE_PAUSED
            else -> PlaybackStateCompat.STATE_STOPPED
        }
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_SEEK_TO or
            PlaybackStateCompat.ACTION_STOP or
            PlaybackStateCompat.ACTION_PREPARE or
            PlaybackStateCompat.ACTION_PREPARE_FROM_MEDIA_ID or
            PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID or
            PlaybackStateCompat.ACTION_PLAY_FROM_SEARCH

        val builder = PlaybackStateCompat.Builder()
            .setActions(actions)
            .setState(state, snap.positionMs, if (snap.playing) 1.0f else 0.0f)
        if (!snap.error.isNullOrBlank() && !snap.playing && !snap.audioLoading) {
            builder.setErrorMessage(
                PlaybackStateCompat.ERROR_CODE_APP_ERROR,
                LocalizedErrorMapper.localizeError(this, snap.error, isCurrentlyOnline()),
            )
        }
        mediaSession.setPlaybackState(builder.build())
    }

    private fun updateNotification(snap: PlayerSnapshot, force: Boolean) {
        val keepForeground = NotificationLifecyclePolicy.shouldKeepForegroundWhilePaused(
            isPlaying = snap.playing,
            isLoading = snap.audioLoading,
            pausedByTransientFocus = pausedByTransientFocus,
        )
        val key = "${snap.nowPlaying?.uri.orEmpty()}|${snap.nowPlaying?.title.orEmpty()}|${snap.nowPlaying?.artists.orEmpty()}|${snap.playing}|${snap.audioLoading}|$keepForeground|${lastArtUrl.orEmpty()}"
        if (!force && key == lastNotificationKey) return
        lastNotificationKey = key

        val notification = buildNotification(snap)
        if (keepForeground) {
            if (!isInForeground) {
                promoteToForeground(notification)
            } else {
                val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                runCatching { manager.notify(NOTIFICATION_ID, notification) }
            }
        } else {
            // Detach from foreground while explicitly paused so the notification becomes swipe-dismissible.
            if (isInForeground) {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
                isInForeground = false
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            runCatching { manager.notify(NOTIFICATION_ID, notification) }
        }
    }

    private fun promoteToForeground(notification: Notification) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isInForeground = true
        }
    }

    private fun dismissNotificationAndStop() {
        isInForeground = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        cancelNotification()
        stopSelf()
    }

    private fun cancelNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { manager.cancel(NOTIFICATION_ID) }
    }

    private fun buildNotification(snap: PlayerSnapshot): Notification {
        val contentPi = buildContentPendingIntent()

        val prevPi = actionBroadcastIntent(1, ACTION_PREV)
        val togglePi = actionBroadcastIntent(2, ACTION_TOGGLE)
        val nextPi = actionBroadcastIntent(3, ACTION_NEXT)
        val deletePi = actionBroadcastIntent(4, ACTION_DISMISS)

        val title = snap.nowPlaying?.title?.ifEmpty { getString(R.string.app_name) }
            ?: getString(R.string.app_name)
        val subtitle = snap.nowPlaying?.artists?.ifEmpty { getString(R.string.notification_ready) }
            ?: getString(R.string.notification_ready)

        val toggleIcon = if (snap.playing) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val toggleLabel = if (snap.playing) {
            getString(R.string.action_pause)
        } else {
            getString(R.string.action_play)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.mystify_icon)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setLargeIcon(cachedArtBitmap)
            .setContentIntent(contentPi)
            .setDeleteIntent(deletePi)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setOngoing(snap.playing || pausedByTransientFocus)
            .addAction(android.R.drawable.ic_media_previous, getString(R.string.action_previous), prevPi)
            .addAction(toggleIcon, toggleLabel, togglePi)
            .addAction(android.R.drawable.ic_media_next, getString(R.string.action_next), nextPi)
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun actionBroadcastIntent(requestCode: Int, action: String): PendingIntent {
        val intent = Intent(this, MystifyMediaActionReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun requestFocus() {
        val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setWillPauseWhenDucked(true)
            .setAcceptsDelayedFocusGain(true)
            .setOnAudioFocusChangeListener(focusListener)
            .build()
            .also { focusRequest = it }
        val res = audioManager.requestAudioFocus(request)
        if (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            focusMachine.onFocusGranted()
        }
    }

    private fun abandonFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    private suspend fun fetchArtwork(url: String): Bitmap? = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://")) return@withContext null
        runCatching {
            val localFile = OfflineArtworkStore.fileForUrl(applicationContext, url)
            val bytes = if (localFile != null) {
                localFile.readBytes()
            } else {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4000
                    readTimeout = 5000
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "image/webp,image/png,image/jpeg,*/*;q=0.5")
                }
                try {
                    conn.inputStream.use { stream ->
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var total = 0
                        val maxBytes = 2 * 1024 * 1024
                        while (true) {
                            val n = stream.read(buf)
                            if (n <= 0) break
                            total += n
                            if (total > maxBytes) return@use null
                            out.write(buf, 0, n)
                        }
                        out.toByteArray()
                    }
                } finally {
                    conn.disconnect()
                }
            } ?: return@runCatching null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > MAX_ART_PX || bounds.outHeight / sample > MAX_ART_PX) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        }.getOrNull()
    }
}
