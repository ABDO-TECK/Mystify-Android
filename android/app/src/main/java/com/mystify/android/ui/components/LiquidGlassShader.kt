package com.mystify.android.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mystify.android.ui.theme.MystifySprings
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Pure rendering-tier selector for Liquid Glass surfaces across Android 8–15 (API 26–35).
 */
enum class GlassRenderTier {
    /** Android 13+ (API 33+): AGSL RuntimeShader optics matching `vendor/rust-glass/src/gpu/glass.wgsl`. */
    AGSL_SHADER,
    /** Android 12 (API 31–32): Native layered frosted gradient + optical bevel & dual-tone rim. */
    API31_FROSTED,
    /** Android 8–11 (API 26–30): Lightweight translucent glass fallback with specular rim. */
    LEGACY_TRANSLUCENT,
}

fun resolveGlassRenderTier(sdkInt: Int): GlassRenderTier = when {
    sdkInt >= Build.VERSION_CODES.TIRAMISU -> GlassRenderTier.AGSL_SHADER
    sdkInt >= Build.VERSION_CODES.S -> GlassRenderTier.API31_FROSTED
    else -> GlassRenderTier.LEGACY_TRANSLUCENT
}

/**
 * Exact optical material presets extracted from upstream `vendor/rust-glass/src/material.rs`.
 */
@Immutable
enum class GlassMaterialPreset(
    val refraction: Float,
    val depth: Float,
    val outerRefraction: Float,
    val outerDepth: Float,
    val pinch: Float,
    val dispersion: Float,
    val blur: Float,
    val saturation: Float,
    val darkRangeLow: Float,
    val darkRangeHigh: Float,
    val lightRangeLow: Float,
    val lightRangeHigh: Float,
    val rim: Float,
    val rimWidth: Float,
    val rimBase: Float,
    val darkEdge: Float,
    val lightSpill: Float,
    val innerGlow: Float,
    val innerShadow: Float,
    val shadow: Float,
    val shadowRadius: Float,
    val shadowY: Float,
    val magnify: Float = 1.0f,
    val sideways: Float = 0.0f,
) {
    /** Controls, floating bars, and pills. */
    REGULAR(
        refraction = 17f, depth = 13f, outerRefraction = 3f, outerDepth = 4f,
        pinch = 0f, dispersion = 0.10f, blur = 4.2f, saturation = 1.45f,
        darkRangeLow = 0.06f, darkRangeHigh = 0.52f, lightRangeLow = 0.62f, lightRangeHigh = 1.0f,
        rim = 0.75f, rimWidth = 0.8f, rimBase = 0.34f, darkEdge = 0.22f,
        lightSpill = 0.18f, innerGlow = 0.16f, innerShadow = 0.05f,
        shadow = 0.16f, shadowRadius = 16f, shadowY = 6f,
    ),
    /** Clear glass over artwork & video backdrops. */
    CLEAR(
        refraction = 24f, depth = 18f, outerRefraction = 4f, outerDepth = 4f,
        pinch = 0f, dispersion = 0.20f, blur = 0.5f, saturation = 1.25f,
        darkRangeLow = 0.04f, darkRangeHigh = 0.92f, lightRangeLow = 0.10f, lightRangeHigh = 1.0f,
        rim = 0.85f, rimWidth = 0.8f, rimBase = 0.34f, darkEdge = 0.22f,
        lightSpill = 0.18f, innerGlow = 0.12f, innerShadow = 0.07f,
        shadow = 0.16f, shadowRadius = 16f, shadowY = 6f,
    ),
    /** Menus, sheets, modals, and main panels. */
    THICK(
        refraction = 34f, depth = 26f, outerRefraction = 4f, outerDepth = 5f,
        pinch = 0f, dispersion = 0.10f, blur = 11.0f, saturation = 1.60f,
        darkRangeLow = 0.09f, darkRangeHigh = 0.44f, lightRangeLow = 0.68f, lightRangeHigh = 1.0f,
        rim = 0.75f, rimWidth = 0.8f, rimBase = 0.34f, darkEdge = 0.22f,
        lightSpill = 0.26f, innerGlow = 0.10f, innerShadow = 0.05f,
        shadow = 0.26f, shadowRadius = 34f, shadowY = 14f,
    ),
    /** Slider, toggle, and segment thumb lens. */
    LENS(
        refraction = 20f, depth = 9.4f, outerRefraction = 6f, outerDepth = 1.6f,
        pinch = 0f, dispersion = 0.17f, blur = 0.0f, saturation = 1.06f,
        darkRangeLow = 0.06f, darkRangeHigh = 1.0f, lightRangeLow = 0.15f, lightRangeHigh = 1.0f,
        rim = 1.0f, rimWidth = 0.75f, rimBase = 0.06f, darkEdge = 0.92f,
        lightSpill = 0.0f, innerGlow = 0.20f, innerShadow = 0.09f,
        shadow = 0.17f, shadowRadius = 9f, shadowY = 5f,
        magnify = 1.07f, sideways = 0.0f,
    ),
    /** Tab bar active sliding liquid pill. */
    BLOB(
        refraction = 24f, depth = 8.0f, outerRefraction = 0f, outerDepth = 2.0f,
        pinch = 6.0f, dispersion = 1.20f, blur = 0.0f, saturation = 1.05f,
        darkRangeLow = 0.0f, darkRangeHigh = 1.0f, lightRangeLow = 0.0f, lightRangeHigh = 1.0f,
        rim = 0.55f, rimWidth = 0.6f, rimBase = 0.12f, darkEdge = 0.0f,
        lightSpill = 0.0f, innerGlow = 0.05f, innerShadow = 0.0f,
        shadow = 0.13f, shadowRadius = 11f, shadowY = 5f,
        magnify = 1.06f, sideways = 0.35f,
    ),
}

/**
 * Continuous superellipse squircle shape matching `rust-glass::Corner::resolve`:
 * - Standard corner: extent `1.35 * r`, exponent `2.83`
 * - Capsule: exponent `2.18`
 */
@Immutable
class SquircleShape(
    private val cornerRadius: Dp,
    private val isCapsule: Boolean = false,
) : Shape {
    private class CachedOutline(
        val w: Float,
        val h: Float,
        val d: Float,
        val outline: Outline,
    )

    @Volatile
    private var cached: CachedOutline? = null

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = max(size.width, 1f)
        val h = max(size.height, 1f)
        val d = density.density
        val hit = cached
        if (hit != null && hit.w == w && hit.h == h && hit.d == d) {
            return hit.outline
        }
        val outline = computeOutline(w, h, density)
        cached = CachedOutline(w, h, d, outline)
        return outline
    }

    private fun computeOutline(
        w: Float,
        h: Float,
        density: Density,
    ): Outline {
        val halfMin = min(w, h) * 0.5f
        val baseR = with(density) { cornerRadius.toPx() }.coerceIn(0f, halfMin)
        val (rx, ry, power) = if (isCapsule) {
            val aspect = max(w, h) / max(min(w, h), 0.1f)
            val k = ((aspect - 1f).coerceIn(0f, 0.3f)) / 0.3f
            val ext = min(halfMin * (1f + 0.16f * k), halfMin)
            Triple(ext, ext, 2.0f + 0.18f * k)
        } else if (baseR <= 0.5f) {
            return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
        } else {
            val want = baseR * 1.35f
            val room = max(halfMin - baseR, 0f) / max(want - baseR, 0.01f)
            val k = room.coerceIn(0f, 1f)
            val r = (baseR + (want - baseR) * k).coerceAtMost(halfMin)
            Triple(r, r, 2.0f + 0.83f * k)
        }

        val path = Path()
        val exp = 2f / power
        val stepsPerCorner = 8
        // Walk clockwise: top-right (-pi/2 -> 0), bottom-right (0 -> pi/2), bottom-left (pi/2 -> pi), top-left (pi -> 3pi/2)
        val cornerCenters = arrayOf(
            floatArrayOf(w - rx, ry, -1.5707964f, 0f),
            floatArrayOf(w - rx, h - ry, 0f, 1.5707964f),
            floatArrayOf(rx, h - ry, 1.5707964f, 3.1415927f),
            floatArrayOf(rx, ry, 3.1415927f, 4.712389f),
        )
        var first = true
        for (c in cornerCenters) {
            val ocx = c[0]
            val ocy = c[1]
            val a0 = c[2]
            val a1 = c[3]
            for (s in 0..stepsPerCorner) {
                val a = a0 + (a1 - a0) * (s.toFloat() / stepsPerCorner)
                val ca = cos(a)
                val sa = sin(a)
                val px = ocx + sign(ca) * abs(ca).pow(exp) * rx
                val py = ocy + sign(sa) * abs(sa).pow(exp) * ry
                if (first) {
                    path.moveTo(px, py)
                    first = false
                } else {
                    path.lineTo(px, py)
                }
            }
        }
        path.close()
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SquircleShape) return false
        return cornerRadius == other.cornerRadius && isCapsule == other.isCapsule
    }

    override fun hashCode(): Int = 31 * cornerRadius.hashCode() + isCapsule.hashCode()
}

/**
 * Clamped, NaN-safe uniforms passed into the AGSL Liquid Glass shader.
 */
data class LiquidGlassUniforms(
    val widthPx: Float,
    val heightPx: Float,
    val cornerRadiusPx: Float,
    val refractionStrength: Float,
    val rimIntensity: Float,
    val panelOpacity: Float,
    val depthPx: Float = 16f,
    val dispersion: Float = 0.10f,
    val rimBase: Float = 0.34f,
    val darkEdge: Float = 0.22f,
    val innerGlow: Float = 0.16f,
    val innerShadow: Float = 0.05f,
    val cornerPower: Float = 2.83f,
    val pressGlow: Float = 0f,
)

fun sanitizeLiquidGlassUniforms(
    widthPx: Float,
    heightPx: Float,
    cornerRadiusPx: Float,
    refractionStrength: Float = 0.22f,
    rimIntensity: Float = 0.34f,
    panelOpacity: Float = 0.24f,
    preset: GlassMaterialPreset = GlassMaterialPreset.THICK,
    isCapsule: Boolean = false,
    pressGlow: Float = 0f,
): LiquidGlassUniforms {
    val w = if (widthPx.isFinite()) max(widthPx, 1f) else 1f
    val h = if (heightPx.isFinite()) max(heightPx, 1f) else 1f
    val maxR = minOf(w, h) * 0.5f
    val r = if (cornerRadiusPx.isFinite()) cornerRadiusPx.coerceIn(0f, maxR) else 0f
    val ref = if (refractionStrength.isFinite()) refractionStrength.coerceIn(0f, 1f) else 0.2f
    val rim = if (rimIntensity.isFinite()) rimIntensity.coerceIn(0f, 1f) else 0.3f
    val op = if (panelOpacity.isFinite()) panelOpacity.coerceIn(0.05f, 0.92f) else 0.24f
    val depth = (preset.depth * 1.4f).coerceIn(4f, max(maxR, 4f))
    val glow = if (pressGlow.isFinite()) pressGlow.coerceIn(0f, 1f) else 0f
    return LiquidGlassUniforms(
        widthPx = w,
        heightPx = h,
        cornerRadiusPx = r,
        refractionStrength = ref,
        rimIntensity = rim,
        panelOpacity = op,
        depthPx = depth,
        dispersion = preset.dispersion.coerceIn(0f, 1.5f),
        rimBase = preset.rimBase.coerceIn(0f, 1f),
        darkEdge = preset.darkEdge.coerceIn(0f, 1f),
        innerGlow = preset.innerGlow.coerceIn(0f, 1f),
        innerShadow = preset.innerShadow.coerceIn(0f, 1f),
        cornerPower = if (isCapsule) 2.18f else 2.83f,
        pressGlow = glow,
    )
}

/**
 * Hardware AGSL shader faithfully translating `vendor/rust-glass/src/gpu/glass.wgsl`:
 * - Zero loops (single closed-form evaluation per fragment for 60/120fps mobile efficiency).
 * - Continuous squircle SDF & outward normal.
 * - Quarter-circle optical bevel, virtual directional light, chromatic edge dispersion,
 *   dark inner edge line, specular Gaussian + exponential rim, directional inner shadow/glow,
 *   and optional press-light bloom.
 */
internal const val LIQUID_GLASS_AGSL: String = """
uniform float2 iResolution;
uniform float iCornerRadius;
uniform float iCornerPower;
uniform float iDepth;
uniform float iRefraction;
uniform float iDispersion;
uniform float iRim;
uniform float iRimBase;
uniform float iDarkEdge;
uniform float iInnerGlow;
uniform float iInnerShadow;
uniform float iOpacity;
uniform float iGlow;
uniform float2 iGlowPos;
uniform float iIsLight;
layout(color) uniform half4 iPanelColor;
layout(color) uniform half4 iAccentColor;
layout(color) uniform half4 iRimColor;

float gauss(float x) {
    return exp(-x * x);
}

float bevelProfile(float t) {
    float u = 1.0 - clamp(t, 0.0, 1.0);
    return 1.0 - sqrt(max(1.0 - u * u, 0.0));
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

half4 main(float2 fragCoord) {
    float2 res = max(iResolution, float2(1.0));
    float2 halfSize = res * 0.5;
    float2 p = fragCoord - halfSize;

    float3 sdf = sdSquircle(p, halfSize, iCornerRadius, iCornerPower);
    float d = sdf.x;
    float2 n = sdf.yz;
    float depth = max(-d, 0.0);

    // Virtual light from upper-left matching rust-glass default scene lighting.
    float2 lightDir = normalize(float2(-0.55, -0.83));
    float facing = dot(n, lightDir);
    float nearL = max(facing, 0.0);
    float farL = max(-facing, 0.0);

    // Optical bevel bend profile (curved edge compressing backdrop inward).
    float bev = bevelProfile(depth / max(iDepth, 1.0));
    float bodyBand = 1.0 - smoothstep(0.0, max(min(min(halfSize.x, halfSize.y) * 0.95, 56.0), 1.0), depth);
    float op = clamp(iOpacity, 0.08, 0.94);

    // Frosted body base with vertical luminance gradient & subtle accent refraction.
    float2 norm = fragCoord / res;
    half3 baseRgb = iPanelColor.rgb;
    float topSheen = (1.0 - norm.y) * mix(0.09, 0.05, iIsLight);
    half3 c = baseRgb + half3(topSheen);

    // Chromatic dispersion flips slightly on the far side where light exits the glass.
    float evenDisp = mix(1.0, -0.55, smoothstep(0.0, 0.5, farL));
    float dispAmt = clamp(iDispersion * 0.35 * bev, 0.0, 0.42);
    half3 warmTint = half3(1.0, 0.86, 0.94);
    half3 coolTint = mix(iAccentColor.rgb, half3(0.68, 0.82, 1.0), half(0.5));
    half3 dispTint = mix(coolTint, warmTint, half(clamp(0.5 + 0.5 * evenDisp, 0.0, 1.0)));
    c = mix(c, dispTint, half(dispAmt * (0.28 + 0.45 * iRefraction)));

    // Directional inner shadow (near edge) & focused inner glow (far edge).
    float dirPow = bodyBand * bodyBand;
    c *= half(1.0 - iInnerShadow * dirPow * nearL * op * 1.4);
    c = mix(c, half3(1.0), half(clamp(iInnerGlow * dirPow * farL * (0.55 + 0.45 * op), 0.0, 0.35)));

    // Fine dark line tucked just inside the outline (optical turning edge).
    float edgeDark = gauss(max(depth - 0.5, 0.0) / 1.4);
    float darkMask = iDarkEdge * edgeDark * (1.0 - 0.9 * smoothstep(0.1, 0.8, farL)) * (1.0 - iIsLight * 0.5);
    c = mix(c, baseRgb * half(0.35), half(clamp(darkMask * 0.72, 0.0, 0.65)));

    // Specular rim: Gaussian crisp line + soft exponential falloff + far-side halo.
    float rw = 1.65;
    float rimLine = gauss((depth - rw * 0.55) / (rw * 0.68));
    float rimSoft = exp(-depth / (rw * 3.1));
    float profile = 0.55 * rimLine + 0.45 * rimSoft * (1.0 - 0.45 * iIsLight);
    float halo = exp(-depth / 3.8) * min(iInnerGlow * 2.2, 0.55) * smoothstep(0.0, 0.5, farL);
    float dir = (1.0 - 0.85 * iDarkEdge) * pow(nearL, 1.55) + pow(farL, 1.2);
    float key = iRimBase + (1.0 - iRimBase) * min(dir, 1.0);
    float rimAlpha = clamp(iRim * (key * profile + dir * halo) * 0.72, 0.0, 0.92);
    half3 rimRgb = mix(half3(1.0), iRimColor.rgb, half(0.35));
    c = mix(c, rimRgb, half(rimAlpha));

    // Interactive press-light bloom spreading from tap position.
    if (iGlow > 0.001) {
        float2 gp = (fragCoord - iGlowPos) / max(min(res.x, res.y) * 0.75, 16.0);
        float gw = iGlow * exp(-dot(gp, gp) * 1.5);
        c = mix(c, half3(1.0), half(clamp(gw * 0.28 + gw * profile * 0.42, 0.0, 0.6)));
    }

    float bodyAlpha = clamp(op + bev * 0.14 + rimAlpha * 0.34, 0.06, 0.95);
    float aa = 1.0 - smoothstep(-0.75, 0.75, d);
    float finalAlpha = bodyAlpha * aa;

    return half4(clamp(c, half3(0.0), half3(1.0)) * half(finalAlpha), half(finalAlpha));
}
"""

/**
 * Optional native backdrop blur helper strictly for dedicated background layers
 * (Stage artwork/canvas behind controls, modal scrims). Do NOT attach to scrolling list rows.
 */
fun Modifier.mystifyBackdropBlur(radius: Dp): Modifier {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radius > 0.dp) {
        this.blur(radius = radius, edgeTreatment = BlurredEdgeTreatment.Unbounded)
    } else {
        this
    }
}

/**
 * Subtle spring press scale & opacity feedback matching `rust-glass/src/widgets/press.rs`.
 */
fun Modifier.liquidPressFeedback(
    interactionSource: MutableInteractionSource? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
): Modifier = composed {
    val src = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.972f else 1f,
        animationSpec = MystifySprings.press(),
        label = "liquidPressScale",
    )
    val base = this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
    if (onClick != null) {
        base.clickable(
            interactionSource = src,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
    } else {
        base
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
fun Modifier.agslLiquidGlassSurface(
    cornerRadiusPx: Float,
    panelColor: Color,
    accentColor: Color,
    rimColor: Color,
    opacity: Float,
    refractionStrength: Float = 0.35f,
    rimIntensity: Float = 0.75f,
    preset: GlassMaterialPreset = GlassMaterialPreset.THICK,
    isCapsule: Boolean = false,
    isLight: Boolean = false,
    pressGlow: Float = 0f,
): Modifier {
    val shader = remember { RuntimeShader(LIQUID_GLASS_AGSL) }
    val pArgb = panelColor.toArgb()
    val aArgb = accentColor.toArgb()
    val rArgb = rimColor.toArgb()

    return this.drawWithCache {
        val u = sanitizeLiquidGlassUniforms(
            widthPx = size.width,
            heightPx = size.height,
            cornerRadiusPx = cornerRadiusPx,
            refractionStrength = refractionStrength,
            rimIntensity = rimIntensity,
            panelOpacity = opacity,
            preset = preset,
            isCapsule = isCapsule,
            pressGlow = pressGlow,
        )
        shader.setFloatUniform("iResolution", u.widthPx, u.heightPx)
        shader.setFloatUniform("iCornerRadius", u.cornerRadiusPx)
        shader.setFloatUniform("iCornerPower", u.cornerPower)
        shader.setFloatUniform("iDepth", u.depthPx)
        shader.setFloatUniform("iRefraction", u.refractionStrength)
        shader.setFloatUniform("iDispersion", u.dispersion)
        shader.setFloatUniform("iRim", u.rimIntensity)
        shader.setFloatUniform("iRimBase", u.rimBase)
        shader.setFloatUniform("iDarkEdge", u.darkEdge)
        shader.setFloatUniform("iInnerGlow", u.innerGlow)
        shader.setFloatUniform("iInnerShadow", u.innerShadow)
        shader.setFloatUniform("iOpacity", u.panelOpacity)
        shader.setFloatUniform("iGlow", u.pressGlow)
        shader.setFloatUniform("iGlowPos", u.widthPx * 0.5f, u.heightPx * 0.5f)
        shader.setFloatUniform("iIsLight", if (isLight) 1f else 0f)
        shader.setColorUniform("iPanelColor", pArgb)
        shader.setColorUniform("iAccentColor", aArgb)
        shader.setColorUniform("iRimColor", rArgb)
        val brush = ShaderBrush(shader)
        onDrawBehind {
            drawRect(brush = brush)
        }
    }
}
