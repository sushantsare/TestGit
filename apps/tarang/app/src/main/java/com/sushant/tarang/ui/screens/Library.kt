@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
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

/** Songs picked in a list. [active] stays on with nothing picked ("0 selected"), so Deselect all doesn't leave the mode. */
class SongSelection {
    var active by mutableStateOf(false); private set
    var ids by mutableStateOf(setOf<Long>()); private set
    fun start(id: Long? = null) { active = true; if (id != null) ids = ids + id }
    fun toggle(id: Long) { ids = if (id in ids) ids - id else ids + id }
    fun pick(all: Collection<Long>) { ids = all.toSet() }
    fun clear() { active = false; ids = emptySet() }
}
@Composable
fun rememberSongSelection(): SongSelection { val s = remember { SongSelection() }; BackHandler(s.active) { s.clear() }; return s }

@Composable
fun LibraryScreen() {
    val s by LocalVm.current.settings.collectAsState()
    // a new choice in Customise Library starts the page fresh on its first pill
    key(s.libTabs) { LibraryPages(s.libTabs, s) }
}

@Composable
private fun LibraryPages(tabs: List<String>, s: Settings) {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val lib by vm.library.collectAsState()
    val sel = rememberSongSelection()
    val pager = androidx.compose.foundation.pager.rememberPagerState { tabs.size }
    val tab = tabs[pager.currentPage.coerceIn(tabs.indices)]
    val scope = rememberCoroutineScope()
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.collect { sel.clear() } }
    // the sort you pick is remembered (it is the same order the next time Library opens)
    var sortDialog by remember { mutableStateOf(false) }
    val sorted = vm.repo.sort(lib.songs, s.defaultSort)

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().testTag("library")) {
        if (sel.active) SelectionBar(sel, 66.dp)          // as tall as the title row, so the pills below don't move
        else PageHeader("Library", Modifier.statusBarsPadding()) {
            TabTopActions(R0.LIBRARY, TopAction(Icons.Rounded.Search, "Search", "open_search") { nav.go(R0.SEARCH) },
                if (tab == "songs" || tab == "albums" || tab == "artists") TopAction(Icons.AutoMirrored.Rounded.Sort, "Sort", "sort") { sortDialog = true } else null)
        }
        // connected pill group: the selected section fills and rounds out fully (no tick); swiping the
        // pages below moves the selection with it
        SegmentedRow(tabs.map { LibraryLayout.TABS.getValue(it) }, pager.currentPage, { i -> scope.launch { pager.animateScrollToPage(i) } }, check = false,
            tagPrefix = "libtab_", modifier = Modifier.padding(bottom = 4.dp), tags = tabs)
        androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxSize().testTag("library_pager"), beyondViewportPageCount = 0,
            userScrollEnabled = !sel.active, key = { tabs[it] }) { page ->
            // the shortcut cards sit at the top of the first page
            val cards: (@Composable () -> Unit)? = if (page == 0 && s.libCards.isNotEmpty() && lib.songs.isNotEmpty()) { { ShortcutCards(s.libCards) } } else null
            when (tabs[page]) {
                "songs" -> SongsTab(sorted, s.defaultSort, sel, cards)
                "albums" -> AlbumsTab(when (s.albumSort) { 1 -> lib.albums.sortedBy { it.artist.lowercase() }; 2 -> lib.albums.sortedByDescending { it.year }; else -> lib.albums.sortedBy { it.name.lowercase() } }, s.albumSort, cards)
                "artists" -> ArtistsTab(if (s.artistSort == 1) lib.artists.sortedByDescending { it.songs.size } else lib.artists, s.artistSort, cards)
                "genres" -> GenreList(cards, Modifier.testTag("genres_tab"))
                else -> PlaylistsTab(cards)
            }
        }
    }
    if (sel.active) SelectionToolbar(sel, sorted.map { it.id }, modifier = Modifier.align(Alignment.BottomCenter))
    }
    // sorting: a small bottom sheet with pill buttons
    if (sortDialog) when (tab) {
        "songs" -> PickerSheet("Sort songs", SongSort.entries, s.defaultSort, { it.short }, "sort_sheet", { sortDialog = false }) { v -> vm.setSettings { it.copy(defaultSort = v) }; sortDialog = false }
        "albums" -> PickerSheet("Sort albums", listOf(0, 1, 2), s.albumSort, { ALBUM_SORTS[it] }, "sort_sheet", { sortDialog = false }) { v -> vm.setSettings { it.copy(albumSort = v) }; sortDialog = false }
        "artists" -> PickerSheet("Sort artists", listOf(0, 1), s.artistSort, { listOf("Name", "Most songs")[it] }, "sort_sheet", { sortDialog = false }) { v -> vm.setSettings { it.copy(artistSort = v) }; sortDialog = false }
    }
}
private val ALBUM_SORTS = listOf("Name", "Artist", "Newest")

/** The small picture of each shortcut card. */
fun cardIcon(id: String): androidx.compose.ui.graphics.vector.ImageVector = when (id) {
    "liked" -> Icons.Rounded.Favorite; "genres" -> Icons.Rounded.Category; "shuffle" -> Icons.Rounded.Shuffle
    "recent" -> Icons.Rounded.NewReleases; "played" -> Icons.Rounded.History; "repeat" -> Icons.Rounded.Repeat
    "forgotten" -> Icons.Rounded.AutoAwesome; "never" -> Icons.Rounded.HeadsetOff; else -> Icons.AutoMirrored.Rounded.QueueMusic
}

/** The row of up to 3 shortcut cards the user picked in Settings → Customise Library. */
@Composable
private fun ShortcutCards(cards: List<String>) {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val lib by vm.library.collectAsState()
    val liked by vm.liked.collectAsState()
    val counts by vm.counts.collectAsState()
    val lists by vm.playlists.collectAsState()
    val cs = MaterialTheme.colorScheme
    val tones = listOf(cs.primaryContainer to cs.onPrimaryContainer, cs.secondaryContainer to cs.onSecondaryContainer, cs.tertiaryContainer to cs.onTertiaryContainer)
    // a card whose playlist was deleted is simply left out
    val shown = cards.filter { c -> LibraryLayout.playlistId(c)?.let { id -> lists.any { it.id == id } } ?: true }
    if (shown.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp).height(IntrinsicSize.Max).testTag("library_cards"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEachIndexed { i, id ->
            val (bg, fg) = tones[i % 3]
            val m = Modifier.weight(1f).testTag("tile_" + id.replace(':', '_'))
            val mixKind = when (id) { "recent" -> MixKind.RECENT; "played" -> MixKind.PLAYED; "repeat" -> MixKind.ON_REPEAT; "forgotten" -> MixKind.FORGOTTEN; "never" -> MixKind.NEVER; else -> null }
            val mixSize = remember(lib, counts, liked, mixKind) { mixKind?.let { vm.repo.mix(it, lib).size } ?: 0 }
            when {
                id == "liked" -> Tile(cardIcon(id), "Liked", plural(liked.size, "song"), bg, fg, m) { nav.go(R0.LIKED) }
                id == "genres" -> Tile(cardIcon(id), "Genres", plural(lib.genres.size, "genre"), bg, fg, m) { nav.go(R0.GENRES) }
                id == "shuffle" -> Tile(cardIcon(id), "Shuffle all", plural(lib.songs.size, "song"), bg, fg, m) { vm.player.playList(lib.songs, shuffle = true, kind = "Library", label = "All songs") }
                mixKind != null -> Tile(cardIcon(id), LibraryLayout.CARDS.getValue(id), plural(mixSize, "song"), bg, fg, m) { nav.go(R0.mix(mixKind.name)) }
                else -> lists.firstOrNull { it.id == LibraryLayout.playlistId(id) }?.let { p ->
                    Tile(cardIcon(id), p.name, plural(p.songIds.count { it in lib.byId }, "song"), bg, fg, m) { nav.go(R0.playlist(p.id)) } }
            }
        }
    }
}

@Composable
fun SelectionBar(sel: SongSelection, height: androidx.compose.ui.unit.Dp = 64.dp) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().height(height).padding(horizontal = 12.dp).testTag("selection_bar"), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClickLabel = "Stop selecting") { sel.clear() }.testTag("sel_close"), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Close, "Stop selecting") }
        Spacer(Modifier.width(12.dp))
        Text("${sel.ids.size} selected", style = com.sushant.tarang.ui.theme.RoundTitle, fontSize = 22.sp, modifier = Modifier.weight(1f).testTag("sel_count"))
    }
}

/** Whether the floating selection toolbar is on screen (the app lifts snackbars above it). */
object SelectionBarState { var shown by androidx.compose.runtime.mutableStateOf(false) }

/**
 * Floating toolbar at the bottom while songs are selected (in thumb reach); Delete is the red one. Select all turns into
 * Deselect all once everything is picked; with nothing picked the actions are dimmed and × (or Back) leaves.
 */
@Composable
fun SelectionToolbar(sel: SongSelection, all: List<Long>, modifier: Modifier = Modifier) {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val lib by vm.library.collectAsState()
    val cs = MaterialTheme.colorScheme
    val songs = all.filter { it in sel.ids }.mapNotNull { lib.byId[it] }
    var confirm by remember { mutableStateOf(false) }
    // lift messages (snackbars) above this toolbar while it is shown, so they never cover its buttons
    androidx.compose.runtime.DisposableEffect(Unit) { SelectionBarState.shown = true; onDispose { SelectionBarState.shown = false } }
    Box(modifier.fillMaxWidth().padding(bottom = LocalDockPadding.current), contentAlignment = Alignment.Center) {
        Row(Modifier.shadow(10.dp, androidx.compose.foundation.shape.CircleShape).clip(androidx.compose.foundation.shape.CircleShape)
            .background(cs.inverseSurface).padding(6.dp).testTag("selection_toolbar"), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            @Composable fun Btn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, tag: String, danger: Boolean = false, enabled: Boolean = songs.isNotEmpty(), onClick: () -> Unit) {
                Box(Modifier.size(48.dp).graphicsLayer { alpha = if (enabled) 1f else 0.38f }.clip(androidx.compose.foundation.shape.CircleShape).background(if (danger) cs.error else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable(enabled = enabled, onClickLabel = desc, onClick = onClick).testTag(tag), contentAlignment = Alignment.Center) {
                    Icon(icon, desc, tint = if (danger) cs.onError else cs.inverseOnSurface)
                }
            }
            Btn(Icons.Rounded.PlayArrow, "Play selected", "sel_play") { vm.player.playList(songs, kind = "Library", label = "Selected songs"); sel.clear() }
            Btn(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue", "sel_queue") { vm.player.addToQueue(songs); vm.snack.tryEmit("Added ${plural(songs.size, "song")} to the queue"); sel.clear() }
            Btn(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist", "sel_playlist") { nav.sheet(Sheet.AddToPlaylist(songs.map { it.id })); sel.clear() }
            Btn(Icons.Rounded.FavoriteBorder, "Like selected", "sel_like") { vm.likeMany(songs.map { it.id }, true); sel.clear() }
            val every = all.isNotEmpty() && sel.ids.size >= all.size
            Btn(if (every) Icons.Rounded.Deselect else Icons.Rounded.SelectAll, if (every) "Deselect all" else "Select all", if (every) "deselect_all" else "select_all", enabled = true) {
                sel.pick(if (every) emptyList() else all) }
            Btn(Icons.Rounded.Delete, "Delete selected", "sel_delete", danger = true) { confirm = true }
        }
    }
    if (confirm) ConfirmDialog("Delete ${plural(songs.size, "song")}?", "The song files are removed from your phone for good. This can't be undone.", "Delete",
        { confirm = false }, { confirm = false; vm.requestDeleteMany(songs); sel.clear() }, icon = Icons.Rounded.Delete)
}

@Composable
private fun SongsTab(songs: List<Song>, sort: SongSort, sel: SongSelection, cards: (@Composable () -> Unit)?) {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val cs = MaterialTheme.colorScheme
    val ls = androidx.compose.foundation.lazy.rememberLazyListState()
    ScrollTopOnReselect(R0.LIBRARY) { ls.animateScrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize().testTag("songs_list"), state = ls, contentPadding = PaddingValues(bottom = LocalDockPadding.current)) {
        if (songs.isEmpty()) { item { EmptyState(Icons.Rounded.MusicOff, "No songs yet", "Songs on your phone show up here.") }; return@LazyColumn }
        if (cards != null) item { cards() }
        item {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${plural(songs.size, "song")} · ${sort.label}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
                // (while selecting, × at the top leaves; no second button for it here)
                if (!sel.active) TextButton(onClick = { sel.start() }, Modifier.testTag("select")) { Text("Select") }
            }
        }
        itemsIndexed(songs, key = { _, s -> s.id }) { i, s ->
            SongRow(s, index = i, count = songs.size, selected = s.id in sel.ids,
                onClick = { if (sel.active) sel.toggle(s.id) else vm.player.tapSong(s, songs, "Library", "All songs") },
                onLongClick = { sel.start(s.id) },
                onMore = { nav.songMenu(s) })
        }
    }
}

@Composable
private fun Tile(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: () -> Unit) {
    // three side by side: icon on top, then the name and a count; a tight control, so its text keeps a fixed size
    com.sushant.tarang.ui.components.FixedFontScale { Column(modifier.fillMaxHeight().clip(RoundedCornerShape(24.dp)).background(bg).clickable(onClickLabel = title, onClick = onClick).padding(14.dp)) {
        Icon(icon, null, tint = fg)
        Spacer(Modifier.height(10.dp))
        Text(title, color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.weight(1f))          // the counts line up even when one name needs two lines
        Text(sub, color = fg.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    }
}

@Composable
private fun AlbumsTab(albums: List<Album>, sort: Int, cards: (@Composable () -> Unit)?) {
    val nav = LocalNav.current
    val where = rememberPlayingWhere()
    val cs = MaterialTheme.colorScheme
    if (albums.isEmpty()) { EmptyState(Icons.Rounded.Album, "No albums", "Albums appear when your songs have album details."); return }
    val gs = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    ScrollTopOnReselect(R0.LIBRARY) { gs.animateScrollToItem(0) }
    LazyVerticalGrid(GridCells.Adaptive(156.dp), Modifier.fillMaxSize().testTag("albums_grid"), state = gs,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = LocalDockPadding.current),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // (the cards bring their own 12dp side space and the grid already has it, so they are laid out over it)
        if (cards != null) item(span = { GridItemSpan(maxLineSpan) }) {
            Box(Modifier.layout { m, c ->
                val side = 12.dp.roundToPx(); val w = c.maxWidth + 2 * side
                val pl = m.measure(c.copy(minWidth = w, maxWidth = w))
                layout(c.maxWidth, pl.height) { pl.place(-side, 0) }
            }) { cards() }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text("${plural(albums.size, "album")} · ${ALBUM_SORTS[sort.coerceIn(0, 2)]}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp).padding(top = 12.dp, bottom = 4.dp).testTag("albums_summary"))
        }
        items(albums, key = { it.id }) { a ->
            val on = where.albumId == a.id
            Column(Modifier.testTag("album_${a.id}").clip(RoundedCornerShape(24.dp)).background(if (on) cs.primaryContainer else cs.surfaceContainer)
                .clickable { nav.go(R0.album(a.id)) }.semantics { if (on) stateDescription = "Playing now" }.padding(10.dp)) {
                BoxWithConstraints { Cover(a.songs.first(), maxWidth, RoundedCornerShape(18.dp)) }
                Spacer(Modifier.height(8.dp))
                TileText(a.name, a.artist + if (a.year > 0) " · ${a.year}" else "", on)
            }
        }
    }
}

/** Name + one line under a cover tile (albums, folders); the one playing now shows dancing bars. */
@Composable
fun TileText(title: String, sub: String, playing: Boolean, bars: Boolean = true) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (playing) cs.onPrimaryContainer else cs.onSurface)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = if (playing) cs.onPrimaryContainer.copy(alpha = 0.8f) else cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (playing && bars) DancingBars(cs.onPrimaryContainer, LocalNowPlaying.current.isPlaying, Modifier.padding(start = 6.dp), height = 16.dp)
    }
}

@Composable
private fun ArtistsTab(artists: List<Artist>, sort: Int, cards: (@Composable () -> Unit)?) {
    val nav = LocalNav.current
    val where = rememberPlayingWhere()
    val cs = MaterialTheme.colorScheme
    val ls = androidx.compose.foundation.lazy.rememberLazyListState()
    ScrollTopOnReselect(R0.LIBRARY) { ls.animateScrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize().testTag("artists_list"), state = ls, contentPadding = PaddingValues(bottom = LocalDockPadding.current)) {
        if (artists.isEmpty()) { item { EmptyState(Icons.Rounded.Person, "No artists", "Artists appear when your songs have artist details.") }; return@LazyColumn }
        if (cards != null) item { cards() }
        item {
            Text("${plural(artists.size, "artist")} · ${if (sort == 1) "Most songs" else "Name"}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        }
        itemsIndexed(artists, key = { _, a -> a.name }) { i, a ->
            // the artist(s) of the song playing now get the accent pill
            ListCard(i, artists.size, "artist_${a.name}", { nav.go(R0.artist(a.name)) }, playing = where.artists.any { it.equals(a.name, true) }) { fg, fg2 ->
                ArtistAvatar(a.name, 48.dp)
                Spacer(Modifier.width(14.dp))
                CardText(a.name, "${plural(a.songs.size, "song")} · ${plural(a.albumCount, "album")}", fg, fg2)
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
    val songs = remember(name, lib) { lib.artists.firstOrNull { it.name.equals(name, true) }?.songs.orEmpty() }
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
private fun PlaylistsTab(cards: (@Composable () -> Unit)?) {
    val where = rememberPlayingWhere()
    val vm = LocalVm.current
    val nav = LocalNav.current
    val lists by vm.playlists.collectAsState()
    val lib by vm.library.collectAsState()
    var creating by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val ls = androidx.compose.foundation.lazy.rememberLazyListState()
    ScrollTopOnReselect(R0.LIBRARY) { ls.animateScrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize().testTag("playlists"), state = ls, contentPadding = PaddingValues(bottom = LocalDockPadding.current)) {
        if (cards != null) item { cards() }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = if (cards != null) 0.dp else 12.dp, bottom = 12.dp).testTag("create_playlist")
                .clip(RoundedCornerShape(24.dp)).background(cs.primaryContainer).clickable(onClickLabel = "Create playlist") { creating = true }
                .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(cs.primary), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, null, tint = cs.onPrimary) }
                Spacer(Modifier.width(14.dp))
                Text("Create playlist", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = cs.onPrimaryContainer)
            }
        }
        if (lists.isEmpty()) item { EmptyState(Icons.AutoMirrored.Rounded.QueueMusic, "No playlists yet", "Make one to keep songs together. Add songs from any song's ⋮ menu.", Modifier.testTag("playlists_empty")) }
        itemsIndexed(lists, key = { _, p -> p.id }) { i, p ->
            val songs = p.songIds.mapNotNull { lib.byId[it] }
            ListCard(i, lists.size, "playlist_${p.id}", { nav.go(R0.playlist(p.id)) }, playing = where.playlist == p.name) { fg, fg2 ->
                CoverStack(songs, 52.dp)
                Spacer(Modifier.width(14.dp))
                CardText(p.name, "${plural(songs.size, "song")} · ${formatListen(songs.sumOf { it.durationMs })}", fg, fg2)
            }
        }
    }
    if (creating) TextInputDialog("New playlist", "", "Create", onDismiss = { creating = false }, onConfirm = { n -> creating = false; if (n.isNotBlank()) vm.createPlaylist(n) })
}

/** Every genre as connected cards with song counts: Library's Genres pill, or its own page from the Genres card. */
@Composable
private fun GenreList(cards: (@Composable () -> Unit)?, modifier: Modifier = Modifier) {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val lib by vm.library.collectAsState()
    val where = rememberPlayingWhere()
    val cs = MaterialTheme.colorScheme
    val ls = androidx.compose.foundation.lazy.rememberLazyListState()
    ScrollTopOnReselect(R0.LIBRARY) { ls.animateScrollToItem(0) }
    LazyColumn(modifier.fillMaxSize(), state = ls, contentPadding = PaddingValues(bottom = LocalDockPadding.current)) {
        if (lib.genres.isEmpty()) { item { EmptyState(Icons.Rounded.Category, "No genres", "Genres appear when your songs have genre details.") }; return@LazyColumn }
        if (cards != null) item { cards() }
        item {
            Text(plural(lib.genres.size, "genre"), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        }
        itemsIndexed(lib.genres, key = { _, g -> g.name }) { i, g ->
            ListCard(i, lib.genres.size, "genre_${g.name}", { nav.go(R0.genre(g.name)) }, playing = where.genre == g.name) { fg, fg2 ->
                CoverStack(g.songs, 52.dp)
                Spacer(Modifier.width(14.dp))
                CardText(g.name, "${plural(g.songs.size, "song")} · ${formatListen(g.durationMs)}", fg, fg2)
            }
        }
    }
}

@Composable
fun GenresScreen() {
    val nav = LocalNav.current
    Column(Modifier.fillMaxSize()) {
        InnerTopBar("Genres", nav::back)
        GenreList(null, Modifier.testTag("genres"))
    }
}
