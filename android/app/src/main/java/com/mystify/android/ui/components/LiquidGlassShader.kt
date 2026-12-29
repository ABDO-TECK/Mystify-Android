package com.mystify.android.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import kotlin.math.max

/**
 * Pure rendering-tier selector for Liquid Glass surfaces across Android 8–15 (API 26–35).
 */
enum class GlassRenderTier {
    /** Android 13+ (API 33+): AGSL RuntimeShader refraction + chromatic specular rim. */
    AGSL_SHADER,
    /** Android 12 (API 31–32): Native layered frosted gradient + crisp rim stroke. */
    API31_FROSTED,
    /** Android 8–11 (API 26–30): Lightweight translucent glass fallback. */
    LEGACY_TRANSLUCENT,
}

fun resolveGlassRenderTier(sdkInt: Int): GlassRenderTier = when {
    sdkInt >= Build.VERSION_CODES.TIRAMISU -> GlassRenderTier.AGSL_SHADER
    sdkInt >= Build.VERSION_CODES.S -> GlassRenderTier.API31_FROSTED
    else -> GlassRenderTier.LEGACY_TRANSLUCENT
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
)

fun sanitizeLiquidGlassUniforms(
    widthPx: Float,
    heightPx: Float,
    cornerRadiusPx: Float,
    refractionStrength: Float = 0.22f,
    rimIntensity: Float = 0.34f,
    panelOpacity: Float = 0.24f,
): LiquidGlassUniforms {
    val w = if (widthPx.isFinite()) max(widthPx, 1f) else 1f
    val h = if (heightPx.isFinite()) max(heightPx, 1f) else 1f
    val maxR = minOf(w, h) * 0.5f
    val r = if (cornerRadiusPx.isFinite()) cornerRadiusPx.coerceIn(0f, maxR) else 0f
    val ref = if (refractionStrength.isFinite()) refractionStrength.coerceIn(0f, 1f) else 0.2f
    val rim = if (rimIntensity.isFinite()) rimIntensity.coerceIn(0f, 1f) else 0.3f
    val op = if (panelOpacity.isFinite()) panelOpacity.coerceIn(0.05f, 0.92f) else 0.24f
    return LiquidGlassUniforms(w, h, r, ref, rim, op)
}

/**
 * AGSL shader modeling Mystify's `rust-glass` optical material:
 * - Closed-form rounded-box SDF (zero loops, mobile-GPU friendly `half` precision).
 * - Directional refraction bevel near the perimeter edge.
 * - Top-left specular rim highlight with subtle lavender/ice chromatic dispersion tint.
 */
internal const val LIQUID_GLASS_AGSL: String = """
uniform float2 iResolution;
uniform float iCornerRadius;
uniform float iRefraction;
uniform float iRim;
uniform float iOpacity;
layout(color) uniform half4 iPanelColor;
layout(color) uniform half4 iAccentColor;
layout(color) uniform half4 iRimColor;

half sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return half(length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r);
}

half4 main(float2 fragCoord) {
    float2 res = max(iResolution, float2(1.0));
    float2 halfSize = res * 0.5;
    float2 p = fragCoord - halfSize;
    float r = clamp(iCornerRadius, 0.0, min(halfSize.x, halfSize.y));

    half dist = sdRoundedBox(p, halfSize, r);
    float2 norm = fragCoord / res;

    // Normalized distance inward from the glass bevel rim (0 at edge, 1 inside core).
    half edgeBand = max(half(min(res.x, res.y) * 0.14), half(12.0));
    half edgeT = clamp(-dist / edgeBand, half(0.0), half(1.0));
    half bevel = pow(half(1.0) - edgeT, half(2.4));

    // Subtle directional lighting from top-left + bottom-right counter-bounce.
    half diag = half(clamp(1.0 - (norm.x * 0.55 + norm.y * 0.85), 0.0, 1.0));
    half counter = half(clamp((norm.x * 0.4 + norm.y * 0.7) - 0.35, 0.0, 1.0));

    // Chromatic dispersion accent tucked gently inside the optical bevel.
    half3 baseRgb = iPanelColor.rgb;
    half3 refractRgb = mix(baseRgb, iAccentColor.rgb, half(iRefraction * 0.22) * bevel * (half(0.45) + diag));
    half3 dispersed = refractRgb + iRimColor.rgb * (bevel * half(iRim * 0.26) * (diag + counter * half(0.35)));

    // Crisp hairline inner glow right along the perimeter.
    half innerLine = half(1.0) - smoothstep(half(0.0), half(2.5), -dist);
    dispersed += iRimColor.rgb * innerLine * half(iRim * 0.32) * (half(0.55) + half(0.45) * diag);

    // Subtle micro-luminance depth across the frosted body.
    half gradAlpha = half(clamp(iOpacity + (1.0 - norm.y) * 0.06 + bevel * 0.08, 0.05, 0.94));
    half aaMask = half(1.0) - smoothstep(half(-0.75), half(0.75), dist);
    half finalAlpha = gradAlpha * aaMask;

    return half4(dispersed * finalAlpha, finalAlpha);
}
"""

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
        )
        shader.setFloatUniform("iResolution", u.widthPx, u.heightPx)
        shader.setFloatUniform("iCornerRadius", u.cornerRadiusPx)
        shader.setFloatUniform("iRefraction", u.refractionStrength)
        shader.setFloatUniform("iRim", u.rimIntensity)
        shader.setFloatUniform("iOpacity", u.panelOpacity)
        shader.setColorUniform("iPanelColor", pArgb)
        shader.setColorUniform("iAccentColor", aArgb)
        shader.setColorUniform("iRimColor", rArgb)
        val brush = ShaderBrush(shader)
        onDrawBehind {
            drawRect(brush = brush)
        }
    }
}
