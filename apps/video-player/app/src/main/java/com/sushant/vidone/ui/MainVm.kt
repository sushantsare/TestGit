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

/** A bottom-bar tab: Library and Settings are fixed; the 3 middle slots are built-in or the user's own tabs. */
data class NavTab(val key: String, val route: String, val label: String, val icon: ImageVector, val color: Int = -1, val selectedIcon: ImageVector = icon)

object TabIcons {
    /** key → outlined icon, filled icon (the filled one marks the selected tab). */
    val all: List<Triple<String, ImageVector, ImageVector>> = listOf(
        Triple("star", Sym.StarOutline, Sym.StarFilled), Triple("school", Sym.School, Sym.SchoolFilled),
        Triple("movie", Sym.Movie, Sym.MovieFilled), Triple("music", Sym.MusicNote, Sym.MusicNoteFilled),
        Triple("cricket", Sym.SportsCricket, Sym.SportsCricketFilled), Triple("book", Sym.MenuBook, Sym.MenuBookFilled),
        Triple("heart", Sym.FavoriteBorder, Sym.FavoriteFilled), Triple("family", Sym.FamilyRestroom, Sym.FamilyRestroomFilled),
        Triple("work", Sym.WorkOutline, Sym.WorkFilled), Triple("language", Sym.Translate, Sym.TranslateFilled),
        Triple("science", Sym.Science, Sym.ScienceFilled), Triple("history", Sym.HistoryEdu, Sym.HistoryEduFilled),
        Triple("theaters", Sym.Theaters, Sym.TheatersFilled), Triple("tv", Sym.LiveTv, Sym.LiveTvFilled),
        Triple("kids", Sym.ChildCare, Sym.ChildCareFilled), Triple("yoga", Sym.SelfImprovement, Sym.SelfImprovementFilled),
        Triple("travel", Sym.TravelExplore, Sym.TravelExploreFilled), Triple("party", Sym.Celebration, Sym.CelebrationFilled),
        Triple("fitness", Sym.FitnessCenter, Sym.FitnessCenterFilled), Triple("pets", Sym.Pets, Sym.PetsFilled),
    )
    fun of(key: String): ImageVector = all.firstOrNull { it.first == key }?.second ?: Sym.StarOutline
    fun filled(key: String): ImageVector = all.firstOrNull { it.first == key }?.third ?: Sym.StarFilled
}

object BuiltIn {
    val courses = NavTab("builtin:courses", "courses", "Courses", Sym.School, selectedIcon = Sym.SchoolFilled)
    val network = NavTab("builtin:network", "network", "Network", Sym.Lan, selectedIcon = Sym.LanFilled)
    val playlists = NavTab("builtin:playlists", "playlists", "Playlists", Sym.QueueMusic, selectedIcon = Sym.QueueMusicFilled)
    val recent = NavTab("builtin:recent", "recent", "Recent", Sym.History, selectedIcon = Sym.HistoryFilled)

    // the Private folder opens from Settings only (not a tab, not a shortcut)
    val all = listOf(courses, network, playlists, recent)
    val library = NavTab("library", "home", "Library", Sym.VideoLibrary, selectedIcon = Sym.VideoLibraryFilled)
    val settings = NavTab("settings", "settings", "Settings", Sym.Settings, selectedIcon = Sym.SettingsFilled)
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
                    ?.let { NavTab(key, "custom/${it.id}", it.name, TabIcons.of(it.icon), it.color, TabIcons.filled(it.icon)) }
            } else {
                BuiltIn.all.firstOrNull { it.key == key }
            }
        }.take(3)
        // Settings is not a tab: a gear at the top right on phones, the last rail item (pinned at the bottom) on tablets
        listOf(BuiltIn.library) + mid
    }.stateIn(viewModelScope, SharingStarted.Eagerly, listOf(BuiltIn.library, BuiltIn.courses, BuiltIn.network, BuiltIn.playlists))

    /** The last video played (any source): the MX-style resume button plays it from where it stopped. */
    val lastPlayed: StateFlow<PlayItem?> = combine(states, library) { st, lib ->
        st.filter { it.lastPlayedAt > 0 }.maxByOrNull { it.lastPlayedAt }?.let { s ->
            lib.video(s.key)?.toItem() ?: PlayItem(s.key, s.uri, s.title, isStream = !s.key.startsWith("/"))
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun resumeLast(context: Context) {
        val item = lastPlayed.value ?: return
        val st = states.value.firstOrNull { it.key == item.key }
        val lib = library.value
        val folder = lib.video(item.key)?.let { lib.folder(it.e.folder) }
        val queue = folder?.let { f -> folderQueue(f).map { it.toItem() } }?.takeIf { q -> q.any { it.key == item.key } } ?: listOf(item)
        app.engine.open(queue, queue.indexOfFirst { it.key == item.key }.coerceAtLeast(0), st?.let { Fmt.resumeFrom(it.positionMs, it.durationMs) })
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
        val title = runCatching { u.toUri().lastPathSegment }.getOrNull()?.takeIf { it.isNotBlank() } ?: u
        playItems(context, listOf(PlayItem(u, u, Fmt.titleOf(title), isStream = true)), 0)
        viewModelScope.launch { dao.putUrl(UrlHistoryEntity(u, Fmt.titleOf(title), System.currentTimeMillis())) }
    }

    /**
     * The queue is the list on screen: a folder plays in the order it is shown (the user's sort), so Next is the
     * video below and Previous the one above. Course folders are always shown and played in lecture order.
     */
    fun folderQueue(folder: Folder, s: Settings = settings.value): List<Video> =
        if (folder.isCourse) folder.videos.sortedWith(NaturalOrder.by { it.e.fileName }) else com.sushant.vidone.ui.screens.sortVideos(folder.videos, s)

    // ------------------------------------------------------------------ library actions
    fun setCourse(path: String, on: Boolean) = viewModelScope.launch { repo.setCourse(path, on); say(if (on) app.getString(R.string.msg_course_on) else app.getString(R.string.msg_course_off)) }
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
        val i = ShareIntents.send("video/*", videos.map { it.e.uri.toUri() }, context.contentResolver)
        context.startActivity(Intent.createChooser(i, null))
    }

    // ------------------------------------------------------------------ playlists
    fun newPlaylist(name: String, add: List<Video> = emptyList()) = viewModelScope.launch {
        val id = dao.addPlaylist(PlaylistEntity(name = name, createdAt = System.currentTimeMillis()))
        if (add.isNotEmpty()) {
            addToPlaylist(id, add)
        } else {
            say(app.getString(R.string.msg_playlist_created))
        }
    }
    fun addToPlaylist(id: Long, videos: List<Video>) = viewModelScope.launch {
        var pos = dao.maxPos(id)
        dao.putPlaylistItems(videos.map { PlaylistItemEntity(id, it.key, it.e.title, it.e.uri, ++pos) })
        say(app.resources.getQuantityString(R.plurals.msg_added_to_playlist, videos.size, videos.size))
    }
    fun renamePlaylist(id: Long, name: String) = viewModelScope.launch { dao.renamePlaylist(id, name) }
    fun deletePlaylist(p: PlaylistEntity) = viewModelScope.launch {
        val items = dao.playlistItems(p.id)
        dao.clearPlaylist(p.id); dao.deletePlaylist(p.id)
        say(app.getString(R.string.msg_playlist_deleted), app.getString(R.string.undo)) { viewModelScope.launch { val id = dao.addPlaylist(p.copy(id = 0)); dao.putPlaylistItems(items.map { it.copy(playlistId = id) }) } }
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

fun Video.toItem() = PlayItem(key, e.uri, e.title, e.folder, e.durationMs)
