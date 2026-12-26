@file:OptIn(ExperimentalMaterial3Api::class)

package com.sushant.vidone.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.sushant.vidone.R
import com.sushant.vidone.data.*
import com.sushant.vidone.playback.PlayItem
import com.sushant.vidone.ui.*
import com.sushant.vidone.ui.components.*
import com.sushant.vidone.ui.theme.Dimens
import com.sushant.vidone.ui.theme.LocalSpacing
import com.sushant.vidone.ui.theme.LocalVp
import com.sushant.vidone.ui.theme.Sym
import com.sushant.vidone.ui.theme.VpShapes

/** Inside a folder: medium flexible bar (name + "12 videos · 1.8 GB"), folder search, shuffle, ⋮; segmented rows. */
@UnstableApi
@Composable
fun FolderScreen(vm: MainVm, path: String) {
    val lib by vm.library.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val folder = lib.folder(path)
    var menuFor by remember { mutableStateOf<Video?>(null) }
    var menuQueue by remember { mutableStateOf<List<Video>>(emptyList()) }
    var folderMenu by remember { mutableStateOf(false) }
    var selection by rememberSaveable { mutableStateOf(setOf<String>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var sortSheet by remember { mutableStateOf(false) }
    val fabScroll = rememberFabScroll()
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val selecting = selection.isNotEmpty()
    BackHandler(selecting) { selection = emptySet() }

    if (selecting) {
        val chosen = folder?.videos?.filter { it.key in selection }.orEmpty()
        InnerScaffold(pluralStringResourceSafe(R.plurals.selected_count, selection.size), onBack = { selection = emptySet() }, actions = {
            IconButton(onClick = { selection = folder?.videos?.map { it.key }?.toSet().orEmpty() }, modifier = Modifier.testTag("select_all")) { Icon(Sym.SelectAll, stringResource(R.string.select_all)) }
            IconButton(onClick = { vm.share(ctx, chosen) }, modifier = Modifier.testTag("share_sel")) { Icon(Sym.Share, stringResource(R.string.share)) }
            IconButton(onClick = { confirmDelete = true }, modifier = Modifier.testTag("delete_sel")) { Icon(Sym.Delete, stringResource(R.string.delete)) }
        }) { pad ->
            Box(Modifier.padding(pad)) { if (folder != null) FolderContent(vm, folder, Modifier.fillMaxSize(), selection = selection, onSelect = { k -> selection = if (k in selection) selection - k else selection + k }, onMenu = { _, _ -> }) }
        }
        if (confirmDelete) {
            ConfirmDialog(stringResource(R.string.delete_q), pluralStringResourceSafe(R.plurals.delete_n_body, chosen.size), stringResource(R.string.delete),
                onDismiss = { confirmDelete = false }) { confirmDelete = false; vm.delete(chosen) { selection = emptySet() } }
        }
        return
    }

    val total = folder?.let { pluralStringResourceSafe(R.plurals.videos_count, it.count) + " · " + Fmt.size(it.size) }
    InnerScaffold(Fmt.folderName(path), subtitle = total, actions = {
        // searches this folder only (the Library search covers everything)
        IconButton(onClick = { nav.navigate("search?folder=" + enc(path)) }, modifier = Modifier.testTag("folder_search")) { Icon(Sym.Search, stringResource(R.string.search_folder)) }
        if (folder != null && folder.videos.size > 1) {
            SortButton { sortSheet = true }
            IconButton(onClick = { val q = vm.folderQueue(folder).shuffled(); vm.play(ctx, q, 0) }, modifier = Modifier.testTag("shuffle")) {
                Icon(Sym.Shuffle, stringResource(R.string.shuffle_play))
            }
        }
        IconButton(onClick = { folderMenu = true }, modifier = Modifier.testTag("folderMenu")) { Icon(Sym.MoreVert, stringResource(R.string.more_options)) }
    }, fab = { ResumeFab(vm, fabScroll) }, fabScroll = fabScroll) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            if (folder == null) {
                EmptyState(Sym.FolderOff, stringResource(R.string.folder_empty_t), stringResource(R.string.folder_empty_b), Modifier.padding(top = LocalSpacing.current.xxl))
            } else {
                FolderContent(vm, folder, Modifier.fillMaxSize(), onMenu = { v, q -> menuFor = v; menuQueue = q },
                    onSelect = { k -> selection = selection + k })
            }
        }
    }
    menuFor?.let { VideoMenu(vm, it, menuQueue) { menuFor = null } }
    if (sortSheet) FolderSortSheet(vm, s, path) { sortSheet = false }
    if (folderMenu) {
        FolderMenu(vm, path, showGridToggle = true, onSelect = folder?.videos?.firstOrNull()?.let { v -> { selection = setOf(v.key) } }) { folderMenu = false }
    }
}

@Composable
private fun SortButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.testTag("folder_sort")) { Icon(Sym.Sort, stringResource(R.string.sort_folder)) }
}

/** Sorts this folder only; what plays next follows the new order from the next video you open here. */
@UnstableApi
@Composable
private fun FolderSortSheet(vm: MainVm, s: Settings, path: String, onDismiss: () -> Unit) {
    SortSheet(s.sortOf(path), onPick = { p -> vm.updateSettings { it.withFolderSort(path, p) } }, onDismiss = onDismiss, folder = Fmt.folderName(path))
}

/** Videos of one folder. In the tablet's side pane ([title] = true) the folder's name and size sit above the list. */
@UnstableApi
@Composable
fun FolderContent(vm: MainVm, folder: Folder, modifier: Modifier, onMenu: (Video, List<Video>) -> Unit,
    selection: Set<String>? = null, onSelect: ((String) -> Unit)? = null, title: Boolean = false) {
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val s by vm.settings.collectAsStateWithLifecycle()
    var sortSheet by remember(folder.path) { mutableStateOf(false) }
    if (sortSheet) FolderSortSheet(vm, s, folder.path) { sortSheet = false }
    // what you see is what plays: one list for the screen and the queue
    val list = remember(folder, s) { vm.folderQueue(folder, s) }
    val header: (@Composable () -> Unit)? = if (!title) {
        null
    } else {
        {
            // name and count on one line; the count drops below when the name or the font is long
            Row(Modifier.fillMaxWidth().padding(start = sp.xl, end = sp.l), verticalAlignment = Alignment.CenterVertically) {
                FlowRow(Modifier.weight(1f).padding(vertical = sp.xs), horizontalArrangement = Arrangement.spacedBy(sp.m)) {
                    Text(folder.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.alignByBaseline())
                    Text(pluralStringResourceSafe(R.plurals.videos_count, folder.count) + " · " + Fmt.size(folder.size), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.alignByBaseline())
                }
                if (folder.videos.size > 1) SortButton { sortSheet = true }
            }
        }
    }
    Column(modifier) {
        if (list.isEmpty()) {
            EmptyState(Sym.VideoLibrary, stringResource(R.string.folder_empty_t), stringResource(R.string.folder_empty_b))
        } else {
            VideoListOrGrid(list, s.folderGrid,
                onPlay = { v -> if (selection != null) onSelect?.invoke(v.key) else vm.play(ctx, list, list.indexOf(v).coerceAtLeast(0)) },
                onMenu = { v -> onMenu(v, list) }, header = header, selection = selection,
                // long-press selects (folder page); in the tablet side pane, where there is no selection mode, it opens the menu
                onLongPress = onSelect?.let { f -> { v: Video -> f(v.key) } } ?: { v: Video -> onMenu(v, list) }, sort = s.sortOf(folder.path))
        }
    }
}

/** A folder's bookmarks as a page (folder ⋮ → Bookmarks). */
@UnstableApi
@Composable
fun FolderBookmarksScreen(vm: MainVm, path: String) {
    InnerScaffold(stringResource(R.string.bookmarks), subtitle = Fmt.folderName(path)) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) { FolderBookmarks(vm, path, Fmt.folderName(path)) }
    }
}

/** All bookmarks of a folder, with export to text or PDF. Tap one to jump to it. */
@UnstableApi
@Composable
private fun FolderBookmarks(vm: MainVm, folderPath: String, title: String) {
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val all by vm.bookmarks.collectAsStateWithLifecycle()
    val lib by vm.library.collectAsStateWithLifecycle()
    val marks = remember(all, folderPath) { all.filter { it.folder == folderPath }.sortedWith(compareBy<BookmarkEntity>({ it.videoTitle }, { it.positionMs })) }
    var edit by remember { mutableStateOf<BookmarkEntity?>(null) }
    var exportMenu by remember { mutableStateOf(false) }
    if (marks.isEmpty()) {
        EmptyState(Sym.BookmarkBorder, stringResource(R.string.no_bookmarks_t), stringResource(R.string.no_bookmarks_b), Modifier.padding(top = sp.xl))
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Dimens.resumeFab + sp.xl)) {
        item {
            SectionLabel(pluralStringResourceSafe(R.plurals.bookmarks_count, marks.size)) {
                Box {
                    TextButton(onClick = { exportMenu = true }, modifier = Modifier.testTag("export")) { Icon(Sym.IosShare, null, Modifier.size(Dimens.iconSmall)); Spacer(Modifier.width(sp.xs)); Text(stringResource(R.string.export)) }
                    DropdownMenu(exportMenu, { exportMenu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.export_pdf)) }, onClick = { exportMenu = false; Export.shareFile(ctx, Export.pdf(ctx, title, marks), "application/pdf") })
                        DropdownMenuItem(text = { Text(stringResource(R.string.export_text)) }, onClick = { exportMenu = false; Export.shareText(ctx, title, Export.text(title, marks)) })
                    }
                }
            }
        }
        item {
            GroupedList(marks, key = { it.id }) { b, shape ->
                GroupRow(shape) {
                    BookmarkRow(b, onClick = {
                        val v = lib.video(b.videoKey)
                        val f = lib.folder(folderPath)
                        if (v != null && f != null) { val q = vm.folderQueue(f); vm.app.engine.open(q.map { it.toItem() }, q.indexOf(v).coerceAtLeast(0), b.positionMs); ctx.startActivity(android.content.Intent(ctx, com.sushant.vidone.PlayerActivity::class.java)) } else vm.playItems(ctx, listOf(PlayItem(b.videoKey, b.videoKey, b.videoTitle)), 0)
                    }, onEdit = { edit = b }, onDelete = { vm.deleteBookmark(b) })
                }
            }
        }
    }
    edit?.let { b -> InputDialog(stringResource(R.string.edit_note), stringResource(R.string.note), b.note, stringResource(R.string.save), 300, onDismiss = { edit = null }) { vm.editBookmark(b, it); edit = null } }
}

@Composable
fun BookmarkRow(b: BookmarkEntity, onClick: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, showVideo: Boolean = true) {
    var menu by remember { mutableStateOf(false) }
    val sp = LocalSpacing.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = Dimens.searchBarHeight + sp.s).padding(start = sp.l + sp.xxs, end = sp.s, top = sp.s, bottom = sp.s).testTag("bookmark:${b.id}"),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(Dimens.avatar).clip(VpShapes.chip).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Text(Fmt.duration(b.positionMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer, maxLines = 1)
        }
        Spacer(Modifier.width(sp.l))
        Column(Modifier.weight(1f)) {
            Text(b.note.ifBlank { stringResource(R.string.no_note) }, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text((if (showVideo) b.videoTitle + " · " else "") + Fmt.duration(b.positionMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Sym.MoreVert, stringResource(R.string.more_options)) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.edit_note)) }, onClick = { menu = false; onEdit() })
                DropdownMenuItem(text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onDelete() })
            }
        }
    }
}
