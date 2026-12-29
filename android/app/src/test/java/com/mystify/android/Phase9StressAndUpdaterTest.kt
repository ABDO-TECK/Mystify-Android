package com.mystify.android

import com.mystify.android.core.UpdateManifestParser
import com.mystify.android.core.UpdatePolicy
import com.mystify.android.core.sanitizeCrashReport
import com.mystify.android.ui.components.GlassRenderTier
import com.mystify.android.ui.components.WindowWidthClass
import com.mystify.android.ui.components.classifyWindowWidth
import com.mystify.android.ui.components.resolveGlassRenderTier
import com.mystify.android.ui.components.sanitizeLiquidGlassUniforms
import com.mystify.android.ui.theme.parseCssTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class Phase9StressAndUpdaterTest {

    @Test
    fun updaterEnforcesHttpsAndOfficialGithubHostAllowlist() {
        assertNotNull(UpdatePolicy.validateAllowedHttpsUrl("https://api.github.com/repos/ABDO-TECK/Mystify-Android/releases"))
        assertNotNull(UpdatePolicy.validateAllowedHttpsUrl("https://github.com/ABDO-TECK/Mystify-Android/releases/download/v0.9.0-beta.1/app.apk"))
        assertNotNull(UpdatePolicy.validateAllowedHttpsUrl("https://objects.githubusercontent.com/github-production-release-asset/123"))
        assertNotNull(UpdatePolicy.validateAllowedHttpsUrl("https://release-assets.githubusercontent.com/asset/123"))

        // Reject HTTP, untrusted hosts, userinfo spoofing, custom ports, and traversal.
        assertNull(UpdatePolicy.validateAllowedHttpsUrl("http://github.com/ABDO-TECK/Mystify-Android"))
        assertNull(UpdatePolicy.validateAllowedHttpsUrl("https://evil.example.com/app.apk"))
        assertNull(UpdatePolicy.validateAllowedHttpsUrl("https://github.com.evil.example/app.apk"))
        assertNull(UpdatePolicy.validateAllowedHttpsUrl("https://github.com@evil.example/app.apk"))
        assertNull(UpdatePolicy.validateAllowedHttpsUrl("https://github.com:8443/app.apk"))
        assertNull(UpdatePolicy.validateAllowedHttpsUrl("javascript:alert(1)"))

        assertTrue(UpdatePolicy.isSafeAssetFileName("Mystify-Android-0.9.0-beta.1.apk"))
        assertFalse(UpdatePolicy.isSafeAssetFileName("../evil.apk"))
        assertFalse(UpdatePolicy.isSafeAssetFileName("sub/dir.apk"))
        assertFalse(UpdatePolicy.isSafeAssetFileName("bad\\name.apk"))
        assertFalse(UpdatePolicy.isSafeAssetFileName("bad\u0000.apk"))
    }

    @Test
    fun updaterEnforcesBetaChannelLockAndSemverOrdering() {
        assertTrue(UpdatePolicy.isEligibleBetaUpdate("v0.9.0-beta.1", "0.8.0-alpha.1"))
        assertTrue(UpdatePolicy.isEligibleBetaUpdate("v0.9.0-beta.2", "0.9.0-beta.1"))
        assertTrue(UpdatePolicy.isEligibleBetaUpdate("v0.9.1-beta.1", "0.9.0-beta.9"))

        // Channel Lock: Stable 1.0.0, RC, and Alpha must be ignored in Beta channel.
        assertFalse(UpdatePolicy.isEligibleBetaUpdate("v1.0.0", "0.9.0-beta.1"))
        assertFalse(UpdatePolicy.isEligibleBetaUpdate("v1.0.0-rc.1", "0.9.0-beta.1"))
        assertFalse(UpdatePolicy.isEligibleBetaUpdate("v0.9.0-alpha.9", "0.9.0-beta.1"))
        assertFalse(UpdatePolicy.isEligibleBetaUpdate("v0.9.0-beta.1", "0.9.0-beta.1"))
        assertFalse(UpdatePolicy.isEligibleBetaUpdate("not-a-version", "0.9.0-beta.1"))
    }

    @Test
    fun manifestParserPrefersMatchingBinaryDeltaAndRejectsTamperedEntries() {
        val baseSha = "a".repeat(64)
        val patchSha = "b".repeat(64)
        val targetSha = "c".repeat(64)
        val fullUrl = "https://github.com/ABDO-TECK/Mystify-Android/releases/download/v0.9.0-beta.2/Mystify-Android-0.9.0-beta.2-release-unsigned.apk"
        val deltaUrl = "https://github.com/ABDO-TECK/Mystify-Android/releases/download/v0.9.0-beta.2/Mystify-Android-0.9.0-beta.1-to-0.9.0-beta.2-release-unsigned.delta"

        val manifest = """
            {
              "version": "0.9.0-beta.2",
              "tag": "v0.9.0-beta.2",
              "channel": "beta",
              "releaseNotes": "Performance improvements",
              "apks": {
                "releaseUnsigned": {
                  "name": "Mystify-Android-0.9.0-beta.2-release-unsigned.apk",
                  "size": 80000000,
                  "sha256": "$targetSha",
                  "url": "$fullUrl"
                }
              },
              "deltas": [
                {
                  "variant": "releaseUnsigned",
                  "baseVersion": "0.9.0-beta.1",
                  "name": "Mystify-Android-0.9.0-beta.1-to-0.9.0-beta.2-release-unsigned.delta",
                  "baseSha256": "$baseSha",
                  "patchSha256": "$patchSha",
                  "targetSha256": "$targetSha",
                  "patchSize": 12000000,
                  "targetSize": 80000000,
                  "url": "$deltaUrl"
                }
              ]
            }
        """.trimIndent()

        val offer = UpdateManifestParser.parseOffer(manifest, baseSha, emptyMap(), isDebugVariant = false)
        assertNotNull(offer)
        assertTrue(offer!!.usesDelta)
        assertEquals(85.0, offer.savingsPercent, 0.1)
        assertEquals(12_000_000L, offer.downloadSize)

        // Mismatched installed APK SHA-256 falls back cleanly to full APK.
        val fallbackOffer = UpdateManifestParser.parseOffer(manifest, "d".repeat(64), emptyMap(), isDebugVariant = false)
        assertNotNull(fallbackOffer)
        assertFalse(fallbackOffer!!.usesDelta)
        assertEquals(80_000_000L, fallbackOffer.downloadSize)

        // Stable manifest must be rejected under Beta Channel Lock.
        val stableManifest = manifest.replace("\"beta\"", "\"stable\"")
        assertNull(UpdateManifestParser.parseOffer(stableManifest, baseSha, emptyMap(), isDebugVariant = false))
    }

    @Test
    fun shaderTieringUniformSanitizationAndAdaptiveBreakpoints() {
        assertEquals(GlassRenderTier.AGSL_SHADER, resolveGlassRenderTier(35))
        assertEquals(GlassRenderTier.AGSL_SHADER, resolveGlassRenderTier(33))
        assertEquals(GlassRenderTier.API31_FROSTED, resolveGlassRenderTier(32))
        assertEquals(GlassRenderTier.API31_FROSTED, resolveGlassRenderTier(31))
        assertEquals(GlassRenderTier.LEGACY_TRANSLUCENT, resolveGlassRenderTier(26))

        val clamped = sanitizeLiquidGlassUniforms(
            widthPx = Float.NaN,
            heightPx = -10f,
            cornerRadiusPx = 999f,
            refractionStrength = 5f,
            rimIntensity = -2f,
            panelOpacity = 9f,
        )
        assertEquals(1f, clamped.widthPx, 0.001f)
        assertEquals(1f, clamped.heightPx, 0.001f)
        assertEquals(0.5f, clamped.cornerRadiusPx, 0.001f)
        assertEquals(1f, clamped.refractionStrength, 0.001f)
        assertEquals(0f, clamped.rimIntensity, 0.001f)
        assertEquals(0.92f, clamped.panelOpacity, 0.001f)

        assertEquals(WindowWidthClass.COMPACT, classifyWindowWidth(360f))
        assertEquals(WindowWidthClass.COMPACT, classifyWindowWidth(Float.NaN))
        assertEquals(WindowWidthClass.MEDIUM, classifyWindowWidth(600f))
        assertEquals(WindowWidthClass.MEDIUM, classifyWindowWidth(839f))
        assertEquals(WindowWidthClass.EXPANDED, classifyWindowWidth(840f))
        assertEquals(WindowWidthClass.EXPANDED, classifyWindowWidth(1280f))
    }

    @Test
    fun stressConcurrentUpdaterValidationCssAndCrashRedactionLatency() {
        val pool = Executors.newFixedThreadPool(8)
        val passed = AtomicInteger(0)
        val startNs = System.nanoTime()

        val largeCss = buildString {
            repeat(300) { i ->
                appendLine("--accent: #35E6FF; --bg-top: #112233; --panel-radius: ${i % 32}px;")
            }
        }
        val hugeLog = buildString {
            repeat(200) {
                appendLine("Exception at foo.Bar(Bar.kt:12) Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.payload.sig access_token=\"tok_12345\"")
            }
        }

        for (i in 0 until 8) {
            pool.submit {
                repeat(200) { j ->
                    assertNotNull(UpdatePolicy.validateAllowedHttpsUrl("https://github.com/ABDO-TECK/Mystify-Android/releases/v0.9.$j-beta.1"))
                    assertNull(UpdatePolicy.validateAllowedHttpsUrl("http://evil.invalid/$i/$j"))
                    assertTrue(UpdatePolicy.isEligibleBetaUpdate("v0.9.${j + 1}-beta.1", "0.9.$j-beta.1"))
                }
                val parsed = parseCssTheme(largeCss)
                assertTrue(parsed.rawVars.isNotEmpty())
                val redacted = sanitizeCrashReport(hugeLog)
                assertFalse(redacted.contains("tok_12345"))
                assertFalse(redacted.contains("eyJhbGciOiJIUzI1NiJ9"))
                passed.incrementAndGet()
            }
        }

        pool.shutdown()
        assertTrue("stress pool timed out", pool.awaitTermination(20, TimeUnit.SECONDS))
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        assertEquals(8, passed.get())
        assertTrue("JVM stress suite exceeded latency budget: ${elapsedMs}ms", elapsedMs < 15_000L)
    }
}
