@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.saveone.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.sushant.saveone.ui.theme.AppMotion

/** One haptics map for the whole app (android-ui-designer §18). No VIBRATE permission needed. */
class Haptics(private val view: View) {
    fun tick() = view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK)
    fun longPress() = view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    fun confirm() = view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
    fun reject() = view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
    fun threshold() = view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE else HapticFeedbackConstants.CLOCK_TICK)
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}

/**
 * A Material 3 Expressive shape (MaterialShapes), or a smooth morph between two of them, as a Compose Shape.
 * The polygons are normalised to a unit square and scaled to the component's size.
 */
class PolygonMorphShape(private val morph: Morph, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        var first = true
        for (c in morph.asCubics(progress.coerceIn(0f, 1f))) {
            if (first) { path.moveTo(c.anchor0X * size.width, c.anchor0Y * size.height); first = false }
            path.cubicTo(c.control0X * size.width, c.control0Y * size.height, c.control1X * size.width, c.control1Y * size.height,
                c.anchor1X * size.width, c.anchor1Y * size.height)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/** Glides from the previous [target] polygon to the new one whenever [target] changes; returns this frame's shape. */
@Composable
fun rememberMorphingShape(target: RoundedPolygon): Shape {
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    val prog = remember { Animatable(1f) }
    val morph = remember(from, to) { Morph(from.normalized(), to.normalized()) }
    LaunchedEffect(target) {
        if (target !== to) {
            from = to; to = target
            prog.snapTo(0f)
            prog.animateTo(1f, AppMotion.morph())
        }
    }
    return PolygonMorphShape(morph, prog.value)
}

/**
 * Repost: a dotted status ring with an up arrow ("post to my status"), so it never looks like Loop's arrows
 * (Repost icon option A, Dec 2026).
 */
val RepostIcon: ImageVector by lazy {
    val ring = listOf(
        "M12 2.5a9.5 9.5 0 0 1 4.2 1", "M19.2 6a9.5 9.5 0 0 1 2.2 5", "M21.3 14a9.5 9.5 0 0 1-2.4 4.6",
        "M16.2 20.4a9.5 9.5 0 0 1-8.4 0", "M5.1 18.6A9.5 9.5 0 0 1 2.6 13", "M2.7 10a9.5 9.5 0 0 1 2.5-4.9",
        "M8.2 3.3A9.5 9.5 0 0 1 10 2.7", "M12 16.5v-9M8.5 11 12 7.5 15.5 11",
    )
    ImageVector.Builder("Repost", 24.dp, 24.dp, 24f, 24f).apply {
        ring.forEach { d ->
            addPath(
                PathParser().parsePathString(d).toNodes(), fill = null, stroke = SolidColor(androidx.compose.ui.graphics.Color.Black),
                strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()
}
