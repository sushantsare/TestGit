package com.sushant.gymone.data

import androidx.room.withTransaction
import com.sushant.gymone.App

/** Realistic history for tests: [weeks] of the approved plan up to yesterday, weights going up slowly; bench press is stuck. */
object DemoData {
    private const val HOUR = 3_600_000L
    private val startKg = mapOf("barbell_bench_press" to 50.0, "squat" to 50.0, "barbell_row" to 40.0, "barbell_curl" to 20.0, "lat_pulldown" to 45.0, "incline_dumbbell_press" to 14.0, "straight_bar_pushdown" to 25.0)

    suspend fun fill(app: App, weeks: Int) {
        app.repo.seedPlan()
        val dao = app.repo.dao
        if (dao.workoutsNow().isNotEmpty()) return
        val today = AppClock.today()
        val first = Logic.monday(today) - weeks * 7L
        val plan = dao.planNow().groupBy { it.day }
        app.db.withTransaction {
            for (d in first until today) {
                val week = ((d - first) / 7).toInt()
                val day = Logic.weekday(d)
                val list = plan[day] ?: continue
                val start = d * 24 * HOUR
                val w = dao.putWorkout(Workout(date = d, planDay = day, title = Library.title(day, true), startedAt = start, endedAt = start + HOUR, status = WorkoutStatus.DONE, cardioSec = 600))
                val ids = dao.putItems(list.map { WorkoutItem(workoutId = w, exerciseId = it.exerciseId, pos = it.pos, sets = it.sets, repsMin = it.repsMin, repsMax = it.repsMax, rest = it.rest) })
                dao.putSets(list.flatMapIndexed { i, p ->
                    val ex = Library[p.exerciseId]
                    val up = if (p.exerciseId == "barbell_bench_press") 0 else week
                    val kg = if (ex.kind == Kind.WEIGHT) (startKg[ex.id] ?: ex.startWeight) + up * ex.step else 0.0
                    val top = if (p.repsMax > 0) p.repsMax else 6
                    (1..p.sets).map { n -> SetLog(workoutId = w, itemId = ids[i], exerciseId = ex.id, setNo = n, weight = kg, reps = (top - if (up == 0) n - 1 else 0).coerceAtLeast(1), at = start) }
                })
            }
            dao.putWeights((0..weeks).map { BodyWeight(first + it * 7L, 71.0 + it * 0.3) }.filter { it.date <= today })
            dao.putSizes(listOf(BodySize(first, 34.0, 95.0, 80.0), BodySize(today - 1, 34.5, 96.0, 80.0)))
        }
        app.settings.update { it.copy(firstDay = first, easeUntil = first, weekAck = Logic.monday(today) - 7) }
    }
}
