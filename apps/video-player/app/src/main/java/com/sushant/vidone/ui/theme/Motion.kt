package com.sushant.vidone.ui.theme

import android.provider.Settings
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavBackStackEntry

/* The 3-tier motion hierarchy (android-ui-designer §19). This is the ONLY file allowed to hold
 * durations, easing curves or spring numbers; screens use these names. */

/** Tier 1: every route change (tabs, opening a screen, back button, predictive back swipe).
 *  Overlapping linear fade, so a held back swipe always shows the two screens blending, never a blank one. */
object AppNavTransitions {
    private const val FADE_MS = 250
    private const val FADE_DELAY_MS = 50
    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition =
        { fadeIn(tween(FADE_MS, delayMillis = FADE_DELAY_MS, easing = LinearEasing)) }
    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition =
        { fadeOut(tween(FADE_MS, easing = LinearEasing)) }
    val enterNone: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = { EnterTransition.None }
    val exitNone: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = { ExitTransition.None }
}

/** Tier 2: anything the finger drives (sheets, drags, swipes, carousels). Quick, no bounce. */
object AppGestureSpecs {
    fun <T> settle(): SpringSpec<T> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
}

/** Named one-off specs for the first-launch animation and small effects that have no MotionScheme token. */
object AppMotion {
    fun <T> introDraw(): FiniteAnimationSpec<T> = tween(900, easing = FastOutSlowInEasing)
    fun <T> introPop(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow)
    fun <T> introOut(): FiniteAnimationSpec<T> = tween(320)
    const val INTRO_HOLD_MS = 350L
    fun <T> stepIn(): FiniteAnimationSpec<T> = tween(320, easing = FastOutSlowInEasing)
    fun <T> stepOut(): FiniteAnimationSpec<T> = tween(220)
    fun <T> morph(): FiniteAnimationSpec<T> = tween(380)
    fun <T> turn(): FiniteAnimationSpec<T> = tween(420, easing = FastOutSlowInEasing)
    fun <T> celebrate(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow)
}

/** "Remove animations" (animator scale 0): routes switch instantly and decorative motion is skipped. */
@Composable
fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/** Player chrome: controls fade, side/bottom panels slide (tier 3 one-offs with no MotionScheme token). */
object PlayerMotion {
    fun <T> show(): FiniteAnimationSpec<T> = tween(150)
    fun <T> hide(): FiniteAnimationSpec<T> = tween(200)

    /** How long the "Press back again to exit" pill waits for the second Back press. */
    const val EXIT_WINDOW_MS = 2000L

    /** The player is shut down this long after you leave it, so the slow shutdown never holds up the screen. */
    const val RELEASE_DELAY_MS = 600L
    fun <T> slideIn(): FiniteAnimationSpec<T> = tween(250)
    fun <T> slideOut(): FiniteAnimationSpec<T> = tween(200)
}

/**
 * Floating buttons appear and leave softly (android-ui-designer §19, Dec 2026): grow from 60 % with a fade on a
 * decelerate curve, leave faster on an accelerate curve; the shadow scales and fades with the button.
 * A button whose condition flips within [SETTLE_MS] keeps its current state (no flicker).
 */
object FabMotion {
    const val FROM_SCALE = 0.6f
    const val SETTLE_MS = 300L
    fun <T> enter(): FiniteAnimationSpec<T> = tween(250, easing = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f))
    fun <T> exit(): FiniteAnimationSpec<T> = tween(180, easing = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f))
}

/** Up next card in the player and the timeline preview bubble. */
object UpNextMotion {
    fun <T> show(): FiniteAnimationSpec<T> = tween(250, easing = FastOutSlowInEasing)
    fun <T> hide(): FiniteAnimationSpec<T> = tween(180)
}
