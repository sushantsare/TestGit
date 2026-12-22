package com.sushant.gymone.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(32.dp),
)

/** Grouped lists: 28 dp outside, 6 dp between rows. */
object GroupShapes {
    val first = RoundedCornerShape(28.dp, 28.dp, 6.dp, 6.dp)
    val middle = RoundedCornerShape(6.dp)
    val last = RoundedCornerShape(6.dp, 6.dp, 28.dp, 28.dp)
    val single = RoundedCornerShape(28.dp)
}

object HeroShapes {
    val today = RoundedCornerShape(bottomStart = 48.dp, bottomEnd = 48.dp)
    val workout = RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp)
    val card = RoundedCornerShape(36.dp)
}

/** Buttons get a tighter corner while pressed (Material 3 Expressive). */
object ButtonShapes {
    val big = RoundedCornerShape(28.dp)
    val bigPressed = RoundedCornerShape(16.dp)
    val normal = RoundedCornerShape(24.dp)
    val normalPressed = RoundedCornerShape(12.dp)
    val small = RoundedCornerShape(16.dp)
    val smallPressed = RoundedCornerShape(8.dp)
}
