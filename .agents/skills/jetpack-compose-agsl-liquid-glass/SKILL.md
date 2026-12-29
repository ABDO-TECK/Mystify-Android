---
name: jetpack-compose-agsl-liquid-glass
description: >-
  Use this skill when designing or implementing Jetpack Compose Liquid Glass UI
  surfaces, AGSL RuntimeShader optical refraction/rim lighting shaders (Android 13+
  API 33+), RenderEffect frosted blurs, continuous squircle borders, and Mystify
  spring physics with graceful API 26-32 fallbacks.
---

# Jetpack Compose + Liquid Glass + AGSL Shaders

Build high-craft, GPU-efficient **Liquid Glass** surfaces faithful to `docs/DESIGN_SYSTEM.md` across Android API 26–35.

## API-Level Rendering Tiering (Mandatory)

1. **Android 13+ (API 33+) — Full AGSL `RuntimeShader`:**
   - Guard all `android.graphics.RuntimeShader` and `ShaderBrush` code behind `Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU` (`@RequiresApi(33)`).
   - Prefer `half` / `half2` / `half3` / `half4` for color math in AGSL to reduce register pressure and power draw on mobile GPUs.
   - Entry point signature: `half4 main(float2 fragCoord)`.
   - Declare explicit uniforms (`layout(color) uniform half4 ...` or `uniform float2 iResolution`, `uniform float iCornerRadius`, `uniform float iRefraction`, `uniform float iTime`, `uniform float iOpacity`).
   - Cache `RuntimeShader` with `remember(...)` and update uniforms inside `drawWithCache` (avoid allocating shaders or brushes inside `drawBehind` per frame).
   - Clamp refraction coordinates and alpha values (`clamp(...)`) and guard against zero/NaN dimensions (`max(iResolution, float2(1.0))`) so drivers never crash or produce NaN pixels.
2. **Android 12 (API 31–32) — Native `RenderEffect` + Layered Specular Rim:**
   - Combine frosted tinted gradient fill, `RenderEffect.createBlurEffect` (when safe), specular top-left rim stroke, and soft elevation shadow.
3. **Android 8–11 (API 26–30) — Lightweight Translucent Glass Fallback:**
   - Use translucent multi-stop vertical gradient fill, dual-tone hairline border (`colors.tone(0.26f)` → `colors.tone(0.08f)` → `colors.tone(0.14f)`), and subtle ambient elevation shadow.

## Mystify Material & Motion Tokens

- Always read colors/radii from `LocalMystifyColors`, `LocalMystifyLook`, and `LocalMystifySkin` (respect `LIQUID_GLASS` vs `MYSTIFY_FLAT` and Light vs Dark themes).
- Reuse spring presets from `MystifySprings` (`SNAP`, `SMOOTH`, `PRESS`, `BOUNCY`).
- Honor reduced motion / battery-saver mode: skip or freeze continuous `iTime` shader/wave animations when animations are disabled or `PowerManager.isPowerSaveMode` is true, and pause animations when lifecycle is below `RESUMED`.

## Performance & Accessibility Checklist

- Ensure text foreground contrast meets >= 4.5:1 against translucent fills (`light <= 54/255` under text).
- Keep shader loops bounded (constant small iteration count or closed-form SDF superellipse/rounded-rect math).
- Test uniform sanitization helpers via pure JVM unit tests (valid dimensions, extreme aspect ratios, 0dp radius, opacity bounds).
- Avoid `graphicsLayer` blur chaining on deeply nested scrolling `LazyColumn` items (prefer static rim + translucent fill on rows, AGSL shader on hero panels, sheets, bars, and player surfaces).
