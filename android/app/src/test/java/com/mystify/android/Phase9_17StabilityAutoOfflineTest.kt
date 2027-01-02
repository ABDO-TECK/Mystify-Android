package com.mystify.android

import com.mystify.android.core.LocaleHelper
import com.mystify.android.core.LocalizedErrorMapper
import com.mystify.android.core.UserErrorKind
import com.mystify.android.playback.NotificationLifecyclePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class Phase9_17StabilityAutoOfflineTest {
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
    fun localizedErrorMapperClassifiesOfflineAndNetworkErrors() {
        assertEquals(UserErrorKind.OFFLINE, LocalizedErrorMapper.classifyErrorMessage("Network error: dns error", isOnline = false))
        assertEquals(UserErrorKind.OFFLINE, LocalizedErrorMapper.classifyErrorMessage("HTTP 503", isOnline = false))
        assertEquals(UserErrorKind.OUTPUT_DEVICE, LocalizedErrorMapper.classifyErrorMessage("Audio output error: keeps disconnecting", isOnline = false))
        assertEquals(UserErrorKind.AUTH, LocalizedErrorMapper.classifyErrorMessage("Not signed in", isOnline = false))

        assertEquals(UserErrorKind.NETWORK, LocalizedErrorMapper.classifyErrorMessage("error sending request for url", isOnline = true))
        assertEquals(UserErrorKind.NETWORK, LocalizedErrorMapper.classifyErrorMessage("operation timed out", isOnline = true))
        assertEquals(UserErrorKind.RATE_LIMITED, LocalizedErrorMapper.classifyErrorMessage("HTTP 429 too many requests", isOnline = true))
        assertEquals(UserErrorKind.UNAVAILABLE, LocalizedErrorMapper.classifyErrorMessage("Context has no playable tracks", isOnline = true))
        assertEquals(UserErrorKind.PLAYBACK, LocalizedErrorMapper.classifyErrorMessage("Decode error: broken frame", isOnline = true))
        assertEquals(UserErrorKind.OUTPUT_DEVICE, LocalizedErrorMapper.classifyErrorMessage("AAudioStream_requestStart failed", isOnline = true))
        assertEquals(UserErrorKind.GENERIC, LocalizedErrorMapper.classifyErrorMessage("something unexpected", isOnline = true))
    }

    @Test
    fun localizedErrorMapper10kStressIsFast() {
        val samples = listOf(
            "Network error: dns",
            "HTTP 429",
            "HTTP 401",
            "Decode error: corrupt",
            "Audio output error: keeps disconnecting",
            "timed out",
            "unknown",
        )
        val startMs = System.currentTimeMillis()
        var hits = 0
        repeat(10_000) { i ->
            val kind = LocalizedErrorMapper.classifyErrorMessage(samples[i % samples.size], isOnline = (i % 2 == 0))
            if (kind != UserErrorKind.GENERIC) hits++
        }
        val elapsedMs = System.currentTimeMillis() - startMs
        assertTrue("Expected non-generic hits", hits > 5_000)
        assertTrue("10k error classification took too long: ${elapsedMs}ms", elapsedMs < 250L)
    }

    @Test
    fun localeHelperDetectsRtlAndPreservesSavedLanguage() {
        assertTrue(LocaleHelper.isRtlLanguageTag("ar"))
        assertTrue(LocaleHelper.isRtlLanguageTag("ar-EG"))
        assertTrue(LocaleHelper.isRtlLanguageTag("AR_SA"))
        assertTrue(LocaleHelper.isRtlLanguageTag("fa"))
        assertTrue(LocaleHelper.isRtlLanguageTag("ur"))
        assertTrue(LocaleHelper.isRtlLanguageTag("he"))
        assertFalse(LocaleHelper.isRtlLanguageTag("en"))
        assertFalse(LocaleHelper.isRtlLanguageTag("fr-FR"))
        assertFalse(LocaleHelper.isRtlLanguageTag("ja"))
        assertFalse(LocaleHelper.isRtlLanguageTag(""))
        assertEquals("ar", LocaleHelper.resolveEffectiveLocaleTag("ar", "en-US"))
        assertEquals("fr-FR", LocaleHelper.resolveEffectiveLocaleTag("", "fr-FR"))
    }

    @Test
    fun notificationLifecycleKeepsForegroundDuringTransientCallPause() {
        assertTrue(NotificationLifecyclePolicy.shouldKeepForegroundWhilePaused(isPlaying = true, isLoading = false, pausedByTransientFocus = false))
        assertTrue(NotificationLifecyclePolicy.shouldKeepForegroundWhilePaused(isPlaying = false, isLoading = true, pausedByTransientFocus = false))
        assertTrue(NotificationLifecyclePolicy.shouldKeepForegroundWhilePaused(isPlaying = false, isLoading = false, pausedByTransientFocus = true))
        assertFalse(NotificationLifecyclePolicy.shouldKeepForegroundWhilePaused(isPlaying = false, isLoading = false, pausedByTransientFocus = false))
    }

    @Test
    fun sourceGuardsVerifyAnrAutoAAudioAndTimeoutHardening() {
        val root = findRepoRoot()

        val manifest = File(root, "android/app/src/main/AndroidManifest.xml").readText()
        assertTrue("MainActivity must use singleTask launchMode", manifest.contains("""android:launchMode="singleTask""""))

        val service = File(root, "android/app/src/main/java/com/mystify/android/playback/MystifyPlaybackService.kt").readText()
        assertFalse(
            "MystifyPlaybackService must not call runBlocking",
            Regex("""\brunBlocking\s*[{(]""").containsMatchIn(service),
        )
        assertTrue("Service must override onConfigurationChanged", service.contains("override fun onConfigurationChanged"))
        assertTrue("Service must implement onPrepare", service.contains("override fun onPrepare()"))
        assertTrue("Service must implement onPlayFromMediaId", service.contains("override fun onPlayFromMediaId"))
        assertTrue("Service onLoadChildren must detach result", service.contains("result.detach()"))
        assertTrue("Service must track pausedByTransientFocus", service.contains("pausedByTransientFocus"))

        val coldStart = File(root, "android/app/src/main/java/com/mystify/android/playback/MystifyColdStartHelper.kt").readText()
        assertTrue("ColdStart must use LocaleHelper.currentLanguageTag", coldStart.contains("LocaleHelper.currentLanguageTag"))
        assertFalse("ColdStart must not use raw Locale.getDefault()", coldStart.contains("Locale.getDefault()"))

        val app = File(root, "android/app/src/main/java/com/mystify/android/MystifyApplication.kt").readText()
        assertTrue("Application must override onConfigurationChanged", app.contains("override fun onConfigurationChanged"))
        assertTrue("Application must configure OkHttpClient timeouts", app.contains("connectTimeout(6, TimeUnit.SECONDS)"))
        assertTrue("Application must self-heal cover DiskCache", app.contains("buildSafeCoverDiskCache"))

        val aaudio = File(root, "rust/crates/mystify-audio/src/android_aaudio.rs").readText()
        assertTrue("AAudio must configure AAUDIO_USAGE_MEDIA", aaudio.contains("AAUDIO_USAGE_MEDIA"))
        assertTrue("AAudio must configure AAUDIO_CONTENT_TYPE_MUSIC", aaudio.contains("AAUDIO_CONTENT_TYPE_MUSIC"))
        assertTrue("AAudio must configure buffer capacity", aaudio.contains("AAudioStreamBuilder_setBufferCapacityInFrames"))
        assertTrue("AAudio must guard closing flag in callback", aaudio.contains("AAUDIO_CALLBACK_RESULT_STOP"))
        assertTrue("AAudio API 28 setters must use dlsym for minSdk 26 safety", aaudio.contains("libc::dlsym"))

        val proxy = File(root, "rust/crates/mystify-core/src/proxy.rs").readText()
        assertTrue("proxy.rs must set default connect_timeout", proxy.contains(".connect_timeout(DEFAULT_CONNECT_TIMEOUT)"))
        assertTrue("proxy.rs must set default read_timeout", proxy.contains(".read_timeout(DEFAULT_READ_TIMEOUT)"))

        val gradle = File(root, "android/app/build.gradle.kts").readText()
        val vc = Regex("""versionCode\s*=\s*(\d+)""").find(gradle)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("Expected versionCode >= 19 on Beta channel, got $vc", vc >= 19)
        assertTrue("Expected Beta versionName", gradle.contains("-beta."))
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
            if (folder == "values") {
                baseKeys.addAll(keys)
            } else {
                assertEquals("Key parity mismatch in $folder/strings.xml", baseKeys, keys)
            }
        }
        assertTrue("Expected Phase 9.17 keys in values/strings.xml", "p917_offline_ready_count" in baseKeys)
        assertTrue("Expected error_offline_unavailable in values/strings.xml", "error_offline_unavailable" in baseKeys)
    }
}
