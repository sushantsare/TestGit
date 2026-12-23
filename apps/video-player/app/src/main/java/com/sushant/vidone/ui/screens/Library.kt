@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.vidone.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import com.sushant.vidone.ui.theme.VpShapes

enum class LibTab { FOLDERS, ALL, RECENT }
enum class VFilter { ALL, UNWATCHED, PROGRESS, HD }

fun sortVideos(list: List<Video>, s: Settings): List<Video> {
    val c: Comparator<Video> = when (s.sortBy) {
        SortBy.NAME -> NaturalOrder.by { it.e.title }
        SortBy.DATE -> compareBy { it.e.dateAdded }
        SortBy.SIZE -> compareBy { it.e.size }
        SortBy.LENGTH -> compareBy { it.e.durationMs }
        SortBy.LAST_PLAYED -> compareBy { it.state?.lastPlayedAt ?: 0 }
    }
    return if (s.sortAsc) list.sortedWith(c) else list.sortedWith(c.reversed())
}

fun sortFolders(list: List<Folder>, s: Settings): List<Folder> {
    val c: Comparator<Folder> = when (s.sortBy) {
        SortBy.NAME -> NaturalOrder.by { it.name }
        SortBy.DATE -> compareBy { it.latest }
        SortBy.SIZE -> compareBy { it.size }
        SortBy.LENGTH -> compareBy { it.videos.sumOf { v -> v.e.durationMs } }
        SortBy.LAST_PLAYED -> compareBy { it.videos.maxOfOrNull { v -> v.state?.lastPlayedAt ?: 0 } ?: 0 }
    }
    // Courses first, then by the chosen sort
    val sorted = if (s.sortAsc) list.sortedWith(c) else list.sortedWith(c.reversed())
    return sorted.sortedByDescending { it.isCourse }
}

/**
 * Library (mockups-mx-format/mx-01): search bar app bar, big "Library" headline, connected Folders / All videos /
 * Recent group, Continue-watching hero, folders as an Expressive grouped list, and MX's bottom-right resume button
 * that slides in once the hero has scrolled away.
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
    var tab by rememberSaveable { mutableStateOf(LibTab.FOLDERS) }
    var sortSheet by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<Video?>(null) }
    var menuQueue by remember { mutableStateOf<List<Video>>(emptyList()) }
    var folderMenu by remember { mutableStateOf<Folder?>(null) }
    var selectedFolder by rememberSaveable { mutableStateOf<String?>(null) }
    val expanded = isExpanded()
    val legacy = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.hasAccess.value = Access.has(ctx)
        if (!vm.hasAccess.value && ctx is Activity && !ctx.shouldShowRequestPermissionRationale(android.Manifest.permission.READ_EXTERNAL_STORAGE)) Access.openAppSettings(ctx)
        if (vm.hasAccess.value) vm.rescan()
    }

    val visibleFolders = remember(lib, s) { sortFolders(lib.folders.filter { s.showHiddenFolders || it.path !in lib.hiddenFolders }, s) }
    val visibleVideos = remember(lib, s) { lib.videos.filter { s.showHiddenFolders || it.e.folder !in lib.hiddenFolders } }
    val cont = remember(lib) { visibleVideos.filter { it.inProgress }.maxByOrNull { it.state?.lastPlayedAt ?: 0 } }
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    // the resume button only shows once the Continue-watching card is off screen (never the same action twice)
    val heroGone by remember(cont, tab, s.libraryGrid) {
        derivedStateOf {
            cont == null || tab != LibTab.FOLDERS ||
                (if (s.libraryGrid) gridState.firstVisibleItemIndex > 0 else listState.firstVisibleItemIndex > 0)
        }
    }

    TabScaffold(vm, "home", fab = { if (hasAccess) ResumeFab(vm, visible = heroGone) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Spacer(Modifier.height(sp.s))
            // title row first (sort + list/grid), then the search box (no Private entry here: Settings only)
            val shown = lib.folders
            val total = stringResource(R.string.total_on_phone, pluralStringResourceSafe(R.plurals.videos_count, shown.sumOf { it.count }), Fmt.size(shown.sumOf { it.size }))
            Headline(stringResource(R.string.library), subtitle = if (lib.loaded && shown.isNotEmpty()) total else null) {
                IconButton(onClick = { sortSheet = true }, modifier = Modifier.testTag("sort")) { Icon(Icons.AutoMirrored.Outlined.Sort, stringResource(R.string.sort_view)) }
                // one list/grid switch for the whole Library: Folders uses the folder view, All videos / Recent the video view
                val grid = if (tab == LibTab.FOLDERS) s.libraryGrid else s.folderGrid
                IconButton(onClick = {
                    vm.updateSettings { x -> if (tab == LibTab.FOLDERS) x.copy(libraryGrid = !x.libraryGrid) else x.copy(folderGrid = !x.folderGrid) }
                }, modifier = Modifier.testTag("toggleView")) {
                    Icon(if (grid) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView, stringResource(if (grid) R.string.show_as_list else R.string.show_as_grid))
                }
            }
            SearchPill(stringResource(R.string.search_hint), onClick = { nav.navigate("search") })
            Spacer(Modifier.height(sp.m)) // breathing room before the Folders / All videos / Recent buttons
            ConnectedChoice(
                listOf(stringResource(R.string.tab_folders), stringResource(R.string.tab_all), stringResource(R.string.tab_recent)),
                tab.ordinal, "libtab",
            ) { tab = LibTab.entries[it] }
            Spacer(Modifier.height(sp.m))
            if (!hasAccess) {
                EmptyState(Icons.Outlined.FolderOff, stringResource(R.string.no_access_t), stringResource(R.string.no_access_b),
                    modifier = Modifier.padding(top = sp.xl), action = stringResource(R.string.allow_access),
                    onAction = { if (!Access.openAllFilesPage(ctx)) legacy.launch(Access.legacyPermissions) })
                return@Column
            }
            PullToRefreshBox(isRefreshing = scanning, onRefresh = { vm.rescan() }, modifier = Modifier.fillMaxSize()) {
                when (tab) {
                    LibTab.FOLDERS -> {
                        if (lib.loaded && visibleFolders.isEmpty() && !scanning) {
                            EmptyState(Icons.Outlined.VideoLibrary, stringResource(R.string.no_videos_t), stringResource(R.string.no_videos_b),
                                modifier = Modifier.padding(top = sp.xl), action = stringResource(R.string.rescan), onAction = { vm.rescan() })
                        } else if (expanded) {
                            val sel = selectedFolder?.let { p -> visibleFolders.firstOrNull { it.path == p } } ?: visibleFolders.firstOrNull()
                            Row(Modifier.fillMaxSize()) {
                                FolderList(Modifier.widthIn(max = Dimens.contentMaxWidth / 2).fillMaxHeight(), visibleFolders, cont, vm, s, selected = sel?.path, listState, gridState,
                                    onOpen = { selectedFolder = it.path }, onMenu = { folderMenu = it }, onToggleView = { vm.updateSettings { x -> x.copy(libraryGrid = !x.libraryGrid) } })
                                if (sel != null) FolderContent(vm, sel, Modifier.weight(1f), onMenu = { v, q -> menuFor = v; menuQueue = q })
                            }
                        } else {
                            FolderList(Modifier.fillMaxSize(), visibleFolders, cont, vm, s, selected = null, listState, gridState,
                                onOpen = { nav.navigate("folder/" + enc(it.path)) }, onMenu = { folderMenu = it }, onToggleView = { vm.updateSettings { x -> x.copy(libraryGrid = !x.libraryGrid) } })
                        }
                    }

                    LibTab.ALL -> AllVideos(vm, visibleVideos, s, onMenu = { v, q -> menuFor = v; menuQueue = q })

                    LibTab.RECENT -> RecentList(vm, onMenu = { v, q -> menuFor = v; menuQueue = q })
                }
            }
        }
    }
    if (sortSheet) SortSheet(vm, s) { sortSheet = false }
    menuFor?.let { v -> VideoMenu(vm, v, menuQueue) { menuFor = null } }
    folderMenu?.let { f -> FolderMenu(vm, f.path, f.isCourse) { folderMenu = null } }
}

/** Continue-watching hero: big indigo card, thumbnail, title, wavy progress and a cookie-shaped play button. */
@UnstableApi
@Composable
fun ContinueCard(v: Video, vm: MainVm, label: String = stringResource(R.string.continue_watching)) {
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val vp = LocalVp.current
    val lib by vm.library.collectAsStateWithLifecycle()
    val play = { val f = lib.folder(v.e.folder); val q = f?.let { vm.folderQueue(it) } ?: listOf(v); vm.play(ctx, q, q.indexOf(v).coerceAtLeast(0)) }
    val heroBg = MaterialTheme.colorScheme.primaryContainer
    val heroInk = MaterialTheme.colorScheme.onPrimaryContainer
    Column(
        Modifier.padding(horizontal = sp.l).fillMaxWidth().clip(VpShapes.hero).background(heroBg).clickable(onClick = play).padding(sp.l).testTag("continue"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Thumb(v, Dimens.heroThumbW, Dimens.heroThumbH, progress = 0f, shape = VpShapes.tile)
            Spacer(Modifier.width(sp.m + sp.xxs))
            Column(Modifier.weight(1f)) {
                Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = heroInk)
                Text(v.e.title, style = MaterialTheme.typography.titleLarge, color = heroInk, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val speed = v.state?.speed ?: 1f
                Text(stringResource(R.string.x_of_y, Fmt.duration(v.state?.positionMs ?: 0), Fmt.duration(v.e.durationMs)) + if (speed != 1f) " · ${Fmt.speed(speed)}" else "",
                    style = MaterialTheme.typography.bodySmall, color = heroInk)
            }
        }
        Spacer(Modifier.height(sp.m))
        Row(verticalAlignment = Alignment.CenterVertically) {
            WavyBar(v.progress, Modifier.weight(1f).height(Dimens.progressH), color = vp.saffron, track = heroInk.copy(alpha = 0.25f))
            Spacer(Modifier.width(sp.l))
            SaffronPlay(play, stringResource(R.string.resume_x, v.e.title))
        }
    }
}

@UnstableApi
@Composable
private fun FolderList(modifier: Modifier, folders: List<Folder>, cont: Video?, vm: MainVm, s: Settings, selected: String?,
    listState: LazyListState, gridState: LazyGridState,
    onOpen: (Folder) -> Unit, onMenu: (Folder) -> Unit, onToggleView: () -> Unit) {
    val sp = LocalSpacing.current
    val total = folders.sumOf { it.count }
    if (s.libraryGrid) {
        LazyVerticalGrid(GridCells.Adaptive(Dimens.illustrationFirst - sp.l), modifier, state = gridState,
            contentPadding = PaddingValues(start = sp.m, end = sp.m, bottom = Dimens.resumeFab + sp.xl), horizontalArrangement = Arrangement.spacedBy(sp.s), verticalArrangement = Arrangement.spacedBy(sp.s)) {
            if (cont != null) item(span = { GridItemSpan(maxLineSpan) }) { Column { ContinueCard(cont, vm); Spacer(Modifier.height(sp.l)) } }
            item(span = { GridItemSpan(maxLineSpan) }) { FolderCountHeader(folders.size, total, s.libraryGrid, onToggleView) }
            items(folders, key = { it.path }) { f -> FolderCell(f, selected == f.path, { onOpen(f) }, { onMenu(f) }) }
        }
    } else {
        LazyColumn(modifier, state = listState, contentPadding = PaddingValues(bottom = Dimens.resumeFab + sp.xl)) {
            if (cont != null) item(key = "hero") { ContinueCard(cont, vm); Spacer(Modifier.height(sp.l)) }
            item(key = "count") { FolderCountHeader(folders.size, total, s.libraryGrid, onToggleView) }
            item(key = "folders") {
                GroupedList(folders, key = { it.path }) { f, shape -> GroupRow(shape) { FolderRow(f, selected == f.path, { onOpen(f) }, { onMenu(f) }) } }
            }
        }
    }
}

@Composable
private fun FolderCountHeader(folders: Int, videos: Int, grid: Boolean, onToggle: () -> Unit) {
    val sp = LocalSpacing.current
    // count only: the list/grid switch lives next to Sort in the title row
    SectionLabel(pluralStringResourceSafe(R.plurals.folders_count, folders) + " · " + pluralStringResourceSafe(R.plurals.videos_count, videos))
}

@Composable
fun pluralStringResourceSafe(id: Int, n: Int): String = androidx.compose.ui.res.pluralStringResource(id, n, n)

@Composable
private fun FolderRow(f: Folder, selected: Boolean, onClick: () -> Unit, onMenu: () -> Unit) {
    val vp = LocalVp.current
    val sp = LocalSpacing.current
    Row(Modifier.fillMaxWidth().heightIn(min = Dimens.listRowMin).background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
        .clickable(onClick = onClick).padding(start = sp.m + sp.xxs, end = sp.xs, top = sp.m, bottom = sp.m).testTag("folder:${f.name}"), verticalAlignment = Alignment.CenterVertically) {
        FolderIcon(f)
        Spacer(Modifier.width(sp.m + sp.xxs))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(f.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (f.isCourse) { Spacer(Modifier.width(sp.s)); Badge(stringResource(R.string.course_badge), vp.info, vp.onInfo) } else if (f.newCount > 0) { Spacer(Modifier.width(sp.s)); Badge(stringResource(R.string.n_new, f.newCount)) }
            }
            val sub = pluralStringResourceSafe(if (f.isCourse) R.plurals.lectures_count else R.plurals.videos_count, f.count) +
                if (f.isCourse) " · " + stringResource(R.string.pct_done, f.percent) else " · " + Fmt.size(f.size)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (f.isCourse) MiniBar(f.percent / 100f, Modifier.padding(top = sp.s).width(Dimens.illustrationFirst - sp.xxl))
        }
        IconButton(onClick = onMenu) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_options_for, f.name), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Folder icon on an Expressive shape (cookie, clover, sunny...), stable per folder. */
@Composable
fun FolderIcon(f: Folder, size: Dp = Dimens.folderShape) {
    val vp = LocalVp.current
    val n = f.name.lowercase()
    val icon = when {
        f.isCourse -> Icons.Outlined.School
        "camera" in n || "dcim" in n -> Icons.Outlined.PhotoCamera
        "whatsapp" in n -> Icons.Outlined.Chat
        "download" in n -> Icons.Outlined.Download
        "movie" in n -> Icons.Outlined.Movie
        "telegram" in n -> Icons.Outlined.Send
        "screen" in n -> Icons.Outlined.ScreenshotMonitor
        "private" in n -> Icons.Outlined.Lock
        else -> Icons.Outlined.Folder
    }
    val (bg, fg) = if (f.isCourse) vp.info to vp.onInfo else MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    ShapedIcon(icon, VpShapes.folderIcon(f.path.hashCode()), bg, fg, size)
}

@Composable
private fun FolderCell(f: Folder, selected: Boolean, onClick: () -> Unit, onMenu: () -> Unit) {
    val vp = LocalVp.current
    val sp = LocalSpacing.current
    Column(Modifier.clip(VpShapes.tile).background(vp.card).then(if (selected) Modifier.border(Dimens.border * 2, MaterialTheme.colorScheme.primary, VpShapes.tile) else Modifier)
        .clickable(onClick = onClick).padding(sp.s).testTag("folder:${f.name}")) {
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
            Column(Modifier.weight(1f).padding(top = sp.s, start = sp.xxs)) {
                Text(f.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(pluralStringResourceSafe(R.plurals.videos_count, f.count) + if (f.isCourse) " · ${f.percent}%" else "",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            IconButton(onClick = onMenu, modifier = Modifier.size(Dimens.touchTarget)) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_options_for, f.name), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@UnstableApi
@Composable
private fun AllVideos(vm: MainVm, videos: List<Video>, s: Settings, onMenu: (Video, List<Video>) -> Unit) {
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    var filter by rememberSaveable { mutableStateOf(VFilter.ALL) }
    val list = remember(videos, s, filter) {
        sortVideos(videos.filter {
            when (filter) {
                VFilter.ALL -> true; VFilter.UNWATCHED -> !it.watched && !it.inProgress; VFilter.PROGRESS -> it.inProgress
                VFilter.HD -> minOf(it.e.width, it.e.height) >= 1000
            }
        }, s)
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = sp.l), horizontalArrangement = Arrangement.spacedBy(sp.s)) {
            listOf(VFilter.ALL to R.string.f_all, VFilter.UNWATCHED to R.string.f_unwatched, VFilter.PROGRESS to R.string.f_progress, VFilter.HD to R.string.f_hd).forEach { (f, label) ->
                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(stringResource(label)) }, shape = if (filter == f) VpShapes.chipOn else VpShapes.chip,
                    modifier = Modifier.testTag("filter_${f.name}"))
            }
        }
        // count only: the list/grid switch is the one next to Sort at the top (it follows the open tab)
        SectionLabel(pluralStringResourceSafe(R.plurals.videos_count, list.size) + " · " + sortLabel(s))
        if (list.isEmpty()) {
            EmptyState(Icons.Outlined.SearchOff, stringResource(R.string.no_match_t), stringResource(R.string.no_match_b),
                action = stringResource(R.string.clear_filters), onAction = { filter = VFilter.ALL })
        } else {
            VideoListOrGrid(list, s.folderGrid, onPlay = { v -> vm.play(ctx, list, list.indexOf(v)) }, onMenu = { v -> onMenu(v, list) })
        }
    }
}

@Composable
fun sortLabel(s: Settings): String = stringResource(when (s.sortBy) {
    SortBy.NAME -> if (s.sortAsc) R.string.s_name_az else R.string.s_name_za
    SortBy.DATE -> if (s.sortAsc) R.string.s_oldest else R.string.s_newest
    SortBy.SIZE -> if (s.sortAsc) R.string.s_smallest else R.string.s_largest
    SortBy.LENGTH -> if (s.sortAsc) R.string.s_shortest else R.string.s_longest
    SortBy.LAST_PLAYED -> R.string.s_last_played
})

/** Videos as an Expressive grouped list of cards, or a grid of cards. */
@Composable
fun VideoListOrGrid(list: List<Video>, grid: Boolean, onPlay: (Video) -> Unit, onMenu: (Video) -> Unit, header: (@Composable () -> Unit)? = null,
    selection: Set<String>? = null, onLongPress: ((Video) -> Unit)? = null, bottomSpace: Dp = Dimens.resumeFab + LocalSpacing.current.xl) {
    val sp = LocalSpacing.current
    if (grid) {
        LazyVerticalGrid(GridCells.Adaptive(Dimens.illustrationFirst - sp.s), Modifier.fillMaxSize(), contentPadding = PaddingValues(start = sp.m, end = sp.m, bottom = bottomSpace),
            horizontalArrangement = Arrangement.spacedBy(sp.s), verticalArrangement = Arrangement.spacedBy(sp.s)) {
            if (header != null) item(span = { GridItemSpan(maxLineSpan) }) { header() }
            items(list, key = { it.key }) { v -> VideoCell(v, { onPlay(v) }, { onMenu(v) }, onLongClick = onLongPress?.let { f -> { f(v) } }, selected = selection?.contains(v.key)) }
        }
    } else {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomSpace)) {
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
        Box(Modifier.padding(horizontal = sp.l, vertical = Dimens.groupGap / 2)) {
            GroupRow(VpShapes.groupItem(i, list.size)) {
                if (sub != null) {
                    VideoRow(v, { onPlay(v) }, { onMenu(v) }, sub = sub(v), onLongClick = onLongPress?.let { f -> { f(v) } }, selected = selection?.contains(v.key), card = true, highlight = highlight)
                } else {
                    VideoRow(v, { onPlay(v) }, { onMenu(v) }, onLongClick = onLongPress?.let { f -> { f(v) } }, selected = selection?.contains(v.key), card = true, highlight = highlight)
                }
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
        EmptyState(Icons.Outlined.History, stringResource(R.string.no_recent_t), stringResource(R.string.no_recent_b), Modifier.padding(top = sp.xl))
        return
    }
    val vids = recent.map { st -> lib.video(st.key) ?: Video(VideoEntity(st.key, st.uri, "", st.title, st.title, st.durationMs, 0, 0, 0, st.lastPlayedAt, 0), st) }
    val groups = vids.indices.groupBy { Fmt.relativeDay(recent[it].lastPlayedAt) }
    val shared = stringResource(R.string.shared_folder)
    val link = stringResource(R.string.link)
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
                    vm.playItems(ctx, listOf(com.sushant.vidone.playback.PlayItem(st.key, st.uri, st.title, isStream = !st.key.startsWith("/"))), 0)
                }
            }, onMenu = { v -> if (lib.video(v.key) != null) onMenu(v, listOf(v)) },
                sub = { v ->
                    if (v.e.folder.isNotEmpty()) {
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

@UnstableApi
@Composable
fun RecentTabScreen(vm: MainVm) {
    var menuFor by remember { mutableStateOf<Video?>(null) }
    TabScaffold(vm, "recent", topBar = { TabTopBar(stringResource(R.string.tab_recent)) }, fab = { ResumeFab(vm) }) { pad ->
        Box(Modifier.padding(pad)) { RecentList(vm) { v, _ -> menuFor = v } }
    }
    menuFor?.let { VideoMenu(vm, it, listOf(it)) { menuFor = null } }
}

@UnstableApi
@Composable
private fun SortSheet(vm: MainVm, s: Settings, onDismiss: () -> Unit) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val tabs by vm.navTabs.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = LocalVp.current.card, shape = VpShapes.sheet) {
        Column(Modifier.padding(bottom = sp.xl)) {
            Text(stringResource(R.string.sort_view), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = sp.xl, bottom = sp.s))
            listOf(SortBy.NAME to R.string.sort_name, SortBy.DATE to R.string.sort_date, SortBy.SIZE to R.string.sort_size, SortBy.LENGTH to R.string.sort_length, SortBy.LAST_PLAYED to R.string.sort_last).forEach { (k, l) ->
                Row(Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget).clickable { vm.updateSettings { it.copy(sortBy = k) } }.padding(horizontal = sp.xl).testTag("sort_${k.name}"), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = s.sortBy == k, onClick = null); Spacer(Modifier.width(sp.m + sp.xxs)); Text(stringResource(l), style = MaterialTheme.typography.bodyLarge)
                }
            }
            Spacer(Modifier.height(sp.s))
            ConnectedChoice(listOf(stringResource(R.string.desc_first), stringResource(R.string.asc_first)), if (s.sortAsc) 1 else 0, "sortdir") { i ->
                vm.updateSettings { it.copy(sortAsc = i == 1) }
            }
            GroupTitle(stringResource(R.string.view))
            ConnectedChoice(listOf(stringResource(R.string.list), stringResource(R.string.grid)), if (s.libraryGrid) 1 else 0, "viewmode") { i ->
                vm.updateSettings { it.copy(libraryGrid = i == 1, folderGrid = i == 1) }
            }
            Spacer(Modifier.height(sp.s))
            SettingRow(Icons.Outlined.VisibilityOff, stringResource(R.string.show_hidden_folders), checked = s.showHiddenFolders, tag = "show_hidden") { vm.updateSettings { it.copy(showHiddenFolders = !it.showHiddenFolders) } }
            SettingRow(Icons.Outlined.Refresh, stringResource(R.string.rescan), tag = "rescan") { vm.rescan(); onDismiss() }
            if (tabs.none { it.route == "network" }) SettingRow(Icons.Outlined.Lan, stringResource(R.string.open_network), chevron = true) { onDismiss(); nav.navigate("network") }
            if (tabs.none { it.route == "playlists" }) SettingRow(Icons.Outlined.PlaylistPlay, stringResource(R.string.open_playlists), chevron = true) { onDismiss(); nav.navigate("playlists") }
            if (tabs.none { it.route == "courses" }) SettingRow(Icons.Outlined.School, stringResource(R.string.open_courses), chevron = true) { onDismiss(); nav.navigate("courses") }
        }
    }
}
