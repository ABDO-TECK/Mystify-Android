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
 * Lightweight, responsive, security-hardened Home Screen Widget driven by `MystifyPlaybackService`.
 * Uses immutable broadcast `PendingIntent`s targeting our non-exported `MystifyMediaActionReceiver`
 * so buttons respond immediately even when the app is paused or backgrounded on Android 12–15.
 */
class MystifyPlayerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedTitle = prefs.getString(KEY_TITLE, null)
            ?: lastSnapshot.nowPlaying?.title?.takeIf { it.isNotBlank() }
        val cachedArtist = prefs.getString(KEY_ARTIST, null)
            ?: lastSnapshot.nowPlaying?.artists?.takeIf { it.isNotBlank() }
        val cachedPlaying = if (prefs.contains(KEY_PLAYING)) {
            prefs.getBoolean(KEY_PLAYING, false)
        } else {
            lastSnapshot.playing
        }
        val views = buildViews(context, cachedTitle, cachedArtist, cachedPlaying)
        for (id in appWidgetIds) {
            runCatching { appWidgetManager.updateAppWidget(id, views) }
        }
    }

    companion object {
        private const val PREFS_NAME = "mystify_widget_cache"
        private const val KEY_TITLE = "title"
        private const val KEY_ARTIST = "artist"
        private const val KEY_PLAYING = "playing"

        @Volatile
        private var lastSnapshot: PlayerSnapshot = PlayerSnapshot()
        @Volatile
        private var lastRenderKey: String = ""

        fun updateAllWidgets(context: Context, snapshot: PlayerSnapshot, force: Boolean = false) {
            lastSnapshot = snapshot
            val title = snapshot.nowPlaying?.title?.ifBlank { null }
            val artist = snapshot.nowPlaying?.artists?.ifBlank { null }
            val key = "${title.orEmpty()}|${artist.orEmpty()}|${snapshot.playing}"
            if (!force && key == lastRenderKey) return
            lastRenderKey = key

            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_TITLE, title)
                .putString(KEY_ARTIST, artist)
                .putBoolean(KEY_PLAYING, snapshot.playing)
                .apply()

            val manager = AppWidgetManager.getInstance(context) ?: return
            val component = ComponentName(context, MystifyPlayerWidgetProvider::class.java)
            val ids = runCatching { manager.getAppWidgetIds(component) }.getOrNull() ?: return
            if (ids.isEmpty()) return
            val views = buildViews(context, title, artist, snapshot.playing)
            runCatching { manager.updateAppWidget(ids, views) }
        }

        private fun actionBroadcastIntent(context: Context, requestCode: Int, action: String): PendingIntent {
            val intent = Intent(context, MystifyMediaActionReceiver::class.java).setAction(action)
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun buildViews(
            context: Context,
            rawTitle: String?,
            rawArtist: String?,
            playing: Boolean,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.mystify_player_widget)
            val title = rawTitle?.ifBlank { context.getString(R.string.app_name) }
                ?: context.getString(R.string.app_name)
            val artist = rawArtist?.ifBlank { context.getString(R.string.notification_ready) }
                ?: context.getString(R.string.notification_ready)

            views.setTextViewText(R.id.widget_title, title.take(120))
            views.setTextViewText(R.id.widget_artist, artist.take(120))
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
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
                actionBroadcastIntent(context, 11, MystifyPlaybackService.ACTION_PREV),
            )
            views.setOnClickPendingIntent(
                R.id.widget_play_pause,
                actionBroadcastIntent(context, 12, MystifyPlaybackService.ACTION_TOGGLE),
            )
            views.setOnClickPendingIntent(
                R.id.widget_next,
                actionBroadcastIntent(context, 13, MystifyPlaybackService.ACTION_NEXT),
            )
            return views
        }
    }
}
