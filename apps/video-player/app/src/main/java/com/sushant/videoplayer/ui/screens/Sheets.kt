package com.sushant.videoplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.sushant.videoplayer.R
import com.sushant.videoplayer.data.Fmt
import com.sushant.videoplayer.data.Video
import com.sushant.videoplayer.ui.LocalNav
import com.sushant.videoplayer.ui.MainVm
import com.sushant.videoplayer.ui.TabIcons
import com.sushant.videoplayer.ui.components.*
import com.sushant.videoplayer.ui.enc
import com.sushant.videoplayer.ui.theme.Dimens
import com.sushant.videoplayer.ui.theme.LocalSpacing
import com.sushant.videoplayer.ui.theme.LocalVp
import com.sushant.videoplayer.ui.theme.VpShapes

/** Everything you can do with one video: ⋮ sheet plus its follow-up dialogs. */
@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun VideoMenu(vm: MainVm, v: Video, queue: List<Video>, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    var step by remember { mutableStateOf("menu") }
    when (step) {
        "menu" -> ModalBottomSheet(onDismissRequest = onDismiss, containerColor = LocalVp.current.card, shape = VpShapes.sheet) {
            Row(Modifier.padding(start = sp.xl, end = sp.xl, bottom = sp.l), verticalAlignment = Alignment.CenterVertically) {
                Thumb(v, Dimens.thumbCardW, Dimens.thumbCardH, shape = VpShapes.thumbSmall)
                Spacer(Modifier.width(sp.m + sp.xxs))
                Column {
                    Text(v.e.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(listOf(Fmt.duration(v.e.durationMs), Fmt.badge(v.e.width, v.e.height), Fmt.size(v.e.size), Fmt.folderName(v.e.folder)).filter { it.isNotEmpty() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            QuickActions(listOf(
                Triple(Icons.Outlined.PlayArrow, stringResource(R.string.play)) { onDismiss(); vm.play(ctx, queue, queue.indexOf(v).coerceAtLeast(0)) },
                Triple(Icons.Outlined.Tab, stringResource(R.string.add_to_tab)) { step = "tab" },
                Triple(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.playlist_short)) { step = "playlist" },
                Triple(Icons.Outlined.Share, stringResource(R.string.share)) { onDismiss(); vm.share(ctx, listOf(v)) },
            ))
            Spacer(Modifier.height(sp.s))
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = sp.l)) {
                SheetItem(if (v.watched) Icons.Outlined.RemoveDone else Icons.Outlined.DoneAll, stringResource(if (v.watched) R.string.mark_unwatched else R.string.mark_watched)) { vm.setWatched(v, !v.watched); onDismiss() }
                SheetItem(Icons.Outlined.Edit, stringResource(R.string.rename)) { step = "rename" }
                SheetItem(Icons.Outlined.DriveFileMove, stringResource(R.string.move_to_folder)) { step = "move" }
                SheetItem(Icons.Outlined.Lock, stringResource(R.string.hide_private), tag = "menu:hide") { step = "hide" }
                SheetItem(Icons.Outlined.Info, stringResource(R.string.details)) { step = "details" }
                SheetItem(Icons.Outlined.Delete, stringResource(R.string.delete), danger = true, tag = "menu:delete") { step = "delete" }
            }
        }

        "tab" -> AddToTabSheet(vm, "VIDEO", v.key, v.e.title, onDismiss)

        "playlist" -> AddToPlaylistSheet(vm, listOf(v), onDismiss)

        "rename" -> InputDialog(stringResource(R.string.rename), stringResource(R.string.name), v.e.title, stringResource(R.string.rename), 120, onDismiss = onDismiss) {
            if (it.isNotBlank()) vm.rename(v, it); onDismiss()
        }

        "move" -> MoveDialog(vm, v, onDismiss)

        "hide" -> HideConfirm(vm, v, onDismiss)

        "details" -> DetailsDialog(v, onDismiss)

        "delete" -> ConfirmDialog(stringResource(R.string.delete_q), stringResource(R.string.delete_body, v.e.fileName), stringResource(R.string.delete), onDismiss = onDismiss) {
            vm.delete(listOf(v)); onDismiss()
        }
    }
}

@UnstableApi
@Composable
private fun HideConfirm(vm: MainVm, v: Video, onDismiss: () -> Unit) {
    val nav = LocalNav.current
    if (!vm.app.pin.hasPin) {
        ConfirmDialog(stringResource(R.string.set_pin_first_t), stringResource(R.string.set_pin_first_b), stringResource(R.string.set_pin), danger = false, onDismiss = onDismiss) {
            onDismiss(); nav.navigate("private")
        }
    } else {
        ConfirmDialog(stringResource(R.string.hide_q), stringResource(R.string.hide_body), stringResource(R.string.hide), danger = false, onDismiss = onDismiss) {
            vm.hide(v); onDismiss()
        }
    }
}

@Composable
private fun DetailsDialog(v: Video, onDismiss: () -> Unit) {
    val sp = LocalSpacing.current
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.details)) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            listOf(
                stringResource(R.string.d_name) to v.e.fileName,
                stringResource(R.string.d_folder) to v.e.folder,
                stringResource(R.string.d_length) to Fmt.duration(v.e.durationMs),
                stringResource(R.string.d_size) to Fmt.size(v.e.size),
                stringResource(R.string.d_resolution) to (if (v.e.width > 0) "${v.e.width} × ${v.e.height} ${Fmt.badge(v.e.width, v.e.height)}" else "—"),
                stringResource(R.string.d_added) to Fmt.dateTime(v.e.dateAdded),
            ).forEach { (k, value) ->
                Text(k, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = sp.m))
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } })
}

@UnstableApi
@Composable
private fun MoveDialog(vm: MainVm, v: Video, onDismiss: () -> Unit) {
    val sp = LocalSpacing.current
    val folders = remember { vm.repo.folderCandidates().filter { it.path != v.e.folder } }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.move_to_folder)) }, text = {
        Column(Modifier.heightIn(max = Dimens.illustrationFirst * 2 + sp.huge).verticalScroll(rememberScrollState())) {
            folders.forEach { f ->
                Row(Modifier.fillMaxWidth().heightIn(min = Dimens.searchBarHeight).clickable { vm.move(v, f); onDismiss() }.padding(horizontal = sp.xs), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Folder, null, tint = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.width(sp.m))
                    Column { Text(f.name, style = MaterialTheme.typography.bodyLarge); Text(f.path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } })
}

/** Tick which of your own tabs this video / folder / playlist belongs to. */
@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun AddToTabSheet(vm: MainVm, kind: String, ref: String, title: String, onDismiss: () -> Unit) {
    val nav = LocalNav.current
    val tabs by vm.customTabs.collectAsStateWithLifecycle()
    val items by vm.tabItems.collectAsStateWithLifecycle()
    val vp = LocalVp.current
    val sp = LocalSpacing.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = vp.card, shape = VpShapes.sheet) {
        Text(stringResource(R.string.add_to_tab), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = sp.xl))
        Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = sp.xl, end = sp.xl, bottom = sp.m))
        if (tabs.isEmpty()) {
            Text(stringResource(R.string.no_tabs_yet), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = sp.xl, vertical = sp.s))
        }
        tabs.forEach { t ->
            val on = items.any { it.tabId == t.id && it.kind == kind && it.ref == ref }
            val (bg, fg) = vp.cat[t.color.coerceAtLeast(0) % vp.cat.size]
            Row(Modifier.fillMaxWidth().heightIn(min = Dimens.listRowMin - sp.l).clickable { vm.addToTab(t.id, kind, ref, title, !on) }.padding(horizontal = sp.xl).testTag("addtab:${t.name}"), verticalAlignment = Alignment.CenterVertically) {
                ShapedIcon(TabIcons.of(t.icon), VpShapes.folderIcon(t.id.toInt()), bg, fg, Dimens.avatar)
                Spacer(Modifier.width(sp.m + sp.xxs))
                Column(Modifier.weight(1f)) {
                    Text(t.name, style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(if (t.courseView) R.string.your_tab_course else R.string.your_tab), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Checkbox(checked = on, onCheckedChange = null)
            }
        }
        SheetItem(Icons.Outlined.Add, stringResource(R.string.new_tab)) { onDismiss(); nav.navigate("tabedit?id=0&add=" + enc("$kind|$ref|$title")) }
        Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(start = sp.xl, end = sp.xl, top = sp.s, bottom = sp.xl).heightIn(min = Dimens.searchBarHeight).testTag("addtab_done")) { Text(stringResource(R.string.done)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun AddToPlaylistSheet(vm: MainVm, videos: List<Video>, onDismiss: () -> Unit) {
    val lists by vm.playlists.collectAsStateWithLifecycle()
    var naming by remember { mutableStateOf(false) }
    if (naming) {
        InputDialog(stringResource(R.string.new_playlist), stringResource(R.string.name), "", stringResource(R.string.create), 60, onDismiss = onDismiss) {
            if (it.isNotBlank()) vm.newPlaylist(it, videos); onDismiss()
        }
        return
    }
    val sp = LocalSpacing.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = LocalVp.current.card, shape = VpShapes.sheet) {
        Text(stringResource(R.string.add_to_playlist), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = sp.xl, end = sp.xl, bottom = sp.s))
        SheetItem(Icons.Outlined.Add, stringResource(R.string.new_playlist), tag = "new_playlist") { naming = true }
        lists.forEach { p -> SheetItem(Icons.AutoMirrored.Outlined.PlaylistAdd, p.name, tag = "pl:${p.name}") { vm.addToPlaylist(p.id, videos); onDismiss() } }
        Spacer(Modifier.height(sp.l + sp.xs))
    }
}

/** ⋮ menu for a folder. */
@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun FolderMenu(vm: MainVm, path: String, isCourse: Boolean, showGridToggle: Boolean = false, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val s by vm.settings.collectAsStateWithLifecycle()
    var step by remember { mutableStateOf("menu") }
    val lib by vm.library.collectAsStateWithLifecycle()
    val folder = lib.folder(path)
    when (step) {
        "menu" -> ModalBottomSheet(onDismissRequest = onDismiss, containerColor = LocalVp.current.card, shape = VpShapes.sheet) {
            Text(Fmt.folderName(path), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = sp.xl, end = sp.xl, bottom = sp.s))
            if (folder != null && !showGridToggle) SheetItem(Icons.Outlined.PlayArrow, stringResource(R.string.play_all), tag = "menu:playall") { onDismiss(); vm.play(ctx, vm.folderQueue(folder), 0) }
            if (showGridToggle) {
                SheetItem(if (s.folderGrid) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView, stringResource(if (s.folderGrid) R.string.show_as_list else R.string.show_as_grid), tag = "menu:grid") {
                    vm.updateSettings { it.copy(folderGrid = !it.folderGrid) }; onDismiss()
                }
            }
            SheetItem(Icons.Outlined.School, stringResource(if (isCourse) R.string.not_a_course else R.string.mark_course), tag = "menu:course") { vm.setCourse(path, !isCourse); onDismiss() }
            SheetItem(Icons.Outlined.Tab, stringResource(R.string.add_to_tab), tag = "menu:foldertab") { step = "tab" }
            if (folder != null) SheetItem(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.add_all_to_playlist), tag = "menu:folderpl") { step = "playlist" }
            SheetItem(Icons.Outlined.VisibilityOff, stringResource(R.string.hide_folder), tag = "menu:hidefolder") { vm.hideFolder(path); onDismiss() }
            Spacer(Modifier.height(sp.l + sp.xs))
        }

        "tab" -> AddToTabSheet(vm, "FOLDER", path, Fmt.folderName(path), onDismiss)

        "playlist" -> AddToPlaylistSheet(vm, folder?.let { vm.folderQueue(it) }.orEmpty(), onDismiss)
    }
}
