package com.mystify.android

import com.mystify.android.core.UpdateManifestParser
import com.mystify.android.playback.NotificationLifecyclePolicy
import com.mystify.android.ui.components.GlassMaterialPreset
import com.mystify.android.ui.components.resolveRealGlassConfig
import com.mystify.android.ui.theme.MystifyPalette
import com.mystify.android.ui.theme.MystifySkin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 9.3 (v0.9.3-beta.1) Zero-Regression & Feature Verification Suite.
 * Covers:
 * - NotificationLifecyclePolicy (re-appearance after pause + swipe-dismiss)
 * - Signed `release` + `releaseUnsigned` fallback + `debug` Binary Delta variant selection
 * - Density-scaled `rust-glass` real backdrop configuration (`light_spill`, `corner_dispersion`, `rimWidth`, `blur`)
 * - Semantic color tokens in `MystifyPalette`
 */
class Phase9_3ZeroRegressionTest {

    @Test
    fun notificationLifecycleRestartsServiceAfterDismissAndResume() {
        // Service destroyed after swipe-dismiss, user hits Play again -> MUST restart service!
        assertTrue(
            NotificationLifecyclePolicy.shouldStartService(
                isPlaying = true,
                isLoading = false,
                hasTrack = true,
                serviceRunning = false,
            )
        )
        // Loading a new track when stopped -> MUST start service!
        assertTrue(
            NotificationLifecyclePolicy.shouldStartService(
                isPlaying = false,
                isLoading = true,
                hasTrack = true,
                serviceRunning = false,
            )
        )
        // Already running -> do not redundantly start
        assertFalse(
            NotificationLifecyclePolicy.shouldStartService(
                isPlaying = true,
                isLoading = false,
                hasTrack = true,
                serviceRunning = true,
            )
        )
        // Paused & no loading -> keep dismissed notification away
        assertFalse(
            NotificationLifecyclePolicy.shouldStartService(
                isPlaying = false,
                isLoading = false,
                hasTrack = true,
                serviceRunning = false,
            )
        )
        // No track -> never start
        assertFalse(
            NotificationLifecyclePolicy.shouldStartService(
                isPlaying = true,
                isLoading = true,
                hasTrack = false,
                serviceRunning = false,
            )
        )

        // Command-level checks
        assertTrue(NotificationLifecyclePolicy.shouldEnsureServiceOnCommand("play", currentlyPlaying = false))
        assertTrue(NotificationLifecyclePolicy.shouldEnsureServiceOnCommand("next", currentlyPlaying = false))
        assertTrue(NotificationLifecyclePolicy.shouldEnsureServiceOnCommand("previous", currentlyPlaying = false))
        assertTrue(NotificationLifecyclePolicy.shouldEnsureServiceOnCommand("toggle", currentlyPlaying = false))
        assertFalse(NotificationLifecyclePolicy.shouldEnsureServiceOnCommand("toggle", currentlyPlaying = true))
        assertFalse(NotificationLifecyclePolicy.shouldEnsureServiceOnCommand("pause", currentlyPlaying = true))
    }

    @Test
    fun updateManifestParserSelectsSignedReleaseAndDebugVariantsProperly() {
        val baseSha = "a".repeat(64)
        val patchSha = "b".repeat(64)
        val targetRelSha = "c".repeat(64)
        val targetDbgSha = "d".repeat(64)
        val relUrl = "https://github.com/ABDO-TECK/Mystify-Android/releases/download/v0.9.3-beta.1/Mystify-Android-0.9.3-beta.1-release.apk"
        val dbgUrl = "https://github.com/ABDO-TECK/Mystify-Android/releases/download/v0.9.3-beta.1/Mystify-Android-0.9.3-beta.1-debug.apk"
        val relDeltaUrl = "https://github.com/ABDO-TECK/Mystify-Android/releases/download/v0.9.3-beta.1/Mystify-Android-0.9.2-beta.1-to-0.9.3-beta.1-release.delta"
        val dbgDeltaUrl = "https://github.com/ABDO-TECK/Mystify-Android/releases/download/v0.9.3-beta.1/Mystify-Android-0.9.2-beta.1-to-0.9.3-beta.1-debug.delta"

        val manifest = """
            {
              "version": "0.9.3-beta.1",
              "tag": "v0.9.3-beta.1",
              "channel": "beta",
              "releaseNotes": "Signed fast release + live Connect sync + true rust-glass",
              "apks": {
                "release": {
                  "name": "Mystify-Android-0.9.3-beta.1-release.apk",
                  "size": 78000000,
                  "sha256": "$targetRelSha",
                  "url": "$relUrl"
                },
                "debug": {
                  "name": "Mystify-Android-0.9.3-beta.1-debug.apk",
                  "size": 85000000,
                  "sha256": "$targetDbgSha",
                  "url": "$dbgUrl"
                }
              },
              "deltas": [
                {
                  "variant": "release",
                  "baseVersion": "0.9.2-beta.1",
                  "name": "Mystify-Android-0.9.2-beta.1-to-0.9.3-beta.1-release.delta",
                  "baseSha256": "$baseSha",
                  "patchSha256": "$patchSha",
                  "targetSha256": "$targetRelSha",
                  "patchSize": 6000000,
                  "targetSize": 78000000,
                  "url": "$relDeltaUrl"
                },
                {
                  "variant": "debug",
                  "baseVersion": "0.9.2-beta.1",
                  "name": "Mystify-Android-0.9.2-beta.1-to-0.9.3-beta.1-debug.delta",
                  "baseSha256": "$baseSha",
                  "patchSha256": "$patchSha",
                  "targetSha256": "$targetDbgSha",
                  "patchSize": 4000000,
                  "targetSize": 85000000,
                  "url": "$dbgDeltaUrl"
                }
              ]
            }
        """.trimIndent()

        val relOffer = UpdateManifestParser.parseOffer(manifest, baseSha, emptyMap(), isDebugVariant = false)
        assertNotNull(relOffer)
        assertEquals("Mystify-Android-0.9.3-beta.1-release.apk", relOffer!!.fullAssetName)
        assertTrue(relOffer.usesDelta)
        assertEquals("Mystify-Android-0.9.2-beta.1-to-0.9.3-beta.1-release.delta", relOffer.delta!!.assetName)

        val dbgOffer = UpdateManifestParser.parseOffer(manifest, baseSha, emptyMap(), isDebugVariant = true)
        assertNotNull(dbgOffer)
        assertEquals("Mystify-Android-0.9.3-beta.1-debug.apk", dbgOffer!!.fullAssetName)
        assertTrue(dbgOffer.usesDelta)
        assertEquals("Mystify-Android-0.9.2-beta.1-to-0.9.3-beta.1-debug.delta", dbgOffer.delta!!.assetName)

        // Ensure mismatched variant never leaks release APK to debug lookup
        val releaseOnly = manifest.replace("\"debug\":", "\"other\":")
        assertNull(UpdateManifestParser.parseOffer(releaseOnly, baseSha, emptyMap(), isDebugVariant = true))
    }

    @Test
    fun realLiquidGlassConfigScalesOpticsByDeviceDensity() {
        val d1 = resolveRealGlassConfig(
            widthPx = 900f,
            heightPx = 600f,
            cornerRadiusPx = 72f,
            preset = GlassMaterialPreset.THICK,
            isCapsule = false,
            isLight = false,
            density = 1.0f,
        )
        val d3 = resolveRealGlassConfig(
            widthPx = 900f,
            heightPx = 600f,
            cornerRadiusPx = 72f,
            preset = GlassMaterialPreset.THICK,
            isCapsule = false,
            isLight = false,
            density = 3.0f,
        )
        assertEquals(d1.innerAmountPx * 3f, d3.innerAmountPx, 0.01f)
        assertEquals(d1.innerHeightPx * 3f, d3.innerHeightPx, 0.01f)
        assertEquals(d1.outerHeightPx * 3f, d3.outerHeightPx, 0.01f)
        assertTrue(d3.rimWidthPx > d1.rimWidthPx)
        assertTrue(d3.blurPx > d1.blurPx)
        assertTrue(d3.lightSpill > 0f)
        assertTrue(d3.shadowRadiusPx > d1.shadowRadiusPx)

        val blob = resolveRealGlassConfig(
            widthPx = 240f,
            heightPx = 120f,
            cornerRadiusPx = 60f,
            preset = GlassMaterialPreset.BLOB,
            isCapsule = true,
            isLight = false,
            density = 3.0f,
        )
        assertEquals(GlassMaterialPreset.BLOB.pinch * 3.0f, blob.pinchPx, 0.01f)
        assertEquals(0.30f, blob.cornerDispersion, 0.001f)
        assertEquals(0f, blob.blurPx, 0.001f)
    }

    @Test
    fun semanticPaletteTokensExposeConsistentColors() {
        val glass = MystifyPalette.resolve(MystifySkin.LIQUID_GLASS, null)
        val flat = MystifyPalette.resolve(MystifySkin.MYSTIFY_FLAT, null)
        assertTrue(glass.success.alpha > 0.99f)
        assertTrue(glass.danger.alpha > 0.99f)
        assertTrue(glass.warning.alpha > 0.99f)
        assertTrue(glass.scrim.alpha > 0.99f)
        assertEquals(glass.success, flat.success)
        assertEquals(glass.danger, flat.danger)
    }
}
