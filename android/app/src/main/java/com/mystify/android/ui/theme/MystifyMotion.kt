package com.mystify.android.ui.theme

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import kotlin.math.PI

/**
 * Spring physics matching upstream `vendor/rust-glass/src/animation.rs`.
 *
 * Conversion from SwiftUI-style `(response, damping)` to Compose `SpringSpec`:
 * `stiffness = (2π / response)²`.
 */
object MystifySprings {
    fun stiffnessForResponse(responseSeconds: Float): Float {
        val omega = (2.0 * PI) / responseSeconds.coerceAtLeast(0.01f)
        return (omega * omega).toFloat()
    }

    /** Fast, no overshoot. For color and opacity. */
    val SnapResponse = 0.22f
    val SnapDamping = 1.0f

    /** Default for position and size. */
    val SmoothResponse = 0.38f
    val SmoothDamping = 0.86f

    /** Lifts, presses, and stretches. */
    val PressResponse = 0.36f
    val PressDamping = 0.62f

    /** Menus, sheets, and playful reveals. */
    val BouncyResponse = 0.48f
    val BouncyDamping = 0.68f

    /** Critically-damped organic liquid water-droplet morph and tab settle. */
    val DropletResponse = 0.34f
    val DropletDamping = 0.90f

    fun <T> snap(): SpringSpec<T> = spring(
        dampingRatio = SnapDamping,
        stiffness = stiffnessForResponse(SnapResponse),
    )

    fun <T> smooth(): SpringSpec<T> = spring(
        dampingRatio = SmoothDamping,
        stiffness = stiffnessForResponse(SmoothResponse),
    )

    fun <T> press(): SpringSpec<T> = spring(
        dampingRatio = PressDamping,
        stiffness = stiffnessForResponse(PressResponse),
    )

    fun <T> bouncy(): SpringSpec<T> = spring(
        dampingRatio = BouncyDamping,
        stiffness = stiffnessForResponse(BouncyResponse),
    )

    fun <T> droplet(): SpringSpec<T> = spring(
        dampingRatio = DropletDamping,
        stiffness = stiffnessForResponse(DropletResponse),
    )
}
