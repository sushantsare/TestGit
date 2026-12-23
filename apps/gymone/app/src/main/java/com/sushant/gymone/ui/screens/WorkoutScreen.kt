@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.gymone.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.gymone.R
import com.sushant.gymone.data.AppClock
import com.sushant.gymone.data.Exercise
import com.sushant.gymone.data.HistoryRow
import com.sushant.gymone.data.Kind
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Logic
import com.sushant.gymone.data.Part
import com.sushant.gymone.data.Session
import com.sushant.gymone.data.SetLog
import com.sushant.gymone.data.WarmMove
import com.sushant.gymone.data.WorkoutItem
import com.sushant.gymone.data.WorkoutStatus
import com.sushant.gymone.ui.AppVm
import com.sushant.gymone.ui.GymData
import com.sushant.gymone.ui.Live
import com.sushant.gymone.ui.LocalNav
import com.sushant.gymone.ui.WhiteBarIcons
import com.sushant.gymone.ui.components.BigButton
import com.sushant.gymone.ui.components.Btn
import com.sushant.gymone.ui.components.GroupColumn
import com.sushant.gymone.ui.components.GroupRow
import com.sushant.gymone.ui.components.ModelSlider
import com.sushant.gymone.ui.components.ModelState
import com.sushant.gymone.ui.components.ModelView
import com.sushant.gymone.ui.components.Models
import com.sushant.gymone.ui.components.Muscle
import com.sushant.gymone.ui.components.NumberDialog
import com.sushant.gymone.ui.components.RoundButton
import com.sushant.gymone.ui.components.Sheet
import com.sushant.gymone.ui.components.Stepper
import com.sushant.gymone.ui.components.rememberFlower
import com.sushant.gymone.ui.components.rememberHaptics
import com.sushant.gymone.ui.components.rememberModelState
import com.sushant.gymone.ui.go
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.HeroShapes
import com.sushant.gymone.ui.theme.LocalAppColors
import com.sushant.gymone.ui.theme.LocalSpacing
import com.sushant.gymone.ui.theme.capped
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch




private const val WARM_MS = 300_000L
private const val CARDIO_MIN = 10
private const val MAX_WEIGHT = 500.0
private const val MAX_REPS = 200.0
private const val MAX_SECONDS = 1200.0
private const val SEC = 1000L
private const val TWO_PANE = 700
const val GONE_MS = 600L

/** The whole workout: warm-up, one page per exercise, cardio. Swipe between them; every change is saved at once. */
@Composable
fun WorkoutScreen(vm: AppVm) {
    val nav = LocalNav.current
    val data by vm.data.collectAsStateWithLifecycle()
    val box by vm.live.collectAsStateWithLifecycle()
    val c = LocalAppColors.current
    WhiteBarIcons()
    val d = data
    val l = box?.live
    var leaving by remember { mutableStateOf(false) }
    if (box != null && l == null && !leaving) LaunchedEffect(Unit) { delay(GONE_MS); nav.popBackStack("today", inclusive = false) }
    if (d == null || l == null || l.items.isEmpty()) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { Box(Modifier.fillMaxWidth().height(Dimens.workoutHeroMax).background(c.hero, HeroShapes.workout)) }
        return
    }
    if (d.settings.keepScreenOn) KeepScreenOn()

    val scope = rememberCoroutineScope()
    val pages = l.items.size + 2
    val pager = rememberPagerState(initialPage = l.active.page.coerceIn(0, pages - 1)) { pages }
    var full by rememberSaveable { mutableStateOf<String?>(null) }
    var leave by rememberSaveable { mutableStateOf(false) }
    fun to(p: Int) { scope.launch { pager.animateScrollToPage(p.coerceIn(0, pages - 1)) } }

    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { p -> vm.page(p) }
    }
    // a swap can add a page behind the current one
    LaunchedEffect(l.items.size) { if (l.active.page != pager.currentPage && l.active.page < pages) pager.scrollToPage(l.active.page) }
    // when a rest ends and this exercise is complete, move on by itself
    val item = l.items.getOrNull(pager.settledPage - 1)
    val complete = item != null && l.done(item)
    var wasOpen by remember(pager.settledPage) { mutableStateOf(!complete) }
    LaunchedEffect(complete, l.active.restEnds, pager.settledPage) {
        if (!complete) wasOpen = true
        if (complete && wasOpen && l.active.restEnds == 0L) {
            wasOpen = false
            val next = l.items.indexOfFirst { !l.done(it) && it.pos > (item?.pos ?: 0) }.takeIf { it >= 0 } ?: l.items.indexOfFirst { !l.done(it) }
            pager.animateScrollToPage(if (next >= 0) next + 1 else l.cardioPage)
        }
    }

    BackHandler(enabled = full == null) { leave = true }
    val cardio = pager.currentPage == l.cardioPage
    WhiteBarIcons(status = false, nav = cardio)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        HorizontalPager(pager, Modifier.fillMaxSize().testTag("workout_pager"), key = { it }) { p ->
            val here = p == pager.settledPage && full == null
            when (p) {
                0 -> WarmPage(vm, l, d, here, onModel = { full = it }, onOver = { to(1) })
                l.cardioPage -> CardioPage(vm, l, onFinish = { if (l.open.isEmpty()) nav.go("finish") else leave = true })
                else -> l.items.getOrNull(p - 1)?.let { i -> ExercisePage(vm, l, d, i, here, onModel = { full = i.exerciseId }, onNext = { to(p + 1) }) }
            }
        }
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = LocalSpacing.current.s, end = LocalSpacing.current.gutter, top = LocalSpacing.current.xs), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ leave = true }, Modifier.testTag("workout_close")) { Icon(painterResource(R.drawable.ic_close), "Close workout", tint = c.onHero) }
            // on a tablet the right half is light, so the time stays beside the close button
            if (cardio || LocalConfiguration.current.screenWidthDp < TWO_PANE) Spacer(Modifier.weight(1f))
            Elapsed(vm, l.workout.startedAt)
        }
        val f = full
        if (f != null) {
            BackHandler { full = null }
            FullModel(f) { full = null }
        }
    }
    if (leave) {
        LeaveSheet(
            l, onClose = { leave = false },
            onPartial = { leave = false; nav.go("finish") },
            onMissed = { leave = false; leaving = true; vm.finish(WorkoutStatus.MISSED) { nav.popBackStack("today", inclusive = false) } },
            onStop = { leave = false; leaving = true; vm.discard { nav.popBackStack("today", inclusive = false) } },
        )
    }
}

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun Elapsed(vm: AppVm, since: Long) {
    val now by vm.now.collectAsStateWithLifecycle()
    Text(Logic.clock(((now - since) / SEC).coerceAtLeast(0)), style = MaterialTheme.typography.titleMedium, color = LocalAppColors.current.onHero, modifier = Modifier.testTag("elapsed"))
}

/** Model on top, controls below; side by side on tablets. */
@Composable
private fun Split(top: @Composable BoxScope.() -> Unit, bottom: @Composable ColumnScope.() -> Unit, buttons: @Composable ColumnScope.() -> Unit) {
    val sp = LocalSpacing.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val controls: @Composable (Modifier) -> Unit = { m ->
            Column(m.navigationBarsPadding().padding(horizontal = sp.gutter)) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = sp.m), content = bottom)
                Column(Modifier.fillMaxWidth().padding(top = sp.s, bottom = sp.l), content = buttons)
            }
        }
        if (maxWidth >= Dimens.twoPane) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight().background(LocalAppColors.current.hero), content = top)
                controls(Modifier.weight(1f).fillMaxHeight().statusBarsPadding())
            }
        } else {
            val h = (maxHeight * HALF).coerceIn(Dimens.workoutHeroMin, Dimens.workoutHeroMax)
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().height(h).clip(HeroShapes.workout).background(LocalAppColors.current.hero), content = top)
                controls(Modifier.weight(1f))
            }
        }
    }
}
private const val HALF = 0.5f

/** One bar per set (or warm-up move): done, now, to come. */
@Composable
private fun Bars(total: Int, done: Int, label: String) {
    val c = LocalAppColors.current
    val s = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = LocalSpacing.current.m).semantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.s)) {
        repeat(total) { i ->
            Box(Modifier.weight(1f).height(Dimens.setBar).clip(CircleShape).background(if (i < done) c.big else if (i == done) s.primaryContainer else s.surfaceContainerHighest))
        }
    }
}

// ------------------------------------------------------------------ warm-up

private fun warmMoves(l: Live): List<WarmMove> {
    val parts = l.items.map { Library[it.exerciseId].part }
    return when {
        parts.firstOrNull() == Part.LEGS -> Library.warmLower
        parts.firstOrNull() == Part.BACK -> Library.warmPull
        else -> Library.warmUpper
    }
}

@Composable
private fun WarmPage(vm: AppVm, l: Live, d: GymData, active: Boolean, onModel: (String) -> Unit, onOver: () -> Unit) {
    val now by vm.now.collectAsStateWithLifecycle()
    val h = rememberHaptics()
    val a = l.active
    val moves = remember(l.workout.id, l.items.size) { warmMoves(l) }
    val spent = a.warmMs(now).coerceAtMost(WARM_MS)
    val left = if (a.warmOver) 0 else WARM_MS - spent
    val n = (spent * moves.size / WARM_MS).toInt().coerceIn(0, moves.lastIndex)
    val move = moves[n]
    val running = a.warmSince > 0
    LaunchedEffect(left <= 0L, a.warmOver) {
        if (left <= 0L && !a.warmOver) {
            if (d.settings.restAlert) h.confirm()
            vm.warmOver()
            onOver()
        }
    }
    Split(
        top = { ModelView(move.id, move.name, Modifier.fillMaxSize().clickable(onClickLabel = "Full screen") { onModel(move.id) }, active = active) },
        bottom = {
            Text("Warm-up: ${move.name}", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            val next = moves.drop(n + 1).map { it.name }
            Text(if (next.isEmpty()) "Last one" else "Next: " + next.take(2).joinToString(", then "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Bars(moves.size, n, "Move ${n + 1} of ${moves.size}")
            Text(
                if (a.warmOver) "Done" else Logic.clock((left + SEC - 1) / SEC), style = MaterialTheme.typography.displayLarge.capped(), textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = LocalSpacing.current.gutter).testTag("warm_time"),
            )
        },
        buttons = {
            if (a.warmOver) {
                BigButton("Start lifting", onOver, Modifier.fillMaxWidth().testTag("warm_skip"), height = Dimens.buttonBig)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.s)) {
                    BigButton("Skip warm-up", { vm.warmOver(); onOver() }, Modifier.weight(1f).testTag("warm_skip"), Btn.TONAL, height = Dimens.buttonBig)
                    BigButton(if (running) "Pause" else "Resume", { vm.warmPause(running) }, Modifier.weight(1f).testTag("warm_pause"), icon = if (running) R.drawable.ic_pause else R.drawable.ic_play_arrow_filled, height = Dimens.buttonBig)
                }
            }
        },
    )
}

// ------------------------------------------------------------------ one exercise

/** What the next set starts with: this workout's last set, else the same set last time, else a light start. */
data class SetGuess(val weight: Double, val reps: Int)

fun guess(ex: Exercise, item: WorkoutItem, mine: List<SetLog>, last: Session?, setNo: Int): SetGuess {
    val before = last?.sets?.firstOrNull { it.setNo == setNo } ?: last?.sets?.lastOrNull()
    val w = mine.lastOrNull()?.weight ?: before?.weight ?: ex.startWeight
    val fallback = if (item.repsMax > 0) item.repsMax else FIRST_MAX_REPS
    val reps = if (mine.isNotEmpty() && before != null && mine.last().weight > before.weight) mine.last().reps else before?.reps ?: mine.lastOrNull()?.reps ?: fallback
    return SetGuess(w, reps)
}
private const val FIRST_MAX_REPS = 5

@Composable
private fun ExercisePage(vm: AppVm, l: Live, d: GymData, item: WorkoutItem, active: Boolean, onModel: () -> Unit, onNext: () -> Unit) {
    val ex = Library[item.exerciseId]
    val sp = LocalSpacing.current
    var tips by rememberSaveable { mutableStateOf(false) }
    var swap by rememberSaveable { mutableStateOf(false) }
    val mine = l.setsOf(item)
    val last = remember(d.history, ex.id) { d.last(ex.id) }
    val setNo = mine.size + 1
    val start = remember(mine.size, last, item.exerciseId) { guess(ex, item, mine, last, setNo) }
    var weight by rememberSaveable(item.exerciseId, mine.size) { mutableStateOf(start.weight) }
    var reps by rememberSaveable(item.exerciseId, mine.size) { mutableIntStateOf(start.reps) }
    val resting = l.active.restEnds > 0
    val done = l.done(item)
    val timer = rememberHold(item.exerciseId, mine.size)
    val h = rememberHaptics()
    val save = { r: Int -> h.confirm(); vm.logSet(item, setNo, if (ex.kind == Kind.WEIGHT) weight else 0.0, r) }

    Split(
        top = {
            ModelView(ex.id, ex.name, Modifier.fillMaxSize().clickable(onClickLabel = "Full screen", onClick = onModel), active = active)
            Column(Modifier.align(Alignment.BottomEnd).padding(sp.m), verticalArrangement = Arrangement.spacedBy(sp.s)) {
                RoundButton(R.drawable.ic_info, "Form tips", "tips") { tips = true }
                if (!done) RoundButton(R.drawable.ic_swap_horiz, "Swap exercise", "swap") { swap = true }
            }
        },
        bottom = {
            if (resting) {
                RestPanel(vm, l)
                Row(Modifier.padding(top = sp.m), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        val next = if (done) l.items.firstOrNull { !l.done(it) && it.pos > item.pos } ?: l.open.firstOrNull() else item
                        val nextEx = next?.let { Library[it.exerciseId] }
                        Text(
                            when { next == null -> "Next: cardio"; next.id == item.id -> "Next: set $setNo of ${item.sets}"; else -> "Next: ${nextEx?.name?.lowercase()}" },
                            style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("rest_next"),
                        )
                        if (next != null && nextEx != null) {
                            val n = l.setsOf(next)
                            val g = guess(nextEx, next, n, d.last(nextEx.id), n.size + 1)
                            Text(amount(nextEx.kind, g.weight, g.reps), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (mine.isNotEmpty()) TextButton({ vm.undoSet(item) }, Modifier.testTag("undo_set")) { Text("Undo set") }
                }
            } else {
                Text(ex.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() }.testTag("exercise_name_${item.pos}"))
                Bars(item.sets, mine.size, "${mine.size} of ${item.sets} sets done")
                if (done) {
                    Text("${Logic.setsText(mine.size)} done", style = MaterialTheme.typography.titleMedium)
                    Text(Logic.setLine(ex.kind, mine.map { HistoryRow(0, 0, ex.id, it.setNo, it.weight, it.reps) }), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton({ vm.undoSet(item) }, Modifier.testTag("undo_set")) { Text("Undo last set") }
                } else {
                    SetInputs(ex, item, mine, last, setNo, weight, reps, timer, { weight = it }, { reps = it })
                }
            }
        },
        buttons = {
            val big = MaterialTheme.typography.titleLarge
            when {
                resting -> BigButton("Skip rest", { vm.skipRest() }, Modifier.fillMaxWidth().testTag("skip_rest"), height = Dimens.buttonBig, style = big)
                done -> BigButton("Next", onNext, Modifier.fillMaxWidth().testTag("next_exercise"), height = Dimens.buttonBig, style = big)
                ex.kind == Kind.TIME -> HoldButton(vm, timer, reps, big) { save(it) }
                else -> BigButton("Set done", { if (reps > 0) save(reps) else h.reject() }, Modifier.fillMaxWidth().testTag("set_done"), icon = R.drawable.ic_check, height = Dimens.buttonBig, style = big)
            }
        },
    )
    if (tips) TipsSheet(ex) { tips = false }
    if (swap) SwapSheet(ex, l.items.map { it.exerciseId }, onClose = { swap = false }) { to, every -> swap = false; vm.swap(item, to, every) }
}

private fun amount(kind: Kind, w: Double, r: Int) = when (kind) { Kind.WEIGHT -> "${Logic.kg(w)}, $r reps"; Kind.REPS -> "$r reps"; Kind.TIME -> "$r seconds" }

@Composable
private fun SetInputs(
    ex: Exercise, item: WorkoutItem, mine: List<SetLog>, last: Session?, setNo: Int, weight: Double, reps: Int, timer: Hold,
    onWeight: (Double) -> Unit, onReps: (Int) -> Unit,
) {
    val sp = LocalSpacing.current
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    val better = remember(last, item) { Logic.suggestWeight(ex, last, item.sets, item.repsMax) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Set $setNo of ${item.sets}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("set_count"))
            val prev = last?.sets?.firstOrNull { it.setNo == setNo } ?: last?.sets?.lastOrNull()
            Text(
                if (prev == null) "First time: ${Logic.repsText(ex.kind, item.repsMin, item.repsMax)}" else "Last time: ${amount(ex.kind, prev.weight, prev.reps)}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (better != null && weight < better && mine.isEmpty()) {
            BigButton("Try ${Logic.kg(better)}", { onWeight(better); onReps(item.repsMin.coerceAtLeast(1)) }, Modifier.testTag("try_more"), Btn.TONAL, height = Dimens.buttonSmall, style = MaterialTheme.typography.labelMedium)
        }
    }
    Spacer(Modifier.height(sp.s))
    Column(verticalArrangement = Arrangement.spacedBy(sp.s)) {
        when (ex.kind) {
            Kind.WEIGHT -> {
                Stepper(Logic.num(weight), "kg", "kg", { onWeight((weight - ex.step).coerceAtLeast(0.0)) }, { onWeight((weight + ex.step).coerceAtMost(MAX_WEIGHT)) }, { type = "kg" })
                Stepper("$reps", "reps", "reps", { onReps((reps - 1).coerceAtLeast(1)) }, { onReps(reps + 1) }, { type = "reps" })
            }

            Kind.REPS -> Stepper("$reps", "reps", "reps", { onReps((reps - 1).coerceAtLeast(1)) }, { onReps(reps + 1) }, { type = "reps" }, style = MaterialTheme.typography.displayMedium)
            Kind.TIME -> HoldTime(timer, reps) { type = "s" }
        }
    }
    when (type) {
        "kg" -> NumberDialog("Weight in kg", weight, 0.0..MAX_WEIGHT, true, { type = null }) { onWeight(it) }
        "reps" -> NumberDialog("Reps", reps.toDouble(), 1.0..MAX_REPS, false, { type = null }) { onReps(it.toInt()) }
        "s" -> NumberDialog("Seconds", reps.toDouble(), 1.0..MAX_SECONDS, false, { type = null }) { onReps(it.toInt()) }
    }
}

// ---- timed sets (plank, wall sit)

/** When the hold started (0 = not running); kept through rotation. */
class Hold(val since: Long, val set: (Long) -> Unit)

@Composable
private fun rememberHold(id: String, set: Int): Hold {
    var since by rememberSaveable(id, set) { mutableLongStateOf(0L) }
    return Hold(since) { since = it }
}

@Composable
private fun HoldTime(t: Hold, target: Int, onType: () -> Unit) {
    val now = rememberClock(t.since > 0)
    val left = if (t.since > 0) (target - (now - t.since) / SEC).coerceAtLeast(0) else target.toLong()
    Text(
        Logic.clock(left), style = MaterialTheme.typography.displayLarge.capped(), textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(enabled = t.since == 0L, onClickLabel = "Type the seconds", onClick = onType).padding(vertical = LocalSpacing.current.gutter).testTag("hold_time"),
    )
}

@Composable
private fun rememberClock(on: Boolean): Long {
    var now by remember { mutableLongStateOf(AppClock.now()) }
    LaunchedEffect(on) { while (on) { now = AppClock.now(); delay(SEC / 5) } }
    return now
}

@Composable
private fun HoldButton(vm: AppVm, t: Hold, target: Int, style: androidx.compose.ui.text.TextStyle, onDone: (Int) -> Unit) {
    val now by vm.now.collectAsStateWithLifecycle()
    val spent = if (t.since > 0) ((now - t.since) / SEC).toInt() else 0
    LaunchedEffect(t.since > 0 && spent >= target) { if (t.since > 0 && spent >= target) { t.set(0); onDone(target) } }
    if (t.since == 0L) {
        BigButton("Start", { t.set(AppClock.now()) }, Modifier.fillMaxWidth().testTag("hold_start"), icon = R.drawable.ic_play_arrow_filled, height = Dimens.buttonBig, style = style)
    } else {
        BigButton("Stop", { t.set(0); if (spent > 0) onDone(spent) }, Modifier.fillMaxWidth().testTag("hold_stop"), Btn.TONAL, R.drawable.ic_pause, Dimens.buttonBig, style = style)
    }
}

// ---- rest

@Composable
private fun RestPanel(vm: AppVm, l: Live) {
    val now by vm.now.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    val s = MaterialTheme.colorScheme
    val left = (l.active.restEnds - now).coerceAtLeast(0)
    val total = (l.active.restTotal * SEC).coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(s.primaryContainer).padding(sp.l).testTag("rest_panel"), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Rest", style = MaterialTheme.typography.titleMedium, color = s.onPrimaryContainer)
        Text(Logic.clock((left + SEC - 1) / SEC), style = MaterialTheme.typography.displayLarge.capped(), color = s.onPrimaryContainer, modifier = Modifier.testTag("rest_time"))
        val stroke = with(androidx.compose.ui.platform.LocalDensity.current) { androidx.compose.ui.graphics.drawscope.Stroke(Dimens.waveStroke.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round) }
        LinearWavyProgressIndicator(
            progress = { 1f - left.toFloat() / total }, modifier = Modifier.fillMaxWidth().padding(vertical = sp.s).clearAndSetSemantics { },
            color = LocalAppColors.current.big, trackColor = s.background, stroke = stroke, trackStroke = stroke,
        )
        Spacer(Modifier.height(sp.s))
        Row(horizontalArrangement = Arrangement.spacedBy(sp.s)) {
            BigButton("− 15 s", { vm.addRest(-REST_STEP) }, Modifier.weight(1f).testTag("rest_minus"), Btn.WHITE)
            BigButton("+ 15 s", { vm.addRest(REST_STEP) }, Modifier.weight(1f).testTag("rest_plus"), Btn.WHITE)
        }
    }
}
private const val REST_STEP = 15

// ------------------------------------------------------------------ cardio

@Composable
private fun CardioPage(vm: AppVm, l: Live, onFinish: () -> Unit) {
    val now by vm.now.collectAsStateWithLifecycle()
    val c = LocalAppColors.current
    val sp = LocalSpacing.current
    val on = l.active.cardioSince > 0
    val ms = l.active.cardioMs(now)
    val flower = rememberFlower(8)
    BoxWithConstraints(Modifier.fillMaxSize().background(c.hero), contentAlignment = Alignment.Center) {
        Box(Modifier.requiredSize(minOf(maxWidth, Dimens.introMid)).clip(flower).background(c.heroShape))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = sp.gutter).padding(top = sp.huge, bottom = sp.l)) {
            Text("Cardio", style = MaterialTheme.typography.displayMedium.capped(), color = c.onHero, modifier = Modifier.semantics { heading() })
            Text("Treadmill, cycle or anything you like", style = MaterialTheme.typography.bodyLarge, color = c.onHero)
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(Logic.clock(ms / SEC), style = MaterialTheme.typography.displayLarge.capped(), color = c.onHero, modifier = Modifier.testTag("cardio_time"))
                Text("of $CARDIO_MIN min", style = MaterialTheme.typography.bodyLarge, color = c.onHero)
            }
            BigButton(
                if (on) "Pause" else if (ms > 0) "Resume" else "Start cardio", { vm.cardioRun(!on) }, Modifier.fillMaxWidth().testTag("cardio_run"), Btn.GRAPHITE,
                if (on) R.drawable.ic_pause else R.drawable.ic_play_arrow_filled, Dimens.buttonBig,
            )
            Spacer(Modifier.height(sp.s))
            BigButton("Finish workout", onFinish, Modifier.fillMaxWidth().testTag("finish_workout"), Btn.ICE, height = Dimens.startButton, style = MaterialTheme.typography.titleLarge)
        }
    }
}

// ------------------------------------------------------------------ sheets and full screen

@Composable
private fun LeaveSheet(l: Live, onClose: () -> Unit, onPartial: () -> Unit, onMissed: () -> Unit, onStop: () -> Unit) {
    val sp = LocalSpacing.current
    val names = l.open.mapIndexed { i, x -> Library[x.exerciseId].name.let { if (i == 0) it else it.lowercase() } }
    val list = if (names.size <= 1) names.joinToString() else names.dropLast(1).joinToString().let { a -> a + " and " + names.last() }
    if (l.open.isEmpty()) {
        Sheet(onClose, "All exercises are done", "Save the workout now, or go back for cardio.", "leave_sheet") {
            BigButton("See the result and save", onPartial, Modifier.fillMaxWidth().testTag("leave_partial"))
            Spacer(Modifier.height(sp.s))
            BigButton("Go back", onClose, Modifier.fillMaxWidth().testTag("leave_back"), Btn.TONAL)
        }
        return
    }
    if (l.sets.isEmpty()) {
        Sheet(onClose, "Stop this workout?", "No set is saved yet. You can start again any time today.", "leave_sheet") {
            BigButton("Go back", onClose, Modifier.fillMaxWidth().testTag("leave_back"))
            Spacer(Modifier.height(sp.s))
            BigButton("Stop workout", onStop, Modifier.fillMaxWidth().testTag("leave_stop"), Btn.TONAL)
        }
        return
    }
    Sheet(onClose, if (names.size == 1) "1 exercise is not done" else "${names.size} exercises are not done", list, "leave_sheet") {
        BigButton("Go back and finish", onClose, Modifier.fillMaxWidth().testTag("leave_back"))
        Spacer(Modifier.height(sp.s))
        BigButton("Save as partly done, keep streak", onPartial, Modifier.fillMaxWidth().testTag("leave_partial"), Btn.TONAL)
        Spacer(Modifier.height(sp.s))
        BigButton("Count as missed", onMissed, Modifier.fillMaxWidth().testTag("leave_missed"), Btn.OUTLINE)
    }
}

@Composable
fun TipsSheet(ex: Exercise, onClose: () -> Unit) {
    val sp = LocalSpacing.current
    Sheet(onClose, ex.name, tag = "tips_sheet") {
        Muscles(ex)
        Tips(ex, Modifier.padding(top = sp.m), topLine = true)
    }
}

@Composable
fun Muscles(ex: Exercise, end: String? = null) {
    val sp = LocalSpacing.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.l), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
        ex.primary.forEach { Muscle(it, true) }
        ex.secondary.forEach { Muscle(it, false) }
        if (end != null) Text(end, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun Tips(ex: Exercise, modifier: Modifier = Modifier, topLine: Boolean = false) {
    Column(modifier) {
        ex.tips.forEachIndexed { i, t ->
            if (i > 0 || topLine) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(t, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = LocalSpacing.current.m))
        }
    }
}

@Composable
private fun SwapSheet(ex: Exercise, used: List<String>, onClose: () -> Unit, onSwap: (String, Boolean) -> Unit) {
    val sp = LocalSpacing.current
    val options = remember(ex.id) {
        (ex.swaps + Library.all.filter { it.part == ex.part && it.primary.first() == ex.primary.first() }.map { it.id }).distinct().filter { it != ex.id && it !in used }.take(MAX_SWAPS)
    }
    var pick by rememberSaveable { mutableStateOf(options.firstOrNull()) }
    Sheet(onClose, "Swap exercise", "Same muscle, different equipment", "swap_sheet") {
        GroupColumn {
            options.forEachIndexed { i, id ->
                val o = Library[id]
                GroupRow(i, options.size, o.name, o.equip.label, Modifier.semantics { selected = id == pick }.testTag("swap_$i"), selected = id == pick, onClick = { pick = id }, leading = { Thumb(o, Dimens.thumbSmall) })
            }
        }
        Spacer(Modifier.height(sp.l))
        Row(horizontalArrangement = Arrangement.spacedBy(sp.s)) {
            BigButton("Only today", { pick?.let { onSwap(it, false) } }, Modifier.weight(1f).testTag("swap_today"))
            BigButton("Every week", { pick?.let { onSwap(it, true) } }, Modifier.weight(1f).testTag("swap_week"), Btn.TONAL)
        }
    }
}
private const val MAX_SWAPS = 5

@Composable
fun FullModel(id: String, onClose: () -> Unit) {
    val c = LocalAppColors.current
    val sp = LocalSpacing.current
    val state = rememberModelState(id)
    val name = if (Library.has(id)) Library[id].name else (Library.warmUpper + Library.warmLower + Library.warmPull).firstOrNull { it.id == id }?.name.orEmpty()
    val film = Models.has(LocalContext.current, id)
    WhiteBarIcons(nav = true)
    Box(Modifier.fillMaxSize().background(c.hero).clickable(remember { MutableInteractionSource() }, null) { }.testTag("full_model")) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            ModelView(id, name, Modifier.fillMaxWidth().weight(1f).statusBarsPadding(), state)
            if (film) {
                Column(Modifier.widthIn(max = Dimens.formMaxWidth).navigationBarsPadding().padding(sp.l).clip(HeroShapes.card).background(c.heroPanel).padding(sp.l)) {
                    Text(Models.phase(id, state.progress), style = MaterialTheme.typography.titleMedium, color = c.onHero)
                    ModelSlider(state)
                    Spacer(Modifier.height(sp.s))
                    Row(horizontalArrangement = Arrangement.spacedBy(sp.s)) {
                        BigButton(if (state.playing) "Pause" else "Play", { state.playing = !state.playing }, Modifier.weight(1f).testTag("model_play"), Btn.ICE, if (state.playing) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled)
                        SpeedButton(state)
                    }
                }
            }
        }
        RoundButton(R.drawable.ic_close, "Close full screen", "full_close", Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(sp.m), onClick = onClose)
    }
}

@Composable
fun SpeedButton(state: ModelState) = BigButton(
    if (state.slow) "1x" else "0.5x", { state.slow = !state.slow },
    Modifier.widthIn(min = Dimens.speedWidth).semantics { contentDescription = if (state.slow) "Normal speed" else "Half speed" }.testTag("model_speed"), Btn.GRAPHITE,
)
