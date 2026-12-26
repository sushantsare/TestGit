package com.sushant.vidone.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.sushant.vidone.PlayerActivity
import com.sushant.vidone.R
import com.sushant.vidone.VpApp
import com.sushant.vidone.data.*
import com.sushant.vidone.playback.PlayItem
import com.sushant.vidone.ui.theme.Sym
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@UnstableApi
class MainVm(application: Application) : AndroidViewModel(application) {
    val app = application as VpApp
    private val dao = app.repo.dao
    val repo = app.repo
    val library = app.repo.library
    val scanning = app.repo.scanning
    val settings = app.prefs.settings
    val bookmarks = dao.bookmarksFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val urls = dao.urlsFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val servers = dao.serversFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val privateItems = dao.privateFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val states = app.repo.states

    /** One-line messages shown as a snackbar (with optional Undo). */
    data class Msg(val text: String, val action: String? = null, val onAction: (() -> Unit)? = null)
    val messages = MutableSharedFlow<Msg>(extraBufferCapacity = 4)
    fun say(text: String, action: String? = null, onAction: (() -> Unit)? = null) { messages.tryEmit(Msg(text, action, onAction)) }

    /** File access granted (refreshed by MainActivity on every resume). */
    val hasAccess = MutableStateFlow(Access.has(application))

    /** Private folder unlocked for this visit (locks again when the app goes to the background). */
    val privateUnlocked = MutableStateFlow(false)

    /** The last video played (any source): the MX-style resume button plays it from where it stopped. */
    val lastPlayed: StateFlow<PlayItem?> = combine(states, library) { st, lib ->
        st.filter { it.lastPlayedAt > 0 }.maxByOrNull { it.lastPlayedAt }?.let { s ->
            lib.video(s.key)?.toItem() ?: s.toItem()
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun resumeLast(context: Context) {
        val item = lastPlayed.value ?: return
        if (driveMissing(item.key)) return
        val st = states.value.firstOrNull { it.key == item.key }
        val lib = library.value
        val folder = lib.video(item.key)?.let { lib.folder(it.e.folder) }
        val queue = folder?.let { f -> folderQueue(f).map { it.toItem() } }?.takeIf { q -> q.any { it.key == item.key } } ?: listOf(item)
        app.engine.open(queue, queue.indexOfFirst { it.key == item.key }.coerceAtLeast(0), st?.let { Fmt.resumeFrom(it.positionMs, it.durationMs) })
        context.startActivity(Intent(context, PlayerActivity::class.java))
    }

    fun finishSetup() = viewModelScope.launch { app.prefs.set { it.copy(setupDone = true) } }

    init {
        app.repo.rescan()
        app.usb.start()
        // plugged in or pulled out: its videos must not stay in the normal lists
        viewModelScope.launch { app.usb.drives.map { d -> d.map { it.id } }.distinctUntilChanged().drop(1).collect { app.repo.rescan() } }
        viewModelScope.launch { app.usb.removed.collect { say(app.getString(R.string.usb_removed)) } }
    }

    /** A video on a USB drive that isn't plugged in now: says so and returns true. */
    private fun driveMissing(key: String): Boolean {
        if (!UsbKey.isUsb(key) || app.usb.isConnected(key)) return false
        say(app.getString(R.string.usb_connect))
        return true
    }

    fun rescan() = app.repo.rescan()
    fun updateSettings(f: (Settings) -> Settings) = app.prefs.update(f)

    // ------------------------------------------------------------------ play
    fun play(context: Context, videos: List<Video>, start: Int) {
        if (videos.isEmpty()) return
        app.engine.open(videos.map { it.toItem() }, start)
        context.startActivity(Intent(context, PlayerActivity::class.java))
    }

    fun playItems(context: Context, items: List<PlayItem>, start: Int) {
        if (items.isEmpty() || driveMissing(items[start.coerceIn(items.indices)].key)) return
        app.engine.open(items, start)
        context.startActivity(Intent(context, PlayerActivity::class.java))
    }

    fun playUrl(context: Context, url: String) {
        val u = url.trim()
        val title = runCatching { u.toUri().lastPathSegment }.getOrNull()?.takeIf { it.isNotBlank() } ?: u
        playItems(context, listOf(PlayItem(u, u, Fmt.titleOf(title), isStream = true)), 0)
        viewModelScope.launch { dao.putUrl(UrlHistoryEntity(u, Fmt.titleOf(title), System.currentTimeMillis())) }
    }

    /** The queue is the list on screen: Next is the video below, Previous the one above. */
    fun folderQueue(folder: Folder, s: Settings = settings.value): List<Video> = com.sushant.vidone.ui.screens.sortVideos(folder.videos, s.sortOf(folder.path))

    // ------------------------------------------------------------------ library actions
    fun hideFolder(path: String) = viewModelScope.launch {
        repo.setFolderHidden(path, true)
        say(app.getString(R.string.msg_folder_hidden), app.getString(R.string.undo)) { viewModelScope.launch { repo.setFolderHidden(path, false) } }
    }
    fun unhideFolder(path: String) = viewModelScope.launch { repo.setFolderHidden(path, false) }
    fun setWatched(v: Video, w: Boolean) = viewModelScope.launch { repo.setWatched(v, w) }
    fun rename(v: Video, name: String) = viewModelScope.launch {
        repo.rename(v, name).onSuccess { say(app.getString(R.string.msg_renamed)) }.onFailure { say(it.message ?: app.getString(R.string.msg_rename_failed)) }
    }
    fun move(v: Video, folder: java.io.File) = viewModelScope.launch {
        repo.moveTo(v, folder).onSuccess { say(app.getString(R.string.msg_moved_to, folder.name)) }.onFailure { say(it.message ?: app.getString(R.string.msg_move_failed)) }
    }
    fun delete(videos: List<Video>, after: () -> Unit = {}) = viewModelScope.launch {
        val n = repo.delete(videos)
        say(if (n == videos.size) app.resources.getQuantityString(R.plurals.msg_deleted_n, n, n) else app.getString(R.string.msg_deleted_some, n, videos.size))
        after()
    }
    fun hide(v: Video) = viewModelScope.launch {
        repo.hide(v).onSuccess { say(app.getString(R.string.msg_hidden)) }.onFailure { say(it.message ?: app.getString(R.string.msg_hide_failed)) }
    }

    fun share(context: Context, videos: List<Video>) {
        if (videos.isEmpty()) return
        viewModelScope.launch {
            // the file provider reads its paths from the disk the first time
            val i = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ShareIntents.send("video/*", videos.map { ShareIntents.shareable(app, it.e.uri.toUri()) }, app.contentResolver) }
            runCatching { context.startActivity(Intent.createChooser(i, null)) }
        }
    }

    // ------------------------------------------------------------------ bookmarks
    fun deleteBookmark(b: BookmarkEntity) = viewModelScope.launch {
        dao.deleteBookmark(b); say(app.getString(R.string.msg_bookmark_deleted), app.getString(R.string.undo)) { viewModelScope.launch { dao.addBookmark(b.copy(id = 0)) } }
    }
    fun editBookmark(b: BookmarkEntity, note: String) = viewModelScope.launch { dao.updateBookmark(b.copy(note = note)) }

    // ------------------------------------------------------------------ network
    fun deleteUrl(url: String) = viewModelScope.launch { dao.deleteUrl(url) }
    fun saveServer(s: SmbServerEntity, onDone: (Long) -> Unit) = viewModelScope.launch {
        val id = dao.putServer(s); SmbPool.close(s.id); onDone(if (s.id == 0L) id else s.id)
    }
    fun deleteServer(id: Long) = viewModelScope.launch { SmbPool.close(id); dao.deleteServer(id) }

    // ------------------------------------------------------------------ private
    fun unhide(p: PrivateItemEntity) = viewModelScope.launch {
        app.repo.unhide(p).onSuccess { say(app.getString(R.string.msg_moved_back, java.io.File(it).parentFile?.name ?: app.getString(R.string.msg_its_folder))) }.onFailure { say(it.message ?: app.getString(R.string.msg_move_back_failed)) }
    }
    fun deletePrivate(p: PrivateItemEntity) = viewModelScope.launch { app.repo.deletePrivate(p); say(app.resources.getQuantityString(R.plurals.msg_deleted_n, 1, 1)) }
    fun hideUris(uris: List<android.net.Uri>) = viewModelScope.launch {
        var ok = 0
        for (u in uris) {
            val (name, path) = queryNamePath(u)
            if (app.repo.hideUri(u, name, path).isSuccess) ok++
        }
        say(if (ok == uris.size) app.resources.getQuantityString(R.plurals.msg_private_added, ok, ok) else app.getString(R.string.msg_private_added_some, ok, uris.size))
        app.repo.rescan()
    }
    private fun queryNamePath(u: android.net.Uri): Pair<String, String?> = runCatching {
        @Suppress("DEPRECATION")
        app.contentResolver.query(u, arrayOf(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, android.provider.MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
            if (c.moveToFirst()) (c.getString(0) ?: "video") to c.getString(1) else null
        }
    }.getOrNull() ?: ("video.mp4" to null)

    fun clearHistory() = viewModelScope.launch { dao.clearHistory(); say(app.getString(R.string.msg_history_cleared)) }
}

/** Something from the history that isn't in the library: a link, a computer's or a USB drive's video. */
fun PlayStateEntity.toItem(): PlayItem = PlayItem(key, uri, title, folder = if (UsbKey.isUsb(key)) UsbKey.of(UsbKey.drive(key), UsbKey.parent(UsbKey.path(key))) else "",
    isStream = !key.startsWith("/") && !UsbKey.isUsb(key))

fun Video.toItem() = PlayItem(key, e.uri, e.title, e.folder, e.durationMs)
