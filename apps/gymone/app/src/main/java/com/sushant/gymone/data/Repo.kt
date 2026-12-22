package com.sushant.gymone.data

import androidx.room.withTransaction
import com.sushant.gymone.App
import java.time.LocalDate
import kotlinx.coroutines.flow.first

/** The only clock in the app; tests can move it. */
object AppClock {
    @Volatile var dayShift: Long = 0
    fun today(): Long = LocalDate.now().toEpochDay() + dayShift
    fun now(): Long = System.currentTimeMillis()
}

class Repo(private val app: App) {
    val dao = app.db.gym()
    private val settings = app.settings

    // ---------- plan
    /** Check and insert in one transaction, so two callers can never fill the plan twice. */
    suspend fun seedPlan() = app.db.withTransaction {
        if (dao.planNow().isNotEmpty()) return@withTransaction
        dao.putPlan(Library.plan.flatMap { (day, ids) -> ids.mapIndexed { i, id -> item(day, id, i) } })
    }

    private fun item(day: Int, id: String, pos: Int): PlanItem = Library[id].let { PlanItem(day = day, exerciseId = id, pos = pos, sets = it.sets, repsMin = it.min, repsMax = it.max) }

    /** Tap a day on the exercise page: adds it with default sets, or removes it. Returns true when added. */
    suspend fun toggleDay(day: Int, id: String): Boolean {
        val plan = dao.planNow()
        val there = plan.filter { it.day == day && it.exerciseId == id }
        if (there.isNotEmpty()) {
            there.forEach { dao.deletePlan(it.id) }
            return false
        }
        dao.putPlan(listOf(item(day, id, (plan.filter { it.day == day }.maxOfOrNull { it.pos } ?: -1) + 1)))
        return true
    }

    suspend fun reorder(items: List<PlanItem>) = dao.putPlan(items.mapIndexed { i, p -> p.copy(pos = i) })

    suspend fun swapInPlan(day: Int, from: String, to: String) {
        val ex = Library[to]
        dao.planNow().filter { it.day == day && it.exerciseId == from }.forEach { p ->
            dao.putPlan(listOf(p.copy(exerciseId = to, repsMin = ex.min, repsMax = ex.max, rest = 0)))
        }
    }

    suspend fun plannedFor(date: Long): Pair<DayPlan, List<PlannedExercise>> {
        val dp = Logic.planFor(date, dao.overridesNow().associateBy { it.date })
        return dp to planned(dao.planNow(), dp, date, settings.now().easeUntil)
    }

    // ---------- workout
    suspend fun startWorkout(): Long {
        settings.active.first()?.let { return it.workoutId }
        val today = AppClock.today()
        val (dp, list) = plannedFor(today)
        val now = AppClock.now()
        val id = app.db.withTransaction {
            val w = dao.putWorkout(Workout(date = today, planDay = dp.planDay, title = Library.title(dp.planDay, true), startedAt = now, noGym = dp.noGym))
            dao.putItems(list.mapIndexed { i, p -> WorkoutItem(workoutId = w, exerciseId = p.exerciseId, pos = i, sets = p.sets, repsMin = p.repsMin, repsMax = p.repsMax, rest = p.rest) })
            w
        }
        settings.setActive(Active(workoutId = id, warmSince = now, lastTouch = now))
        settings.update { it.copy(weekAck = Logic.monday(today)) } // starting a workout continues the plan
        Diagnostics.count(app, "workout_started")
        return id
    }

    /** Saves the set and starts the rest (none after the very last set). */
    suspend fun logSet(item: WorkoutItem, setNo: Int, weight: Double, reps: Int) {
        val now = AppClock.now()
        dao.putSets(listOf(SetLog(workoutId = item.workoutId, itemId = item.id, exerciseId = item.exerciseId, setNo = setNo, weight = weight, reps = reps, at = now)))
        val items = dao.items(item.workoutId)
        val sets = dao.sets(item.workoutId)
        val left = items.sumOf { i -> (i.sets - sets.count { it.itemId == i.id }).coerceAtLeast(0) }
        val s = settings.now()
        val rest = Logic.restFor(Library[item.exerciseId], item.rest, s.restHeavy, s.restSmall)
        settings.changeActive { a -> a.copy(lastTouch = now, restEnds = if (left > 0) now + rest * MS else 0, restTotal = rest, restItem = item.id) }
    }

    suspend fun undoLastSet(item: Long, workoutId: Long) {
        dao.sets(workoutId).filter { it.itemId == item }.maxByOrNull { it.setNo }?.let { dao.deleteSet(it.id) }
        settings.changeActive { it.copy(restEnds = 0) }
    }

    /** Swaps only the exercise in today's workout; [everyWeek] also changes the plan. Sets already done stay in history. */
    suspend fun swap(item: WorkoutItem, to: String, everyWeek: Boolean) {
        val ex = Library[to]
        val done = dao.sets(item.workoutId).count { it.itemId == item.id }
        if (done == 0) {
            dao.updateItem(item.copy(exerciseId = to, repsMin = ex.min, repsMax = ex.max, rest = 0))
        } else {
            // keep the finished sets under the old exercise; the rest of the sets go to the new one
            dao.updateItem(item.copy(sets = done))
            val items = dao.items(item.workoutId)
            dao.putItems(items.filter { it.pos > item.pos }.map { it.copy(pos = it.pos + 1) })
            dao.putItems(listOf(WorkoutItem(workoutId = item.workoutId, exerciseId = to, pos = item.pos + 1, sets = (item.sets - done).coerceAtLeast(1), repsMin = ex.min, repsMax = ex.max, rest = 0)))
            settings.changeActive { it.copy(page = it.page + 1, restEnds = 0) }
        }
        if (everyWeek) dao.workout(item.workoutId)?.let { swapInPlan(it.planDay, item.exerciseId, to) }
    }

    suspend fun finish(status: Int, endedAt: Long = AppClock.now()): Long? {
        val a = settings.active.first() ?: return null
        val w = dao.workout(a.workoutId)
        settings.setActive(null)
        if (w == null) return null
        dao.updateWorkout(w.copy(status = status, endedAt = endedAt.coerceAtLeast(w.startedAt), cardioSec = (a.cardioMs(endedAt) / MS).toInt().coerceAtLeast(0)))
        Diagnostics.count(app, "workout_finished")
        app.backup.auto()
        return w.id
    }

    suspend fun discardActive() {
        val a = settings.active.first() ?: return
        settings.setActive(null)
        dao.deleteWorkout(a.workoutId)
    }

    /** A workout left alone for three hours is closed with what was done; one without a single set is dropped. */
    suspend fun closeForgotten() {
        val a = settings.active.first() ?: return
        if (AppClock.now() - a.lastTouch < FORGOTTEN_MS) return
        val sets = dao.sets(a.workoutId)
        if (sets.isEmpty()) { discardActive(); return }
        val planned = dao.items(a.workoutId).sumOf { it.sets }
        finish(if (sets.size >= planned) WorkoutStatus.DONE else WorkoutStatus.PARTIAL, a.lastTouch)
    }

    // ---------- days
    suspend fun setNoGym(on: Boolean) {
        val t = AppClock.today()
        val own = Logic.planFor(t, dao.overridesNow().associateBy { it.date })
        if (!on && own.planDay == Logic.weekday(t)) dao.removeOverride(t) else dao.putOverrides(listOf(DayOverride(t, own.planDay, noGym = on)))
    }

    suspend fun doMissedToday(missedDay: Int) {
        val o = dao.overridesNow().associateBy { it.date }
        dao.putOverrides(Logic.shiftWeek(missedDay, AppClock.today(), o, trainingDays()))
    }

    suspend fun skipMissed(missedDay: Int) = dao.putOverrides(listOf(DayOverride(AppClock.today() - 1, missedDay, skipped = true)))

    private suspend fun trainingDays() = dao.planNow().map { it.day }.toSet()

    companion object {
        const val MS = 1000L
        const val FORGOTTEN_MS = 3 * 60 * 60 * 1000L

        /** The exercises of a day, after the no-gym swap and the two easy weeks. */
        fun planned(plan: List<PlanItem>, dp: DayPlan, date: Long, easeUntil: Long): List<PlannedExercise> {
            val base = plan.filter { it.day == dp.planDay }.sortedBy { it.pos }
                .map { PlannedExercise(it.exerciseId, Logic.easedSets(it.sets, date, easeUntil), it.repsMin, it.repsMax, it.rest) }
            return if (dp.noGym) Logic.noGymPlan(base) else base
        }
    }
}
