package com.sushant.gymone

import com.sushant.gymone.data.BugReport
import com.sushant.gymone.data.DayOverride
import com.sushant.gymone.data.DayPlan
import com.sushant.gymone.data.Equip
import com.sushant.gymone.data.HistoryRow
import com.sushant.gymone.data.Kind
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Logic
import com.sushant.gymone.data.Part
import com.sushant.gymone.data.PlanItem
import com.sushant.gymone.data.PlannedExercise
import com.sushant.gymone.data.Reminder
import com.sushant.gymone.data.Repo
import com.sushant.gymone.data.Session
import com.sushant.gymone.data.Workout
import com.sushant.gymone.data.WorkoutStatus
import com.sushant.gymone.ui.components.FILMS
import com.sushant.gymone.ui.components.Models
import com.sushant.gymone.ui.components.gridValues
import com.sushant.gymone.ui.screens.Filters
import com.sushant.gymone.ui.screens.findExercises
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private val mon = LocalDate.of(2026, 12, 21).toEpochDay() // a Monday
    private val train = (1..6).toSet()
    private fun w(date: Long, status: Int = WorkoutStatus.DONE) = Workout(id = date, date = date, planDay = Logic.weekday(date), title = "", startedAt = 0, status = status)
    private fun row(date: Long, set: Int, kg: Double, reps: Int, id: String = "barbell_bench_press") = HistoryRow(date, date, id, set, kg, reps)

    @Test fun libraryIsComplete() {
        assertEquals(65, Library.all.size)
        assertEquals(17, Library.all.count { it.equip == Equip.NONE })
        assertEquals(34, Library.plan.values.flatten().toSet().size)
        assertTrue(Library.plan.values.all { it.size == 6 })
        Library.all.forEach { e -> assertEquals(e.id, 3, e.tips.size); e.swaps.forEach { assertTrue(it, Library.has(it)) }; e.home?.let { assertTrue(it, Library.has(it) && Library[it].equip == Equip.NONE) } }
    }

    @Test fun musclesReadNaturally() {
        assertEquals("Chest, shoulders and triceps", Library.muscles(Library.plan.getValue(1)))
        assertEquals("Quads, glutes, hamstrings and calves", Library.muscles(Library.plan.getValue(3)))
        assertEquals("Rest", Library.title(3, false))
        assertEquals("Extra", Library.title(7, true))
    }

    @Test fun streakKeepsRestDaysAndBreaksOnMissed() {
        val sat = mon - 2
        // Sat done, Sun rest, Mon done, today Tue not done yet
        assertEquals(3, Logic.streak(listOf(w(sat), w(mon)), emptyMap(), train, mon + 1))
        // today done counts
        assertEquals(4, Logic.streak(listOf(w(sat), w(mon), w(mon + 1)), emptyMap(), train, mon + 1))
        // Monday missing breaks it
        assertEquals(0, Logic.streak(listOf(w(sat)), emptyMap(), train, mon + 1))
        assertEquals(0, Logic.streak(listOf(w(sat), w(mon, WorkoutStatus.MISSED)), emptyMap(), train, mon + 1))
        assertEquals(3, Logic.streak(listOf(w(sat), w(mon, WorkoutStatus.PARTIAL)), emptyMap(), train, mon + 1))
        assertEquals(0, Logic.streak(emptyList(), emptyMap(), train, mon))
        assertEquals(2, Logic.longestStreak(listOf(w(sat), w(mon + 2)), emptyMap(), train, mon + 3))
    }

    @Test fun missedDayShiftsTheWeek() {
        val wed = mon + 2
        assertEquals(2, Logic.missedYesterday(listOf(w(mon)), emptyMap(), train, wed, mon))
        assertNull("before setup", Logic.missedYesterday(emptyList(), emptyMap(), train, wed, wed))
        assertNull("Sunday was rest", Logic.missedYesterday(emptyList(), emptyMap(), train, mon, mon - 30))
        val o = Logic.shiftWeek(2, wed, emptyMap(), train).associateBy { it.date }
        assertEquals(DayOverride(mon + 1, 7, skipped = true), o[mon + 1])
        assertEquals(listOf(2, 3, 4, 5), (0..3).map { Logic.planFor(wed + it, o).planDay })
        assertEquals("Sunday stays a rest day", 7, Logic.planFor(mon + 6, o).planDay)
        assertNull("asked once", Logic.missedYesterday(listOf(w(mon)), o, train, wed, mon))
    }

    @Test fun suggestsMoreOnlyWhenEverySetHitTheTop() {
        val ex = Library["barbell_bench_press"]
        fun s(vararg r: Int) = Session(1, mon, r.mapIndexed { i, n -> row(mon, i + 1, 50.0, n) })
        assertEquals(52.5, Logic.suggestWeight(ex, s(8, 8, 8), 3, 8)!!, 0.0)
        assertNull(Logic.suggestWeight(ex, s(8, 8, 7), 3, 8))
        assertNull(Logic.suggestWeight(ex, s(8, 8), 3, 8))
        assertNull(Logic.suggestWeight(ex, null, 3, 8))
        assertEquals("dumbbells go up by 2 kg", 52.0, Logic.suggestWeight(Library["flat_dumbbell_press"], s(10, 10, 10), 3, 10)!!, 0.0)
    }

    @Test fun stuckNeedsThreeWeeksWithoutGain() {
        fun h(kgs: List<Double>) = Logic.sessions(kgs.mapIndexed { i, kg -> row(mon - (kgs.size - i) * 7L, 1, kg, 8) }, "barbell_bench_press")
        assertTrue(Logic.isStuck(h(listOf(50.0, 50.0, 50.0, 50.0)), mon))
        assertFalse(Logic.isStuck(h(listOf(50.0, 50.0, 50.0, 52.5)), mon))
        assertFalse("too little history", Logic.isStuck(h(listOf(50.0, 50.0, 50.0)), mon))
    }

    @Test fun noGymUsesOnlyFreeExercises() {
        Library.plan.forEach { (day, ids) ->
            val plan = ids.map { Library[it].let { e -> PlannedExercise(e.id, 3, e.min, e.max, 0) } }
            val home = Logic.noGymPlan(plan)
            assertEquals("day $day", 6, home.size)
            assertTrue(home.all { Library[it.exerciseId].equip == Equip.NONE })
            assertEquals(6, home.map { it.exerciseId }.toSet().size)
        }
    }

    @Test fun easyWeeksUseTwoSets() {
        val items = listOf(PlanItem(1, 1, "squat", 0, 3, 6, 8), PlanItem(2, 1, "leg_curl", 1, 1, 10, 12))
        assertEquals(listOf(2, 1), Repo.planned(items, DayPlan(1), mon, mon + 14).map { it.sets })
        assertEquals(listOf(3, 1), Repo.planned(items, DayPlan(1), mon + 14, mon + 14).map { it.sets })
    }

    @Test fun textAndNumbers() {
        assertEquals(60, Logic.minutes(18))
        assertEquals("6 to 8 reps", Logic.repsText(Kind.WEIGHT, 6, 8))
        assertEquals("12 reps", Logic.repsText(Kind.WEIGHT, 12, 12))
        assertEquals("as many as you can", Logic.repsText(Kind.REPS, 0, 0))
        assertEquals("45 seconds", Logic.repsText(Kind.TIME, 45, 45))
        assertEquals("1:05", Logic.clock(65))
        assertEquals("1:01:05", Logic.clock(3665))
        assertEquals("4,320", Logic.big(4320.0))
        assertEquals("50 kg: 8, 7, 6 reps", Logic.setLine(Kind.WEIGHT, listOf(row(1, 1, 50.0, 8), row(1, 2, 50.0, 7), row(1, 3, 50.0, 6))))
        assertEquals(listOf(45.0, 50.0), gridValues(45.0, 50.0).filter { it == 45.0 || it == 50.0 })
        assertTrue(gridValues(0.0, 0.0).isNotEmpty())
    }

    @Test fun searchFindsNamesAndMuscles() {
        fun f(q: String, part: Part? = null, x: Filters = Filters()) = findExercises(q, part, x, setOf("squat"), setOf("leg_curl")).map { it.id }
        assertTrue(f("curl").containsAll(listOf("barbell_curl", "leg_curl", "hammer_curl")))
        assertTrue("name matches come first", f("curl").first().contains("curl"))
        assertTrue(f("push up").contains("push_up"))
        assertTrue(f("lats").contains("lat_pulldown"))
        assertTrue(f("xyz").isEmpty())
        assertEquals(listOf("squat"), f("", x = Filters(fav = true)))
        assertEquals(listOf("leg_curl"), f("", x = Filters(mine = true)))
        assertEquals(17, f("", x = Filters(equip = setOf(Equip.NONE))).size)
        assertTrue(f("", Part.CHEST).all { Library[it].part == Part.CHEST })
    }

    @Test fun everyMoveHasItsFilmAndWords() {
        val moves = (Library.all.map { it.id } + (Library.warmUpper + Library.warmLower + Library.warmPull).map { it.id }).toSet()
        val dir = java.io.File("src/main/assets/models")
        moves.forEach { id ->
            assertTrue("film of $id", java.io.File(dir, "$id.mp4").length() > 50_000)
            val f = FILMS.getValue(id)
            assertTrue(id, f.ms > 1000 && f.steps.last().first == 1f && f.steps.toList().zipWithNext().all { (a, b) -> a.first < b.first })
        }
        assertEquals("no film without a move", moves, FILMS.keys)
        assertEquals("Lower slowly", Models.phase("barbell_bench_press", 0.2f))
        assertEquals("Push up", Models.phase("barbell_bench_press", 0.9f))
        assertEquals("Return slowly", Models.phase("straight_bar_pushdown", 1f))
    }

    @Test fun reminderIsTodayOrTomorrow() {
        val at = LocalDateTime.of(2026, 12, 21, 4, 0)
        assertEquals(LocalDateTime.of(2026, 12, 21, 5, 0), Reminder.next(at, 300))
        assertEquals(LocalDateTime.of(2026, 12, 22, 3, 0), Reminder.next(at, 180))
        assertEquals("exactly now means tomorrow", LocalDateTime.of(2026, 12, 22, 4, 0), Reminder.next(at, 240))
    }

    @Test fun bugReportHasEverythingClaudeNeeds() {
        val text = BugReport.build(
            BugReport.Facts(
                app = "Starter", versionName = "1.2.0", versionCode = 5, android = "17", api = 37, device = "Google Pixel 8",
                fontScale = 1.4f, widthDp = 411, heightDp = 914, theme = "DARK", pureBlack = true,
                counters = mapOf("item_saved" to 3L), crashLog = "=== old\nA\n=== 01 Dec 2026 · v1.2.0\njava.lang.IllegalStateException: boom",
                recentLog = "I/Starter: hello", time = "03 Dec 2026 10:00:00",
            ),
        )
        listOf("version: 1.2.0 (5)", "API 37", "Google Pixel 8", "fontScale: 1.4", "411x914 dp", "theme: DARK · pureBlack: true",
            "item_saved = 3", "IllegalStateException: boom", "I/Starter: hello").forEach { assertTrue(it, text.contains(it)) }
        assertTrue("only the last crash", !text.contains("=== old"))
    }
}
