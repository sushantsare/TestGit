@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.gymone.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.sushant.gymone.R
import com.sushant.gymone.ui.theme.AppMotion
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.LocalAppColors
import com.sushant.gymone.ui.theme.rememberReducedMotion

/** Fewest to most sides, all five or more; the last page is a circle with a tick (his rule). */
fun shapeForStep(step: Int, steps: Int): RoundedPolygon = if (step >= steps) MaterialShapes.Circle else when (step) {
    1 -> MaterialShapes.Pentagon
    2 -> MaterialShapes.Cookie6Sided
    3 -> MaterialShapes.Cookie7Sided
    else -> MaterialShapes.Sunny
}

class MorphShape(private val morph: Morph, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val cubics = morph.asCubics(progress)
        if (cubics.isNotEmpty()) {
            path.moveTo(cubics.first().anchor0X, cubics.first().anchor0Y)
            cubics.forEach { c -> path.cubicTo(c.control0X, c.control0Y, c.control1X, c.control1Y, c.anchor1X, c.anchor1Y) }
            path.close()
        }
        val b = path.getBounds()
        val m = Matrix()
        val s = minOf(size.width / b.width, size.height / b.height)
        m.translate(size.width / 2f, size.height / 2f)
        m.scale(s, s)
        m.translate(-b.center.x, -b.center.y)
        path.transform(m)
        return Outline.Generic(path)
    }
}

/** The big quiet flower behind the body on graphite areas, and the app icon's own shape (8 lobes). */
@Composable
fun rememberFlower(lobes: Int = 9): Shape = remember(lobes) { if (lobes == 8) IconFlower else MaterialShapes.Cookie9Sided.let { MorphShape(Morph(it, it), 0f) } }

/** The same curve as the launcher icon: a circle whose edge waves in and out eight times. */
private object IconFlower : Shape {
    private const val POINTS = 240
    private const val WAVE = 0.056
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = minOf(size.width, size.height) / 2.0
        val p = Path()
        for (i in 0 until POINTS) {
            val a = 2 * Math.PI * i / POINTS
            val d = r * (1 + WAVE * kotlin.math.cos(8 * a)) / (1 + WAVE)
            val x = (size.width / 2 + d * kotlin.math.sin(a)).toFloat()
            val y = (size.height / 2 - d * kotlin.math.cos(a)).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        return Outline.Generic(p)
    }
}

private class Prev(var value: Int)

@Composable
fun ShapeMorphNextButton(step: Int, steps: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    val c = LocalAppColors.current
    val last = step >= steps
    val prev = remember { Prev(step) }
    val morph = remember(step) { Morph(shapeForStep(prev.value, steps), shapeForStep(step, steps)) }
    val progress = remember(step) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(step) {
        prev.value = step
        if (!reduced) progress.animateTo(1f, AppMotion.morph())
    }
    val turn by animateFloatAsState(if (reduced) 0f else step * 360f, AppMotion.turn(), label = "turn")
    Box(
        modifier.size(Dimens.nextShape).rotate(turn).clip(MorphShape(morph, progress.value)).background(c.big)
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }.testTag("setup_next"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(if (last) R.drawable.ic_check else R.drawable.ic_arrow_forward), null, Modifier.rotate(-turn).size(Dimens.iconLarge), tint = c.onBig)
    }
}
