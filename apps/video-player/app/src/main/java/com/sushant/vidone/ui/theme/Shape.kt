@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.vidone.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Shapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp), extraLarge = RoundedCornerShape(28.dp),
)

/** Material 3 Expressive shapes used by VidOne (mockups-expressive / mockups-mx-format). */
object VpShapes {
    val hero = RoundedCornerShape(32.dp)
    val sheet = RoundedCornerShape(32.dp)
    val searchBar = RoundedCornerShape(28.dp)

    /** Pictures in lists: 8 dp corners (Material 3 Expressive list spec). */
    val thumb = RoundedCornerShape(8.dp)
    val thumbSmall = RoundedCornerShape(8.dp)
    val tile = RoundedCornerShape(20.dp)
    val chip = RoundedCornerShape(8.dp)
    val chipOn = RoundedCornerShape(20.dp)
    val toolbar = RoundedCornerShape(32.dp)
    val control = RoundedCornerShape(20.dp)
    val badge = RoundedCornerShape(8.dp)
    val fieldShape = RoundedCornerShape(18.dp)
}
