package com.sushant.saveone.ui.theme

import android.provider.Settings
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/* The 3-tier motion hierarchy (android-ui-designer §19). This is the ONLY file allowed to hold
 * durations, easing curves or spring numbers; screens use these names. */

/** Tier 1: every screen change (tabs, opening a screen, back button, back swipe): an overlapping linear fade. */
object AppNavTransitions {
    private const val FADE_MS = 250
    private const val FADE_DELAY_MS = 50
    fun <T> screenFade(): FiniteAnimationSpec<T> = tween(FADE_MS, easing = LinearEasing)
    val enter: EnterTransition get() = fadeIn(tween(FADE_MS, delayMillis = FADE_DELAY_MS, easing = LinearEasing))
    val exit: ExitTransition get() = fadeOut(tween(FADE_MS, easing = LinearEasing))
    /** The viewer opening over the grid. */
    val viewerEnter: EnterTransition get() = fadeIn(tween(180)) + scaleIn(tween(220, easing = FastOutSlowInEasing), initialScale = 0.96f)
    val viewerExit: ExitTransition get() = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.98f)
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
    const val INTRO_HOLD_MS = 450L
    fun <T> stepIn(): FiniteAnimationSpec<T> = tween(320, easing = FastOutSlowInEasing)
    fun <T> stepOut(): FiniteAnimationSpec<T> = tween(220)
    fun <T> morph(): FiniteAnimationSpec<T> = tween(420, easing = FastOutSlowInEasing)
    fun <T> turn(): FiniteAnimationSpec<T> = tween(700, easing = FastOutSlowInEasing)
    fun <T> pop(): FiniteAnimationSpec<T> = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
    fun <T> select(): FiniteAnimationSpec<T> = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
    fun <T> float(): FiniteAnimationSpec<T> = tween(2400, easing = FastOutSlowInEasing)
    fun <T> quick(): FiniteAnimationSpec<T> = tween(150)
    val barEnter: EnterTransition get() = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200))
    val barExit: ExitTransition get() = slideOutVertically(tween(200)) { it } + fadeOut(tween(160))
    val popIn: EnterTransition get() = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) + fadeIn(tween(150))
    val popOut: ExitTransition get() = scaleOut(tween(150)) + fadeOut(tween(150))
    /** Pull to refresh keeps the indicator at least this long, so it never flickers. */
    const val REFRESH_MIN_MS = 600L
    /** How often the Statuses list looks for new files while it is on screen. */
    const val WATCH_MS = 3_000L
}

/** "Remove animations" (animator scale 0): screens switch instantly and decorative motion is skipped. */
@Composable
fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}
