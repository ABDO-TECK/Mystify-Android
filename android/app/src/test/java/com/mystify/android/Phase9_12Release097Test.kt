package com.mystify.android

import androidx.compose.ui.graphics.Color
import com.mystify.android.core.BUILT_IN_PLUGINS
import com.mystify.android.core.PluginStore
import com.mystify.android.core.TrackItem
import com.mystify.android.ui.components.GlassQuality
import com.mystify.android.ui.components.computeUpstreamWordVisual
import com.mystify.android.ui.components.hasArabicOrCursiveScript
import com.mystify.android.ui.components.isTrackPlayable
import com.mystify.android.ui.screens.deriveStageCoverPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase9_12Release097Test {

    private fun findAppRoot(): File = sequenceOf(
        File("."),
        File("app"),
        File("android/app"),
    ).firstOrNull { File(it, "build.gradle.kts").isFile }
        ?: error("Could not locate android app root")

    @Test
    fun built_in_plugins_default_to_amoled_and_specular_boost_with_translucent_panel() {
        val enabledIds = BUILT_IN_PLUGINS.filter { it.enabled }.map { it.id }.toSet()
        assertEquals(setOf("amoled-pure", "high-contrast-rim"), enabledIds)

        val amoled = BUILT_IN_PLUGINS.first { it.id == "amoled-pure" }
        assertTrue("AMOLED must keep true black bg", amoled.cssHook.contains("#000000"))
        assertTrue("AMOLED panel must be translucent rgba glass", amoled.cssHook.contains("rgba("))
        assertFalse("AMOLED panel must not be opaque #0A0A0A", amoled.cssHook.contains("#0A0A0A"))

        val tmpFile = File.createTempFile("mystify_plugins_test", ".json")
        try {
            tmpFile.writeText(
                """
                [
                  {"id":"amoled-pure","name":"Old AMOLED","version":"1.0.0","author":"Mystify","description":"Old","enabled":false,"built_in":true,"css_hook":"--bg-top: #000000; --panel: #0A0A0A;"},
                  {"id":"custom-user","name":"My Style","version":"1.0.0","author":"Me","description":"Custom","enabled":true,"built_in":false,"css_hook":"--accent: #FF00AA;"}
                ]
                """.trimIndent(),
            )
            val loaded = PluginStore(tmpFile).load()
            val refreshedAmoled = loaded.first { it.id == "amoled-pure" }
            assertFalse("User toggle must be preserved", refreshedAmoled.enabled)
            assertTrue("Built-in cssHook must refresh on upgrade", refreshedAmoled.cssHook.contains("rgba("))
            assertTrue("Custom plugin must be preserved", loaded.any { it.id == "custom-user" && it.enabled })
        } finally {
            tmpFile.delete()
        }
    }

    @Test
    fun stage_cover_palette_stress_test_10000_iterations() {
        val bgTop = Color(0xFF0A0C12)
        val bgBottom = Color(0xFF040508)
        val fallback = Color(0xFF7B61FF)

        val redPalette = deriveStageCoverPalette(0xFFE53935.toInt(), fallback, bgTop, bgBottom, isLight = false)
        val bluePalette = deriveStageCoverPalette(0xFF1E88E5.toInt(), fallback, bgTop, bgBottom, isLight = false)
        assertNotEquals(redPalette.top, bluePalette.top)
        assertNotEquals(redPalette.primaryOrb, bluePalette.primaryOrb)

        val nullDark = deriveStageCoverPalette(null, fallback, bgTop, bgBottom, isLight = false)
        val nullLight = deriveStageCoverPalette(null, fallback, Color(0xFFF5F6FA), Color(0xFFE8ECF5), isLight = true)
        assertTrue(nullDark.primaryOrb.alpha in 0f..1f)
        assertTrue(nullLight.primaryOrb.alpha in 0f..1f)

        for (i in 0 until 10_000) {
            val rgb = ((i * 2654435761L) and 0xFFFFFFL).toInt() or 0xFF000000.toInt()
            val p = deriveStageCoverPalette(rgb, fallback, bgTop, bgBottom, isLight = (i and 1) == 0)
            for (c in listOf(p.top, p.mid, p.bottom, p.primaryOrb, p.secondaryOrb)) {
                assertTrue(c.red.isFinite() && c.red in 0f..1f)
                assertTrue(c.green.isFinite() && c.green in 0f..1f)
                assertTrue(c.blue.isFinite() && c.blue in 0f..1f)
                assertTrue(c.alpha.isFinite() && c.alpha in 0f..1f)
            }
        }
    }

    @Test
    fun upstream_lyrics_word_visual_and_arabic_script_stress_test() {
        assertTrue(hasArabicOrCursiveScript("مرحبا بك"))
        assertTrue(hasArabicOrCursiveScript("أغنية"))
        assertFalse(hasArabicOrCursiveScript("Hello world"))
        assertFalse(hasArabicOrCursiveScript("Starlight"))

        val before = computeUpstreamWordVisual(posMs = 900, startMs = 1000, endMs = 1500, letterCount = 5)
        assertEquals(0f, before.fillFraction, 0.0001f)
        assertFalse(before.isActive)

        val held = computeUpstreamWordVisual(posMs = 1400, startMs = 1000, endMs = 2000, letterCount = 6)
        assertTrue("6 letters over 1000ms should be held", held.isHeldWord)
        assertTrue(held.isActive && held.growScale > 1.0f && held.glowAlpha > 0f)

        val shortWord = computeUpstreamWordVisual(posMs = 1200, startMs = 1000, endMs = 1400, letterCount = 4)
        assertFalse("400ms word should not be held", shortWord.isHeldWord)

        val settling = computeUpstreamWordVisual(posMs = 2250, startMs = 1000, endMs = 2000, letterCount = 6)
        val settled = computeUpstreamWordVisual(posMs = 3000, startMs = 1000, endMs = 2000, letterCount = 6)
        assertTrue(settling.glowAlpha > settled.glowAlpha)
        assertEquals(0f, settled.glowAlpha, 0.0001f)

        var lastFill = -1f
        for (i in 0..10_000) {
            val pos = 1000L + i / 5
            val v = computeUpstreamWordVisual(posMs = pos, startMs = 1000L, endMs = 3000L, letterCount = 8)
            assertTrue(v.fillFraction.isFinite() && v.fillFraction in 0f..1f)
            assertTrue(v.fillFraction >= lastFill)
            assertTrue(v.liftFraction.isFinite() && v.liftFraction >= 0f)
            assertTrue(v.growScale.isFinite() && v.growScale >= 1f)
            assertTrue(v.glowAlpha.isFinite() && v.glowAlpha in 0f..1f)
            lastFill = v.fillFraction
        }
        assertEquals(1f, lastFill, 0.0001f)
    }

    @Test
    fun unplayable_track_helper_and_v097_beta_source_guards() {
        val playable = TrackItem(uri = "spotify:track:a", title = "A", artists = "Artist", playable = true)
        val unplayable = TrackItem(uri = "spotify:track:b", title = "B", artists = "Artist", playable = false)
        assertTrue(isTrackPlayable(playable))
        assertFalse(isTrackPlayable(unplayable))

        val appRoot = findAppRoot()
        val gradle = File(appRoot, "build.gradle.kts").readText()
        val vc = Regex("""versionCode\s*=\s*(\d+)""").find(gradle)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("Expected versionCode >= 16 on Beta channel, got $vc", vc >= 16)
        assertTrue(
            "Expected Beta versionName (0.9.x-beta.x)",
            Regex("""versionName\s*=\s*"0\.9\.\d+-beta\.\d+"""").containsMatchIn(gradle),
        )

        val src = File(appRoot, "src/main/java/com/mystify/android")

        val main = File(src, "MainActivity.kt").readText()
        assertTrue(main.contains("defaults_v097_applied"))
        assertTrue(main.contains("\"midnight\""))
        assertTrue(main.contains("0.40f"))
        assertTrue(main.contains("GlassQuality.REDUCED.id"))
        assertTrue(main.contains("enabled = isWindowResumed && anyModalOpen && useHardwareGlass"))
        assertTrue(main.contains("if (!track.playable)"))
        assertFalse("Must not double-blur rootSceneBackdrop", main.contains("modalBlur ="))

        val backdrop = File(src, "ui/components/LiquidBackdrop.kt").readText()
        assertTrue(backdrop.contains("enabled: Boolean = true"))

        val overlays = File(src, "ui/components/LiquidGlassOverlays.kt").readText()
        assertTrue(overlays.contains("GlassMaterialPreset.REGULAR"))
        assertFalse(overlays.contains("GlassMaterialPreset.THICK"))

        val stage = File(src, "ui/screens/StageScreen.kt").readText()
        assertTrue(stage.contains("StageCoverBackdrop"))
        assertTrue(stage.contains("visible = !showVideoBackdrop"))
        assertTrue(stage.contains("synthesizeRemoteSpectrumBars"))

        val actions = File(src, "ui/components/ActionSheets.kt").readText()
        assertTrue(actions.contains("0.42f"))
        assertTrue(actions.contains("R.string.track_unavailable"))

        assertEquals(GlassQuality.REDUCED, GlassQuality.fromId("reduced"))
    }
}
