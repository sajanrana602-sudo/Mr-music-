package com.mrmusic.player.ui.theme

import androidx.compose.animation.core.spring

/** iOS-calibrated spring tokens for a smooth, bouncy feel (inspired by Mochy, implemented here from scratch). */
object Motion {
    fun <T> smooth(dampingRatio: Float = 0.92f, stiffness: Float = 340f) =
        spring<T>(dampingRatio = dampingRatio, stiffness = stiffness)

    val Press = smooth<Float>(dampingRatio = 0.62f, stiffness = 420f)
    val Screen = smooth<Float>(dampingRatio = 0.94f, stiffness = 300f)
}
