@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.sushant.vocabone.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.sushant.vocabone.ui.theme.GroupShapes
import com.sushant.vocabone.ui.theme.LocalSpacing

enum class GroupPos { FIRST, MIDDLE, LAST, SINGLE }

/** M3E segmented (grouped) list item: surfaceContainer, 2dp gaps, 20dp outer / 4dp inner corners. */
@Composable
fun GroupedItem(
    pos: GroupPos,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = when (pos) { GroupPos.FIRST -> GroupShapes.first;
        GroupPos.MIDDLE -> GroupShapes.middle;
        GroupPos.LAST -> GroupShapes.last;
        GroupPos.SINGLE -> GroupShapes.single }
    val sp = LocalSpacing.current
    val color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer
    Column(
        modifier.fillMaxWidth().clip(shape).background(color)
            .then(if (onClick != null || onLongClick != null) Modifier.combinedClickable(onClick = { onClick?.invoke() }, onLongClick = onLongClick) else Modifier)
            .heightIn(min = sp.listRowMin).padding(horizontal = sp.l, vertical = sp.m),
        content = content,
    )
}

fun groupPos(index: Int, size: Int) = when { size == 1 -> GroupPos.SINGLE;
    index == 0 -> GroupPos.FIRST;
    index == size - 1 -> GroupPos.LAST;
    else -> GroupPos.MIDDLE }
