package com.androidworkspace.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * Spring physics parameters and easing curves honoring Material 3 Expressive guidelines.
 * Spatial springs move position/size/shape; effects springs animate color and alpha without overshoot.
 */
object AgyMotion {
    // Standard Material Design 3 Expressive easing curves (retained for compatibility)
    val EmphasizedEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

    // Calibrated M3 Expressive spatial & effects tokens
    private val QuickBounce = spring<Float>(
        dampingRatio = 0.65f,
        stiffness = 800f
    )

    private val CardMorph = spring<Float>(
        dampingRatio = 0.80f,
        stiffness = 380f
    )

    private val CardMorphIntSize = spring<IntSize>(
        dampingRatio = 0.80f,
        stiffness = 380f
    )

    private val EmphasizedMorph = spring<IntSize>(
        dampingRatio = 0.80f,
        stiffness = 200f
    )

    private val ButtonSquish = spring<Float>(
        dampingRatio = 0.60f,
        stiffness = 800f
    )

    // Effects springs: critically damped (no overshoot) for opacity and color
    private val SubtleFadeSpec = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 1600f
    )

    private val SlideSpec = spring<IntOffset>(
        dampingRatio = 0.80f,
        stiffness = 380f
    )

    fun <T> spatialFastSpec(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = 0.6f, stiffness = 800f)

    fun <T> spatialDefaultSpec(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = 0.8f, stiffness = 380f)

    fun <T> spatialSlowSpec(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = 0.8f, stiffness = 200f)

    fun <T> effectsFastSpec(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 3800f)

    fun <T> effectsDefaultSpec(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1600f)

    fun <T> effectsSlowSpec(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f)

    fun <T> specOrSnap(spec: FiniteAnimationSpec<T>, reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spec

    @Composable
    fun <T> spatialFast(): FiniteAnimationSpec<T> =
        spatialFastSpec(LocalReducedMotion.current)

    @Composable
    fun <T> spatialDefault(): FiniteAnimationSpec<T> =
        spatialDefaultSpec(LocalReducedMotion.current)

    @Composable
    fun <T> spatialSlow(): FiniteAnimationSpec<T> =
        spatialSlowSpec(LocalReducedMotion.current)

    @Composable
    fun <T> effectsFast(): FiniteAnimationSpec<T> =
        effectsFastSpec(LocalReducedMotion.current)

    @Composable
    fun <T> effectsDefault(): FiniteAnimationSpec<T> =
        effectsDefaultSpec(LocalReducedMotion.current)

    @Composable
    fun <T> effectsSlow(): FiniteAnimationSpec<T> =
        effectsSlowSpec(LocalReducedMotion.current)

    @Composable
    fun quickBounce(): FiniteAnimationSpec<Float> =
        specOrSnap(QuickBounce, LocalReducedMotion.current)

    @Composable
    fun cardMorph(): FiniteAnimationSpec<Float> =
        specOrSnap(CardMorph, LocalReducedMotion.current)

    @Composable
    fun cardMorphIntSize(): FiniteAnimationSpec<IntSize> =
        specOrSnap(CardMorphIntSize, LocalReducedMotion.current)

    @Composable
    fun emphasizedMorph(): FiniteAnimationSpec<IntSize> =
        specOrSnap(EmphasizedMorph, LocalReducedMotion.current)

    @Composable
    fun buttonSquish(): FiniteAnimationSpec<Float> =
        specOrSnap(ButtonSquish, LocalReducedMotion.current)

    @Composable
    fun subtleFadeSpec(): FiniteAnimationSpec<Float> =
        specOrSnap(SubtleFadeSpec, LocalReducedMotion.current)

    @Composable
    fun slideSpec(): FiniteAnimationSpec<IntOffset> =
        specOrSnap(SlideSpec, LocalReducedMotion.current)
}
