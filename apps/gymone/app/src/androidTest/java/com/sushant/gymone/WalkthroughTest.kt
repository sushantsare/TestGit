package com.sushant.gymone

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import com.sushant.gymone.data.AppClock
import com.sushant.gymone.data.DemoData
import com.sushant.gymone.data.DeviceState
import com.sushant.gymone.data.Logic
import com.sushant.gymone.data.Settings
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.gymone.data.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Clicks through every screen like a person and saves screenshots to Pictures/AppShots; problems are collected and fail the test at the end. */
@org.junit.FixMethodOrder(org.junit.runners.MethodSorters.NAME_ASCENDING)
@RunWith(AndroidJUnit4::class)
class WalkthroughTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<App>()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val problems = mutableListOf<String>()

    private fun log(m: String) = Log.i("Walk", m)
    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun problem(what: String) { problems += what; log("PROBLEM $what"); shot("PROBLEM_" + what.replace(Regex("[^A-Za-z0-9_]"), "_").take(40)) }
    private fun waitTag(tag: String, ms: Long = 8_000): Boolean =
        runCatching { compose.waitUntil(ms) { has(tag) } }.isSuccess.also { if (!it) problem("missing $tag") }
    private fun click(tag: String) {
        if (!waitTag(tag)) return
        runCatching { compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().also { n -> runCatching { n.performScrollTo() } }.performClick() }
            .onFailure { problem("click $tag: ${it.message?.take(60)}") }
        compose.waitForIdle()
    }
    private fun settle() { compose.waitForIdle(); Thread.sleep(900); compose.waitForIdle() }
    private fun back() { inst.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK); settle() }
    private fun shell(cmd: String) { inst.uiAutomation.executeShellCommand(cmd).close(); Thread.sleep(600) }

    private var shots = 0
    private fun shot(name: String) {
        runCatching {
            Thread.sleep(400)
            val bmp = inst.uiAutomation.takeScreenshot() ?: return
            val v = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "%03d_%s.png".format(++shots, name))
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AppShots")
            }
            val r = app.contentResolver
            val uri = r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return
            r.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            log("shot $name")
        }
    }

    private fun open(route: String) {
        scenario.onActivity { a -> a.startActivity(Intent(a, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
        settle()
    }

    @get:Rule val notifications: androidx.test.rule.GrantPermissionRule =
        if (android.os.Build.VERSION.SDK_INT >= 33) androidx.test.rule.GrantPermissionRule.grant(android.Manifest.permission.POST_NOTIFICATIONS) else androidx.test.rule.GrantPermissionRule.grant()

    @After fun restore() {
        shell("settings put system font_scale 1.0")
        AppClock.dayShift = 0
    }

    private fun set(f: (Settings) -> Settings) = runBlocking { app.settings.update(f) }
    private fun check(ok: Boolean, what: String) { if (!ok) problem(what) }
    private fun type(tag: String, text: String) { if (waitTag(tag)) compose.onNodeWithTag(tag).performTextReplacement(text) }
    /** Moves the app's calendar to the next [weekday] (1–7), at least [ahead] days from today. */
    private fun jump(weekday: Int, ahead: Int = 0) {
        AppClock.dayShift = 0
        var s = ahead.toLong()
        while (Logic.weekday(AppClock.today() + s) != weekday) s++
        AppClock.dayShift = s
        scenario.recreate(); settle(); open("today")
    }
    private fun reset(demo: Int) = runBlocking {
        AppClock.dayShift = 0
        app.settings.setActive(null)
        app.db.clearAllTables()
        app.settings.updateDevice { DeviceState() }
        app.settings.update { Settings(theme = ThemeMode.LIGHT) }
        app.repo.seedPlan()
        if (demo > 0) { DemoData.fill(app, demo); app.settings.update { it.copy(setupDone = true) } }
    }

    @Test fun a_firstLaunchAndFirstWorkout() {
        reset(0)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        if (has("intro")) shot("intro")
        waitTag("step_count", 12_000); settle(); shot("setup_1")
        click("setup_weight_plus"); click("setup_goal_value"); type("number_field", "78"); shot("setup_1_type"); click("number_save"); settle()
        click("setup_next"); settle(); shot("setup_2")
        click("setup_next"); settle(); shot("setup_3")
        click("setup_time"); settle(); shot("setup_3_time"); click("time_save"); settle()
        click("setup_next"); settle(); shot("setup_4")
        click("setup_back"); settle(); check(has("setup_remind"), "Back in the guide"); click("setup_next"); settle()
        click("setup_next"); settle(); shot("setup_5")
        click("setup_next"); settle(); waitTag("today_title"); shot("today_first")
        val s = runBlocking { app.settings.now() }
        check(s.setupDone && s.goalKg == 78.0 && s.reminderOn && s.easeUntil > s.firstDay, "setup choices saved: $s")
        click("tab_plan"); settle(); waitTag("ease_card"); shot("plan_first")
        click("tab_exercises"); settle(); click("tab_progress"); settle(); shot("progress_first")
        click("open_calendar"); settle(); shot("calendar_first"); back()

        jump(5) // Friday: shoulders and arms, ends with the straight-bar pushdown film
        shot("today_friday"); click("start"); settle(); waitTag("warm_time"); Thread.sleep(1500); shot("warmup")
        click("warm_pause"); settle(); shot("warmup_paused"); click("warm_skip"); settle()
        waitTag("exercise_name_0"); shot("workout_first_time")
        click("kg_plus"); click("reps_minus"); click("tips"); settle(); shot("workout_tips"); back()
        click("set_done"); settle(); waitTag("rest_panel"); shot("rest")
        click("rest_plus"); click("undo_set"); settle(); check(has("set_done"), "undo brings the set back")
        click("set_done"); settle(); click("skip_rest"); settle(); shot("workout_set2")
        click("set_done"); settle(); shot("rest_next_exercise"); click("skip_rest"); settle(); Thread.sleep(800)
        waitTag("exercise_name_1"); shot("workout_second")
        click("swap"); settle(); shot("workout_swap"); click("swap_1"); settle(); click("swap_today"); settle(); shot("workout_swapped")
        click("workout_close"); settle(); shot("leave_unfinished"); click("leave_back"); settle()
        // leave the app and come back: the same workout, the same page
        scenario.recreate(); settle(); check(has("exercise_name_1"), "resumes on the same exercise")
        runBlocking { app.settings.changeActive { it.copy(page = 6) } }
        back(); settle(); if (has("leave_sheet")) back()
        scenario.close(); scenario = ActivityScenario.launch(MainActivity::class.java); settle(); shot("today_continue")
        click("start"); settle(); Thread.sleep(1500); shot("workout_pushdown_film")
        if (waitTag("model")) compose.onAllNodesWithTag("model").onFirst().performClick()
        settle(); Thread.sleep(1200); waitTag("full_model"); shot("model_full")
        click("model_speed"); click("model_play"); settle(); shot("model_full_paused"); click("full_close"); settle()
        listOf(1, 2).forEach { _ -> click("set_done"); settle(); click("skip_rest"); settle() }
        Thread.sleep(800)
        // everything else done by the database, then cardio and the result
        runBlocking {
            val id = app.settings.active.first()!!.workoutId
            app.repo.dao.items(id).forEach { i -> val n = app.repo.dao.sets(id).count { it.itemId == i.id }; (n + 1..i.sets).forEach { app.repo.logSet(i, it, 20.0, 10) } }
            app.settings.changeActive { it.copy(restEnds = 0, page = 7) }
        }
        scenario.recreate(); settle()
        if (!has("cardio_run")) problem("cardio page after the last exercise")
        shot("cardio"); click("cardio_run"); Thread.sleep(2500); settle(); shot("cardio_running"); click("cardio_run"); settle()
        click("finish_workout"); settle(); waitTag("finish_total"); shot("finish_first")
        click("save_workout"); settle(); waitTag("done_today"); shot("today_done")
        check(runBlocking { app.settings.active.first() } == null, "workout closed")
        click("done_today"); settle(); shot("edit_from_today")
        assertTrue("Walkthrough problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    @Test fun b_everyScreenWithHistory() {
        reset(6)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitTag("today_title"); jump(1, 1)
        waitTag("card_week"); shot("today_monday"); click("week_yes"); settle()
        if (waitTag("card_stuck")) { shot("today_stuck"); click("stuck_yes"); settle(); shot("today_swapped") }
        check(runBlocking { app.repo.dao.planNow().none { it.day == 1 && it.exerciseId == "barbell_bench_press" } }, "swap changed the plan")
        runCatching { compose.onNodeWithText("Undo").performClick() }.onFailure { problem("no Undo after a swap") }
        settle(); check(runBlocking { app.repo.dao.planNow().any { it.day == 1 && it.exerciseId == "barbell_bench_press" } }, "Undo put bench press back")
        click("stuck_no"); settle(); check(!has("card_stuck"), "Keep it hides the card")
        click("no_gym"); settle(); shot("today_no_gym"); click("start"); settle(); click("warm_skip"); settle(); shot("workout_reps_only")
        click("workout_close"); settle(); shot("leave_empty"); click("leave_stop"); settle()
        click("no_gym"); settle()
        jump(7, 1); shot("today_rest"); click("add_weight"); settle(); click("weight_plus"); shot("weight_sheet"); click("weight_save"); settle()
        // yesterday missed
        jump(4, 2); if (waitTag("missed_sheet")) { shot("today_missed"); click("missed_do"); settle(); shot("today_missed_done") }
        AppClock.dayShift = 0; scenario.recreate(); settle()

        click("tab_plan"); settle(); click("plan_day_3"); settle(); shot("plan")
        compose.onNodeWithTag("plan_list").performTouchInput { down(topCenter.copy(y = 60f)); advanceEventTime(900); repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(0f, 25f)); advanceEventTime(30) } }
        shot("plan_dragging"); compose.onNodeWithTag("plan_list").performTouchInput { up() }; settle()
        check(runBlocking { app.repo.dao.planNow().filter { it.day == 3 }.minByOrNull { it.pos }?.exerciseId } != "squat", "dragging moves a row")
        click("plan_row_2"); settle(); click("sets_plus"); click("reps_plus"); click("rest_plus"); shot("plan_edit"); click("plan_save"); settle()
        click("plan_row_2"); settle(); click("plan_remove"); settle(); shot("plan_removed")
        // his rule: a snackbar swipes away and its action does not run
        if (waitTag("snackbar")) { compose.onNodeWithTag("snackbar").performTouchInput { swipeRight() }; settle(); check(!has("snackbar"), "snackbar swipes away") }
        check(runBlocking { app.repo.dao.planNow().count { it.day == 3 } } == 5, "swiping did not undo")
        click("plan_add"); settle(); shot("pick"); compose.onNodeWithTag("exercise_list").performScrollToNode(androidx.compose.ui.test.hasTestTag("ex_glute_bridge")); settle(); click("pick_glute_bridge"); settle(); check(runBlocking { app.repo.dao.planNow().count { it.day == 3 } } == 6, "Add exercise adds it"); back()

        click("tab_exercises"); settle(); shot("exercises"); click("part_legs"); settle(); shot("exercises_legs"); click("part_all")
        click("search_field"); type("search_field", "curl"); settle(); shot("search"); type("search_field", "zzz"); settle(); shot("search_empty"); click("search_back"); settle()
        click("open_filter"); settle(); click("equip_none"); settle(); shot("filter"); click("filter_apply"); settle(); shot("exercises_filtered"); click("filter_clear_line"); settle()
        open("exercise/straight_bar_pushdown"); Thread.sleep(1500); shot("exercise_film")
        fun at() = compose.onNodeWithTag("model_slider").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo].current
        val seen = (1..6).map { Thread.sleep(300); compose.mainClock.advanceTimeBy(100); compose.waitForIdle(); at() }.toSet(); check(seen.size >= 3, "the slider follows the film: $seen"); click("favourite"); click("add_day_1"); settle(); shot("exercise_added")
        check(runBlocking { app.repo.dao.planNow().any { it.day == 1 && it.exerciseId == "straight_bar_pushdown" } }, "Add to day saves")
        click("model_play"); settle(); click("open_strength"); settle(); shot("strength_from_exercise"); back(); back()
        listOf("barbell_bench_press", "squat", "lat_pulldown", "hip_thrust", "pull_up", "seated_cable_row", "walking_lunge", "plank").forEach { open("exercise/$it"); Thread.sleep(1500); shot("film_$it"); if (it != "plank") back() }
        compose.onNodeWithTag("model").performClick(); settle(); Thread.sleep(1200); waitTag("full_model"); shot("film_full_plank"); back(); check(!has("full_model"), "Back closes full screen"); back()

        click("tab_progress"); settle(); shot("progress")
        compose.onNodeWithTag("progress_list").performTouchInput { swipeUp() }; settle(); shot("progress_scrolled")
        click("add_size"); settle(); click("arm_plus"); shot("size_sheet"); click("size_save"); settle()
        click("strength_0"); settle(); shot("strength"); click("range_2"); settle(); shot("strength_all"); back()
        click("open_calendar"); settle(); shot("calendar"); click("month_back"); settle(); shot("calendar_before"); click("month_next"); settle()
        click("edit_workout"); settle(); shot("edit")
        val set = runBlocking { app.repo.dao.allSets().last() }
        click("edit_reps_${set.id}"); settle(); type("number_field", "0"); click("number_save"); settle(); shot("edit_wrong_number")
        type("number_field", "9"); click("number_save"); settle(); back(); shot("edit_discard"); click("confirm_no"); settle(); click("edit_save"); settle()
        check(runBlocking { app.repo.dao.allSets().first { it.id == set.id }.reps } == 9, "edited reps saved"); back()

        open("today"); click("open_settings"); settle(); shot("settings")
        click("set_rest"); settle(); shot("settings_rest"); click("rest_save"); settle()
        click("set_reminder"); settle(); shot("settings_time"); back(); settle()
        click("open_backup"); settle(); shot("backup"); click("backup_phone"); settle(); back()
        click("open_about"); settle(); shot("about"); click("about_licences"); settle(); shot("licences"); back()
        repeat(5) { click("about_version") }; settle(); if (waitTag("diag_export")) shot("diagnostics"); back(); back()
        click("set_theme"); settle(); shot("settings_theme"); click("theme_2"); settle(); shot("settings_dark"); click("pure_black"); settle(); shot("settings_black"); back()
        assertTrue("Walkthrough problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    private val routes = listOf("today", "plan", "exercises", "progress", "settings", "backup", "about", "calendar", "strength/squat", "exercise/straight_bar_pushdown", "pick/2")

    @Test fun c_darkBlackAndLargeFonts() {
        reset(6)
        scenario = ActivityScenario.launch(MainActivity::class.java); settle()
        jump(5, 1)
        fun all(name: String) { routes.forEach { open(it); shot("${name}_${it.replace('/', '_')}") } }
        set { it.copy(theme = ThemeMode.DARK) }; all("dark")
        set { it.copy(pureBlack = true) }; all("black"); workout("black")
        set { it.copy(theme = ThemeMode.LIGHT, pureBlack = false) }
        listOf("1.4", "2.0").forEach { f ->
            shell("settings put system font_scale $f"); scenario.recreate(); settle()
            all("font$f"); workout("font$f")
        }
        shell("settings put system font_scale 1.0")
        assertTrue("Walkthrough problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    private fun workout(name: String) {
        open("today"); click("start"); settle(); shot("${name}_warmup"); click("warm_skip"); settle(); shot("${name}_workout")
        click("set_done"); settle(); shot("${name}_rest"); click("skip_rest"); settle()
        click("workout_close"); settle(); shot("${name}_leave"); click("leave_partial"); settle(); shot("${name}_finish"); back()
        runBlocking { app.repo.discardActive() }; settle()
    }
}
