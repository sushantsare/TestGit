@file:OptIn(ExperimentalMaterial3Api::class)

package com.sushant.vidone.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.*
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
import com.sushant.vidone.ui.theme.VpShapes

/** Inside a folder (mockups-mx-format/mx-03): big-thumbnail cards, NEW tags, Play all in the top bar, resume button bottom right. */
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
    var addPl by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val selecting = selection.isNotEmpty()
    BackHandler(selecting) { selection = emptySet() }

    if (selecting) {
        val chosen = folder?.videos?.filter { it.key in selection }.orEmpty()
        InnerScaffold(pluralStringResourceSafe(R.plurals.selected_count, selection.size), onBack = { selection = emptySet() }, actions = {
            IconButton(onClick = { selection = folder?.videos?.map { it.key }?.toSet().orEmpty() }, modifier = Modifier.testTag("select_all")) { Icon(Icons.Outlined.SelectAll, stringResource(R.string.select_all)) }
            IconButton(onClick = { vm.share(ctx, chosen) }, modifier = Modifier.testTag("share_sel")) { Icon(Icons.Outlined.Share, stringResource(R.string.share)) }
            IconButton(onClick = { addPl = true }, modifier = Modifier.testTag("pl_sel")) { Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.add_to_playlist)) }
            IconButton(onClick = { confirmDelete = true }, modifier = Modifier.testTag("delete_sel")) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) }
        }) { pad ->
            Box(Modifier.padding(pad)) { if (folder != null) FolderContent(vm, folder, Modifier.fillMaxSize(), selection = selection, onSelect = { k -> selection = if (k in selection) selection - k else selection + k }, onMenu = { _, _ -> }) }
        }
        if (confirmDelete) {
            ConfirmDialog(stringResource(R.string.delete_q), pluralStringResourceSafe(R.plurals.delete_n_body, chosen.size), stringResource(R.string.delete),
                onDismiss = { confirmDelete = false }) { confirmDelete = false; vm.delete(chosen) { selection = emptySet() } }
        }
        if (addPl) AddToPlaylistSheet(vm, chosen) { addPl = false; selection = emptySet() }
        return
    }

    val total = folder?.let { pluralStringResourceSafe(R.plurals.videos_count, it.count) + " · " + Fmt.size(it.size) }
    InnerScaffold(Fmt.folderName(path), subtitle = total, actions = {
        IconButton(onClick = { nav.navigate("search") }, modifier = Modifier.testTag("folder_search")) { Icon(Icons.Outlined.Search, stringResource(R.string.search)) }
        if (folder != null && folder.videos.isNotEmpty()) {
            IconButton(onClick = { val q = vm.folderQueue(folder); vm.play(ctx, q, 0) }, modifier = Modifier.testTag("play_all")) {
                Icon(Icons.Outlined.PlaylistPlay, stringResource(R.string.play_all))
            }
        }
        IconButton(onClick = { folderMenu = true }, modifier = Modifier.testTag("folderMenu")) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_options)) }
    }, fab = { ResumeFab(vm) }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            if (folder == null) {
                EmptyState(Icons.Outlined.FolderOff, stringResource(R.string.folder_empty_t), stringResource(R.string.folder_empty_b), Modifier.padding(top = LocalSpacing.current.xxl))
            } else {
                FolderContent(vm, folder, Modifier.fillMaxSize(), onMenu = { v, q -> menuFor = v; menuQueue = q },
                    onSelect = { k -> selection = selection + k })
            }
        }
    }
    menuFor?.let { VideoMenu(vm, it, menuQueue) { menuFor = null } }
    if (folderMenu) FolderMenu(vm, path, folder?.isCourse == true, showGridToggle = true) { folderMenu = false }
}

/** Videos of one folder. Course folders get the progress header, Continue button and a Bookmarks view. */
@UnstableApi
@Composable
fun FolderContent(vm: MainVm, folder: Folder, modifier: Modifier, onMenu: (Video, List<Video>) -> Unit,
    selection: Set<String>? = null, onSelect: ((String) -> Unit)? = null) {
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val s by vm.settings.collectAsStateWithLifecycle()
    var view by rememberSaveable(folder.path) { mutableIntStateOf(0) } // 0 lectures, 1 bookmarks
    val list = remember(folder, s) { if (folder.isCourse) vm.folderQueue(folder) else sortVideos(folder.videos, s) }
    val playOrder = remember(folder) { vm.folderQueue(folder) }
    Column(modifier) {
        if (folder.isCourse) {
            CourseHeader(folder) { folder.next?.let { n -> vm.play(ctx, playOrder, playOrder.indexOf(n).coerceAtLeast(0)) } }
            ConnectedChoice(listOf(stringResource(R.string.lectures), stringResource(R.string.bookmarks)), view, "courseview") { view = it }
            Spacer(Modifier.height(sp.s))
        }
        if (folder.isCourse && view == 1) { CourseBookmarks(vm, folder.path, folder.name); return@Column }
        val header: @Composable () -> Unit = {
            SectionLabel(pluralStringResourceSafe(if (folder.isCourse) R.plurals.lectures_count else R.plurals.videos_count, folder.count) + " · " + Fmt.size(folder.size) +
                if (folder.isCourse) "" else " · " + sortLabel(s)) {
                if (selection == null && onSelect != null && list.isNotEmpty()) {
                    TextButton(onClick = { onSelect(list.first().key) }, modifier = Modifier.testTag("select")) {
                        Icon(Icons.Outlined.Checklist, null, Modifier.size(Dimens.iconSmall)); Spacer(Modifier.width(sp.xs)); Text(stringResource(R.string.select))
                    }
                }
            }
        }
        if (list.isEmpty()) {
            EmptyState(Icons.Outlined.VideoLibrary, stringResource(R.string.folder_empty_t), stringResource(R.string.folder_empty_b))
        } else {
            VideoListOrGrid(list, s.folderGrid,
                onPlay = { v -> if (selection != null) onSelect?.invoke(v.key) else vm.play(ctx, playOrder, playOrder.indexOf(v).coerceAtLeast(0)) },
                onMenu = { v -> onMenu(v, playOrder) }, header = header, selection = selection,
                // long-press selects (folder page); in the tablet side pane, where there is no selection mode, it opens the menu
                onLongPress = onSelect?.let { f -> { v: Video -> f(v.key) } } ?: { v: Video -> onMenu(v, playOrder) })
        }
    }
}

/** Course header (Expressive): wavy progress ring, "15 of 24 done", next lecture, Continue + Bookmarks buttons. */
@Composable
fun CourseHeader(folder: Folder, onContinue: () -> Unit) {
    val next = folder.next
    val sp = LocalSpacing.current
    val vp = LocalVp.current
    Column(Modifier.padding(horizontal = sp.l, vertical = sp.xs).fillMaxWidth().clip(VpShapes.hero).background(vp.info).padding(sp.l + sp.xxs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(folder.percent, color = vp.onInfo)
            Spacer(Modifier.width(sp.l))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.course_done_of, folder.done, folder.count).uppercase(), style = MaterialTheme.typography.labelMedium, color = vp.onInfo)
                Text(if (next != null) {
                    stringResource(R.string.next_x, next.e.title)
                } else if (folder.count == 0) {
                    ""
                } else {
                    stringResource(R.string.course_finished)
                },
                    style = MaterialTheme.typography.titleMedium, color = vp.onInfo, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (next != null) {
            Spacer(Modifier.height(sp.m))
            Button(onClick = onContinue, colors = ButtonDefaults.buttonColors(containerColor = vp.saffron, contentColor = vp.onSaffron),
                modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.searchBarHeight).testTag("continueCourse")) {
                Icon(Icons.Outlined.PlayArrow, null); Spacer(Modifier.width(sp.s)); Text(stringResource(R.string.continue_word), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** All bookmarks of a course folder, with export to text or PDF. Tap one to jump to it. */
@UnstableApi
@Composable
fun CourseBookmarks(vm: MainVm, folderPath: String, title: String) {
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val all by vm.bookmarks.collectAsStateWithLifecycle()
    val lib by vm.library.collectAsStateWithLifecycle()
    val marks = remember(all, folderPath) { all.filter { it.folder == folderPath }.sortedWith(compareBy<BookmarkEntity>({ it.videoTitle }, { it.positionMs })) }
    var edit by remember { mutableStateOf<BookmarkEntity?>(null) }
    var exportMenu by remember { mutableStateOf(false) }
    if (marks.isEmpty()) {
        EmptyState(Icons.Outlined.BookmarkBorder, stringResource(R.string.no_bookmarks_t), stringResource(R.string.no_bookmarks_b), Modifier.padding(top = sp.xl))
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Dimens.resumeFab + sp.xl)) {
        item {
            SectionLabel(pluralStringResourceSafe(R.plurals.bookmarks_count, marks.size)) {
                Box {
                    TextButton(onClick = { exportMenu = true }, modifier = Modifier.testTag("export")) { Icon(Icons.Outlined.IosShare, null, Modifier.size(Dimens.iconSmall)); Spacer(Modifier.width(sp.xs)); Text(stringResource(R.string.export)) }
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
            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_options)) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.edit_note)) }, onClick = { menu = false; onEdit() })
                DropdownMenuItem(text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onDelete() })
            }
        }
    }
}
