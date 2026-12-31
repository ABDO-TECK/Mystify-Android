package com.mystify.android.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.runtime.Immutable
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Multi-color palette extracted from a track's cover artwork so both the app theme
 * and the Now Playing Stage blend cohesive hues instead of a single flat tint.
 */
@Immutable
data class ExtractedCoverPalette(
    val primaryRgb: Int,
    val secondaryRgb: Int,
    val tertiaryRgb: Int,
    val deepRgb: Int,
)

private val coverPaletteCache = LruCache<String, ExtractedCoverPalette>(64)

private fun rgbToHsvTriple(rgb: Int): FloatArray {
    val r = ((rgb ushr 16) and 0xFF) / 255f
    val g = ((rgb ushr 8) and 0xFF) / 255f
    val b = (rgb and 0xFF) / 255f
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val d = maxC - minC
    val h = when {
        d <= 1e-5f -> 0f
        maxC == r -> 60f * (((g - b) / d) % 6f)
        maxC == g -> 60f * (((b - r) / d) + 2f)
        else -> 60f * (((r - g) / d) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    val s = if (maxC <= 1e-5f) 0f else d / maxC
    return floatArrayOf(h, s, maxC)
}

private fun hsvToRgbInt(hDeg: Float, s: Float, v: Float): Int {
    val hh = ((hDeg % 360f) + 360f) % 360f
    val ss = s.coerceIn(0f, 1f)
    val vv = v.coerceIn(0f, 1f)
    val c = vv * ss
    val x = c * (1f - abs(((hh / 60f) % 2f) - 1f))
    val m = vv - c
    val (r1, g1, b1) = when {
        hh < 60f -> Triple(c, x, 0f)
        hh < 120f -> Triple(x, c, 0f)
        hh < 180f -> Triple(0f, c, x)
        hh < 240f -> Triple(0f, x, c)
        hh < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    val r = ((r1 + m) * 255f).toInt().coerceIn(0, 255)
    val g = ((g1 + m) * 255f).toInt().coerceIn(0, 255)
    val b = ((b1 + m) * 255f).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

private fun hueDistance(a: Float, b: Float): Float {
    val d = abs(a - b) % 360f
    return if (d > 180f) 360f - d else d
}

private fun mixRgb(a: Int, b: Int, t: Float): Int {
    val f = t.coerceIn(0f, 1f)
    val ar = (a ushr 16) and 0xFF
    val ag = (a ushr 8) and 0xFF
    val ab = a and 0xFF
    val br = (b ushr 16) and 0xFF
    val bg = (b ushr 8) and 0xFF
    val bb = b and 0xFF
    val r = (ar + (br - ar) * f).toInt().coerceIn(0, 255)
    val g = (ag + (bg - ag) * f).toInt().coerceIn(0, 255)
    val bl = (ab + (bb - ab) * f).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
}

/**
 * Upstream Mystify v0.10.2 neutral-artwork guard (#189): avoids amplifying JPEG noise or
 * inventing fake hues for black, white, or monochrome album covers.
 */
fun isNeutralArtworkChroma(saturation: Float, value: Float): Boolean =
    !saturation.isFinite() || !value.isFinite() || (saturation * value) <= 0.025f || value < 0.055f

/**
 * Generates an instant harmonious multi-color fallback palette from a single cover RGB int
 * (used immediately while Coil decodes the artwork thumbnail or when a track has no art URL).
 * Neutral monochrome covers stay pure grayscale (`r == g == b`).
 */
fun fallbackCoverPaletteFromRgb(rgb: Int): ExtractedCoverPalette {
    val hsv = rgbToHsvTriple(rgb)
    if (isNeutralArtworkChroma(hsv[1], hsv[2])) {
        val baseV = (0.16f + hsv[2] * 0.42f).coerceIn(0.14f, 0.62f)
        val p = hsvToRgbInt(0f, 0f, baseV)
        val s = hsvToRgbInt(0f, 0f, (baseV * 0.78f).coerceIn(0.10f, 0.48f))
        val t = hsvToRgbInt(0f, 0f, (baseV * 0.60f).coerceIn(0.08f, 0.36f))
        val d = hsvToRgbInt(0f, 0f, (0.04f + hsv[2] * 0.14f).coerceIn(0.04f, 0.18f))
        return ExtractedCoverPalette(
            primaryRgb = p,
            secondaryRgb = s,
            tertiaryRgb = t,
            deepRgb = d,
        )
    }
    val sat = (hsv[1] * (1f + 0.65f * (1f - hsv[1]))).coerceIn(0.24f, 0.88f)
    val valPrimary = (hsv[2] * 1.15f).coerceIn(0.42f, 0.88f)
    val primary = hsvToRgbInt(hsv[0], sat, valPrimary)
    val secondary = hsvToRgbInt(hsv[0] + 38f, (sat * 0.92f).coerceIn(0.22f, 0.84f), (valPrimary * 0.92f).coerceIn(0.38f, 0.86f))
    val tertiary = hsvToRgbInt(hsv[0] - 42f, (sat * 0.86f).coerceIn(0.20f, 0.80f), (valPrimary * 0.86f).coerceIn(0.34f, 0.82f))
    val deep = hsvToRgbInt(hsv[0] + 10f, (sat * 0.72f).coerceIn(0.18f, 0.72f), 0.16f)
    return ExtractedCoverPalette(
        primaryRgb = primary,
        secondaryRgb = secondary,
        tertiaryRgb = tertiary,
        deepRgb = deep,
    )
}

/**
 * Pure Kotlin dominant multi-color extractor using 24 hue buckets weighted by vibrancy,
 * balanced luminance, and slight center preference so cover borders don't dominate.
 */
fun extractSmartCoverPaletteFromPixels(
    pixels: IntArray,
    width: Int,
    height: Int,
): ExtractedCoverPalette? {
    if (pixels.isEmpty() || width <= 0 || height <= 0) return null
    val bucketCount = 24
    val weightSum = DoubleArray(bucketCount)
    val rSum = DoubleArray(bucketCount)
    val gSum = DoubleArray(bucketCount)
    val bSum = DoubleArray(bucketCount)
    var totalRgbWeight = 0.0
    var neutralR = 0.0
    var neutralG = 0.0
    var neutralB = 0.0
    var opaqueCount = 0

    val count = min(pixels.size, width * height)
    val cx = (width - 1) * 0.5f
    val cy = (height - 1) * 0.5f
    val maxDist = max(1f, kotlin.math.sqrt(cx * cx + cy * cy))

    for (i in 0 until count) {
        val px = pixels[i]
        val alpha = (px ushr 24) and 0xFF
        if (alpha < 180) continue
        opaqueCount++

        val r = (px ushr 16) and 0xFF
        val g = (px ushr 8) and 0xFF
        val b = px and 0xFF
        val hsv = rgbToHsvTriple(px)
        val h = hsv[0]
        val s = hsv[1]
        val v = hsv[2]

        val x = (i % width).toFloat()
        val y = (i / width).toFloat()
        val dist = kotlin.math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / maxDist
        val centerWeight = (1.15 - 0.35 * dist).coerceAtLeast(0.65)

        val wAll = centerWeight * (0.4 + v)
        neutralR += r * wAll
        neutralG += g * wAll
        neutralB += b * wAll
        totalRgbWeight += wAll

        // Skip near-black and washed-out white pixels when scoring vibrant hue buckets.
        if (v < 0.14f || (v > 0.94f && s < 0.12f) || s < 0.12f) continue

        val lumaWeight = 1.0 - abs(v - 0.58) * 1.15
        val satWeight = s.toDouble().pow(1.3)
        val score = (satWeight * lumaWeight.coerceAtLeast(0.22) * centerWeight).coerceAtLeast(0.01)
        val bucket = ((h / 15f).toInt()).coerceIn(0, bucketCount - 1)

        weightSum[bucket] += score
        rSum[bucket] += r * score
        gSum[bucket] += g * score
        bSum[bucket] += b * score
    }

    if (opaqueCount == 0 || totalRgbWeight <= 0.0) return null

    fun bucketAvgRgb(idx: Int): Int {
        val ws = weightSum[idx].coerceAtLeast(1e-6)
        val r = (rSum[idx] / ws).toInt().coerceIn(0, 255)
        val g = (gSum[idx] / ws).toInt().coerceIn(0, 255)
        val b = (bSum[idx] / ws).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    val ranked = (0 until bucketCount)
        .filter { weightSum[it] > 0.0 }
        .sortedByDescending { weightSum[it] }

    if (ranked.isEmpty()) {
        val avgLuma = ((0.2126 * neutralR + 0.7152 * neutralG + 0.0722 * neutralB) / totalRgbWeight)
            .toInt()
            .coerceIn(0, 255)
        return fallbackCoverPaletteFromRgb((0xFF shl 24) or (avgLuma shl 16) or (avgLuma shl 8) or avgLuma)
    }

    val primaryIdx = ranked.first()
    val primaryRgb = bucketAvgRgb(primaryIdx)
    val primaryHsv = rgbToHsvTriple(primaryRgb)

    val secondaryIdx = ranked.drop(1).firstOrNull { idx ->
        hueDistance(idx * 15f + 7.5f, primaryHsv[0]) >= 35f && weightSum[idx] >= weightSum[primaryIdx] * 0.14
    }
    val secondaryRgb = if (secondaryIdx != null) {
        bucketAvgRgb(secondaryIdx)
    } else {
        hsvToRgbInt(primaryHsv[0] + 32f, primaryHsv[1].coerceIn(0.32f, 0.80f), primaryHsv[2].coerceIn(0.45f, 0.88f))
    }
    val secondaryHsv = rgbToHsvTriple(secondaryRgb)

    val tertiaryIdx = ranked.drop(1).firstOrNull { idx ->
        val h = idx * 15f + 7.5f
        idx != secondaryIdx &&
            hueDistance(h, primaryHsv[0]) >= 35f &&
            hueDistance(h, secondaryHsv[0]) >= 35f &&
            weightSum[idx] >= weightSum[primaryIdx] * 0.10
    }
    val tertiaryRgb = if (tertiaryIdx != null) {
        bucketAvgRgb(tertiaryIdx)
    } else {
        mixRgb(primaryRgb, secondaryRgb, 0.5f)
    }

    val deepBlend = mixRgb(primaryRgb, secondaryRgb, 0.35f)
    val deepHsv = rgbToHsvTriple(deepBlend)
    val deepRgb = hsvToRgbInt(deepHsv[0], deepHsv[1].coerceIn(0.28f, 0.72f), 0.16f)

    return ExtractedCoverPalette(
        primaryRgb = primaryRgb,
        secondaryRgb = secondaryRgb,
        tertiaryRgb = tertiaryRgb,
        deepRgb = deepRgb,
    )
}

private fun drawableToSmallBitmap(drawable: Drawable, targetSize: Int = 48): Bitmap? {
    if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
        val bmp = drawable.bitmap
        val software = if (bmp.config == Bitmap.Config.HARDWARE) {
            bmp.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bmp
        }
        return if (software != null && (software.width > targetSize || software.height > targetSize)) {
            Bitmap.createScaledBitmap(software, targetSize, targetSize, true)
        } else {
            software
        }
    }
    val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    drawable.setBounds(0, 0, targetSize, targetSize)
    drawable.draw(canvas)
    return out
}

/**
 * Loads a tiny 48x48 software copy of [artUrl] via Coil's existing cache and extracts a rich
 * multi-color palette. Safe across playlists, liked songs, albums, search, offline, and Connect.
 */
suspend fun extractCoverPaletteFromUrl(
    context: Context,
    artUrl: String?,
): ExtractedCoverPalette? {
    val cleanUrl = artUrl?.trim().orEmpty()
    if (cleanUrl.isEmpty()) return null
    coverPaletteCache.get(cleanUrl)?.let { return it }

    return withContext(Dispatchers.Default) {
        runCatching {
            val request = ImageRequest.Builder(context)
                .data(cleanUrl)
                .size(48, 48)
                .allowHardware(false)
                .build()
            val result = withTimeoutOrNull(4_000L) {
                context.imageLoader.execute(request)
            } ?: return@runCatching null
            if (result !is SuccessResult) return@runCatching null
            val bmp = drawableToSmallBitmap(result.drawable, 48) ?: return@runCatching null
            val w = bmp.width
            val h = bmp.height
            if (w <= 0 || h <= 0) return@runCatching null
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            val palette = extractSmartCoverPaletteFromPixels(pixels, w, h)
            if (palette != null) {
                coverPaletteCache.put(cleanUrl, palette)
            }
            palette
        }.getOrNull()
    }
}
