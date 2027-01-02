package com.mystify.android

import com.mystify.android.ui.components.resolveDropletReleaseSlot
import com.mystify.android.ui.screens.computeStageDropletMorph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs

class Phase9_18Release0911Test {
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
    fun stageDropletMorphStaysAboveBottomBarAndEndsCleanly() {
        val rw = 1080f
        val rh = 2400f
        val miniLeft = 36f
        val miniTop = 2010f
        val miniWidth = 1008f
        val miniHeight = 176f
        val miniBottom = miniTop + miniHeight

        // Collapsed state rests EXACTLY on MiniPlayerBar (never sinks beneath nav bar).
        val collapsed = computeStageDropletMorph(0f, rw, rh, miniLeft, miniTop, miniWidth, miniHeight)
        val stageCenterY = rh * 0.5f + collapsed.translationYPx
        val stageBottomY = stageCenterY + (rh * collapsed.scaleY) * 0.5f
        assertTrue("Stage bottom $stageBottomY must match MiniPlayer bottom $miniBottom", abs(stageBottomY - miniBottom) < 2f)
        assertEquals(1f, collapsed.miniPlayerAlpha, 0.001f)
        assertEquals(0f, collapsed.contentAlpha, 0.001f)

        // Mid-transition exhibits organic liquid droplet pinch, rim glow, and rounded shape without pancake squashing.
        val mid = computeStageDropletMorph(0.5f, rw, rh, miniLeft, miniTop, miniWidth, miniHeight)
        assertTrue("Mid glass rim should shine", mid.glassRimAlpha > 0.5f)
        assertTrue("Mid corner radius should be rounded droplet", mid.cornerRadiusDp > 15f)
        assertTrue("Mid scaleX bounded", mid.scaleX in 0.60f..1f)
        assertTrue("Mid scaleY bounded", mid.scaleY in 0.60f..1f)
        assertEquals(0f, mid.miniPlayerAlpha, 0.001f)

        // Fully expanded state sits pixel-aligned at full screen.
        val expanded = computeStageDropletMorph(1f, rw, rh, miniLeft, miniTop, miniWidth, miniHeight)
        assertEquals(0f, expanded.translationXPx, 0.001f)
        assertEquals(0f, expanded.translationYPx, 0.001f)
        assertEquals(1f, expanded.scaleX, 0.001f)
        assertEquals(1f, expanded.scaleY, 0.001f)
        assertEquals(0f, expanded.cornerRadiusDp, 0.001f)
        assertEquals(1f, expanded.contentAlpha, 0.001f)
        assertEquals(0f, expanded.miniPlayerAlpha, 0.001f)

        // NaN/Infinity safety
        val safeNan = computeStageDropletMorph(Float.NaN, Float.NaN, -10f, Float.POSITIVE_INFINITY, Float.NaN, 0f, -5f)
        assertTrue(safeNan.translationXPx.isFinite() && safeNan.translationYPx.isFinite())
        assertTrue(safeNan.scaleX.isFinite() && safeNan.scaleY.isFinite())
    }

    @Test
    fun stageDropletMorph10kStressIsFastAndFinite() {
        val startMs = System.currentTimeMillis()
        var acc = 0f
        repeat(10_000) { i ->
            val p = (i % 101) / 100f
            val m = computeStageDropletMorph(p, 1080f, 2400f, 36f, 2000f, 1008f, 180f)
            assertTrue(m.scaleX.isFinite() && m.scaleY.isFinite() && m.translationYPx.isFinite())
            acc += m.scaleY
        }
        val elapsedMs = System.currentTimeMillis() - startMs
        assertTrue("Expected positive accumulator", acc > 1000f)
        assertTrue("10k morph stress took too long: ${elapsedMs}ms", elapsedMs < 250L)
    }

    @Test
    fun dropletReleaseSlotLandsEffortlesslyOnMiddleTabAndSupportsRtl() {
        // Slow/normal drag from Home (0) to middle (Library = 1) stops on 1.
        assertEquals(1, resolveDropletReleaseSlot(startSlot = 0, currentSlotFraction = 0.85f, velocityXPxPerSec = 400f, slotCount = 3, isRtl = false))
        assertEquals(1, resolveDropletReleaseSlot(startSlot = 0, currentSlotFraction = 1.15f, velocityXPxPerSec = 1050f, slotCount = 3, isRtl = false))
        // Moderate flick from 0 caps to +1 (lands cleanly on middle tab 1 instead of overshooting to 2).
        assertEquals(1, resolveDropletReleaseSlot(startSlot = 0, currentSlotFraction = 0.90f, velocityXPxPerSec = 1500f, slotCount = 3, isRtl = false))
        // Moderate flick from Account (2) caps to -1 (lands cleanly on middle tab 1).
        assertEquals(1, resolveDropletReleaseSlot(startSlot = 2, currentSlotFraction = 1.10f, velocityXPxPerSec = -1500f, slotCount = 3, isRtl = false))
        // Crisp flick from middle tab (1) advances cleanly to 2 or 0.
        assertEquals(2, resolveDropletReleaseSlot(startSlot = 1, currentSlotFraction = 1.10f, velocityXPxPerSec = 1300f, slotCount = 3, isRtl = false))
        assertEquals(0, resolveDropletReleaseSlot(startSlot = 1, currentSlotFraction = 0.90f, velocityXPxPerSec = -1300f, slotCount = 3, isRtl = false))
        // Deliberate fast throw reaches end tab.
        assertEquals(2, resolveDropletReleaseSlot(startSlot = 0, currentSlotFraction = 1.25f, velocityXPxPerSec = 2800f, slotCount = 3, isRtl = false))
        // RTL mirroring (Arabic right-to-left flick advances from 0 -> 1, not overshoot).
        assertEquals(1, resolveDropletReleaseSlot(startSlot = 0, currentSlotFraction = 0.95f, velocityXPxPerSec = -1450f, slotCount = 3, isRtl = true))
        assertEquals(2, resolveDropletReleaseSlot(startSlot = 0, currentSlotFraction = 1.30f, velocityXPxPerSec = -2800f, slotCount = 3, isRtl = true))
        // NaN/Infinity safety
        assertEquals(1, resolveDropletReleaseSlot(startSlot = 1, currentSlotFraction = Float.NaN, velocityXPxPerSec = Float.NaN, slotCount = 3, isRtl = false))
    }

    @Test
    fun dropletReleaseSlot10kStressIsFastAndBounded() {
        val startMs = System.currentTimeMillis()
        repeat(10_000) { i ->
            val start = i % 3
            val frac = ((i * 37) % 300) / 100f
            val vel = ((i * 193) % 6000) - 3000f
            val slot = resolveDropletReleaseSlot(start, frac, vel, slotCount = 3, isRtl = (i and 1) == 0)
            assertTrue("Slot out of range: $slot", slot in 0..2)
        }
        val elapsedMs = System.currentTimeMillis() - startMs
        assertTrue("10k droplet release stress took too long: ${elapsedMs}ms", elapsedMs < 250L)
    }

    @Test
    fun sourceGuardsVerifyV0911BetaMorphPerfAndReleaseLock() {
        val root = findRepoRoot()

        val gradle = File(root, "android/app/build.gradle.kts").readText()
        val versionCodeMatch = Regex("""versionCode\s*=\s*(\d+)""").find(gradle)
        val versionCode = versionCodeMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("versionCode must be >= 20, got $versionCode", versionCode >= 20)
        assertTrue("Beta channel lock requires -beta. in versionName", gradle.contains("-beta."))

        val backdrop = File(root, "android/app/src/main/java/com/mystify/android/ui/components/LiquidBackdrop.kt").readText()
        assertTrue("RealLiquidGlassBackdropLayer must use OffsetRef", backdrop.contains("val localOffsetRef = remember { OffsetRef() }"))
        assertTrue("liquidBackdropSource should freeze after 2 settled frames", backdrop.contains("state.recordedFrames >= 2"))

        val nav = File(root, "android/app/src/main/java/com/mystify/android/ui/components/NavigationChrome.kt").readText()
        assertTrue("NavigationChrome must use resolveDropletReleaseSlot", nav.contains("resolveDropletReleaseSlot("))
        assertTrue("NavigationChrome must use Animatable slotAnim", nav.contains("val slotAnim = remember { Animatable("))

        val stage = File(root, "android/app/src/main/java/com/mystify/android/ui/screens/StageScreen.kt").readText()
        assertTrue("StageScreen must define computeStageDropletMorph", stage.contains("fun computeStageDropletMorph("))

        val main = File(root, "android/app/src/main/java/com/mystify/android/MainActivity.kt").readText()
        assertTrue(
            "MainActivity must wire computeStageDropletMorph or computeStageContainerExpandMorph",
            main.contains("computeStageDropletMorph(") || main.contains("computeStageContainerExpandMorph("),
        )
        assertTrue("MainActivity must track miniBoundsRef", main.contains("miniBoundsRef"))
        assertTrue("MainActivity must load history off main thread", main.contains("withContext(Dispatchers.IO) { historyStore.load() }"))

        val p8 = File(root, "android/app/src/main/java/com/mystify/android/ui/screens/Phase8Screens.kt").readText()
        assertTrue("SettingsHubScreen must load crash reports on Dispatchers.IO", p8.contains("CrashReporter.listReports(context)"))

        val wn = File(root, "android/app/src/main/java/com/mystify/android/ui/components/WhatsNewDialog.kt").readText()
        assertTrue("WhatsNewDialog must define defaultWhatsNewHighlights", wn.contains("fun defaultWhatsNewHighlights("))
        assertTrue("WhatsNewDialog must use localized wn_091* keys", wn.contains("R.string.wn_091"))
    }

    @Test
    fun allTwelveStringsXmlHaveIdenticalKeysAndNoBom() {
        val root = findRepoRoot()
        val resDir = File(root, "android/app/src/main/res")
        val folders = listOf(
            "values", "values-ar", "values-de", "values-es", "values-fr", "values-it",
            "values-ja", "values-ko", "values-pt", "values-ru", "values-tr", "values-zh",
        )
        val dbf = DocumentBuilderFactory.newInstance()
        val baseKeys = mutableSetOf<String>()
        folders.forEach { folder ->
            val file = File(resDir, "$folder/strings.xml")
            val bytes = file.readBytes()
            val hasBom = bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
            assertFalse("UTF-8 BOM detected in $folder/strings.xml", hasBom)
            val doc = dbf.newDocumentBuilder().parse(file)
            val nodes = doc.getElementsByTagName("string")
            val keys = mutableSetOf<String>()
            for (i in 0 until nodes.length) {
                val name = nodes.item(i).attributes.getNamedItem("name")?.nodeValue
                if (!name.isNullOrBlank()) keys.add(name)
            }
            if (folder == "values") baseKeys.addAll(keys)
            else assertEquals("Key parity mismatch in $folder/strings.xml", baseKeys, keys)
        }
        assertTrue("Expected wn_0911_morph_title in values/strings.xml", "wn_0911_morph_title" in baseKeys)
    }
}
