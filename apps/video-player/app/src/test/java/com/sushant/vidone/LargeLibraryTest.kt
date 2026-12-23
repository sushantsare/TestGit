package com.sushant.vidone

import com.sushant.vidone.data.Folder
import com.sushant.vidone.data.Library
import com.sushant.vidone.data.NaturalOrder
import com.sushant.vidone.data.PlayStateEntity
import com.sushant.vidone.data.Settings
import com.sushant.vidone.data.SortBy
import com.sushant.vidone.data.Video
import com.sushant.vidone.data.VideoEntity
import com.sushant.vidone.ui.screens.sortFolders
import com.sushant.vidone.ui.screens.sortVideos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Audit item 21: a 10,000-video library (300 folders) stays fast in the work the screens do on every change. */
class LargeLibraryTest {
    private fun library(n: Int = 10_000, folders: Int = 300): Library {
        val vids = (0 until n).map { i ->
            val f = "/storage/emulated/0/Folder ${i % folders}"
            Video(VideoEntity("$f/Lecture ${i / folders + 1}.mp4", "file://$f/$i", f, "Lecture ${i / folders + 1}", "Lecture ${i / folders + 1}.mp4", 60_000L * (i % 90 + 1), 1_000_000L * (i % 700), 1920, 1080, 1_700_000_000_000L + i, i.toLong()), null)
        }
        val groups = vids.groupBy { it.e.folder }.map { (p, v) -> Folder(p, p.substringAfterLast('/'), v, isCourse = p.endsWith("7"), speed = 0f) }
        return Library(true, vids, groups)
    }

    private inline fun ms(block: () -> Unit): Long { val t = System.nanoTime(); block(); return (System.nanoTime() - t) / 1_000_000 }

    @Test fun tenThousandVideosStayFast() {
        val lib = library()
        val s = Settings()
        // warm-up (JIT), then measure
        sortVideos(lib.videos, s.copy(sortBy = SortBy.NAME)); sortFolders(lib.folders, s)
        val nameSort = ms { sortVideos(lib.videos, s.copy(sortBy = SortBy.NAME)) }
        val dateSort = ms { sortVideos(lib.videos, s.copy(sortBy = SortBy.DATE)) }
        val folderSort = ms { sortFolders(lib.folders, s) }
        val lookups = ms { repeat(10_000) { i -> lib.video(lib.videos[i].key); lib.folder(lib.videos[i].e.folder) } }
        val courses = ms { lib.folders.forEach { it.next; it.next } }
        println("10k library: name sort ${nameSort}ms, date sort ${dateSort}ms, folder sort ${folderSort}ms, 20k lookups ${lookups}ms, course next ${courses}ms")
        assertTrue("name sort $nameSort ms", nameSort < 1_500)
        assertTrue("date sort $dateSort ms", dateSort < 500)
        assertTrue("folder sort $folderSort ms", folderSort < 500)
        assertTrue("lookups $lookups ms", lookups < 200)
        assertTrue("course next $courses ms", courses < 500)
    }

    @Test fun naturalOrderStillCorrect() {
        val names = listOf("Lecture 10", "Lecture 2", "lecture 1", "Lecture 2b", "Intro")
        assertEquals(listOf("Intro", "lecture 1", "Lecture 2", "Lecture 2b", "Lecture 10"), names.sortedWith(NaturalOrder.by { it }))
    }

    @Test fun stateKeepsWatchedFlag() {
        val v = Video(VideoEntity("/a/b.mp4", "u", "/a", "b", "b.mp4", 1000, 1, 1, 1, 1, 1), PlayStateEntity("/a/b.mp4", "b", "u", 0, 1000, 0, watched = true))
        assertTrue(v.watched)
    }
}
