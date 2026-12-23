package com.sushant.vidone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.sushant.vidone.R
import com.sushant.vidone.data.*
import com.sushant.vidone.ui.*
import com.sushant.vidone.ui.components.*
import com.sushant.vidone.ui.theme.Dimens
import com.sushant.vidone.ui.theme.LocalVp
import com.sushant.vidone.ui.theme.Space
import com.sushant.vidone.ui.theme.Sym
import com.sushant.vidone.ui.theme.ThumbScrim

@UnstableApi
@Composable
fun PlaylistsScreen(vm: MainVm) {
    val nav = LocalNav.current
    val lists by vm.playlists.collectAsStateWithLifecycle()
    val items by vm.playlistItems.collectAsStateWithLifecycle()
    val lib by vm.library.collectAsStateWithLifecycle()
    var naming by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<PlaylistEntity?>(null) }
    var renaming by remember { mutableStateOf<PlaylistEntity?>(null) }
    var tabFor by remember { mutableStateOf<PlaylistEntity?>(null) }
    val vp = LocalVp.current
    TabScaffold(vm, "playlists", topBar = { TabTopBar(stringResource(R.string.playlists)) }, fab = {
        if (lists.isNotEmpty()) {
            ExtendedFloatingActionButton(onClick = { naming = true }, modifier = Modifier.testTag("newPlaylist")) {
                Icon(Sym.Add, null); Spacer(Modifier.width(Space.s)); Text(stringResource(R.string.new_playlist))
            }
        }
    }) { pad ->
        if (lists.isEmpty()) {
            Box(Modifier.padding(pad).fillMaxSize()) {
                EmptyState(Sym.QueueMusic, stringResource(R.string.no_playlists_t), stringResource(R.string.no_playlists_b), Modifier.padding(top = Dimens.avatar),
                    action = stringResource(R.string.create_playlist), onAction = { naming = true })
            }
            return@TabScaffold
        }
        // mockup 2: two columns of square mosaics (four frames), name and "12 videos · 1:48:00"; long-press for the menu
        LazyVerticalGrid(
            columns = GridCells.Adaptive(Dimens.playlistCell), modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.s, bottom = Dimens.illustrationCleared),
            horizontalArrangement = Arrangement.spacedBy(Space.m), verticalArrangement = Arrangement.spacedBy(Space.l + Space.xs),
        ) {
            items(lists, key = { it.id }) { p ->
                val mine = items.filter { it.playlistId == p.id }
                val frames = mine.take(4).map { lib.video(it.videoKey) }
                val total = mine.sumOf { lib.video(it.videoKey)?.e?.durationMs ?: 0 }
                val haptics = rememberHaptics()
                Column(
                    Modifier.clip(MaterialTheme.shapes.large)
                        .combinedClickable(onClick = { nav.navigate("playlist/${p.id}") }, onLongClick = { haptics.longPress(); menuFor = p },
                            onLongClickLabel = stringResource(R.string.more_options_for, p.name))
                        .testTag("playlist:${p.name}"),
                ) {
                    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.extraLarge)) {
                        val cell = (maxWidth - Dimens.mosaicGap) / 2
                        Column(verticalArrangement = Arrangement.spacedBy(Dimens.mosaicGap)) {
                            for (r in 0..1) {
                                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.mosaicGap)) {
                                    for (c in 0..1) Thumb(frames.getOrNull(r * 2 + c), cell, cell, showDuration = false, progress = 0f, seed = p.id.toInt() + r * 2 + c, shape = androidx.compose.ui.graphics.RectangleShape)
                                }
                            }
                        }
                    }
                    Text(p.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = Space.xs, top = Space.s))
                    Text(pluralStringResourceSafe(R.plurals.videos_count, mine.size) + if (total > 0) " · " + Fmt.duration(total) else "",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.padding(start = Space.xs))
                }
            }
        }
    }
    if (naming) {
        InputDialog(stringResource(R.string.new_playlist), stringResource(R.string.name), "", stringResource(R.string.create), 60, onDismiss = { naming = false }) {
            if (it.isNotBlank()) vm.newPlaylist(it); naming = false
        }
    }
    menuFor?.let { p ->
        AlertDialog(onDismissRequest = { menuFor = null }, title = { Text(p.name) }, text = {
            Column {
                SheetItem(Sym.Edit, stringResource(R.string.rename)) { renaming = p; menuFor = null }
                SheetItem(Sym.Tab, stringResource(R.string.add_to_tab)) { tabFor = p; menuFor = null }
                SheetItem(Sym.Delete, stringResource(R.string.delete), danger = true) { vm.deletePlaylist(p); menuFor = null }
            }
        }, confirmButton = { TextButton(onClick = { menuFor = null }) { Text(stringResource(R.string.close)) } })
    }
    renaming?.let { p ->
        InputDialog(stringResource(R.string.rename), stringResource(R.string.name), p.name, stringResource(R.string.save), 60, onDismiss = { renaming = null }) {
            if (it.isNotBlank()) vm.renamePlaylist(p.id, it); renaming = null }
    }
    tabFor?.let { p -> AddToTabSheet(vm, "PLAYLIST", p.id.toString(), p.name) { tabFor = null } }
}

@UnstableApi
@Composable
fun PlaylistScreen(vm: MainVm, id: Long) {
    val ctx = LocalContext.current
    val lists by vm.playlists.collectAsStateWithLifecycle()
    val all by vm.playlistItems.collectAsStateWithLifecycle()
    val lib by vm.library.collectAsStateWithLifecycle()
    val p = lists.firstOrNull { it.id == id }
    val items = all.filter { it.playlistId == id }.sortedBy { it.position }
    var rowMenu by remember { mutableStateOf<Int?>(null) }
    InnerScaffold(p?.name ?: stringResource(R.string.playlists)) { pad ->
        if (items.isEmpty()) {
            Box(Modifier.padding(pad).fillMaxSize()) { EmptyState(Sym.QueueMusic, stringResource(R.string.playlist_empty_t), stringResource(R.string.playlist_empty_b), Modifier.padding(top = Dimens.avatar)) }
            return@InnerScaffold
        }
        val playItems = vm.playlistToItems(items)
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = Space.xl)) {
            item {
                Row(Modifier.padding(Space.l, Space.xs), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    Button(onClick = { vm.playItems(ctx, playItems, 0); vm.app.engine.setRepeatOne(false) }, modifier = Modifier.weight(1f).heightIn(min = Dimens.touchTarget).testTag("playAll")) {
                        Icon(Sym.PlayArrow, null); Spacer(Modifier.width((Space.xs + Space.xxs))); Text(stringResource(R.string.play_all))
                    }
                    OutlinedButton(onClick = { val sh = playItems.shuffled(); vm.playItems(ctx, sh, 0) }, modifier = Modifier.weight(1f).heightIn(min = Dimens.touchTarget)) {
                        Icon(Sym.Shuffle, null); Spacer(Modifier.width((Space.xs + Space.xxs))); Text(stringResource(R.string.shuffle))
                    }
                }
            }
            item {
                SectionLabel(pluralStringResourceSafe(R.plurals.videos_count, items.size) + " · " + Fmt.duration(items.sumOf { lib.video(it.videoKey)?.e?.durationMs ?: 0 }))
            }
            itemsIndexed(items, key = { _, x -> x.videoKey }) { i, it ->
                val v = lib.video(it.videoKey)
                Box(Modifier.padding(horizontal = Space.l, vertical = ListItemDefaults.SegmentedGap / 2)) {
                    SegmentedListItem(
                        onClick = { vm.playItems(ctx, playItems, i) }, shapes = ListItemDefaults.segmentedShapes(i, items.size), colors = segColors(),
                        leadingContent = { Thumb(v, Dimens.thumbCardW, Dimens.thumbCardH) },
                        supportingContent = {
                            Text(if (v == null) stringResource(R.string.file_missing) else Fmt.folderName(v.e.folder), maxLines = 1,
                                color = if (v == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        trailingContent = {
                            Box {
                                IconButton(onClick = { rowMenu = i }) { Icon(Sym.MoreVert, stringResource(R.string.more_options_for, it.title)) }
                                DropdownMenu(rowMenu == i, { rowMenu = null }) {
                                    if (i > 0) DropdownMenuItem(text = { Text(stringResource(R.string.move_up)) }, leadingIcon = { Icon(Sym.KeyboardArrowUp, null) }, onClick = { rowMenu = null; vm.movePlaylistItem(id, i, i - 1) })
                                    if (i < items.lastIndex) DropdownMenuItem(text = { Text(stringResource(R.string.move_down)) }, leadingIcon = { Icon(Sym.KeyboardArrowDown, null) }, onClick = { rowMenu = null; vm.movePlaylistItem(id, i, i + 1) })
                                    DropdownMenuItem(text = { Text(stringResource(R.string.remove_from_playlist)) }, leadingIcon = { Icon(Sym.RemoveCircleOutline, null) }, onClick = { rowMenu = null; vm.removeFromPlaylist(id, it.videoKey) })
                                }
                            }
                        },
                    ) { Text(it.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }
}
