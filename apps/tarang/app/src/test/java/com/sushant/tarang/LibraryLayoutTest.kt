package com.sushant.tarang

import com.sushant.tarang.data.LibraryLayout
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryLayoutTest {
    @Test fun defaultsStay() {
        assertEquals(LibraryLayout.DEFAULT_TABS, LibraryLayout.tabs(LibraryLayout.DEFAULT_TABS))
        assertEquals(LibraryLayout.DEFAULT_CARDS, LibraryLayout.cards(LibraryLayout.DEFAULT_CARDS, LibraryLayout.DEFAULT_TABS))
    }
    @Test fun badPillsFallBack() {
        assertEquals(LibraryLayout.DEFAULT_TABS, LibraryLayout.tabs(listOf("songs")))
        assertEquals(LibraryLayout.DEFAULT_TABS, LibraryLayout.tabs(listOf("nope", "songs", "songs")))
        assertEquals(listOf("genres", "songs"), LibraryLayout.tabs(listOf("genres", "songs", "genres", "x")))
        assertEquals(4, LibraryLayout.tabs(LibraryLayout.TABS.keys.toList()).size)
    }
    @Test fun genresNeverTwice() = assertEquals(listOf("liked"), LibraryLayout.cards(listOf("genres", "liked"), listOf("songs", "genres")))
    @Test fun cardsAreLimited() {
        assertEquals(listOf("liked", "played", "never"), LibraryLayout.cards(listOf("liked", "played", "never", "recent"), LibraryLayout.DEFAULT_TABS))
        assertEquals(emptyList<String>(), LibraryLayout.cards(emptyList(), LibraryLayout.DEFAULT_TABS))
        assertEquals(listOf("playlist:4", "liked"), LibraryLayout.cards(listOf("playlist:4", "playlist:5", "liked"), LibraryLayout.DEFAULT_TABS))
        assertEquals(12L, LibraryLayout.playlistId("playlist:12"))
    }
}
