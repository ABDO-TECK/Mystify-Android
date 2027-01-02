package com.mystify.android.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import kotlin.math.min

/**
 * Quality tiers for Liquid Glass optics matching upstream Mystify v0.10.0 (`High` / `Reduced` / `Low`).
 * Lower tiers skip outer shadow shading and reduce blur/refraction cost for smoother high-Hz scrolling.
 */
enum class GlassQuality(val id: String) {
    HIGH("high"),
    REDUCED("reduced"),
    LOW("low");

    companion object {
        fun fromId(raw: String?): GlassQuality = when (raw?.trim()?.lowercase()) {
            "medium", "reduced" -> REDUCED
            "low" -> LOW
            else -> HIGH
        }
    }
}

/**
 * Skips hardware AGSL `RuntimeShader` / `RenderEffect` backdrop passes on Android < 13
 * or when the user chooses Low glass strength for maximum smoothness on older devices.
 */
fun shouldUseHardwareGlassShader(sdkInt: Int, quality: GlassQuality): Boolean =
    sdkInt >= Build.VERSION_CODES.TIRAMISU && quality != GlassQuality.LOW

val LocalGlassQuality = compositionLocalOf { GlassQuality.HIGH }

/**
 * Pure guard preventing recursive or degenerate `GraphicsLayer` backdrop draws.
 */
fun canDrawBackdropLayer(
    width: Int,
    height: Int,
    hasRecorded: Boolean,
    isRecording: Boolean,
): Boolean = width > 0 && height > 0 && hasRecorded && !isRecording

/**
 * Pure guard ensuring a glass backdrop layer only draws when the source layer is ready,
 * bounds are non-degenerate, and an optical `RenderEffect` is currently attached.
 */
fun canDrawGlassBackdropContent(
    backdropReady: Boolean,
    width: Int,
    height: Int,
    hasEffect: Boolean,
): Boolean = backdropReady && width > 1 && height > 1 && hasEffect

/**
 * Pure translation resolver for drawing a captured backdrop aligned beneath a glass lens.
 * When [localOriginOffset] is supplied (e.g., GPU-translated bottom-bar water droplet),
 * returns `-localOriginOffset` directly so dragging stays locked to live pixels at 120 FPS.
 */
fun computeBackdropDrawTranslation(
    backdropRootOffset: Offset,
    liveWindowPos: Offset,
    extraOffsetY: Float,
    localOriginOffset: Offset? = null,
): Offset = if (localOriginOffset != null) {
    Offset(-localOriginOffset.x, -localOriginOffset.y)
} else {
    Offset(
        backdropRootOffset.x - liveWindowPos.x,
        backdropRootOffset.y - (liveWindowPos.y + extraOffsetY),
    )
}

/**
 * Shared backdrop capture holder enabling glass surfaces to refract the REAL rendered pixels
 * behind them, matching `vendor/rust-glass/src/gpu/glass.wgsl`.
 */
@Stable
class LiquidBackdropState internal constructor(
    val layer: GraphicsLayer,
) {
    var rootOffset: Offset by mutableStateOf(Offset.Zero)
    var rootSize: IntSize by mutableStateOf(IntSize.Zero)
    var hasRecorded: Boolean by mutableStateOf(false)
        internal set
    internal var recordedFrames: Int = 0
    var isRecording: Boolean = false
        internal set

    fun invalidateCapture() {
        hasRecorded = false
        recordedFrames = 0
    }

    val isReady: Boolean
        get() = canDrawBackdropLayer(
            width = rootSize.width,
            height = rootSize.height,
            hasRecorded = hasRecorded,
            isRecording = isRecording,
        )
}

/**
 * Full scene backdrop (background + scrolling page content) used by floating sibling chrome
 * (`MystifyBottomBar`, `MiniPlayerBar`, `UndoBanner`, `LoginScreen` welcome panel).
 */
val LocalLiquidBackdrop = compositionLocalOf<LiquidBackdropState?> { null }

/**
 * Background-only backdrop (`MystifyBackground` + cover glow) used by in-content cards and
 * panels so nested `LiquidGlassSurface` composables NEVER trigger recursive `GraphicsLayer.record`.
 */
val LocalBackgroundBackdrop = compositionLocalOf<LiquidBackdropState?> { null }

/**
 * Marks subtrees currently being recorded inside [LocalLiquidBackdrop] so glass surfaces
 * automatically bind to [LocalBackgroundBackdrop] instead of recording themselves.
 */
val LocalInsideContentBackdrop = compositionLocalOf { false }

/**
 * Enforces upstream `rust-glass` glass-on-glass rule (`button.rs:204`):
 * controls nested inside an existing glass panel render as crisp translucent fills
 * rather than stacking double refraction.
 */
val LocalInsideGlassSurface = compositionLocalOf { false }

@Composable
fun rememberLiquidBackdropState(): LiquidBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidBackdropState(layer) }
}

/**
 * Captures the wrapped content subtree into [state.layer] before drawing it to screen.
 * When [enabled] is false, skips offscreen GPU recording and draws directly for maximum FPS.
 * When [freezeWhenRecorded] is true, captures a crisp frame once when [enabled] turns true
 * and avoids re-recording the full app on every animation frame while a modal slides over it.
 */
fun Modifier.liquidBackdropSource(
    state: LiquidBackdropState,
    enabled: Boolean = true,
    freezeWhenRecorded: Boolean = false,
): Modifier =
    this
        .onGloballyPositioned { coords ->
            val prevSize = state.rootSize
            state.rootOffset = coords.positionInWindow()
            state.rootSize = coords.size
            if (freezeWhenRecorded && prevSize != coords.size && state.hasRecorded) {
                state.hasRecorded = false
                state.recordedFrames = 0
            }
        }
        .drawWithContent {
            if (!enabled || size.width <= 1f || size.height <= 1f || state.isRecording) {
                if (!enabled && freezeWhenRecorded && state.hasRecorded) {
                    state.hasRecorded = false
                    state.recordedFrames = 0
                }
                drawContent()
                return@drawWithContent
            }
            if (freezeWhenRecorded && state.hasRecorded && state.recordedFrames >= 2) {
                drawContent()
                return@drawWithContent
            }
            state.isRecording = true
            val recordedOk = try {
                runCatching {
                    state.layer.record {
                        this@drawWithContent.drawContent()
                    }
                }.isSuccess
            } finally {
                state.isRecording = false
            }
            if (!recordedOk) {
                state.hasRecorded = false
                state.recordedFrames = 0
                drawContent()
                return@drawWithContent
            }
            state.recordedFrames += 1
            if (!state.hasRecorded) {
                state.hasRecorded = true
            }
            drawLayer(state.layer)
        }

/**
 * Non-snapshot mutable offset holder so scroll/slide/drag motion updates draw translation
 * without triggering Compose recompositions or invalidation storms.
 */
internal class OffsetRef(
    var x: Float = 0f,
    var y: Float = 0f,
)

/**
 * Computes the separable hardware Gaussian pre-blur radius (in pixels) chained BEFORE the AGSL
 * optical shader so `THICK`/`REGULAR` frosted glass stays silky smooth without undersampled
 * disk-blur ghosting artifacts. `CLEAR`, `LENS`, `BLOB`, and `LOW` quality return `0f`.
 */
fun computePreBlurRadiusPx(
    preset: GlassMaterialPreset,
    density: Float,
    quality: GlassQuality,
): Float {
    if (quality == GlassQuality.LOW || preset.blur <= 1f) return 0f
    val safeDensity = if (density.isFinite()) density.coerceIn(0.75f, 4.5f) else 1f
    val base = when (preset) {
        GlassMaterialPreset.THICK -> (preset.blur * safeDensity * 1.15f).coerceIn(0f, 34f)
        GlassMaterialPreset.REGULAR -> (preset.blur * safeDensity * 0.72f).coerceIn(0f, 16f)
        else -> 0f
    }
    val (scale, cap) = when (quality) {
        GlassQuality.HIGH -> 1f to if (preset == GlassMaterialPreset.THICK) 34f else 16f
        GlassQuality.REDUCED -> (if (preset == GlassMaterialPreset.THICK) 0.60f else 0.56f) to
            if (preset == GlassMaterialPreset.THICK) 18f else 10f
        GlassQuality.LOW -> 0f to 0f
    }
    return (base * scale).coerceIn(0f, cap)
}

/**
 * Dedicated constant Gaussian pre-blur radius (in pixels) for frosted overlay modals & sheets.
 * Never toggled during slide/scale animations so Android HWUI compiles and caches the
 * `RenderEffect` once for locked 120fps compositing without melting center content.
 */
fun computeOverlayPreBlurRadiusPx(
    density: Float,
    quality: GlassQuality,
): Float {
    if (quality == GlassQuality.LOW) return 0f
    val safeDensity = if (density.isFinite()) density.coerceIn(0.75f, 4.5f) else 1f
    val raw = when (quality) {
        GlassQuality.HIGH -> 9.5f * safeDensity
        GlassQuality.REDUCED -> 6.8f * safeDensity
        GlassQuality.LOW -> 0f
    }
    val cap = if (quality == GlassQuality.HIGH) 26f else 18f
    return raw.coerceIn(0f, cap)
}

/**
 * Quantized cache key for hardware AGSL `RenderEffect` instances so static or settled
 * glass panels reuse their compiled GPU effect at 120fps instead of rebuilding every frame.
 */
data class GlassEffectCacheKey(
    val width: Int,
    val height: Int,
    val cornerRadiusHalfPx: Int,
    val tintArgb: Int,
    val opacityBucket: Int,
    val glowBucket: Int,
    val glowX: Int,
    val glowY: Int,
    val presetOrdinal: Int,
    val isCapsule: Boolean,
    val isLight: Boolean,
    val qualityOrdinal: Int = 0,
    val preBlurHalfPx: Int = 0,
)

fun buildGlassEffectCacheKey(
    width: Int,
    height: Int,
    cornerRadiusPx: Float,
    tintArgb: Int,
    opacity: Float,
    glow: Float,
    glowX: Float,
    glowY: Float,
    preset: GlassMaterialPreset,
    isCapsule: Boolean,
    isLight: Boolean,
    qualityOrdinal: Int = 0,
    preBlurHalfPx: Int = 0,
): GlassEffectCacheKey = GlassEffectCacheKey(
    width = width,
    height = height,
    cornerRadiusHalfPx = (cornerRadiusPx * 2f).toInt(),
    tintArgb = tintArgb,
    opacityBucket = (opacity.coerceIn(0f, 1f) * 100f).toInt(),
    glowBucket = (glow.coerceIn(0f, 1f) * 50f).toInt(),
    glowX = glowX.toInt(),
    glowY = glowY.toInt(),
    presetOrdinal = preset.ordinal,
    isCapsule = isCapsule,
    isLight = isLight,
    qualityOrdinal = qualityOrdinal,
    preBlurHalfPx = preBlurHalfPx,
)

internal class GlassEffectCacheHolder(
    var key: GlassEffectCacheKey? = null,
    var effect: androidx.compose.ui.graphics.RenderEffect? = null,
)

/**
 * Draws a soft outer-only tinted drop shadow strictly OUTSIDE [shape] (`ClipOp.Difference`),
 * cached via `drawWithCache` so `Path`, `Paint`, and `BlurMaskFilter` are allocated only once
 * per size/color change rather than on every animation frame.
 */
fun Modifier.liquidOuterShadow(
    shape: Shape,
    shadowColor: Color,
    alpha: Float,
    radiusPx: Float,
    offsetYPx: Float,
): Modifier {
    if (alpha <= 0.01f || radiusPx <= 0.5f) return this
    return this.drawWithCache {
        if (size.width <= 1f || size.height <= 1f) {
            return@drawWithCache onDrawBehind { }
        }
        val outline = shape.createOutline(size, layoutDirection, this)
        val clipShapePath = Path().apply {
            when (outline) {
                is androidx.compose.ui.graphics.Outline.Rectangle -> addRect(outline.rect)
                is androidx.compose.ui.graphics.Outline.Rounded -> addRoundRect(outline.roundRect)
                is androidx.compose.ui.graphics.Outline.Generic -> addPath(outline.path)
            }
        }
        val androidPath = clipShapePath.asAndroidPath()
        val blurR = radiusPx.coerceIn(1f, 26f)
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = shadowColor.copy(alpha = alpha.coerceIn(0f, 0.55f)).toArgb()
            maskFilter = BlurMaskFilter(blurR, BlurMaskFilter.Blur.NORMAL)
        }
        onDrawBehind {
            clipPath(clipShapePath, clipOp = ClipOp.Difference) {
                drawIntoCanvas { canvas ->
                    canvas.save()
                    canvas.translate(0f, offsetYPx)
                    canvas.nativeCanvas.drawPath(androidPath, paint)
                    canvas.restore()
                }
            }
        }
    }
}

/**
 * Pixel-faithful AGSL port of `vendor/rust-glass/src/gpu/glass.wgsl` operating on a SHARP
 * `uniform shader backdrop`:
 * - Density-scaled continuous squircle SDF & outward normal (`2.83` panel / `2.18` capsule)
 * - Quarter-circle bevel refraction with `corner_dispersion` & `pinch` (`BLOB` lens)
 * - **Depth-adaptive interior blur** (`sharp` refractive bevel rim transitioning smoothly to
 *   a 2-ring 13-tap frosted disk blur inside the panel — NO pre-blur rim smearing!)
 * - **`light_spill`**: pulls surrounding vibrant light from outside bounds into the rim
 * - Vibrancy boost & luminance range compression (`face_lo..face_hi`) for 4.5:1 legibility
 * - Optical dark turning edge, directional inner shadow/glow, density-scaled specular rim
 * - Interactive press-light bloom tracking finger coordinates (`iGlowPos`, `iGlow`)
 */
internal const val REAL_LIQUID_GLASS_AGSL: String = """
uniform shader backdrop;
uniform float2 iResolution;
uniform float iCornerRadius;
uniform float iCornerPower;
uniform float iInnerAmount;
uniform float iInnerHeight;
uniform float iOuterAmount;
uniform float iOuterHeight;
uniform float iPinch;
uniform float iDispersion;
uniform float iCornerDispersion;
uniform float iBlurPx;
uniform float iLightSpill;
uniform float iMagnify;
uniform float iSideways;
uniform float iSaturation;
uniform float iFaceLo;
uniform float iFaceHi;
uniform float iRim;
uniform float iRimWidth;
uniform float iRimBase;
uniform float iDarkEdge;
uniform float iInnerGlow;
uniform float iInnerShadow;
uniform float iOpacity;
uniform float iGlow;
uniform float2 iGlowPos;
uniform float iIsLight;
layout(color) uniform half4 iTintColor;

float gauss(float x) {
    return exp(-x * x);
}

float luma(half3 c) {
    return float(dot(c, half3(0.2126, 0.7152, 0.0722)));
}

half3 vibrance(half3 c, float s) {
    float l = luma(c);
    return clamp(mix(half3(l), c, half(s)), half3(0.0), half3(1.0));
}

float bevel(float t) {
    float u = 1.0 - clamp(t, 0.0, 1.0);
    return 1.0 - sqrt(max(1.0 - u * u, 0.0));
}

float lensShift(float depth, float w) {
    float wide = clamp(1.0 + 1.5 * w, 0.4, 3.0);
    float d = iOuterAmount * bevel(depth / max(iOuterHeight, 0.5))
        - iInnerAmount * bevel(depth / max(iInnerHeight * wide, 0.5));
    if (iPinch > 0.0) {
        float h = sin(3.14159265 * clamp(depth / max(iInnerHeight * 1.4, 1.0), 0.0, 1.0));
        d += iPinch * (1.0 + 0.3 * w) * h * h;
    }
    return d;
}

float3 sdSquircle(float2 p, float2 halfSize, float r, float power) {
    float rr = clamp(r * 1.25, 0.5, min(halfSize.x, halfSize.y));
    float2 q = abs(p) - halfSize + float2(rr);
    float2 posQ = max(q, 0.0);
    float np = max(power, 2.0);
    float s = pow(posQ.x, np) + pow(posQ.y, np);
    float cornerDist = pow(max(s, 0.0), 1.0 / np);
    float d = cornerDist + min(max(q.x, q.y), 0.0) - rr;

    float2 n;
    if (posQ.x > 0.001 || posQ.y > 0.001) {
        float2 g = float2(pow(max(posQ.x, 1e-4), np - 1.0), pow(max(posQ.y, 1e-4), np - 1.0));
        float gl = max(length(g), 1e-4);
        n = (g / gl) * sign(p);
    } else if (q.x > q.y) {
        n = float2(sign(p.x), 0.0);
    } else {
        n = float2(0.0, sign(p.y));
    }
    return float3(d, n.x, n.y);
}

half3 sampleBg(float2 p, float2 res) {
    float2 q = clamp(p, float2(0.5), res - float2(0.5));
    return backdrop.eval(q).rgb;
}

half3 sampleBlurredBg(float2 uv, float2 res, float radius) {
    if (radius <= 0.75) {
        return sampleBg(uv, res);
    }
    // High-efficiency 9-tap dual-ring frosted disk (visually matched to 17-tap at ~2x FPS).
    float r1 = radius * 0.48;
    float r2 = radius * 0.7071;
    half3 sum = sampleBg(uv, res) * half(0.20);
    sum += sampleBg(uv + float2(r1, 0.0), res) * half(0.11);
    sum += sampleBg(uv + float2(-r1, 0.0), res) * half(0.11);
    sum += sampleBg(uv + float2(0.0, r1), res) * half(0.11);
    sum += sampleBg(uv + float2(0.0, -r1), res) * half(0.11);

    sum += sampleBg(uv + float2(r2, r2), res) * half(0.09);
    sum += sampleBg(uv + float2(-r2, r2), res) * half(0.09);
    sum += sampleBg(uv + float2(r2, -r2), res) * half(0.09);
    sum += sampleBg(uv + float2(-r2, -r2), res) * half(0.09);
    return sum;
}

half4 main(float2 fragCoord) {
    float2 res = max(iResolution, float2(1.0));
    float2 halfSize = res * 0.5;
    float2 p = fragCoord - halfSize;

    float3 sdf = sdSquircle(p, halfSize, iCornerRadius, iCornerPower);
    float d = sdf.x;
    float2 n = sdf.yz;
    float cov = 1.0 - smoothstep(-0.75, 0.75, d);
    if (cov <= 0.001) {
        return half4(0.0);
    }

    float depth = max(-d, 0.0);
    float op = clamp(iOpacity, 0.08, 0.96);

    float2 lightDir = normalize(float2(-0.55, -0.83));
    float facing = dot(n, lightDir);
    float nearL = max(facing, 0.0);
    float farL = max(-facing, 0.0);

    // Real optical refraction, bounded RGB prism dispersion & depth-adaptive blur.
    float maxSafeShift = min(min(halfSize.x, halfSize.y) * 0.26, 22.0);
    float cornerMask = clamp(abs(n.x * n.y) * 2.0, 0.0, 1.0);
    float even = mix(1.0, -0.55, smoothstep(0.0, 0.5, farL));
    float shift = clamp(lensShift(depth, 0.0) * 0.58, -maxSafeShift, maxSafeShift * 0.55);
    float localBlur = iBlurPx * mix(0.22, 1.0, smoothstep(0.0, max(iInnerHeight, 1.0), depth));

    float mag = clamp(iMagnify, 1.0, 1.055);
    float2 magP = halfSize + p / mag;
    float2 nBend = float2(n.x * (1.0 + iSideways * 0.35), n.y * max(1.0 - iSideways * 0.35, 0.45));
    float2 baseUv = clamp(magP + nBend * shift, float2(0.5), res - float2(0.5));
    float dispScale = clamp(iDispersion * 0.10 + iCornerDispersion * 0.12 * cornerMask, 0.0, 0.16);
    float rgbSplit = clamp(shift * dispScale * even, -2.2, 2.2);
    half3 c;
    if (abs(rgbSplit) > 0.25 && localBlur < 8.0) {
        // Bounded pixel-space prism split prevents channel inversion and color distortion.
        c.r = sampleBg(baseUv + nBend * rgbSplit, res).r;
        c.g = sampleBlurredBg(baseUv, res, localBlur).g;
        c.b = sampleBg(baseUv - nBend * rgbSplit, res).b;
    } else {
        c = sampleBlurredBg(baseUv, res, localBlur);
    }

    // Soft light spill clamped inside safe radius so neighboring boxes do not bleed harsh patches.
    if (iLightSpill > 0.001) {
        float spillFalloff = exp(-depth / max(iInnerHeight * 1.35, 2.0));
        float spillReach = min(iInnerHeight * 0.25, maxSafeShift * 0.65);
        half3 outerColor = vibrance(sampleBg(fragCoord + n * spillReach, res), 1.18);
        c = mix(c, max(c, outerColor), half(clamp(iLightSpill * spillFalloff * op * 0.55, 0.0, 0.18)));
    }

    // Face vibrancy boost + luminance range compression (matching rust-glass).
    c = vibrance(c, mix(1.0, iSaturation, op));
    float lo = mix(0.0, iFaceLo, op);
    float hi = mix(1.0, iFaceHi, op);
    c = clamp(half3(lo) + c * half(hi - lo), half3(0.0), half3(1.0));

    // Gentle tint following backdrop brightness.
    float lum = luma(c);
    float ta = clamp(iTintColor.a * op, 0.0, 0.85);
    half3 toned = iTintColor.rgb * half(0.84 + 0.26 * lum) + half3(0.04 * lum);
    c = mix(c, toned, half(ta));

    // Directional inner shadow (near edge) & focused inner glow (far edge).
    float body = max(min(min(halfSize.x, halfSize.y) * 0.95, max(iInnerHeight * 1.6, 24.0)), 1.0);
    float e = 1.0 - smoothstep(0.0, body, depth);
    c *= half(1.0 - iInnerShadow * e * e * nearL * op);
    c = mix(c, half3(1.0), half(clamp(iInnerGlow * e * e * farL * op, 0.0, 0.35)));

    // Fine dark optical turning line just inside the outline.
    float edgeDark = gauss(max(depth - iRimWidth * 0.25, 0.0) / max(iRimWidth * 0.9, 1.0));
    float kDark = iDarkEdge * edgeDark * op * (1.0 - 0.9 * smoothstep(0.1, 0.8, farL)) * (1.0 - iIsLight * 0.5);
    c = mix(c, c * half(0.45), half(clamp(kDark, 0.0, 0.65)));

    // Specular rim: density-scaled crisp Gaussian line + soft exponential falloff + far halo.
    float rw = max(iRimWidth, 1.0);
    float rimLine = gauss((depth - rw * 0.55) / (rw * 0.68));
    float rimSoft = exp(-depth / (rw * 3.1));
    float profile = 0.55 * rimLine + 0.45 * rimSoft * (1.0 - 0.45 * iIsLight);
    float halo = exp(-depth / max(rw * 2.2, 2.0)) * min(iInnerGlow * 2.2, 0.55) * smoothstep(0.0, 0.5, farL);
    float dir = (1.0 - 0.9 * iDarkEdge) * pow(nearL, 1.55) + pow(farL, 1.2);
    float key = iRimBase + (1.0 - iRimBase) * min(dir, 1.0);
    float rimA = clamp(iRim * (key * profile + dir * halo) * op, 0.0, 0.92);
    half3 rimRgb = mix(half3(1.0), min(vibrance(c, 1.4) * half(1.45) + half3(0.14), half3(1.0)), half(0.28));
    c = mix(c, rimRgb, half(rimA));

    // Touch press-light bloom spreading from finger.
    if (iGlow > 0.001) {
        float2 gp = (fragCoord - iGlowPos) / max(min(res.x, res.y) * 0.8, 16.0);
        float gw = iGlow * exp(-dot(gp, gp) * 1.6);
        c = mix(c, half3(1.0), half(clamp(gw * 0.32 + gw * profile * 0.52, 0.0, 0.65)));
    }

    return half4(clamp(c, half3(0.0), half3(1.0)) * half(cov), half(cov));
}
"""

/**
 * Density-scaled optical material configuration for `rust-glass` surfaces.
 */
data class RealGlassConfig(
    val widthPx: Float,
    val heightPx: Float,
    val cornerRadiusPx: Float,
    val cornerPower: Float,
    val blurPx: Float,
    val faceLo: Float,
    val faceHi: Float,
    val innerAmountPx: Float = 0f,
    val innerHeightPx: Float = 1f,
    val outerAmountPx: Float = 0f,
    val outerHeightPx: Float = 1f,
    val pinchPx: Float = 0f,
    val rimWidthPx: Float = 1f,
    val lightSpill: Float = 0f,
    val cornerDispersion: Float = 0.14f,
    val shadowAlpha: Float = 0f,
    val shadowRadiusPx: Float = 0f,
    val shadowYPx: Float = 0f,
    val magnify: Float = 1.0f,
    val sideways: Float = 0.0f,
)

fun resolveRealGlassConfig(
    widthPx: Float,
    heightPx: Float,
    cornerRadiusPx: Float,
    preset: GlassMaterialPreset,
    isCapsule: Boolean,
    isLight: Boolean,
    density: Float = 1f,
    quality: GlassQuality = GlassQuality.HIGH,
): RealGlassConfig {
    val d = if (density.isFinite()) density.coerceIn(0.75f, 4.5f) else 1f
    val w = if (widthPx.isFinite()) max(widthPx, 1f) else 1f
    val h = if (heightPx.isFinite()) max(heightPx, 1f) else 1f
    val r = if (cornerRadiusPx.isFinite()) cornerRadiusPx.coerceIn(0f, min(w, h) * 0.5f) else 0f
    val lo = if (isLight) preset.lightRangeLow.coerceIn(0f, 1f) else preset.darkRangeLow.coerceIn(0f, 0.35f)
    val hi = if (isLight) preset.lightRangeHigh.coerceIn(lo, 1f) else preset.darkRangeHigh.coerceIn(0.35f, 1f)
    val baseBlur = (preset.blur * d * 1.45f).coerceIn(0f, 44f)
    val baseInner = preset.refraction * d
    val baseOuter = preset.outerRefraction * d
    val baseDisp = if (preset == GlassMaterialPreset.BLOB) 0.30f else 0.14f
    val baseShadow = preset.shadow.coerceIn(0f, 0.4f)
    val (blurScale, innerScale, outerScale, dispScale, shadowScale) = when (quality) {
        GlassQuality.HIGH -> FloatArray(5) { 1f }
        GlassQuality.REDUCED -> floatArrayOf(0.55f, 0.60f, 0.45f, 0.65f, 0f)
        GlassQuality.LOW -> floatArrayOf(0f, 0f, 0f, 0f, 0f)
    }
    return RealGlassConfig(
        widthPx = w,
        heightPx = h,
        cornerRadiusPx = r,
        cornerPower = if (isCapsule) 2.18f else 2.83f,
        blurPx = (baseBlur * blurScale).coerceIn(0f, 44f),
        faceLo = lo,
        faceHi = hi,
        innerAmountPx = baseInner * innerScale,
        innerHeightPx = (preset.depth * d).coerceAtLeast(1f),
        outerAmountPx = baseOuter * outerScale,
        outerHeightPx = (preset.outerDepth * d).coerceAtLeast(1f),
        pinchPx = preset.pinch * d,
        rimWidthPx = (preset.rimWidth * d).coerceAtLeast(1f),
        lightSpill = preset.lightSpill.coerceIn(0f, 0.5f),
        cornerDispersion = baseDisp * dispScale,
        shadowAlpha = baseShadow * shadowScale,
        shadowRadiusPx = if (shadowScale > 0f) preset.shadowRadius * d else 0f,
        shadowYPx = if (shadowScale > 0f) preset.shadowY * d else 0f,
        magnify = if (preset.magnify.isFinite()) preset.magnify.coerceIn(0.85f, 1.25f) else 1.0f,
        sideways = if (preset.sideways.isFinite()) preset.sideways.coerceIn(0f, 1.0f) else 0.0f,
    )
}

/**
 * Pure bounded optical limits matching `REAL_LIQUID_GLASS_AGSL` so refraction never crosses
 * the center axis, never mirrors neighboring boxes, and never inverts RGB channels.
 */
data class BoundedGlassOptics(
    val maxSafeShiftPx: Float,
    val maxRgbSplitPx: Float,
    val clampedMagnify: Float,
    val clampedDispersionScale: Float,
    val clampedSpillReachPx: Float,
)

fun computeBoundedGlassOptics(
    widthPx: Float,
    heightPx: Float,
    innerHeightPx: Float,
    dispersion: Float,
    cornerDispersion: Float,
    magnify: Float,
): BoundedGlassOptics {
    val w = if (widthPx.isFinite()) max(widthPx, 1f) else 1f
    val h = if (heightPx.isFinite()) max(heightPx, 1f) else 1f
    val ih = if (innerHeightPx.isFinite()) max(innerHeightPx, 1f) else 1f
    val d = if (dispersion.isFinite()) dispersion.coerceAtLeast(0f) else 0f
    val cd = if (cornerDispersion.isFinite()) cornerDispersion.coerceAtLeast(0f) else 0f
    val mag = if (magnify.isFinite()) magnify.coerceIn(1.0f, 1.055f) else 1.0f
    val safeShift = min(min(w * 0.5f, h * 0.5f) * 0.26f, 22f)
    val dispScale = (d * 0.10f + cd * 0.12f).coerceIn(0f, 0.16f)
    val spillReach = min(ih * 0.25f, safeShift * 0.65f)
    return BoundedGlassOptics(
        maxSafeShiftPx = safeShift,
        maxRgbSplitPx = 2.2f,
        clampedMagnify = mag,
        clampedDispersionScale = dispScale,
        clampedSpillReachPx = spillReach,
    )
}

/**
 * Selects the safe non-recursive backdrop source for the current subtree.
 */
@Composable
fun resolveActiveLiquidBackdrop(): LiquidBackdropState? {
    val insideContent = LocalInsideContentBackdrop.current
    return if (insideContent) {
        LocalBackgroundBackdrop.current
    } else {
        LocalLiquidBackdrop.current ?: LocalBackgroundBackdrop.current
    }
}

/**
 * Renders the genuine sharp-rim refracted & depth-adaptively frosted backdrop pixels directly
 * from the active non-recursive backdrop into an isolated layer (child text & icons stay razor-sharp).
 */
@Composable
fun RealLiquidGlassBackdropLayer(
    modifier: Modifier = Modifier,
    cornerRadiusPx: Float,
    tintColor: Color,
    opacity: Float,
    preset: GlassMaterialPreset,
    isCapsule: Boolean,
    isLight: Boolean,
    glow: Float = 0f,
    glowPos: Offset? = null,
    explicitBackdrop: LiquidBackdropState? = null,
    extraOffsetY: () -> Float = { 0f },
    isAnimating: Boolean = false,
    overlayFrosted: Boolean = false,
    staticBackdropOffset: Boolean = false,
    localOriginOffset: (() -> Offset)? = null,
) {
    val backdrop = explicitBackdrop ?: resolveActiveLiquidBackdrop() ?: return
    val quality = LocalGlassQuality.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || quality == GlassQuality.LOW) return

    val density = LocalDensity.current.density
    val shader = remember { RuntimeShader(REAL_LIQUID_GLASS_AGSL) }
    val effectCache = remember { GlassEffectCacheHolder() }
    val coordsRef = remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    val localOffsetRef = remember { OffsetRef() }
    val settledOverlayOffset = remember { mutableStateOf(Offset.Zero) }
    val localSize = remember { mutableStateOf(IntSize.Zero) }
    val tintArgb = tintColor.toArgb()
    val freezePos = overlayFrosted || staticBackdropOffset

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                coordsRef.value = coords
                val pos = coords.positionInWindow()
                localOffsetRef.x = pos.x
                localOffsetRef.y = pos.y
                if (freezePos) {
                    val prev = settledOverlayOffset.value
                    if (kotlin.math.abs(prev.x - pos.x) > 0.5f || kotlin.math.abs(prev.y - pos.y) > 0.5f) {
                        settledOverlayOffset.value = pos
                    }
                }
                if (coords.size != localSize.value) {
                    localSize.value = coords.size
                }
            }
            .graphicsLayer {
                clip = true
                val sz = localSize.value
                if (!backdrop.isReady || sz.width <= 1 || sz.height <= 1) {
                    renderEffect = null
                    effectCache.effect = null
                    return@graphicsLayer
                }
                val cfg = resolveRealGlassConfig(
                    widthPx = sz.width.toFloat(),
                    heightPx = sz.height.toFloat(),
                    cornerRadiusPx = cornerRadiusPx,
                    preset = preset,
                    isCapsule = isCapsule,
                    isLight = isLight,
                    density = density,
                    quality = quality,
                )
                val preBlurPx = when {
                    overlayFrosted -> computeOverlayPreBlurRadiusPx(density = density, quality = quality)
                    staticBackdropOffset -> computePreBlurRadiusPx(
                        preset = preset,
                        density = density,
                        quality = quality,
                    )
                    isAnimating && quality != GlassQuality.HIGH -> 0f
                    else -> computePreBlurRadiusPx(
                        preset = preset,
                        density = density,
                        quality = quality,
                    )
                }
                val effectiveShaderBlur = when {
                    preBlurPx > 0.5f -> 0f
                    isAnimating && quality != GlassQuality.HIGH -> cfg.blurPx * 0.45f
                    else -> cfg.blurPx
                }
                val gx = glowPos?.x ?: (cfg.widthPx * 0.5f)
                val gy = glowPos?.y ?: (cfg.heightPx * 0.5f)
                val key = buildGlassEffectCacheKey(
                    width = sz.width,
                    height = sz.height,
                    cornerRadiusPx = cfg.cornerRadiusPx,
                    tintArgb = tintArgb,
                    opacity = opacity,
                    glow = glow,
                    glowX = gx,
                    glowY = gy,
                    preset = preset,
                    isCapsule = isCapsule,
                    isLight = isLight,
                    qualityOrdinal = quality.ordinal,
                    preBlurHalfPx = (preBlurPx * 2f).toInt(),
                )
                if (key != effectCache.key || effectCache.effect == null) {
                    shader.setFloatUniform("iResolution", cfg.widthPx, cfg.heightPx)
                    shader.setFloatUniform("iCornerRadius", cfg.cornerRadiusPx)
                    shader.setFloatUniform("iCornerPower", cfg.cornerPower)
                    shader.setFloatUniform("iInnerAmount", cfg.innerAmountPx)
                    shader.setFloatUniform("iInnerHeight", cfg.innerHeightPx)
                    shader.setFloatUniform("iOuterAmount", cfg.outerAmountPx)
                    shader.setFloatUniform("iOuterHeight", cfg.outerHeightPx)
                    shader.setFloatUniform("iPinch", cfg.pinchPx)
                    shader.setFloatUniform("iDispersion", preset.dispersion)
                    shader.setFloatUniform("iCornerDispersion", cfg.cornerDispersion)
                    shader.setFloatUniform("iBlurPx", effectiveShaderBlur)
                    shader.setFloatUniform("iLightSpill", cfg.lightSpill)
                    shader.setFloatUniform("iMagnify", cfg.magnify)
                    shader.setFloatUniform("iSideways", cfg.sideways)
                    shader.setFloatUniform("iSaturation", preset.saturation)
                    shader.setFloatUniform("iFaceLo", cfg.faceLo)
                    shader.setFloatUniform("iFaceHi", cfg.faceHi)
                    shader.setFloatUniform("iRim", preset.rim)
                    shader.setFloatUniform("iRimWidth", cfg.rimWidthPx)
                    shader.setFloatUniform("iRimBase", preset.rimBase)
                    shader.setFloatUniform("iDarkEdge", preset.darkEdge)
                    shader.setFloatUniform("iInnerGlow", preset.innerGlow)
                    shader.setFloatUniform("iInnerShadow", preset.innerShadow)
                    shader.setFloatUniform("iOpacity", opacity.coerceIn(0.10f, 0.96f))
                    shader.setFloatUniform("iGlow", glow.coerceIn(0f, 1f))
                    shader.setFloatUniform("iGlowPos", gx, gy)
                    shader.setFloatUniform("iIsLight", if (isLight) 1f else 0f)
                    shader.setColorUniform("iTintColor", tintArgb)

                    val shaderEffect = AndroidRenderEffect
                        .createRuntimeShaderEffect(shader, "backdrop")
                    effectCache.key = key
                    effectCache.effect = if (preBlurPx > 0.5f) {
                        val blurEffect = AndroidRenderEffect.createBlurEffect(
                            preBlurPx,
                            preBlurPx,
                            android.graphics.Shader.TileMode.CLAMP,
                        )
                        AndroidRenderEffect
                            .createChainEffect(shaderEffect, blurEffect)
                            .asComposeRenderEffect()
                    } else {
                        shaderEffect.asComposeRenderEffect()
                    }
                }
                renderEffect = effectCache.effect
                clip = true
            }
            .drawWithContent {
                val sz = localSize.value
                if (canDrawGlassBackdropContent(
                        backdropReady = backdrop.isReady,
                        width = sz.width,
                        height = sz.height,
                        hasEffect = effectCache.effect != null,
                    )
                ) {
                    val livePos = if (freezePos) {
                        val s = settledOverlayOffset.value
                        if (s != Offset.Zero) s else Offset(localOffsetRef.x, localOffsetRef.y)
                    } else {
                        coordsRef.value?.takeIf { it.isAttached }?.positionInWindow()
                            ?: Offset(localOffsetRef.x, localOffsetRef.y)
                    }
                    val dragY = if (freezePos) 0f else extraOffsetY()
                    val delta = computeBackdropDrawTranslation(
                        backdropRootOffset = backdrop.rootOffset,
                        liveWindowPos = livePos,
                        extraOffsetY = dragY,
                        localOriginOffset = localOriginOffset?.invoke(),
                    )
                    clipRect(0f, 0f, size.width, size.height) {
                        translate(left = delta.x, top = delta.y) {
                            drawLayer(backdrop.layer)
                        }
                    }
                }
            },
    )
}
