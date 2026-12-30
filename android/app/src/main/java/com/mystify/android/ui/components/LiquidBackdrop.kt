package com.mystify.android.ui.components

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import kotlin.math.min

/**
 * Shared backdrop capture holder enabling floating chrome (`MystifyBottomBar`, `MiniPlayerBar`,
 * `UndoBanner`) to refract the REAL rendered pixels scrolling behind them, matching
 * `vendor/rust-glass/src/gpu/glass.wgsl`.
 */
@Stable
class LiquidBackdropState internal constructor(
    val layer: GraphicsLayer,
) {
    var rootOffset: Offset by mutableStateOf(Offset.Zero)
    var rootSize: IntSize by mutableStateOf(IntSize.Zero)
    var frameTick: Int by mutableIntStateOf(0)
        internal set

    val isReady: Boolean
        get() = rootSize.width > 0 && rootSize.height > 0 && frameTick > 0
}

val LocalLiquidBackdrop = compositionLocalOf<LiquidBackdropState?> { null }

@Composable
fun rememberLiquidBackdropState(): LiquidBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidBackdropState(layer) }
}

/**
 * Captures the wrapped content subtree into [state.layer] before drawing it to screen.
 * Attach ONLY once at the root content layer behind floating glass chrome.
 */
fun Modifier.liquidBackdropSource(state: LiquidBackdropState): Modifier =
    this
        .onGloballyPositioned { coords ->
            state.rootOffset = coords.positionInWindow()
            state.rootSize = coords.size
        }
        .drawWithContent {
            state.layer.record {
                this@drawWithContent.drawContent()
            }
            state.frameTick++
            drawLayer(state.layer)
        }

/**
 * Faithful AGSL port of `vendor/rust-glass/src/gpu/glass.wgsl` operating on a REAL `uniform shader backdrop`:
 * - Continuous squircle SDF & outward normal (`2.83` panel / `2.18` capsule)
 * - Quarter-circle bevel bending & chromatic RGB edge dispersion
 * - Vibrancy boost & luminance range compression (`face_lo..face_hi`) for 4.5:1 text legibility
 * - Optical dark turning edge, directional inner shadow/glow, Gaussian + exponential specular rim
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
uniform float iSaturation;
uniform float iFaceLo;
uniform float iFaceHi;
uniform float iRim;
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

    // Real optical refraction & RGB chromatic dispersion at the curved rim.
    float even = mix(1.0, -0.55, smoothstep(0.0, 0.5, farL));
    float disp = iDispersion * even;
    float shift = lensShift(depth, 0.0);

    half3 c;
    if (abs(shift * disp) > 0.25) {
        c.r = sampleBg(fragCoord + n * shift * (1.0 + disp), res).r;
        c.g = sampleBg(fragCoord + n * shift, res).g;
        c.b = sampleBg(fragCoord + n * shift * (1.0 - disp), res).b;
    } else {
        c = sampleBg(fragCoord + n * shift, res);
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
    float body = max(min(min(halfSize.x, halfSize.y) * 0.95, 42.0), 1.0);
    float e = 1.0 - smoothstep(0.0, body, depth);
    c *= half(1.0 - iInnerShadow * e * e * nearL * op);
    c = mix(c, half3(1.0), half(clamp(iInnerGlow * e * e * farL * op, 0.0, 0.35)));

    // Fine dark optical turning line just inside the outline.
    float edgeDark = gauss(max(depth - 0.35, 0.0) / 1.25);
    float kDark = iDarkEdge * edgeDark * op * (1.0 - 0.9 * smoothstep(0.1, 0.8, farL)) * (1.0 - iIsLight * 0.5);
    c = mix(c, c * half(0.45), half(clamp(kDark, 0.0, 0.65)));

    // Specular rim: crisp Gaussian line + soft exponential falloff + far halo.
    float rw = 1.5;
    float rimLine = gauss((depth - rw * 0.55) / (rw * 0.68));
    float rimSoft = exp(-depth / (rw * 3.1));
    float profile = 0.55 * rimLine + 0.45 * rimSoft * (1.0 - 0.45 * iIsLight);
    float halo = exp(-depth / 3.2) * min(iInnerGlow * 2.2, 0.55) * smoothstep(0.0, 0.5, farL);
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
 * Pure helper validating and scaling `rust-glass` optical material parameters for a pixel size.
 */
data class RealGlassConfig(
    val widthPx: Float,
    val heightPx: Float,
    val cornerRadiusPx: Float,
    val cornerPower: Float,
    val blurPx: Float,
    val faceLo: Float,
    val faceHi: Float,
)

fun resolveRealGlassConfig(
    widthPx: Float,
    heightPx: Float,
    cornerRadiusPx: Float,
    preset: GlassMaterialPreset,
    isCapsule: Boolean,
    isLight: Boolean,
): RealGlassConfig {
    val w = if (widthPx.isFinite()) max(widthPx, 1f) else 1f
    val h = if (heightPx.isFinite()) max(heightPx, 1f) else 1f
    val r = if (cornerRadiusPx.isFinite()) cornerRadiusPx.coerceIn(0f, min(w, h) * 0.5f) else 0f
    val lo = if (isLight) preset.lightRangeLow.coerceIn(0f, 1f) else preset.darkRangeLow.coerceIn(0f, 0.35f)
    val hi = if (isLight) preset.lightRangeHigh.coerceIn(lo, 1f) else preset.darkRangeHigh.coerceIn(0.35f, 1f)
    return RealGlassConfig(
        widthPx = w,
        heightPx = h,
        cornerRadiusPx = r,
        cornerPower = if (isCapsule) 2.18f else 2.83f,
        blurPx = (preset.blur * 2.2f).coerceIn(0f, 36f),
        faceLo = lo,
        faceHi = hi,
    )
}

/**
 * Renders the genuine refracted & blurred backdrop pixels directly from [LocalLiquidBackdrop]
 * into an isolated layer (so child text & icons drawn on top stay 100% razor-sharp!).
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
) {
    val backdrop = LocalLiquidBackdrop.current ?: return
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return

    val shader = remember { RuntimeShader(REAL_LIQUID_GLASS_AGSL) }
    val localOffset = remember { mutableStateOf(Offset.Zero) }
    val localSize = remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                localOffset.value = coords.positionInWindow()
                localSize.value = coords.size
            }
            .graphicsLayer {
                val sz = localSize.value
                if (!backdrop.isReady || sz.width <= 1 || sz.height <= 1) {
                    renderEffect = null
                    return@graphicsLayer
                }
                val cfg = resolveRealGlassConfig(
                    widthPx = sz.width.toFloat(),
                    heightPx = sz.height.toFloat(),
                    cornerRadiusPx = cornerRadiusPx,
                    preset = preset,
                    isCapsule = isCapsule,
                    isLight = isLight,
                )
                val gx = glowPos?.x ?: (cfg.widthPx * 0.5f)
                val gy = glowPos?.y ?: (cfg.heightPx * 0.5f)
                shader.setFloatUniform("iResolution", cfg.widthPx, cfg.heightPx)
                shader.setFloatUniform("iCornerRadius", cfg.cornerRadiusPx)
                shader.setFloatUniform("iCornerPower", cfg.cornerPower)
                shader.setFloatUniform("iInnerAmount", preset.refraction)
                shader.setFloatUniform("iInnerHeight", preset.depth.coerceAtLeast(1f))
                shader.setFloatUniform("iOuterAmount", preset.outerRefraction)
                shader.setFloatUniform("iOuterHeight", preset.outerDepth.coerceAtLeast(1f))
                shader.setFloatUniform("iPinch", preset.pinch)
                shader.setFloatUniform("iDispersion", preset.dispersion)
                shader.setFloatUniform("iSaturation", preset.saturation)
                shader.setFloatUniform("iFaceLo", cfg.faceLo)
                shader.setFloatUniform("iFaceHi", cfg.faceHi)
                shader.setFloatUniform("iRim", preset.rim)
                shader.setFloatUniform("iRimBase", preset.rimBase)
                shader.setFloatUniform("iDarkEdge", preset.darkEdge)
                shader.setFloatUniform("iInnerGlow", preset.innerGlow)
                shader.setFloatUniform("iInnerShadow", preset.innerShadow)
                shader.setFloatUniform("iOpacity", opacity.coerceIn(0.10f, 0.96f))
                shader.setFloatUniform("iGlow", glow.coerceIn(0f, 1f))
                shader.setFloatUniform("iGlowPos", gx, gy)
                shader.setFloatUniform("iIsLight", if (isLight) 1f else 0f)
                shader.setColorUniform("iTintColor", tintColor.toArgb())

                val glassFx = AndroidRenderEffect.createRuntimeShaderEffect(shader, "backdrop")
                val chained = if (cfg.blurPx >= 0.8f) {
                    val blurFx = AndroidRenderEffect.createBlurEffect(
                        cfg.blurPx,
                        cfg.blurPx,
                        Shader.TileMode.CLAMP,
                    )
                    AndroidRenderEffect.createChainEffect(glassFx, blurFx)
                } else {
                    glassFx
                }
                renderEffect = chained.asComposeRenderEffect()
                clip = true
            }
            .drawWithContent {
                if (backdrop.isReady) {
                    val dx = backdrop.rootOffset.x - localOffset.value.x
                    val dy = backdrop.rootOffset.y - localOffset.value.y
                    val tick = backdrop.frameTick
                    if (tick >= 0) {
                        translate(left = dx, top = dy) {
                            drawLayer(backdrop.layer)
                        }
                    }
                }
            },
    )
}
