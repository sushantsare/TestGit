package com.sushant.videoplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.sushant.videoplayer.R
import com.sushant.videoplayer.data.*
import com.sushant.videoplayer.ui.*
import com.sushant.videoplayer.ui.components.*
import com.sushant.videoplayer.ui.theme.Dimens
import com.sushant.videoplayer.ui.theme.LocalVp
import com.sushant.videoplayer.ui.theme.Space
import com.sushant.videoplayer.ui.theme.ThumbScrim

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
            ExtendedFloatingActionButton(onClick = { naming = true }, containerColor = vp.saffron, contentColor = vp.onSaffron, modifier = Modifier.testTag("newPlaylist")) {
                Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(Space.s)); Text(stringResource(R.string.new_playlist))
            }
        }
    }) { pad ->
        if (lists.isEmpty()) {
            Box(Modifier.padding(pad).fillMaxSize()) {
                EmptyState(Icons.AutoMirrored.Outlined.QueueMusic, stringResource(R.string.no_playlists_t), stringResource(R.string.no_playlists_b), Modifier.padding(top = Dimens.avatar),
                    action = stringResource(R.string.create_playlist), onAction = { naming = true }, tint = vp.info to vp.onInfo)
            }
            return@TabScaffold
        }
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(top = Space.xs, bottom = Dimens.illustrationCleared)) {
            items(lists, key = { it.id }) { p ->
                val mine = items.filter { it.playlistId == p.id }
                val first = mine.firstOrNull()?.let { lib.video(it.videoKey) }
                val total = mine.sumOf { lib.video(it.videoKey)?.e?.durationMs ?: 0 }
                VpCard(Modifier.padding(horizontal = Space.l, vertical = (Space.xs + Space.xxs)).fillMaxWidth().testTag("playlist:${p.name}"), onClick = { nav.navigate("playlist/${p.id}") }) {
                    Row(Modifier.padding((Space.s + Space.xxs)), verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            Thumb(first, Dimens.thumbCardW, Dimens.thumbCardH, showDuration = false, progress = 0f, seed = p.id.toInt())
                            Column(Modifier.align(Alignment.CenterEnd).width(Dimens.avatar).height(Dimens.thumbCardH).background(ThumbScrim.bg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Icon(Icons.Outlined.PlaylistPlay, null, tint = ThumbScrim.text, modifier = Modifier.size(Dimens.iconSmall))
                                Text("${mine.size}", color = ThumbScrim.text, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Spacer(Modifier.width(Space.m))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(pluralStringResourceSafe(R.plurals.videos_count, mine.size) + if (total > 0) " · " + Fmt.duration(total) else "",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { menuFor = p }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_options_for, p.name)) }
                    }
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
                SheetItem(Icons.Outlined.Edit, stringResource(R.string.rename)) { renaming = p; menuFor = null }
                SheetItem(Icons.Outlined.Tab, stringResource(R.string.add_to_tab)) { tabFor = p; menuFor = null }
                SheetItem(Icons.Outlined.Delete, stringResource(R.string.delete), danger = true) { vm.deletePlaylist(p); menuFor = null }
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
            Box(Modifier.padding(pad).fillMaxSize()) { EmptyState(Icons.AutoMirrored.Outlined.QueueMusic, stringResource(R.string.playlist_empty_t), stringResource(R.string.playlist_empty_b), Modifier.padding(top = Dimens.avatar)) }
            return@InnerScaffold
        }
        val playItems = vm.playlistToItems(items)
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = Space.xl)) {
            item {
                Row(Modifier.padding(Space.l, Space.xs), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    Button(onClick = { vm.playItems(ctx, playItems, 0); vm.app.engine.setRepeatOne(false) }, modifier = Modifier.weight(1f).heightIn(min = Dimens.touchTarget).testTag("playAll"),
                        colors = ButtonDefaults.buttonColors(containerColor = LocalVp.current.saffron, contentColor = LocalVp.current.onSaffron)) {
                        Icon(Icons.Outlined.PlayArrow, null); Spacer(Modifier.width((Space.xs + Space.xxs))); Text(stringResource(R.string.play_all))
                    }
                    OutlinedButton(onClick = { val sh = playItems.shuffled(); vm.playItems(ctx, sh, 0) }, modifier = Modifier.weight(1f).heightIn(min = Dimens.touchTarget)) {
                        Icon(Icons.Outlined.Shuffle, null); Spacer(Modifier.width((Space.xs + Space.xxs))); Text(stringResource(R.string.shuffle))
                    }
                }
            }
            item {
                SectionLabel(pluralStringResourceSafe(R.plurals.videos_count, items.size) + " · " + Fmt.duration(items.sumOf { lib.video(it.videoKey)?.e?.durationMs ?: 0 }))
            }
            itemsIndexed(items, key = { _, x -> x.videoKey }) { i, it ->
                val v = lib.video(it.videoKey)
                Row(Modifier.fillMaxWidth().clickable { vm.playItems(ctx, playItems, i) }.padding(Space.l, Space.s), verticalAlignment = Alignment.CenterVertically) {
                    Thumb(v, Dimens.thumbCardW, Dimens.thumbCardH)
                    Spacer(Modifier.width(Space.m))
                    Column(Modifier.weight(1f)) {
                        Text(it.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(if (v == null) stringResource(R.string.file_missing) else Fmt.folderName(v.e.folder), style = MaterialTheme.typography.bodySmall,
                            color = if (v == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    Box {
                        IconButton(onClick = { rowMenu = i }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_options_for, it.title)) }
                        DropdownMenu(rowMenu == i, { rowMenu = null }) {
                            if (i > 0) DropdownMenuItem(text = { Text(stringResource(R.string.move_up)) }, leadingIcon = { Icon(Icons.Outlined.KeyboardArrowUp, null) }, onClick = { rowMenu = null; vm.movePlaylistItem(id, i, i - 1) })
                            if (i < items.lastIndex) DropdownMenuItem(text = { Text(stringResource(R.string.move_down)) }, leadingIcon = { Icon(Icons.Outlined.KeyboardArrowDown, null) }, onClick = { rowMenu = null; vm.movePlaylistItem(id, i, i + 1) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.remove_from_playlist)) }, leadingIcon = { Icon(Icons.Outlined.RemoveCircleOutline, null) }, onClick = { rowMenu = null; vm.removeFromPlaylist(id, it.videoKey) })
                        }
                    }
                }
            }
        }
    }
}
