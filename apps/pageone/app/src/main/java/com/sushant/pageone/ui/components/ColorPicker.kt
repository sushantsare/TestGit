@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sushant.pageone.ui.components

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sushant.pageone.ui.theme.Ic

/** The last few colours picked with the colour picker (2.0.2): they stay in the pen and highlighter trays. */
object CustomColors {
    private fun sp(c: Context) = c.getSharedPreferences("pageone_colors", Context.MODE_PRIVATE)
    fun recent(c: Context, key: String): List<Int> = sp(c).getString(key, "")!!.split(',').mapNotNull { it.toLongOrNull()?.toInt() }
    fun add(c: Context, key: String, color: Int) {
        val l = (listOf(color) + recent(c, key).filter { it != color }).take(5)
        sp(c).edit().putString(key, l.joinToString(",") { (it.toLong() and 0xFFFFFFFFL).toString() }).apply()
    }
}

/**
 * A row of colour circles: the fixed colours, the last custom ones, and a "+" that opens the colour picker.
 * [key] separates the pen's custom colours from the highlighter's. The selected circle gets a ring.
 */
@Composable
fun ColorTray(fixed: List<Int>, selected: Int, key: String, onPick: (Int) -> Unit, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 34.dp, tagPrefix: String = "color") {
    val ctx = LocalContext.current
    var recent by remember(key) { mutableStateOf(CustomColors.recent(ctx, key)) }
    var picking by remember { mutableStateOf(false) }
    val all = fixed + recent.filter { it !in fixed }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        all.forEachIndexed { i, c ->
            val on = (c or 0xFF000000.toInt()) == (selected or 0xFF000000.toInt())
            Box(Modifier.size(size).clip(CircleShape).background(Color(c or 0xFF000000.toInt()))
                .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .clickable { onPick(c) }.testTag("${tagPrefix}_$i").semantics { contentDescription = "Colour ${i + 1}" + if (on) ", selected" else "" })
        }
        Box(Modifier.size(size).clip(CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).clickable { picking = true }.testTag("${tagPrefix}_custom"),
            contentAlignment = Alignment.Center) { Icon(Ic.Add, "Pick any colour", Modifier.size(20.dp)) }
    }
    if (picking) ColorPickerDialog(selected, onDismiss = { picking = false }) { c ->
        picking = false; CustomColors.add(ctx, key, c); recent = CustomColors.recent(ctx, key); onPick(c)
    }
}

/** Pick any colour: a saturation/brightness square, a hue strip and a hex box. */
@Composable
fun ColorPickerDialog(initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial or 0xFF000000.toInt(), it) } }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var sat by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    val color = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
    var hex by remember(color) { mutableStateOf("%06X".format(color and 0xFFFFFF)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick a colour") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // saturation (left → right) × brightness (top → bottom)
                Box(Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp)).testTag("picker_square")
                    .pointerInput(Unit) {
                        fun set(o: Offset) { sat = (o.x / size.width).coerceIn(0f, 1f); value = 1f - (o.y / size.height).coerceIn(0f, 1f) }
                        detectTapGestures { set(it) }
                    }
                    .pointerInput(Unit) {
                        fun set(o: Offset) { sat = (o.x / size.width).coerceIn(0f, 1f); value = 1f - (o.y / size.height).coerceIn(0f, 1f) }
                        detectDragGestures(onDragStart = { set(it) }) { ch, _ -> ch.consume(); set(ch.position) }
                    }) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Brush.horizontalGradient(listOf(Color.White, Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f))))))
                        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        val c = Offset(sat * size.width, (1f - value) * size.height)
                        drawCircle(Color.White, 11.dp.toPx(), c, style = Stroke(3.dp.toPx()))
                        drawCircle(Color.Black.copy(alpha = 0.4f), 12.5.dp.toPx(), c, style = Stroke(1.dp.toPx()))
                    }
                }
                // hue strip
                val rainbow = remember { (0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f, 1f, 1f))) } }
                Box(Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(14.dp)).testTag("picker_hue")
                    .pointerInput(Unit) { detectTapGestures { hue = (it.x / size.width).coerceIn(0f, 1f) * 360f } }
                    .pointerInput(Unit) { detectDragGestures(onDragStart = { hue = (it.x / size.width).coerceIn(0f, 1f) * 360f }) { ch, _ -> ch.consume(); hue = (ch.position.x / size.width).coerceIn(0f, 1f) * 360f } }) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Brush.horizontalGradient(rainbow))
                        val x = hue / 360f * size.width
                        drawCircle(Color.White, size.height / 2 - 2.dp.toPx(), Offset(x, size.height / 2), style = Stroke(3.dp.toPx()))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(Color(color)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                    OutlinedTextField(hex, { t ->
                        hex = t.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                        if (hex.length == 6) { val hsv = FloatArray(3); android.graphics.Color.colorToHSV(0xFF000000.toInt() or hex.toInt(16), hsv); hue = hsv[0]; sat = hsv[1]; value = hsv[2] }
                    }, prefix = { Text("#") }, singleLine = true, label = { Text("Hex") }, modifier = Modifier.weight(1f).testTag("picker_hex"))
                }
            }
        },
        confirmButton = { Button(shapes = ButtonDefaults.shapes(), onClick = { onPick(color) }, modifier = Modifier.testTag("picker_done")) { Text("Use colour") } },
        dismissButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = onDismiss) { Text("Cancel") } },
    )
}
