package com.mystify.android

import com.mystify.android.ui.components.GlassMaterialPreset
import com.mystify.android.ui.components.computeBoundedGlassOptics
import com.mystify.android.ui.components.computeDropletGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 9.8 regression & stress tests for bottom-bar Liquid Glass optics and held droplet geometry.
 */
class Phase9_8LiquidGlassOpticsFixTest {

    @Test
    fun bounded_optics_prevents_channel_inversion_and_neighbor_mirroring() {
        val narrow = computeBoundedGlassOptics(
            widthPx = 270f,
            heightPx = 156f,
            innerHeightPx = 24f,
            dispersion = GlassMaterialPreset.BLOB.dispersion,
            cornerDispersion = 0.30f,
            magnify = GlassMaterialPreset.BLOB.magnify,
        )
        assertTrue(narrow.maxSafeShiftPx <= 78f * 0.26f + 0.001f)
        assertTrue(narrow.maxSafeShiftPx <= 22f)
        assertTrue(narrow.maxRgbSplitPx <= 2.2f)
        assertTrue(narrow.clampedDispersionScale in 0f..0.16f)
        assertTrue(narrow.clampedMagnify in 1.0f..1.055f)

        val wide = computeBoundedGlassOptics(
            widthPx = 1080f,
            heightPx = 240f,
            innerHeightPx = 78f,
            dispersion = 5.0f,
            cornerDispersion = 3.0f,
            magnify = 2.0f,
        )
        assertEquals(22f, wide.maxSafeShiftPx, 0.001f)
        assertEquals(2.2f, wide.maxRgbSplitPx, 0.001f)
        assertEquals(1.055f, wide.clampedMagnify, 0.001f)
        assertEquals(0.16f, wide.clampedDispersionScale, 0.001f)
        assertTrue(wide.clampedSpillReachPx <= wide.maxSafeShiftPx * 0.65f + 0.001f)
    }

    @Test
    fun droplet_geometry_expands_smoothly_and_stays_in_bounds() {
        val slotW = 240f
        val barH = 192f
        val pad = 18f
        val totalW = pad * 2f + slotW * 4f

        val resting = computeDropletGeometry(slotW, barH, 1f, 4, swell = 0f, dragVelocityRatio = 0f, padPx = pad)
        val held = computeDropletGeometry(slotW, barH, 1f, 4, swell = 1f, dragVelocityRatio = 0f, padPx = pad)
        val dragging = computeDropletGeometry(slotW, barH, 1f, 4, swell = 1f, dragVelocityRatio = 1f, padPx = pad)

        assertTrue(held.widthPx > resting.widthPx)
        assertTrue(held.heightPx > resting.heightPx)
        assertTrue(dragging.widthPx > held.widthPx)

        // Extreme out-of-range slot fractions must clamp strictly inside the bar.
        for (slot in listOf(-2f, -0.5f, 0f, 1.5f, 3f, 5f)) {
            val g = computeDropletGeometry(slotW, barH, slot, 4, swell = 1f, dragVelocityRatio = 1f, padPx = pad)
            assertTrue("leftPx=${g.leftPx} must be >= edgePad", g.leftPx >= pad * 0.4f - 0.01f)
            assertTrue("right=${g.leftPx + g.widthPx} must fit in bar=$totalW", g.leftPx + g.widthPx <= totalW - pad * 0.4f + 0.01f)
            assertTrue(g.topPx >= 1f)
            assertTrue(g.topPx + g.heightPx <= barH)
        }
    }

    @Test
    fun stress_10000_iterations_optics_and_droplet_no_nans() {
        for (i in 0 until 10_000) {
            val opt = computeBoundedGlassOptics(
                widthPx = if (i % 50 == 0) Float.NaN else (40f + (i % 1200)),
                heightPx = if (i % 70 == 0) Float.POSITIVE_INFINITY else (24f + (i % 300)),
                innerHeightPx = (i % 100).toFloat(),
                dispersion = (i % 10) * 0.4f,
                cornerDispersion = (i % 5) * 0.2f,
                magnify = 0.5f + (i % 10) * 0.2f,
            )
            assertTrue(opt.maxSafeShiftPx.isFinite() && opt.maxSafeShiftPx in 0f..22f)
            assertTrue(opt.clampedMagnify.isFinite() && opt.clampedMagnify in 1.0f..1.055f)
            assertTrue(opt.clampedDispersionScale.isFinite() && opt.clampedDispersionScale in 0f..0.16f)

            val geom = computeDropletGeometry(
                slotWidthPx = if (i % 40 == 0) Float.NaN else 200f,
                barHeightPx = 180f,
                slotFraction = (i % 600) / 100f - 1f,
                slotCount = 4,
                swell = (i % 11) / 10f,
                dragVelocityRatio = (i % 9) / 8f,
                padPx = 16f,
            )
            assertTrue(geom.leftPx.isFinite() && geom.topPx.isFinite())
            assertTrue(geom.widthPx.isFinite() && geom.widthPx > 0f)
            assertTrue(geom.heightPx.isFinite() && geom.heightPx > 0f)
        }
    }
}
