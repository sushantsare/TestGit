package com.sushant.gymone

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sushant.gymone.data.AppClock
import com.sushant.gymone.data.DemoData
import com.sushant.gymone.data.DeviceState
import com.sushant.gymone.data.Logic
import com.sushant.gymone.data.Settings
import com.sushant.gymone.data.WorkoutStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Saving, resuming, swapping, forgotten workouts and backup, on the real database. */
@RunWith(AndroidJUnit4::class)
class RepoTest {
    private val app = ApplicationProvider.getApplicationContext<App>()
    private val dao get() = app.repo.dao

    @Before fun clean() = runBlocking {
        app.settings.setActive(null)
        app.db.clearAllTables()
        app.settings.update { Settings(setupDone = true) }
        app.settings.updateDevice { DeviceState() }
        app.repo.seedPlan()
        AppClock.dayShift = Logic.monday(AppClock.today()) + 7 - AppClock.today() // next Monday: Push
    }

    @After fun back() { AppClock.dayShift = 0; runBlocking { app.settings.setActive(null) } }

    @Test fun workoutIsSavedSetBySetAndResumes(): Unit = runBlocking {
        val id = app.repo.startWorkout()
        assertEquals("starting again continues the same one", id, app.repo.startWorkout())
        val items = dao.items(id)
        assertEquals(6, items.size)
        app.repo.logSet(items[0], 1, 50.0, 8)
        val a = app.settings.active.first()!!
        assertTrue("rest is running", a.restEnds > AppClock.now() + 100_000)
        assertEquals(150, a.restTotal)
        assertEquals(1, dao.sets(id).size)
        app.repo.undoLastSet(items[0].id, id)
        assertEquals(0, dao.sets(id).size)
        app.repo.logSet(items[0], 1, 50.0, 8)
        app.repo.finish(WorkoutStatus.PARTIAL)
        assertNull(app.settings.active.first())
        assertEquals(WorkoutStatus.PARTIAL, dao.workout(id)!!.status)
    }

    @Test fun lastSetOfAllHasNoRest(): Unit = runBlocking {
        val id = app.repo.startWorkout()
        dao.items(id).forEach { i -> (1..i.sets).forEach { app.repo.logSet(i, it, 10.0, 10) } }
        assertEquals(0L, app.settings.active.first()!!.restEnds)
    }

    @Test fun swapHalfwayKeepsTheDoneSets(): Unit = runBlocking {
        val id = app.repo.startWorkout()
        val bench = dao.items(id)[0]
        app.repo.logSet(bench, 1, 50.0, 8)
        app.repo.swap(bench, "flat_dumbbell_press", everyWeek = true)
        val items = dao.items(id)
        assertEquals(listOf("barbell_bench_press", "flat_dumbbell_press", "incline_dumbbell_press"), items.take(3).map { it.exerciseId })
        assertEquals(listOf(1, bench.sets - 1), items.take(2).map { it.sets })
        assertEquals("flat_dumbbell_press", dao.planNow().first { it.day == 1 }.exerciseId)
    }

    @Test fun forgottenWorkoutCloses(): Unit = runBlocking {
        val id = app.repo.startWorkout()
        app.repo.logSet(dao.items(id)[0], 1, 50.0, 8)
        app.repo.closeForgotten()
        assertNotNull("still fresh", app.settings.active.first())
        app.settings.changeActive { it.copy(lastTouch = AppClock.now() - 4 * 3_600_000L) }
        app.repo.closeForgotten()
        assertNull(app.settings.active.first())
        assertEquals(WorkoutStatus.PARTIAL, dao.workout(id)!!.status)
    }

    @Test fun planDaysToggle(): Unit = runBlocking {
        assertTrue(app.repo.toggleDay(7, "plank"))
        assertEquals(1, dao.planNow().count { it.day == 7 })
        assertTrue(!app.repo.toggleDay(7, "plank"))
        assertEquals(0, dao.planNow().count { it.day == 7 })
    }

    @Test fun backupBringsEverythingBack(): Unit = runBlocking {
        AppClock.dayShift = 0
        DemoData.fill(app, 3)
        val workouts = dao.workoutsNow()
        val sets = dao.allSets()
        val file = java.io.File(app.cacheDir, "b.json").apply { writeBytes(app.backup.build()) }
        app.db.clearAllTables()
        val b = app.backup.read(android.net.Uri.fromFile(file))
        assertNotNull(b)
        app.backup.restore(b!!)
        assertEquals(workouts, dao.workoutsNow())
        assertEquals(sets, dao.allSets())
        assertEquals(36, dao.planNow().size)
        file.writeText("{\"hello\":1")
        assertNull("a broken file is refused", app.backup.read(android.net.Uri.fromFile(file)))
    }

    @Test fun phoneCopyLandsInDownloads(): Unit = runBlocking {
        org.junit.Assume.assumeTrue(android.os.Build.VERSION.SDK_INT >= 29)
        app.settings.updateDevice { it.copy(phoneCopy = true) }
        assertTrue(app.backup.run())
        val s = app.settings.device.first()
        assertTrue(s.lastBackup > 0 && s.phoneUri.isNotEmpty())
        assertTrue("the second backup replaces the same file", app.backup.run() && app.settings.device.first().phoneUri == s.phoneUri)
        app.contentResolver.delete(android.net.Uri.parse(s.phoneUri), null, null)
    }
}
