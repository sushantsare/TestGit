package com.sushant.tarang.data

import android.content.Context
import org.json.JSONArray

/**
 * Remembers what was saved into each song file. Android's own music index can be late after an edit, and for some file types it
 * never picks up a field (the year of an .opus file), so a rescan would bring old values back. The saved values are used for as
 * long as the file is the one Tarang wrote (same size); once another app changes it, Android's values count again.
 */
class Edits(ctx: Context) {
    private val p = ctx.getSharedPreferences("song_edits", Context.MODE_PRIVATE)

    init { Names.use(p.getStringSet("typed", emptySet())!!.toSet()) }

    fun remember(e: SongEntity) {
        p.edit().putString("e${e.id}", JSONArray(listOf(System.currentTimeMillis(), e.sizeBytes, e.title, e.artist, e.album, e.albumArtist, e.year, e.genre)).toString()).apply()
    }

    /** The file changed size without its details changing (lyrics were saved into it). */
    fun resized(id: Long, size: Long) {
        val a = p.getString("e$id", null)?.let { runCatching { JSONArray(it) }.getOrNull() } ?: return
        p.edit().putString("e$id", a.put(0, System.currentTimeMillis()).put(1, size).toString()).apply()
    }

    /** Keeps names the user typed that the tidy-up would change ("kk" typed as "kk" stays "kk"). */
    fun rememberTyped(title: String, artist: String, album: String, albumArtist: String) {
        val keep = listOf(title, album).map { it.trim() }.filter { it.isNotEmpty() && Names.show(it) != it } +
            listOf(artist, albumArtist).map { it.trim() }.filter { it.isNotEmpty() && Names.showArtist(it) != it }
        if (keep.isEmpty()) return
        val all = Names.typed + keep
        p.edit().putStringSet("typed", all).apply()
        Names.use(all)
    }

    fun forget(id: Long) = p.edit().remove("e$id").apply()

    fun apply(found: List<SongEntity>): List<SongEntity> {
        if (p.all.keys.none { it.startsWith("e") }) return found
        val now = System.currentTimeMillis()
        return found.map { s ->
            val a = p.getString("e${s.id}", null)?.let { runCatching { JSONArray(it) }.getOrNull() } ?: return@map s
            if (a.getLong(1) != s.sizeBytes && now - a.getLong(0) > LATE_MS) { forget(s.id); return@map s }
            s.copy(title = a.getString(2), artist = a.getString(3), album = a.getString(4), albumArtist = a.getString(5), year = a.getInt(6), genre = a.getString(7), sizeBytes = a.getLong(1))
        }
    }

    private companion object { const val LATE_MS = 120_000L }
}
