@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.media3.common.util.UnstableApi
import com.sushant.tarang.data.*
import com.sushant.tarang.ui.LocalDockPadding
import com.sushant.tarang.ui.LocalNav
import com.sushant.tarang.ui.LocalVm
import com.sushant.tarang.ui.components.*
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

sealed class ListKind {
    data object Liked : ListKind()
    data class FolderList(val path: String) : ListKind()
    data class AlbumList(val id: Long) : ListKind()
    data class ArtistList(val name: String) : ListKind()
    data class PlaylistList(val id: Long) : ListKind()
    data class Mix(val kind: String) : ListKind()
    data class GenreList(val name: String) : ListKind()
}

private data class ListModel(val title: String, val subtitle: String, val kind: String, val songs: List<Song>, val numbered: Boolean, val icon: androidx.compose.ui.graphics.vector.ImageVector?)

@Composable
fun SongListScreen(kind: ListKind) {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val lib by vm.library.collectAsState()
    val liked by vm.liked.collectAsState()
    val lists by vm.playlists.collectAsState()
    val counts by vm.counts.collectAsState()
    val ui by vm.player.ui.collectAsState()
    val cs = MaterialTheme.colorScheme
    val playlist = (kind as? ListKind.PlaylistList)?.let { k -> lists.firstOrNull { it.id == k.id } }
    val model = remember(kind, lib, liked, playlist, counts) {
        when (kind) {
            ListKind.Liked -> ListModel("Liked songs", "", "Liked songs", liked.mapNotNull { lib.byId[it] }, false, Icons.Rounded.Favorite)
            is ListKind.FolderList -> lib.folders.firstOrNull { it.path == kind.path }.let { f ->
                ListModel(f?.name ?: kind.path.substringAfterLast('/'), kind.path, "Folder", f?.songs?.sortedWith(compareBy({ it.track.takeIf { t -> t > 0 } ?: Int.MAX_VALUE }, { it.title.lowercase() })) ?: emptyList(), true, null)
            }
            is ListKind.AlbumList -> lib.albums.firstOrNull { it.id == kind.id }.let { a ->
                ListModel(a?.name ?: UNKNOWN_ALBUM, listOfNotNull(a?.artist, a?.year?.takeIf { it > 0 }?.toString()).joinToString(" · "), "Album",
                    a?.songs?.sortedWith(compareBy({ it.track.takeIf { t -> t > 0 } ?: Int.MAX_VALUE }, { it.title.lowercase() })) ?: emptyList(), true, null)
            }
            is ListKind.ArtistList -> lib.artists.firstOrNull { it.name.equals(kind.name, true) }.let { a ->
                ListModel(kind.name, a?.let { plural(it.albumCount, "album") } ?: "", "Artist", a?.songs?.sortedBy { it.title.lowercase() } ?: emptyList(), false, Icons.Rounded.Person)
            }
            is ListKind.PlaylistList -> ListModel(playlist?.name ?: "Playlist", "Playlist", "Playlist", playlist?.songIds?.mapNotNull { lib.byId[it] } ?: emptyList(), true, null)
            is ListKind.GenreList -> lib.genres.firstOrNull { it.name == kind.name }.let { g ->
                ListModel(kind.name, "Genre", "Genre", g?.songs ?: emptyList(), false, Icons.Rounded.Category)
            }
            is ListKind.Mix -> MixKind.entries.firstOrNull { it.name == kind.kind }.let { m ->
                ListModel(m?.title ?: "Mix", m?.subtitle ?: "", "Mix", m?.let { vm.repo.mix(it, lib) } ?: emptyList(), false, Icons.Rounded.AutoAwesome)
            }
        }
    }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var reorder by remember { mutableStateOf(false) }
    var order by remember(model.songs) { mutableStateOf(model.songs) }
    val sel = rememberSongSelection()
    BackHandler(reorder) { reorder = false }
    val label = model.title
    val play: (Int, Boolean) -> Unit = { i, shuffle -> vm.player.playList(model.songs, i, shuffle, model.kind, label) }

    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val d = LocalDensity.current
    val cardH = rememberSaveable { mutableIntStateOf(with(d) { 220.dp.roundToPx() }) }
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val dock = LocalDockPadding.current
    val special = sel.active || reorder
    // A list only a little longer than the screen would stop with the card half shrunk: it gets just enough room below to finish.
    val count = model.songs.size
    val extra by remember(count, dock, status) { derivedStateOf {
        val info = list.layoutInfo
        val row = info.visibleItemsInfo.firstOrNull { it.index in 1..count }?.size ?: return@derivedStateOf 0
        val room = with(d) { (status + PILL_BAR + 16.dp + dock).toPx() } + cardH.intValue + count * row - info.viewportSize.height
        val need = pillTravel(cardH.intValue, d.density)
        if (room > 1f && room < need) (need - room).roundToInt() + 1 else 0
    } }
    // let go half way: it finishes to the nearer side
    LaunchedEffect(list) {
        snapshotFlow { list.isScrollInProgress }.collect { busy ->
            val at = list.firstVisibleItemScrollOffset; val end = pillTravel(cardH.intValue, d.density)
            if (!busy && list.firstVisibleItemIndex == 0 && at > 0 && at < end - 1f)
                list.animateScrollBy(if (at < end / 2) -at.toFloat() else end - at + 1f, androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 380f))
        }
    }
    val where = rememberPlayingWhere()
    val from by vm.hub.contextKind.collectAsState(); val fromLabel by vm.hub.contextLabel.collectAsState()
    val playingHere = when (kind) {
        is ListKind.FolderList -> where.folderPath == kind.path
        is ListKind.AlbumList -> where.albumId == kind.id
        is ListKind.ArtistList -> where.artists.any { it.equals(kind.name, true) }
        is ListKind.PlaylistList -> where.playlist == model.title
        is ListKind.GenreList -> where.genre == kind.name
        ListKind.Liked, is ListKind.Mix -> ui.hasSong && from == model.kind && fromLabel == model.title
    }
    val hasMenu = kind is ListKind.PlaylistList || kind is ListKind.FolderList

    Box(Modifier.fillMaxSize().testTag("song_list")) {
        val rowH = with(LocalDensity.current) { 66.dp.toPx() }
        var dragFrom by remember { mutableIntStateOf(-1) }
        var dragY by remember { mutableFloatStateOf(0f) }
        LazyColumn(Modifier.fillMaxSize().testTag("song_rows"), state = list,
            contentPadding = PaddingValues(top = status + PILL_BAR, bottom = dock + with(d) { extra.toDp() })) {
            // the header card is drawn over this empty space (see PillHeader)
            item { Spacer(Modifier.fillMaxWidth().height(with(d) { cardH.intValue.toDp() } + 16.dp)) }
            if (model.songs.isEmpty()) item {
                EmptyState(if (kind is ListKind.Liked) Icons.Rounded.FavoriteBorder else Icons.Rounded.MusicNote,
                    when (kind) { ListKind.Liked -> "No liked songs yet"; is ListKind.PlaylistList -> "This playlist is empty"; is ListKind.Mix -> if (kind.kind == MixKind.NEVER.name) "All played" else "Nothing here yet"; else -> "No songs" },
                    when (kind) { ListKind.Liked -> "Tap the heart in the player to keep songs here."; is ListKind.PlaylistList -> "Add songs from any song's ⋮ menu."; is ListKind.Mix -> if (kind.kind == MixKind.NEVER.name) "You have heard every song at least once." else "Play some music and this mix fills itself."; else -> "" })
            }
            val rows = if (reorder) order else model.songs
            itemsIndexed(rows, key = { _, s -> s.id }) { i, s ->
                if (reorder) Row(
                    // connected cards like Up next
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 3.dp).height(63.dp).zIndex(if (dragFrom == i) 1f else 0f)
                        .graphicsLayer { if (dragFrom == i) { translationY = dragY; shadowElevation = 12f; shape = RoundedCornerShape(16.dp) } }
                        .clip(groupCorners(i, rows.size).let { c -> RoundedCornerShape(c[0], c[1], c[3], c[2]) })
                        .background(cs.surfaceContainer).padding(start = 14.dp).testTag("reorder_row_$i"), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Cover(s, 44.dp, RoundedCornerShape(12.dp)); Spacer(Modifier.width(14.dp))
                    Text(s.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(Modifier.size(56.dp).pointerInput(i) {
                        detectDragGestures(onDragStart = { dragFrom = i; dragY = 0f },
                            onDragEnd = {
                                val to = (i + (dragY / rowH).roundToInt()).coerceIn(0, order.lastIndex)
                                if (to != i) order = order.toMutableList().apply { add(to, removeAt(i)) }
                                dragFrom = -1; dragY = 0f
                            }, onDragCancel = { dragFrom = -1; dragY = 0f }) { c, a -> c.consume(); dragY += a.y }
                    }.testTag("drag_$i"), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.DragHandle, "Drag to reorder") }
                } else SongRow(
                    s, index = i, count = rows.size, number = if (model.numbered) i + 1 else null, selected = s.id in sel.ids,
                    onClick = { if (sel.active) sel.toggle(s.id) else vm.player.tapSong(s, model.songs, model.kind, label) },
                    onLongClick = { sel.start(s.id) },
                    onMore = { nav.songMenu(s, (kind as? ListKind.PlaylistList)?.id) },
                    meta = if (model.numbered) "${s.artist} · ${formatDuration(s.durationMs)}" else null,
                )
            }
        }
        // selecting or reordering: the card scrolls away under the bar; otherwise it shrinks into the bar
        Box(Modifier.zIndex(if (special) 1f else 3f)) {
            PillHeader(list, cardH, !special, model.title,
                listOfNotNull(model.subtitle.takeIf { it.isNotBlank() }, "${plural(model.songs.size, "song")} · ${formatListen(model.songs.sumOf { it.durationMs })}"),
                menu = hasMenu, buttons = model.songs.isNotEmpty() && !reorder, playing = playingHere, onPlay = { play(0, false) }, onShuffle = { play(0, true) },
                onTop = { scope.launch { if (list.firstVisibleItemIndex > 12) list.scrollToItem(12); list.animateScrollToItem(0) } }) { gather ->
                GrowIn {
                    // artists: a round mosaic of their covers; genres: a mosaic of the genre's covers
                    if (kind is ListKind.ArtistList && model.songs.isNotEmpty()) Box(Modifier.testTag("header_mosaic")) { CoverMosaic(model.songs, 112.dp, CircleShape) }
                    else if (kind is ListKind.GenreList && model.songs.isNotEmpty()) Box(Modifier.testTag("header_mosaic")) { CoverMosaic(model.songs, 112.dp, 28.dp) }
                    else if (model.icon != null && kind !is ListKind.Mix) Box(Modifier.size(112.dp).clip(RoundedCornerShape(28.dp)).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                        if (kind is ListKind.ArtistList) LetterAvatar(model.title, 96.dp) else Icon(model.icon, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(48.dp))
                    } else CoverStack(model.songs, 112.dp, gather)
                }
            }
        }
        Box(Modifier.zIndex(2f).fillMaxWidth().height(status + PILL_BAR).background(cs.background).pointerInput(Unit) { detectTapGestures { } })
        Box(Modifier.zIndex(4f)) { when {
            sel.active -> SelectionBar(sel)
            reorder -> InnerTopBar("Reorder", { reorder = false }) {
                TextButton(onClick = { playlist?.let { vm.reorderPlaylist(it.id, order.map { s -> s.id }) }; reorder = false }, Modifier.testTag("reorder_done")) { Text("Done") }
            }
            else -> Row(Modifier.fillMaxWidth().padding(top = status + 10.dp, start = 12.dp, end = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                TopActions(TopAction(Icons.AutoMirrored.Rounded.ArrowBack, "Back", "back") { nav.back() })
                if (hasMenu) Box {
                    TopActions(TopAction(Icons.Rounded.MoreVert, "More options", "list_menu") {
                        // a folder has the same full menu here as on a long press in Folders
                        if (kind is ListKind.FolderList) lib.folders.firstOrNull { it.path == kind.path }?.let { nav.sheet(com.sushant.tarang.ui.sheets.Sheet.FolderMenu(it)) } else menu = true })
                    // rounded Expressive menu: soft container colour, round corners, an icon on every item
                    DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(20.dp), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menu = false; renaming = true })
                        if (model.songs.size > 1) DropdownMenuItem(text = { Text("Reorder songs") }, leadingIcon = { Icon(Icons.Rounded.SwapVert, null) }, onClick = { menu = false; order = model.songs; reorder = true })
                        DropdownMenuItem(text = { Text("Delete playlist") }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) }, onClick = { menu = false; deleting = true })
                    }
                }
            }
        } }
    if (sel.active) SelectionToolbar(sel, model.songs.map { it.id }, modifier = Modifier.zIndex(5f).align(Alignment.BottomCenter))
    }
    if (renaming && playlist != null) TextInputDialog("Rename playlist", playlist.name, "Rename", onDismiss = { renaming = false }, onConfirm = { n -> renaming = false; if (n.isNotBlank()) vm.renamePlaylist(playlist.id, n) })
    if (deleting && playlist != null) ConfirmDialog("Delete “${playlist.name}”?", "Only the playlist is deleted. The songs stay on your phone.", "Delete",
        { deleting = false }, { deleting = false; vm.deletePlaylist(playlist); nav.back() })
}

/** The page's cover grows in from smaller when the page opens. */
@Composable
fun GrowIn(content: @Composable () -> Unit) {
    val k = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { k.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 260f)) }
    Box(Modifier.graphicsLayer { val sc = 0.6f + 0.4f * k.value; scaleX = sc; scaleY = sc; alpha = k.value.coerceIn(0f, 1f) }.testTag("grow_cover")) { content() }
}
