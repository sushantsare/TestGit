package com.sushant.omr.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(28.dp),
)

/** Grouped lists: big outer corners, small inner corners. */
object GroupShapes {
    private val first = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    private val middle = RoundedCornerShape(4.dp)
    private val last = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
    private val single = RoundedCornerShape(20.dp)
    fun at(i: Int, count: Int) = when {
        count == 1 -> single
        i == 0 -> first
        i == count - 1 -> last
        else -> middle
    }
}

object SheetShapes {
    val card = RoundedCornerShape(24.dp)
    val panel = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val row = RoundedCornerShape(16.dp)
    val key = RoundedCornerShape(22.dp)
    val keyPressed = RoundedCornerShape(12.dp)
    val option = RoundedCornerShape(20.dp)
    val optionOn = RoundedCornerShape(28.dp)
    val pressed = RoundedCornerShape(16.dp)
    val toolbar = RoundedCornerShape(32.dp)
}
