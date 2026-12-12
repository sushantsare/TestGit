package com.sushant.vocabone.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.sushant.vocabone.ui.theme.GroupShapes
import com.sushant.vocabone.ui.theme.LocalSpacing

enum class GroupPos { FIRST, MIDDLE, LAST, SINGLE }

/** M3E segmented list item (G4 grouped list): surfaceContainer, 2dp gaps, 20dp outer / 4dp inner corners. */
@Composable
fun GroupedItem(pos: GroupPos, onClick: (() -> Unit)? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = when (pos) { GroupPos.FIRST -> GroupShapes.first; GroupPos.MIDDLE -> GroupShapes.middle; GroupPos.LAST -> GroupShapes.last; GroupPos.SINGLE -> GroupShapes.single }
    val sp = LocalSpacing.current
    val inner: @Composable () -> Unit = { Column(Modifier.fillMaxWidth().heightIn(min = sp.listRowMin).padding(horizontal = sp.l, vertical = sp.m), content = content) }
    if (onClick != null) Surface(onClick = onClick, shape = shape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.fillMaxWidth()) { inner() }
    else Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.fillMaxWidth()) { inner() }
}

fun groupPos(index: Int, size: Int) = when { size == 1 -> GroupPos.SINGLE; index == 0 -> GroupPos.FIRST; index == size - 1 -> GroupPos.LAST; else -> GroupPos.MIDDLE }
