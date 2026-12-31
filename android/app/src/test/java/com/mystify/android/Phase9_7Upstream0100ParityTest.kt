package com.mystify.android

import androidx.compose.ui.graphics.Color
import com.mystify.android.core.CoverShapeStyle
import com.mystify.android.core.clampCoverCacheLimitMb
import com.mystify.android.core.clearAudioStreamCache
import com.mystify.android.core.clearCoverDiskCache
import com.mystify.android.core.clearPageDiskCache
import com.mystify.android.core.computeStorageBreakdown
import com.mystify.android.core.parseRemoteCssMetadata
import com.mystify.android.core.validateRemoteExtensionUrl
import com.mystify.android.ui.components.GlassMaterialPreset
import com.mystify.android.ui.components.GlassQuality
import com.mystify.android.ui.components.buildGlassEffectCacheKey
import com.mystify.android.ui.components.resolveRealGlassConfig
import com.mystify.android.ui.theme.ThemeSettingKind
import com.mystify.android.ui.theme.applyThemeSchemeAndSettings
import com.mystify.android.ui.theme.parseThemeSchemes
import com.mystify.android.ui.theme.parseThemeSettings
import com.mystify.android.ui.theme.wcagContrastGrade
import com.mystify.android.ui.theme.wcagContrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Phase 9.7 regression & stress tests covering upstream Mystify v0.10.0 parity.
 */
class Phase9_7Upstream0100ParityTest {

    @Test
    fun storage_breakdown_and_clear_preserve_pinned_downloads() {
        val tempRoot = Files.createTempDirectory("mystify_p97_storage").toFile()
        try {
            val filesDir = File(tempRoot, "files").apply { mkdirs() }
            val cacheDir = File(tempRoot, "cache").apply { mkdirs() }

            val audioDir = File(filesDir, "cache/audio").apply { mkdirs() }
            val pinnedDir = File(audioDir, "pinned").apply { mkdirs() }
            val coverDir = File(cacheDir, "cover_cache").apply { mkdirs() }
            val pageDir = File(filesDir, "cache/pages").apply { mkdirs() }

            File(audioDir, "stream.ogg").writeBytes(ByteArray(1200))
            val pinnedFile = File(pinnedDir, "offline.ogg").apply { writeBytes(ByteArray(2400)) }
            File(coverDir, "img1.bin").writeBytes(ByteArray(500))
            File(pageDir, "home.json").writeBytes(ByteArray(300))
            File(filesDir, "downloads.json").writeBytes(ByteArray(100))
            File(filesDir, "listening_history.json").writeBytes(ByteArray(200))

            val before = computeStorageBreakdown(filesDir, cacheDir)
            assertEquals(1200L, before.audioBytes)
            assertEquals(500L, before.coverBytes)
            assertEquals(300L, before.pageBytes)
            assertEquals(2500L, before.downloadsBytes)
            assertEquals(200L, before.historyBytes)
            assertEquals(2000L, before.totalCacheBytes)

            val freedAudio = clearAudioStreamCache(filesDir)
            assertEquals(1200L, freedAudio)
            assertTrue("Pinned offline file must never be deleted", pinnedFile.exists())

            assertEquals(500L, clearCoverDiskCache(cacheDir))
            assertEquals(300L, clearPageDiskCache(filesDir))

            val after = computeStorageBreakdown(filesDir, cacheDir)
            assertEquals(0L, after.totalCacheBytes)
            assertEquals(2500L, after.downloadsBytes)
            assertEquals(200L, after.historyBytes)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun cover_cache_limit_clamping() {
        assertEquals(100, clampCoverCacheLimitMb(0))
        assertEquals(50, clampCoverCacheLimitMb(10))
        assertEquals(250, clampCoverCacheLimitMb(250))
        assertEquals(500, clampCoverCacheLimitMb(2000))
    }

    @Test
    fun glass_quality_scales_optics_and_skips_shadow() {
        val high = resolveRealGlassConfig(200f, 80f, 20f, GlassMaterialPreset.REGULAR, isCapsule = false, isLight = false, density = 2f, quality = GlassQuality.HIGH)
        val reduced = resolveRealGlassConfig(200f, 80f, 20f, GlassMaterialPreset.REGULAR, isCapsule = false, isLight = false, density = 2f, quality = GlassQuality.REDUCED)
        val low = resolveRealGlassConfig(200f, 80f, 20f, GlassMaterialPreset.REGULAR, isCapsule = false, isLight = false, density = 2f, quality = GlassQuality.LOW)

        assertTrue(high.shadowAlpha > 0f)
        assertEquals(0f, reduced.shadowAlpha, 0.0001f)
        assertEquals(0f, low.shadowAlpha, 0.0001f)
        assertTrue(reduced.blurPx < high.blurPx)
        assertTrue(low.blurPx < reduced.blurPx)
        assertEquals(0f, low.outerAmountPx, 0.0001f)
        assertEquals(0f, low.cornerDispersion, 0.0001f)

        val kHigh = buildGlassEffectCacheKey(200, 80, 20f, 0, 0.8f, 0f, 0f, 0f, GlassMaterialPreset.REGULAR, false, false, GlassQuality.HIGH.ordinal)
        val kLow = buildGlassEffectCacheKey(200, 80, 20f, 0, 0.8f, 0f, 0f, 0f, GlassMaterialPreset.REGULAR, false, false, GlassQuality.LOW.ordinal)
        assertNotEquals(kHigh, kLow)
        assertEquals(CoverShapeStyle.SQUARE, CoverShapeStyle.fromId("square"))
    }

    @Test
    fun wcag_contrast_and_theme_directives_parse_correctly() {
        val maxContrast = wcagContrastRatio(Color.White, Color.Black)
        assertEquals(21f, maxContrast, 0.05f)
        assertEquals("AAA", wcagContrastGrade(maxContrast))
        assertEquals("Low", wcagContrastGrade(1.5f))

        val css = """
            /* @name Ocean Glass */
            /* @author Mystify */
            /* @about Calm deep sea palette */
            /* @setting --panel-radius | Radius | slider(0, 32, 16, px) */
            /* @setting --glow-on | Glow | toggle(true) */
            /* @setting --accent | Accent | color(#35E6FF) */
            /* @scheme Deep */
            --bg-top: #041C32;
            /* @scheme Reef */
            --bg-top: #0A3D4A;
        """.trimIndent()

        val (name, author, about) = parseRemoteCssMetadata(css, "fallback")
        assertEquals("Ocean Glass", name)
        assertEquals("Mystify", author)
        assertEquals("Calm deep sea palette", about)

        val schemes = parseThemeSchemes(css)
        assertEquals(2, schemes.size)
        assertEquals("Deep", schemes[0].name)
        assertEquals("Reef", schemes[1].name)

        val settings = parseThemeSettings(css)
        assertEquals(3, settings.size)
        assertTrue(settings[0].kind is ThemeSettingKind.Slider)
        assertTrue(settings[1].kind is ThemeSettingKind.Toggle)
        assertTrue(settings[2].kind is ThemeSettingKind.ColorPick)

        val merged = applyThemeSchemeAndSettings(css, schemes[1], mapOf("--accent" to "#5CF2C0"))
        assertTrue(merged.contains("/* @scheme Reef */"))
        assertTrue(merged.contains("--accent: #5CF2C0;"))
    }

    @Test
    fun remote_extension_url_validator_blocks_unsafe_targets() {
        assertTrue(validateRemoteExtensionUrl("https://raw.githubusercontent.com/user/repo/main/theme.css").isSuccess)
        assertTrue(validateRemoteExtensionUrl("http://example.com/theme.css").isFailure)
        assertTrue(validateRemoteExtensionUrl("https://user:pass@example.com/theme.css").isFailure)
        assertTrue(validateRemoteExtensionUrl("https://localhost/theme.css").isFailure)
        assertTrue(validateRemoteExtensionUrl("https://127.0.0.1/theme.css").isFailure)
        assertTrue(validateRemoteExtensionUrl("https://10.0.0.2/theme.css").isFailure)
        assertTrue(validateRemoteExtensionUrl("https://192.168.1.5/theme.css").isFailure)
        assertTrue(validateRemoteExtensionUrl("https://[::1]/theme.css").isFailure)
        assertFalse(validateRemoteExtensionUrl("").isSuccess)
    }

    @Test
    fun stress_10000_iterations_wcag_directives_and_url_validation() {
        val sampleCss = "/* @setting --r | R | slider(0,24,12,px) */\n/* @scheme A */\n--accent:#fff;\n/* @scheme B */\n--accent:#000;"
        for (i in 0 until 10_000) {
            val r = wcagContrastRatio(Color.White, Color.Black)
            assertTrue(r > 20f)
            if (i % 50 == 0) {
                assertEquals(2, parseThemeSchemes(sampleCss).size)
                assertEquals(1, parseThemeSettings(sampleCss).size)
                assertTrue(validateRemoteExtensionUrl("https://example.com/$i.css").isSuccess)
                assertTrue(validateRemoteExtensionUrl("http://127.0.0.1/$i.css").isFailure)
            }
        }
    }
}
