package com.sushant.tarang.data

/**
 * What Library shows, chosen in Settings → Customise Library: 2–4 pills at the top and up to 3 shortcut cards.
 * Kept as plain ids so the choice survives updates; anything unknown, repeated or over the limit is dropped here.
 */
object LibraryLayout {
    val TABS = linkedMapOf("songs" to "Songs", "albums" to "Albums", "artists" to "Artists", "playlists" to "Playlists", "genres" to "Genres")
    val CARDS = linkedMapOf("liked" to "Liked", "genres" to "Genres", "shuffle" to "Shuffle all", "recent" to "Recently added", "played" to "Recently played",
        "repeat" to "On repeat", "forgotten" to "Forgotten favourites", "never" to "Never played")
    const val PLAYLIST = "playlist:"          // "playlist:12" = the card of one playlist
    const val MIN_TABS = 2; const val MAX_TABS = 4; const val MAX_CARDS = 3
    val DEFAULT_TABS = listOf("songs", "albums", "artists", "playlists")
    val DEFAULT_CARDS = listOf("liked", "genres", "shuffle")

    fun playlistId(card: String): Long? = if (card.startsWith(PLAYLIST)) card.removePrefix(PLAYLIST).toLongOrNull() else null

    fun tabs(ids: List<String>): List<String> = ids.filter { it in TABS }.distinct().take(MAX_TABS).takeIf { it.size >= MIN_TABS } ?: DEFAULT_TABS

    /** Genres is never both a pill and a card. At most one playlist card. */
    fun cards(ids: List<String>, tabs: List<String>): List<String> {
        var playlist = false
        return ids.distinct().filter { id ->
            when {
                id == "genres" -> "genres" !in tabs
                playlistId(id) != null -> !playlist.also { playlist = true }
                else -> id in CARDS
            }
        }.take(MAX_CARDS)
    }
}
