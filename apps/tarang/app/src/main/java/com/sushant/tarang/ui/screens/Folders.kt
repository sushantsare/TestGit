@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.sushant.tarang.data.*
import com.sushant.tarang.ui.LocalDockPadding
import com.sushant.tarang.ui.LocalNav
import com.sushant.tarang.ui.LocalVm
import com.sushant.tarang.ui.R0
import com.sushant.tarang.ui.components.*

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun FoldersScreen() {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val lib by vm.library.collectAsState()
    val counts by vm.counts.collectAsState()
    val s by vm.settings.collectAsState()
    var order by rememberSaveable { mutableIntStateOf(0) }
    val cs = MaterialTheme.colorScheme
    val pinned = remember(lib, s.pinnedFolders) { s.pinnedFolders.mapNotNull { p -> lib.folders.firstOrNull { it.path == p } } }
    // pinned folders show only in the Pinned row, never twice
    val folders = remember(lib, order, counts, s.pinnedFolders) {
        val rest = lib.folders.filter { it.path !in s.pinnedFolders }
        when (order) {
            1 -> rest.sortedByDescending { it.songs.size }
            2 -> rest.sortedByDescending { f -> f.songs.maxOfOrNull { counts[it.id]?.lastPlayed ?: 0L } ?: 0L }
            else -> rest.sortedBy { it.name.lowercase() }
        }
    }
    val grid = s.foldersGrid
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    ScrollTopOnReselect(R0.FOLDERS) { listState.animateScrollToItem(0) }
    val collapse = rememberCollapse(listState)
    val openMenu: (Folder) -> Unit = { f -> nav.sheet(com.sushant.tarang.ui.sheets.Sheet.FolderMenu(f)) }
    Box(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize().testTag("folders"), state = listState, contentPadding = PaddingValues(bottom = LocalDockPadding.current)) {
        item {
            PageHeader("Folders", Modifier.statusBarsPadding(), inlineTitle = true) {
                TabTopActions(R0.FOLDERS, TopAction(Icons.Rounded.Search, "Search", "open_search") { nav.go(R0.SEARCH) },
                    TopAction(if (grid) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView, if (grid) "Show as list" else "Show as grid", "folders_view") {
                        vm.setSettings { it.copy(foldersGrid = !grid) } })
            }
        }
        if (!lib.loaded) { items(6) { ShimmerRow(cs.surfaceContainerHigh) }; return@LazyColumn }
        if (lib.folders.isEmpty()) {
            item { EmptyState(Icons.Rounded.FolderOff, "No music folders", "Folders with songs show up here.") { OutlinedButton(onClick = { nav.go(R0.SCAN_FOLDERS) }) { Text("Folders to scan") } } }
            return@LazyColumn
        }
        item {
            val songs = lib.folders.sumOf { it.songs.size }
            Text("${plural(lib.folders.size, "folder")} · ${plural(songs, "song")} · ${formatListen(lib.folders.sumOf { it.durationMs })}",
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp).testTag("folders_summary"))
        }
        if (pinned.isNotEmpty()) {
            item { FolderSection("Pinned") }
            item {
                androidx.compose.foundation.lazy.LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("pinned_row")) {
                    items(pinned, key = { "pin" + it.path }) { f -> PinnedTile(f, { nav.go(R0.folder(f.path)) }, { openMenu(f) }) {
                        vm.player.playList(f.songs, kind = "Folder", label = f.name) } }
                }
            }
            item { Spacer(Modifier.height(14.dp)) }
        }
        item {
            SegmentedRow(listOf("Name", "Songs", "Recent"), order, { order = it },
                descriptions = listOf("Sort by name", "Most songs first", "Recently played first"))
        }
        item { FolderSection("All folders", "${folders.size}") }
        if (grid) {
            items(folders.chunked(2), key = { row -> "g" + row.first().path }) { row ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { f -> FolderGridCard(f, Modifier.weight(1f), { nav.go(R0.folder(f.path)) }, { openMenu(f) }) {
                        vm.player.playList(f.songs, kind = "Folder", label = f.name) } }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            itemsIndexed(folders, key = { _, f -> f.path }) { i, f ->
                FolderCard(f, i, folders.size, { nav.go(R0.folder(f.path)) }, { openMenu(f) }) { vm.player.playList(f.songs, kind = "Folder", label = f.name) }
            }
        }
    }
    CollapsedTitleBar("Folders", collapse)
    }
}

@Composable
private fun FolderSection(title: String, right: String = "") {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary, modifier = Modifier.weight(1f))
        if (right.isNotEmpty()) Text(right, style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
    }
}

/** 2×2 mosaic of the covers in a folder (fewer than 4 albums: the first cover fills it). */
@Composable
fun CoverMosaic(songs: List<Song>, size: androidx.compose.ui.unit.Dp, radius: androidx.compose.ui.unit.Dp) =
    CoverMosaic(songs, size, androidx.compose.foundation.shape.RoundedCornerShape(radius))

/** The same mosaic in any outline (a circle for artists). */
@Composable
fun CoverMosaic(songs: List<Song>, size: androidx.compose.ui.unit.Dp, shape: androidx.compose.ui.graphics.Shape) {
    val picks = remember(songs) { songs.distinctBy { it.albumId }.take(4) }
    Box(Modifier.size(size).clip(shape)) {
        if (picks.size < 4) { Cover(picks.firstOrNull(), size, androidx.compose.foundation.shape.RoundedCornerShape(0.dp)); return@Box }
        val cell = (size - 2.dp) / 2
        picks.forEachIndexed { k, sng ->
            Box(Modifier.offset(x = if (k % 2 == 0) 0.dp else cell + 2.dp, y = if (k < 2) 0.dp else cell + 2.dp)) {
                Cover(sng, cell, androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun FolderCard(f: Folder, index: Int, count: Int, onOpen: () -> Unit, onMenu: () -> Unit, onPlay: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val c = groupCorners(index, count)
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 3.dp)
        .testTag("folder_${f.name}")
        .clip(androidx.compose.foundation.shape.RoundedCornerShape(c[0], c[1], c[3], c[2])).background(cs.surfaceContainerLow)
        .combinedClickable(onClick = onOpen, onLongClick = onMenu, onClickLabel = "Open", onLongClickLabel = "Folder options")
        .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        CoverMosaic(f.songs, 56.dp, 16.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${plural(f.songs.size, "song")} · ${formatListen(f.durationMs)}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.FolderOpen, null, tint = cs.onSurfaceVariant.copy(alpha = 0.75f), modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text(f.path, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(44.dp).clip(androidx.compose.foundation.shape.CircleShape).background(cs.primaryContainer)
            .clickable(onClickLabel = "Play ${f.name}", onClick = onPlay).testTag("fplay_${f.name}"), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, "Play ${f.name}", tint = cs.onPrimaryContainer)
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun FolderGridCard(f: Folder, modifier: Modifier, onOpen: () -> Unit, onMenu: () -> Unit, onPlay: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.testTag("folder_${f.name}").clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp)).background(cs.surfaceContainerLow)
        .combinedClickable(onClick = onOpen, onLongClick = onMenu, onClickLabel = "Open", onLongClickLabel = "Folder options").padding(10.dp)) {
        val w = maxWidth
        Column {
            Box {
                CoverMosaic(f.songs, w, 18.dp)
                PlayCorner(Modifier.align(Alignment.BottomEnd).padding(6.dp), "Play ${f.name}", "fplay_${f.name}", onPlay)
            }
            Spacer(Modifier.height(8.dp))
            Text(f.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${plural(f.songs.size, "song")} · ${formatListen(f.durationMs)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1)
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PinnedTile(f: Folder, onOpen: () -> Unit, onMenu: () -> Unit, onPlay: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.width(150.dp).testTag("pinned_${f.name}").clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp)).background(cs.surfaceContainerLow)
        .combinedClickable(onClick = onOpen, onLongClick = onMenu, onClickLabel = "Open", onLongClickLabel = "Folder options").padding(10.dp)) {
        Box {
            CoverMosaic(f.songs, 130.dp, 18.dp)
            Box(Modifier.padding(6.dp).size(26.dp).clip(androidx.compose.foundation.shape.CircleShape).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PushPin, "Pinned", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(15.dp))
            }
            PlayCorner(Modifier.align(Alignment.BottomEnd).padding(6.dp), "Play ${f.name}", "pinplay_${f.name}", onPlay)
        }
        Spacer(Modifier.height(8.dp))
        Text(f.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(plural(f.songs.size, "song"), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
    }
}

@Composable
private fun PlayCorner(modifier: Modifier, desc: String, tag: String, onPlay: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(modifier.size(40.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).background(cs.primary)
        .clickable(onClickLabel = desc, onClick = onPlay).testTag(tag), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.PlayArrow, desc, tint = cs.onPrimary)
    }
}

/** Settings → Folders to scan: switch each music folder on or off. */
@Composable
fun ScanFoldersScreen() {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val lib by vm.library.collectAsState()
    val s by vm.settings.collectAsState()
    val all = remember(lib.all) { lib.all.groupBy { it.folderPath }.map { (p, l) -> Folder(p, l.first().folderName, l) }.sortedBy { it.name.lowercase() } }
    fun visible(path: String) = vm.repo.isFolderVisible(path, s)
    Column(Modifier.fillMaxSize()) {
        InnerTopBar("Folders to scan", nav::back)
        LazyColumn(Modifier.fillMaxSize().testTag("scan_folders"), contentPadding = PaddingValues(bottom = LocalDockPadding.current)) {
            item {
                Text("Songs in switched-off folders are hidden everywhere in Tarang. Folders like WhatsApp audio and call recordings start switched off.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            }
            items(all, key = { it.path }) { f ->
                val on = visible(f.path)
                ListItemRow(f.name, "${plural(f.songs.size, "file")} · ${f.path}", Icons.Rounded.Folder,
                    onClick = { toggleFolder(vm, f.path, on, all) }, modifier = Modifier.testTag("scanf_${f.name}"),
                    trailing = { Switch(on, { toggleFolder(vm, f.path, on, all) }) })
            }
            item {
                TextButton(onClick = { vm.rescan() }, Modifier.padding(16.dp)) { Icon(Icons.Rounded.Refresh, null); Spacer(Modifier.width(8.dp)); Text("Rescan now") }
            }
        }
    }
}

internal fun toggleFolder(vm: com.sushant.tarang.ui.MainVm, path: String, on: Boolean, all: List<Folder>) {
    vm.setSettings { st ->
        // the first change freezes today's defaults into an explicit list
        val base = if (st.foldersCustomized) st.excludedFolders else all.map { it.path }.filter { Prefs.hiddenByDefault(it) }.toSet()
        st.copy(foldersCustomized = true, excludedFolders = if (on) base + path else base - path)
    }
}
