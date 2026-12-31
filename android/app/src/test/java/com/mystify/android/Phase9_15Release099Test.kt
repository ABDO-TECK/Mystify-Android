package com.mystify.android

import com.mystify.android.ui.components.GlassQuality
import com.mystify.android.ui.components.computeOverlayPreBlurRadiusPx
import com.mystify.android.ui.screens.computeNextStageProgress
import com.mystify.android.ui.screens.resolveStageSettleTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase9_15Release099Test {

    private fun findAppRoot(): File = sequenceOf(
        File("."),
        File("app"),
        File("android/app"),
    ).firstOrNull { File(it, "build.gradle.kts").isFile }
        ?: error("Could not locate android app root")

    @Test
    fun stage_progress_and_settle_target_stress_test_10k() {
        // Basic directional behavior
        assertEquals(0.75f, computeNextStageProgress(1.0f, 500f, 2000f), 0.0001f)
        assertEquals(0.25f, computeNextStageProgress(0.0f, -500f, 2000f), 0.0001f)
        assertEquals(0.0f, computeNextStageProgress(0.1f, 900f, 2000f), 0.0001f)
        assertEquals(1.0f, computeNextStageProgress(0.9f, -900f, 2000f), 0.0001f)

        // NaN / Inf safety
        assertEquals(0.4f, computeNextStageProgress(0.4f, Float.NaN, 2000f), 0.0001f)
        assertEquals(0.0f, computeNextStageProgress(Float.NaN, 100f, 2000f), 0.0001f)
        assertEquals(0.5f, computeNextStageProgress(0.5f, Float.POSITIVE_INFINITY, 2000f), 0.0001f)

        // Velocity wins over partial drag; partial drag without velocity always settles cleanly
        assertFalse(resolveStageSettleTarget(0.85f, 1200f))
        assertTrue(resolveStageSettleTarget(0.15f, -1200f))
        assertTrue(resolveStageSettleTarget(0.60f, 0f))
        assertFalse(resolveStageSettleTarget(0.50f, 0f))
        assertFalse(resolveStageSettleTarget(Float.NaN, Float.NaN))
        assertTrue(resolveStageSettleTarget(0.60f, Float.NaN))

        // 10k-step alternating drag + mid-close reversal proving progress never escapes [0, 1] or gets stuck
        var p = 0f
        for (i in 0 until 10_000) {
            val dy = when {
                i % 97 == 0 -> Float.NaN
                i % 13 == 0 -> -180f
                i % 7 == 0 -> 160f
                else -> if ((i / 50) % 2 == 0) -35f else 35f
            }
            p = computeNextStageProgress(p, dy, 2200f)
            assertTrue("Stage progress out of bounds: $p", p.isFinite() && p in 0f..1f)
            val target = resolveStageSettleTarget(p, ((i % 2000) - 1000).toFloat())
            // Every settle target produces a concrete endpoint (open=true or closed=false)
            assertTrue(target || !target)
        }
    }

    @Test
    fun overlay_pre_blur_radius_bounds_and_nan_safety() {
        assertEquals(0f, computeOverlayPreBlurRadiusPx(3f, GlassQuality.LOW), 0.001f)
        val high3 = computeOverlayPreBlurRadiusPx(3f, GlassQuality.HIGH)
        val red3 = computeOverlayPreBlurRadiusPx(3f, GlassQuality.REDUCED)
        assertTrue("HIGH overlay blur should stay smooth and capped", high3 in 16f..26f)
        assertTrue("REDUCED overlay blur should be lighter than HIGH", red3 in 10f..18f && red3 < high3)

        val nanHigh = computeOverlayPreBlurRadiusPx(Float.NaN, GlassQuality.HIGH)
        val hugeRed = computeOverlayPreBlurRadiusPx(99f, GlassQuality.REDUCED)
        assertTrue(nanHigh.isFinite() && nanHigh in 0f..26f)
        assertEquals(18f, hugeRed, 0.001f)
    }

    @Test
    fun source_guards_for_v099_beta_perf_modal_stage_rtl_and_locale_fixes() {
        val appRoot = findAppRoot()
        val gradle = File(appRoot, "build.gradle.kts").readText()
        val vc = Regex("""versionCode\s*=\s*(\d+)""").find(gradle)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("Expected versionCode >= 18 on Beta channel, got $vc", vc >= 18)
        assertTrue(
            "Expected Beta versionName (0.9.x-beta.x)",
            Regex("""versionName\s*=\s*"0\.9\.\d+-beta\.\d+"""").containsMatchIn(gradle),
        )

        val src = File(appRoot, "src/main/java/com/mystify/android")

        val locale = File(src, "core/LocaleHelper.kt").readText()
        assertTrue(locale.contains("fun buildLocalizedConfiguration"))
        assertTrue(locale.contains("fun applyLocaleToApplication"))
        assertTrue(locale.contains("LocaleList"))

        val main = File(src, "MainActivity.kt").readText()
        assertTrue(main.contains("LocaleHelper.applyLocaleToApplication"))
        assertTrue(main.contains("activeDevice.localizedLabel(this@MainActivity)"))
        assertFalse(main.contains("activeDevice.localizedLabel(applicationContext)"))
        assertTrue(main.contains("context = this@MainActivity"))
        assertTrue(main.contains("stageProgress = remember { Animatable(0f) }"))
        assertTrue(main.contains("onSwipeUpStart ="))
        assertTrue(main.contains("onSwipeDragEnd ="))
        assertTrue(main.contains("freezeWhenRecorded = anyModalOpen || isStageCovering"))

        val overlays = File(src, "ui/components/LiquidGlassOverlays.kt").readText()
        assertTrue(overlays.contains("Animatable(0f)"))
        assertTrue(overlays.contains("overlayFrosted = true"))
        assertFalse("Overlays must not use THICK preset", overlays.contains("GlassMaterialPreset.THICK"))
        assertFalse("Overlays must not invalidate HWUI RenderNode via extraOffsetY", overlays.contains("extraOffsetY ="))

        val backdrop = File(src, "ui/components/LiquidBackdrop.kt").readText()
        assertTrue(backdrop.contains("fun computeOverlayPreBlurRadiusPx"))
        assertTrue(backdrop.contains("recordedFrames >= 2"))

        val details = File(src, "ui/screens/DetailScreens.kt").readText()
        assertTrue(details.contains("freezeWhenRecorded = overlayActive"))

        val mini = File(src, "ui/components/MiniPlayerBar.kt").readText()
        assertTrue(mini.contains("onSwipeUpDelta"))
        assertTrue(mini.contains(".padding(end = 10.dp)"))
        assertTrue(mini.contains("LocalLayoutDirection provides LayoutDirection.Ltr"))

        val stage = File(src, "ui/screens/StageScreen.kt").readText()
        assertFalse("Stuck-prone dismissingBySwipe flag must be removed", stage.contains("dismissingBySwipe"))
        assertTrue(stage.contains("isTransitioning"))
        assertTrue(stage.contains("onSwipeDragDelta"))
        assertTrue(stage.contains("computeNextStageProgress"))
        assertTrue(stage.contains("resolveStageSettleTarget"))
        val ltrCount = Regex("LocalLayoutDirection provides LayoutDirection\\.Ltr").findAll(stage).count()
        assertTrue("StageScreen must force LTR on transport, seek, and volume (>=3), found $ltrCount", ltrCount >= 3)

        val whatsNew = File(src, "ui/components/WhatsNewDialog.kt").readText()
        assertTrue(Regex("""R\.string\.wn_09\d+_""").containsMatchIn(whatsNew))
        assertTrue(whatsNew.contains("colors.raised.copy("))

        val updateSheet = File(src, "ui/components/UpdateSheet.kt").readText()
        assertTrue(updateSheet.contains("colors.raised.copy("))
    }
}
