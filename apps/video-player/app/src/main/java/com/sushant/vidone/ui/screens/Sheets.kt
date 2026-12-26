package com.sushant.vidone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.sushant.vidone.R
import com.sushant.vidone.data.Fmt
import com.sushant.vidone.data.UsbKey
import com.sushant.vidone.data.Video
import com.sushant.vidone.ui.LocalNav
import com.sushant.vidone.ui.MainVm
import com.sushant.vidone.ui.components.*
import com.sushant.vidone.ui.enc
import com.sushant.vidone.ui.theme.Dimens
import com.sushant.vidone.ui.theme.LocalSpacing
import com.sushant.vidone.ui.theme.LocalVp
import com.sushant.vidone.ui.theme.Sym
import com.sushant.vidone.ui.theme.VpShapes

/** Everything you can do with one video: ⋮ sheet plus its follow-up dialogs. [readOnly]: videos on a USB drive are never changed. */
@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun VideoMenu(vm: MainVm, v: Video, queue: List<Video>, readOnly: Boolean = false, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    var step by remember { mutableStateOf("menu") }
    when (step) {
        "menu" -> ModalBottomSheet(onDismissRequest = onDismiss) {
            Row(Modifier.padding(start = sp.xl, end = sp.xl, bottom = sp.l), verticalAlignment = Alignment.CenterVertically) {
                Thumb(v, Dimens.thumbCardW, Dimens.thumbCardH, shape = VpShapes.thumbSmall)
                Spacer(Modifier.width(sp.m + sp.xxs))
                Column {
                    Text(v.e.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(listOf(Fmt.duration(v.e.durationMs), Fmt.badge(v.e.width, v.e.height), Fmt.size(v.e.size), Fmt.folderName(UsbKey.label(v.e.folder, stringResource(R.string.usb_drive)))).filter { it.isNotEmpty() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = sp.l)) {
                SheetItem(Sym.PlayArrow, stringResource(R.string.play), tag = "menu:play") { onDismiss(); vm.play(ctx, queue, queue.indexOf(v).coerceAtLeast(0)) }
                SheetItem(Sym.Share, stringResource(R.string.share), tag = "menu:share") { onDismiss(); vm.share(ctx, listOf(v)) }
                SheetItem(if (v.watched) Sym.RemoveDone else Sym.DoneAll, stringResource(if (v.watched) R.string.mark_unwatched else R.string.mark_watched), tag = "menu:watched") { vm.setWatched(v, !v.watched); onDismiss() }
                if (!readOnly) SheetItem(Sym.Edit, stringResource(R.string.rename), tag = "menu:rename") { step = "rename" }
                if (!readOnly) SheetItem(Sym.DriveFileMove, stringResource(R.string.move_to_folder), tag = "menu:move") { step = "move" }
                if (!readOnly) SheetItem(Sym.VisibilityOff, stringResource(R.string.hide_private), tag = "menu:hide") { step = "hide" }
                SheetItem(Sym.Info, stringResource(R.string.details), tag = "menu:details") { step = "details" }
                if (!readOnly) SheetItem(Sym.Delete, stringResource(R.string.delete), danger = true, tag = "menu:delete") { step = "delete" }
            }
        }

        "rename" -> InputDialog(stringResource(R.string.rename), stringResource(R.string.name), v.e.title, stringResource(R.string.rename), 120, onDismiss = onDismiss) {
            if (it.isNotBlank()) vm.rename(v, it); onDismiss()
        }

        "move" -> MoveDialog(vm, v, onDismiss)

        "hide" -> HideConfirm(vm, v, onDismiss)

        "details" -> DetailsDialog(vm, v, onDismiss)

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

@UnstableApi
@Composable
private fun DetailsDialog(vm: MainVm, v: Video, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    // picture and sound format, read from the file itself
    val formats by produceState<com.sushant.vidone.data.Formats?>(null, v.key) { value = com.sushant.vidone.data.Formats.read(ctx, v.e.uri) }
    val backup = vm.app.engine.usesBackup(v.key)
    val sp = LocalSpacing.current
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.details)) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            listOfNotNull(
                stringResource(R.string.d_name) to v.e.fileName,
                stringResource(R.string.d_folder) to UsbKey.label(v.e.folder, stringResource(R.string.usb_drive)),
                stringResource(R.string.d_length) to Fmt.duration(v.e.durationMs),
                stringResource(R.string.d_size) to Fmt.size(v.e.size),
                stringResource(R.string.d_resolution) to (if (v.e.width > 0) "${v.e.width} × ${v.e.height} ${Fmt.badge(v.e.width, v.e.height)}" else "—"),
                formats?.video?.let { stringResource(R.string.d_video) to it },
                formats?.audio?.let { stringResource(R.string.d_audio) to it },
                stringResource(R.string.d_engine) to stringResource(if (backup) R.string.engine_backup else R.string.engine_main),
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
                    Icon(Sym.Folder, null, tint = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.width(sp.m))
                    Column { Text(f.name, style = MaterialTheme.typography.bodyLarge); Text(f.path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } })
}

/** ⋮ menu for a folder. */
@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun FolderMenu(vm: MainVm, path: String, showGridToggle: Boolean = false, onSelect: (() -> Unit)? = null, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val lib by vm.library.collectAsStateWithLifecycle()
    val marks by vm.bookmarks.collectAsStateWithLifecycle()
    val folder = lib.folder(path)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(Fmt.folderName(path), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = sp.xl, end = sp.xl, bottom = sp.s))
        if (folder != null && !showGridToggle) SheetItem(Sym.PlayArrow, stringResource(R.string.play_all), tag = "menu:playall") { onDismiss(); vm.play(ctx, vm.folderQueue(folder), 0) }
        if (showGridToggle) {
            if (onSelect != null) SheetItem(Sym.Checklist, stringResource(R.string.select), tag = "menu:select") { onDismiss(); onSelect() }
            SheetItem(if (s.folderGrid) Sym.ViewList else Sym.GridView, stringResource(if (s.folderGrid) R.string.show_as_list else R.string.show_as_grid), tag = "menu:grid") {
                vm.updateSettings { it.copy(folderGrid = !it.folderGrid) }; onDismiss()
            }
        }
        // only when this folder has some
        if (marks.any { it.folder == path }) SheetItem(Sym.Bookmarks, stringResource(R.string.bookmarks), tag = "menu:bookmarks") { onDismiss(); nav.navigate("bookmarks/" + enc(path)) }
        SheetItem(Sym.VisibilityOff, stringResource(R.string.hide_folder), tag = "menu:hidefolder") { vm.hideFolder(path); onDismiss() }
        Spacer(Modifier.height(sp.l + sp.xs))
    }
}
