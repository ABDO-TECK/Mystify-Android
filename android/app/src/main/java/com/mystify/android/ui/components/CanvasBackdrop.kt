package com.mystify.android.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.mystify.android.core.CanvasData
import java.io.File

/**
 * Full-bleed Spotify Canvas backdrop supporting cached looping MP4/WebM video via native
 * [MediaPlayer] + [TextureView] (zero extra APK bloat) and Coil image/GIF fallback.
 */
@Composable
fun CanvasBackdrop(
    canvas: CanvasData?,
    isPlaying: Boolean,
    dimExtra: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (canvas == null || !canvas.hasCanvas) return

    val localFile = canvas.localPath?.takeIf { it.isNotEmpty() }?.let(::File)?.takeIf { it.exists() && it.length() > 0L }

    Box(modifier = modifier.fillMaxSize()) {
        if (canvas.isVideo && localFile != null) {
            CanvasVideoSurface(
                filePath = localFile.absolutePath,
                isPlaying = isPlaying,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val imageModel: Any? = localFile ?: canvas.url?.takeIf { it.isNotEmpty() }
            if (imageModel != null) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Cinema-grade legibility scrim: open and vivid during full-screen video,
        // richer behind lyrics/queue text.
        val scrimBrush = if (dimExtra) {
            Brush.verticalGradient(
                0.0f to Color.Black.copy(alpha = 0.72f),
                0.45f to Color.Black.copy(alpha = 0.64f),
                1.0f to Color.Black.copy(alpha = 0.88f),
            )
        } else {
            Brush.verticalGradient(
                0.0f to Color.Black.copy(alpha = 0.28f),
                0.22f to Color.Black.copy(alpha = 0.04f),
                0.56f to Color.Black.copy(alpha = 0.10f),
                1.0f to Color.Black.copy(alpha = 0.78f),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimBrush)
        )
    }
}

private class CanvasPlayerHolder {
    var player: MediaPlayer? = null
    var surface: Surface? = null
    var prepared: Boolean = false
    var released: Boolean = false

    fun release() {
        if (released) return
        released = true
        prepared = false
        runCatching { player?.stop() }
        runCatching { player?.reset() }
        runCatching { player?.release() }
        player = null
        runCatching { surface?.release() }
        surface = null
    }
}

@Composable
private fun CanvasVideoSurface(
    filePath: String,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val holder = remember(filePath) { CanvasPlayerHolder() }
    var videoW by remember(filePath) { mutableIntStateOf(0) }
    var videoH by remember(filePath) { mutableIntStateOf(0) }
    var ready by remember(filePath) { mutableStateOf(false) }

    LaunchedEffect(isPlaying, ready, filePath) {
        if (!ready || holder.released) return@LaunchedEffect
        val mp = holder.player ?: return@LaunchedEffect
        runCatching {
            if (isPlaying && !mp.isPlaying) {
                mp.start()
            } else if (!isPlaying && mp.isPlaying) {
                mp.pause()
            }
        }
    }

    DisposableEffect(filePath) {
        onDispose {
            holder.release()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextureView(context).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        if (holder.released) return
                        holder.release()
                        holder.released = false
                        val surface = Surface(st)
                        holder.surface = surface
                        runCatching {
                            val mp = MediaPlayer()
                            holder.player = mp
                            mp.setDataSource(filePath)
                            mp.setSurface(surface)
                            mp.isLooping = true
                            mp.setVolume(0f, 0f)
                            mp.setOnVideoSizeChangedListener { _, w, h ->
                                videoW = w
                                videoH = h
                                applyCenterCrop(this@apply, w, h)
                            }
                            mp.setOnPreparedListener { preparedMp ->
                                if (holder.released) return@setOnPreparedListener
                                holder.prepared = true
                                ready = true
                                if (isPlaying) {
                                    runCatching { preparedMp.start() }
                                }
                            }
                            mp.prepareAsync()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                        if (videoW > 0 && videoH > 0) {
                            applyCenterCrop(this@apply, videoW, videoH)
                        }
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        ready = false
                        holder.release()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        },
        update = { view ->
            if (videoW > 0 && videoH > 0) {
                applyCenterCrop(view, videoW, videoH)
            }
        },
    )
}

private fun applyCenterCrop(view: TextureView, videoW: Int, videoH: Int) {
    val viewW = view.width.toFloat()
    val viewH = view.height.toFloat()
    if (viewW <= 0f || viewH <= 0f || videoW <= 0 || videoH <= 0) return

    val scaleX = videoW / viewW
    val scaleY = videoH / viewH
    val maxScale = maxOf(scaleX, scaleY)
    if (maxScale <= 0f) return

    // Preserve aspect ratio while filling the full viewport (center crop).
    val finalScaleX = (videoW / viewW) / minOf(scaleX, scaleY)
    val finalScaleY = (videoH / viewH) / minOf(scaleX, scaleY)
    val matrix = Matrix().apply {
        setScale(finalScaleX, finalScaleY, viewW * 0.5f, viewH * 0.5f)
    }
    view.setTransform(matrix)
}
