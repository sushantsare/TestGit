package com.sushant.gymone.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.gymone.R
import com.sushant.gymone.data.Exercise
import com.sushant.gymone.data.Kind
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Logic
import com.sushant.gymone.data.Session
import com.sushant.gymone.ui.AppVm
import com.sushant.gymone.ui.GymData
import com.sushant.gymone.ui.LocalNav
import com.sushant.gymone.ui.components.AppCard
import com.sushant.gymone.ui.components.EmptyState
import com.sushant.gymone.ui.components.GroupColumn
import com.sushant.gymone.ui.components.GroupRow
import com.sushant.gymone.ui.components.LineChart
import com.sushant.gymone.ui.components.ScreenScaffold
import com.sushant.gymone.ui.components.SectionHeader
import com.sushant.gymone.ui.components.SegmentRow
import com.sushant.gymone.ui.go
import com.sushant.gymone.ui.theme.LocalSpacing
import com.sushant.gymone.ui.theme.capped


private const val MONTH = 31L
private const val HALF_YEAR = 183L
private const val PAGE = 20

@Composable
fun StrengthScreen(vm: AppVm, id: String) {
    val nav = LocalNav.current
    val data by vm.data.collectAsStateWithLifecycle()
    if (!Library.has(id)) { LaunchedEffect(Unit) { nav.popBackStack() }; return }
    val d = data ?: return
    StrengthContent(d, Library[id], { nav.popBackStack() }) { nav.go("edit/$it") }
}

@Composable
fun StrengthContent(d: GymData, ex: Exercise, onBack: () -> Unit, onEdit: (Long) -> Unit) {
    val sp = LocalSpacing.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val all = remember(d.history, ex.id) { d.sessions(ex.id) }
    var range by rememberSaveable { mutableIntStateOf(0) }
    var more by rememberSaveable { mutableIntStateOf(PAGE) }
    fun v(s: Session) = if (ex.kind == Kind.WEIGHT) s.topWeight else s.topReps.toDouble()
    val unit = when (ex.kind) { Kind.WEIGHT -> "kg"; Kind.REPS -> "reps"; Kind.TIME -> "seconds" }
    ScreenScaffold(ex.name, onBack) { pad ->
        if (all.isEmpty()) {
            EmptyState(R.drawable.ic_monitoring, "No sets yet", "Your graph starts after the first workout with this exercise.", Modifier.padding(pad))
            return@ScreenScaffold
        }
        val since = when (range) { 0 -> d.today - MONTH; 1 -> d.today - HALF_YEAR; else -> 0L }
        // a line needs a start: when the range holds one point only, the one before it is drawn too
        val inside = all.filter { it.date >= since }.let { r -> if (r.size >= 2) r else all.takeLast(2) }
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
            Text("${Logic.num(v(all.last()))} $unit", style = MaterialTheme.typography.displayMedium.capped(), modifier = Modifier.padding(start = sp.xs).testTag("strength_now"))
            val diff = v(all.last()) - v(inside.first())
            val days = d.today - inside.first().date
            val ago = if (days < 14) "$days days ago" else if (days < 60) "${days / 7} weeks ago" else "${days / 30} months ago"
            Text(
                when { all.size < 2 -> "First time"; diff > 0 -> "${Logic.num(diff)} $unit more than $ago"; diff < 0 -> "${Logic.num(-diff)} $unit less than $ago"; else -> "Same as $ago" },
                style = MaterialTheme.typography.bodyLarge, color = muted, modifier = Modifier.padding(start = sp.xs, bottom = sp.l),
            )
            SegmentRow(listOf("Month", "6 months", "All"), range, "range") { range = it }
            Spacer(Modifier.height(sp.m))
            AppCard { LineChart(inside.map { it.date to v(it) }, unit = unit) }
            SectionHeader("Past sets")
            val past = all.asReversed()
            GroupColumn { past.take(more).forEachIndexed { i, s -> GroupRow(i, minOf(past.size, more), Logic.dateText(s.date), Logic.setLine(ex.kind, s.sets), Modifier.testTag("past_$i"), onClick = { onEdit(s.workoutId) }) } }
            if (past.size > more) TextButton({ more += PAGE }) { Text("Load more") }
            Spacer(Modifier.height(sp.xl))
        }
    }
}
