package com.mystify.android

import androidx.compose.ui.graphics.Color
import com.mystify.android.ui.theme.MystifyBrandColors
import com.mystify.android.ui.theme.MystifyLook
import com.mystify.android.ui.theme.MystifyPalette
import com.mystify.android.ui.theme.MystifyPreset
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.MystifySprings
import com.mystify.android.ui.theme.perceivedLuma
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeSystemTest {

    @Test
    fun allFifteenPresetsExistWithUniqueIds() {
        assertEquals(15, MystifyPreset.All.size)
        val ids = MystifyPreset.All.map { it.id }.toSet()
        assertEquals(15, ids.size)
        assertNotNull(MystifyPreset.find("catppuccin"))
        assertNotNull(MystifyPreset.find("dracula"))
        assertNotNull(MystifyPreset.find("tokyo-night"))
        assertNotNull(MystifyPreset.find("cherry"))
    }

    @Test
    fun defaultPalettesMatchUpstreamTokens() {
        val glass = MystifyPalette.resolve(MystifySkin.LIQUID_GLASS, null)
        assertEquals(MystifyBrandColors.GlassBgTop, glass.bgTop)
        assertEquals(MystifyBrandColors.GlassBgBottom, glass.bgBottom)
        assertEquals(MystifyBrandColors.Accent, glass.accent)
        assertFalse(glass.isLight)

        val flat = MystifyPalette.resolve(MystifySkin.MYSTIFY_FLAT, null)
        assertEquals(Color(0xFF000000), flat.bgTop)
        assertEquals(Color(0xFF121212), flat.panel)
        assertEquals(MystifyBrandColors.SpotifyGreen, flat.accent)
        assertFalse(flat.isLight)
    }

    @Test
    fun lookMetricsMatchUpstreamValues() {
        assertEquals(26f, MystifyLook.Glass.panelRadius.value, 0.01f)
        assertEquals(12f, MystifyLook.Glass.gap.value, 0.01f)
        assertEquals(8f, MystifyLook.Flat.panelRadius.value, 0.01f)
        assertEquals(8f, MystifyLook.Flat.gap.value, 0.01f)
    }

    @Test
    fun luminanceDetectsLightAndDarkThemes() {
        assertTrue(Color.White.perceivedLuma() > 0.5f)
        assertFalse(Color.Black.perceivedLuma() > 0.5f)
        assertFalse(MystifyBrandColors.GlassBgTop.perceivedLuma() > 0.5f)
    }

    @Test
    fun springStiffnessFormulaMatchesExpectedResponse() {
        val snapStiffness = MystifySprings.stiffnessForResponse(MystifySprings.SnapResponse)
        val smoothStiffness = MystifySprings.stiffnessForResponse(MystifySprings.SmoothResponse)
        assertTrue(snapStiffness in 810f..825f)
        assertTrue(smoothStiffness in 268f..279f)
    }
}
