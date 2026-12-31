package com.mystify.android

import androidx.compose.ui.graphics.Color
import com.mystify.android.ui.components.resolveFlingTargetSlot
import com.mystify.android.ui.screens.computeStageTransitionAlpha
import com.mystify.android.ui.screens.deriveStageCoverPalette
import com.mystify.android.ui.theme.extractSmartCoverPaletteFromPixels
import com.mystify.android.ui.theme.fallbackCoverPaletteFromRgb
import com.mystify.android.ui.theme.isNeutralArtworkChroma
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase9_16Release0910Test {

    private fun findAppRoot(): File = sequenceOf(
        File("."),
        File("app"),
        File("android/app"),
    ).firstOrNull { File(it, "build.gradle.kts").isFile }
        ?: error("Could not locate android app root")

    private fun assertRgbNeutral(rgb: Int, label: String) {
        val r = (rgb ushr 16) and 0xFF
        val g = (rgb ushr 8) and 0xFF
        val b = rgb and 0xFF
        assertEquals("$label R!=G ($r,$g,$b)", r, g)
        assertEquals("$label G!=B ($r,$g,$b)", g, b)
    }

    @Test
    fun bottom_bar_droplet_fling_target_stress_test_10k() {
        // LTR flings
        assertEquals(2, resolveFlingTargetSlot(1.1f, 900f, slotCount = 3, isRtl = false))
        assertEquals(0, resolveFlingTargetSlot(1.2f, -900f, slotCount = 3, isRtl = false))
        assertEquals(1, resolveFlingTargetSlot(1.2f, 100f, slotCount = 3, isRtl = false))
        assertEquals(2, resolveFlingTargetSlot(2.0f, 3000f, slotCount = 3, isRtl = false))
        assertEquals(0, resolveFlingTargetSlot(0.0f, -3000f, slotCount = 3, isRtl = false))

        // RTL flings (physical negative X velocity advances to higher logical slot index)
        assertEquals(2, resolveFlingTargetSlot(1.1f, -900f, slotCount = 3, isRtl = true))
        assertEquals(0, resolveFlingTargetSlot(1.2f, 900f, slotCount = 3, isRtl = true))

        // NaN / Inf safety
        assertEquals(0, resolveFlingTargetSlot(Float.NaN, Float.NaN, slotCount = 3, isRtl = false))
        assertEquals(1, resolveFlingTargetSlot(1.0f, Float.POSITIVE_INFINITY, slotCount = 3, isRtl = true))

        for (i in 0 until 10_000) {
            val slot = if (i % 73 == 0) Float.NaN else (i % 300) / 100f
            val vel = when {
                i % 59 == 0 -> Float.POSITIVE_INFINITY
                i % 61 == 0 -> Float.NEGATIVE_INFINITY
                else -> ((i % 4000) - 2000).toFloat()
            }
            val target = resolveFlingTargetSlot(slot, vel, slotCount = 3, isRtl = (i and 1) == 0)
            assertTrue("Target slot out of bounds: $target", target in 0..2)
        }
    }

    @Test
    fun stage_transition_alpha_smoothness_and_bounds() {
        assertEquals(1f, computeStageTransitionAlpha(1f), 0.001f)
        assertEquals(0.30f, computeStageTransitionAlpha(0f), 0.001f)
        assertEquals(1f, computeStageTransitionAlpha(Float.NaN), 0.001f)

        var prev = -1f
        for (i in 0..1000) {
            val p = i / 1000f
            val a = computeStageTransitionAlpha(p)
            assertTrue(a.isFinite() && a in 0.30f..1f)
            assertTrue("Alpha must increase monotonically at p=$p: $a < $prev", a + 0.0001f >= prev)
            prev = a
        }
    }

    @Test
    fun upstream_v0102_monochrome_and_cool_hue_artwork_palette() {
        assertTrue(isNeutralArtworkChroma(0f, 0f))
        assertTrue(isNeutralArtworkChroma(0.02f, 0.5f))
        assertTrue(isNeutralArtworkChroma(0.8f, 0.04f))
        assertFalse(isNeutralArtworkChroma(0.6f, 0.7f))

        for (gray in listOf(0xFF000000.toInt(), 0xFF404040.toInt(), 0xFFD1D2D1.toInt(), 0xFFFFFFFF.toInt())) {
            val pal = fallbackCoverPaletteFromRgb(gray)
            assertRgbNeutral(pal.primaryRgb, "primary")
            assertRgbNeutral(pal.secondaryRgb, "secondary")
            assertRgbNeutral(pal.tertiaryRgb, "tertiary")
            assertRgbNeutral(pal.deepRgb, "deep")

            val stage = deriveStageCoverPalette(
                coverRgb = gray,
                fallbackAccent = Color(0xFF7B61FF),
                bgTop = Color(0xFF0A0A0E),
                bgBottom = Color(0xFF040406),
                isLight = false,
                extractedPalette = pal,
            )
            assertEquals(stage.top.red, stage.top.green, 0.002f)
            assertEquals(stage.top.green, stage.top.blue, 0.002f)
            assertEquals(stage.primaryOrb.red, stage.primaryOrb.blue, 0.002f)
        }

        // Pure monochrome pixels stay neutral gray
        val grayPixels = IntArray(64) { 0xFF555555.toInt() }
        val extractedGray = extractSmartCoverPaletteFromPixels(grayPixels, 8, 8)
        assertNotNull(extractedGray)
        assertRgbNeutral(extractedGray!!.primaryRgb, "extractedGray")

        // Muted blue artwork retains cool hue (blue > red)
        val mutedBlue = fallbackCoverPaletteFromRgb(0xFF273C59.toInt())
        val br = (mutedBlue.primaryRgb ushr 16) and 0xFF
        val bb = mutedBlue.primaryRgb and 0xFF
        assertTrue("Muted blue should retain cool hue (b=$bb > r=$br)", bb > br)
    }

    @Test
    fun source_guards_for_v0910_beta_optics_droplet_stage_and_upstream_ports() {
        val appRoot = findAppRoot()
        val gradle = File(appRoot, "build.gradle.kts").readText()
        val vc = Regex("""versionCode\s*=\s*(\d+)""").find(gradle)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("Expected versionCode >= 19 on Beta channel, got $vc", vc >= 19)
        assertTrue("Expected Beta versionName", gradle.contains("-beta."))

        val src = File(appRoot, "src/main/java/com/mystify/android")

        val backdrop = File(src, "ui/components/LiquidBackdrop.kt").readText()
        assertTrue(backdrop.contains("staticBackdropOffset: Boolean = false"))

        val overlays = File(src, "ui/components/LiquidGlassOverlays.kt").readText()
        assertTrue(overlays.contains("staticBackdropOffset = true"))
        assertTrue(overlays.contains("overlayFrosted = true"))
        assertFalse(overlays.contains("GlassMaterialPreset.THICK"))

        val nav = File(src, "ui/components/NavigationChrome.kt").readText()
        assertTrue(nav.contains("fun resolveFlingTargetSlot"))
        assertTrue(nav.contains("val baseDropletW = slotWidth"))
        assertTrue(nav.contains("delay(36L)"))

        val stage = File(src, "ui/screens/StageScreen.kt").readText()
        assertTrue(stage.contains("localToWindow"))
        assertTrue(stage.contains("fun computeStageTransitionAlpha"))
        assertTrue(stage.contains("isNeutralArtworkChroma"))

        val mini = File(src, "ui/components/MiniPlayerBar.kt").readText()
        assertTrue(mini.contains("localToWindow"))

        val main = File(src, "MainActivity.kt").readText()
        assertTrue(main.contains("dragProgressLive"))
        assertTrue(main.contains("stageCornerShapes"))
        assertTrue(main.contains("computeStageTransitionAlpha"))
        assertTrue(main.contains("privateSessionEnabled"))
        assertTrue(main.contains("MystifyNative.setPrivateSession"))
        assertTrue(main.contains("onBatchAddToPlaylist"))

        val details = File(src, "ui/screens/DetailScreens.kt").readText()
        assertTrue(details.contains("onBatchAddToPlaylist"))
        assertTrue(details.contains("R.string.p10_batch_saved_count"))

        val account = File(src, "ui/screens/AccountHubScreen.kt").readText()
        assertTrue(account.contains("privateSessionEnabled"))
        assertTrue(account.contains("R.string.private_session_active_badge"))

        val phase8 = File(src, "ui/screens/Phase8Screens.kt").readText()
        assertTrue(phase8.contains("privateSessionEnabled"))
        assertTrue(phase8.contains("R.string.private_session_title"))
    }
}
