@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.vidone.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.sushant.vidone.R
import com.sushant.vidone.data.*
import com.sushant.vidone.ui.*
import com.sushant.vidone.ui.components.*
import com.sushant.vidone.ui.theme.Dimens
import com.sushant.vidone.ui.theme.LocalSpacing
import com.sushant.vidone.ui.theme.LocalVp
import com.sushant.vidone.ui.theme.Sym
import com.sushant.vidone.ui.theme.VpShapes

enum class LibTab { FOLDERS, ALL, RECENT }
enum class VFilter { ALL, UNWATCHED, PROGRESS, HD }

fun sortVideos(list: List<Video>, s: SortPick): List<Video> {
    val c: Comparator<Video> = when (s.by) {
        SortBy.NAME -> NaturalOrder.by { it.e.title }
        SortBy.DATE -> compareBy { it.e.dateAdded }
        SortBy.SIZE -> compareBy { it.e.size }
        SortBy.LENGTH -> compareBy { it.e.durationMs }
        SortBy.LAST_PLAYED -> compareBy { it.state?.lastPlayedAt ?: 0 }
    }
    return if (s.asc) list.sortedWith(c) else list.sortedWith(c.reversed())
}

fun sortFolders(list: List<Folder>, s: SortPick): List<Folder> {
    val c: Comparator<Folder> = when (s.by) {
        SortBy.NAME -> NaturalOrder.by { it.name }
        SortBy.DATE -> compareBy { it.latest }
        SortBy.SIZE -> compareBy { it.size }
        SortBy.LENGTH -> compareBy { it.videos.sumOf { v -> v.e.durationMs } }
        SortBy.LAST_PLAYED -> compareBy { it.videos.maxOfOrNull { v -> v.state?.lastPlayedAt ?: 0 } ?: 0 }
    }
    return if (s.asc) list.sortedWith(c) else list.sortedWith(c.reversed())
}

/** Tablets: the folder list takes a little less than half (mockup 17). */
private const val LIST_PANE = 0.45f

/**
 * Home (mockups-1.3): VidOne · lens · gear, the connected Folders / All videos / Recent group, one count line with
 * Sort and List/Grid on the same centre line, a USB card while a drive is plugged in, then the segmented list.
 */
@UnstableApi
@Composable
fun LibraryScreen(vm: MainVm) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val lib by vm.library.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val scanning by vm.scanning.collectAsStateWithLifecycle()
    val hasAccess by vm.hasAccess.collectAsStateWithLifecycle()
    val drives by vm.app.usb.drives.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(LibTab.FOLDERS) }
    var sortSheet by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<Video?>(null) }
    var menuQueue by remember { mutableStateOf<List<Video>>(emptyList()) }
    var folderMenu by remember { mutableStateOf<Folder?>(null) }
    var selectedFolder by rememberSaveable { mutableStateOf<String?>(null) }
    val expanded = isExpanded()
    val fabScroll = rememberFabScroll()
    val legacy = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.hasAccess.value = Access.has(ctx)
        if (!vm.hasAccess.value && ctx is Activity && !ctx.shouldShowRequestPermissionRationale(android.Manifest.permission.READ_EXTERNAL_STORAGE)) Access.openAppSettings(ctx)
        if (vm.hasAccess.value) vm.rescan()
    }

    val visibleFolders = remember(lib, s) { sortFolders(lib.folders.filter { s.showHiddenFolders || it.path !in lib.hiddenFolders }, s.homeSort) }
    val visibleVideos = remember(lib, s) { lib.videos.filter { s.showHiddenFolders || it.e.folder !in lib.hiddenFolders } }

    LaunchedEffect(lib.loaded) { if (lib.loaded) com.sushant.vidone.StartTrace.mark("library_loaded") }
    HomeScaffold(fabScroll, fab = { if (hasAccess) ResumeFab(vm, fabScroll) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            ConnectedChoice(
                listOf(stringResource(R.string.tab_folders), stringResource(R.string.tab_all), stringResource(R.string.tab_recent)),
                tab.ordinal, "libtab",
            ) { tab = LibTab.entries[it]; fabScroll.reset() }
            if (!hasAccess) {
                EmptyState(Sym.FolderOff, stringResource(R.string.no_access_t), stringResource(R.string.no_access_b),
                    modifier = Modifier.padding(top = sp.xl), action = stringResource(R.string.allow_access),
                    onAction = { if (!Access.openAllFilesPage(ctx)) legacy.launch(Access.legacyPermissions) })
                return@Column
            }
            // one count line with the two view actions (Recent has neither: it is always newest first, as a list)
            if (tab != LibTab.RECENT && lib.loaded) {
                val count = if (tab == LibTab.FOLDERS) {
                    pluralStringResourceSafe(R.plurals.folders_count, visibleFolders.size) + " · " + pluralStringResourceSafe(R.plurals.videos_count, visibleFolders.sumOf { it.count }) +
                        " · " + Fmt.size(visibleFolders.sumOf { it.size })
                } else {
                    pluralStringResourceSafe(R.plurals.videos_count, visibleVideos.size) + " · " + Fmt.size(visibleVideos.sumOf { it.e.size })
                }
                // one list/grid switch: Folders uses the folder view, All videos the video view
                CountRow(count, if (tab == LibTab.FOLDERS) s.libraryGrid else s.folderGrid, onSort = { sortSheet = true }) {
                    vm.updateSettings { x -> if (tab == LibTab.FOLDERS) x.copy(libraryGrid = !x.libraryGrid) else x.copy(folderGrid = !x.folderGrid) }
                }
            } else {
                Spacer(Modifier.height(sp.s))
            }
            RefreshBox(refreshing = scanning, onRefresh = { vm.rescan() }, modifier = Modifier.fillMaxSize()) {
                when (tab) {
                    LibTab.FOLDERS -> {
                        if (lib.loaded && visibleFolders.isEmpty() && drives.isEmpty() && !scanning) {
                            EmptyState(Sym.VideoLibrary, stringResource(R.string.no_videos_t), stringResource(R.string.no_videos_b),
                                modifier = Modifier.padding(top = sp.xl), action = stringResource(R.string.rescan), onAction = { vm.rescan() })
                        } else if (expanded) {
                            val sel = selectedFolder?.let { p -> visibleFolders.firstOrNull { it.path == p } } ?: visibleFolders.firstOrNull()
                            Row(Modifier.fillMaxSize()) {
                                FolderList(Modifier.weight(LIST_PANE).fillMaxHeight(), visibleFolders, drives, s, selected = sel?.path,
                                    onOpen = { selectedFolder = it.path }, onMenu = { folderMenu = it })
                                if (sel != null) FolderContent(vm, sel, Modifier.weight(1f - LIST_PANE), title = true, onMenu = { v, q -> menuFor = v; menuQueue = q })
                            }
                        } else {
                            FolderList(Modifier.fillMaxSize(), visibleFolders, drives, s, selected = null,
                                onOpen = { nav.navigate("folder/" + enc(it.path)) }, onMenu = { folderMenu = it })
                        }
                    }

                    LibTab.ALL -> AllVideos(vm, visibleVideos, s, fabScroll, onMenu = { v, q -> menuFor = v; menuQueue = q })

                    LibTab.RECENT -> RecentList(vm, onMenu = { v, q -> menuFor = v; menuQueue = q })
                }
            }
        }
    }
    if (sortSheet) {
        SortSheet(s.homeSort, onPick = { p -> vm.updateSettings { it.copy(sortBy = p.by, sortAsc = p.asc) } }, onDismiss = { sortSheet = false }) {
            Spacer(Modifier.height(sp.s))
            SettingRow(Sym.VisibilityOff, stringResource(R.string.show_hidden_folders), checked = s.showHiddenFolders, tag = "show_hidden") { vm.updateSettings { it.copy(showHiddenFolders = !it.showHiddenFolders) } }
            SettingRow(Sym.Refresh, stringResource(R.string.rescan), tag = "rescan") { vm.rescan(); sortSheet = false }
        }
    }
    menuFor?.let { v -> VideoMenu(vm, v, menuQueue) { menuFor = null } }
    folderMenu?.let { f -> FolderMenu(vm, f.path) { folderMenu = null } }
}

/** "7 folders · 125 videos · 48.6 GB" with Sort and List/Grid, all on one centre line (40 dp tall, 48 dp touch). */
@Composable
fun CountRow(count: String, grid: Boolean, onSort: () -> Unit, onGrid: () -> Unit) {
    val sp = LocalSpacing.current
    Row(Modifier.fillMaxWidth().padding(start = sp.l + sp.xs, end = sp.s, top = sp.xs).height(Dimens.countRow), verticalAlignment = Alignment.CenterVertically) {
        // shrinks to one line at large fonts: the size is the last part and must stay readable
        Box(Modifier.weight(1f)) {
            FitText(count, Modifier.testTag("page_total"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onSort, modifier = Modifier.requiredSize(Dimens.touchTarget).testTag("sort")) { Icon(Sym.Sort, stringResource(R.string.sort_view)) }
        IconButton(onClick = onGrid, modifier = Modifier.requiredSize(Dimens.touchTarget).testTag("toggleView")) {
            Icon(if (grid) Sym.ViewList else Sym.GridView, stringResource(if (grid) R.string.show_as_list else R.string.show_as_grid))
        }
    }
}

@UnstableApi
@Composable
private fun FolderList(modifier: Modifier, folders: List<Folder>, drives: List<UsbDrive>, s: Settings, selected: String?, onOpen: (Folder) -> Unit, onMenu: (Folder) -> Unit) {
    val sp = LocalSpacing.current
    val nav = LocalNav.current
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    TopOnNewSort(s.homeSort) { listState.scrollToItem(0); gridState.scrollToItem(0) }
    if (s.libraryGrid) {
        LazyVerticalGrid(GridCells.Adaptive(Dimens.illustrationFirst - sp.l), modifier, gridState,
            contentPadding = PaddingValues(start = sp.m, end = sp.m, top = sp.xs, bottom = Dimens.resumeFab + sp.xl), horizontalArrangement = Arrangement.spacedBy(sp.s), verticalArrangement = Arrangement.spacedBy(sp.s)) {
            drives.forEach { d -> item(key = "usb${d.id}", span = { GridItemSpan(maxLineSpan) }) { UsbCard(d) { nav.navigate("usb/${enc(d.id)}") } } }
            items(folders, key = { it.path }) { f -> FolderCell(f, selected == f.path, { onOpen(f) }, { onMenu(f) }) }
        }
    } else {
        LazyColumn(modifier, listState, contentPadding = PaddingValues(top = sp.xs, bottom = Dimens.resumeFab + sp.xl)) {
            drives.forEach { d ->
                item(key = "usb${d.id}") { UsbCard(d, Modifier.padding(horizontal = sp.l).padding(bottom = sp.s)) { nav.navigate("usb/${enc(d.id)}") } }
            }
            items(folders.size, key = { folders[it].path }) { i ->
                Box(Modifier.padding(horizontal = sp.l, vertical = ListItemDefaults.SegmentedGap / 2)) {
                    FolderRow(folders[i], ListItemDefaults.segmentedShapes(i, folders.size), selected == folders[i].path, { onOpen(folders[i]) }, { onMenu(folders[i]) })
                }
            }
        }
    }
}

@Composable
fun pluralStringResourceSafe(id: Int, n: Int): String = androidx.compose.ui.res.pluralStringResource(id, n, n)

/** One folder (segmented list item): newest video's frame, name, "24 videos · 6.1 GB", "3 new". Long-press: folder menu. */
@Composable
private fun FolderRow(f: Folder, shapes: ListItemShapes, selected: Boolean, onClick: () -> Unit, onMenu: () -> Unit) {
    val haptics = rememberHaptics()
    SegmentedListItem(
        onClick = onClick, shapes = shapes, onLongClick = { haptics.longPress(); onMenu() }, onLongClickLabel = stringResource(R.string.more_options_for, f.name),
        colors = if (selected) segSelectedColors() else segColors(),
        modifier = Modifier.testTag("folder:${f.name}"),
        leadingContent = { FolderIcon(f) },
        supportingContent = {
            Text(pluralStringResourceSafe(R.plurals.videos_count, f.count) + " · " + Fmt.size(f.size), maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        trailingContent = if (f.newCount > 0) { { Badge(stringResource(R.string.n_new, f.newCount)) } } else null,
    ) { Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/** A folder is shown by its newest video's frame (rounded square, §43.5 #7 real content). */
@Composable
fun FolderIcon(f: Folder, size: Dp = Dimens.folderThumb) {
    val newest = remember(f) { f.videos.maxByOrNull { it.e.dateAdded } }
    Thumb(newest, size, size, showDuration = false, progress = 0f, seed = f.path.hashCode(), shape = VpShapes.thumbSmall)
}

@Composable
private fun FolderCell(f: Folder, selected: Boolean, onClick: () -> Unit, onMenu: () -> Unit) {
    val vp = LocalVp.current
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    Column(Modifier.clip(MaterialTheme.shapes.large).background(if (selected) MaterialTheme.colorScheme.secondaryContainer else vp.card)
        .combinedClickable(onClick = onClick, onLongClick = { haptics.longPress(); onMenu() }).padding(sp.s).testTag("folder:${f.name}")) {
        val sample = f.videos.sortedByDescending { it.e.dateAdded }.take(4)
        BoxWithConstraints {
            val w = (maxWidth - sp.xs) / 2
            Column(Modifier.clip(VpShapes.thumbSmall), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                for (r in 0..1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
                        for (c in 0..1) Thumb(sample.getOrNull(r * 2 + c), w, w * 9 / 16, showDuration = false, progress = 0f, seed = r * 2 + c, shape = VpShapes.badge)
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(top = sp.s, start = sp.xxs, bottom = sp.xs)) {
                Text(f.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(pluralStringResourceSafe(R.plurals.videos_count, f.count) + " · " + Fmt.size(f.size),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@UnstableApi
@Composable
private fun AllVideos(vm: MainVm, videos: List<Video>, s: Settings, fabScroll: FabScroll, onMenu: (Video, List<Video>) -> Unit) {
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    var filter by rememberSaveable { mutableStateOf(VFilter.ALL) }
    val list = remember(videos, s, filter) {
        sortVideos(videos.filter {
            when (filter) {
                VFilter.ALL -> true; VFilter.UNWATCHED -> !it.watched && !it.inProgress; VFilter.PROGRESS -> it.inProgress
                VFilter.HD -> minOf(it.e.width, it.e.height) >= 1000
            }
        }, s.homeSort)
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = sp.l), horizontalArrangement = Arrangement.spacedBy(sp.s)) {
            listOf(VFilter.ALL to R.string.f_all, VFilter.UNWATCHED to R.string.f_unwatched, VFilter.PROGRESS to R.string.f_progress, VFilter.HD to R.string.f_hd).forEach { (f, label) ->
                FilterChip(selected = filter == f, onClick = { filter = f; fabScroll.reset() }, label = { Text(stringResource(label)) }, modifier = Modifier.testTag("filter_${f.name}"))
            }
        }
        Spacer(Modifier.height(sp.s))
        if (list.isEmpty()) {
            EmptyState(Sym.SearchOff, stringResource(R.string.no_match_t), stringResource(R.string.no_match_b),
                action = stringResource(R.string.clear_filters), onAction = { filter = VFilter.ALL })
        } else {
            VideoListOrGrid(list, s.folderGrid, onPlay = { v -> vm.play(ctx, list, list.indexOf(v)) }, onMenu = { v -> onMenu(v, list) }, sort = s.homeSort)
        }
    }
}

/** A new sort starts at the top; without this the list stays with the video that was at the top before. */
@Composable
fun TopOnNewSort(sort: SortPick?, toTop: suspend () -> Unit) {
    var last by rememberSaveable { mutableStateOf(sort?.toString()) }
    LaunchedEffect(sort) { if (sort?.toString() != last) { last = sort?.toString(); toTop() } }
}

/** Videos as an Expressive grouped list of cards, or a grid of cards. */
@Composable
fun VideoListOrGrid(list: List<Video>, grid: Boolean, onPlay: (Video) -> Unit, onMenu: (Video) -> Unit, header: (@Composable () -> Unit)? = null,
    selection: Set<String>? = null, onLongPress: ((Video) -> Unit)? = null, bottomSpace: Dp = Dimens.resumeFab + LocalSpacing.current.xl, sort: SortPick? = null) {
    val sp = LocalSpacing.current
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    TopOnNewSort(sort) { listState.scrollToItem(0); gridState.scrollToItem(0) }
    if (grid) {
        LazyVerticalGrid(GridCells.Adaptive(Dimens.illustrationFirst - sp.s), Modifier.fillMaxSize(), gridState, contentPadding = PaddingValues(start = sp.m, end = sp.m, bottom = bottomSpace),
            horizontalArrangement = Arrangement.spacedBy(sp.s), verticalArrangement = Arrangement.spacedBy(sp.s)) {
            if (header != null) item(span = { GridItemSpan(maxLineSpan) }) { header() }
            items(list, key = { it.key }) { v -> VideoCell(v, { onPlay(v) }, { onMenu(v) }, onLongClick = onLongPress?.let { f -> { f(v) } }, selected = selection?.contains(v.key)) }
        }
    } else {
        LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = PaddingValues(bottom = bottomSpace)) {
            if (header != null) item { header() }
            itemsGrouped(list, onPlay, onMenu, selection, onLongPress)
        }
    }
}

/** Grouped cards inside a LazyColumn: each row is its own lazy item, shaped by its position in the group. */
fun androidx.compose.foundation.lazy.LazyListScope.itemsGrouped(
    list: List<Video>, onPlay: (Video) -> Unit, onMenu: (Video) -> Unit, selection: Set<String>? = null, onLongPress: ((Video) -> Unit)? = null,
    sub: ((Video) -> String)? = null, highlight: String = "",
) {
    items(list.size, key = { list[it].key }) { i ->
        val v = list[i]
        val sp = LocalSpacing.current
        val shapes = ListItemDefaults.segmentedShapes(i, list.size)
        Box(Modifier.padding(horizontal = sp.l, vertical = ListItemDefaults.SegmentedGap / 2)) {
            if (sub != null) {
                VideoRow(v, { onPlay(v) }, { onMenu(v) }, sub = sub(v), onLongClick = onLongPress?.let { f -> { f(v) } }, selected = selection?.contains(v.key), highlight = highlight, shapes = shapes)
            } else {
                VideoRow(v, { onPlay(v) }, { onMenu(v) }, onLongClick = onLongPress?.let { f -> { f(v) } }, selected = selection?.contains(v.key), highlight = highlight, shapes = shapes)
            }
        }
    }
}

/** Recently played, grouped Today / Yesterday / This week / Earlier. Links and shared-folder videos too. */
@UnstableApi
@Composable
fun RecentList(vm: MainVm, onMenu: (Video, List<Video>) -> Unit) {
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val states by vm.states.collectAsStateWithLifecycle()
    val lib by vm.library.collectAsStateWithLifecycle()
    val recent = remember(states) { states.sortedByDescending { it.lastPlayedAt }.take(100) }
    if (recent.isEmpty()) {
        EmptyState(Sym.History, stringResource(R.string.no_recent_t), stringResource(R.string.no_recent_b), Modifier.padding(top = sp.xl))
        return
    }
    val vids = recent.map { st -> lib.video(st.key) ?: Video(VideoEntity(st.key, st.uri, "", st.title, st.title, st.durationMs, 0, 0, 0, st.lastPlayedAt, 0), st) }
    val groups = vids.indices.groupBy { Fmt.relativeDay(recent[it].lastPlayedAt) }
    val shared = stringResource(R.string.shared_folder)
    val link = stringResource(R.string.link)
    val usbName = stringResource(R.string.usb_drive)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Dimens.resumeFab + sp.xl)) {
        groups.forEach { (g, idx) ->
            val label = when (g) { "Today" -> R.string.today; "Yesterday" -> R.string.yesterday; "This week" -> R.string.this_week; else -> R.string.earlier }
            item(key = "h$g") { SectionLabel(stringResource(label), Modifier.padding(top = sp.s)) }
            itemsGrouped(idx.map { vids[it] }, onPlay = { v ->
                val st = recent[vids.indexOf(v)]
                if (lib.video(st.key) != null) {
                    val local = vids.filter { lib.video(it.key) != null }
                    vm.play(ctx, local, local.indexOf(v).coerceAtLeast(0))
                } else {
                    vm.playItems(ctx, listOf(st.toItem()), 0)
                }
            }, onMenu = { v -> if (lib.video(v.key) != null) onMenu(v, listOf(v)) },
                sub = { v ->
                    if (UsbKey.isUsb(v.key)) {
                        usbName
                    } else if (v.e.folder.isNotEmpty()) {
                        Fmt.folderName(v.e.folder)
                    } else if (v.key.startsWith("smb")) {
                        shared
                    } else {
                        link
                    }
                })
        }
    }
}

/** What each sort is called in its two directions: the usual one first ("A to Z", "Newest first"). */
private fun directions(by: SortBy): List<Pair<Boolean, Int>> = when (by) {
    SortBy.NAME -> listOf(true to R.string.dir_az, false to R.string.dir_za)
    SortBy.DATE -> listOf(false to R.string.dir_newest, true to R.string.dir_oldest)
    SortBy.SIZE -> listOf(false to R.string.dir_largest, true to R.string.dir_smallest)
    SortBy.LENGTH -> listOf(false to R.string.dir_longest, true to R.string.dir_shortest)
    SortBy.LAST_PLAYED -> listOf(false to R.string.dir_recent, true to R.string.dir_earliest)
}

/** Sort sheet for the home screen (with [extra] rows) or for one folder ([folder] = its name: only that folder changes). */
@Composable
fun SortSheet(pick: SortPick, onPick: (SortPick) -> Unit, onDismiss: () -> Unit, folder: String? = null, extra: @Composable () -> Unit = {}) {
    val sp = LocalSpacing.current
    // opens in full: half open, the direction buttons would sit under the navigation bar on tablets
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = sp.xl)) {
            Text(stringResource(if (folder == null) R.string.sort_view else R.string.sort_folder), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = sp.xl).padding(bottom = sp.xs))
            if (folder != null) {
                Text(stringResource(R.string.sort_folder_b, folder), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = sp.xl).padding(bottom = sp.s))
            }
            listOf(SortBy.NAME to R.string.sort_name, SortBy.DATE to R.string.sort_date, SortBy.SIZE to R.string.sort_size, SortBy.LENGTH to R.string.sort_length, SortBy.LAST_PLAYED to R.string.sort_last).forEach { (k, l) ->
                // a new kind of sort starts in its usual direction
                Row(Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget)
                    .selectable(selected = pick.by == k, role = androidx.compose.ui.semantics.Role.RadioButton) { if (pick.by != k) onPick(SortPick(k, directions(k).first().first)) }
                    .padding(horizontal = sp.xl).testTag("sort_${k.name}"), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = pick.by == k, onClick = null); Spacer(Modifier.width(sp.m + sp.xxs)); Text(stringResource(l), style = MaterialTheme.typography.bodyLarge)
                }
            }
            Spacer(Modifier.height(sp.s))
            val dirs = directions(pick.by)
            ConnectedChoice(dirs.map { stringResource(it.second) }, dirs.indexOfFirst { it.first == pick.asc }, "sortdir") { i -> onPick(pick.copy(asc = dirs[i].first)) }
            extra()
        }
    }
}
