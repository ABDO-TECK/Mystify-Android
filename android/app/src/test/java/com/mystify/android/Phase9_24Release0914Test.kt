package com.mystify.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class Phase9_24Release0914Test {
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
    fun sourceGuardsVerifyV0914BetaReleaseAndZeroRegression() {
        val root = findRepoRoot()

        val gradle = File(root, "android/app/build.gradle.kts").readText()
        assertTrue("versionCode must be 23", gradle.contains("versionCode = 23"))
        assertTrue("versionName must be 0.9.14-beta.1", gradle.contains("""versionName = "0.9.14-beta.1""""))

        val wn = File(root, "android/app/src/main/java/com/mystify/android/ui/components/WhatsNewDialog.kt").readText()
        listOf(
            "R.string.wn_0914_stage_motion_title",
            "R.string.wn_0914_stage_motion_desc",
            "R.string.wn_0914_droplet_title",
            "R.string.wn_0914_droplet_desc",
            "R.string.wn_0914_vinyl_queue_title",
            "R.string.wn_0914_vinyl_queue_desc",
            "R.string.wn_0914_lyrics_title",
            "R.string.wn_0914_lyrics_desc",
            "R.string.wn_0914_stability_title",
            "R.string.wn_0914_stability_desc",
        ).forEach { key ->
            assertTrue("Missing $key in WhatsNewDialog.kt", wn.contains(key))
        }

        // Phase 9.22 zero-regression guards
        val manifest = File(root, "android/app/src/main/AndroidManifest.xml").readText()
        assertTrue("MainActivity must use singleTask", manifest.contains("""android:launchMode="singleTask""""))
        val main = File(root, "android/app/src/main/java/com/mystify/android/MainActivity.kt").readText()
        assertTrue("MainActivity must keep computeStageContainerExpandMorph", main.contains("computeStageContainerExpandMorph("))
        val stateStore = File(root, "android/app/src/main/java/com/mystify/android/core/PlaybackStateStore.kt").readText()
        assertTrue(
            "PlaybackRestorePolicy must be defined in PlaybackStateStore.kt",
            stateStore.contains("object PlaybackRestorePolicy"),
        )
        val playbackSvc = File(root, "android/app/src/main/java/com/mystify/android/playback/MystifyPlaybackService.kt").readText()
        assertTrue(
            "MainActivityLaunchPolicy must be defined in MystifyPlaybackService.kt",
            playbackSvc.contains("object MainActivityLaunchPolicy"),
        )

        // Phase 9.23 zero-regression guards
        val backdrop = File(root, "android/app/src/main/java/com/mystify/android/ui/components/LiquidBackdrop.kt").readText()
        assertTrue("LiquidBackdrop must define computeBackdropDrawTranslation", backdrop.contains("fun computeBackdropDrawTranslation("))
        val models = File(root, "android/app/src/main/java/com/mystify/android/core/AudioStudioModels.kt").readText()
        assertTrue("AudioStudioModels must include CoverShapeStyle.VINYL", models.contains("VINYL"))
        assertTrue("AudioStudioModels must define LyricsProviderOption", models.contains("enum class LyricsProviderOption"))
        assertTrue(
            "Offline Indic romanizer must exist",
            File(root, "rust/crates/mystify-core/src/readings/indic.rs").exists(),
        )
    }

    @Test
    fun allTwelveStringsXmlHave610KeysAndNoBom() {
        val root = findRepoRoot()
        val resDir = File(root, "android/app/src/main/res")
        val folders = listOf(
            "values", "values-ar", "values-de", "values-es", "values-fr", "values-it",
            "values-ja", "values-ko", "values-pt", "values-ru", "values-tr", "values-zh",
        )
        val expectedKeys = listOf(
            "wn_0914_stage_motion_title",
            "wn_0914_stage_motion_desc",
            "wn_0914_droplet_title",
            "wn_0914_droplet_desc",
            "wn_0914_vinyl_queue_title",
            "wn_0914_vinyl_queue_desc",
            "wn_0914_lyrics_title",
            "wn_0914_lyrics_desc",
            "wn_0914_stability_title",
            "wn_0914_stability_desc",
        )
        val dbf = DocumentBuilderFactory.newInstance()
        val baseKeys = mutableSetOf<String>()
        folders.forEach { folder ->
            val file = File(resDir, "$folder/strings.xml")
            val bytes = file.readBytes()
            val hasBom = bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
            assertFalse("BOM found in $folder/strings.xml", hasBom)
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
        assertEquals(610, baseKeys.size)
        expectedKeys.forEach { key ->
            assertTrue("Missing $key in strings.xml", key in baseKeys)
        }
    }
}
