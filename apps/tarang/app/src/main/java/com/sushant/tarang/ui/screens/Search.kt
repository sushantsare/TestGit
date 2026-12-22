@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.sushant.tarang.data.plural
import com.sushant.tarang.ui.LocalDockPadding
import com.sushant.tarang.ui.LocalNav
import com.sushant.tarang.ui.LocalVm
import com.sushant.tarang.ui.R0
import com.sushant.tarang.ui.components.*

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SearchScreen() {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val lib by vm.library.collectAsState()
    val ui by vm.player.ui.collectAsState()
    val recent by vm.recentSearches.collectAsState()
    var q by rememberSaveable { mutableStateOf("") }
    val res = remember(q, lib) { vm.repo.search(q, lib) }
    val focus = remember { FocusRequester() }
    val kb = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }          // only when the page opens
    val cs = MaterialTheme.colorScheme

    val sel = rememberSongSelection()
    val where = rememberPlayingWhere()
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().statusBarsPadding().testTag("search")) {
        // one rounded search pill (Material 3 Expressive): ← back inside on the left, the text, × clear on the right
        if (sel.active) SelectionBar(sel)
        else TextField(q, { q = it }, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).heightIn(min = 56.dp).focusRequester(focus).testTag("search_field"),
            placeholder = { Text("Songs, artists, albums, folders") }, singleLine = true, shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(focusedContainerColor = cs.surfaceContainerHigh, unfocusedContainerColor = cs.surfaceContainerHigh,
                focusedIndicatorColor = cs.surfaceContainerHigh.copy(alpha = 0f), unfocusedIndicatorColor = cs.surfaceContainerHigh.copy(alpha = 0f)),
            leadingIcon = { IconButton(onClick = nav::back, modifier = Modifier.testTag("back")) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { q = "" }, modifier = Modifier.testTag("search_clear")) { Icon(Icons.Rounded.Close, "Clear search") } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { vm.rememberSearch(q); kb?.hide() }))
        LazyColumn(Modifier.fillMaxSize().testTag("search_list"), contentPadding = PaddingValues(bottom = LocalDockPadding.current)) {
            if (q.isBlank()) {
                if (recent.isNotEmpty()) {
                    item { SectionLabel("Recent searches") }
                    // recent searches as rounded chips: tap to search again, × to forget
                    item {
                        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("recent_chips"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            recent.forEach { r ->
                                InputChip(selected = false, onClick = { q = r }, label = { Text(r, maxLines = 1) }, shape = RoundedCornerShape(16.dp),
                                    leadingIcon = { Icon(Icons.Rounded.History, null, Modifier.size(18.dp)) },
                                    trailingIcon = { 
                                        // a round press shade and as big a tap area as the chip allows
                                        Box(Modifier.size(28.dp).clip(CircleShape).clickable { vm.forgetSearch(r) }.testTag("forget_$r"), contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Close, "Remove $r from recent searches", Modifier.size(18.dp)) } })
                            }
                        }
                    }
                } else item { EmptyState(Icons.Rounded.Search, "Search your music", "Find any song, artist, album or folder on your phone.") }
                return@LazyColumn
            }
            if (res.empty) { item { EmptyState(Icons.Rounded.SearchOff, "Nothing found", "No songs, artists, albums or folders match “$q”.") }; return@LazyColumn }
            if (res.songs.isNotEmpty()) {
                item { SectionLabel("Songs") }
                itemsIndexed(res.songs, key = { _, it -> "s${it.id}" }) { i, s ->
                    SongRow(s, index = i, count = res.songs.size, selected = s.id in sel.ids, onLongClick = { kb?.hide(); sel.start(s.id) },
                        onClick = { if (sel.active) sel.toggle(s.id) else { vm.rememberSearch(q); vm.player.tapSong(s, res.songs, "Search", "“$q”") } }, onMore = { nav.songMenu(s) })
                }
            }
            if (res.artists.isNotEmpty()) {
                item { SectionLabel("Artists") }
                itemsIndexed(res.artists, key = { _, it -> "a${it.name}" }) { i, a ->
                    ListCard(i, res.artists.size, "artist_${a.name}", { vm.rememberSearch(q); nav.go(R0.artist(a.name)) }, playing = where.artists.any { it.equals(a.name, true) }) { fg, fg2 ->
                        ArtistAvatar(a.name, 48.dp); Spacer(Modifier.width(14.dp)); CardText(a.name, plural(a.songs.size, "song"), fg, fg2)
                    }
                }
            }
            if (res.albums.isNotEmpty()) {
                item { SectionLabel("Albums") }
                itemsIndexed(res.albums, key = { _, it -> "al${it.id}" }) { i, a ->
                    ListCard(i, res.albums.size, "album_${a.id}", { vm.rememberSearch(q); nav.go(R0.album(a.id)) }, playing = where.albumId == a.id) { fg, fg2 ->
                        Cover(a.songs.first(), 48.dp, RoundedCornerShape(14.dp)); Spacer(Modifier.width(14.dp)); CardText(a.name, a.artist, fg, fg2)
                    }
                }
            }
            if (res.folders.isNotEmpty()) {
                item { SectionLabel("Folders") }
                itemsIndexed(res.folders, key = { _, it -> "f${it.path}" }) { i, f ->
                    ListCard(i, res.folders.size, "folder_${f.name}", { vm.rememberSearch(q); nav.go(R0.folder(f.path)) }, playing = where.folderPath == f.path) { fg, fg2 ->
                        CoverMosaic(f.songs, 48.dp, 14.dp); Spacer(Modifier.width(14.dp)); CardText(f.name, plural(f.songs.size, "song"), fg, fg2)
                    }
                }
            }
        }
    }
    if (sel.active) SelectionToolbar(sel, res.songs.map { it.id }, Modifier.align(Alignment.BottomCenter))
    }
}
