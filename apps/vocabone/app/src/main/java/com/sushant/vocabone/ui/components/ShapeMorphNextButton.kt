@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.vocabone.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.sushant.vocabone.ui.theme.AppEffects
import com.sushant.vocabone.ui.theme.LocalSpacing
import com.sushant.vocabone.ui.theme.rememberReducedMotion

/**
 * Setup-guide Next button (his rule, Dec 2026): ONE MaterialShapes shape that morphs into the next shape on every
 * page, ordered from fewest to most sides (all ≥ 5), a full 360° turn per step (reversed on Back), chevron
 * upright, and a Circle with a tick on the last page.
 */
private fun stepShapes(): List<RoundedPolygon> = listOf(
    MaterialShapes.Pentagon, MaterialShapes.Cookie6Sided, MaterialShapes.Cookie7Sided,
    MaterialShapes.Sunny, MaterialShapes.Cookie9Sided, MaterialShapes.SoftBurst, MaterialShapes.Cookie12Sided,
)

fun shapeForStep(step: Int, steps: Int): RoundedPolygon {
    if (step >= steps) return MaterialShapes.Circle
    val list = stepShapes()
    return list[(step - 1).coerceIn(0, list.lastIndex)]
}

/** Draws a [Morph] at [progress], normalised to the layout size. */
internal class MorphShape(private val morph: Morph, private val progress: Float) : Shape {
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

/** A static MaterialShapes polygon as a Compose shape (empty-state badge). */
fun polygonShape(p: RoundedPolygon): Shape = MorphShape(Morph(p, p), 0f)

@Composable
fun ShapeMorphNextButton(step: Int, steps: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    val last = step >= steps
    // the morph runs from the previous step's shape to this step's shape
    val prev = remember { mutableIntHolder(step) }
    val from = shapeForStep(prev.value, steps)
    val to = shapeForStep(step, steps)
    val morph = remember(prev.value, step) { Morph(from, to) }
    val progress = remember(step) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(step) {
        if (!reduced) progress.animateTo(1f, AppEffects.morph())
        prev.value = step
    }
    val turn by animateFloatAsState(if (reduced) 0f else step * 360f, AppEffects.morph(), label = "turn")
    Box(
        modifier.size(LocalSpacing.current.nextShape)
            .rotate(turn)
            .clip(MorphShape(morph, progress.value))
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .testTag("setup_next"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (last) Icons.Outlined.Check else Icons.AutoMirrored.Outlined.KeyboardArrowRight, null,
            tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.rotate(-turn).size(LocalSpacing.current.xxl),
        )
    }
}

private class IntHolder(var value: Int)
private fun mutableIntHolder(v: Int) = IntHolder(v)
