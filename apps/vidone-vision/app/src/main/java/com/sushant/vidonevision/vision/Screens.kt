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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.MediumFloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sushant.vidonevision.R

@Composable
fun ResumeFab() {
    // The one decorative shape in the app: the resume button (§41 G1.4).
    MediumFloatingActionButton(
        onClick = {},
        shape = MaterialShapes.Cookie9Sided.toShape(),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) { Ic(R.drawable.ic_play_arrow_filled, Modifier.size(32.dp)) }
}

// ---------------- Folder ----------------
@Composable
fun VideoRow(v: VVideo, shapes: androidx.compose.material3.ListItemShapes, thumbWidth: androidx.compose.ui.unit.Dp = 120.dp) {
    SegmentedListItem(
        shapes = shapes,
        colors = segColors(),
        leadingContent = { Thumb(v, thumbWidth) },
        supportingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (v.watched) Ic(R.drawable.ic_check_circle_filled, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text(v.meta, maxLines = 1)
            }
        },
        trailingContent = { Ic(R.drawable.ic_more_vert, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
    ) { Text(v.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall) }
}

@Composable
fun FolderTopBar(title: String, subtitle: String, back: Boolean = true) {
    MediumFlexibleTopAppBar(
        title = { Text(title) },
        subtitle = { Text(subtitle) },
        navigationIcon = { if (back) IconButton(onClick = {}) { Ic(R.drawable.ic_arrow_back) } },
        actions = {
            if (back) IconButton(onClick = {}) { Ic(R.drawable.ic_search) }
            IconButton(onClick = {}) { Ic(R.drawable.ic_shuffle) }
            IconButton(onClick = {}) { Ic(R.drawable.ic_more_vert) }
        },
        windowInsets = if (back) TopInsets else NoInsets,
    )
}

@Composable
fun FolderScreen() = Phone {
    Scaffold(
        topBar = { FolderTopBar("Trips & family", Sample.TRIP_TOTAL) },
        floatingActionButton = { ResumeFab() },
        contentWindowInsets = BothInsets,
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(8.dp))
            Group(Sample.trip.size) { i, s -> VideoRow(Sample.trip[i], s) }
            Spacer(Modifier.height(96.dp))
        }
    }
}

// ---------------- Player (landscape, Clean layout) ----------------
@Composable
fun PlayerScreen(tools: Boolean = false) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Image(painterResource(R.drawable.t_physics_hd), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.7f),
                    0.28f to Color.Transparent,
                    0.62f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.8f),
                ),
            ),
        )
        // top: back, title, then subtitles / audio / bookmark
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {}) { Ic(R.drawable.ic_arrow_back, tint = Color.White) }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text("Lecture 7 · Laws of Motion", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text("Physics · Class 12", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f))
            }
            listOf(R.drawable.ic_subtitles, R.drawable.ic_bookmark_add).forEach {
                IconButton(onClick = {}) { Ic(it, tint = Color.White) }
            }
        }
        // centre: the hero — play/pause only
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.align(Alignment.Center).size(88.dp),
        ) { Box(contentAlignment = Alignment.Center) { Ic(R.drawable.ic_pause_filled, Modifier.size(44.dp)) } }
        // bottom: timeline with bookmark dots, then the floating toolbar
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("29:52", style = MaterialTheme.typography.labelLarge, color = Color.White)
                Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Slider(value = 0.62f, onValueChange = {})
                    listOf(0.18f, 0.41f, 0.77f).forEach { f ->
                        Box(
                            Modifier.fillMaxWidth(f).align(Alignment.TopStart).padding(top = 2.dp),
                            contentAlignment = Alignment.CenterEnd,
                        ) { Box(Modifier.size(6.dp).background(MaterialTheme.colorScheme.tertiary, CircleShape)) }
                    }
                }
                Text("48:10", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
            HorizontalFloatingToolbar(
                expanded = true,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                colors = FloatingToolbarDefaults.standardFloatingToolbarColors(),
            ) {
                IconButton(onClick = {}) { Ic(R.drawable.ic_lock) }
                TextButton(onClick = {}) { Text("1.5×", style = MaterialTheme.typography.labelLarge) }
                IconButton(onClick = {}) { Ic(R.drawable.ic_tune) }
                IconButton(onClick = {}) { Ic(R.drawable.ic_aspect_ratio) }
                IconButton(onClick = {}) { Ic(R.drawable.ic_screen_rotation) }
                IconButton(onClick = {}) { Ic(R.drawable.ic_picture_in_picture_alt) }
            }
        }
        if (tools) ToolsPanel(Modifier.align(Alignment.CenterEnd))
    }
}

/** Tools: only what is NOT already on the player screen (no speed, lock, zoom, subtitles/audio, add-bookmark). */
@Composable
fun ToolsPanel(modifier: Modifier = Modifier) {
    val items = listOf(
        R.drawable.ic_bookmarks to "Bookmarks",
        R.drawable.ic_equalizer to "Sound",
        R.drawable.ic_photo_camera to "Screenshot",
        R.drawable.ic_bedtime to "Sleep timer",
        R.drawable.ic_fast_forward to "Skip silence",
        R.drawable.ic_headphones to "Background",
        R.drawable.ic_open_in_new to "Pop-up",
        R.drawable.ic_repeat_one to "Repeat one",
        R.drawable.ic_child_care to "Kids lock",
    )
    Surface(
        modifier = modifier.fillMaxHeight().width(340.dp).padding(8.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Tools", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
            items.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    row.forEach { (ic, label) ->
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.weight(1f).height(76.dp),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Ic(ic)
                                Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------- Settings ----------------
@Composable
fun SettingsScreen() = Phone {
    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = {}) { Ic(R.drawable.ic_arrow_back) } },
                windowInsets = TopInsets,
            )
        },
        contentWindowInsets = BothInsets,
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            GroupLabel("Playback")
            val play = listOf(
                Triple(R.drawable.ic_play_arrow, "Player layout", "Clean, tools in a panel"),
                Triple(R.drawable.ic_gesture, "Gestures", "Brightness, volume, seek, zoom"),
                Triple(R.drawable.ic_headphones, "Background play", null),
                Triple(R.drawable.ic_history, "Resume where I left off", null),
            )
            Group(play.size) { i, s ->
                val (ic, t, sub) = play[i]
                Row2(
                    s, t, sub, leading = { Ic(ic, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    trailing = { if (sub == null) Switch(checked = i == 3, onCheckedChange = {}) else Chevron() },
                )
            }
            GroupLabel("Look")
            Group(2) { i, s ->
                if (i == 0) {
                    Row2(s, "Theme", "Follow phone", leading = { Ic(R.drawable.ic_palette, tint = MaterialTheme.colorScheme.onSurfaceVariant) }, trailing = { Chevron() })
                } else {
                    Row2(
                        s, "Pure black", "Darker dark mode for OLED screens",
                        leading = { Ic(R.drawable.ic_dark_mode, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        trailing = { Switch(checked = false, onCheckedChange = {}) },
                    )
                }
            }
            GroupLabel("Library")
            val lib = listOf(
                Triple(R.drawable.ic_folder, "Folders to skip", "2 folders"),
                Triple(R.drawable.ic_new_releases, "Mark as new for", "7 days"),
                Triple(R.drawable.ic_lock, "Private folder", "Locked · 4 videos"),
            )
            Group(lib.size) { i, s ->
                val (ic, t, sub) = lib[i]
                Row2(s, t, sub, leading = { Ic(ic, tint = MaterialTheme.colorScheme.onSurfaceVariant) }, trailing = { Chevron() })
            }
            GroupLabel("Subtitles & sound")
            Group(2) { i, s ->
                if (i == 0) {
                    Row2(s, "Subtitle style", "Medium · white on shadow", leading = { Ic(R.drawable.ic_subtitles, tint = MaterialTheme.colorScheme.onSurfaceVariant) }, trailing = { Chevron() })
                } else {
                    Row2(s, "Equaliser", "Off", leading = { Ic(R.drawable.ic_tune, tint = MaterialTheme.colorScheme.onSurfaceVariant) }, trailing = { Chevron() })
                }
            }
            GroupLabel("About")
            Group(1) { _, s ->
                Row2(s, "VidOne", "Version 1.2.0", leading = { Ic(R.drawable.ic_info, tint = MaterialTheme.colorScheme.onSurfaceVariant) }, trailing = { Chevron() })
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ---------------- Tab pages: big title + gear ----------------
@Composable
fun TabTopBar(title: String) {
    LargeFlexibleTopAppBar(
        title = { Text(title) },
        actions = { GearButton() },
        windowInsets = TopInsets,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}

@Composable
fun CoursesScreen() = Phone {
    Scaffold(
        topBar = { TabTopBar("Courses") },
        bottomBar = { BottomNav(Tab.COURSES) },
        contentWindowInsets = BothInsets,
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            val c = Sample.courses[0]
            // the hero: the course in progress
            Card(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Keep going", style = MaterialTheme.typography.labelLarge)
                            Text(c.name, style = MaterialTheme.typography.titleLarge)
                            Text("${c.done} of ${c.total} lectures · ${c.bookmarks} bookmarks", style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.width(12.dp))
                        Box(contentAlignment = Alignment.Center) {
                            CircularWavyProgressIndicator(
                                progress = { c.done.toFloat() / c.total },
                                modifier = Modifier.size(84.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f),
                            )
                            Text("67%", style = MaterialTheme.typography.titleLargeEmphasized)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Thumb(VVideo(c.next, c.thumb, "52:30", ""), 96.dp)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("Up next", style = MaterialTheme.typography.labelMedium)
                            Text(c.next, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = {}, modifier = Modifier.fillMaxWidth()) {
                        Ic(R.drawable.ic_play_arrow_filled, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Play next lecture")
                    }
                }
            }
            GroupLabel("All courses")
            val rest = Sample.courses.drop(1)
            Group(rest.size) { i, s ->
                val k = rest[i]
                Row2(
                    s, k.name, "${k.done} of ${k.total} lectures",
                    leading = { FolderThumb(k.thumb) },
                    trailing = {
                        Text(
                            "${k.done * 100 / k.total}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun NetworkScreen() = Phone {
    Scaffold(
        topBar = { TabTopBar("Network") },
        bottomBar = { BottomNav(Tab.NETWORK) },
        contentWindowInsets = BothInsets,
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextField(
                    value = "",
                    onValueChange = {},
                    placeholder = { Text("Type a video link", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Ic(R.drawable.ic_link) },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    colors = TextFieldDefaults.colors(
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = {}, modifier = Modifier.height(56.dp)) { Text("Play") }
            }
            GroupLabel("Recent links")
            val links = listOf(
                "stream.example.in/live/news.m3u8" to "Live · yesterday",
                "files.example.org/lectures/optics-3.mp4" to "Stopped at 22:14 · 2 days ago",
                "cdn.example.net/trailer/dune-2.mpd" to "Played · last week",
            )
            Group(links.size) { i, s ->
                Row2(s, links[i].first, links[i].second, leading = { Ic(R.drawable.ic_history, tint = MaterialTheme.colorScheme.onSurfaceVariant) })
            }
            GroupLabel("Computers")
            Group(3) { i, s ->
                when (i) {
                    0 -> Row2(s, "Sushant's laptop", "192.168.1.5 · Videos · connected", leading = { Ic(R.drawable.ic_computer, tint = MaterialTheme.colorScheme.primary) }, trailing = { Chevron() })
                    1 -> Row2(s, "Hostel PC", "192.168.1.12 · not reachable", leading = { Ic(R.drawable.ic_computer, tint = MaterialTheme.colorScheme.onSurfaceVariant) }, trailing = { Chevron() })
                    else -> SegmentedListItem(shapes = s, colors = segColors(), leadingContent = { Ic(R.drawable.ic_add, tint = MaterialTheme.colorScheme.primary) }) {
                        Text("Add a computer", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun PlaylistCard(p: VPlaylist) {
    Column {
        Column(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.extraLarge),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            for (r in 0..1) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (c in 0..1) {
                        Image(painterResource(p.thumbs[r * 2 + c]), null, Modifier.weight(1f).fillMaxHeight(), contentScale = ContentScale.Crop)
                    }
                }
            }
        }
        Text(p.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp, start = 4.dp), maxLines = 1)
        Text(
            "${p.count} videos · ${p.length}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
fun PlaylistsScreen() = Phone {
    Scaffold(
        topBar = { TabTopBar("Playlists") },
        bottomBar = { BottomNav(Tab.PLAYLISTS) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {},
                icon = { Ic(R.drawable.ic_add) },
                text = { Text("New playlist") },
            )
        },
        contentWindowInsets = BothInsets,
    ) { pad ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.padding(pad),
        ) { items(Sample.playlists) { PlaylistCard(it) } }
    }
}

// ---------------- Tablet: wide rail + two panes ----------------
@Composable
fun TabletLibraryScreen() {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.fillMaxSize().padding(top = StatusH)) {
            WideNavigationRail(
                colors = androidx.compose.material3.WideNavigationRailDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                windowInsets = NoInsets,
                arrangement = Arrangement.SpaceBetween,
                contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Tab.entries.forEach { t ->
                        WideNavigationRailItem(
                            selected = t == Tab.LIBRARY,
                            onClick = {},
                            icon = { Ic(if (t == Tab.LIBRARY) t.filled else t.icon) },
                            label = { Text(t.label) },
                            railExpanded = false,
                        )
                    }
                }
                WideNavigationRailItem(
                    selected = false,
                    onClick = {},
                    icon = { Ic(R.drawable.ic_settings) },
                    label = { Text("Settings") },
                    railExpanded = false,
                )
            }
            // list pane
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.width(420.dp).fillMaxHeight().padding(bottom = 16.dp),
            ) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Box(Modifier.padding(top = 8.dp)) { SearchTopBarNoGear() }
                    LibraryBody(selectedFolder = 4)
                }
            }
            Spacer(Modifier.width(16.dp))
            // detail pane
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.weight(1f).fillMaxHeight().padding(end = 16.dp, bottom = 16.dp),
            ) {
                Column {
                    FolderTopBar("Trips & family", Sample.TRIP_TOTAL, back = false)
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(220.dp),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        items(Sample.trip) { v ->
                            Column {
                                Thumb(v, 232.dp, corner = 20.dp)
                                Text(v.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp, start = 2.dp))
                                Text(v.meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp))
                            }
                        }
                    }
                }
            }
        }
        StatusBar(Modifier.align(Alignment.TopCenter))
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 40.dp, bottom = 40.dp)) { ResumeFab() }
    }
}

/** Tablet list pane: the gear lives once, at the top of the rail, so the search pill has no trailing icon. */
@Composable
fun SearchTopBarNoGear() {
    val state = androidx.compose.material3.rememberSearchBarState()
    androidx.compose.material3.AppBarWithSearch(
        state = state,
        inputField = {
            androidx.compose.material3.SearchBarDefaults.InputField(
                textFieldState = androidx.compose.foundation.text.input.rememberTextFieldState(),
                searchBarState = state,
                onSearch = {},
                placeholder = { Text("Search videos") },
                leadingIcon = { Ic(R.drawable.ic_search) },
            )
        },
        windowInsets = NoInsets,
        colors = androidx.compose.material3.SearchBarDefaults.appBarWithSearchColors(appBarContainerColor = MaterialTheme.colorScheme.surface),
    )
}
