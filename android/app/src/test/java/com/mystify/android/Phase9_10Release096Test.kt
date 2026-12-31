package com.mystify.android

import com.mystify.android.core.LocalExportManager
import com.mystify.android.core.UpdateExperiencePolicy
import com.mystify.android.core.computeDownloadCompletedPercent
import com.mystify.android.core.evaluateNetworkCapabilities
import com.mystify.android.ui.components.GlassQuality
import com.mystify.android.ui.components.shouldUseHardwareGlassShader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase9_10Release096Test {

    @Test
    fun download_completed_percent_counts_up_from_0_to_100_under_stress() {
        assertEquals(0, computeDownloadCompletedPercent(done = 0, total = 10, fraction = 0f))
        assertEquals(30, computeDownloadCompletedPercent(done = 3, total = 10, fraction = 0.9f))
        assertEquals(100, computeDownloadCompletedPercent(done = 10, total = 10, fraction = 0.1f))
        assertEquals(100, computeDownloadCompletedPercent(done = 15, total = 10, fraction = 1f))
        assertEquals(64, computeDownloadCompletedPercent(done = 0, total = 0, fraction = 0.64f))
        assertEquals(0, computeDownloadCompletedPercent(done = 0, total = 0, fraction = Float.NaN))

        var last = -1
        val total = 10_000
        for (done in 0..total) {
            val pct = computeDownloadCompletedPercent(done = done, total = total, fraction = 0f)
            assertTrue("Expected monotonic 0->100 progress, got $pct < $last", pct >= last)
            assertTrue(pct in 0..100)
            last = pct
        }
        assertEquals(100, last)
    }

    @Test
    fun glass_quality_tiers_support_medium_alias_and_skip_shader_on_low() {
        assertEquals(GlassQuality.HIGH, GlassQuality.fromId("high"))
        assertEquals(GlassQuality.REDUCED, GlassQuality.fromId("medium"))
        assertEquals(GlassQuality.REDUCED, GlassQuality.fromId("reduced"))
        assertEquals(GlassQuality.LOW, GlassQuality.fromId("low"))
        assertEquals(GlassQuality.HIGH, GlassQuality.fromId(null))

        assertTrue(shouldUseHardwareGlassShader(sdkInt = 33, quality = GlassQuality.HIGH))
        assertTrue(shouldUseHardwareGlassShader(sdkInt = 34, quality = GlassQuality.REDUCED))
        assertFalse(shouldUseHardwareGlassShader(sdkInt = 34, quality = GlassQuality.LOW))
        assertFalse(shouldUseHardwareGlassShader(sdkInt = 31, quality = GlassQuality.HIGH))
    }

    @Test
    fun local_export_folder_label_and_filename_sanitizer_are_safe() {
        assertEquals(
            LocalExportManager.DEFAULT_FOLDER_LABEL,
            LocalExportManager.friendlyFolderLabel(null),
        )
        assertEquals(
            "Music/MySongs",
            LocalExportManager.friendlyFolderLabel("content://com.android.externalstorage.documents/tree/primary%3AMusic%2FMySongs"),
        )
        assertEquals(
            "Downloads/Arabic",
            LocalExportManager.friendlyFolderLabel("content://com.android.externalstorage.documents/tree/primary%3ADownloads%2FArabic"),
        )

        val safe = LocalExportManager.sanitizeAudioExportName("../../../evil/artist: song*?.")
        assertFalse(safe.contains(".."))
        assertFalse(safe.contains('/'))
        assertFalse(safe.contains('\\'))
        assertFalse(safe.contains('*'))
        assertFalse(safe.contains('?'))
        assertTrue(safe.isNotEmpty())

        val arabic = LocalExportManager.sanitizeAudioExportName("عمرو دياب - تملي معاك")
        assertEquals("عمرو دياب - تملي معاك", arabic)
        assertEquals("audio/flac", LocalExportManager.mimeTypeForFileName("song.flac"))
        assertEquals("audio/ogg", LocalExportManager.mimeTypeForFileName("song.ogg"))
    }

    @Test
    fun network_monitor_requires_validated_internet_on_modern_android() {
        assertTrue(evaluateNetworkCapabilities(hasInternet = true, isValidated = true, sdkInt = 34))
        assertFalse(evaluateNetworkCapabilities(hasInternet = true, isValidated = false, sdkInt = 34))
        assertFalse(evaluateNetworkCapabilities(hasInternet = false, isValidated = true, sdkInt = 34))
        assertFalse(evaluateNetworkCapabilities(hasInternet = false, isValidated = false, sdkInt = 34))
        assertTrue(evaluateNetworkCapabilities(hasInternet = true, isValidated = false, sdkInt = 22))
    }

    @Test
    fun update_experience_policy_auto_prompts_and_shows_whats_new_once() {
        assertTrue(UpdateExperiencePolicy.shouldAutoPromptUpdate("v0.9.6-beta.1", null))
        assertTrue(UpdateExperiencePolicy.shouldAutoPromptUpdate("v0.9.7-beta.1", "v0.9.6-beta.1"))
        assertFalse(UpdateExperiencePolicy.shouldAutoPromptUpdate("v0.9.6-beta.1", "v0.9.6-beta.1"))
        assertFalse(UpdateExperiencePolicy.shouldAutoPromptUpdate("", null))

        assertTrue(UpdateExperiencePolicy.shouldShowWhatsNew(currentVersionCode = 15, lastSeenVersionCode = 14))
        assertTrue(UpdateExperiencePolicy.shouldShowWhatsNew(currentVersionCode = 15, lastSeenVersionCode = 0))
        assertFalse(UpdateExperiencePolicy.shouldShowWhatsNew(currentVersionCode = 15, lastSeenVersionCode = 15))
        assertFalse(UpdateExperiencePolicy.shouldShowWhatsNew(currentVersionCode = 14, lastSeenVersionCode = 15))
    }

    @Test
    fun source_guards_for_overlays_mini_player_video_toggle_and_beta_release() {
        val appRoot = sequenceOf(
            File("."),
            File("app"),
            File("android/app"),
        ).firstOrNull { File(it, "build.gradle.kts").isFile }
            ?: error("Could not locate android app root")

        val gradle = File(appRoot, "build.gradle.kts").readText()
        val vc = Regex("""versionCode\s*=\s*(\d+)""").find(gradle)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("Expected versionCode >= 15 on Beta channel, got $vc", vc >= 15)
        assertTrue(
            "Expected Beta versionName (0.9.x-beta.x)",
            Regex("""versionName\s*=\s*"0\.9\.\d+-beta\.\d+"""").containsMatchIn(gradle),
        )

        val src = File(appRoot, "src/main/java/com/mystify/android")

        val overlays = File(src, "ui/components/LiquidGlassOverlays.kt").readText()
        assertTrue(overlays.contains("LocalInsideContentBackdrop provides false"))
        assertTrue(overlays.contains("triggerAnimatedDismiss()"))

        val mini = File(src, "ui/components/MiniPlayerBar.kt").readText()
        assertTrue(mini.contains("Icons.Rounded.SkipPrevious"))

        val stage = File(src, "ui/screens/StageScreen.kt").readText()
        assertTrue(stage.contains("onToggleCanvas"))
        assertTrue(stage.contains("Icons.Rounded.Videocam"))

        val worker = File(src, "playback/OfflineDownloadWorker.kt").readText()
        assertTrue(worker.contains("PAUSED"))
        assertTrue(worker.contains("fun pause("))
        assertTrue(worker.contains("fun resume("))
    }
}
