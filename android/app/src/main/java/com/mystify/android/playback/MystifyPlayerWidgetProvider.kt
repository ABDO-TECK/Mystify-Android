package com.mystify.android.playback

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.widget.RemoteViews
import com.mystify.android.MainActivity
import com.mystify.android.R
import com.mystify.android.core.PlaybackStateStore
import com.mystify.android.core.PlayerSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.net.URL

/**
 * Liquid Glass Home Screen Widget with downsampled rounded cover art, disk-cached artwork
 * persistence across app restarts, and cold-start playback via `MystifyMediaActionReceiver`.
 */
class MystifyPlayerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedState = PlaybackStateStore.load(context)
        val cachedTitle = prefs.getString(KEY_TITLE, null)?.takeIf { it.isNotBlank() }
            ?: savedState?.track?.title?.takeIf { it.isNotBlank() }
            ?: lastSnapshot.nowPlaying?.title?.takeIf { it.isNotBlank() }
        val cachedArtist = prefs.getString(KEY_ARTIST, null)?.takeIf { it.isNotBlank() }
            ?: savedState?.track?.artists?.takeIf { it.isNotBlank() }
            ?: lastSnapshot.nowPlaying?.artists?.takeIf { it.isNotBlank() }
        val cachedPlaying = if (prefs.contains(KEY_PLAYING)) {
            prefs.getBoolean(KEY_PLAYING, false)
        } else {
            lastSnapshot.playing
        }
        val cachedArt = loadCachedRoundedArt(context)
        val views = buildViews(context, cachedTitle, cachedArtist, cachedPlaying, cachedArt)
        for (id in appWidgetIds) {
            runCatching { appWidgetManager.updateAppWidget(id, views) }
        }
    }

    companion object {
        private const val PREFS_NAME = "mystify_widget_cache"
        private const val KEY_TITLE = "title"
        private const val KEY_ARTIST = "artist"
        private const val KEY_ART_URL = "art_url"
        private const val KEY_PLAYING = "playing"
        private const val ART_FILENAME = "widget_art.png"
        private const val MAX_ART_PX = 160

        private val artScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        @Volatile
        private var lastSnapshot: PlayerSnapshot = PlayerSnapshot()
        @Volatile
        private var lastRenderKey: String = ""
        @Volatile
        private var lastArtUrlFetched: String = ""
        @Volatile
        private var inMemoryArt: Bitmap? = null

        fun updateAllWidgets(context: Context, snapshot: PlayerSnapshot, force: Boolean = false) {
            val appContext = context.applicationContext
            lastSnapshot = snapshot
            val title = snapshot.nowPlaying?.title?.ifBlank { null }
            val artist = snapshot.nowPlaying?.artists?.ifBlank { null }
            val artUrl = snapshot.nowPlaying?.artUrl?.ifBlank { null }
            val key = "${title.orEmpty()}|${artist.orEmpty()}|${artUrl.orEmpty()}|${snapshot.playing}"
            if (!force && key == lastRenderKey) return
            lastRenderKey = key

            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val prevUrl = prefs.getString(KEY_ART_URL, null)
            prefs.edit()
                .putString(KEY_TITLE, title)
                .putString(KEY_ARTIST, artist)
                .putString(KEY_ART_URL, artUrl)
                .putBoolean(KEY_PLAYING, snapshot.playing)
                .apply()

            val currentArt = when {
                artUrl.isNullOrBlank() -> null
                artUrl == prevUrl && inMemoryArt != null && !inMemoryArt!!.isRecycled -> inMemoryArt
                artUrl == prevUrl -> loadCachedRoundedArt(appContext).also { inMemoryArt = it }
                else -> inMemoryArt?.takeUnless { it.isRecycled }
            }

            pushViews(appContext, title, artist, snapshot.playing, currentArt)

            if (!artUrl.isNullOrBlank() && (artUrl != lastArtUrlFetched || currentArt == null)) {
                lastArtUrlFetched = artUrl
                artScope.launch {
                    val bmp = downloadAndCacheRoundedArt(appContext, artUrl)
                    if (bmp != null) {
                        inMemoryArt = bmp
                        pushViews(appContext, title, artist, lastSnapshot.playing, bmp)
                    }
                }
            }
        }

        private fun pushViews(
            context: Context,
            title: String?,
            artist: String?,
            playing: Boolean,
            artBitmap: Bitmap?,
        ) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val component = ComponentName(context, MystifyPlayerWidgetProvider::class.java)
            val ids = runCatching { manager.getAppWidgetIds(component) }.getOrNull() ?: return
            if (ids.isEmpty()) return
            val views = buildViews(context, title, artist, playing, artBitmap)
            runCatching { manager.updateAppWidget(ids, views) }
        }

        private fun loadCachedRoundedArt(context: Context): Bitmap? = runCatching {
            val file = File(context.cacheDir, ART_FILENAME)
            if (!file.isFile || file.length() == 0L) return@runCatching null
            BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()

        private fun downloadAndCacheRoundedArt(context: Context, url: String): Bitmap? = runCatching {
            val conn = URL(url).openConnection().apply {
                connectTimeout = 5_000
                readTimeout = 5_000
            }
            val rawBytes = conn.getInputStream().use { it.readBytes() }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > MAX_ART_PX * 2 || bounds.outHeight / sample > MAX_ART_PX * 2) {
                sample *= 2
            }
            val decoded = BitmapFactory.decodeByteArray(
                rawBytes,
                0,
                rawBytes.size,
                BitmapFactory.Options().apply { inSampleSize = sample },
            ) ?: return@runCatching null
            val rounded = makeRoundedSquare(decoded, MAX_ART_PX, radiusPx = 30f)
            if (decoded !== rounded) decoded.recycle()
            runCatching {
                File(context.cacheDir, ART_FILENAME).outputStream().use { out ->
                    rounded.compress(Bitmap.CompressFormat.PNG, 92, out)
                }
            }
            rounded
        }.getOrNull()

        private fun makeRoundedSquare(src: Bitmap, sizePx: Int, radiusPx: Float): Bitmap {
            val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val scale = maxOf(
                sizePx.toFloat() / src.width.coerceAtLeast(1),
                sizePx.toFloat() / src.height.coerceAtLeast(1),
            )
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate(
                    (sizePx - src.width * scale) * 0.5f,
                    (sizePx - src.height * scale) * 0.5f,
                )
            }
            shader.setLocalMatrix(matrix)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
            canvas.drawRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), radiusPx, radiusPx, paint)
            return out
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
            artBitmap: Bitmap?,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.mystify_player_widget)
            val title = rawTitle?.ifBlank { context.getString(R.string.app_name) }
                ?: context.getString(R.string.app_name)
            val artist = rawArtist?.ifBlank { context.getString(R.string.notification_ready) }
                ?: context.getString(R.string.notification_ready)

            views.setTextViewText(R.id.widget_title, title.take(120))
            views.setTextViewText(R.id.widget_artist, artist.take(120))
            if (artBitmap != null && !artBitmap.isRecycled) {
                views.setImageViewBitmap(R.id.widget_logo, artBitmap)
            } else {
                views.setImageViewResource(R.id.widget_logo, R.drawable.mystify_logo)
            }
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (playing) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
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
