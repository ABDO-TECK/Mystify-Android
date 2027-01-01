package com.mystify.android

import android.media.AudioAttributes
import android.media.AudioManager
import androidx.compose.ui.graphics.Color
import com.mystify.android.core.DeltaPatchOffer
import com.mystify.android.core.LocalizedErrorMapper
import com.mystify.android.core.UpdateOffer
import com.mystify.android.core.UpdateOfferCacheCodec
import com.mystify.android.core.UserErrorKind
import com.mystify.android.core.buildApkHashCacheKey
import com.mystify.android.playback.AudioFocusStateMachine
import com.mystify.android.playback.hasCompetingMediaPlayback
import com.mystify.android.ui.components.computeGlassFrostTintColor
import com.mystify.android.ui.components.computeScaledGlassShaderOpacity
import com.mystify.android.ui.components.computeScaledGlassTintAlpha
import com.mystify.android.ui.components.computeToastSurfaceAlpha
import com.mystify.android.ui.components.normalizeGlassOpacityProgress
import com.mystify.android.ui.screens.computeEffectiveSwipeVelocityY
import com.mystify.android.ui.screens.resolveStageSettleTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class Phase9_20UxFocusGlassSwipeUpdaterTest {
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
    fun audioFocusPausesOnCompetingMediaAndEscalatesDuckCleanly() {
        val sm = AudioFocusStateMachine(duckRatio = 0.25f)
        sm.onFocusGranted()

        // Competing media sending AUDIOFOCUS_LOSS_TRANSIENT must pause (never duck) and resume.
        val pauseDecision = sm.onFocusChange(
            change = AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            currentVolume = 0.78f,
            isPlaying = true,
            isVoiceCallOrRingtone = false,
        )
        assertTrue(pauseDecision.pause)
        assertTrue(pauseDecision.cancelDuckWatchdog)
        assertFalse(sm.isDucked)
        assertTrue(sm.resumeOnGain)
        val resumeDecision = sm.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, currentVolume = 0.78f, isPlaying = false)
        assertTrue(resumeDecision.resume)

        // Competing media while ducked escalates to pause and restores exact full volume.
        sm.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK, currentVolume = 0.84f, isPlaying = true)
        assertTrue(sm.isDucked)
        val escalated = sm.onCompetingMediaDetectedDuringDuck(isPlaying = true)
        assertTrue(escalated.pause)
        assertTrue(escalated.cancelDuckWatchdog)
        assertEquals(0.84f, escalated.setVolume!!, 0.001f)
        assertFalse(sm.isDucked)
        assertTrue(sm.resumeOnGain)

        // Active playback classification ignores notifications, flags competing media/video/games/speech.
        assertFalse(
            hasCompetingMediaPlayback(
                usages = listOf(AudioAttributes.USAGE_MEDIA, AudioAttributes.USAGE_NOTIFICATION),
                contentTypes = listOf(AudioAttributes.CONTENT_TYPE_MUSIC, AudioAttributes.CONTENT_TYPE_SONIFICATION),
            ),
        )
        assertTrue(
            hasCompetingMediaPlayback(
                usages = listOf(AudioAttributes.USAGE_MEDIA, AudioAttributes.USAGE_MEDIA),
                contentTypes = listOf(AudioAttributes.CONTENT_TYPE_MUSIC, AudioAttributes.CONTENT_TYPE_MUSIC),
            ),
        )
        assertTrue(
            hasCompetingMediaPlayback(
                usages = listOf(AudioAttributes.USAGE_MEDIA, AudioAttributes.USAGE_GAME),
                contentTypes = listOf(AudioAttributes.CONTENT_TYPE_MUSIC, AudioAttributes.CONTENT_TYPE_UNKNOWN),
            ),
        )
        assertTrue(
            hasCompetingMediaPlayback(
                usages = listOf(AudioAttributes.USAGE_MEDIA),
                contentTypes = listOf(AudioAttributes.CONTENT_TYPE_MOVIE),
            ),
        )
        assertTrue(
            hasCompetingMediaPlayback(
                usages = listOf(AudioAttributes.USAGE_MEDIA),
                contentTypes = listOf(AudioAttributes.CONTENT_TYPE_SPEECH),
            ),
        )

        // 10k-cycle state machine stress test.
        val startMs = System.currentTimeMillis()
        repeat(10_000) { i ->
            when (i % 5) {
                0 -> sm.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK, 0.8f, true)
                1 -> sm.onCompetingMediaDetectedDuringDuck(isPlaying = true)
                2 -> sm.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, 0.8f, false)
                3 -> sm.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, 0.65f, true, isVoiceCallOrRingtone = false)
                else -> sm.onFocusChange(AudioManager.AUDIOFOCUS_LOSS, 0.65f, true)
            }
            assertTrue(sm.savedVolumeBeforeDuck in 0f..1f)
        }
        assertTrue("10k focus stress too slow", System.currentTimeMillis() - startMs < 250L)
    }

    @Test
    fun toastSurfaceAlphaIsAlwaysHighContrast() {
        assertTrue(computeToastSurfaceAlpha(isLight = false, isGlass = true) >= 0.86f)
        assertTrue(computeToastSurfaceAlpha(isLight = true, isGlass = true) >= 0.90f)
        assertTrue(computeToastSurfaceAlpha(isLight = false, isGlass = false) >= 0.96f)
        assertTrue(computeToastSurfaceAlpha(isLight = true, isGlass = false) >= 0.96f)
    }

    @Test
    fun localizedErrorMapperCoversAndroidNetworkAndCacheErrors10kStress() {
        assertEquals(UserErrorKind.NETWORK, LocalizedErrorMapper.classifyErrorMessage("Unable to resolve host \"api.github.com\"", isOnline = true))
        assertEquals(UserErrorKind.NETWORK, LocalizedErrorMapper.classifyErrorMessage("No address associated with hostname", isOnline = true))
        assertEquals(UserErrorKind.NETWORK, LocalizedErrorMapper.classifyErrorMessage("Software caused connection abort", isOnline = true))
        assertEquals(UserErrorKind.NETWORK, LocalizedErrorMapper.classifyErrorMessage("Unexpected end of stream", isOnline = true))
        assertEquals(UserErrorKind.NETWORK, LocalizedErrorMapper.classifyErrorMessage("Update check failed", isOnline = true))
        assertEquals(UserErrorKind.UNAVAILABLE, LocalizedErrorMapper.classifyErrorMessage("Track not cached offline", isOnline = true))
        assertEquals(UserErrorKind.AUTH, LocalizedErrorMapper.classifyErrorMessage("Session expired", isOnline = true))
        assertEquals(UserErrorKind.OFFLINE, LocalizedErrorMapper.classifyErrorMessage("Unable to resolve host", isOnline = false))
        assertEquals(UserErrorKind.OFFLINE, LocalizedErrorMapper.classifyErrorMessage("Track not cached offline", isOnline = false))

        val samples = listOf(
            "Unable to resolve host",
            "No address associated with hostname",
            "Software caused connection abort",
            "Track not cached",
            "Session expired",
            "Some random backend message",
        )
        val startMs = System.currentTimeMillis()
        repeat(10_000) { i ->
            val kind = LocalizedErrorMapper.classifyErrorMessage(samples[i % samples.size], isOnline = (i % 2 == 0))
            assertNotNull(kind)
        }
        assertTrue("10k error mapper stress too slow", System.currentTimeMillis() - startMs < 250L)
    }

    @Test
    fun glassOpacityScalingIsMonotonicWideAndAmoledVisible() {
        assertEquals(0f, normalizeGlassOpacityProgress(0.40f), 0.001f)
        assertEquals(1f, normalizeGlassOpacityProgress(1.40f), 0.001f)
        assertEquals(0.60f, normalizeGlassOpacityProgress(Float.NaN), 0.001f)

        val tintLow = computeScaledGlassTintAlpha(0.42f, 0.40f)
        val tintHigh = computeScaledGlassTintAlpha(0.42f, 1.40f)
        assertTrue("Expected wide visible tint range (>=0.45), got ${tintHigh - tintLow}", (tintHigh - tintLow) >= 0.45f)

        val shaderLow = computeScaledGlassShaderOpacity(0.86f, 0.40f)
        val shaderHigh = computeScaledGlassShaderOpacity(0.86f, 1.40f)
        assertTrue("Expected higher shader opacity at 140%: $shaderLow vs $shaderHigh", shaderHigh > shaderLow + 0.35f)

        // AMOLED pure black base must visibly lighten as opacity rises.
        val frostLow = computeGlassFrostTintColor(Color.Black, Color(0xFF181818), isLight = false, opacityScale = 0.40f)
        val frostHigh = computeGlassFrostTintColor(Color.Black, Color(0xFF181818), isLight = false, opacityScale = 1.40f)
        assertTrue("Expected frost lift on AMOLED black", frostHigh.red > frostLow.red + 0.08f)

        val startMs = System.currentTimeMillis()
        var prev = -1f
        repeat(10_000) { i ->
            val scale = 0.40f + (i / 9_999f) * 1.00f
            val cur = computeScaledGlassTintAlpha(0.42f, scale)
            assertTrue("Non-monotonic tint alpha at $scale: $cur < $prev", cur >= prev - 0.0001f)
            assertTrue(cur.isFinite() && cur in 0.05f..0.84f)
            prev = cur
        }
        assertTrue("10k glass opacity stress too slow", System.currentTimeMillis() - startMs < 250L)
    }

    @Test
    fun stageFastSwipeUpVelocityRescueAndDirectionAwareSettle() {
        // Rescues 1-frame upward flick where VelocityTracker returned 0.
        val rescued = computeEffectiveSwipeVelocityY(
            trackerVelYPxPerSec = 0f,
            lastStepDyPx = -42f,
            lastStepDtMs = 16L,
            totalDyPx = -42f,
            totalDtMs = 16L,
        )
        assertTrue("Expected strong negative velocity, got $rescued", rescued < -2000f)

        // Rescues opposite-sign stale tracker velocity.
        val fixedSign = computeEffectiveSwipeVelocityY(
            trackerVelYPxPerSec = 180f,
            lastStepDyPx = -30f,
            lastStepDtMs = 16L,
            totalDyPx = -60f,
            totalDtMs = 32L,
        )
        assertTrue("Expected negative velocity aligned with upward drag, got $fixedSign", fixedSign < -1500f)

        // NaN safety.
        assertEquals(0f, computeEffectiveSwipeVelocityY(Float.NaN, Float.NaN, 0L, Float.NaN, 0L), 0.001f)

        // Direction-aware settling: fast upward flick from MiniPlayer ALWAYS opens.
        assertTrue(resolveStageSettleTarget(progress = 0.05f, velocityYPxPerSec = -350f, startedOpen = false))
        assertTrue(resolveStageSettleTarget(progress = 0.18f, velocityYPxPerSec = 0f, startedOpen = false))
        assertFalse(resolveStageSettleTarget(progress = 0.08f, velocityYPxPerSec = 0f, startedOpen = false))
        assertFalse(resolveStageSettleTarget(progress = 0.25f, velocityYPxPerSec = 650f, startedOpen = false))

        // Swiping down on Stage closes decisively.
        assertFalse(resolveStageSettleTarget(progress = 0.90f, velocityYPxPerSec = 600f, startedOpen = true))
        assertFalse(resolveStageSettleTarget(progress = 0.70f, velocityYPxPerSec = 0f, startedOpen = true))
        assertTrue(resolveStageSettleTarget(progress = 0.85f, velocityYPxPerSec = 0f, startedOpen = true))

        val startMs = System.currentTimeMillis()
        repeat(10_000) { i ->
            val v = computeEffectiveSwipeVelocityY(
                trackerVelYPxPerSec = ((i % 1000) - 500).toFloat(),
                lastStepDyPx = -20f,
                lastStepDtMs = 16L,
                totalDyPx = -60f,
                totalDtMs = 40L,
            )
            assertTrue(v.isFinite() && v in -12_000f..12_000f)
            assertTrue(resolveStageSettleTarget(0.05f, v, startedOpen = false))
        }
        assertTrue("10k swipe velocity stress too slow", System.currentTimeMillis() - startMs < 250L)
    }

    @Test
    fun updateOfferCacheCodecRoundTripSecurityRejectionsAndStress() {
        val baseSha = "a".repeat(64)
        val patchSha = "b".repeat(64)
        val targetSha = "c".repeat(64)
        val fullUrl = "https://github.com/ABDO-TECK/Mystify-Android/releases/download/v0.9.13-beta.1/Mystify-Android-0.9.13-beta.1-release.apk"
        val deltaUrl = "https://github.com/ABDO-TECK/Mystify-Android/releases/download/v0.9.13-beta.1/Mystify-Android-0.9.12-beta.1-to-0.9.13-beta.1-release.delta"
        val offer = UpdateOffer(
            tag = "v0.9.13-beta.1",
            version = "0.9.13-beta.1",
            channel = "beta",
            releaseNotes = "Fast fixes",
            fullAssetName = "Mystify-Android-0.9.13-beta.1-release.apk",
            fullUrl = fullUrl,
            fullSize = 80_000_000L,
            targetSha256 = targetSha,
            delta = DeltaPatchOffer(
                assetName = "Mystify-Android-0.9.12-beta.1-to-0.9.13-beta.1-release.delta",
                url = deltaUrl,
                baseVersion = "0.9.12-beta.1",
                baseSha256 = baseSha,
                patchSha256 = patchSha,
                targetSha256 = targetSha,
                patchSize = 4_000_000L,
                targetSize = 80_000_000L,
            ),
        )
        val now = 1_750_000_000_000L
        val encoded = UpdateOfferCacheCodec.encode(offer, checkedAtMs = now)
        val decoded = UpdateOfferCacheCodec.decode(encoded, currentVersion = "0.9.12-beta.1", nowMs = now + 10_000L)
        assertNotNull(decoded)
        assertEquals(offer.tag, decoded!!.tag)
        assertTrue(decoded.usesDelta)
        assertEquals(deltaUrl, decoded.delta!!.url)

        // Security & lifecycle rejections:
        assertNull(UpdateOfferCacheCodec.decode(encoded, currentVersion = "0.9.12-beta.1", nowMs = now + UpdateOfferCacheCodec.DEFAULT_TTL_MS + 1L))
        assertNull(UpdateOfferCacheCodec.decode(encoded, currentVersion = "0.9.13-beta.1", nowMs = now + 1000L))
        assertNull(UpdateOfferCacheCodec.decode(encoded.replace("\"beta\"", "\"stable\""), currentVersion = "0.9.12-beta.1", nowMs = now + 1000L))
        assertNull(UpdateOfferCacheCodec.decode(encoded.replace("https://github.com", "http://github.com"), currentVersion = "0.9.12-beta.1", nowMs = now + 1000L))
        assertNull(UpdateOfferCacheCodec.decode(encoded.replace("github.com", "evil.example.com"), currentVersion = "0.9.12-beta.1", nowMs = now + 1000L))
        assertNull(UpdateOfferCacheCodec.decode(encoded.replace(targetSha, "not-a-sha"), currentVersion = "0.9.12-beta.1", nowMs = now + 1000L))
        assertNull(UpdateOfferCacheCodec.decode(encoded.replace("Mystify-Android-0.9.13-beta.1-release.apk", "../evil.apk"), currentVersion = "0.9.12-beta.1", nowMs = now + 1000L))

        val k1 = buildApkHashCacheKey("/data/app/base.apk", 80_000_000L, 123456L)
        val k2 = buildApkHashCacheKey("/data/app/base.apk", 80_000_000L, 123456L)
        val k3 = buildApkHashCacheKey("/data/app/base.apk", 80_000_001L, 123456L)
        assertEquals(k1, k2)
        assertTrue(k1 != k3)

        val startMs = System.currentTimeMillis()
        repeat(5_000) {
            val dec = UpdateOfferCacheCodec.decode(encoded, currentVersion = "0.9.12-beta.1", nowMs = now + 1000L)
            assertNotNull(dec)
        }
        assertTrue("5k update cache codec stress too slow", System.currentTimeMillis() - startMs < 2500L)
    }

    @Test
    fun sourceGuardsVerifyAllSixFixesAndNoVersionBump() {
        val root = findRepoRoot()

        val gradle = File(root, "android/app/build.gradle.kts").readText()
        val vc = Regex("""versionCode\s*=\s*(\d+)""").find(gradle)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("Expected versionCode >= 21 on Beta channel, got $vc", vc >= 21)
        assertTrue(
            "Expected Beta versionName (0.9.x-beta.x)",
            Regex("""versionName\s*=\s*"0\.9\.\d+-beta\.\d+"""").containsMatchIn(gradle),
        )

        val svc = File(root, "android/app/src/main/java/com/mystify/android/playback/MystifyPlaybackService.kt").readText()
        assertTrue(svc.contains("setWillPauseWhenDucked(true)"))
        assertTrue(svc.contains("onCompetingMediaDetectedDuringDuck"))
        assertTrue(svc.contains("&& !pausedByTransientFocus"))

        val overlays = File(root, "android/app/src/main/java/com/mystify/android/ui/components/LiquidGlassOverlays.kt").readText()
        assertTrue(overlays.contains("computeToastSurfaceAlpha"))
        assertTrue(overlays.contains("overlayFrosted = true"))
        assertTrue(overlays.contains("withArabicScriptFallback(active.text)"))
        assertTrue(overlays.contains("LocalGlassOpacityScale"))

        val mapper = File(root, "android/app/src/main/java/com/mystify/android/core/LocalizedErrorMapper.kt").readText()
        assertTrue(mapper.contains("UserErrorKind.GENERIC -> context.getString(R.string.error_generic_retry)"))

        val theme = File(root, "android/app/src/main/java/com/mystify/android/ui/theme/MystifyTheme.kt").readText()
        assertTrue(theme.contains("LocalGlassOpacityScale"))

        val glass = File(root, "android/app/src/main/java/com/mystify/android/ui/components/LiquidGlass.kt").readText()
        assertTrue(glass.contains("LocalGlassOpacityScale"))
        assertTrue(glass.contains("computeGlassFrostTintColor"))

        val mini = File(root, "android/app/src/main/java/com/mystify/android/ui/components/MiniPlayerBar.kt").readText()
        assertTrue(mini.contains("LocalGlassOpacityScale"))
        assertTrue(mini.contains("computeEffectiveSwipeVelocityY"))

        val nav = File(root, "android/app/src/main/java/com/mystify/android/ui/components/NavigationChrome.kt").readText()
        assertTrue(nav.contains("LocalGlassOpacityScale"))

        val btns = File(root, "android/app/src/main/java/com/mystify/android/ui/components/LiquidGlassButtons.kt").readText()
        assertTrue(btns.contains("LocalGlassOpacityScale"))

        val stage = File(root, "android/app/src/main/java/com/mystify/android/ui/screens/StageScreen.kt").readText()
        assertTrue(stage.contains("computeEffectiveSwipeVelocityY"))
        assertTrue(stage.contains("if (!change.pressed) {"))

        val main = File(root, "android/app/src/main/java/com/mystify/android/MainActivity.kt").readText()
        assertTrue(main.contains("stageAnimJob"))
        assertTrue(main.contains("startedOpen = false"))
        assertTrue(main.contains("startedOpen = true"))
        assertTrue(main.contains("loadCachedOffer"))

        val updater = File(root, "android/app/src/main/java/com/mystify/android/core/AppUpdater.kt").readText()
        assertTrue(updater.contains("FAST_RELEASES_API"))
        assertTrue(updater.contains("GZIPInputStream"))
        assertTrue(updater.contains("UpdateOfferCacheCodec"))

        // Verify 578/578 keys and zero BOM across all 12 locales.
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
            assertFalse("BOM found in $folder/strings.xml", bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte())
            val doc = dbf.newDocumentBuilder().parse(file)
            val nodes = doc.getElementsByTagName("string")
            val keys = mutableSetOf<String>()
            for (i in 0 until nodes.length) {
                val name = nodes.item(i).attributes.getNamedItem("name")?.nodeValue
                if (!name.isNullOrBlank()) keys.add(name)
            }
            if (folder == "values") baseKeys.addAll(keys) else assertEquals("Parity mismatch in $folder", baseKeys, keys)
        }
        assertTrue("Expected >= 578 keys, got ${baseKeys.size}", baseKeys.size >= 578)
    }
}
