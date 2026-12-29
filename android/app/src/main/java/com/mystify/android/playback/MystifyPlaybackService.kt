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
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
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
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.PlayerSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

/**
 * Foreground playback service connecting the Rust `mystify-player` engine to:
 * - Android `MediaSessionCompat` (lock screen, Bluetooth controls, Wear/Auto)
 * - Persistent `MediaStyle` notification with Previous / Play-Pause / Next
 * - `AudioManager` AudioFocus (loss, transient loss, ducking)
 * - Headphone unplug (`ACTION_AUDIO_BECOMING_NOISY`) auto-pause
 */
class MystifyPlaybackService : MediaBrowserServiceCompat() {
    companion object {
        private const val CHANNEL_ID = "mystify_playback"
        private const val NOTIFICATION_ID = 1001
        private const val AUTO_ROOT_ID = "mystify_root"
        private const val AUTO_NOW_PLAYING_ID = "mystify_now_playing"
        const val ACTION_PREV = "com.mystify.android.action.PREV"
        const val ACTION_TOGGLE = "com.mystify.android.action.TOGGLE"
        const val ACTION_NEXT = "com.mystify.android.action.NEXT"
        const val ACTION_STOP = "com.mystify.android.action.STOP"

        fun startIfNeeded(context: Context) {
            val intent = Intent(context, MystifyPlaybackService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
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
    private var resumeOnFocusGain = false
    private var ducked = false
    private var lastVolumeBeforeDuck = 0.8f

    private var lastArtUrl: String? = null
    private var cachedArtBitmap: Bitmap? = null
    private var lastGeneration: Long = -1L

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                serviceScope.launch { MystifyNative.playerCommand("pause") }
            }
        }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeOnFocusGain = false
                serviceScope.launch { MystifyNative.playerCommand("pause") }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                serviceScope.launch {
                    val snap = MystifyNative.playerSnapshot()
                    resumeOnFocusGain = snap.playing
                    if (snap.playing) MystifyNative.playerCommand("pause")
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                serviceScope.launch {
                    if (!ducked) {
                        val snap = MystifyNative.playerSnapshot()
                        lastVolumeBeforeDuck = snap.volume
                        ducked = true
                        val duckedVol = ((snap.volume * 0.25f) * 1000f).toLong().coerceIn(0L, 1000L)
                        MystifyNative.playerCommand("volume", duckedVol)
                    }
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                serviceScope.launch {
                    if (ducked) {
                        ducked = false
                        MystifyNative.playerCommand("volume", (lastVolumeBeforeDuck * 1000f).toLong())
                    }
                    if (resumeOnFocusGain) {
                        resumeOnFocusGain = false
                        MystifyNative.playerCommand("play")
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        mediaSession = MediaSessionCompat(this, "MystifyMediaSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    requestFocus()
                    serviceScope.launch { MystifyNative.playerCommand("play") }
                }

                override fun onPause() {
                    resumeOnFocusGain = false
                    serviceScope.launch { MystifyNative.playerCommand("pause") }
                }

                override fun onSkipToNext() {
                    serviceScope.launch { MystifyNative.playerCommand("next") }
                }

                override fun onSkipToPrevious() {
                    serviceScope.launch { MystifyNative.playerCommand("previous") }
                }

                override fun onSeekTo(pos: Long) {
                    serviceScope.launch { MystifyNative.playerCommand("seek", pos) }
                }

                override fun onPlayFromSearch(query: String?, extras: Bundle?) {
                    val q = query?.trim()?.take(160).orEmpty()
                    if (q.isEmpty()) {
                        onPlay()
                        return
                    }
                    requestFocus()
                    serviceScope.launch {
                        val results = MystifyNative.search(q)
                        val firstTrackUri = results.topTrack?.uri ?: results.tracks.firstOrNull()?.uri
                        if (!firstTrackUri.isNullOrEmpty()) {
                            MystifyNative.playTrackUri(firstTrackUri)
                        }
                    }
                }

                override fun onStop() {
                    resumeOnFocusGain = false
                    serviceScope.launch {
                        MystifyNative.playerCommand("stop")
                        stopSelf()
                    }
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
            ACTION_PREV -> serviceScope.launch { MystifyNative.playerCommand("previous") }
            ACTION_TOGGLE -> {
                requestFocus()
                serviceScope.launch { MystifyNative.playerCommand("toggle") }
            }
            ACTION_NEXT -> serviceScope.launch { MystifyNative.playerCommand("next") }
            ACTION_STOP -> {
                resumeOnFocusGain = false
                serviceScope.launch {
                    MystifyNative.playerCommand("stop")
                    stopSelf()
                }
            }
            else -> if (intent != null) {
                MediaButtonReceiver.handleIntent(mediaSession, intent)
            }
        }
        return START_NOT_STICKY
    }

    override fun onGetRoot(
        clientPackageName: String,
        clientUid: Int,
        rootHints: Bundle?,
    ): BrowserRoot {
        // Expose only a minimal browsable root with zero private tokens/account identifiers.
        return BrowserRoot(AUTO_ROOT_ID, null)
    }

    override fun onLoadChildren(
        parentId: String,
        result: Result<MutableList<MediaBrowserCompat.MediaItem>>,
    ) {
        if (parentId != AUTO_ROOT_ID) {
            result.sendResult(mutableListOf())
            return
        }
        val items = mutableListOf<MediaBrowserCompat.MediaItem>()
        val desc = MediaDescriptionCompat.Builder()
            .setMediaId(AUTO_NOW_PLAYING_ID)
            .setTitle(getString(R.string.now_playing))
            .setSubtitle(getString(R.string.app_name))
            .build()
        items.add(MediaBrowserCompat.MediaItem(desc, MediaBrowserCompat.MediaItem.FLAG_PLAYABLE))
        result.sendResult(items)
    }

    override fun onDestroy() {
        syncJob?.cancel()
        serviceScope.cancel()
        abandonFocus()
        runCatching { unregisterReceiver(noisyReceiver) }
        mediaSession.isActive = false
        mediaSession.release()
        super.onDestroy()
    }

    private fun startSyncLoop() {
        syncJob?.cancel()
        syncJob = serviceScope.launch {
            while (isActive) {
                val snap = MystifyNative.playerSnapshot()
                if (snap.playing) {
                    requestFocus()
                }
                val track = snap.nowPlaying
                if (track != null && (track.artUrl != lastArtUrl || snap.playbackGeneration != lastGeneration)) {
                    lastGeneration = snap.playbackGeneration
                    if (track.artUrl != lastArtUrl) {
                        lastArtUrl = track.artUrl
                        cachedArtBitmap = track.artUrl?.let { fetchArtwork(it) }
                    }
                    updateMetadata(snap)
                }
                updatePlaybackState(snap)
                updateNotification(snap)
                MystifyPlayerWidgetProvider.updateAllWidgets(applicationContext, snap)
                delay(if (snap.playing || snap.audioLoading) 1200L else 3000L)
            }
        }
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
            snap.hasTrack -> PlaybackStateCompat.STATE_PAUSED
            else -> PlaybackStateCompat.STATE_STOPPED
        }
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_SEEK_TO or
            PlaybackStateCompat.ACTION_STOP

        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(state, snap.positionMs, if (snap.playing) 1.0f else 0.0f)
                .build()
        )
    }

    private fun updateNotification(snap: PlayerSnapshot) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { manager.notify(NOTIFICATION_ID, buildNotification(snap)) }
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
        }
    }

    private fun buildNotification(snap: PlayerSnapshot): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val prevPi = actionPendingIntent(1, ACTION_PREV)
        val togglePi = actionPendingIntent(2, ACTION_TOGGLE)
        val nextPi = actionPendingIntent(3, ACTION_NEXT)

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
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setOngoing(snap.playing)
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

    private fun actionPendingIntent(requestCode: Int, action: String): PendingIntent {
        val intent = Intent(this, MystifyPlaybackService::class.java).setAction(action)
        return PendingIntent.getService(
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
            .setOnAudioFocusChangeListener(focusListener)
            .build()
            .also { focusRequest = it }
        audioManager.requestAudioFocus(request)
    }

    private fun abandonFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    private suspend fun fetchArtwork(url: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL(url).openConnection().apply {
                connectTimeout = 5000
                readTimeout = 5000
            }
            conn.getInputStream().use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }
}
