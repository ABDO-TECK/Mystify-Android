package com.mystify.android

import androidx.compose.ui.text.TextStyle
import com.mystify.android.core.LyricLineItem
import com.mystify.android.ui.components.LYRIC_VISUAL_LEAD_MS
import com.mystify.android.ui.components.computeEstimatedWords
import com.mystify.android.ui.components.steadyLyricClock
import com.mystify.android.ui.theme.ArabicTitleFontFamily
import com.mystify.android.ui.theme.ArabicUiFontFamily
import com.mystify.android.ui.theme.hasArabicScript
import com.mystify.android.ui.theme.withArabicScriptFallback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase9_14Release098Test {

    private fun findAppRoot(): File = sequenceOf(
        File("."),
        File("app"),
        File("android/app"),
    ).firstOrNull { File(it, "build.gradle.kts").isFile }
        ?: error("Could not locate android app root")

    @Test
    fun arabic_script_fallback_applies_iphone_style_font_even_in_english_ui() {
        assertTrue(hasArabicScript("ما تنسانيش"))
        assertTrue(hasArabicScript("Baha'a Sultan • بهاء سلطان"))
        assertFalse(hasArabicScript("Starlight"))
        assertFalse(hasArabicScript("Supermassive Black Hole"))

        val base = TextStyle()
        val arTitle = base.withArabicScriptFallback("تملي معاك", isTitle = true)
        val arSub = base.withArabicScriptFallback("عمرو دياب", isTitle = false)
        val enTitle = base.withArabicScriptFallback("Starlight", isTitle = true)

        assertEquals(ArabicTitleFontFamily, arTitle.fontFamily)
        assertEquals(ArabicUiFontFamily, arSub.fontFamily)
        assertEquals(base.fontFamily, enTitle.fontFamily)

        for (i in 0..10_000) {
            val mixed = if ((i and 1) == 0) "Track $i - أغنية" else "Track $i"
            val style = base.withArabicScriptFallback(mixed, isTitle = (i and 2) == 0)
            if ((i and 1) == 0) {
                assertTrue(style.fontFamily == ArabicTitleFontFamily || style.fontFamily == ArabicUiFontFamily)
            } else {
                assertEquals(base.fontFamily, style.fontFamily)
            }
        }
    }

    @Test
    fun lyrics_clock_precision_and_lead_stress_test() {
        assertTrue("Visual lead should compensate audio buffer lag", LYRIC_VISUAL_LEAD_MS in 80L..250L)

        // Small drift converges forward monotonically without stepping backwards
        val drifted = steadyLyricClock(shownMs = 1000.0, elapsedMs = 16.0, reportedMs = 1060.0)
        assertTrue(drifted > 1016.0 && drifted < 1060.0)

        // Seek (> 180ms) snaps immediately
        assertEquals(8500.0, steadyLyricClock(shownMs = 1000.0, elapsedMs = 16.0, reportedMs = 8500.0), 0.001)
        assertEquals(0.0, steadyLyricClock(shownMs = Float.NaN.toDouble(), elapsedMs = 16.0, reportedMs = 1000.0), 0.001)

        var shown = 0.0
        for (step in 1..10_000) {
            val reported = step * 16.0 + if (step % 15 == 0) 24.0 else 0.0
            val next = steadyLyricClock(shown, 16.0, reported)
            assertTrue(next.isFinite() && next >= shown)
            shown = next
        }

        // Line-synced songs pace word sweeps tightly (<= 3800ms) instead of trailing into silence
        val line = LyricLineItem(startMs = 0L, words = "Hello world singing along now")
        val words = computeEstimatedWords(line, lineDurationMs = 9000L)
        assertTrue(words.isNotEmpty())
        assertTrue("Last word end should stay within 3800ms window", words.last().untilMs <= 3900L)
    }

    @Test
    fun source_guards_for_v098_beta_arabic_font_lyrics_sync_and_rtl_fixes() {
        val appRoot = findAppRoot()
        val gradle = File(appRoot, "build.gradle.kts").readText()
        val vc = Regex("""versionCode\s*=\s*(\d+)""").find(gradle)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("Expected versionCode >= 17 on Beta channel, got $vc", vc >= 17)
        assertTrue(
            "Expected Beta versionName (0.9.x-beta.x)",
            Regex("""versionName\s*=\s*"0\.9\.\d+-beta\.\d+"""").containsMatchIn(gradle),
        )

        val src = File(appRoot, "src/main/java/com/mystify/android")

        val nav = File(src, "ui/components/NavigationChrome.kt").readText()
        assertTrue("Droplet must anchor physically to TopLeft in RTL", nav.contains("AbsoluteAlignment.TopLeft"))
        assertTrue(nav.contains(".absoluteOffset"))

        for (file in listOf(
            "ui/screens/StageScreen.kt",
            "ui/components/MiniPlayerBar.kt",
            "ui/components/AdaptiveLayout.kt",
            "ui/screens/Phase8Screens.kt",
        )) {
            val text = File(src, file).readText()
            assertTrue("Transport row must force LTR in $file", text.contains("LocalLayoutDirection provides LayoutDirection.Ltr"))
        }

        val main = File(src, "MainActivity.kt").readText()
        assertTrue("Stage polling must run at 80ms for tight lyrics sync", main.contains("80L"))

        val lyrics = File(src, "ui/components/LyricsPanel.kt").readText()
        assertTrue(lyrics.contains("SideEffect"))
        assertTrue(lyrics.contains("LYRIC_VISUAL_LEAD_MS"))
        assertTrue(lyrics.contains("withArabicScriptFallback"))

        for (file in listOf(
            "ui/screens/StageScreen.kt",
            "ui/components/MiniPlayerBar.kt",
            "ui/components/ActionSheets.kt",
            "ui/screens/HomeScreen.kt",
            "ui/screens/SearchScreen.kt",
        )) {
            val text = File(src, file).readText()
            assertTrue("Arabic script font fallback missing in $file", text.contains("withArabicScriptFallback"))
        }
    }
}
