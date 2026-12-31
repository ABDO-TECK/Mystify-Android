package com.mystify.android

import com.mystify.android.core.LocaleHelper
import com.mystify.android.ui.components.GlassMaterialPreset
import com.mystify.android.ui.components.GlassQuality
import com.mystify.android.ui.components.computeDropletGeometry
import com.mystify.android.ui.components.computePreBlurRadiusPx
import com.mystify.android.ui.components.resolveTabSlotFromX
import com.mystify.android.ui.screens.computePullRefreshVisual
import com.mystify.android.ui.theme.shouldUseArabicTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Phase 9.11 regression, stress, and 12-locale parity test suite:
 * - Liquid Glass hardware Gaussian pre-blur & live overlay backdrop chain
 * - Consolidated Stage 3-dot menu
 * - Home floating pull-to-refresh arrow & removal of top shortcuts / Refresh button
 * - RTL bottom navigation bar hit-testing & droplet mirror symmetry
 * - IBM Plex Sans Arabic typography & TTF integrity
 * - Full 12-locale XML parity, format-specifier matching, and no-BOM check
 */
class Phase9_11UxGlassRtlI18nTest {

    private fun findAppRoot(): File = sequenceOf(
        File("."),
        File("app"),
        File("android/app"),
    ).firstOrNull { File(it, "build.gradle.kts").isFile }
        ?: error("Could not locate android app root")

    private fun findRepoRoot(): File {
        val app = findAppRoot().canonicalFile
        return app.parentFile.parentFile
    }

    @Test
    fun rtl_and_ltr_bottom_bar_slot_resolution_and_stress_10k() {
        val totalW = 1000f
        val pad = 20f
        val count = 4

        // Physical X centers for 4 slots: 140, 380, 620, 860
        val centers = listOf(140f, 380f, 620f, 860f)
        for (i in 0 until count) {
            val ltr = resolveTabSlotFromX(centers[i], totalW, pad, count, isRtl = false)
            assertEquals("LTR center $i", i.toFloat(), ltr, 0.01f)
            val rtl = resolveTabSlotFromX(centers[i], totalW, pad, count, isRtl = true)
            assertEquals("RTL center $i", (count - 1 - i).toFloat(), rtl, 0.01f)
        }

        // Stress test with NaN, Inf, negative, and huge coordinates.
        repeat(10_000) { i ->
            val x = when {
                i % 50 == 0 -> Float.NaN
                i % 40 == 0 -> Float.POSITIVE_INFINITY
                i % 30 == 0 -> Float.NEGATIVE_INFINITY
                else -> (i % 1400) - 200f
            }
            val ltr = resolveTabSlotFromX(x, totalW, pad, count, isRtl = false)
            val rtl = resolveTabSlotFromX(x, totalW, pad, count, isRtl = true)
            assertTrue(ltr.isFinite() && ltr in 0f..3f)
            assertTrue(rtl.isFinite() && rtl in 0f..3f)
            if (x.isFinite()) {
                assertEquals(3f, ltr + rtl, 0.001f)
            }
        }
    }

    @Test
    fun droplet_geometry_rtl_mirror_symmetry_and_stress_10k() {
        val slotW = 240f
        val barH = 192f
        val pad = 18f
        val totalW = pad * 2f + slotW * 4f

        val gLtr = computeDropletGeometry(slotW, barH, 0f, 4, swell = 1f, dragVelocityRatio = 0f, padPx = pad, isRtl = false)
        val gRtl = computeDropletGeometry(slotW, barH, 0f, 4, swell = 1f, dragVelocityRatio = 0f, padPx = pad, isRtl = true)
        assertEquals(totalW - gLtr.widthPx, gLtr.leftPx + gRtl.leftPx, 0.01f)
        assertEquals(gLtr.widthPx, gRtl.widthPx, 0.01f)

        repeat(10_000) { i ->
            val slot = (i % 400) / 100f
            val swell = (i % 11) / 10f
            val vel = (i % 9) / 8f
            val g = computeDropletGeometry(slotW, barH, slot, 4, swell, vel, pad, isRtl = i % 2 == 0)
            assertTrue(g.leftPx.isFinite() && g.leftPx >= pad * 0.4f - 0.01f)
            assertTrue(g.leftPx + g.widthPx <= totalW - pad * 0.4f + 0.01f)
            assertTrue(g.widthPx > 0f && g.heightPx > 0f)
        }
    }

    @Test
    fun pre_blur_radius_is_zero_for_sharp_presets_and_bounded_for_frosted() {
        for (preset in listOf(GlassMaterialPreset.CLEAR, GlassMaterialPreset.LENS, GlassMaterialPreset.BLOB)) {
            assertEquals(0f, computePreBlurRadiusPx(preset, 3f, GlassQuality.HIGH), 0.001f)
            assertEquals(0f, computePreBlurRadiusPx(preset, 3f, GlassQuality.REDUCED), 0.001f)
            assertEquals(0f, computePreBlurRadiusPx(preset, 3f, GlassQuality.LOW), 0.001f)
        }
        assertEquals(0f, computePreBlurRadiusPx(GlassMaterialPreset.THICK, 3f, GlassQuality.LOW), 0.001f)
        assertEquals(0f, computePreBlurRadiusPx(GlassMaterialPreset.REGULAR, 3f, GlassQuality.LOW), 0.001f)

        val thickHigh = computePreBlurRadiusPx(GlassMaterialPreset.THICK, 3f, GlassQuality.HIGH)
        val thickReduced = computePreBlurRadiusPx(GlassMaterialPreset.THICK, 3f, GlassQuality.REDUCED)
        assertTrue(thickHigh in 20f..34f)
        assertTrue(thickReduced > 0f && thickReduced < thickHigh)

        val regHigh = computePreBlurRadiusPx(GlassMaterialPreset.REGULAR, 3f, GlassQuality.HIGH)
        val regReduced = computePreBlurRadiusPx(GlassMaterialPreset.REGULAR, 3f, GlassQuality.REDUCED)
        assertTrue(regHigh in 5f..16f)
        assertTrue(regReduced > 0f && regReduced < regHigh)

        assertTrue(computePreBlurRadiusPx(GlassMaterialPreset.THICK, Float.NaN, GlassQuality.HIGH).isFinite())
    }

    @Test
    fun pull_refresh_visual_bounds_and_nan_safety() {
        val hidden = computePullRefreshVisual(0f, isRefreshing = false)
        assertFalse(hidden.visible)
        assertEquals(0f, hidden.alpha, 0.001f)

        val mid = computePullRefreshVisual(0.5f, isRefreshing = false)
        assertTrue(mid.visible)
        assertTrue(mid.alpha in 0.5f..0.7f)
        assertTrue(mid.rotationDegrees in 100f..160f)

        val full = computePullRefreshVisual(1.2f, isRefreshing = false)
        assertTrue(full.visible)
        assertEquals(1f, full.alpha, 0.001f)
        assertEquals(270f, full.rotationDegrees, 0.001f)

        val active = computePullRefreshVisual(0f, isRefreshing = true)
        assertTrue(active.visible)
        assertEquals(1f, active.alpha, 0.001f)
        assertEquals(1f, active.scale, 0.001f)

        val nan = computePullRefreshVisual(Float.NaN, isRefreshing = false)
        assertFalse(nan.visible)
        assertTrue(nan.progress.isFinite() && nan.alpha.isFinite())
    }

    @Test
    fun arabic_typography_and_locale_helper_resolution() {
        assertTrue(shouldUseArabicTypography("ar"))
        assertTrue(shouldUseArabicTypography("ar-EG"))
        assertTrue(shouldUseArabicTypography("AR_SA"))
        assertFalse(shouldUseArabicTypography("en"))
        assertFalse(shouldUseArabicTypography("fr-FR"))
        assertFalse(shouldUseArabicTypography(""))
        assertFalse(shouldUseArabicTypography(null))

        assertEquals("ar", LocaleHelper.resolveEffectiveLocaleTag("ar", "en-US"))
        assertEquals("es-MX", LocaleHelper.resolveEffectiveLocaleTag("", "es-MX"))
        assertEquals("fr", LocaleHelper.resolveEffectiveLocaleTag("   ", "fr"))
        assertEquals("en", LocaleHelper.resolveEffectiveLocaleTag("", ""))
    }

    private fun parseStringResources(file: File): Map<String, String> {
        val raw = file.readBytes()
        assertFalse(
            "UTF-8 BOM forbidden in ${file.path}",
            raw.size >= 3 && raw[0] == 0xEF.toByte() && raw[1] == 0xBB.toByte() && raw[2] == 0xBF.toByte(),
        )
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val node = nodes.item(i)
            val name = node.attributes.getNamedItem("name").nodeValue
            map[name] = node.textContent.orEmpty()
        }
        return map
    }

    private fun extractFormatSpecs(value: String): List<String> =
        Regex("""%\d+\$[sdf]|%%""").findAll(value).map { it.value }.sorted().toList()

    @Test
    fun all_12_locale_strings_xml_have_100_percent_key_and_format_parity() {
        val resDir = File(findAppRoot(), "src/main/res")
        val base = parseStringResources(File(resDir, "values/strings.xml"))
        assertTrue("Expected 480+ base string keys", base.size >= 480)

        val locales = listOf("ar", "de", "es", "fr", "it", "ja", "ko", "pt", "ru", "tr", "zh")
        for (loc in locales) {
            val f = File(resDir, "values-$loc/strings.xml")
            assertTrue("Missing $f", f.isFile)
            val translated = parseStringResources(f)
            val missing = base.keys - translated.keys
            assertTrue("Locale '$loc' missing ${missing.size} keys: ${missing.take(10)}", missing.isEmpty())
            for ((k, baseVal) in base) {
                val locVal = translated[k]!!
                assertEquals(
                    "Format specifier mismatch in values-$loc for '$k': base='$baseVal' loc='$locVal'",
                    extractFormatSpecs(baseVal),
                    extractFormatSpecs(locVal),
                )
            }
        }
    }

    @Test
    fun source_guards_for_glass_stage_home_fonts_and_no_release_bump() {
        val appRoot = findAppRoot()
        val src = File(appRoot, "src/main/java/com/mystify/android")

        val gradle = File(appRoot, "build.gradle.kts").readText()
        val vc = Regex("""versionCode\s*=\s*(\d+)""").find(gradle)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("Expected versionCode >= 15 on Beta channel, got $vc", vc >= 15)
        assertTrue(
            "Expected Beta versionName (0.9.x-beta.x)",
            Regex("""versionName\s*=\s*"0\.9\.\d+-beta\.\d+"""").containsMatchIn(gradle),
        )

        val main = File(src, "MainActivity.kt").readText()
        assertTrue(main.contains("rootSceneBackdrop"))
        assertTrue(main.contains("LocaleHelper.wrapContext"))
        assertTrue(main.contains("clearPageDiskCache"))

        val backdrop = File(src, "ui/components/LiquidBackdrop.kt").readText()
        assertTrue(backdrop.contains("val trackedOffset = localOffset.value"))
        assertTrue(backdrop.contains("createBlurEffect"))
        assertTrue(backdrop.contains("createChainEffect"))

        val overlays = File(src, "ui/components/LiquidGlassOverlays.kt").readText()
        assertTrue(overlays.contains("GlassMaterialPreset.REGULAR"))
        assertTrue(overlays.contains("extraOffsetY = { animDragY }"))

        val stage = File(src, "ui/screens/StageScreen.kt").readText()
        assertTrue(stage.contains("Icons.Rounded.MoreVert"))
        assertTrue(stage.contains("showStageMenu"))
        assertTrue(stage.contains("onToggleCanvas"))
        assertTrue(stage.contains("Icons.Rounded.Videocam"))

        val home = File(src, "ui/screens/HomeScreen.kt").readText()
        assertTrue(home.contains("PullToRefreshBox"))
        assertFalse(home.contains("p7_quick_discover"))
        assertFalse(home.contains("p7_ai_dj"))

        val fontDir = File(appRoot, "src/main/res/font")
        for (name in listOf(
            "ibm_plex_sans_arabic_regular.ttf",
            "ibm_plex_sans_arabic_medium.ttf",
            "ibm_plex_sans_arabic_semibold.ttf",
            "ibm_plex_sans_arabic_bold.ttf",
        )) {
            val f = File(fontDir, name)
            assertTrue("Missing font $name", f.isFile && f.length() > 100_000L)
            val b = f.readBytes()
            val isTtf = (b[0] == 0x00.toByte() && b[1] == 0x01.toByte() && b[2] == 0x00.toByte() && b[3] == 0x00.toByte()) ||
                (b[0] == 'O'.code.toByte() && b[1] == 'T'.code.toByte() && b[2] == 'T'.code.toByte() && b[3] == 'O'.code.toByte())
            assertTrue("Invalid TTF header in $name", isTtf)
        }

        val notice = File(findRepoRoot(), "NOTICE.md").readText()
        assertTrue(notice.contains("IBM Plex Sans Arabic"))
    }
}
