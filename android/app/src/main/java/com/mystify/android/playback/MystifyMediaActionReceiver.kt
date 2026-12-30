package com.mystify.android.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mystify.android.core.MystifyNative
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Non-exported broadcast receiver for Notification & Home Screen Widget playback buttons.
 *
 * Using `PendingIntent.getBroadcast` instead of `PendingIntent.getService` prevents silent
 * `BackgroundServiceStartNotAllowedException` drops on Android 12–15 when the user taps
 * Play/Pause/Next/Prev while the app is paused or backgrounded, and executes the native
 * command immediately via `goAsync()`.
 */
class MystifyMediaActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext
        val pendingResult = goAsync()

        receiverScope.launch {
            try {
                when (action) {
                    MystifyPlaybackService.ACTION_PREV -> {
                        MystifyPlaybackService.activeInstance?.onImmediateControl(optimisticPlaying = true)
                        MystifyNative.playerCommand("previous")
                        MystifyPlaybackService.activeInstance?.scheduleFollowUpSync()
                    }
                    MystifyPlaybackService.ACTION_TOGGLE -> {
                        val svc = MystifyPlaybackService.activeInstance
                        val currentlyPlaying = svc?.lastKnownPlaying()
                        if (currentlyPlaying != null) {
                            svc.onImmediateControl(optimisticPlaying = !currentlyPlaying)
                        }
                        if (currentlyPlaying != true) {
                            svc?.ensureFocusForPlayback()
                        }
                        MystifyNative.playerCommand("toggle")
                        if (svc != null) {
                            svc.scheduleFollowUpSync()
                        } else {
                            // Service wasn't running — refresh widget snapshot directly.
                            val snap = MystifyNative.playerSnapshot()
                            MystifyPlayerWidgetProvider.updateAllWidgets(appContext, snap)
                            if (snap.playing) {
                                MystifyPlaybackService.startIfNeeded(appContext)
                            }
                        }
                    }
                    MystifyPlaybackService.ACTION_NEXT -> {
                        MystifyPlaybackService.activeInstance?.onImmediateControl(optimisticPlaying = true)
                        MystifyNative.playerCommand("next")
                        MystifyPlaybackService.activeInstance?.scheduleFollowUpSync()
                    }
                    MystifyPlaybackService.ACTION_STOP -> {
                        val svc = MystifyPlaybackService.activeInstance
                        if (svc != null) {
                            svc.stopPlaybackAndDismiss()
                        } else {
                            MystifyNative.playerCommand("stop")
                            MystifyPlayerWidgetProvider.updateAllWidgets(
                                appContext,
                                MystifyNative.playerSnapshot().copy(playing = false, audioLoading = false),
                            )
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
