@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang.ui

import android.app.Application
import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.sushant.tarang.TarangApp
import com.sushant.tarang.data.*
import com.sushant.tarang.playback.PlayerConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Something the screen must hand to Android (delete / write permission prompts). */
sealed class SystemAsk {
    data class Delete(val sender: IntentSender, val song: Song) : SystemAsk()
    data class Write(val sender: IntentSender, val song: Song, val edit: TagEdit) : SystemAsk()
    data class LegacyWrite(val song: Song, val edit: TagEdit?, val lyrics: String? = null, val many: List<Song> = emptyList()) : SystemAsk()
    data class DeleteMany(val sender: IntentSender, val songs: List<Song>) : SystemAsk()
    data class WriteLyrics(val sender: IntentSender, val song: Song, val text: String) : SystemAsk()
}


class MainVm(application: Application) : AndroidViewModel(application) {
    val app = application as TarangApp
    val repo = app.repo
    val prefs = app.prefs
    val hub = app.hub
    val player = PlayerConnection(application, viewModelScope)

    val settings = prefs.settings
    val library = repo.library
    val liked = repo.likedIds
    val playlists = repo.playlists
    val counts = repo.playCounts
    val scanning = repo.scanning

    val snack = MutableSharedFlow<String>(extraBufferCapacity = 4)
    /** A message with an Undo button. */
    class UndoAsk(val text: String, val undo: () -> Unit)
    val undos = MutableSharedFlow<UndoAsk>(extraBufferCapacity = 2)
    fun offerUndo(text: String, undo: () -> Unit) { undos.tryEmit(UndoAsk(text, undo)) }
    val systemAsk = MutableStateFlow<SystemAsk?>(null)

    val currentSong: StateFlow<Song?> = combine(player.ui.map { it.currentId }.distinctUntilChanged(), library) { id, lib ->
        id?.let { lib.byId[it] ?: runCatching { repo.dao.song(it)?.toSong() }.getOrNull() }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Safety net so the splash never hangs if the database is slow. */
    @Volatile var startupTimedOut = false
    val recentSearches = MutableStateFlow(prefs.recentSearches)

    init {
        viewModelScope.launch { kotlinx.coroutines.delay(1500); startupTimedOut = true }
        player.connect()
        viewModelScope.launch { hub.error.filterNotNull().collect { snack.tryEmit(it); hub.error.value = null } }
    }

    override fun onCleared() { player.release(); super.onCleared() }

    fun onPermissionGranted() {
        viewModelScope.launch { repo.scan(); repo.watchMediaStore() }
    }
    fun rescan() = viewModelScope.launch { repo.scan(); snack.tryEmit("Library updated · ${plural(library.value.songs.size, "song")}") }

    fun setSettings(f: (Settings) -> Settings) = prefs.update(f)

    // ---- likes / playlists
    fun toggleLike(id: Long) = viewModelScope.launch {
        val was = repo.isLiked(id); repo.toggleLike(id)
        snack.tryEmit(if (was) "Removed from Liked songs" else "Added to Liked songs")
    }
    fun createPlaylist(name: String, addIds: List<Long> = emptyList()) = viewModelScope.launch {
        val id = repo.createPlaylist(name); if (addIds.isNotEmpty()) repo.addToPlaylist(id, addIds)
        snack.tryEmit("Playlist “${name.trim()}” created")
    }
    fun setPlaylistMembership(songIds: List<Long>, wanted: Set<Long>) = viewModelScope.launch {
        val added = ArrayList<String>(); val removed = ArrayList<String>()
        playlists.value.forEach { p ->
            songIds.forEach { sid ->
                val inIt = sid in p.songIds
                if (p.id in wanted && !inIt) { repo.addToPlaylist(p.id, listOf(sid)); if (p.name !in added) added += p.name }
                if (p.id !in wanted && inIt && songIds.size == 1) { repo.removeFromPlaylist(p.id, sid); removed += p.name }
            }
        }
        fun names(l: List<String>) = if (l.size == 1) "“${l[0]}”" else "${l.size} playlists"
        when {
            added.isNotEmpty() && removed.isNotEmpty() -> snack.tryEmit("Playlists updated")
            added.isNotEmpty() -> snack.tryEmit("Added to ${names(added)}")
            removed.isNotEmpty() -> snack.tryEmit("Removed from ${names(removed)}")
        }
    }
    fun likeMany(ids: List<Long>, like: Boolean) = viewModelScope.launch {
        val change = ids.filter { repo.isLiked(it) != like }
        change.forEach { repo.toggleLike(it) }
        snack.tryEmit(if (change.isEmpty()) "Already in Liked songs" else if (like) "Added ${plural(change.size, "song")} to Liked songs" else "Removed ${plural(change.size, "song")} from Liked songs")
    }
    fun renamePlaylist(id: Long, name: String) = viewModelScope.launch { repo.renamePlaylist(id, name) }
    fun deletePlaylist(p: Playlist) = viewModelScope.launch {
        repo.deletePlaylist(p.id)
        offerUndo("“${p.name}” deleted") { viewModelScope.launch { repo.restorePlaylist(p) } }
    }
    fun removeFromPlaylist(pid: Long, sid: Long) = viewModelScope.launch {
        val name = playlists.value.firstOrNull { it.id == pid }?.name
        repo.removeFromPlaylist(pid, sid); snack.tryEmit(if (name != null) "Removed from “$name”" else "Removed from the playlist")
    }
    fun reorderPlaylist(pid: Long, ids: List<Long>) = viewModelScope.launch { repo.reorderPlaylist(pid, ids) }

    // ---- delete the real file (Android shows its own "Allow" box first on Android 11+)
    fun requestDelete(song: Song) = viewModelScope.launch {
        val cr = app.contentResolver
        when {
            Build.VERSION.SDK_INT >= 30 -> systemAsk.value = SystemAsk.Delete(MediaStore.createDeleteRequest(cr, listOf(song.uri)).intentSender, song)
            Build.VERSION.SDK_INT == 29 -> try {
                withContext(Dispatchers.IO) { cr.delete(song.uri, null, null) }; afterDelete(song)
            } catch (e: RecoverableSecurityException) {
                systemAsk.value = SystemAsk.Delete(e.userAction.actionIntent.intentSender, song)
            }
            else -> systemAsk.value = SystemAsk.LegacyWrite(song, null)
        }
    }
    /** Android 8–9: after the storage permission was granted. */
    fun deleteLegacy(song: Song) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) { runCatching { app.contentResolver.delete(song.uri, null, null) > 0 || File(song.path).delete() }.getOrDefault(false) }
        if (ok) afterDelete(song) else snack.tryEmit("Couldn't delete “${song.title}”")
    }
    fun afterDelete(song: Song) = viewModelScope.launch {
        // check the file is really gone before saying so
        val gone = withContext(Dispatchers.IO) {
            app.contentResolver.query(song.uri, arrayOf(MediaStore.Audio.Media._ID), null, null, null)?.use { it.count == 0 } ?: true
        }
        if (gone) {
            player.dropSong(song.id); repo.forgetSong(song.id)
            snack.tryEmit("Deleted “${song.title}”")
        } else snack.tryEmit("“${song.title}” was not deleted")
    }

    /** Deletes several song files with one Android "Allow" prompt (Android 11+). */
    fun requestDeleteMany(songs: List<Song>) = viewModelScope.launch {
        if (songs.isEmpty()) return@launch
        if (songs.size == 1) { requestDelete(songs[0]); return@launch }
        val cr = app.contentResolver
        when {
            Build.VERSION.SDK_INT >= 30 -> systemAsk.value = SystemAsk.DeleteMany(MediaStore.createDeleteRequest(cr, songs.map { it.uri }).intentSender, songs)
            Build.VERSION.SDK_INT == 29 -> songs.forEach { requestDelete(it).join() }
            else -> systemAsk.value = SystemAsk.LegacyWrite(songs[0], null, null, songs)
        }
    }
    fun deleteLegacyMany(songs: List<Song>) = viewModelScope.launch {
        var n = 0
        songs.forEach { song ->
            val ok = withContext(Dispatchers.IO) { runCatching { app.contentResolver.delete(song.uri, null, null) > 0 || File(song.path).delete() }.getOrDefault(false) }
            if (ok) { player.dropSong(song.id); repo.forgetSong(song.id); n++ }
        }
        snack.tryEmit(if (n == songs.size) "Deleted ${plural(n, "song")}" else "Deleted $n of ${songs.size} songs")
    }
    fun afterDeleteMany(songs: List<Song>) = viewModelScope.launch {
        var n = 0
        songs.forEach { song ->
            val gone = withContext(Dispatchers.IO) {
                app.contentResolver.query(song.uri, arrayOf(MediaStore.Audio.Media._ID), null, null, null)?.use { it.count == 0 } ?: true
            }
            if (gone) { player.dropSong(song.id); repo.forgetSong(song.id); n++ }
        }
        snack.tryEmit(if (n == songs.size) "Deleted ${plural(n, "song")}" else "Deleted $n of ${songs.size} songs")
    }

    /** Lyrics written into the song file itself (Android asks to Allow the change first on Android 11+). */
    fun requestSaveLyricsToFile(song: Song, text: String) = viewModelScope.launch {
        val cr = app.contentResolver
        when {
            Build.VERSION.SDK_INT >= 30 -> systemAsk.value = SystemAsk.WriteLyrics(MediaStore.createWriteRequest(cr, listOf(song.uri)).intentSender, song, text)
            Build.VERSION.SDK_INT == 29 -> runCatching { cr.openFileDescriptor(song.uri, "rw")?.close() }.fold(
                onSuccess = { writeLyricsToFile(song, text) },
                onFailure = { e -> if (e is RecoverableSecurityException) systemAsk.value = SystemAsk.WriteLyrics(e.userAction.actionIntent.intentSender, song, text) else snack.tryEmit("Can't change this file") })
            else -> systemAsk.value = SystemAsk.LegacyWrite(song, null, text)
        }
    }
    fun writeLyricsToFile(song: Song, text: String) = viewModelScope.launch {
        val res = guarded(song.id) { withContext(Dispatchers.IO) { TagWriter.writeLyrics(app, song, text) } to null }
        if (res.error == null) { repo.edits.resized(song.id, res.size); repo.lyrics.save(song.id, text, "Lyrics saved inside the song"); snack.tryEmit("Lyrics saved into the song file") }
        else snack.tryEmit(res.error)
    }

    /** Current queue → a new playlist. */
    fun saveQueueAsPlaylist(name: String) = viewModelScope.launch {
        val ids = player.ui.value.queueIds.distinct()
        if (ids.isEmpty()) { snack.tryEmit("The queue is empty"); return@launch }
        val id = repo.createPlaylist(name); repo.addToPlaylist(id, ids)
        snack.tryEmit("Saved the queue as “${name.trim()}”")
    }

    // ---- edit details written into the file
    fun requestEdit(song: Song, edit: TagEdit) = viewModelScope.launch {
        val cr = app.contentResolver
        when {
            Build.VERSION.SDK_INT >= 30 -> systemAsk.value = SystemAsk.Write(MediaStore.createWriteRequest(cr, listOf(song.uri)).intentSender, song, edit)
            Build.VERSION.SDK_INT == 29 -> runCatching { cr.openFileDescriptor(song.uri, "rw")?.close() }.fold(
                onSuccess = { writeTags(song, edit) },
                onFailure = { e -> if (e is RecoverableSecurityException) systemAsk.value = SystemAsk.Write(e.userAction.actionIntent.intentSender, song, edit) else snack.tryEmit("Can't change this file") })
            else -> systemAsk.value = SystemAsk.LegacyWrite(song, edit)
        }
    }

    /** Runs [change] while the player keeps its hands off the file, then hands it the changed song (new names, new cover). */
    private suspend fun <T> guarded(id: Long, change: suspend () -> Pair<T, Song?>): T {
        val files = hub.files
        files?.before(id)
        var now: Song? = null
        try { val (r, s) = change(); now = s; return r } finally { files?.after(id, now) }
    }

    fun writeTags(song: Song, edit: TagEdit) = viewModelScope.launch {
        var now: SongEntity = repo.dao.song(song.id) ?: return@launch
        // The new name comes first, then the details. The other way round Android can still be reading the file under its old
        // name while it is renamed, and then it drops the song (and with it likes and playlists).
        if (edit.fileName != null) {
            repo.lyrics.keepSidecar(song)
            val r = withContext(Dispatchers.IO) { TagWriter.rename(app, song, edit.fileName) }
            if (r.fileName.isNotEmpty()) { now = now.copy(fileName = r.fileName, path = r.path); repo.dao.upsertSongs(listOf(now)) }
            if (r.error != null) { snack.tryEmit(r.error); return@launch }
        }
        if (edit.details) {
            val file = song.copy(fileName = now.fileName, path = now.path)
            val error = guarded(song.id) {
                val res = withContext(Dispatchers.IO) { TagWriter.write(app, file, edit) }
                if (res.error != null) return@guarded res.error to null
                val artist = edit.artist.trim().ifBlank { UNKNOWN_ARTIST }; val album = edit.album.trim().ifBlank { UNKNOWN_ALBUM }
                val albumArtist = edit.albumArtist.trim().ifBlank { artist }
                repo.edits.rememberTyped(edit.title, edit.artist, edit.album, edit.albumArtist)
                // our own copy changes at once; Android's index catches up after its scan
                now = now.copy(title = edit.title.trim(), artist = artist, album = album, albumArtist = albumArtist, year = edit.year.toIntOrNull() ?: 0,
                    genre = edit.genre.trim(), sizeBytes = res.size, albumId = if (album.equals(song.album, true)) now.albumId else
                        library.value.albums.firstOrNull { it.name.equals(album, true) }?.id ?: (-1L - (album.lowercase().hashCode() and 0x7fffffff)))
                repo.edits.remember(now)
                if (edit.cover != null) repo.covers.changed(song.id)
                repo.dao.upsertSongs(listOf(now))
                null to now.toSong()
            }
            if (error != null) { snack.tryEmit(error); return@launch }
        }
        snack.tryEmit(if (edit.details) "Saved into the song file" else "File renamed")
    }

    // ---- lyrics
    fun saveLyrics(songId: Long, text: String, source: String) = viewModelScope.launch {
        repo.lyrics.save(songId, text, source); snack.tryEmit(if (text.isBlank()) "Lyrics removed" else "Lyrics saved")
        if (text.isNotBlank() && prefs.now.alwaysSaveLyrics) library.value.byId[songId]?.let { requestSaveLyricsToFile(it, text) }
    }
    fun importLrc(songId: Long, uri: Uri) = viewModelScope.launch {
        val text = withContext(Dispatchers.IO) { runCatching { app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull() }
        if (text.isNullOrBlank() || LrcParser.parse(text, "") == null) snack.tryEmit("That file has no lyrics in it")
        else {
            repo.lyrics.save(songId, text, "Imported .lrc file"); snack.tryEmit("Lyrics added")
            if (prefs.now.alwaysSaveLyrics) library.value.byId[songId]?.let { requestSaveLyricsToFile(it, text) }
        }
    }

    fun resetStats() = viewModelScope.launch { repo.resetStats(); snack.tryEmit("Stats cleared") }

    fun rememberSearch(q: String) { val t = q.trim(); if (t.length >= 2) { prefs.recentSearches = (listOf(t) + prefs.recentSearches.filter { !it.equals(t, true) }).take(8); recentSearches.value = prefs.recentSearches } }
    fun forgetSearch(q: String) { prefs.recentSearches = prefs.recentSearches.filter { it != q }; recentSearches.value = prefs.recentSearches }

    @Suppress("unused") private fun values() = ContentValues()
}
