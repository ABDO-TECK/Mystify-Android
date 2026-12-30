package com.mystify.android

import androidx.compose.material3.Text
import com.mystify.android.ui.components.GlassMaterialPreset
import com.mystify.android.ui.components.LiquidOverlayHostState
import com.mystify.android.ui.components.LiquidToastHostState
import com.mystify.android.ui.components.computeDropletThumbScale
import com.mystify.android.ui.components.resolveRealGlassConfig
import com.mystify.android.ui.components.resolveSliderFraction
import com.mystify.android.ui.components.rubberBandOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Phase 9.4 Liquid Glass full parity verification & stress suite:
 * - Rubber-band edge overshoot math (bounds, symmetry, NaN/Inf, 10,000-iteration sweep)
 * - Area-conserving droplet thumb stretch math (`thumb.rs`)
 * - Slider fraction clamping & discrete step snapping
 * - `LENS` & `BLOB` optics (`magnify`, `sideways`) across screen densities
 * - In-window `LiquidOverlayHostState` & `LiquidToastHostState` lifecycle
 */
class Phase9_4LiquidGlassParityTest {

    @Test
    fun rubberBandIsStrictlyBoundedSymmetricAndNanSafe() {
        val limit = 16f
        assertEquals(0f, rubberBandOffset(0f, limit), 0.0001f)
        assertEquals(0f, rubberBandOffset(Float.NaN, limit), 0.0001f)
        assertEquals(0f, rubberBandOffset(Float.POSITIVE_INFINITY, limit), 0.0001f)
        assertEquals(0f, rubberBandOffset(Float.NEGATIVE_INFINITY, limit), 0.0001f)
        assertEquals(0f, rubberBandOffset(10f, 0f), 0.0001f)
        assertEquals(0f, rubberBandOffset(10f, -5f), 0.0001f)

        val pos = rubberBandOffset(25f, limit)
        val neg = rubberBandOffset(-25f, limit)
        assertEquals(-pos, neg, 0.0001f)
        assertTrue(pos in 0f..limit)

        // 10,000-iteration sweep stress check
        var prev = 0f
        for (i in 1..10_000) {
            val d = i * 0.5f
            val r = rubberBandOffset(d, limit)
            assertTrue("Non-finite at d=$d", r.isFinite())
            assertTrue("Exceeded limit at d=$d: $r", abs(r) <= limit)
            assertTrue("Not monotonic at d=$d", r >= prev - 1e-6f)
            prev = r
        }
    }

    @Test
    fun dropletThumbScaleConservesAreaAcrossVelocities() {
        val (rx, ry) = computeDropletThumbScale(0f, 0f)
        assertEquals(1f, rx, 0.001f)
        assertEquals(1f, ry, 0.001f)

        val (nx, ny) = computeDropletThumbScale(Float.NaN, Float.POSITIVE_INFINITY)
        assertEquals(1f, nx, 0.001f)
        assertEquals(1f, ny, 0.001f)

        for (v in -4000..4000 step 250) {
            for (l in listOf(0f, 0.25f, 0.5f, 0.8f, 1f)) {
                val (sx, sy) = computeDropletThumbScale(v.toFloat(), l)
                assertTrue(sx.isFinite() && sy.isFinite())
                val area = sx * sy
                assertTrue("Area drifted for v=$v l=$l: $area", abs(area - 1f) < 0.02f)
            }
        }
    }

    @Test
    fun sliderFractionClampsSnapsAndHandlesDegenerateBounds() {
        assertEquals(0f, resolveSliderFraction(Float.NaN, 0f, 100f), 0.0001f)
        assertEquals(0f, resolveSliderFraction(50f, 100f, 100f), 0.0001f)
        assertEquals(0f, resolveSliderFraction(50f, 120f, 100f), 0.0001f)
        assertEquals(0f, resolveSliderFraction(-50f, 10f, 110f), 0.0001f)
        assertEquals(1f, resolveSliderFraction(200f, 10f, 110f), 0.0001f)
        assertEquals(0.5f, resolveSliderFraction(60f, 10f, 110f), 0.0001f)

        // 3 steps => 4 intervals (0.0, 0.25, 0.5, 0.75, 1.0)
        assertEquals(0.25f, resolveSliderFraction(30f, 0f, 100f, steps = 3), 0.0001f)
        assertEquals(0.75f, resolveSliderFraction(78f, 0f, 100f, steps = 3), 0.0001f)
    }

    @Test
    fun realGlassConfigExposesLensAndBlobMagnifyAndSideways() {
        val lens = resolveRealGlassConfig(
            widthPx = 140f,
            heightPx = 90f,
            cornerRadiusPx = 45f,
            preset = GlassMaterialPreset.LENS,
            isCapsule = true,
            isLight = false,
            density = 2.5f,
        )
        assertTrue(lens.magnify > 1.0f)
        assertEquals(0f, lens.sideways, 0.001f)

        val blob = resolveRealGlassConfig(
            widthPx = 220f,
            heightPx = 110f,
            cornerRadiusPx = 55f,
            preset = GlassMaterialPreset.BLOB,
            isCapsule = true,
            isLight = false,
            density = 2.5f,
        )
        assertTrue(blob.magnify > 1.0f)
        assertTrue(blob.sideways > 0f)

        val thick = resolveRealGlassConfig(
            widthPx = 900f,
            heightPx = 1200f,
            cornerRadiusPx = 90f,
            preset = GlassMaterialPreset.THICK,
            isCapsule = false,
            isLight = false,
            density = 3.0f,
        )
        assertEquals(1.0f, thick.magnify, 0.001f)
        assertEquals(0f, thick.sideways, 0.001f)
    }

    @Test
    fun overlayHostAndToastStateManageLifecycleCleanly() {
        val host = LiquidOverlayHostState()
        assertFalse(host.hasActiveOverlay)

        val keyA = Any()
        val keyB = Any()
        host.register(keyA) { Text("A") }
        assertTrue(host.hasActiveOverlay)
        assertEquals(1, host.entries.size)

        // Updating same key must not duplicate entries
        host.register(keyA) { Text("A2") }
        assertEquals(1, host.entries.size)

        host.register(keyB) { Text("B") }
        assertEquals(2, host.entries.size)

        host.unregister(keyA)
        assertEquals(1, host.entries.size)
        host.clear()
        assertFalse(host.hasActiveOverlay)

        val toast = LiquidToastHostState()
        assertNull(toast.current)
        toast.show("   ")
        assertNull(toast.current)
        toast.show("Link copied")
        assertNotNull(toast.current)
        val firstId = toast.current!!.id
        toast.show("Second message")
        assertTrue(toast.current!!.id > firstId)
        assertEquals("Second message", toast.current!!.text)
        toast.dismiss()
        assertNull(toast.current)
    }
}
