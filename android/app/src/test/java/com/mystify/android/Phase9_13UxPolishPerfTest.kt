package com.mystify.android

import com.mystify.android.ui.components.MainTab
import com.mystify.android.ui.components.PRIMARY_BOTTOM_TABS
import com.mystify.android.ui.components.resolveLyricFontFamily
import com.mystify.android.ui.components.resolvePrimaryBarSlot
import com.mystify.android.ui.components.resolveSliderFraction
import com.mystify.android.ui.screens.SEARCH_BROWSE_CATEGORIES
import com.mystify.android.ui.screens.computeStageSwipeDismissVisual
import com.mystify.android.ui.screens.shouldDismissStageSwipe
import com.mystify.android.ui.theme.ArabicTitleFontFamily
import com.mystify.android.ui.theme.extractSmartCoverPaletteFromPixels
import com.mystify.android.ui.theme.fallbackCoverPaletteFromRgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase9_13UxPolishPerfTest {

    private fun findAppRoot(): File = sequenceOf(
        File("."),
        File("app"),
        File("android/app"),
    ).firstOrNull { File(it, "build.gradle.kts").isFile }
        ?: error("Could not locate android app root")

    @Test
    fun smart_cover_palette_extracts_distinct_multi_color_hues_and_handles_edges() {
        assertNull(extractSmartCoverPaletteFromPixels(IntArray(0), 0, 0))
        assertNull(extractSmartCoverPaletteFromPixels(IntArray(16) { 0x00000000 }, 4, 4))

        // Synthetic 16x16 cover: vivid crimson left half + vivid cyan right half
        val w = 16
        val h = 16
        val pixels = IntArray(w * h) { i ->
            val x = i % w
            if (x < w / 2) 0xFFE53935.toInt() else 0xFF00ACC1.toInt()
        }
        val palette = extractSmartCoverPaletteFromPixels(pixels, w, h)
        assertNotNull(palette)
        palette!!
        assertNotEquals("Primary and secondary colors must be distinct hues", palette.primaryRgb, palette.secondaryRgb)

        // Monochrome gray cover should still produce a safe non-null palette
        val gray = IntArray(16) { 0xFF808080.toInt() }
        val grayPalette = extractSmartCoverPaletteFromPixels(gray, 4, 4)
        assertNotNull(grayPalette)

        val fb = fallbackCoverPaletteFromRgb(0xFF7B61FF.toInt())
        assertNotEquals(fb.primaryRgb, fb.secondaryRgb)
    }

    @Test
    fun slider_fraction_mirrors_correctly_in_arabic_rtl_and_handles_nan_stress() {
        assertEquals(0.0f, resolveSliderFraction(10f, 10f, 110f, isRtl = false), 0.0001f)
        assertEquals(0.25f, resolveSliderFraction(35f, 10f, 110f, isRtl = false), 0.0001f)
        assertEquals(1.0f, resolveSliderFraction(110f, 10f, 110f, isRtl = false), 0.0001f)

        assertEquals(1.0f, resolveSliderFraction(10f, 10f, 110f, isRtl = true), 0.0001f)
        assertEquals(0.75f, resolveSliderFraction(35f, 10f, 110f, isRtl = true), 0.0001f)
        assertEquals(0.0f, resolveSliderFraction(110f, 10f, 110f, isRtl = true), 0.0001f)

        assertEquals(0f, resolveSliderFraction(Float.NaN, 10f, 110f, isRtl = true), 0.0001f)
        assertEquals(0f, resolveSliderFraction(50f, Float.POSITIVE_INFINITY, 110f, isRtl = false), 0.0001f)

        for (i in 0..10_000) {
            val x = 10f + i * 0.01f
            val ltr = resolveSliderFraction(x, 10f, 110f, isRtl = false)
            val rtl = resolveSliderFraction(x, 10f, 110f, isRtl = true)
            assertTrue(ltr.isFinite() && ltr in 0f..1f)
            assertTrue(rtl.isFinite() && rtl in 0f..1f)
            assertEquals(1f, ltr + rtl, 0.001f)
        }
    }

    @Test
    fun stage_swipe_dismiss_visual_and_threshold_stress_test() {
        val rest = computeStageSwipeDismissVisual(0f, 2000f)
        assertEquals(0f, rest.progress, 0.0001f)
        assertEquals(1f, rest.scale, 0.0001f)
        assertEquals(0f, rest.cornerRadiusDp, 0.0001f)

        val mid = computeStageSwipeDismissVisual(480f, 2000f)
        assertTrue(mid.progress in 0.4f..0.6f)
        assertTrue(mid.scale < 1f && mid.cornerRadiusDp > 10f && mid.glassRimAlpha > 0f)

        assertFalse(shouldDismissStageSwipe(100f, 100f, 2000f))
        assertTrue(shouldDismissStageSwipe(500f, 0f, 2000f))
        assertTrue(shouldDismissStageSwipe(120f, 1200f, 2000f))
        assertFalse(shouldDismissStageSwipe(Float.NaN, Float.POSITIVE_INFINITY, 2000f))

        var lastProg = -1f
        for (i in 0..10_000) {
            val drag = i * 0.15f
            val v = computeStageSwipeDismissVisual(drag, 2000f)
            assertTrue(v.progress.isFinite() && v.progress in 0f..1f)
            assertTrue(v.progress >= lastProg)
            assertTrue(v.scale in 0.92f..1f)
            assertTrue(v.cornerRadiusDp in 0f..36f)
            lastProg = v.progress
        }
    }

    @Test
    fun split_bottom_bar_and_search_categories_and_arabic_lyric_font() {
        assertEquals(listOf(MainTab.HOME, MainTab.LIBRARY, MainTab.ACCOUNT), PRIMARY_BOTTOM_TABS)
        assertEquals(0, resolvePrimaryBarSlot(MainTab.HOME))
        assertEquals(1, resolvePrimaryBarSlot(MainTab.LIBRARY))
        assertEquals(2, resolvePrimaryBarSlot(MainTab.ACCOUNT))
        assertEquals(-1, resolvePrimaryBarSlot(MainTab.SEARCH))

        assertEquals(8, SEARCH_BROWSE_CATEGORIES.size)
        assertEquals(8, SEARCH_BROWSE_CATEGORIES.map { it.id }.toSet().size)
        assertTrue(SEARCH_BROWSE_CATEGORIES.all { it.query.isNotBlank() && it.colorStart != it.colorEnd })

        assertEquals(ArabicTitleFontFamily, resolveLyricFontFamily("بحبك يا حبيبي", null))
        assertEquals(null, resolveLyricFontFamily("Starlight", null))
    }

    @Test
    fun source_guards_for_phase_9_13_perf_contrast_palette_swipe_and_no_release_bump() {
        val appRoot = findAppRoot()
        val gradle = File(appRoot, "build.gradle.kts").readText()
        val vc = Regex("""versionCode\s*=\s*(\d+)""").find(gradle)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("Expected versionCode >= 16 on Beta channel, got $vc", vc >= 16)
        assertTrue(
            "Expected Beta versionName (0.9.x-beta.x)",
            Regex("""versionName\s*=\s*"0\.9\.\d+-beta\.\d+"""").containsMatchIn(gradle),
        )

        val src = File(appRoot, "src/main/java/com/mystify/android")
        val backdrop = File(src, "ui/components/LiquidBackdrop.kt").readText()
        assertTrue(backdrop.contains("freezeWhenRecorded"))
        assertTrue(backdrop.contains("isAnimating"))

        val overlays = File(src, "ui/components/LiquidGlassOverlays.kt").readText()
        assertTrue(overlays.contains("isAnimating = isModalAnimating"))
        assertTrue(overlays.contains("isAnimating = isSheetAnimating"))
        assertTrue(overlays.contains("colors.popup.copy(alpha ="))

        val controls = File(src, "ui/components/LiquidGlassControls.kt").readText()
        assertTrue(controls.contains("isRtl = isRtl"))
        assertTrue(controls.contains("insideGlass && isGlass"))

        val main = File(src, "MainActivity.kt").readText()
        assertTrue(main.contains("extractCoverPaletteFromUrl"))
        assertTrue(main.contains("freezeWhenRecorded = true"))

        val stage = File(src, "ui/screens/StageScreen.kt").readText()
        assertTrue(stage.contains("stageSwipeGesture"))
        assertTrue(stage.contains("extractedCoverPalette"))

        val nav = File(src, "ui/components/NavigationChrome.kt").readText()
        assertTrue(nav.contains("PRIMARY_BOTTOM_TABS"))
        assertTrue(nav.contains("onSelectTab(MainTab.SEARCH)"))

        val search = File(src, "ui/screens/SearchScreen.kt").readText()
        assertTrue(search.contains("SEARCH_BROWSE_CATEGORIES"))
        assertTrue(search.contains("SearchPortraitDiscoveryCard"))
    }
}
