@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.videoplayer.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Shapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp), extraLarge = RoundedCornerShape(28.dp),
)

/** Material 3 Expressive shapes used by Video Player (mockups-expressive / mockups-mx-format). */
object VpShapes {
    /** Grouped list: big outer corners, small inner corners, 3 dp gaps (segmented list look). */
    private val outer = 26.dp
    private val inner = 6.dp
    fun groupItem(index: Int, count: Int): Shape = when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }

    val hero = RoundedCornerShape(32.dp)
    val sheet = RoundedCornerShape(32.dp)
    val searchBar = RoundedCornerShape(28.dp)
    val thumb = RoundedCornerShape(18.dp)
    val thumbSmall = RoundedCornerShape(14.dp)
    val tile = RoundedCornerShape(20.dp)
    val chip = RoundedCornerShape(14.dp)
    val chipOn = RoundedCornerShape(20.dp)
    val toolbar = RoundedCornerShape(32.dp)
    val control = RoundedCornerShape(20.dp)
    val badge = RoundedCornerShape(8.dp)
    val fieldShape = RoundedCornerShape(18.dp)

    /** Folder icon shapes rotate through the expressive set so the list feels alive (stable per folder). */
    @Composable
    fun folderIcon(seed: Int): Shape = when (Math.floorMod(seed, 6)) {
        0 -> MaterialShapes.Cookie9Sided.toShape()
        1 -> MaterialShapes.Cookie4Sided.toShape()
        2 -> MaterialShapes.Clover4Leaf.toShape()
        3 -> MaterialShapes.Sunny.toShape()
        4 -> MaterialShapes.Flower.toShape()
        else -> MaterialShapes.Cookie6Sided.toShape()
    }

    @Composable fun cookie(): Shape = MaterialShapes.Cookie9Sided.toShape()
}
