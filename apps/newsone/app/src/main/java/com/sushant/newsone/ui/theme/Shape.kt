package com.sushant.newsone.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),   // topic tags, inner chips of a connected group
    small = RoundedCornerShape(12.dp),       // snackbar
    medium = RoundedCornerShape(20.dp),      // progress bar, banners, quiz options
    large = RoundedCornerShape(24.dp),       // boxes (Key facts, Static GK), quiz cards
    extraLarge = RoundedCornerShape(28.dp),  // hero cards, sheets
)

/** Segmented (grouped) list: 22dp outer corners, 6dp inner, 2dp gaps — as in the approved mockups. */
object GroupShapes {
    val first = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    val middle = RoundedCornerShape(6.dp)
    val last = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 22.dp)
    val single = RoundedCornerShape(22.dp)
}
val FlashcardShape = RoundedCornerShape(32.dp)
val OptionShape = RoundedCornerShape(20.dp)
val OneLinerCardShape = RoundedCornerShape(24.dp)  // Home: all of a day's one-liners in one card, rows split by 1dp dividers
