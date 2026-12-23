@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.sushant.vidonevision.vision

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sushant.vidonevision.R

@Composable
fun Ic(id: Int, modifier: Modifier = Modifier, tint: Color = androidx.compose.material3.LocalContentColor.current) =
    Icon(painterResource(id), null, modifier, tint = tint)

@Composable
fun GearButton() = IconButton(onClick = {}) { Ic(R.drawable.ic_settings) }

enum class Tab(val label: String, val icon: Int, val filled: Int) {
    LIBRARY("Library", R.drawable.ic_video_library, R.drawable.ic_video_library_filled),
    COURSES("Courses", R.drawable.ic_school, R.drawable.ic_school_filled),
    NETWORK("Network", R.drawable.ic_lan, R.drawable.ic_lan_filled),
    PLAYLISTS("Playlists", R.drawable.ic_playlist_play, R.drawable.ic_playlist_play_filled),
}

@Composable
fun BottomNav(selected: Tab) {
    ShortNavigationBar(windowInsets = BottomInsets) {
        Tab.entries.forEach { t ->
            ShortNavigationBarItem(
                selected = t == selected,
                onClick = {},
                icon = { Ic(if (t == selected) t.filled else t.icon) },
                label = { Text(t.label) },
            )
        }
    }
}

/** Video still with a duration badge and the resume progress line (designer §43.5 #7: real content). */
@Composable
fun Thumb(video: VVideo, width: Dp, modifier: Modifier = Modifier, corner: Dp = 12.dp) {
    Box(modifier.size(width, width * 9 / 16).clip(RoundedCornerShape(corner))) {
        Image(painterResource(video.thumb), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        Text(
            video.duration,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                .background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(6.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp),
        )
        if (video.progress > 0f) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.35f)))
            Box(
                Modifier.align(Alignment.BottomStart).fillMaxWidth(video.progress).height(4.dp)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
fun FolderThumb(res: Int, size: Dp = 56.dp) {
    Image(painterResource(res), null, Modifier.size(size).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop)
}

@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 20.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
    )
}

/** A segmented group: big outer corners, small inner corners, 2 dp gaps (§41 G4.2, §43.5 #4). */
@Composable
fun Group(count: Int, modifier: Modifier = Modifier, item: @Composable (Int, androidx.compose.material3.ListItemShapes) -> Unit) {
    Column(
        modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        repeat(count) { i -> item(i, ListItemDefaults.segmentedShapes(i, count)) }
    }
}

@Composable
fun Row2(
    shapes: androidx.compose.material3.ListItemShapes,
    title: String,
    supporting: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    SegmentedListItem(
        shapes = shapes,
        colors = segColors(),
        leadingContent = leading,
        trailingContent = trailing,
        supportingContent = supporting?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
    ) { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/** Rows sit in tonal containers (surfaceContainer), never on the bare page (§43.5 #3, card-contrast norm). */
@Composable
fun segColors() = ListItemDefaults.colors(
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    contentColor = MaterialTheme.colorScheme.onSurface,
)

@Composable
fun Chevron() = Ic(R.drawable.ic_chevron_right, tint = MaterialTheme.colorScheme.onSurfaceVariant)

/** Connected button group for the Library views (§41 G2.3): selection changes colour and shape, never width. */
@Composable
fun ConnectedTabs(labels: List<String>, selected: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        labels.forEachIndexed { i, l ->
            ToggleButton(
                checked = i == selected,
                onCheckedChange = {},
                modifier = Modifier.weight(1f),
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    labels.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) {
                val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
                Text(
                    l,
                    maxLines = 1,
                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                        minFontSize = androidx.compose.ui.unit.TextUnit(12f / scale, androidx.compose.ui.unit.TextUnitType.Sp),
                        maxFontSize = MaterialTheme.typography.labelLarge.fontSize,
                        stepSize = androidx.compose.ui.unit.TextUnit(0.5f, androidx.compose.ui.unit.TextUnitType.Sp),
                    ),
                )
            }
        }
    }
}

val NoInsets = WindowInsets(0)
