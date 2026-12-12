package com.sushant.vocabone.ui.theme

import android.provider.Settings
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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

/** Tier 1 — every route change incl. predictive back (same fade for predictivePop*). */
object AppNavTransitions {
    private const val FADE_MS = 250
    private const val FADE_DELAY_MS = 50
    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition =
        { fadeIn(tween(FADE_MS, delayMillis = FADE_DELAY_MS, easing = LinearEasing)) }
    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition =
        { fadeOut(tween(FADE_MS, easing = LinearEasing)) }
    val instantEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = { EnterTransition.None }
    val instantExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = { ExitTransition.None }
}

/** Tier 2 — finger-driven: sheets, flashcard swipe, A–Z scrubber, snackbar swipe. */
object AppGestureSpecs {
    fun <T> settle(): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
}

/** Flashcard flip (only named effect without a MotionScheme token). */
object AppEffects {
    const val FLIP_MS = 320
    const val SETUP_MORPH_MS = 450   // setup-guide next button morph + 360° turn
}

@Composable
fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}
