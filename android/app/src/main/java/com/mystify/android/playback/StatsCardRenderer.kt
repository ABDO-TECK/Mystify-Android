package com.mystify.android.playback

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.mystify.android.BuildConfig
import com.mystify.android.R
import com.mystify.android.core.ListeningStatsSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Renders a 1080x1350 Liquid Glass Listening Stats Card PNG and shares it via [FileProvider].
 */
object StatsCardRenderer {
    suspend fun renderAndGetUri(
        context: Context,
        username: String,
        stats: ListeningStatsSummary,
    ): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val w = 1080
            val h = 1350
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            // Deep Liquid Glass diagonal gradient
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w * 0.25f, h.toFloat(),
                    intArrayOf(Color.parseColor("#211C38"), Color.parseColor("#090911")),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

            // Top-right radial ambient glow
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w * 0.72f, h * 0.08f, w * 0.95f,
                    intArrayOf(Color.argb(120, 0x80, 0x56, 0xFA), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), glowPaint)

            val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FAF9FF")
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#B9B7CB")
                typeface = Typeface.DEFAULT
            }
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#C0ADFF")
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(28, 255, 255, 255)
            }
            val glassBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(56, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }

            // Header
            whitePaint.textSize = 68f
            canvas.drawText(context.getString(R.string.app_name), 76f, 130f, whitePaint)
            mutedPaint.textSize = 34f
            canvas.drawText(context.getString(R.string.stats_card_subtitle, username), 76f, 182f, mutedPaint)

            // 3 Stat Tiles
            val tileTop = 240f
            val tileH = 170f
            val tileGap = 24f
            val tileW = (w - 152f - tileGap * 2) / 3f
            val metrics = listOf(
                "${stats.totalPlays}" to context.getString(R.string.p7_stat_plays).uppercase(),
                context.getString(R.string.stats_minutes_short, stats.totalMinutes) to context.getString(R.string.p7_stat_minutes).uppercase(),
                "${stats.uniqueArtists}" to context.getString(R.string.p7_stat_artists).uppercase(),
            )
            metrics.forEachIndexed { idx, (valStr, label) ->
                val left = 76f + idx * (tileW + tileGap)
                val rect = RectF(left, tileTop, left + tileW, tileTop + tileH)
                canvas.drawRoundRect(rect, 32f, 32f, glassPaint)
                canvas.drawRoundRect(rect, 32f, 32f, glassBorder)
                accentPaint.textSize = 56f
                canvas.drawText(valStr, left + 28f, tileTop + 88f, accentPaint)
                mutedPaint.textSize = 24f
                canvas.drawText(label, left + 28f, tileTop + 132f, mutedPaint)
            }

            // Top Tracks panel
            val tracksRect = RectF(76f, 460f, w - 76f, 920f)
            canvas.drawRoundRect(tracksRect, 36f, 36f, glassPaint)
            canvas.drawRoundRect(tracksRect, 36f, 36f, glassBorder)
            whitePaint.textSize = 38f
            canvas.drawText(context.getString(R.string.p7_top_tracks), 116f, 528f, whitePaint)

            stats.topTracks.take(5).forEachIndexed { i, entry ->
                val y = 602f + i * 68f
                accentPaint.textSize = 34f
                canvas.drawText("${i + 1}", 116f, y, accentPaint)
                whitePaint.textSize = 31f
                val title = if (entry.name.length > 30) entry.name.take(29) + "…" else entry.name
                canvas.drawText(title, 168f, y, whitePaint)
                mutedPaint.textSize = 26f
                val rightLabel = "${entry.playCount}×"
                val lw = mutedPaint.measureText(rightLabel)
                canvas.drawText(rightLabel, w - 116f - lw, y, mutedPaint)
            }

            // Top Artists panel
            val artistsRect = RectF(76f, 960f, w - 76f, 1220f)
            canvas.drawRoundRect(artistsRect, 36f, 36f, glassPaint)
            canvas.drawRoundRect(artistsRect, 36f, 36f, glassBorder)
            whitePaint.textSize = 38f
            canvas.drawText(context.getString(R.string.stats_top_artists), 116f, 1026f, whitePaint)

            stats.topArtists.take(3).forEachIndexed { i, entry ->
                val y = 1094f + i * 52f
                accentPaint.textSize = 30f
                canvas.drawText("${i + 1}.", 116f, y, accentPaint)
                whitePaint.textSize = 30f
                val name = if (entry.name.length > 32) entry.name.take(31) + "…" else entry.name
                canvas.drawText(name, 168f, y, whitePaint)
                mutedPaint.textSize = 24f
                val label = context.getString(R.string.stats_plays_count, entry.playCount)
                val lw = mutedPaint.measureText(label)
                canvas.drawText(label, w - 116f - lw, y, mutedPaint)
            }

            // Footer stamp
            mutedPaint.textSize = 26f
            val stamp = "Mystify Android · v${BuildConfig.VERSION_NAME}"
            canvas.drawText(stamp, (w - mutedPaint.measureText(stamp)) * 0.5f, 1298f, mutedPaint)

            val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(outDir, "mystify_stats.png")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
            }
            bitmap.recycle()
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }.getOrNull()
    }

    fun shareFileUri(context: Context, uri: Uri, mimeType: String, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
