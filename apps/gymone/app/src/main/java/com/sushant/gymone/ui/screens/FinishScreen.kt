package com.sushant.gymone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.gymone.R
import com.sushant.gymone.data.AppClock
import com.sushant.gymone.data.HistoryRow
import com.sushant.gymone.data.Kind
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Logic
import com.sushant.gymone.data.Workout
import com.sushant.gymone.data.WorkoutStatus
import com.sushant.gymone.ui.AppVm
import com.sushant.gymone.ui.GymData
import com.sushant.gymone.ui.Live
import com.sushant.gymone.ui.LocalNav
import com.sushant.gymone.ui.LocalSnack
import com.sushant.gymone.ui.WhiteBarIcons
import com.sushant.gymone.ui.components.BigButton
import com.sushant.gymone.ui.components.EndText
import com.sushant.gymone.ui.components.GroupColumn
import com.sushant.gymone.ui.components.GroupRow
import com.sushant.gymone.ui.components.SectionHeader
import com.sushant.gymone.ui.components.rememberFlower
import com.sushant.gymone.ui.components.rememberHaptics
import com.sushant.gymone.ui.theme.ButtonShapes
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.HeroShapes
import com.sushant.gymone.ui.theme.LocalAppColors
import com.sushant.gymone.ui.theme.LocalSpacing
import com.sushant.gymone.ui.theme.capped
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay




private const val MIN_MS = 60_000L

/** The result before saving: total lifted, how it compares, and what changed per exercise. */
@Composable
fun FinishScreen(vm: AppVm) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val h = rememberHaptics()
    val data by vm.data.collectAsStateWithLifecycle()
    val box by vm.live.collectAsStateWithLifecycle()
    WhiteBarIcons()
    val d = data
    val l = box?.live
    var saving by remember { mutableStateOf(false) }
    if (box != null && l == null && !saving) LaunchedEffect(Unit) { delay(GONE_MS); nav.popBackStack("today", inclusive = false) }
    if (d == null || l == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { Box(Modifier.fillMaxWidth().height(Dimens.finishHero).background(LocalAppColors.current.hero, HeroShapes.today)) }
        return
    }
    val now = remember { AppClock.now() }
    FinishContent(d, l, now) {
        if (!saving) {
            saving = true
            h.confirm()
            val part = l.open.isNotEmpty()
            vm.finish(if (part) WorkoutStatus.PARTIAL else WorkoutStatus.DONE) {
                nav.popBackStack("today", inclusive = false)
                snack.show(if (part) "Saved as partly done" else "Workout saved")
            }
        }
    }
}

enum class Change { FIRST, BETTER, SAME, LOWER }
data class ChangeLine(val name: String, val text: String, val change: Change)

/** Pure: one line per exercise done today against the last time. */
fun changes(l: Live, d: GymData): List<ChangeLine> = l.sets.groupBy { it.exerciseId }.map { (id, sets) ->
    val ex = Library[id]
    val last = d.last(id)
    val nowBest = sets.maxOf { Logic.strength(it.weight, it.reps) }
    val w = sets.maxOf { it.weight }
    val reps = sets.sumOf { it.reps }
    if (last == null) return@map ChangeLine(ex.name, if (ex.kind == Kind.WEIGHT) Logic.kg(w) else Logic.setLine(ex.kind, sets.map { HistoryRow(0, 0, id, it.setNo, 0.0, it.reps) }), Change.FIRST)
    val lastReps = last.sets.sumOf { it.reps }
    when {
        ex.kind == Kind.WEIGHT && w != last.topWeight -> ChangeLine(ex.name, "${Logic.num(last.topWeight)} to ${Logic.kg(w)}", if (w > last.topWeight) Change.BETTER else Change.LOWER)
        sets.size != last.sets.size -> {
            val text = (if (ex.kind == Kind.WEIGHT) "${Logic.kg(w)}, " else "") + "${Logic.setsText(sets.size)}, last time ${last.sets.size}"
            ChangeLine(ex.name, text, if (nowBest > last.best) Change.BETTER else if (nowBest < last.best) Change.LOWER else Change.SAME)
        }
        reps == lastReps -> ChangeLine(ex.name, "Same as last time", Change.SAME)
        else -> {
            val diff = reps - lastReps
            val what = if (ex.kind == Kind.TIME) "seconds" else if (kotlin.math.abs(diff) == 1) "rep" else "reps"
            val text = (if (ex.kind == Kind.WEIGHT) "${Logic.kg(w)}, " else "") + "${kotlin.math.abs(diff)} ${if (diff > 0) "more" else "fewer"} $what"
            ChangeLine(ex.name, text, if (diff > 0) Change.BETTER else Change.LOWER)
        }
    }
}

@Composable
fun FinishContent(d: GymData, l: Live, now: Long, onSave: () -> Unit) {
    val c = LocalAppColors.current
    val sp = LocalSpacing.current
    val total = Logic.volume(l.sets)
    val before = d.finished.filter { it.planDay == l.workout.planDay && it.noGym == l.workout.noGym && it.status != WorkoutStatus.MISSED }.maxByOrNull { it.date }
    val beforeKg = before?.let { b -> d.history.filter { it.workoutId == b.id && Library[it.exerciseId].kind == Kind.WEIGHT }.sumOf { it.weight * it.reps } } ?: 0.0
    val lines = remember(l, d) { changes(l, d) }
    val cardio = (l.active.cardioMs(now) / MIN_MS).toInt()
    val flower = rememberFlower()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().clip(HeroShapes.today).background(c.hero)) {
                Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) { Box(Modifier.requiredSize(Dimens.todayFigure).offset(x = sp.huge).clip(flower).background(c.heroShape)) }
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = sp.gutter).padding(top = sp.xl, bottom = sp.xxl)) {
                    Text("${l.workout.title} ${if (l.open.isEmpty()) "done" else "partly done"}", style = MaterialTheme.typography.titleMedium, color = c.onHero)
                    Text(if (total > 0) "${Logic.big(total)} kg" else Logic.setsText(l.sets.size), style = MaterialTheme.typography.displayMedium.capped(), color = c.onHero, modifier = Modifier.padding(top = sp.s).testTag("finish_total"))
                    Text(if (total > 0) "lifted in total" else "done in total", style = MaterialTheme.typography.bodyLarge, color = c.onHero)
                    val diff = total - beforeKg
                    if (total > 0 && beforeKg > 0 && kotlin.math.abs(diff) >= 1) {
                        Spacer(Modifier.height(sp.l))
                        Row(Modifier.clip(ButtonShapes.small).background(if (diff > 0) c.ice else c.heroButton).padding(horizontal = sp.l, vertical = sp.m), verticalAlignment = Alignment.CenterVertically) {
                            val fg = if (diff > 0) c.onIce else c.onHero
                            if (diff > 0) { Icon(painterResource(R.drawable.ic_trending_up), null, tint = fg); Spacer(Modifier.width(sp.s)) }
                            val weekday = before?.let { LocalDate.ofEpochDay(it.date).format(DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH)) }.orEmpty()
                            Text("${Logic.big(kotlin.math.abs(diff))} kg ${if (diff > 0) "more" else "less"} than last $weekday", style = MaterialTheme.typography.labelLarge, color = fg)
                        }
                    }
                    Spacer(Modifier.height(sp.l))
                    val time = "${((now - l.workout.startedAt) / MIN_MS).coerceAtLeast(1)} min, ${Logic.setsText(l.sets.size)}" + if (cardio > 0) ", $cardio min cardio" else ""
                    Text(time, style = MaterialTheme.typography.bodyLarge, color = c.onHero)
                }
            }
            Column(Modifier.padding(horizontal = sp.screen).padding(bottom = sp.l)) {
                if (lines.isNotEmpty()) SectionHeader("What changed")
                GroupColumn {
                    lines.forEachIndexed { i, x ->
                        GroupRow(i, lines.size, x.name, x.text, stack = true, trailing = {
                            EndText(when (x.change) { Change.FIRST -> "First time"; Change.BETTER -> "Better"; Change.SAME -> "Same"; Change.LOWER -> "Lower" }, x.change == Change.BETTER)
                        })
                    }
                }
            }
        }
        BigButton("Save workout", onSave, Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = sp.gutter, vertical = sp.l).testTag("save_workout"), height = Dimens.buttonBig)
    }
}
