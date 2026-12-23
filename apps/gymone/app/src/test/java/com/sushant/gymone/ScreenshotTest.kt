package com.sushant.gymone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.sushant.gymone.data.Active
import com.sushant.gymone.data.BodySize
import com.sushant.gymone.data.BodyWeight
import com.sushant.gymone.data.DayOverride
import com.sushant.gymone.data.DeviceState
import com.sushant.gymone.data.HistoryRow
import com.sushant.gymone.data.Kind
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Logic
import com.sushant.gymone.data.PlanItem
import com.sushant.gymone.data.SetLog
import com.sushant.gymone.data.Settings
import com.sushant.gymone.data.ThemeMode
import com.sushant.gymone.data.Workout
import com.sushant.gymone.data.WorkoutItem
import com.sushant.gymone.data.WorkoutStatus
import com.sushant.gymone.ui.GymData
import com.sushant.gymone.ui.Live
import com.sushant.gymone.ui.screens.BackupContent
import com.sushant.gymone.ui.screens.CalendarContent
import com.sushant.gymone.ui.screens.ExerciseContent
import com.sushant.gymone.ui.screens.ExerciseList
import com.sushant.gymone.ui.screens.FinishContent
import com.sushant.gymone.ui.screens.PlanContent
import com.sushant.gymone.ui.screens.ProgressContent
import com.sushant.gymone.ui.screens.StrengthContent
import com.sushant.gymone.ui.screens.TodayActions
import com.sushant.gymone.ui.screens.TodayContent
import com.sushant.gymone.ui.theme.AppTheme
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Audit T16 (Roborazzi, JVM): every main screen on a fixed date, light / dark / pure black, large fonts and tablet. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val monday = LocalDate.of(2026, 12, 21).toEpochDay()
    private val plan = Library.plan.flatMap { (d, ids) -> ids.mapIndexed { i, id -> Library[id].let { PlanItem(d * 10L + i, d, id, i, it.sets, it.min, it.max) } } }

    private fun data(today: Long, weeks: Int = 5, ack: Boolean = true, over: List<DayOverride> = emptyList()): GymData {
        val first = monday - weeks * 7L
        val works = (first until today).filter { Logic.weekday(it) != 7 }.map { Workout(it, it, Logic.weekday(it), Library.planTitles.getValue(Logic.weekday(it)), 0, 58 * 60_000L, WorkoutStatus.DONE, 600) }
        val hist = works.flatMap { w ->
            Library.plan.getValue(w.planDay).flatMap { id ->
                val e = Library[id]
                val up = if (id == "barbell_bench_press") 0 else ((w.date - first) / 7).toInt()
                (1..3).map { n -> HistoryRow(w.id, w.date, id, n, if (e.kind == Kind.WEIGHT) (if (e.heavy) 45.0 else e.startWeight) + up * e.step else 0.0, (if (e.max > 0) e.max else 7) - n + 1) }
            }
        }
        return GymData(
            today, Settings(setupDone = true, firstDay = first, easeUntil = first, weekAck = if (ack) monday else monday - 7), plan, works, over.associateBy { it.date }, hist,
            (0..weeks).map { BodyWeight(first + it * 7L, 70.5 + it * 0.3) }, listOf(BodySize(first, 34.0, 95.0, 80.0), BodySize(monday, 34.5, 96.0, 80.0)), setOf("squat"),
        )
    }

    private fun shot(name: String, mode: ThemeMode = ThemeMode.LIGHT, black: Boolean = false, font: Float = 1f, content: @Composable () -> Unit) {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, font)) {
                AppTheme(mode, black) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() } }
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    /** Without the film: a video player has no picture on the test machine. */
    @Composable private fun still(content: @Composable () -> Unit) = CompositionLocalProvider(LocalInspectionMode provides true, content = content)

    private val tue get() = data(monday + 1)

    @Test fun todayWeek() = shot("today_week") { TodayContent(data(monday, ack = false), null, TodayActions()) }
    @Test fun todayStuck() = shot("today_stuck") { TodayContent(data(monday), null, TodayActions()) }
    @Test fun todayPull() = shot("today_pull") { TodayContent(tue, null, TodayActions()) }
    @Test fun todayLegsDark() = shot("today_legs_dark", ThemeMode.DARK) { TodayContent(data(monday + 2), null, TodayActions()) }
    @Test fun todayArmsBlack() = shot("today_arms_black", ThemeMode.DARK, true) { TodayContent(data(monday + 4), null, TodayActions()) }
    @Test fun todayRest() = shot("today_rest") { TodayContent(data(monday + 6), null, TodayActions()) }
    @Test fun todayNoGym() = shot("today_nogym") { TodayContent(data(monday + 1, over = listOf(DayOverride(monday + 1, 2, true))), null, TodayActions()) }
    @Test fun todayFont14() = shot("today_f140", font = 1.4f) { TodayContent(data(monday, ack = false), null, TodayActions()) }
    @Test fun todayFont20() = shot("today_f200", font = 2f) { TodayContent(data(monday + 4), null, TodayActions()) }

    private fun plan(name: String, day: Int, mode: ThemeMode = ThemeMode.LIGHT, black: Boolean = false, font: Float = 1f) = shot(name, mode, black, font) { PlanContent(tue, day, {}, {}, {}, {}, {}) }
    @Test fun planLegs() = plan("plan_legs", 3)
    @Test fun planSunday() = plan("plan_sunday", 7)
    @Test fun planBlack() = plan("plan_black", 5, ThemeMode.DARK, true)
    @Test fun planFont14() = plan("plan_f140", 5, font = 1.4f)
    @Test fun planFont20() = plan("plan_f200", 5, font = 2f)

    private fun list(name: String, mode: ThemeMode = ThemeMode.LIGHT, black: Boolean = false, font: Float = 1f) = shot(name, mode, black, font) { ExerciseList(tue, null, {}) { } }
    @Test fun exercises() = list("exercises")
    @Test fun exercisesBlack() = list("exercises_black", ThemeMode.DARK, true)
    @Test fun exercisesFont20() = list("exercises_f200", font = 2f)
    @Test fun exercisePage() = shot("exercise_bench") { still { ExerciseContent(Library["barbell_bench_press"], tue, {}, {}, {}, {}) } }
    @Test fun exercisePageFont20() = shot("exercise_f200", font = 2f) { still { ExerciseContent(Library["squat"], tue, {}, {}, {}, {}) } }

    @Test fun progress() = shot("progress") { ProgressContent(tue, {}, {}, {}, {}) }
    @Test fun progressBlack() = shot("progress_black", ThemeMode.DARK, true) { ProgressContent(tue, {}, {}, {}, {}) }
    @Test fun progressFont20() = shot("progress_f200", font = 2f) { ProgressContent(tue, {}, {}, {}, {}) }
    @Test fun strength() = shot("strength") { StrengthContent(tue, Library["squat"], {}, {}) }
    @Test fun strengthDark() = shot("strength_dark", ThemeMode.DARK) { StrengthContent(tue, Library["squat"], {}, {}) }
    @Test fun calendar() = shot("calendar") { CalendarContent(tue, {}, {}) }
    @Test fun calendarBlack() = shot("calendar_black", ThemeMode.DARK, true) { CalendarContent(tue, {}, {}) }

    private val linked = DeviceState("content://x", true, true, 1_798_000_000_000, 1_798_000_000_000)
    @Test fun backup() = shot("backup") { BackupContent(linked, false, {}, {}, {}, {}, {}, {}, {}, {}) }
    @Test fun backupOff() = shot("backup_off") { BackupContent(DeviceState(), false, {}, {}, {}, {}, {}, {}, {}, {}) }
    @Test fun backupFont20() = shot("backup_f200", font = 2f) { BackupContent(linked, false, {}, {}, {}, {}, {}, {}, {}, {}) }

    @Test fun finish() = shot("finish") {
        val items = Library.plan.getValue(5).mapIndexed { i, id -> WorkoutItem(i + 1L, 99, id, i, 3, Library[id].min, Library[id].max, 0) }
        val sets = items.flatMapIndexed { i, it -> (1..3).map { n -> SetLog(i * 10L + n, 99, it.id, it.exerciseId, n, Library[it.exerciseId].startWeight + 15, 9 - i % 3 + n % 2, 0) } }
        FinishContent(data(monday + 4), Live(Active(99, cardioDoneMs = 600_000), Workout(99, monday + 4, 5, "Shoulders and arms", 0), items, sets), 58 * 60_000L) {}
    }

    @Config(qualifiers = "w1280dp-h800dp-xhdpi")
    @Test fun todayTablet() = shot("today_tablet") { TodayContent(tue, null, TodayActions()) }
}
