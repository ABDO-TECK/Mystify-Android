package com.mystify.android.playback

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.mystify.android.MainActivity
import com.mystify.android.R
import com.mystify.android.core.PlayerSnapshot

/**
 * Lightweight, security-hardened Home Screen Widget driven by `MystifyPlaybackService`.
 * Uses immutable `PendingIntent`s targeting our non-exported playback service.
 */
class MystifyPlayerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val views = buildViews(context, lastSnapshot)
        for (id in appWidgetIds) {
            runCatching { appWidgetManager.updateAppWidget(id, views) }
        }
    }

    companion object {
        @Volatile
        private var lastSnapshot: PlayerSnapshot = PlayerSnapshot()

        fun updateAllWidgets(context: Context, snapshot: PlayerSnapshot) {
            lastSnapshot = snapshot
            val manager = AppWidgetManager.getInstance(context) ?: return
            val component = ComponentName(context, MystifyPlayerWidgetProvider::class.java)
            val ids = runCatching { manager.getAppWidgetIds(component) }.getOrNull() ?: return
            if (ids.isEmpty()) return
            val views = buildViews(context, snapshot)
            runCatching { manager.updateAppWidget(ids, views) }
        }

        private fun servicePendingIntent(context: Context, requestCode: Int, action: String): PendingIntent {
            val intent = Intent(context, MystifyPlaybackService::class.java).setAction(action)
            return PendingIntent.getService(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun buildViews(context: Context, snap: PlayerSnapshot): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.mystify_player_widget)
            val title = snap.nowPlaying?.title?.ifBlank { context.getString(R.string.app_name) }
                ?: context.getString(R.string.app_name)
            val artist = snap.nowPlaying?.artists?.ifBlank { context.getString(R.string.notification_ready) }
                ?: context.getString(R.string.notification_ready)

            views.setTextViewText(R.id.widget_title, title.take(120))
            views.setTextViewText(R.id.widget_artist, artist.take(120))
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (snap.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            )

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPi = PendingIntent.getActivity(
                context,
                10,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPi)
            views.setOnClickPendingIntent(
                R.id.widget_prev,
                servicePendingIntent(context, 11, MystifyPlaybackService.ACTION_PREV),
            )
            views.setOnClickPendingIntent(
                R.id.widget_play_pause,
                servicePendingIntent(context, 12, MystifyPlaybackService.ACTION_TOGGLE),
            )
            views.setOnClickPendingIntent(
                R.id.widget_next,
                servicePendingIntent(context, 13, MystifyPlaybackService.ACTION_NEXT),
            )
            return views
        }
    }
}
