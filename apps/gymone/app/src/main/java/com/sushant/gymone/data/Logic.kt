package com.sushant.gymone.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** What a date holds: a weekday of the plan, optionally without equipment. */
data class DayPlan(val planDay: Int, val noGym: Boolean = false, val skipped: Boolean = false)

data class Session(val workoutId: Long, val date: Long, val sets: List<HistoryRow>) {
    val best: Double get() = sets.maxOfOrNull { Logic.strength(it.weight, it.reps) } ?: 0.0
    val topWeight: Double get() = sets.maxOfOrNull { it.weight } ?: 0.0
    val topReps: Int get() = sets.maxOfOrNull { it.reps } ?: 0
}

data class PlannedExercise(val exerciseId: String, val sets: Int, val repsMin: Int, val repsMax: Int, val rest: Int)

/** Pure rules (unit-tested): no Android, no database, no clock. */
object Logic {
    const val SUNDAY = 7
    private const val EASE_SETS = 2
    private const val STUCK_DAYS = 21L
    private const val STUCK_SESSIONS = 3
    private const val NO_GYM_SIZE = 6
    private val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

    fun weekday(date: Long): Int = LocalDate.ofEpochDay(date).dayOfWeek.value
    fun monday(date: Long): Long = date - (weekday(date) - 1)
    fun dateText(date: Long): String = LocalDate.ofEpochDay(date).format(dayFormat)

    fun planFor(date: Long, overrides: Map<Long, DayOverride>): DayPlan =
        overrides[date]?.let { DayPlan(it.planDay, it.noGym, it.skipped) } ?: DayPlan(weekday(date))

    fun isTraining(date: Long, overrides: Map<Long, DayOverride>, trainingDays: Set<Int>): Boolean {
        val p = planFor(date, overrides)
        return p.planDay in trainingDays
    }

    /** Strength in one number (Epley), so 50 kg × 8 counts as better than 50 kg × 6. Reps-only sets use the reps. */
    fun strength(weight: Double, reps: Int): Double = if (weight <= 0) reps.toDouble() else weight * (1 + reps / 30.0)

    fun sessions(history: List<HistoryRow>, exerciseId: String): List<Session> =
        history.filter { it.exerciseId == exerciseId }.groupBy { it.workoutId }.map { (id, s) -> Session(id, s.first().date, s) }.sortedBy { it.date }

    /** A heavier weight once every planned set reached the top of the rep range last time; null = keep going. */
    fun suggestWeight(ex: Exercise, last: Session?, plannedSets: Int, repsMax: Int): Double? {
        if (ex.kind != Kind.WEIGHT || last == null || repsMax <= 0) return null
        val w = last.topWeight
        val atTop = last.sets.filter { it.weight == w }
        return if (w > 0 && atTop.size >= plannedSets.coerceAtLeast(1) && atTop.all { it.reps >= repsMax }) w + ex.step else null
    }

    /** No gain in the last three weeks, with enough sessions to be sure. */
    fun isStuck(sessions: List<Session>, today: Long): Boolean {
        val recent = sessions.filter { it.date >= today - STUCK_DAYS }
        val before = sessions.filter { it.date < today - STUCK_DAYS }
        if (recent.size < STUCK_SESSIONS || before.isEmpty()) return false
        return recent.maxOf { it.best } <= before.maxOf { it.best }
    }

    /**
     * Days in a row up to today. A rest day keeps the streak alive; a training day without a workout breaks it.
     * Today counts only once it is done, and never breaks the streak while the day is still running.
     */
    fun streak(workouts: List<Workout>, overrides: Map<Long, DayOverride>, trainingDays: Set<Int>, today: Long): Int {
        val good = workouts.filter { it.status == WorkoutStatus.DONE || it.status == WorkoutStatus.PARTIAL }.map { it.date }.toSet()
        val first = good.minOrNull() ?: return 0
        var n = 0
        var d = today
        if (d !in good) d--
        while (d >= first) {
            val rest = !isTraining(d, overrides, trainingDays)
            if (d in good || rest) n++ else break
            d--
        }
        return n
    }

    fun longestStreak(workouts: List<Workout>, overrides: Map<Long, DayOverride>, trainingDays: Set<Int>, today: Long): Int {
        val good = workouts.filter { it.status == WorkoutStatus.DONE || it.status == WorkoutStatus.PARTIAL }.map { it.date }.toSet()
        val first = good.minOrNull() ?: return 0
        var best = 0
        var run = 0
        for (d in first..today) {
            if (d in good || (!isTraining(d, overrides, trainingDays) && d < today)) { run++ } else if (d != today) { run = 0 }
            if (run > best) best = run
        }
        return best
    }

    /** Yesterday's planned workout that never happened (null = nothing to ask). */
    fun missedYesterday(workouts: List<Workout>, overrides: Map<Long, DayOverride>, trainingDays: Set<Int>, today: Long, firstDay: Long): Int? {
        val y = today - 1
        if (firstDay <= 0 || y < firstDay || overrides[y]?.skipped == true) return null
        if (weekday(today) == 1) return null // a new week starts fresh
        if (!isTraining(y, overrides, trainingDays) || workouts.any { it.date == y } || workouts.any { it.date == today }) return null
        return planFor(y, overrides).planDay
    }

    /** "Do it today": yesterday becomes a rest day and the rest of the week moves one day; the last workout drops out. */
    fun shiftWeek(missedDay: Int, today: Long, overrides: Map<Long, DayOverride>, trainingDays: Set<Int>): List<DayOverride> {
        val out = mutableListOf(DayOverride(today - 1, SUNDAY, skipped = true))
        var carry = missedDay
        var d = today
        val sunday = monday(today) + SUNDAY - 1
        while (d < sunday) {
            val own = planFor(d, overrides)
            out += DayOverride(d, carry, noGym = own.noGym)
            if (own.planDay !in trainingDays) break
            carry = own.planDay
            d++
        }
        return out
    }

    /** The same muscles without equipment: each exercise's home version, then others for those parts, then core. */
    fun noGymPlan(planned: List<PlannedExercise>): List<PlannedExercise> {
        val ids = LinkedHashSet<String>()
        planned.forEach { p -> Library[p.exerciseId].home?.let { ids += it } }
        val parts = planned.map { Library[it.exerciseId].part }.toSet()
        val free = Library.all.filter { it.equip == Equip.NONE && it.id != "burpee" }
        free.filter { it.part in parts }.forEach { if (ids.size < NO_GYM_SIZE) ids += it.id }
        free.filter { it.part == Part.CORE }.forEach { if (ids.size < NO_GYM_SIZE) ids += it.id }
        val sets = planned.minOfOrNull { it.sets } ?: 0
        return ids.take(NO_GYM_SIZE).map { id -> Library[id].let { PlannedExercise(id, minOf(it.sets, sets.coerceAtLeast(1)), it.min, it.max, 0) } }
    }

    /** First two weeks after setup: two sets each, then the full plan. */
    fun easedSets(sets: Int, date: Long, easeUntil: Long): Int = if (date < easeUntil) minOf(sets, EASE_SETS) else sets

    /** Warm-up 5 min + about 2.5 min a set + cardio 10 min, rounded to 5. */
    fun minutes(totalSets: Int): Int = (((15 + totalSets * 2.5) / 5).roundToInt() * 5).coerceAtLeast(15)

    fun setsPerPart(history: List<HistoryRow>, from: Long, to: Long): Map<Part, Int> {
        val rows = history.filter { it.date in from..to }
        return Part.entries.associateWith { p -> rows.count { Library[it.exerciseId].part == p } }
    }

    fun volume(sets: List<SetLog>): Double = sets.sumOf { if (Library[it.exerciseId].kind == Kind.WEIGHT) it.weight * it.reps else 0.0 }

    fun restFor(ex: Exercise, itemRest: Int, heavy: Int, small: Int): Int = if (itemRest > 0) itemRest else if (ex.heavy) heavy else small

    // ---- text
    fun num(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.ENGLISH, "%.1f", v)
    fun kg(v: Double): String = "${num(v)} kg"
    fun big(v: Double): String = String.format(Locale.ENGLISH, "%,d", v.roundToInt())
    fun clock(sec: Long): String = if (sec >= 3600) "%d:%02d:%02d".format(Locale.ENGLISH, sec / 3600, sec / 60 % 60, sec % 60) else "%d:%02d".format(Locale.ENGLISH, sec / 60, sec % 60)

    fun repsText(kind: Kind, min: Int, max: Int): String = when {
        kind == Kind.TIME -> "$max seconds"
        max <= 0 -> "as many as you can"
        min == max -> "$max reps"
        else -> "$min to $max reps"
    }

    fun setsText(sets: Int): String = if (sets == 1) "1 set" else "$sets sets"

    fun setLine(kind: Kind, rows: List<HistoryRow>): String = when (kind) {
        Kind.TIME -> rows.joinToString(", ") { "${it.reps} s" }
        Kind.REPS -> rows.joinToString(", ") { "${it.reps}" } + " reps"
        Kind.WEIGHT -> rows.groupBy { it.weight }.entries.joinToString("; ") { (w, r) -> "${kg(w)}: ${r.joinToString(", ") { it.reps.toString() }} reps" }
    }
}
