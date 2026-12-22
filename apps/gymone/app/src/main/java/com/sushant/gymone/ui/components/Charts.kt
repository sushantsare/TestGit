package com.sushant.gymone.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.sushant.gymone.data.Logic
import com.sushant.gymone.ui.theme.Dimens
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val short = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

/** Pure: the values where the horizontal lines go (2 to 4 round numbers around the data). */
fun gridValues(min: Double, max: Double): List<Double> {
    if (max - min < 0.01) return listOf(min)
    val raw = (max - min) / 2
    val step = listOf(0.5, 1.0, 2.5, 5.0, 10.0, 20.0, 25.0, 50.0, 100.0).firstOrNull { it >= raw } ?: raw
    val from = Math.floor(min / step) * step
    return generateSequence(from) { it + step }.takeWhile { it < max + step - 0.001 }.toList()
}

/** A line over real dates (gaps in time stay gaps), with an optional dashed goal line. */
@Composable
fun LineChart(points: List<Pair<Long, Double>>, modifier: Modifier = Modifier, height: Dp = Dimens.chart, goal: Double? = null, grid: Boolean = true, unit: String = "kg") {
    if (points.isEmpty()) return
    val tm = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val line = MaterialTheme.colorScheme.primary
    val faint = MaterialTheme.colorScheme.outlineVariant
    val desc = "Graph from ${Logic.num(points.first().second)} to ${Logic.num(points.last().second)} $unit" + (goal?.let { ", goal ${Logic.num(it)} $unit" } ?: "")
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = desc }) {
        val values = points.map { it.second } + listOfNotNull(goal)
        val lines = if (grid) gridValues(values.min(), values.max()) else emptyList()
        val lo = minOf(values.min(), lines.minOrNull() ?: values.min())
        val hi = maxOf(values.max(), lines.maxOrNull() ?: values.max())
        val texts = lines.map { tm.measure(Logic.num(it), label) }
        val dot = Dimens.chartDot.toPx()
        val left = (texts.maxOfOrNull { it.size.width } ?: 0) + if (grid) dot * 2 else dot
        val dateH = tm.measure("1 Dec", label).size.height
        val bottom = size.height - dateH - dot
        val top = dot * 1.5f
        val right = size.width - dot
        fun y(v: Double) = if (hi - lo < 0.01) (top + bottom) / 2 else (bottom - (v - lo) / (hi - lo) * (bottom - top)).toFloat()
        val d0 = points.first().first
        val d1 = points.last().first
        fun x(d: Long) = if (d1 == d0) (left + right) / 2 else left + (d - d0).toFloat() / (d1 - d0) * (right - left)
        lines.forEachIndexed { i, v ->
            drawLine(faint, Offset(left, y(v)), Offset(right, y(v)), Dimens.line.toPx())
            drawText(texts[i], topLeft = Offset(0f, y(v) - texts[i].size.height / 2f))
        }
        if (goal != null) {
            val w = Dimens.sliderHandle.toPx() / 2
            drawLine(line, Offset(left, y(goal)), Offset(right, y(goal)), w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 3, w * 3)))
        }
        val path = Path()
        points.forEachIndexed { i, (d, v) -> if (i == 0) path.moveTo(x(d), y(v)) else path.lineTo(x(d), y(v)) }
        drawPath(path, line, style = Stroke(Dimens.chartLine.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(line, dot, Offset(x(d1), y(points.last().second)))
        val a = tm.measure(LocalDate.ofEpochDay(d0).format(short), label)
        val b = tm.measure(LocalDate.ofEpochDay(d1).format(short), label)
        val ty = size.height - dateH
        if (d1 == d0) {
            drawText(b, topLeft = Offset((left + right - b.size.width) / 2, ty))
        } else {
            drawText(a, topLeft = Offset(left, ty))
            drawText(b, topLeft = Offset(size.width - b.size.width, ty))
        }
    }
}
