@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang.ui.screens

import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.RoundedCornerShape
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
    val where = rememberPlayingWhere()
    val openMenu: (Folder) -> Unit = { f -> nav.sheet(com.sushant.tarang.ui.sheets.Sheet.FolderMenu(f)) }
    // swipe left / right on the list to move between Name · Songs · Recent (like Library's pages): the folders follow
    // the finger a little, then slide out and the next order slides in from that side; the pill moves with it
    val scope = rememberCoroutineScope()
    val slide = remember { androidx.compose.animation.core.Animatable(0f) }
    val dragX = remember { floatArrayOf(0f) }
    val widthPx = with(androidx.compose.ui.platform.LocalDensity.current) { androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp.toPx() }
    fun changeOrder(to: Int) {
        val dir = if (to > order) -1f else 1f
        scope.launch {
            slide.animateTo(dir * widthPx * 0.5f, androidx.compose.animation.core.tween(120))
            order = to
            slide.snapTo(-dir * widthPx * 0.5f)
            slide.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 500f))
        }
    }
    val swipeSort = Modifier.pointerInput(order) {
        detectHorizontalDragGestures(
            onDragStart = { dragX[0] = 0f },
            onDragEnd = {
                val dx = dragX[0]; dragX[0] = 0f
                val far = 72.dp.toPx()
                when {
                    dx < -far && order < 2 -> changeOrder(order + 1)
                    dx > far && order > 0 -> changeOrder(order - 1)
                    else -> scope.launch { slide.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 600f)) }
                }
            },
            onDragCancel = { dragX[0] = 0f; scope.launch { slide.animateTo(0f) } },
        ) { change, d -> change.consume(); dragX[0] += d; scope.launch { slide.snapTo((dragX[0] * 0.35f).coerceIn(-widthPx * 0.3f, widthPx * 0.3f)) } }
    }
    val slid = Modifier.graphicsLayer { translationX = slide.value; alpha = 1f - (kotlin.math.abs(slide.value) / (widthPx * 0.5f)).coerceIn(0f, 1f) * 0.8f }
    Column(Modifier.fillMaxSize().testTag("folders_page")) {
    // fixed at the top exactly like Library: the title with Search | view, then the pills; only the list below scrolls
    PageHeader("Folders", Modifier.statusBarsPadding()) {
        TabTopActions(R0.FOLDERS, TopAction(Icons.Rounded.Search, "Search", "open_search") { nav.go(R0.SEARCH) },
            TopAction(if (grid) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView, if (grid) "Show as list" else "Show as grid", "folders_view") {
                vm.setSettings { it.copy(foldersGrid = !grid) } })
    }
    SegmentedRow(listOf("Name", "Songs", "Recent"), order, { if (it != order) changeOrder(it) }, modifier = Modifier.padding(bottom = 4.dp), check = false,
        descriptions = listOf("Sort by name", "Most songs first", "Recently played first"))
    LazyColumn(Modifier.fillMaxSize().then(swipeSort).testTag("folders"), state = listState, contentPadding = PaddingValues(bottom = LocalDockPadding.current)) {
        if (!lib.loaded) { items(6) { ShimmerRow(cs.surfaceContainerHigh) }; return@LazyColumn }
        if (lib.folders.isEmpty()) {
            item { EmptyState(Icons.Rounded.FolderOff, "No music folders", "Folders with songs show up here.") { OutlinedButton(onClick = { nav.go(R0.SCAN_FOLDERS) }) { Text("Folders to scan") } } }
            return@LazyColumn
        }
        item {
            val songs = lib.folders.sumOf { it.songs.size }
            Text("${plural(lib.folders.size, "folder")} · ${plural(songs, "song")} · ${formatListen(lib.folders.sumOf { it.durationMs })}",
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).testTag("folders_summary"))
        }
        if (pinned.isNotEmpty()) {
            item { FolderSection("Pinned") }
            item {
                androidx.compose.foundation.lazy.LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("pinned_row")) {
                    items(pinned, key = { "pin" + it.path }) { f -> PinnedTile(f, where.folderPath == f.path, { nav.go(R0.folder(f.path)) }, { openMenu(f) }) {
                        vm.player.playList(f.songs, kind = "Folder", label = f.name) } }
                }
            }
        }
        item { FolderSection("All folders", "${folders.size}") }
        if (grid) {
            items(folders.chunked(2), key = { row -> "g" + row.first().path }) { row ->
                Row(Modifier.fillMaxWidth().then(slid).padding(horizontal = 12.dp).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { f -> FolderGridCard(f, where.folderPath == f.path, Modifier.weight(1f), { nav.go(R0.folder(f.path)) }, { openMenu(f) }) {
                        vm.player.playList(f.songs, kind = "Folder", label = f.name) } }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            itemsIndexed(folders, key = { _, f -> f.path }) { i, f ->
                Box(slid) { FolderCard(f, i, folders.size, where.folderPath == f.path, { nav.go(R0.folder(f.path)) }, { openMenu(f) }) { vm.player.playList(f.songs, kind = "Folder", label = f.name) } }
            }
        }
    }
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

@Composable
private fun FolderCard(f: Folder, index: Int, count: Int, playing: Boolean, onOpen: () -> Unit, onMenu: () -> Unit, onPlay: () -> Unit) =
    ListCard(index, count, "folder_${f.name}", onOpen, playing = playing, onLongClick = onMenu, longLabel = "Folder options", bars = false) { fg, fg2 ->
        CoverMosaic(f.songs, 56.dp, 16.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = fg)
            Text("${plural(f.songs.size, "song")} · ${formatListen(f.durationMs)}", style = MaterialTheme.typography.bodyMedium, color = fg2, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.FolderOpen, null, tint = fg2.copy(alpha = 0.75f), modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text(f.path, style = MaterialTheme.typography.bodySmall, color = fg2.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        PlayCorner(Modifier, "Play ${f.name}", "fplay_${f.name}", playing, false, onPlay)
    }

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun FolderGridCard(f: Folder, playing: Boolean, modifier: Modifier, onOpen: () -> Unit, onMenu: () -> Unit, onPlay: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.testTag("folder_${f.name}").clip(RoundedCornerShape(24.dp)).background(if (playing) cs.primaryContainer else cs.surfaceContainer)
        .combinedClickable(onClick = onOpen, onLongClick = onMenu, onClickLabel = "Open", onLongClickLabel = "Folder options")
        .semantics { if (playing) stateDescription = "Playing now" }.padding(10.dp)) {
        val w = maxWidth
        Column {
            Box {
                CoverMosaic(f.songs, w, 18.dp)
                PlayCorner(Modifier.align(Alignment.BottomEnd).padding(6.dp), "Play ${f.name}", "fplay_${f.name}", playing, true, onPlay)
            }
            Spacer(Modifier.height(8.dp))
            TileText(f.name, "${plural(f.songs.size, "song")} · ${formatListen(f.durationMs)}", playing, bars = false)
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PinnedTile(f: Folder, playing: Boolean, onOpen: () -> Unit, onMenu: () -> Unit, onPlay: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.width(150.dp).testTag("pinned_${f.name}").clip(RoundedCornerShape(24.dp)).background(if (playing) cs.primaryContainer else cs.surfaceContainer)
        .combinedClickable(onClick = onOpen, onLongClick = onMenu, onClickLabel = "Open", onLongClickLabel = "Folder options")
        .semantics { if (playing) stateDescription = "Playing now" }.padding(10.dp)) {
        Box {
            CoverMosaic(f.songs, 130.dp, 18.dp)
            Box(Modifier.padding(6.dp).size(26.dp).clip(androidx.compose.foundation.shape.CircleShape).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PushPin, "Pinned", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(15.dp))
            }
            PlayCorner(Modifier.align(Alignment.BottomEnd).padding(6.dp), "Play ${f.name}", "pinplay_${f.name}", playing, true, onPlay)
        }
        Spacer(Modifier.height(8.dp))
        TileText(f.name, plural(f.songs.size, "song"), playing, bars = false)
    }
}

/**
 * The one Play button folders have, in the list, the grid and the Pinned row. In the folder playing now, ▶ turns into the bars
 * and the button's own colour fades (on a cover a dark shade stays behind them, so they can be seen); a tap there does nothing.
 */
@Composable
private fun PlayCorner(modifier: Modifier, desc: String, tag: String, playing: Boolean, onCover: Boolean, onPlay: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val p by androidx.compose.animation.core.animateFloatAsState(if (playing) 1f else 0f, androidx.compose.animation.core.tween(380), label = "playBars")
    val rest = if (onCover) androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f) else cs.primary.copy(alpha = 0f)
    Box(modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).drawBehind { drawRect(androidx.compose.ui.graphics.lerp(cs.primary, rest, p)) }
        .then(if (playing) Modifier.pointerInput(Unit) { detectTapGestures { } } else Modifier.clickable(onClickLabel = desc, onClick = onPlay))
        .semantics { contentDescription = if (playing) "Playing now" else desc }.testTag(if (playing) tag.replace("play_", "bars_") else tag), contentAlignment = Alignment.Center) {
        PlayBars({ p }, LocalNowPlaying.current.isPlaying, cs.onPrimary, if (onCover) androidx.compose.ui.graphics.Color.White else cs.onPrimaryContainer)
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
            // connected cards, like the rest of Settings
            itemsIndexed(all, key = { _, f -> f.path }) { i, f ->
                val on = visible(f.path)
                val c = groupCorners(i, all.size)
                val cs = MaterialTheme.colorScheme
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 3.dp).clip(RoundedCornerShape(c[0], c[1], c[3], c[2]))
                    .background(cs.surfaceContainer).clickable { toggleFolder(vm, f.path, on, all) }.padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("scanf_${f.name}"), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (on) cs.primaryContainer else cs.surfaceContainerHighest),
                        contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Folder, null, tint = if (on) cs.onPrimaryContainer else cs.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(f.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${plural(f.songs.size, "file")} · ${f.path}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Switch(on, { toggleFolder(vm, f.path, on, all) })
                }
            }
            item {
                FilledTonalButton(onClick = { vm.rescan() }, Modifier.padding(16.dp).testTag("scan_rescan")) { Icon(Icons.Rounded.Refresh, null); Spacer(Modifier.width(8.dp)); Text("Rescan now") }
            }
        }
    }
}

/** Hides a folder everywhere (list menu and the folder's own page): it also leaves Pinned, and Undo puts both back. */
internal fun hideFolder(vm: com.sushant.tarang.ui.MainVm, path: String, name: String) {
    val was = vm.settings.value
    toggleFolder(vm, path, true, vm.library.value.all.groupBy { it.folderPath }.map { (p, l) -> Folder(p, l.first().folderName, l) })
    vm.setSettings { st -> st.copy(pinnedFolders = st.pinnedFolders - path) }
    vm.offerUndo("$name hidden") {
        // only this folder comes back; anything else changed meanwhile stays
        vm.setSettings { it.copy(excludedFolders = it.excludedFolders - path,
            pinnedFolders = if (path in was.pinnedFolders && path !in it.pinnedFolders) it.pinnedFolders + path else it.pinnedFolders) }
    }
}

internal fun toggleFolder(vm: com.sushant.tarang.ui.MainVm, path: String, on: Boolean, all: List<Folder>) {
    vm.setSettings { st ->
        // the first change freezes today's defaults into an explicit list
        val base = if (st.foldersCustomized) st.excludedFolders else all.map { it.path }.filter { Prefs.hiddenByDefault(it) }.toSet()
        st.copy(foldersCustomized = true, excludedFolders = if (on) base + path else base - path)
    }
}
