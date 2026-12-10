package com.sushant.pageone.ui.theme

import android.provider.Settings
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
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

/**
 * The only file with motion numbers. Three tiers (design §19):
 *  1 Route  — every NavHost change, back button and back swipe: one overlapping linear fade.
 *  2 Gesture — anything the finger drives: settle with no bounce.
 *  3 Component — MaterialTheme.motionScheme (expressive springs) by token name.
 */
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

/** Tier 2: drags, swipes, sheets. Quick, no bounce. */
object AppGestureSpecs {
    fun <T> settle(): SpringSpec<T> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
}

/** Named one-off specs that have no MotionScheme token. */
object AppMotion {
    /** Setup guide pages: shared X axis, a short 30dp slide with a fade. */
    const val SETUP_SLIDE_DP = 30
    /** Scrollbar + page pill stay this long after scrolling stops. */
    const val SCROLLER_LINGER_MS = 1500L
    /** A newly found PDF keeps its tint this long, then fades to normal. */
    const val NEW_TINT_MS = 3000L
    /** Pull-to-refresh indicator stays at least this long so a quick check doesn't flicker. */
    const val REFRESH_MIN_MS = 600L
    /** "Opened from WhatsApp" hint stays this long. */
    const val SOURCE_HINT_MS = 6000L
    fun <T> tintFade(): FiniteAnimationSpec<T> = tween(700)
    fun <T> pageZoom(): FiniteAnimationSpec<T> = tween(260)
}

object Easings {
    val emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}

@Composable
fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}
