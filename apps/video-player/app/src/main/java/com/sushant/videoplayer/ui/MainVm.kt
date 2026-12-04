package com.sushant.videoplayer.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.sushant.videoplayer.PlayerActivity
import com.sushant.videoplayer.VpApp
import com.sushant.videoplayer.data.*
import com.sushant.videoplayer.playback.PlayItem
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/** A bottom-bar tab: Library and Settings are fixed; the 3 middle slots are built-in or the user's own tabs. */
data class NavTab(val key: String, val route: String, val label: String, val icon: ImageVector, val color: Int = -1)

object TabIcons {
    val all: List<Pair<String, ImageVector>> = listOf(
        "star" to Icons.Outlined.StarOutline, "school" to Icons.Outlined.School, "movie" to Icons.Outlined.Movie, "music" to Icons.Outlined.MusicNote,
        "cricket" to Icons.Outlined.SportsCricket, "book" to Icons.Outlined.MenuBook, "heart" to Icons.Outlined.FavoriteBorder, "family" to Icons.Outlined.FamilyRestroom,
        "work" to Icons.Outlined.WorkOutline, "language" to Icons.Outlined.Translate, "science" to Icons.Outlined.Science, "history" to Icons.Outlined.HistoryEdu,
        "theaters" to Icons.Outlined.Theaters, "tv" to Icons.Outlined.LiveTv, "kids" to Icons.Outlined.ChildCare, "yoga" to Icons.Outlined.SelfImprovement,
        "travel" to Icons.Outlined.TravelExplore, "party" to Icons.Outlined.Celebration, "fitness" to Icons.Outlined.FitnessCenter, "pets" to Icons.Outlined.Pets,
    )
    fun of(key: String): ImageVector = all.firstOrNull { it.first == key }?.second ?: Icons.Outlined.StarOutline
}

object BuiltIn {
    val courses = NavTab("builtin:courses", "courses", "Courses", Icons.Outlined.School)
    val network = NavTab("builtin:network", "network", "Network", Icons.Outlined.Lan)
    val playlists = NavTab("builtin:playlists", "playlists", "Playlists", Icons.AutoMirrored.Outlined.QueueMusic)
    val recent = NavTab("builtin:recent", "recent", "Recent", Icons.Outlined.History)
    val private = NavTab("builtin:private", "privatetab", "Private", Icons.Outlined.Lock)
    val all = listOf(courses, network, playlists, recent, private)
    val library = NavTab("library", "home", "Library", Icons.Outlined.VideoLibrary)
    val settings = NavTab("settings", "settings", "Settings", Icons.Outlined.Settings)
}

@UnstableApi
class MainVm(application: Application) : AndroidViewModel(application) {
    val app = application as VpApp
    private val dao = app.repo.dao
    val repo = app.repo
    val library = app.repo.library
    val scanning = app.repo.scanning
    val settings = app.prefs.settings
    val customTabs = dao.tabsFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val tabItems = dao.tabItemsFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val bookmarks = dao.bookmarksFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val playlists = dao.playlistsFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val playlistItems = dao.playlistItemsFlow().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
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

    val navTabs: StateFlow<List<NavTab>> = combine(settings, customTabs) { s, tabs ->
        val mid = s.tabSlots.mapNotNull { key ->
            if (key.startsWith("custom:")) {
                tabs.firstOrNull { it.id == key.removePrefix("custom:").toLongOrNull() }
                    ?.let { NavTab(key, "custom/${it.id}", it.name, TabIcons.of(it.icon), it.color) }
            } else {
                BuiltIn.all.firstOrNull { it.key == key }
            }
        }.take(3)
        listOf(BuiltIn.library) + mid + BuiltIn.settings
    }.stateIn(viewModelScope, SharingStarted.Eagerly, listOf(BuiltIn.library, BuiltIn.courses, BuiltIn.network, BuiltIn.playlists, BuiltIn.settings))

    /** The last video played (any source): the MX-style resume button plays it from where it stopped. */
    val lastPlayed: StateFlow<PlayItem?> = combine(states, library) { st, lib ->
        st.filter { it.lastPlayedAt > 0 }.maxByOrNull { it.lastPlayedAt }?.let { s ->
            lib.video(s.key)?.toItem() ?: PlayItem(s.key, s.uri, s.title, isStream = !s.key.startsWith("/"))
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun resumeLast(context: Context) {
        val item = lastPlayed.value ?: return
        val st = states.value.firstOrNull { it.key == item.key }
        app.engine.open(listOf(item), 0, st?.let { Fmt.resumeFrom(it.positionMs, it.durationMs) })
        context.startActivity(Intent(context, PlayerActivity::class.java))
    }

    fun finishSetup() = viewModelScope.launch { app.prefs.set { it.copy(setupDone = true) } }

    init { app.repo.rescan() }

    fun rescan() = app.repo.rescan()
    fun updateSettings(f: (Settings) -> Settings) = app.prefs.update(f)

    // ------------------------------------------------------------------ play
    fun play(context: Context, videos: List<Video>, start: Int) {
        if (videos.isEmpty()) return
        app.engine.open(videos.map { it.toItem() }, start)
        context.startActivity(Intent(context, PlayerActivity::class.java))
    }

    fun playItems(context: Context, items: List<PlayItem>, start: Int) {
        if (items.isEmpty()) return
        app.engine.open(items, start)
        context.startActivity(Intent(context, PlayerActivity::class.java))
    }

    fun playUrl(context: Context, url: String) {
        val u = url.trim()
        val title = runCatching { android.net.Uri.parse(u).lastPathSegment }.getOrNull()?.takeIf { it.isNotBlank() } ?: u
        playItems(context, listOf(PlayItem(u, u, Fmt.titleOf(title), isStream = true)), 0)
        viewModelScope.launch { dao.putUrl(UrlHistoryEntity(u, Fmt.titleOf(title), System.currentTimeMillis())) }
    }

    /** Folder order for playing: natural name order (Lecture 2 before Lecture 10). */
    fun folderQueue(folder: Folder): List<Video> = folder.videos.sortedWith(NaturalOrder.by { it.e.fileName })

    // ------------------------------------------------------------------ library actions
    fun setCourse(path: String, on: Boolean) = viewModelScope.launch { repo.setCourse(path, on); say(if (on) "Marked as a course" else "No longer a course") }
    fun hideFolder(path: String) = viewModelScope.launch {
        repo.setFolderHidden(path, true)
        say("Folder hidden from the library", "Undo") { viewModelScope.launch { repo.setFolderHidden(path, false) } }
    }
    fun unhideFolder(path: String) = viewModelScope.launch { repo.setFolderHidden(path, false) }
    fun setWatched(v: Video, w: Boolean) = viewModelScope.launch { repo.setWatched(v, w) }
    fun rename(v: Video, name: String) = viewModelScope.launch {
        repo.rename(v, name).onSuccess { say("Renamed") }.onFailure { say(it.message ?: "Couldn't rename") }
    }
    fun move(v: Video, folder: java.io.File) = viewModelScope.launch {
        repo.moveTo(v, folder).onSuccess { say("Moved to ${folder.name}") }.onFailure { say(it.message ?: "Couldn't move") }
    }
    fun delete(videos: List<Video>, after: () -> Unit = {}) = viewModelScope.launch {
        val n = repo.delete(videos)
        say(if (n == videos.size) (if (n == 1) "Deleted" else "Deleted $n videos") else "Deleted $n of ${videos.size}. Some files couldn't be deleted.")
        after()
    }
    fun hide(v: Video) = viewModelScope.launch {
        repo.hide(v).onSuccess { say("Moved to the Private folder") }.onFailure { say(it.message ?: "Couldn't hide this video") }
    }

    fun share(context: Context, videos: List<Video>) {
        val uris = ArrayList(videos.map { android.net.Uri.parse(it.e.uri) })
        val i = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).setType("video/*").putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).setType("video/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        context.startActivity(Intent.createChooser(i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
    }

    // ------------------------------------------------------------------ playlists
    fun newPlaylist(name: String, add: List<Video> = emptyList()) = viewModelScope.launch {
        val id = dao.addPlaylist(PlaylistEntity(name = name, createdAt = System.currentTimeMillis()))
        if (add.isNotEmpty()) {
            addToPlaylist(id, add)
        } else {
            say("Playlist created")
        }
    }
    fun addToPlaylist(id: Long, videos: List<Video>) = viewModelScope.launch {
        var pos = dao.maxPos(id)
        dao.putPlaylistItems(videos.map { PlaylistItemEntity(id, it.key, it.e.title, it.e.uri, ++pos) })
        say(if (videos.size == 1) "Added to playlist" else "Added ${videos.size} videos")
    }
    fun renamePlaylist(id: Long, name: String) = viewModelScope.launch { dao.renamePlaylist(id, name) }
    fun deletePlaylist(p: PlaylistEntity) = viewModelScope.launch {
        val items = dao.playlistItems(p.id)
        dao.clearPlaylist(p.id); dao.deletePlaylist(p.id)
        say("Playlist deleted", "Undo") { viewModelScope.launch { val id = dao.addPlaylist(p.copy(id = 0)); dao.putPlaylistItems(items.map { it.copy(playlistId = id) }) } }
    }
    fun removeFromPlaylist(id: Long, key: String) = viewModelScope.launch { dao.removeFromPlaylist(id, key) }
    fun movePlaylistItem(id: Long, from: Int, to: Int) = viewModelScope.launch {
        val list = dao.playlistItems(id).toMutableList()
        if (from !in list.indices || to !in list.indices) return@launch
        val it = list.removeAt(from); list.add(to, it)
        dao.putPlaylistItems(list.mapIndexed { i, x -> x.copy(position = i) })
    }
    fun playlistToItems(items: List<PlaylistItemEntity>): List<PlayItem> {
        val lib = library.value
        return items.map { pi ->
            val v = lib.video(pi.videoKey)
            v?.toItem() ?: PlayItem(pi.videoKey, pi.uri, pi.title)
        }
    }

    // ------------------------------------------------------------------ custom tabs
    fun addToTab(tabId: Long, kind: String, ref: String, title: String, on: Boolean) = viewModelScope.launch {
        if (on) dao.putTabItem(TabItemEntity(tabId, kind, ref, title, System.currentTimeMillis())) else dao.removeTabItem(tabId, kind, ref)
    }
    fun saveTab(t: CustomTabEntity, addToBar: Boolean, onSaved: (Long) -> Unit = {}) = viewModelScope.launch {
        val id = dao.putTab(t)
        val realId = if (t.id == 0L) id else t.id
        if (addToBar) {
            updateSettings { s ->
                val key = "custom:$realId"
                if (key in s.tabSlots || s.tabSlots.size >= 3) s else s.copy(tabSlots = s.tabSlots + key)
            }
        }
        onSaved(realId)
    }
    fun deleteTab(id: Long) = viewModelScope.launch {
        dao.clearTabItems(id); dao.deleteTab(id)
        updateSettings { s -> s.copy(tabSlots = s.tabSlots - "custom:$id") }
    }
    fun setSlots(slots: List<String>) = updateSettings { it.copy(tabSlots = slots.distinct().take(3)) }

    // ------------------------------------------------------------------ bookmarks
    fun deleteBookmark(b: BookmarkEntity) = viewModelScope.launch {
        dao.deleteBookmark(b); say("Bookmark deleted", "Undo") { viewModelScope.launch { dao.addBookmark(b.copy(id = 0)) } }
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
        app.repo.unhide(p).onSuccess { say("Moved back to ${java.io.File(it).parentFile?.name ?: "its folder"}") }.onFailure { say(it.message ?: "Couldn't move it back") }
    }
    fun deletePrivate(p: PrivateItemEntity) = viewModelScope.launch { app.repo.deletePrivate(p); say("Deleted") }
    fun hideUris(uris: List<android.net.Uri>) = viewModelScope.launch {
        var ok = 0
        for (u in uris) {
            val (name, path) = queryNamePath(u)
            if (app.repo.hideUri(u, name, path).isSuccess) ok++
        }
        say(if (ok == uris.size) "Added $ok to the Private folder" else "Added $ok of ${uris.size}")
        app.repo.rescan()
    }
    private fun queryNamePath(u: android.net.Uri): Pair<String, String?> = runCatching {
        @Suppress("DEPRECATION")
        app.contentResolver.query(u, arrayOf(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, android.provider.MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
            if (c.moveToFirst()) (c.getString(0) ?: "video") to c.getString(1) else null
        }
    }.getOrNull() ?: ("video.mp4" to null)

    fun clearHistory() = viewModelScope.launch { dao.clearHistory(); say("Watch history cleared") }
}

fun Video.toItem() = PlayItem(key, e.uri, e.title, e.folder, e.durationMs)
