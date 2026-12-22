@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.sushant.tarang.data.LibraryLayout
import com.sushant.tarang.data.plural
import com.sushant.tarang.ui.LocalVm
import com.sushant.tarang.ui.components.FixedFontScale
import com.sushant.tarang.ui.components.groupCorners

private class Choice(val id: String, val icon: ImageVector, val name: String, val note: String? = null, val on: Boolean, val enabled: Boolean)

private fun tabIcon(id: String) = when (id) {
    "songs" -> Icons.Rounded.MusicNote; "albums" -> Icons.Rounded.Album; "artists" -> Icons.Rounded.Person
    "playlists" -> Icons.AutoMirrored.Rounded.QueueMusic; else -> Icons.Rounded.Category
}

/**
 * Settings → Library & folders → Customise Library. A small live picture of Library's top, then the pills (2–4) and the
 * shortcut cards (up to 3): tick what to show, drag the ticked ones into order. Every change is saved at once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomiseLibrarySheet(onDismiss: () -> Unit) {
    val vm = LocalVm.current
    val s by vm.settings.collectAsState()
    val lists by vm.playlists.collectAsState()
    val cs = MaterialTheme.colorScheme
    val state = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val tabs = s.libTabs
    // a card of a playlist that no longer exists doesn't take up a place
    val cards = s.libCards.filter { c -> LibraryLayout.playlistId(c)?.let { id -> lists.any { it.id == id } } ?: true }
    fun save(t: List<String> = tabs, c: List<String> = cards) =
        vm.setSettings { val nt = LibraryLayout.tabs(t); it.copy(libTabs = nt, libCards = LibraryLayout.cards(c, nt)) }
    var picking by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, modifier = Modifier.testTag("library_sheet")) {
        // the title and the picture stay in view while the choices scroll under them
        Column {
            Text("Customise Library", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp))
            Spacer(Modifier.height(14.dp))
            Preview(tabs, cards.map { c -> cardIcon(c) to (LibraryLayout.playlistId(c)?.let { id -> lists.firstOrNull { it.id == id }?.name } ?: LibraryLayout.CARDS[c].orEmpty()) })
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 20.dp)) {
            Head("Pills at the top", "Show ${LibraryLayout.MIN_TABS} to ${LibraryLayout.MAX_TABS}. Library opens on the first one.")
            val tabRows = (tabs + LibraryLayout.TABS.keys.filter { it !in tabs }).map { id ->
                val on = id in tabs
                Choice(id, tabIcon(id), LibraryLayout.TABS.getValue(id), null, on, if (on) tabs.size > LibraryLayout.MIN_TABS else tabs.size < LibraryLayout.MAX_TABS)
            }
            ChoiceList(tabRows, "lt_", tabs, { id -> save(t = if (id in tabs) tabs - id else tabs + id) }, { save(t = it) })

            Head("Cards below", "Show up to ${LibraryLayout.MAX_CARDS}, or none to hide the row.")
            val room = cards.size < LibraryLayout.MAX_CARDS
            val mine = cards.firstOrNull { LibraryLayout.playlistId(it) != null }
            val all = cards + LibraryLayout.CARDS.keys.filter { it !in cards } + (if (mine == null) listOf("playlist") else emptyList())
            val cardRows = all.map { id ->
                val on = id in cards
                when {
                    id == "playlist" -> Choice(id, cardIcon(id), "One of your playlists", if (lists.isEmpty()) "Make a playlist first" else null, false, room && lists.isNotEmpty())
                    LibraryLayout.playlistId(id) != null -> Choice(id, cardIcon(id), lists.firstOrNull { it.id == LibraryLayout.playlistId(id) }?.name.orEmpty(), "Playlist", true, true)
                    id == "genres" && "genres" in tabs -> Choice(id, cardIcon(id), "Genres", "Already a pill", false, false)
                    else -> Choice(id, cardIcon(id), LibraryLayout.CARDS.getValue(id), null, on, on || room)
                }
            }
            ChoiceList(cardRows, "lc_", cards, { id ->
                if (id == "playlist") { if (lists.size == 1) save(c = cards + (LibraryLayout.PLAYLIST + lists[0].id)) else picking = !picking }
                else save(c = if (id in cards) cards - id else cards + id)
            }, { save(c = it) })
            // which playlist? (only when there is more than one)
            if (picking && mine == null && room) {
                Head("Which playlist?", null)
                lists.forEachIndexed { i, p ->
                    val c = groupCorners(i, lists.size)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 3.dp).heightIn(min = 56.dp).clip(RoundedCornerShape(c[0], c[1], c[3], c[2]))
                        .background(cs.surfaceContainerHigh).clickable { picking = false; save(c = cards + (LibraryLayout.PLAYLIST + p.id)) }
                        .padding(horizontal = 16.dp).testTag("lc_pick_${p.id}"), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(plural(p.songIds.size, "song"), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    }
                }
            }
            if (tabs != LibraryLayout.DEFAULT_TABS || cards != LibraryLayout.DEFAULT_CARDS) {
                Spacer(Modifier.height(16.dp))
                FilledTonalButton(onClick = { picking = false; save(LibraryLayout.DEFAULT_TABS, LibraryLayout.DEFAULT_CARDS) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(52.dp).testTag("library_reset")) {
                    Icon(Icons.Rounded.RestartAlt, null); Spacer(Modifier.width(8.dp)); Text("Reset")
                }
            }
        }
    }
}

@Composable
private fun Head(title: String, note: String?) {
    Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Ticked rows first (in their order, with a drag handle), then the rest. Rows swap places as the finger passes them. */
@Composable
private fun ChoiceList(rows: List<Choice>, tag: String, order: List<String>, onToggle: (String) -> Unit, onOrder: (List<String>) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var drag by remember { mutableStateOf<String?>(null) }
    var dy by remember { mutableFloatStateOf(0f) }
    val now by rememberUpdatedState(order)
    val apply by rememberUpdatedState(onOrder)
    Column(Modifier.padding(horizontal = 14.dp)) {
        rows.forEachIndexed { i, r ->
            key(r.id) {
                val c = groupCorners(i, rows.size, big = 22.dp)
                val up = drag == r.id
                Row(Modifier.zIndex(if (up) 1f else 0f).graphicsLayer { if (up) { translationY = dy; shadowElevation = 12f; shape = RoundedCornerShape(16.dp) } }
                    .padding(bottom = 3.dp).fillMaxWidth().height(56.dp).clip(RoundedCornerShape(c[0], c[1], c[3], c[2])).background(cs.surfaceContainerHigh)
                    .clickable(enabled = r.enabled) { onToggle(r.id) }.testTag(tag + r.id.replace(':', '_')), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).alpha(if (r.enabled || r.on) 1f else 0.4f).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(r.on, { onToggle(r.id) }, enabled = r.enabled)
                        Icon(r.icon, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(r.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (r.note != null) Text(r.note, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp), maxLines = 1)
                    }
                    if (r.on && order.size > 1) Box(Modifier.size(52.dp).pointerInput(r.id) {
                        val step = 59.dp.toPx()          // one row and its gap
                        detectDragGestures(onDragStart = { drag = r.id; dy = 0f }, onDragEnd = { drag = null; dy = 0f }, onDragCancel = { drag = null; dy = 0f }) { ch, a ->
                            ch.consume(); dy += a.y
                            val at = now.indexOf(r.id)
                            if (dy > step / 2 && at in 0 until now.lastIndex) { apply(now.toMutableList().apply { add(at + 1, removeAt(at)) }); dy -= step }
                            else if (dy < -step / 2 && at > 0) { apply(now.toMutableList().apply { add(at - 1, removeAt(at)) }); dy += step }
                        }
                    }.testTag("${tag}drag_${r.id.replace(':', '_')}"), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.DragHandle, "Drag to reorder ${r.name}", tint = cs.onSurfaceVariant) }
                }
            }
        }
    }
}

/** A small live picture of Library's top. */
@Composable
private fun Preview(tabs: List<String>, cards: List<Pair<ImageVector, String>>) {
    val cs = MaterialTheme.colorScheme
    val tones = listOf(cs.primaryContainer to cs.onPrimaryContainer, cs.secondaryContainer to cs.onSecondaryContainer, cs.tertiaryContainer to cs.onTertiaryContainer)
    FixedFontScale {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(24.dp)).background(cs.background).padding(14.dp)
            .clearAndSetSemantics { contentDescription = "Preview: " + (tabs.map { LibraryLayout.TABS[it] } + cards.map { it.second }).joinToString() }.testTag("library_preview")) {
            Text("Library", style = com.sushant.tarang.ui.theme.RoundTitle, fontSize = 18.sp, color = cs.onSurface)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                tabs.forEachIndexed { i, t ->
                    val l = if (i == 0) 14.dp else 5.dp; val r = if (i == tabs.lastIndex) 14.dp else 5.dp
                    Box(Modifier.weight(1f).height(28.dp).clip(if (i == 0) RoundedCornerShape(14.dp) else RoundedCornerShape(l, r, r, l)).background(if (i == 0) cs.primary else cs.surfaceContainerHigh),
                        contentAlignment = Alignment.Center) {
                        Text(LibraryLayout.TABS[t].orEmpty(), fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, color = if (i == 0) cs.onPrimary else cs.onSurface, maxLines = 1)
                    }
                }
            }
            if (cards.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    cards.forEachIndexed { i, (ic, name) ->
                        val (bg, fg) = tones[i % 3]
                        Column(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(14.dp)).background(bg).padding(horizontal = 6.dp), verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(ic, null, tint = fg, modifier = Modifier.size(16.dp))
                            Text(name, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}
