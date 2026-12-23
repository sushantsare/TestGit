package com.sushant.saveone

import android.net.Uri
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.saveone.data.Formats
import com.sushant.saveone.data.MediaKind
import com.sushant.saveone.data.SaveResult
import com.sushant.saveone.data.DeleteResult
import com.sushant.saveone.data.Source
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val app get() = ctx.applicationContext as SaveOneApp
    private val repo get() = app.repository
    private lateinit var root: File

    @Before fun setUp(): Unit = runBlocking {
        app.prefs.awaitReady()
        app.prefs.resetAll()
        app.database.clearAllTables()
        File(ctx.filesDir, "kept").deleteRecursively()
        root = Seed.statuses(ctx)
        app.prefs.testDir = root.absolutePath
        app.prefs.update { it.copy(keepDays = 0) }
    }

    @Test fun halfWrittenFileIsPendingThenReady(): Unit = runBlocking {
        val f = File(File(root, Source.WHATSAPP.name), "VID-WRITING.mp4")
        f.writeBytes(ByteArray(0))
        val r1 = repo.refresh().items.first { it.name == f.name }
        assertTrue("an empty, just-written file is still being saved", r1.pending)
        f.writeBytes(ByteArray(64 * 1024) { 1 })
        val r2 = repo.refresh().items.first { it.name == f.name }
        assertTrue("a file that grew since the last scan is still being saved", r2.pending)
        val r3 = repo.refresh().items.first { it.name == f.name }
        assertFalse("same size twice in a row: ready", r3.pending)
    }

    @Test fun keptCopyOutlivesTheStatus(): Unit = runBlocking {
        app.prefs.update { it.copy(keepDays = 7) }
        val live = repo.refresh().items
        repo.keepNew(live)
        val gone = live.first { it.kind == MediaKind.IMAGE }
        File(File(root, gone.source.name), gone.name).delete()
        val after = repo.refresh().items
        val kept = after.first { it.matchKey == gone.matchKey }
        assertTrue("WhatsApp deleted it, SaveOne still shows its kept copy", kept.kept)
        assertEquals(live.size, after.size)
        // turning Keep statuses off removes every kept copy
        app.prefs.update { it.copy(keepDays = 0) }
        repo.purgeKept(0)
        assertTrue(repo.refresh().items.none { it.matchKey == gone.matchKey })
        assertEquals(0, repo.keptUsage().first)
    }

    @Test fun importItemsCopiesOnceAsHiddenSaves(): Unit = runBlocking {
        val files = repo.refresh().items.take(3)
        val src = files.map { com.sushant.saveone.data.Repository.ImportSource(it.uri, it.name, null, savedAt = 1_700_000_000_000L) }
        assertEquals(3, repo.importItems(src))
        assertEquals("same files again: nothing new", 0, repo.importItems(src))
        val saved = app.database.dao().allSaved()
        assertEquals(3, saved.size)
        assertTrue(saved.all { !it.visible && it.savedAt == 1_700_000_000_000L })
    }

    @Test fun folderCheckExplainsEveryFile(): Unit = runBlocking {
        File(File(root, Source.WHATSAPP.name), "notes.txt").writeText("x")
        val reports = repo.inspectFolders()
        val wa = reports.first { it.source == Source.WHATSAPP }
        assertTrue(wa.entries.any { it.name == ".nomedia" && it.verdict == com.sushant.saveone.data.Verdict.HELPER })
        assertTrue(wa.entries.any { it.name == "notes.txt" && it.verdict == com.sushant.saveone.data.Verdict.NOT_MEDIA })
        assertEquals(repo.refresh().items.count { it.source == Source.WHATSAPP }, wa.shown)
    }

    @Test fun scanFindsPhotosAndVideosAndSkipsHelpers(): Unit = runBlocking {
        val r = repo.refresh()
        assertEquals(9, r.items.size)
        assertEquals(setOf(Source.WHATSAPP, Source.BUSINESS), r.connected)
        assertTrue(r.items.none { it.name.startsWith(".") })
        // photo + music status is an MP4 → video
        assertEquals(MediaKind.VIDEO, r.items.first { it.name == "VID-MUSIC-001.mp4" }.kind)
        assertEquals(2, r.items.count { it.source == Source.BUSINESS })
        // newest first
        assertTrue(r.items.zipWithNext().all { (a, b) -> a.modified >= b.modified })
    }

    @Test fun saveIsPermanentAndNeverDuplicated(): Unit = runBlocking {
        val items = repo.refresh().items
        val video = items.first { it.kind == MediaKind.VIDEO }
        val r = repo.save(video)
        assertTrue("saved: $r", r is SaveResult.Saved)
        val saved = (r as SaveResult.Saved).item
        assertTrue(repo.saver.exists(Uri.parse(saved.mediaUri)))
        assertTrue("duration read", saved.durationMs > 1000)
        assertTrue(repo.save(video) is SaveResult.AlreadySaved)
        // same content under another name (e.g. re-posted status) → still a duplicate
        val copy = File(File(root, Source.WHATSAPP.name), "COPY.mp4")
        File(video.uri.path!!).copyTo(copy)
        copy.setLastModified(System.currentTimeMillis() - 60_000) // finished copy, not one WhatsApp is still writing
        val again = repo.refresh().items.first { it.name == "COPY.mp4" }
        assertTrue(repo.save(again) is SaveResult.AlreadySaved)
        // the original status file is untouched
        assertTrue(File(video.uri.path!!).exists())
        assertEquals(1, repo.saved.first().size)
        assertTrue(video.matchKey in repo.savedKeys.first())
    }

    @Test fun binMoveRestoreAndPurge(): Unit = runBlocking {
        val photo = repo.refresh().items.first { it.kind == MediaKind.IMAGE }
        val saved = (repo.save(photo) as SaveResult.Saved).item
        val del = repo.moveToBin(listOf(saved.id))
        assertTrue(del is DeleteResult.Done)
        val inBin = repo.bin.first().single()
        assertNotNull(inBin.binPath)
        assertTrue(File(inBin.binPath!!).exists())
        assertFalse(repo.saver.exists(Uri.parse(saved.mediaUri)))
        assertTrue(repo.saved.first().isEmpty())

        repo.restore(listOf(saved.id))
        val back = repo.saved.first().single()
        assertTrue(repo.saver.exists(Uri.parse(back.mediaUri)))
        assertTrue(repo.bin.first().isEmpty())

        // purge: only items older than 30 days go
        repo.moveToBin(listOf(back.id))
        repo.purgeBin(now = System.currentTimeMillis() + 29 * Formats.DAY)
        assertEquals(1, repo.bin.first().size)
        repo.purgeBin(now = System.currentTimeMillis() + 31 * Formats.DAY)
        assertTrue(repo.bin.first().isEmpty())
    }

    @Test fun savingAgainFromBinRestoresInsteadOfDuplicating(): Unit = runBlocking {
        val photo = repo.refresh().items.first { it.kind == MediaKind.IMAGE }
        val saved = (repo.save(photo) as SaveResult.Saved).item
        repo.moveToBin(listOf(saved.id))
        val r = repo.save(photo)
        assertTrue(r is SaveResult.Saved)
        assertEquals(saved.id, (r as SaveResult.Saved).item.id)
        assertTrue(repo.bin.first().isEmpty())
    }

    @Test fun newStatusDetection(): Unit = runBlocking {
        val first = repo.refresh().items
        assertTrue("first run never notifies", repo.markSeenAndGetNew(first).isEmpty())
        val f = File(File(root, Source.WHATSAPP.name), "NEW-1.jpg"); Seed.photo(f, 3)
        val fresh = repo.markSeenAndGetNew(repo.refresh().items)
        assertEquals(listOf("NEW-1.jpg"), fresh.map { it.name })
        assertTrue(repo.markSeenAndGetNew(repo.refresh().items).isEmpty())
    }

    @Test fun lostAccessIsReported(): Unit = runBlocking {
        File(root, "LOST_BUSINESS").writeText("x")
        val r = repo.refresh()
        assertEquals(setOf(Source.BUSINESS), r.lost)
        assertTrue(r.items.none { it.source == Source.BUSINESS })
    }

    @Test fun largeFolderScansFast(): Unit = runBlocking {
        val many = Seed.many(ctx, 5000)
        app.prefs.testDir = many.absolutePath
        val t0 = System.currentTimeMillis()
        val r = repo.refresh()
        val ms = System.currentTimeMillis() - t0
        Log.i("SaveOneWalk", "T13 scan 5000 files in ${ms}ms")
        assertEquals(5000, r.items.size)
        assertTrue("scan took $ms ms", ms < 5000)
        many.deleteRecursively()
    }

    @Test fun newSavesAreHiddenAndEyeMovesThem(): Unit = runBlocking {
        val photo = repo.refresh().items.first { it.kind == MediaKind.IMAGE }
        val saved = (repo.save(photo) as SaveResult.Saved).item
        // hidden by default: private vault file, not in MediaStore
        assertFalse(saved.visible)
        assertEquals("file", Uri.parse(saved.mediaUri).scheme)
        assertTrue(File(Uri.parse(saved.mediaUri).path!!).path.contains("/vault/"))
        // show in gallery: moved (vault file gone, MediaStore item exists)
        assertTrue(repo.setVisible(listOf(saved.id), true) is DeleteResult.Done)
        val shown = repo.saved.first().single()
        assertTrue(shown.visible)
        assertEquals("content", Uri.parse(shown.mediaUri).scheme)
        assertTrue(repo.saver.exists(Uri.parse(shown.mediaUri)))
        assertFalse(File(Uri.parse(saved.mediaUri).path!!).exists())
        // hide again: back into the vault, gallery copy removed
        assertTrue(repo.setVisible(listOf(saved.id), false) is DeleteResult.Done)
        val hidden = repo.saved.first().single()
        assertFalse(hidden.visible)
        assertFalse(repo.saver.exists(Uri.parse(shown.mediaUri)))
        assertTrue(repo.saver.exists(Uri.parse(hidden.mediaUri)))
        // the content is still the same file (hash)
        assertEquals(saved.hash, repo.saver.sha256(Uri.parse(hidden.mediaUri)))
    }

    @Test fun gallerySettingSavesVisible(): Unit = runBlocking {
        app.prefs.update { it.copy(newSavesVisible = true) }
        val photo = repo.refresh().items.first { it.kind == MediaKind.IMAGE }
        val saved = (repo.save(photo) as SaveResult.Saved).item
        assertTrue(saved.visible)
        assertEquals("content", Uri.parse(saved.mediaUri).scheme)
        assertTrue(repo.hiddenIds().isEmpty())
    }

    @Test fun binRestoreKeepsHiddenState(): Unit = runBlocking {
        val photo = repo.refresh().items.first { it.kind == MediaKind.IMAGE }
        val saved = (repo.save(photo) as SaveResult.Saved).item
        repo.moveToBin(listOf(saved.id))
        assertFalse(File(Uri.parse(saved.mediaUri).path!!).exists())
        repo.restore(listOf(saved.id))
        val back = repo.saved.first().single()
        assertFalse(back.visible)
        assertTrue(repo.saver.exists(Uri.parse(back.mediaUri)))
        assertEquals(listOf(saved.id), repo.hiddenIds())
    }
}
