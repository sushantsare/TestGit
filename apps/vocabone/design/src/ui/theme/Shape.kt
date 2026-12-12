package com.sushant.vocabone.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),   // syn/ant chips
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),      // FAB 20, grouped list ends
    large = RoundedCornerShape(24.dp),       // meaning cards, option rows (20)
    extraLarge = RoundedCornerShape(28.dp),  // hero cards, sheets, flashcard 32 → use FlashcardShape
)

/** Segmented (grouped) list: 20dp outer corners, 4dp inner, 2dp gaps between items. */
object GroupShapes {
    val first = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    val middle = RoundedCornerShape(4.dp)
    val last = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
    val single = RoundedCornerShape(20.dp)
}
val FlashcardShape = RoundedCornerShape(32.dp)
val OptionShape = RoundedCornerShape(20.dp)
