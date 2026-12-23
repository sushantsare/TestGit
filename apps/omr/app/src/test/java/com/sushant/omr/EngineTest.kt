package com.sushant.omr

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sushant.omr.data.AppDb
import com.sushant.omr.data.Finished
import com.sushant.omr.data.NewTest
import com.sushant.omr.data.TestEngine
import com.sushant.omr.data.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The rules of a test, with a clock the test can move. Each one guards against a fault the old app had. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = android.app.Application::class)
class EngineTest {
    private class FakeTime : TimeSource {
        var wallNow = 1_766_400_000_000L
        var elapsedNow = 50_000L
        var boot = 7
        override fun wall() = wallNow
        override fun elapsed() = elapsedNow
        override fun boot() = boot
        fun pass(ms: Long) {
            wallNow += ms
            elapsedNow += ms
        }
    }

    private lateinit var db: AppDb
    private lateinit var scope: CoroutineScope
    private val time = FakeTime()
    private val done = mutableListOf<Finished>()
    private val paper = NewTest("Mock 7", "B", "English", questions = 150, options = 5, minutes = 150)

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDb::class.java).allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    @After fun close() {
        scope.cancel()
        db.close()
    }

    private fun engine() = TestEngine(db.tests(), time, scope).also { e ->
        scope.launch(Dispatchers.Unconfined, CoroutineStart.UNDISPATCHED) { e.finished.collect { synchronized(done) { done += it } } }
    }

    private suspend fun started() = engine().apply {
        load()
        assertTrue(start(paper))
    }

    @Test fun fastTappingNeverSlowsTheClock(): Unit = runBlocking {
        val e = started()
        repeat(150) { i ->
            e.fill(i + 1, i % 5, toggle = false)
            e.moveTo(i + 2)
            time.pass(400)
        }
        assertEquals(9_000_000L - 150 * 400, e.remaining())
        e.flush()
        assertEquals((1..150).associateWith { (it - 1) % 5 }, db.tests().answers(e.live.value!!.test.id).associate { it.q to it.choice })
    }

    @Test fun aSecondTapClearsAndAThirdFills(): Unit = runBlocking {
        val e = started()
        assertTrue(e.fill(3, 1, toggle = true))
        assertFalse(e.fill(3, 1, toggle = true))
        assertNull(e.live.value!!.answers[3])
        e.fill(3, 1, toggle = true)
        e.fill(3, 4, toggle = true)
        e.flush()
        assertEquals(listOf(4), db.tests().answers(e.live.value!!.test.id).map { it.choice })
    }

    @Test fun pauseLocksTheSheetAndStopsTheClock(): Unit = runBlocking {
        val e = started()
        e.fill(1, 0, toggle = false)
        time.pass(60_000)
        assertTrue(e.pause())
        val left = e.remaining()
        time.pass(3_600_000)
        assertFalse(e.fill(1, 2, toggle = false))
        e.mark(5)
        e.moveTo(9)
        assertEquals(mapOf(1 to 0), e.live.value!!.answers)
        assertTrue(e.live.value!!.marks.isEmpty())
        assertEquals(1, e.live.value!!.test.cursor)
        assertEquals(left, e.remaining())
        e.resume()
        time.pass(1_000)
        assertEquals(left - 1_000, e.remaining())
        assertEquals(1, e.live.value!!.test.pauses)
    }

    @Test fun submitsItselfAtZeroAndStaysLocked(): Unit = runBlocking {
        val e = started()
        e.fill(1, 3, toggle = false)
        time.pass(9_000_000)
        assertFalse("a tap after the end must not count", e.fill(2, 2, toggle = false))
        e.flush()
        val t = db.tests().byId(done.single().id)!!
        assertTrue(t.timeUp)
        assertEquals(t.deadlineWall, t.submittedAt)
        assertEquals(9_000_000L, t.usedMs)
        assertNull(e.live.value)
        assertEquals(1, db.tests().answers(t.id).size)
    }

    @Test fun closedAppComesBackWithTheRightTime(): Unit = runBlocking {
        val a = started()
        a.fill(42, 1, toggle = false)
        a.mark(41)
        a.moveTo(43)
        a.flush()
        time.pass(600_000)
        val b = engine().apply { load() }
        assertEquals(8_400_000L, b.remaining())
        assertEquals(mapOf(42 to 1), b.live.value!!.answers)
        assertEquals(setOf(41), b.live.value!!.marks)
        assertEquals(43, b.live.value!!.test.cursor)
    }

    @Test fun changingThePhonesClockDoesNotChangeTheTimeLeft(): Unit = runBlocking {
        val e = started()
        time.wallNow += 86_400_000
        assertEquals(9_000_000L, e.remaining())
        time.wallNow -= 2 * 86_400_000L
        assertEquals(9_000_000L, e.remaining())
    }

    @Test fun restartingThePhoneKeepsTheClockRunning(): Unit = runBlocking {
        val a = started()
        a.flush()
        time.wallNow += 600_000
        time.elapsedNow = 20_000
        time.boot++
        assertEquals(8_400_000L, engine().apply { load() }.remaining())
    }

    @Test fun timeOverWhileClosedIsSubmittedOnOpening(): Unit = runBlocking {
        val a = started()
        a.fill(1, 1, toggle = false)
        a.flush()
        time.pass(10_000_000)
        val b = engine().apply { load() }
        b.flush()
        assertNull(b.live.value)
        assertNull(db.tests().active())
        assertNotNull(db.tests().byId(done.first().id)!!.submittedAt)
    }

    @Test fun submitKeepsAnswersDiscardRemovesThem(): Unit = runBlocking {
        val e = started()
        e.fill(1, 1, toggle = false)
        time.pass(5_000)
        e.submit()
        e.flush()
        val id = done.single().id
        assertFalse(db.tests().byId(id)!!.timeUp)
        assertEquals(5_000L, db.tests().byId(id)!!.usedMs)
        time.pass(1_000)
        assertTrue(e.start(paper))
        assertFalse("only one test at a time", e.start(paper))
        val second = e.live.value!!.test.id
        e.fill(1, 1, toggle = false)
        e.discard()
        e.flush()
        assertNull(db.tests().byId(second))
        assertTrue(db.tests().answers(second).isEmpty())
        assertEquals(1, db.tests().answers(id).size)
    }

    @Test fun outOfRangeIsIgnored(): Unit = runBlocking {
        val e = started()
        assertFalse(e.fill(151, 0, toggle = false))
        assertFalse(e.fill(1, 5, toggle = false))
        e.moveTo(999)
        assertEquals(150, e.live.value!!.test.cursor)
        e.moveTo(-3)
        assertEquals(1, e.live.value!!.test.cursor)
    }
}
