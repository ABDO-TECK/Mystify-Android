package com.mystify.android

import androidx.compose.ui.geometry.Offset
import com.mystify.android.core.CoverShapeStyle
import com.mystify.android.core.LyricsProviderOption
import com.mystify.android.core.clampLyricGlowIntensity
import com.mystify.android.core.clampLyricInactiveOpacity
import com.mystify.android.ui.components.computeBackdropDrawTranslation
import com.mystify.android.ui.screens.computeStageContainerExpandMorph
import com.mystify.android.ui.theme.parseCssTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class Phase9_23Upstream0107AndMotionTest {
    private fun findRepoRoot(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir.parentFile != null) {
            if (File(dir, "android/app/src/main/AndroidManifest.xml").exists()) {
                return dir
            }
            dir = dir.parentFile
        }
        error("Could not locate repository root from ${System.getProperty("user.dir")}")
    }

    @Test
    fun stageContainerExpandMorphIsContinuousFromMiniPlayerToFullscreen10kStress() {
        val rw = 1080f
        val rh = 2400f
        val ml = 36f
        val mt = 1980f
        val mw = 1008f
        val mh = 180f

        val collapsed = computeStageContainerExpandMorph(0f, rw, rh, ml, mt, mw, mh)
        assertEquals(ml, collapsed.leftPx, 0.01f)
        assertEquals(mt, collapsed.topPx, 0.01f)
        assertEquals(mw, collapsed.widthPx, 0.01f)
        assertEquals(mh, collapsed.heightPx, 0.01f)
        assertEquals(0f, collapsed.surfaceAlpha, 0.001f)
        assertEquals(1f, collapsed.miniPlayerAlpha, 0.001f)

        val expanded = computeStageContainerExpandMorph(1f, rw, rh, ml, mt, mw, mh)
        assertEquals(0f, expanded.leftPx, 0.01f)
        assertEquals(0f, expanded.topPx, 0.01f)
        assertEquals(rw, expanded.widthPx, 0.01f)
        assertEquals(rh, expanded.heightPx, 0.01f)
        assertEquals(0f, expanded.cornerRadiusDp, 0.001f)
        assertEquals(1f, expanded.stageContentAlpha, 0.001f)
        assertEquals(0f, expanded.miniPlayerAlpha, 0.001f)

        // Monotonic expansion across 10,000 samples (no pop-in or shrinking jump)
        var prevW = collapsed.widthPx
        var prevH = collapsed.heightPx
        for (i in 1..10_000) {
            val p = i.toFloat() / 10_000f
            val m = computeStageContainerExpandMorph(p, rw, rh, ml, mt, mw, mh)
            assertTrue("Non-finite morph at p=$p", m.leftPx.isFinite() && m.topPx.isFinite() && m.widthPx.isFinite() && m.heightPx.isFinite())
            val expectedSurfaceAlpha = if (p <= 0.001f) 0f else 1f
            assertEquals("Container surface must be solid immediately once dragging starts (no pop-in) at p=$p", expectedSurfaceAlpha, m.surfaceAlpha, 0.001f)
            assertTrue("Width must grow monotonically at p=$p", m.widthPx + 0.01f >= prevW)
            assertTrue("Height must grow monotonically at p=$p", m.heightPx + 0.01f >= prevH)
            prevW = m.widthPx
            prevH = m.heightPx
        }

        // Degenerate inputs stay finite
        val nan = computeStageContainerExpandMorph(Float.NaN, Float.NaN, Float.POSITIVE_INFINITY, -10f, -10f, 0f, 0f)
        assertTrue(nan.leftPx.isFinite() && nan.topPx.isFinite() && nan.widthPx > 0f && nan.heightPx > 0f)
    }

    @Test
    fun backdropDrawTranslationTracksLiveDropletOrigin10kStress() {
        val root = Offset(20f, 1800f)
        val win = Offset(100f, 1820f)

        // Fallback mode uses rootOffset - liveWindowPos
        val fb = computeBackdropDrawTranslation(root, win, extraOffsetY = 12f, localOriginOffset = null)
        assertEquals(-80f, fb.x, 0.001f)
        assertEquals(-32f, fb.y, 0.001f)

        // Local origin mode tracks GPU-translated droplet position exactly
        for (i in 0 until 10_000) {
            val lx = (i % 700).toFloat()
            val ly = (i % 120).toFloat()
            val d = computeBackdropDrawTranslation(root, win, extraOffsetY = 99f, localOriginOffset = Offset(lx, ly))
            assertEquals(-lx, d.x, 0.001f)
            assertEquals(-ly, d.y, 0.001f)
        }
    }

    @Test
    fun upstream0107ModelsAndCssTokensWork() {
        assertEquals(CoverShapeStyle.VINYL, CoverShapeStyle.fromId("vinyl"))
        assertEquals(LyricsProviderOption.AUTO, LyricsProviderOption.fromId(null))
        assertEquals(LyricsProviderOption.AUTO, LyricsProviderOption.fromId("unknown"))
        assertEquals(LyricsProviderOption.SPOTIFY, LyricsProviderOption.fromId("spotify"))
        assertEquals(LyricsProviderOption.LRCLIB, LyricsProviderOption.fromId("lrclib"))
        assertEquals(LyricsProviderOption.LRC_RED, LyricsProviderOption.fromId("lrc_red"))
        assertEquals(LyricsProviderOption.LYRICS_PLUS, LyricsProviderOption.fromId("lyricsplus"))

        assertEquals(0.25f, clampLyricInactiveOpacity(0.05f), 0.001f)
        assertEquals(0.85f, clampLyricInactiveOpacity(1.2f), 0.001f)
        assertEquals(0.55f, clampLyricInactiveOpacity(Float.NaN), 0.001f)
        assertEquals(0f, clampLyricGlowIntensity(-1f), 0.001f)
        assertEquals(1f, clampLyricGlowIntensity(5f), 0.001f)
        assertEquals(0.75f, clampLyricGlowIntensity(Float.NaN), 0.001f)

        val css = parseCssTheme(":root { --lyric-inactive-opacity: 0.40; --lyric-glow-opacity: 0.90; }")
        assertNotNull(css.lyricInactiveOpacity)
        assertNotNull(css.lyricGlowOpacity)
        assertEquals(0.40f, css.lyricInactiveOpacity!!, 0.001f)
        assertEquals(0.90f, css.lyricGlowOpacity!!, 0.001f)
    }

    @Test
    fun allTwelveLocalesHaveMatchingKeysAndNoBom() {
        val root = findRepoRoot()
        val locales = listOf("values", "values-ar", "values-de", "values-es", "values-fr", "values-it", "values-ja", "values-ko", "values-pt", "values-ru", "values-tr", "values-zh")
        val factory = DocumentBuilderFactory.newInstance()
        val refKeys = mutableSetOf<String>()

        for (loc in locales) {
            val file = File(root, "android/app/src/main/res/$loc/strings.xml")
            val bytes = file.readBytes()
            val hasBom = bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
            assertTrue("BOM found in $loc/strings.xml", !hasBom)
            val doc = factory.newDocumentBuilder().parse(file)
            val nodes = doc.getElementsByTagName("string")
            val keys = mutableSetOf<String>()
            for (i in 0 until nodes.length) {
                val name = nodes.item(i).attributes?.getNamedItem("name")?.nodeValue
                if (!name.isNullOrBlank()) keys.add(name)
            }
            if (loc == "values") {
                refKeys.addAll(keys)
            } else {
                assertEquals("Key mismatch in $loc", refKeys, keys)
            }
        }
        assertTrue(refKeys.contains("p107_cover_vinyl"))
        assertTrue(refKeys.contains("p107_keep_queue_title"))
        assertTrue(refKeys.contains("p107_lyrics_provider_title"))
        assertTrue(refKeys.contains("p107_lyric_inactive_opacity"))
        assertTrue(refKeys.contains("p107_lyric_glow_intensity"))
    }

    @Test
    fun sourceGuardsVerifyMotionAndUpstream0107Ports() {
        val root = findRepoRoot()
        val nav = File(root, "android/app/src/main/java/com/mystify/android/ui/components/NavigationChrome.kt").readText()
        assertTrue(nav.contains("localOriginOffset = {"))
        assertTrue(nav.contains("translationX = centerLeftPx"))
        assertTrue(nav.contains("enabled = useRealBackdrop && (held || swell > 0.01f)"))

        val main = File(root, "android/app/src/main/java/com/mystify/android/MainActivity.kt").readText()
        assertTrue(main.contains("computeStageContainerExpandMorph("))
        assertTrue(main.contains("Outline.Rounded("))
        assertTrue(main.contains("keep_queue"))
        assertTrue(main.contains("setLyricsProvider"))

        val stage = File(root, "android/app/src/main/java/com/mystify/android/ui/screens/StageScreen.kt").readText()
        assertTrue(stage.contains("CoverShapeStyle.VINYL"))
        assertTrue(stage.contains("0.2f"))

        val queueRs = File(root, "rust/crates/mystify-player/src/queue.rs").readText()
        assertTrue(queueRs.contains("self.shuffle"))

        val lyricsRs = File(root, "rust/crates/mystify-core/src/lyrics.rs").readText()
        assertTrue(lyricsRs.contains("enum LyricsProviderPref"))

        val indicRs = File(root, "rust/crates/mystify-core/src/readings/indic.rs")
        assertTrue("indic.rs must exist", indicRs.exists())
    }
}
