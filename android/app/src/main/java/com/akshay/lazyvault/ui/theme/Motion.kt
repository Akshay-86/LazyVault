package com.akshay.lazyvault.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset

/**
 * Material 3 Expressive (M3E) spring physics and ambient motion tokens.
 * Spatial springs carry subtle overshoot (dampingRatio ~0.68-0.75) for tactile morphing;
 * Effects springs are critically damped with zero overshoot for opacity and color transitions.
 */
object M3Motion {
    fun <T> spatialFast(): SpringSpec<T> = spring(
        dampingRatio = 0.72f,
        stiffness = 700f,
    )

    fun <T> spatialDefault(): SpringSpec<T> = spring(
        dampingRatio = 0.70f,
        stiffness = 420f,
    )

    fun <T> spatialSlow(): SpringSpec<T> = spring(
        dampingRatio = 0.74f,
        stiffness = 240f,
    )

    fun <T> effectsFast(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 1200f,
    )

    fun <T> effectsDefault(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 600f,
    )

    // Pre-typed convenience specs
    val SpatialFast: SpringSpec<Float> = spatialFast()
    val SpatialDefault: SpringSpec<Float> = spatialDefault()
    val SpatialSlow: SpringSpec<Float> = spatialSlow()
    val SpatialFastDp: SpringSpec<Dp> = spatialFast()
    val SpatialDefaultDp: SpringSpec<Dp> = spatialDefault()
    val SpatialDefaultIntOffset: SpringSpec<IntOffset> = spatialDefault()
    val EffectsFast: SpringSpec<Float> = effectsFast()
    val EffectsDefault: SpringSpec<Float> = effectsDefault()
    val EffectsColor: SpringSpec<Color> = effectsDefault()
}

/**
 * Smooth continuous drift phase [0f..1f] for living ambient background accents.
 */
@Composable
fun rememberAmbientDriftProgress(
    durationMillis: Int = 9500,
    label: String = "ambientDrift",
): State<Float> {
    val transition = rememberInfiniteTransition(label = label)
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "${label}Progress",
    )
}

/**
 * Continuous gentle rotation angle [0f..360f] for ambient scalloped badges.
 */
@Composable
fun rememberAmbientSpinAngle(
    durationMillis: Int = 24000,
    label: String = "ambientSpin",
): State<Float> {
    val transition = rememberInfiniteTransition(label = label)
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "${label}Angle",
    )
}

/**
 * Soft breathing scale factor for active organic hero badges.
 */
@Composable
fun rememberAmbientPulseScale(
    minScale: Float = 1.0f,
    maxScale: Float = 1.055f,
    durationMillis: Int = 2600,
    label: String = "ambientPulse",
): State<Float> {
    val transition = rememberInfiniteTransition(label = label)
    return transition.animateFloat(
        initialValue = minScale,
        targetValue = maxScale,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "${label}Scale",
    )
}

/**
 * Subtle alpha pulse for live connection status indicator dots.
 */
@Composable
fun rememberLiveDotAlpha(
    minAlpha: Float = 0.4f,
    maxAlpha: Float = 1.0f,
    durationMillis: Int = 1600,
    label: String = "liveDot",
): State<Float> {
    val transition = rememberInfiniteTransition(label = label)
    return transition.animateFloat(
        initialValue = minAlpha,
        targetValue = maxAlpha,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "${label}Alpha",
    )
}
