package com.mystify.android

import androidx.compose.ui.graphics.Color
import com.mystify.android.core.APP_LANGUAGES
import com.mystify.android.core.BUILT_IN_PLUGINS
import com.mystify.android.core.CastSessionStatus
import com.mystify.android.core.ConnectDevicesResult
import com.mystify.android.core.LanDevicesResult
import com.mystify.android.core.MystifyPlugin
import com.mystify.android.core.mergeActivePluginCss
import com.mystify.android.core.sanitizeCrashReport
import com.mystify.android.ui.theme.MYSTIFY_GALLERY_THEMES
import com.mystify.android.ui.theme.MystifyPalette
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.applyCssOverrides
import com.mystify.android.ui.theme.findGalleryTheme
import com.mystify.android.ui.theme.parseCssColor
import com.mystify.android.ui.theme.parseCssTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase8ModelsTest {

    @Test
    fun galleryThemesContainAllTwelveThemesAndExportCss() {
        assertEquals(14, MYSTIFY_GALLERY_THEMES.size)
        val ids = MYSTIFY_GALLERY_THEMES.map { it.id }.toSet()
        assertEquals(14, ids.size)
        assertNotNull(findGalleryTheme("adwaita"))
        assertNotNull(findGalleryTheme("adwaita-light"))
        assertNotNull(findGalleryTheme("aurora"))
        assertNotNull(findGalleryTheme("terminal"))
        assertNull(findGalleryTheme("nonexistent"))

        for (theme in MYSTIFY_GALLERY_THEMES) {
            val css = theme.cssSource
            assertTrue("${theme.id} should export --layout", css.contains("--layout:"))
            assertTrue("${theme.id} should export --accent", css.contains("--accent: #"))
            assertTrue("${theme.id} should export --panel-radius", css.contains("--panel-radius:"))
        }
    }

    @Test
    fun cssColorParserHandlesHexAndRgba() {
        val shortHex = parseCssColor("#f0a")
        assertNotNull(shortHex)
        assertEquals(1f, shortHex!!.red, 0.01f)
        assertEquals(0f, shortHex.green, 0.01f)
        assertEquals(0.666f, shortHex.blue, 0.02f)

        val fullHex = parseCssColor("#35E6FF")
        assertNotNull(fullHex)
        assertEquals(0x35 / 255f, fullHex!!.red, 0.01f)
        assertEquals(0xE6 / 255f, fullHex.green, 0.01f)
        assertEquals(1f, fullHex.blue, 0.01f)

        val hexAlpha = parseCssColor("#FF000080")
        assertNotNull(hexAlpha)
        assertEquals(1f, hexAlpha!!.red, 0.01f)
        assertEquals(128 / 255f, hexAlpha.alpha, 0.02f)

        val rgba = parseCssColor("rgba(10, 20, 30, 0.5)")
        assertNotNull(rgba)
        assertEquals(10 / 255f, rgba!!.red, 0.01f)
        assertEquals(20 / 255f, rgba.green, 0.01f)
        assertEquals(30 / 255f, rgba.blue, 0.01f)
        assertEquals(0.5f, rgba.alpha, 0.01f)

        assertNull(parseCssColor("not-a-color"))
    }

    @Test
    fun cssThemeParserAndApplyOverridesWork() {
        val css = """
            :root {
              --layout: spotify;
              --bg-top: #112233;
              --accent: #35E6FF;
              --panel-radius: 18px;
              --glass-opacity: 0.75;
            }
        """.trimIndent()
        val parsed = parseCssTheme(css)
        assertEquals(MystifySkin.MYSTIFY_FLAT, parsed.skin)
        assertEquals(18f, parsed.panelRadiusDp)
        assertEquals(0.75f, parsed.glassOpacity)
        assertEquals(5, parsed.rawVars.size)

        val base = MystifyPalette.resolve(MystifySkin.LIQUID_GLASS, null)
        val merged = applyCssOverrides(base, parsed)
        assertEquals(Color(0xFF112233), merged.bgTop)
        assertEquals(Color(0xFF35E6FF), merged.accent)
        assertEquals(Color(0xFF35E6FF), merged.playBg)
    }

    @Test
    fun pluginCssMergerHandlesDaylightTimeHookAndCustomPlugins() {
        val plugins = BUILT_IN_PLUGINS.map { p ->
            when (p.id) {
                "amoled-pure", "daylight-sky" -> p.copy(enabled = true)
                else -> p
            }
        } + MystifyPlugin(
            id = "custom-rim",
            name = "Custom Rim",
            version = "1.0.0",
            author = "Tester",
            description = "Adds custom accent",
            enabled = true,
            builtIn = false,
            cssHook = "--accent: #FF55AA;",
        )

        val morning = mergeActivePluginCss(plugins, hourOfDay = 9)
        assertTrue(morning.contains("#000000"))
        assertTrue(morning.contains("#8ED1FC"))
        assertTrue(morning.contains("#FF55AA"))

        val sunset = mergeActivePluginCss(plugins, hourOfDay = 18)
        assertTrue(sunset.contains("#FF9F6E"))
    }

    @Test
    fun connectLanAndCastParsersHandleValidAndErrorJson() {
        val connect = ConnectDevicesResult.parse(
            """{"ok":true,"devices":[{"id":"d1","name":"Living Room","kind":"Speaker","is_active":true,"volume_percent":65}]}"""
        )
        assertTrue(connect.ok)
        assertEquals(1, connect.devices.size)
        assertEquals("Living Room", connect.devices[0].name)
        assertTrue(connect.devices[0].isActive)
        assertEquals(65, connect.devices[0].volumePercent)

        val lan = LanDevicesResult.parse(
            """{"ok":true,"cast":[{"id":"c1","name":"Nest Hub","model":"Nest Hub","video":true}],"upnp":[{"id":"u1","name":"Sonos One","sonos":true,"group_members":2}]}"""
        )
        assertTrue(lan.ok)
        assertEquals(1, lan.cast.size)
        assertTrue(lan.cast[0].video)
        assertEquals(1, lan.upnp.size)
        assertTrue(lan.upnp[0].sonos)
        assertEquals(2, lan.upnp[0].groupMembers)

        val status = CastSessionStatus.parse(
            """{"active":true,"device_id":"u1","device_name":"Sonos One","sonos":true,"volume_percent":140}"""
        )
        assertTrue(status.active)
        assertEquals(100, status.volumePercent)

        val err = ConnectDevicesResult.parse("""{"ok":false,"error":"offline"}""")
        assertFalse(err.ok)
        assertEquals("offline", err.error)
    }

    @Test
    fun crashReporterSanitizesSecretsAndLanguagesIncludeArabicRtl() {
        val raw = "Error Authorization: Bearer abc.def.ghi access_token=\"secret123\" refresh_token: 'xyz987'"
        val clean = sanitizeCrashReport(raw)
        assertFalse(clean.contains("abc.def.ghi"))
        assertFalse(clean.contains("secret123"))
        assertFalse(clean.contains("xyz987"))
        assertTrue(clean.contains("[REDACTED]"))

        assertTrue(APP_LANGUAGES.size >= 13)
        val ar = APP_LANGUAGES.firstOrNull { it.tag == "ar" }
        assertNotNull(ar)
        assertTrue(ar!!.isRtl)
        val en = APP_LANGUAGES.firstOrNull { it.tag == "en" }
        assertNotNull(en)
        assertFalse(en!!.isRtl)
    }
}
