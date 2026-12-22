package com.sushant.gymone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.gymone.R
import com.sushant.gymone.data.Kind
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Logic
import com.sushant.gymone.data.Workout
import com.sushant.gymone.data.WorkoutStatus
import com.sushant.gymone.ui.AppVm
import com.sushant.gymone.ui.GymData
import com.sushant.gymone.ui.LocalNav
import com.sushant.gymone.ui.components.AppCard
import com.sushant.gymone.ui.components.GroupColumn
import com.sushant.gymone.ui.components.GroupRow
import com.sushant.gymone.ui.components.RoundButton
import com.sushant.gymone.ui.components.ScreenScaffold
import com.sushant.gymone.ui.go
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.LocalSpacing
import com.sushant.gymone.ui.theme.capped
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale


private const val WEEK = 7
private const val MIN_MS = 60_000L

@Composable
fun CalendarScreen(vm: AppVm) {
    val nav = LocalNav.current
    val data by vm.data.collectAsStateWithLifecycle()
    val d = data ?: return
    CalendarContent(d, { nav.popBackStack() }, { nav.go("edit/$it") })
}

@Composable
fun CalendarContent(d: GymData, onBack: () -> Unit, onEdit: (Long) -> Unit) {
    val sp = LocalSpacing.current
    val s = MaterialTheme.colorScheme
    val byDay = remember(d.finished) { d.finished.groupBy { it.date } }
    val now = YearMonth.from(LocalDate.ofEpochDay(d.today))
    var back by rememberSaveable { mutableIntStateOf(0) }
    val month = now.minusMonths(back.toLong())
    var pick by rememberSaveable { mutableLongStateOf(if (byDay[d.today] != null) d.today else byDay.keys.maxOrNull() ?: d.today) }
    ScreenScaffold("Calendar", onBack) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).padding(start = sp.xs).testTag("month"))
                IconButton({ back++ }, Modifier.testTag("month_back")) { Icon(painterResource(R.drawable.ic_chevron_left), "Month before") }
                IconButton({ back-- }, Modifier.testTag("month_next"), enabled = back > 0) { Icon(painterResource(R.drawable.ic_chevron_right), "Next month") }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = sp.s)) {
                Library.dayNames.forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.weight(1f)) }
            }
            val first = month.atDay(1).toEpochDay()
            val lead = Logic.weekday(first) - 1
            val cells = lead + month.lengthOfMonth()
            for (r in 0 until (cells + WEEK - 1) / WEEK) {
                Row(Modifier.fillMaxWidth()) {
                    for (c in 0 until WEEK) {
                        val n = r * WEEK + c - lead + 1
                        Box(Modifier.weight(1f).heightIn(min = Dimens.touchTarget), contentAlignment = Alignment.Center) {
                            if (n in 1..month.lengthOfMonth()) DayCell(d, first + n - 1, n, byDay[first + n - 1]?.lastOrNull(), pick) { pick = it }
                        }
                    }
                }
            }
            Spacer(Modifier.height(sp.m))
            PickedDay(d, pick, byDay[pick].orEmpty(), onEdit)
            Spacer(Modifier.height(sp.xl))
        }
    }
}

@Composable
private fun DayCell(d: GymData, date: Long, n: Int, w: Workout?, pick: Long, onPick: (Long) -> Unit) {
    val s = MaterialTheme.colorScheme
    val sp = LocalSpacing.current
    val done = w != null && w.status != WorkoutStatus.MISSED
    val part = w?.status == WorkoutStatus.PARTIAL
    val missed = w?.status == WorkoutStatus.MISSED || (w == null && d.settings.firstDay in 1..date && date < d.today && Logic.isTraining(date, d.overrides, d.trainingDays))
    val what = when { part -> "partly done"; done -> "done"; missed -> "missed"; date > d.today -> "coming"; else -> "no workout" }
    val shape = MaterialTheme.shapes.medium
    Box(
        Modifier.heightIn(min = Dimens.dayCell).widthIn(min = Dimens.dayCell).padding(sp.xxs / 2).clip(shape)
            .background(if (part) s.secondaryContainer else if (done) s.primary else s.background)
            .then(if (date == pick) Modifier.border(sp.xxs, if (done && !part) s.inversePrimary else s.primary, shape) else if (date == d.today) Modifier.border(Dimens.line, s.outline, shape) else Modifier)
            .clickable(enabled = date <= d.today) { onPick(date) }.semantics { contentDescription = "${Logic.dateText(date)}, $what"; selected = date == pick }.testTag("cal_$n"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "$n", style = MaterialTheme.typography.labelMedium.capped(1.3f), textDecoration = if (missed) TextDecoration.LineThrough else null, modifier = Modifier.clearAndSetSemantics { },
            color = when { part -> s.onSecondaryContainer; done -> s.onPrimary; date > d.today -> s.onSurfaceVariant; else -> s.onSurface },
        )
    }
}

@Composable
private fun PickedDay(d: GymData, date: Long, list: List<Workout>, onEdit: (Long) -> Unit) {
    val sp = LocalSpacing.current
    val s = MaterialTheme.colorScheme
    if (list.isEmpty()) {
        val rest = !Logic.isTraining(date, d.overrides, d.trainingDays)
        AppCard(Modifier.testTag("day_card")) {
            Text(Logic.dateText(date), style = MaterialTheme.typography.titleLarge)
            Text(when { rest -> "Rest day"; date == d.today -> "Not done yet"; else -> "No workout" }, style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant)
        }
        return
    }
    list.forEach { w ->
        val rows = d.history.filter { it.workoutId == w.id }
        val kg = rows.filter { Library[it.exerciseId].kind == Kind.WEIGHT }.sumOf { it.weight * it.reps }
        AppCard(Modifier.testTag("day_card")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${Logic.dateText(w.date)}, ${w.title}", style = MaterialTheme.typography.titleLarge)
                    val note = when (w.status) { WorkoutStatus.PARTIAL -> "Partly done, "; WorkoutStatus.MISSED -> "Counted as missed, "; else -> "" }
                    Text(
                        note + "${((w.endedAt - w.startedAt) / MIN_MS).coerceAtLeast(1)} min, ${Logic.setsText(rows.size)}" + (if (kg > 0) ", ${Logic.big(kg)} kg" else "") + if (w.cardioSec >= 60) ", ${w.cardioSec / 60} min cardio" else "",
                        style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant,
                    )
                }
                if (rows.isNotEmpty()) RoundButton(R.drawable.ic_edit, "Edit this workout", "edit_workout", bg = s.secondaryContainer, fg = s.onSecondaryContainer) { onEdit(w.id) }
            }
        }
        Spacer(Modifier.height(sp.s))
        val ex = rows.groupBy { it.exerciseId }.entries.toList()
        GroupColumn { ex.forEachIndexed { i, (id, r) -> GroupRow(i, ex.size, Library[id].name, Logic.setLine(Library[id].kind, r)) } }
        Spacer(Modifier.height(sp.m))
    }
}
