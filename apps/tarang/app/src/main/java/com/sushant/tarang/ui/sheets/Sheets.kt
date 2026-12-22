@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang.ui.sheets

import com.sushant.tarang.data.formatListen
import android.content.Intent
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.sushant.tarang.data.Song
import com.sushant.tarang.data.plural
import com.sushant.tarang.ui.LocalNav
import com.sushant.tarang.ui.MainVm
import com.sushant.tarang.ui.R0
import com.sushant.tarang.ui.components.ConfirmDialog
import com.sushant.tarang.ui.components.Cover
import com.sushant.tarang.ui.components.TextInputDialog
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

sealed class Sheet {
    data class SongMenu(val song: Song, val playlistId: Long?) : Sheet()
    data class PlayerMenu(val song: Song) : Sheet()
    data object Sleep : Sheet()
    data object Speed : Sheet()
    data object Sound : Sheet()
    data class AddToPlaylist(val ids: List<Long>) : Sheet()
    data class Info(val song: Song) : Sheet()
    data class FolderMenu(val folder: com.sushant.tarang.data.Folder) : Sheet()
}

fun shareSong(ctx: android.content.Context, song: Song) {
    // the file is also attached as ClipData: Android 18 no longer grants the receiving app access from EXTRA_STREAM alone
    val send = Intent(Intent.ACTION_SEND).setType(song.mime.ifBlank { "audio/*" })
        .putExtra(Intent.EXTRA_STREAM, song.uri).putExtra(Intent.EXTRA_TITLE, song.title)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = android.content.ClipData.newRawUri(song.title, song.uri)
    ctx.startActivity(Intent.createChooser(send, "Share “${song.title}”"))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetHost(sheet: Sheet?, vm: MainVm, set: (Sheet?) -> Unit) {
    if (sheet == null) return
    val state = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { state.hide() }.invokeOnCompletion { set(null) } }
    ModalBottomSheet(onDismissRequest = { set(null) }, sheetState = state, modifier = Modifier.testTag("sheet")) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 12.dp)) {
            when (sheet) {
                is Sheet.SongMenu -> SongMenu(sheet.song, sheet.playlistId, vm, close, set, fromPlayer = false)
                is Sheet.PlayerMenu -> SongMenu(sheet.song, null, vm, close, set, fromPlayer = true)
                Sheet.Sleep -> SleepSheet(vm, close)
                Sheet.Speed -> SpeedSheet(vm)
                Sheet.Sound -> com.sushant.tarang.ui.screens.SoundSheetContent()
                is Sheet.AddToPlaylist -> AddToPlaylistSheet(sheet.ids, vm, close)
                is Sheet.Info -> InfoSheet(sheet.song, vm, close)
                is Sheet.FolderMenu -> FolderMenu(sheet.folder, vm, close, set)
            }
        }
    }
}

/** Long-press a folder (Folders page): play, queue, pin, add to playlist, hide. */
@Composable
private fun FolderMenu(f: com.sushant.tarang.data.Folder, vm: MainVm, close: () -> Unit, set: (Sheet?) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val s by vm.settings.collectAsState()
    val nav = LocalNav.current
    val isPinned = f.path in s.pinnedFolders
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).testTag("fmenu"), verticalAlignment = Alignment.CenterVertically) {
        com.sushant.tarang.ui.screens.CoverMosaic(f.songs, 64.dp, 18.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${plural(f.songs.size, "song")} · ${formatListen(f.durationMs)} · ${f.path}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    MenuGroup {
        MenuItem(Icons.Rounded.PlayArrow, "Play", "fmenu_play") { vm.player.playList(f.songs, kind = "Folder", label = f.name); close() }
        MenuItem(Icons.Rounded.Shuffle, "Shuffle", "fmenu_shuffle") { vm.player.playList(f.songs, shuffle = true, kind = "Folder", label = f.name); close() }
        MenuItem(Icons.AutoMirrored.Rounded.PlaylistPlay, "Play next", "fmenu_next") { vm.player.playNext(f.songs); vm.snack.tryEmit("${f.name} plays next"); close() }
        MenuItem(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue", "fmenu_queue") { vm.player.addToQueue(f.songs); vm.snack.tryEmit("Added ${plural(f.songs.size, "song")} to the queue"); close() }
    }
    MenuGroup {
        MenuItem(Icons.Rounded.PushPin, if (isPinned) "Unpin" else "Pin to top", "fmenu_pin") {
            vm.setSettings { st -> st.copy(pinnedFolders = if (isPinned) st.pinnedFolders - f.path else st.pinnedFolders + f.path) }
            vm.snack.tryEmit(if (isPinned) "${f.name} unpinned" else "${f.name} pinned to the top"); close()
        }
        MenuItem(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist", "fmenu_playlist") { set(Sheet.AddToPlaylist(f.songs.map { it.id })) }
    }
    MenuGroup {
        MenuItem(Icons.Rounded.VisibilityOff, "Hide this folder", "fmenu_hide", danger = true) {
            // from the folder's own page there is nothing left to show, so it closes too
            if (nav.nav.currentDestination?.route?.startsWith("folder?") == true) nav.back()
            com.sushant.tarang.ui.screens.hideFolder(vm, f.path, f.name); close()
        }
    }
}

@Composable
private fun MenuItem(icon: ImageVector, text: String, tag: String, danger: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (danger) cs.errorContainer else cs.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (danger) cs.onErrorContainer else cs.onSecondaryContainer, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(16.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = if (danger) cs.error else cs.onSurface)
    }
}

/** Android 16-style group: big rounded outer corners, tight inner ones, 3 dp between rows. */
@Composable
private fun MenuGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), content = content)
}

@Composable
private fun SongMenu(song: Song, playlistId: Long?, vm: MainVm, close: () -> Unit, set: (Sheet?) -> Unit, fromPlayer: Boolean) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val liked by vm.liked.collectAsState()
    val isLiked = song.id in liked
    var confirmDelete by remember { mutableStateOf(false) }
    var pickArtist by remember { mutableStateOf(false) }
    fun go(route: String) { close(); nav.goFromPlayer(route) }
    Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Cover(song, 56.dp, RoundedCornerShape(14.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    Spacer(Modifier.height(6.dp))
    if (fromPlayer) MenuGroup {
        MenuItem(Icons.Rounded.Speed, "Speed", "menu_speed") { set(Sheet.Speed) }
        MenuItem(Icons.Rounded.Tune, "Sound", "menu_sound") { set(Sheet.Sound) }
        MenuItem(Icons.Rounded.Info, "Info", "menu_info") { set(Sheet.Info(song)) }
        MenuItem(Icons.Rounded.Edit, "Edit details", "menu_edit") { go(R0.edit(song.id)) }
    } else MenuGroup {
        MenuItem(Icons.AutoMirrored.Rounded.PlaylistPlay, "Play next", "menu_play_next") { vm.player.playNext(listOf(song)); vm.snack.tryEmit("Plays next"); close() }
        MenuItem(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue", "menu_add_queue") { vm.player.addToQueue(listOf(song)); vm.snack.tryEmit("Added to the queue"); close() }
        MenuItem(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist", "menu_add_playlist") { set(Sheet.AddToPlaylist(listOf(song.id))) }
        MenuItem(if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (isLiked) "Remove from Liked" else "Like", "menu_like") { vm.toggleLike(song.id); close() }
        MenuItem(Icons.Rounded.Edit, "Edit details", "menu_edit") { go(R0.edit(song.id)) }
    }
    // go to · share together; then removing and deleting at the bottom. (Clearing the queue lives in Up next's ⋮
    // menu and the mini player's swipe down, so it is not repeated here.)
    MenuGroup {
        MenuItem(Icons.Rounded.Folder, "Go to folder", "menu_folder") { go(R0.folder(song.folderPath)) }
        MenuItem(Icons.Rounded.Album, "Go to album", "menu_album") { go(R0.album(song.albumId)) }
        MenuItem(Icons.Rounded.Person, if (song.artists.size > 1) "Go to artist…" else "Go to artist", "menu_artist") {
            if (song.artists.size > 1) pickArtist = true else go(R0.artist(song.artists.firstOrNull() ?: song.artist))
        }
        MenuItem(Icons.Rounded.Share, "Share", "menu_share") { close(); shareSong(ctx, song) }
    }
    MenuGroup {
        if (playlistId != null) MenuItem(Icons.Rounded.RemoveCircleOutline, "Remove from this playlist", "menu_remove_pl") { vm.removeFromPlaylist(playlistId, song.id); close() }
        MenuItem(Icons.Rounded.DeleteOutline, "Delete from phone", "menu_delete", danger = true) { confirmDelete = true }
    }

    if (confirmDelete) ConfirmDialog("Delete “${song.title}”?", "The song file is removed from your phone for good. This can't be undone.", "Delete",
        onDismiss = { confirmDelete = false }, onConfirm = { confirmDelete = false; close(); vm.requestDelete(song) }, icon = Icons.Rounded.DeleteOutline)
    if (pickArtist) AlertDialog(onDismissRequest = { pickArtist = false }, title = { Text("Which artist?") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { song.artists.forEachIndexed { i, a ->
            val c = com.sushant.tarang.ui.components.groupCorners(i, song.artists.size, big = 20.dp)
            Text(a, Modifier.fillMaxWidth().clip(RoundedCornerShape(c[0], c[1], c[3], c[2])).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable { pickArtist = false; go(R0.artist(a)) }.testTag("pick_artist_$i").padding(horizontal = 16.dp, vertical = 14.dp), style = MaterialTheme.typography.bodyLarge)
        } }
    }, confirmButton = { TextButton(onClick = { pickArtist = false }) { Text("Cancel") } })
}

/**
 * Choose when the music stops (minutes or songs), then how (Fade out), then Start timer. Nothing changes until that button;
 * while a timer runs the button's place holds Turn off and Update.
 */
@Composable
private fun SleepSheet(vm: MainVm, close: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val endsAt by vm.hub.sleepEndsAt.collectAsState()
    val songs by vm.hub.sleepSongs.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1000); now = System.currentTimeMillis() } }
    val active = endsAt > now || songs > 0
    val set by vm.hub.sleepPick.collectAsState()
    val running = if (active) set else 0
    val runningFade by vm.hub.sleepFade.collectAsState()
    var pick by remember { mutableIntStateOf(running) }            // minutes, or songs as a minus number (see PlaybackHub.sleepPick)
    var fade by remember { mutableStateOf(if (active) runningFade else vm.prefs.now.sleepFade) }
    val chosen = pick != 0
    Text("Sleep timer", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
    Text(
        when { songs == 1 -> "Music stops when this song ends"; songs > 1 -> "Music stops after $songs songs, this one included"
            endsAt > now -> "Music stops in ${((endsAt - now) / 60000) + 1} min"; else -> "Stop the music after a while" },
        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp).testTag("sleep_status"))
    @Composable fun label(t: String) = Text(t, style = MaterialTheme.typography.titleSmall, color = cs.primary, modifier = Modifier.padding(start = 24.dp, top = 14.dp, bottom = 8.dp))
    @Composable fun minutes(l: List<Int>) = com.sushant.tarang.ui.components.SegmentedRow(l.map { "$it min" }, l.indexOf(pick), { i -> pick = l[i] },
        check = false, tagPrefix = "sleep_", tags = l.map { "$it" }, height = 48.dp, descriptions = l.map { "Stop the music in $it minutes" })
    @Composable fun count(l: List<Int>) = com.sushant.tarang.ui.components.SegmentedRow(l.map { if (it == 1) "This song" else "$it songs" }, l.indexOf(-pick), { i -> pick = -l[i] },
        check = false, tagPrefix = "sleep_songs_", tags = l.map { "$it" }, height = 48.dp,
        descriptions = l.map { if (it == 1) "Stop the music when this song ends" else "Stop the music after $it songs, this one included" })
    label("After some time")
    minutes(listOf(15, 30, 45)); Spacer(Modifier.height(6.dp)); minutes(listOf(60, 90))
    label("After some songs")
    count(listOf(1, 2, 3)); Spacer(Modifier.height(6.dp)); count(listOf(5, 10))
    Spacer(Modifier.height(16.dp))
    // grey until a time or a number of songs is chosen
    val lit by androidx.compose.animation.core.animateFloatAsState(if (chosen) 1f else 0.38f, label = "fadeRow")
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(22.dp)).background(cs.surfaceContainerHigh)
        .toggleable(fade, enabled = chosen, role = androidx.compose.ui.semantics.Role.Switch) { fade = it }.testTag("sleep_fade").padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).graphicsLayer { alpha = lit }) {
            Text("Fade out", style = MaterialTheme.typography.bodyLarge)
            Text("Lower the volume slowly over the last 30 seconds", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
        Switch(fade, null, enabled = chosen)
    }
    Spacer(Modifier.height(16.dp))
    fun start() {
        vm.setSettings { it.copy(sleepFade = fade) }
        // only Fade out changed: the timer keeps counting from where it is
        if (active && pick == running) vm.player.sleepFadeOnly(fade) else vm.player.sleep(pick.coerceAtLeast(0), (-pick).coerceAtLeast(0), fade)
        close()
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp).height(52.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (active) {
            FilledTonalButton({ vm.player.sleep(0, 0, fade); close() }, Modifier.weight(1f).fillMaxHeight().testTag("sleep_off")) { Text("Turn off") }
            Button(::start, Modifier.weight(1f).fillMaxHeight().testTag("sleep_update"), enabled = pick != running || fade != runningFade) { Text("Update") }
        } else Button(::start, Modifier.weight(1f).fillMaxHeight().testTag("sleep_start"), enabled = chosen) { Text("Start timer") }
    }
}

@Composable
private fun SpeedSheet(vm: MainVm) {
    val s by vm.settings.collectAsState()
    var speed by remember { mutableFloatStateOf(s.speed) }
    fun apply(v: Float, pitch: Boolean = s.keepPitch) {
        speed = v; vm.player.setSpeed(v, pitch); vm.setSettings { it.copy(speed = v, keepPitch = pitch) }
    }
    Text("Playback speed", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text("%.2fx".format(speed), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("speed_value"))
    }
    Slider(speed, { speed = (it * 20).roundToInt() / 20f }, valueRange = 0.5f..2f, steps = 29, onValueChangeFinished = { apply(speed) },
        modifier = Modifier.padding(horizontal = 24.dp).testTag("speed_slider"))
    // quick speeds as a connected pill group; the one in use is filled
    val quick = listOf(0.75f, 1f, 1.25f, 1.5f)
    com.sushant.tarang.ui.components.SegmentedRow(quick.map { if (it == 1f) "Normal" else "${it}x" }, quick.indexOf(speed), { i -> apply(quick[i]) },
        tagPrefix = "speed_", tags = quick.map { "$it" }, height = 48.dp)
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .clickable { apply(speed, !s.keepPitch) }.testTag("speed_pitch").padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Keep voice natural", style = MaterialTheme.typography.bodyLarge)
            Text("Voices don't sound higher or lower when the speed changes", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(s.keepPitch, { apply(speed, it) })
    }
}

@Composable
private fun InfoSheet(song: Song, @Suppress("UNUSED_PARAMETER") vm: MainVm, close: () -> Unit) {
    Text("Info", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).testTag("info"))
    Text(song.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
    Spacer(Modifier.height(8.dp))
    com.sushant.tarang.ui.player.InfoRows(song, MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.outlineVariant)
    Spacer(Modifier.height(16.dp))      // swipe down (or tap outside) to close
}

@Composable
private fun AddToPlaylistSheet(ids: List<Long>, vm: MainVm, close: () -> Unit) {
    val lists by vm.playlists.collectAsState()
    var picked by remember(lists) { mutableStateOf(lists.filter { p -> ids.all { it in p.songIds } }.map { it.id }.toSet()) }
    var creating by remember { mutableStateOf(false) }
    Text(if (ids.size == 1) "Add to playlist" else "Add ${plural(ids.size, "song")} to playlist", style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
    MenuGroup { MenuItem(Icons.Rounded.Add, "New playlist", "new_playlist") { creating = true } }
    if (lists.isNotEmpty()) MenuGroup {
        lists.forEach { p ->
            val on = p.id in picked
            Row(Modifier.fillMaxWidth().clickable { picked = if (on) picked - p.id else picked + p.id }.padding(start = 4.dp, end = 16.dp).testTag("pl_${p.id}"), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(on, { picked = if (on) picked - p.id else picked + p.id })
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(p.name, style = MaterialTheme.typography.bodyLarge)
                    Text(plural(p.songIds.size, "song"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    Button(onClick = { vm.setPlaylistMembership(ids, picked); close() }, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).testTag("pl_done")) { Text("Done") }
    if (creating) TextInputDialog("New playlist", "", "Create", onDismiss = { creating = false }, onConfirm = { name ->
        creating = false; if (name.isNotBlank()) { vm.createPlaylist(name, ids); close() }
    })
}
