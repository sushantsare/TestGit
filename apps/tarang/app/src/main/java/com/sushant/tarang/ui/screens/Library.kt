@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.sushant.tarang.data.*
import com.sushant.tarang.ui.LocalDockPadding
import com.sushant.tarang.ui.LocalNav
import com.sushant.tarang.ui.LocalVm
import com.sushant.tarang.ui.R0
import com.sushant.tarang.ui.components.*
import com.sushant.tarang.ui.sheets.Sheet

private val LIB_TABS = listOf("Songs", "Albums", "Artists", "Playlists")

@Composable
fun LibraryScreen() {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val lib by vm.library.collectAsState()
    val s by vm.settings.collectAsState()
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var savedTab by rememberSaveable { mutableIntStateOf(0) }
    val pager = androidx.compose.foundation.pager.rememberPagerState(savedTab) { LIB_TABS.size }
    val tab = pager.currentPage
    val scope = rememberCoroutineScope()
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.collect { savedTab = it; selected = emptySet() } }
    // the sort you pick is remembered (it is the same order the next time Library opens)
    val songSort = s.defaultSort
    val albumSort = s.albumSort
    val artistSort = s.artistSort
    var sortDialog by remember { mutableStateOf(false) }
    val selecting = selected.isNotEmpty()
    BackHandler(selecting) { selected = emptySet() }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().testTag("library")) {
        if (selecting) SelectionBar(selected, lib.songs.map { it.id }, onClear = { selected = emptySet() }, onAll = { selected = lib.songs.map { it.id }.toSet() })
        else PageHeader("Library", Modifier.statusBarsPadding(), inlineTitle = true) {
            TabTopActions(R0.LIBRARY, TopAction(Icons.Rounded.Search, "Search", "open_search") { nav.go(R0.SEARCH) },
                if (tab != 3) TopAction(Icons.AutoMirrored.Rounded.Sort, "Sort", "sort") { sortDialog = true } else null)
        }
        // connected pill group: the selected section fills and rounds out fully (no tick); swiping the
        // pages below moves the selection with it
        SegmentedRow(LIB_TABS, tab, { i -> scope.launch { pager.animateScrollToPage(i) } }, check = false,
            tagPrefix = "libtab_", modifier = Modifier.padding(bottom = 4.dp), tags = LIB_TABS.map { it.lowercase() })
        androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxSize().testTag("library_pager"), beyondViewportPageCount = 0,
            userScrollEnabled = !selecting, key = { it }) { page ->
            when (page) {
                0 -> SongsTab(vm.repo.sort(lib.songs, songSort), songSort, selected, { selected = it })
                1 -> AlbumsTab(when (albumSort) { 1 -> lib.albums.sortedBy { it.artist.lowercase() }; 2 -> lib.albums.sortedByDescending { it.year }; else -> lib.albums.sortedBy { it.name.lowercase() } })
                2 -> ArtistsTab(if (artistSort == 1) lib.artists.sortedByDescending { it.songs.size } else lib.artists, artistSort)
                else -> PlaylistsTab()
            }
        }
    }
    if (selecting) SelectionToolbar(selected, lib.songs.map { it.id }, onClear = { selected = emptySet() }, onAll = { selected = lib.songs.map { it.id }.toSet() },
        modifier = Modifier.align(Alignment.BottomCenter))
    }
    // sorting: a small bottom sheet with pill buttons
    if (sortDialog) when (tab) {
        0 -> PickerSheet("Sort songs", SongSort.entries, songSort, { it.short }, "sort_sheet", { sortDialog = false }) { v -> vm.setSettings { it.copy(defaultSort = v) }; sortDialog = false }
        1 -> PickerSheet("Sort albums", listOf(0, 1, 2), albumSort, { listOf("Name", "Artist", "Newest")[it] }, "sort_sheet", { sortDialog = false }) { v -> vm.setSettings { it.copy(albumSort = v) }; sortDialog = false }
        2 -> PickerSheet("Sort artists", listOf(0, 1), artistSort, { listOf("Name", "Most songs")[it] }, "sort_sheet", { sortDialog = false }) { v -> vm.setSettings { it.copy(artistSort = v) }; sortDialog = false }
    }
}

@Composable
fun SelectionBar(selected: Set<Long>, @Suppress("UNUSED_PARAMETER") all: List<Long>, onClear: () -> Unit, @Suppress("UNUSED_PARAMETER") onAll: () -> Unit) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().height(64.dp).padding(horizontal = 12.dp).testTag("selection_bar"), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(androidx.compose.foundation.shape.CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClickLabel = "Stop selecting", onClick = onClear), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Close, "Stop selecting") }
        Spacer(Modifier.width(12.dp))
        Text("${selected.size} selected", style = com.sushant.tarang.ui.theme.RoundTitle, fontSize = 22.sp, modifier = Modifier.weight(1f))
    }
}

/** Floating toolbar at the bottom while songs are selected (in thumb reach); Delete is the red one. */
/** Whether the floating selection toolbar is on screen (the app lifts snackbars above it). */
object SelectionBarState { var shown by androidx.compose.runtime.mutableStateOf(false) }

@Composable
fun SelectionToolbar(selected: Set<Long>, all: List<Long>, onClear: () -> Unit, onAll: () -> Unit, modifier: Modifier = Modifier) {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val lib by vm.library.collectAsState()
    val cs = MaterialTheme.colorScheme
    val songs = all.filter { it in selected }.mapNotNull { lib.byId[it] }
    var confirm by remember { mutableStateOf(false) }
    // lift messages (snackbars) above this toolbar while it is shown, so they never cover its buttons
    androidx.compose.runtime.DisposableEffect(Unit) { SelectionBarState.shown = true; onDispose { SelectionBarState.shown = false } }
    Box(modifier.fillMaxWidth().padding(bottom = LocalDockPadding.current), contentAlignment = Alignment.Center) {
        Row(Modifier.shadow(10.dp, androidx.compose.foundation.shape.CircleShape).clip(androidx.compose.foundation.shape.CircleShape)
            .background(cs.inverseSurface).padding(6.dp).testTag("selection_toolbar"), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            @Composable fun Btn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, tag: String, danger: Boolean = false, onClick: () -> Unit) {
                Box(Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (danger) cs.error else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable(onClickLabel = desc, onClick = onClick).testTag(tag), contentAlignment = Alignment.Center) {
                    Icon(icon, desc, tint = if (danger) cs.onError else cs.inverseOnSurface)
                }
            }
            Btn(Icons.Rounded.PlayArrow, "Play selected", "sel_play") { vm.player.playList(songs, kind = "Library", label = "Selected songs"); onClear() }
            Btn(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue", "sel_queue") { vm.player.addToQueue(songs); vm.snack.tryEmit("Added ${plural(songs.size, "song")} to the queue"); onClear() }
            Btn(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist", "sel_playlist") { nav.sheet(Sheet.AddToPlaylist(songs.map { it.id })); onClear() }
            Btn(Icons.Rounded.FavoriteBorder, "Like selected", "sel_like") { vm.likeMany(songs.map { it.id }, true); onClear() }
            Btn(Icons.Rounded.SelectAll, "Select all", "select_all") { onAll() }
            Btn(Icons.Rounded.Delete, "Delete selected", "sel_delete", danger = true) { confirm = true }
        }
    }
    if (confirm) ConfirmDialog("Delete ${plural(songs.size, "song")}?", "The song files are removed from your phone for good. This can't be undone.", "Delete",
        { confirm = false }, { confirm = false; vm.requestDeleteMany(songs); onClear() }, icon = Icons.Rounded.Delete)
}

@Composable
private fun SongsTab(songs: List<Song>, sort: SongSort, selected: Set<Long>, setSelected: (Set<Long>) -> Unit) {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val ui by vm.player.ui.collectAsState()
    val liked by vm.liked.collectAsState()
    val cs = MaterialTheme.colorScheme
    var longFor by remember { mutableStateOf<Long?>(null) }
    val ls = androidx.compose.foundation.lazy.rememberLazyListState()
    ScrollTopOnReselect(R0.LIBRARY) { ls.animateScrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize().testTag("songs_list"), state = ls, contentPadding = PaddingValues(bottom = LocalDockPadding.current)) {
        if (songs.isEmpty()) { item { EmptyState(Icons.Rounded.MusicOff, "No songs yet", "Songs on your phone show up here.") }; return@LazyColumn }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val genres = vm.library.collectAsState().value.genres
                Tile(Icons.Rounded.Favorite, "Liked", plural(liked.size, "song"), cs.primaryContainer, cs.onPrimaryContainer, Modifier.weight(1f).testTag("tile_liked")) { nav.go(R0.LIKED) }
                Tile(Icons.Rounded.Category, "Genres", plural(genres.size, "genre"), cs.secondaryContainer, cs.onSecondaryContainer, Modifier.weight(1f).testTag("tile_genres")) { nav.go(R0.GENRES) }
                Tile(Icons.Rounded.Shuffle, "Shuffle all", plural(songs.size, "song"), cs.tertiaryContainer, cs.onTertiaryContainer, Modifier.weight(1f).testTag("tile_shuffle")) {
                    vm.player.playList(songs, shuffle = true, kind = "Library", label = "All songs")
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${plural(songs.size, "song")} · ${sort.label}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
                TextButton(onClick = { setSelected(if (selected.isEmpty()) setOf(songs.first().id) else emptySet()) }, Modifier.testTag("select")) { Text(if (selected.isEmpty()) "Select" else "Done") }
            }
        }
        itemsIndexed(songs, key = { _, s -> s.id }) { i, s ->
            Box {
                SongRow(s, index = i, count = songs.size, selected = s.id in selected,
                    onClick = { if (selected.isNotEmpty()) setSelected(if (s.id in selected) selected - s.id else selected + s.id) else vm.player.tapSong(s, songs, "Library", "All songs") },
                    onLongClick = { if (selected.isNotEmpty()) setSelected(selected + s.id) else longFor = s.id },
                    onMore = { nav.songMenu(s) })
                DropdownMenu(longFor == s.id, { longFor = null }, offset = androidx.compose.ui.unit.DpOffset(72.dp, 0.dp)) {
                    DropdownMenuItem(text = { Text("Play from here") }, leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
                        onClick = { longFor = null; vm.player.playList(songs, i, kind = "Library", label = "All songs") }, modifier = Modifier.testTag("play_from_here"))
                    DropdownMenuItem(text = { Text("Select") }, leadingIcon = { Icon(Icons.Rounded.CheckCircleOutline, null) }, onClick = { longFor = null; setSelected(setOf(s.id)) })
                }
            }
        }
    }
}

@Composable
private fun Tile(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: () -> Unit) {
    // three side by side: icon on top, then the name and a count; a tight control, so its text keeps a fixed size
    com.sushant.tarang.ui.components.FixedFontScale { Column(modifier.fillMaxHeight().clip(RoundedCornerShape(24.dp)).background(bg).clickable(onClickLabel = title, onClick = onClick).padding(14.dp)) {
        Icon(icon, null, tint = fg)
        Spacer(Modifier.height(10.dp))
        Text(title, color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub, color = fg.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    }
}

@Composable
private fun AlbumsTab(albums: List<Album>) {
    val nav = LocalNav.current
    val cs = MaterialTheme.colorScheme
    if (albums.isEmpty()) { EmptyState(Icons.Rounded.Album, "No albums", "Albums appear when your songs have album details."); return }
    val gs = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    ScrollTopOnReselect(R0.LIBRARY) { gs.animateScrollToItem(0) }
    LazyVerticalGrid(GridCells.Adaptive(156.dp), Modifier.fillMaxSize().testTag("albums_grid"), state = gs,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = LocalDockPadding.current), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(plural(albums.size, "album"), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(8.dp))
        }
        items(albums, key = { it.id }) { a ->
            Column(Modifier.clip(RoundedCornerShape(20.dp)).clickable { nav.go(R0.album(a.id)) }.padding(8.dp).testTag("album_${a.id}")) {
                BoxWithConstraints { Cover(a.songs.first(), maxWidth, RoundedCornerShape(20.dp)) }
                Spacer(Modifier.height(8.dp))
                Text(a.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(a.artist + if (a.year > 0) " · ${a.year}" else "", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ArtistsTab(artists: List<Artist>, sort: Int) {
    val nav = LocalNav.current
    val vm = LocalVm.current
    val now = LocalNowPlaying.current
    val lib by vm.library.collectAsState()
    // the artist(s) of the song playing now get an accent card
    val nowArtists = remember(now.songId, lib) { now.songId?.let { lib.byId[it]?.artists } ?: emptyList() }
    val cs = MaterialTheme.colorScheme
    val ls = androidx.compose.foundation.lazy.rememberLazyListState()
    ScrollTopOnReselect(R0.LIBRARY) { ls.animateScrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize().testTag("artists_list"), state = ls, contentPadding = PaddingValues(bottom = LocalDockPadding.current)) {
        if (artists.isEmpty()) { item { EmptyState(Icons.Rounded.Person, "No artists", "Artists appear when your songs have artist details.") }; return@LazyColumn }
        item {
            Text("${plural(artists.size, "artist")} · ${if (sort == 1) "Most songs" else "A–Z"}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        }
        itemsIndexed(artists, key = { _, a -> a.name }) { i, a ->
            val playingHere = nowArtists.any { it == a.name }
            val c = groupCorners(i, artists.size)
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 3.dp).testTag("artist_${a.name}")
                .clip(RoundedCornerShape(c[0], c[1], c[3], c[2])).background(if (playingHere) cs.primaryContainer else cs.surfaceContainerLow)
                .clickable { nav.go(R0.artist(a.name)) }.padding(horizontal = 14.dp, vertical = 10.dp)
                .semantics { if (playingHere) stateDescription = "Playing now" }, verticalAlignment = Alignment.CenterVertically) {
                ArtistAvatar(a.name, 48.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (playingHere) cs.onPrimaryContainer else cs.onSurface)
                    Text("${plural(a.songs.size, "song")} · ${plural(a.albumCount, "album")}", style = MaterialTheme.typography.bodyMedium,
                        color = if (playingHere) cs.onPrimaryContainer.copy(alpha = 0.8f) else cs.onSurfaceVariant)
                }
                if (playingHere) DancingBars(cs.onPrimaryContainer, now.isPlaying, Modifier.testTag("artist_playing"))
            }
        }
    }
}

/**
 * An artist's picture: a round 2×2 mosaic of their album covers (one cover when they have fewer than 4 albums).
 * The letter circle is kept only for an artist with no songs in the library.
 */
@Composable
fun ArtistAvatar(name: String, size: androidx.compose.ui.unit.Dp) {
    val vm = LocalVm.current
    val lib by vm.library.collectAsState()
    val songs = remember(name, lib) { lib.artists.firstOrNull { it.name == name }?.songs.orEmpty() }
    if (songs.isEmpty()) LetterAvatar(name, size)
    else Box(Modifier.testTag("artist_mosaic")) { com.sushant.tarang.ui.screens.CoverMosaic(songs, size, CircleShape) }
}

@Composable
fun LetterAvatar(name: String, size: androidx.compose.ui.unit.Dp) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg) = listOf(cs.primaryContainer to cs.onPrimaryContainer, cs.secondaryContainer to cs.onSecondaryContainer, cs.tertiaryContainer to cs.onTertiaryContainer)[(name.hashCode() and 0x7fffffff) % 3]
    Box(Modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Text(name.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "#", color = fg, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PlaylistsTab() {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val lists by vm.playlists.collectAsState()
    val lib by vm.library.collectAsState()
    var creating by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val ls = androidx.compose.foundation.lazy.rememberLazyListState()
    ScrollTopOnReselect(R0.LIBRARY) { ls.animateScrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize().testTag("playlists"), state = ls, contentPadding = PaddingValues(bottom = LocalDockPadding.current)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 4.dp, bottom = 12.dp).testTag("create_playlist")
                .clip(RoundedCornerShape(24.dp)).background(cs.primaryContainer).clickable(onClickLabel = "Create playlist") { creating = true }
                .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(cs.primary), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, null, tint = cs.onPrimary) }
                Spacer(Modifier.width(14.dp))
                Text("Create playlist", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = cs.onPrimaryContainer)
            }
        }
        if (lists.isEmpty()) item { Text("Make a playlist to keep songs together. Add songs from any song's ⋮ menu.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(20.dp)) }
        itemsIndexed(lists, key = { _, p -> p.id }) { i, p ->
            val songs = p.songIds.mapNotNull { lib.byId[it] }
            val c = groupCorners(i, lists.size)
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 3.dp).testTag("playlist_${p.id}")
                .clip(RoundedCornerShape(c[0], c[1], c[3], c[2])).background(cs.surfaceContainerLow)
                .clickable { nav.go(R0.playlist(p.id)) }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                CoverStack(songs, 52.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${plural(songs.size, "song")} · ${formatListen(songs.sumOf { it.durationMs })}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
            }
        }
    }
    if (creating) TextInputDialog("New playlist", "", "Create", onDismiss = { creating = false }, onConfirm = { n -> creating = false; if (n.isNotBlank()) vm.createPlaylist(n) })
}

/** Library → Songs → Genres: every genre as connected cards with song counts. */
@Composable
fun GenresScreen() {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val lib by vm.library.collectAsState()
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        InnerTopBar("Genres", nav::back)
        LazyColumn(Modifier.fillMaxSize().testTag("genres"), contentPadding = PaddingValues(bottom = LocalDockPadding.current)) {
            if (lib.genres.isEmpty()) { item { EmptyState(Icons.Rounded.Category, "No genres", "Genres appear when your songs have genre details.") }; return@LazyColumn }
            item {
                Text(plural(lib.genres.size, "genre"), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            }
            itemsIndexed(lib.genres, key = { _, g -> g.name }) { i, g ->
                val c = groupCorners(i, lib.genres.size)
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 3.dp).testTag("genre_${g.name}")
                    .clip(RoundedCornerShape(c[0], c[1], c[3], c[2])).background(cs.surfaceContainerLow)
                    .clickable { nav.go(R0.genre(g.name)) }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    CoverStack(g.songs, 52.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(g.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${plural(g.songs.size, "song")} · ${formatListen(g.durationMs)}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
                }
            }
        }
    }
}
