package com.sushant.gymone.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.gymone.R
import com.sushant.gymone.data.DayPlan
import com.sushant.gymone.data.Exercise
import com.sushant.gymone.data.Kind
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Logic
import com.sushant.gymone.data.PlannedExercise
import com.sushant.gymone.data.Session
import com.sushant.gymone.data.Settings
import com.sushant.gymone.data.Workout
import com.sushant.gymone.data.WorkoutStatus
import com.sushant.gymone.ui.AppVm
import com.sushant.gymone.ui.GymData
import com.sushant.gymone.ui.Live
import com.sushant.gymone.ui.LocalNav
import com.sushant.gymone.ui.LocalSnack
import com.sushant.gymone.ui.WhiteBarIcons
import com.sushant.gymone.ui.components.AppCard
import com.sushant.gymone.ui.components.BigButton
import com.sushant.gymone.ui.components.Btn
import com.sushant.gymone.ui.components.EndText
import com.sushant.gymone.ui.components.GroupColumn
import com.sushant.gymone.ui.components.GroupRow
import com.sushant.gymone.ui.components.Models
import com.sushant.gymone.ui.components.NumberDialog
import com.sushant.gymone.ui.components.RoundButton
import com.sushant.gymone.ui.components.Sheet
import com.sushant.gymone.ui.components.Stepper
import com.sushant.gymone.ui.components.rememberFlower
import com.sushant.gymone.ui.components.rememberHaptics
import com.sushant.gymone.ui.go
import com.sushant.gymone.ui.tab
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.HeroShapes
import com.sushant.gymone.ui.theme.LocalAppColors
import com.sushant.gymone.ui.theme.LocalSpacing
import com.sushant.gymone.ui.theme.capped
import java.util.Locale



/** What the Today screen can do; plain functions so the screen can be drawn in tests without a phone. */
class TodayActions(
    val start: () -> Unit = {}, val settings: () -> Unit = {}, val week: () -> Unit = {}, val changePlan: () -> Unit = {},
    val swap: (String, String) -> Unit = { _, _ -> }, val keep: (String) -> Unit = {}, val noGym: (Boolean) -> Unit = {},
    val open: (String) -> Unit = {}, val addWeight: () -> Unit = {}, val seeWorkout: (Long) -> Unit = {},
)

@Composable
fun TodayScreen(vm: AppVm) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val data by vm.data.collectAsStateWithLifecycle()
    val box by vm.live.collectAsStateWithLifecycle()
    var weight by rememberSaveable { mutableStateOf(false) }
    WhiteBarIcons()
    val d = data
    val l = box
    if (d == null || l == null) {
        Box(Modifier.fillMaxWidth().height(Dimens.todayHero).background(LocalAppColors.current.hero, HeroShapes.today))
        return
    }
    val day = d.day(d.today).planDay
    TodayContent(
        d, l.live,
        TodayActions(
            start = { vm.start { nav.go("workout") } }, settings = { nav.go("settings") },
            week = { vm.ackWeek() }, changePlan = { vm.ackWeek(); nav.tab("plan") },
            swap = { a, b ->
                vm.swapPlan(day, a, b)
                snack.show("${Library[b].name} is in your plan now", "Undo") { vm.swapPlan(day, b, a) }
            },
            keep = { vm.keepStuck(it) }, noGym = { vm.noGym(it) }, open = { nav.go("exercise/$it") },
            addWeight = { weight = true }, seeWorkout = { nav.go("edit/$it") },
        ),
    )
    if (weight) WeightSheet(d, onClose = { weight = false }) { vm.addWeight(it) }
    val missed = if (l.live != null || d.settings.firstDay == 0L) null else Logic.missedYesterday(d.workouts, d.overrides, d.trainingDays, d.today, d.settings.firstDay)
    if (missed != null) MissedSheet(d, missed, onDo = { vm.missedDo(missed) }, onSkip = { vm.missedSkip(missed) })
}

@Composable
private fun MissedSheet(d: GymData, missed: Int, onDo: () -> Unit, onSkip: () -> Unit) {
    val sp = LocalSpacing.current
    val was = Library.title(missed, true)
    val own = d.day(d.today).planDay
    val rest = own !in d.trainingDays
    val now = Library.title(own, !rest)
    // closing it without choosing moves on with today's plan
    Sheet(onSkip, "You missed $was yesterday", if (rest) "Do it today, or rest as planned?" else "Do it today, or move on to $now?", "missed_sheet") {
        BigButton(if (rest) "Do $was today" else "Do $was today, $now tomorrow", onDo, Modifier.fillMaxWidth().testTag("missed_do"))
        Spacer(Modifier.height(sp.s))
        BigButton(if (rest) "Skip $was, rest today" else "Skip $was, do $now today", onSkip, Modifier.fillMaxWidth().testTag("missed_skip"), Btn.TONAL)
    }
}

@Composable
fun TodayContent(d: GymData, live: Live?, on: TodayActions) {
    val sp = LocalSpacing.current
    val c = LocalAppColors.current
    val dp = d.day(d.today)
    val list = d.planned(dp)
    val rest = list.isEmpty()
    val doneToday = d.finished.lastOrNull { it.date == d.today && it.status != WorkoutStatus.MISSED }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("today_list")) {
            TodayHero(d, dp, list, live, doneToday, on)
            Column(Modifier.padding(horizontal = sp.screen).padding(bottom = sp.xl)) {
                if (rest) RestCards(d, on) else TrainingCards(d, dp, list, live != null || doneToday != null, on)
            }
        }
        // white status bar icons stay readable while the list scrolls under them
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(c.hero))
    }
}

private fun figure(list: List<PlannedExercise>): Int = if (list.isEmpty()) R.drawable.body_rest else Models.body(list.first().exerciseId)

@Composable
private fun TodayHero(d: GymData, dp: DayPlan, list: List<PlannedExercise>, live: Live?, done: Workout?, on: TodayActions) {
    val sp = LocalSpacing.current
    val c = LocalAppColors.current
    val title = Library.title(dp.planDay, list.isNotEmpty())
    val flower = rememberFlower()
    val art = figure(list)
    Box(Modifier.fillMaxWidth().clip(HeroShapes.today).background(c.hero)) {
        Box(Modifier.matchParentSize(), contentAlignment = Alignment.BottomEnd) {
            Box(Modifier.requiredSize(Dimens.todayFigure).offset(x = sp.huge, y = sp.xxxl).clip(flower).background(c.heroShape))
            val legs = art == R.drawable.body_legs_hero
            Image(
                painterResource(art), null,
                Modifier.height(if (legs) Dimens.todayHero else Dimens.todayFigure).offset(x = if (legs) Dimens.zero else sp.xxxl, y = if (legs) Dimens.zero else sp.xxxl),
                contentScale = ContentScale.FillHeight,
            )
        }
        Column(Modifier.heightIn(min = Dimens.todayHero).statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = sp.gutter, end = sp.s, top = sp.s), verticalAlignment = Alignment.CenterVertically) {
                Text("Today", style = MaterialTheme.typography.titleLarge, color = c.onHero, modifier = Modifier.weight(1f))
                RoundButton(R.drawable.ic_settings, "Settings", "open_settings", bg = if (art == R.drawable.body_legs_hero) c.hero else MaterialTheme.colorScheme.scrim.copy(alpha = 0f), onClick = on.settings)
            }
            Column(Modifier.padding(horizontal = sp.gutter, vertical = sp.s)) {
                val longest = title.split(' ').maxOf { it.length }
                val type = MaterialTheme.typography
                val style = if (longest <= SHORT_WORD) type.displayLarge else if (longest <= MIDDLE_WORD) type.displayMedium else type.headlineLarge
                Text(title, style = style.capped(), color = c.onHero, modifier = Modifier.widthIn(max = Dimens.todayTextWidth + sp.xxl).semantics { heading() }.testTag("today_title"))
                Spacer(Modifier.height(sp.s))
                val about = if (list.isEmpty()) "Muscles grow today. Your streak is safe." else Library.muscles(list.map { it.exerciseId })
                Text(about, style = MaterialTheme.typography.bodyLarge, color = c.onHero, modifier = Modifier.width(Dimens.todayTextWidth))
                if (list.isNotEmpty()) {
                    Spacer(Modifier.height(sp.s))
                    Text(
                        "${count(list.size)}\n${Logic.minutes(list.sumOf { it.sets })} min" + if (dp.noGym) "\nNo gym needed" else "",
                        style = MaterialTheme.typography.bodyLarge, color = c.onHero,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (list.isNotEmpty() || live != null) {
                val m = Modifier.padding(start = sp.gutter, bottom = sp.xl, top = sp.s).widthIn(min = Dimens.startWidth)
                when {
                    live != null -> BigButton("Continue", on.start, m.testTag("start"), Btn.ICE, R.drawable.ic_play_arrow_filled, Dimens.startButton, style = MaterialTheme.typography.titleLarge)
                    done != null -> BigButton("Done today", { on.seeWorkout(done.id) }, m.testTag("done_today"), Btn.GRAPHITE, R.drawable.ic_check, Dimens.buttonBig)
                    else -> BigButton("Start", on.start, m.testTag("start"), Btn.ICE, R.drawable.ic_play_arrow_filled, Dimens.startButton, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}

private const val SHORT_WORD = 4
private const val MIDDLE_WORD = 6
fun count(n: Int) = if (n == 1) "1 exercise" else "$n exercises"

@Composable
private fun TrainingCards(d: GymData, dp: DayPlan, list: List<PlannedExercise>, started: Boolean, on: TodayActions) {
    val sp = LocalSpacing.current
    val monday = Logic.monday(d.today)
    val stuck = if (started || dp.noGym) null else stuckExercise(d, list)
    Spacer(Modifier.height(sp.m))
    if (!started && d.settings.firstDay in 1 until monday && d.settings.weekAck < monday) {
        val last = monday - DAYS
        val did = d.finished.filter { it.date in last until monday && it.status != WorkoutStatus.MISSED }.map { it.date }.toSet().size
        AskCard("Same plan this week?", "Last week: $did of ${d.trainingDays.size} workouts done", "Continue", "Change", "week", on.week, on.changePlan)
    } else if (stuck != null) {
        val to = Library[stuck].swaps.first { s -> list.none { it.exerciseId == s } }
        AskCard("${Library[stuck].name}: no gain in 3 weeks", "Try ${Library[to].name.lowercase()} for a while?", "Swap it", "Keep it", "stuck", { on.swap(stuck, to) }, { on.keep(stuck) })
    }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        Text("Exercises", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = sp.xs).semantics { heading() })
        if (!started) TextButton({ on.noGym(!dp.noGym) }, Modifier.testTag("no_gym")) { Text(if (dp.noGym) "Back to gym plan" else "No gym today") } else Spacer(Modifier.height(Dimens.touchTarget))
    }
    GroupColumn {
        list.forEachIndexed { i, p ->
            val ex = Library[p.exerciseId]
            val last = d.last(ex.id)
            GroupRow(
                i, list.size, ex.name, "${Logic.setsText(p.sets)}, ${Logic.repsText(ex.kind, p.repsMin, p.repsMax)}", Modifier.testTag("today_row_$i"), onClick = { on.open(ex.id) }, stack = true,
                trailing = if (last == null) null else { { EndText("Last " + lastText(ex, last)) } },
            )
        }
    }
}

private const val DAYS = 7L
private const val KEEP_DAYS = 21L

private fun lastText(ex: Exercise, s: Session) = when (ex.kind) { Kind.WEIGHT -> Logic.kg(s.topWeight); Kind.REPS -> "${s.topReps} reps"; Kind.TIME -> "${s.topReps} s" }

private fun stuckExercise(d: GymData, list: List<PlannedExercise>): String? = list.map { it.exerciseId }.firstOrNull { id ->
    val kept = d.settings.stuckKept.firstOrNull { it.startsWith("$id@") }?.substringAfter('@')?.toLongOrNull() ?: 0
    d.today - kept >= KEEP_DAYS && Library[id].swaps.any { s -> list.none { it.exerciseId == s } } && Logic.isStuck(d.sessions(id), d.today)
}

@Composable
private fun AskCard(title: String, body: String, yes: String, no: String, tag: String, onYes: () -> Unit, onNo: () -> Unit) {
    val sp = LocalSpacing.current
    AppCard(Modifier.testTag("card_$tag")) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(sp.m))
        Row(horizontalArrangement = Arrangement.spacedBy(sp.s)) {
            BigButton(yes, onYes, Modifier.weight(1f).testTag("${tag}_yes"), Btn.TONAL, height = Dimens.touchTarget)
            BigButton(no, onNo, Modifier.weight(1f).testTag("${tag}_no"), Btn.OUTLINE, height = Dimens.touchTarget)
        }
    }
    Spacer(Modifier.height(sp.s))
}

@Composable
private fun RestCards(d: GymData, on: TodayActions) {
    val sp = LocalSpacing.current
    Column(Modifier.padding(top = sp.m), verticalArrangement = Arrangement.spacedBy(sp.s)) {
        AppCard {
            Text("Weekly bodyweight", style = MaterialTheme.typography.titleMedium)
            val w = d.weights.lastOrNull()
            Text(
                when { w == null -> "Nothing saved yet"; w.date == d.today -> "Today: ${Logic.kg(w.kg)}"; else -> "Last time: ${Logic.kg(w.kg)}" },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(sp.m))
            BigButton("Add weight", on.addWeight, Modifier.fillMaxWidth().testTag("add_weight"), Btn.TONAL, R.drawable.ic_add, Dimens.touchTarget)
        }
        val t = d.day(d.today + 1)
        val next = d.planned(t, d.today + 1)
        AppCard {
            Text("Tomorrow: ${Library.title(t.planDay, next.isNotEmpty())}", style = MaterialTheme.typography.titleMedium)
            Text(
                if (next.isEmpty()) "Another rest day" else "${count(next.size)}, ${Logic.minutes(next.sumOf { it.sets })} min",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val WEIGHT_STEP = 0.1
private const val MIN_KG = 30.0
private const val MAX_KG = 200.0
private const val START_KG = 70.0

@Composable
fun WeightSheet(d: GymData, onClose: () -> Unit, onSave: (Double) -> Unit) {
    val sp = LocalSpacing.current
    val h = rememberHaptics()
    val last = d.weights.lastOrNull()
    var kg by rememberSaveable { mutableStateOf(last?.kg ?: START_KG) }
    var type by rememberSaveable { mutableStateOf(false) }
    Sheet(onClose, "Bodyweight today", last?.let { "Last time: ${oneDecimal(it.kg)} kg" }, "weight_sheet") {
        Stepper(oneDecimal(kg), "kg", "weight", { kg = tenth(kg - WEIGHT_STEP) }, { kg = tenth(kg + WEIGHT_STEP) }, { type = true })
        Spacer(Modifier.height(sp.l))
        BigButton("Save", { h.confirm(); onSave(kg); onClose() }, Modifier.fillMaxWidth().testTag("weight_save"))
    }
    if (type) NumberDialog("Bodyweight in kg", kg, MIN_KG..MAX_KG, true, { type = false }) { kg = tenth(it) }
}

fun oneDecimal(v: Double): String = String.format(Locale.ENGLISH, "%.1f", v)
fun tenth(v: Double): Double = (Math.round(v * 10) / 10.0).coerceIn(MIN_KG, MAX_KG)
