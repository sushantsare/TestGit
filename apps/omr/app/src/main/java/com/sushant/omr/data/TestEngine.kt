package com.sushant.omr.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The clocks, behind an interface so tests can move time. */
interface TimeSource {
    fun wall(): Long
    fun elapsed(): Long
    fun boot(): Int
}

class DeviceTime(context: Context) : TimeSource {
    private val resolver = context.applicationContext.contentResolver

    // read once: it cannot change while the process lives
    private val bootCount by lazy { Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, 0) }
    override fun wall(): Long = System.currentTimeMillis()
    override fun elapsed(): Long = SystemClock.elapsedRealtime()
    override fun boot(): Int = bootCount
}

/** A test with its answers (question → option index, 0 = A) and review-later marks. */
data class Sheet(val test: TestRow, val answers: Map<Int, Int> = emptyMap(), val marks: Set<Int> = emptySet())

data class NewTest(val name: String, val paperSet: String, val subject: String, val questions: Int, val options: Int, val minutes: Int)

data class Finished(val id: Long, val timeUp: Boolean)

/**
 * The one place that owns the running test. The time left is always computed from a saved deadline, never counted
 * down, so taps, a sleeping phone or a restarted app cannot make the clock run slow. State changes happen at once in
 * memory (call from the main thread); the same changes are saved in order by a single writer.
 */
class TestEngine(private val dao: TestDao, private val time: TimeSource, private val scope: CoroutineScope) {
    private val liveState = MutableStateFlow<Sheet?>(null)
    val live: StateFlow<Sheet?> = liveState.asStateFlow()

    private val readyState = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = readyState.asStateFlow()

    private val finishedFlow = MutableSharedFlow<Finished>(extraBufferCapacity = BUFFER)
    val finished: SharedFlow<Finished> = finishedFlow.asSharedFlow()

    private val writes = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    init {
        scope.launch {
            for (w in writes) {
                runCatching { w() }.onFailure { Log.e(TAG, "save failed", it) }
            }
        }
    }

    private fun save(op: suspend () -> Unit) { writes.trySend(op) }

    /** Waits until everything changed so far is on disk. */
    suspend fun flush() {
        val done = CompletableDeferred<Unit>()
        writes.send { done.complete(Unit) }
        done.await()
    }

    /** Reads the unfinished test, if any. A test whose time ran out while the app was closed is submitted here. */
    suspend fun load() {
        val t = dao.active()
        if (t != null && liveState.value == null) {
            liveState.value = Sheet(t, dao.answers(t.id).associate { it.q to it.choice }, dao.marks(t.id).map { it.q }.toSet())
        }
        readyState.value = true
        check()
    }

    suspend fun awaitReady() { ready.first { it } }

    fun remaining(): Long = liveState.value?.let { remaining(it.test) } ?: 0

    private fun remaining(t: TestRow): Long = when {
        t.paused || t.submittedAt != null -> t.remainingMs
        t.bootCount == time.boot() -> t.deadlineElapsed - time.elapsed()
        else -> t.deadlineWall - time.wall()
    }.coerceIn(0, t.durationMs)

    val running: Boolean get() = liveState.value?.test?.paused == false

    fun start(n: NewTest, dur: Long = n.minutes * MINUTE_MS): Boolean {
        if (liveState.value != null) return false
        val now = time.wall()
        val t = TestRow(
            id = now, name = n.name, paperSet = n.paperSet, subject = n.subject, questions = n.questions, options = n.options,
            durationMs = dur, startedAt = now, remainingMs = dur,
        ).runFor(dur)
        liveState.value = Sheet(t)
        save { dao.insert(t) }
        return true
    }

    private fun TestRow.runFor(ms: Long) = copy(
        paused = false, remainingMs = ms, deadlineWall = time.wall() + ms, deadlineElapsed = time.elapsed() + ms, bootCount = time.boot(),
    )

    /** The running test, or null when answers may not change (paused, no test, or the time is over). */
    private fun open(): Sheet? {
        val s = liveState.value ?: return null
        if (s.test.paused) return null
        if (remaining(s.test) <= 0) {
            submit(timeUp = true)
            return null
        }
        return s
    }

    /** Fills [choice]; tapping the filled bubble again clears it when [toggle] is on. Returns true if it is filled now. */
    fun fill(q: Int, choice: Int, toggle: Boolean): Boolean {
        val s = open() ?: return false
        if (q !in 1..s.test.questions || choice !in 0 until s.test.options) return false
        val id = s.test.id
        return if (toggle && s.answers[q] == choice) {
            liveState.value = s.copy(answers = s.answers - q)
            save { dao.clearAnswer(id, q) }
            false
        } else {
            liveState.value = s.copy(answers = s.answers + (q to choice))
            save { dao.putAnswer(AnswerRow(id, q, choice)) }
            true
        }
    }

    fun mark(q: Int) {
        val s = open() ?: return
        val id = s.test.id
        if (q in s.marks) {
            liveState.value = s.copy(marks = s.marks - q)
            save { dao.clearMark(id, q) }
        } else {
            liveState.value = s.copy(marks = s.marks + q)
            save { dao.putMark(MarkRow(id, q)) }
        }
    }

    fun moveTo(q: Int) {
        val s = open() ?: return
        val to = q.coerceIn(1, s.test.questions)
        if (to == s.test.cursor) return
        liveState.value = s.copy(test = s.test.copy(cursor = to))
        val id = s.test.id
        save { dao.setCursor(id, to) }
    }

    fun pause(): Boolean {
        val s = open() ?: return false
        val t = s.test.copy(paused = true, remainingMs = remaining(s.test), pauses = s.test.pauses + 1)
        liveState.value = s.copy(test = t)
        save { dao.update(t) }
        return true
    }

    fun resume() {
        val s = liveState.value ?: return
        if (!s.test.paused) return
        val t = s.test.runFor(s.test.remainingMs)
        liveState.value = s.copy(test = t)
        save { dao.update(t) }
    }

    fun submit(timeUp: Boolean = false) {
        val s = liveState.value ?: return
        val left = if (timeUp) 0 else remaining(s.test)
        val at = if (timeUp) minOf(time.wall(), s.test.deadlineWall) else time.wall()
        val t = s.test.copy(paused = false, remainingMs = left, submittedAt = at, timeUp = left == 0L)
        liveState.value = null
        save { dao.update(t) }
        finishedFlow.tryEmit(Finished(t.id, t.timeUp))
    }

    fun discard() {
        val s = liveState.value ?: return
        liveState.value = null
        save { dao.delete(s.test.id) }
    }

    /** Submits the sheet if its time is over. Safe to call at any moment. */
    fun check() {
        val s = liveState.value ?: return
        if (!s.test.paused && remaining(s.test) <= 0) submit(timeUp = true)
    }

    private companion object {
        const val TAG = "OMR"
        const val MINUTE_MS = 60_000L
        const val BUFFER = 4
    }
}
