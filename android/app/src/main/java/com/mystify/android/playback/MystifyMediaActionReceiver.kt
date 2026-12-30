package com.mystify.android.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Non-exported broadcast receiver for Notification & Home Screen Widget playback buttons.
 *
 * Delegates to [MystifyColdStartHelper] so tapping Play/Pause/Next/Prev works instantaneously
 * whether the app is foregrounded, paused in the background, or completely closed.
 */
class MystifyMediaActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext
        val pendingResult = goAsync()

        receiverScope.launch {
            try {
                MystifyColdStartHelper.handleColdStartAction(appContext, action)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
