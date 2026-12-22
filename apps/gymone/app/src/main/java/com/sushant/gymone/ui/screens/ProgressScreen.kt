package com.sushant.gymone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.gymone.R
import com.sushant.gymone.data.BodySize
import com.sushant.gymone.data.Kind
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Logic
import com.sushant.gymone.ui.AppVm
import com.sushant.gymone.ui.GymData
import com.sushant.gymone.ui.LocalNav
import com.sushant.gymone.ui.components.AppCard
import com.sushant.gymone.ui.components.BigButton
import com.sushant.gymone.ui.components.EndText
import com.sushant.gymone.ui.components.GroupColumn
import com.sushant.gymone.ui.components.GroupRow
import com.sushant.gymone.ui.components.LineChart
import com.sushant.gymone.ui.components.NumberDialog
import com.sushant.gymone.ui.components.RoundButton
import com.sushant.gymone.ui.components.SectionHeader
import com.sushant.gymone.ui.components.Sheet
import com.sushant.gymone.ui.components.Stepper
import com.sushant.gymone.ui.components.TabTitle
import com.sushant.gymone.ui.components.rememberHaptics
import com.sushant.gymone.ui.go
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.LocalSpacing
import com.sushant.gymone.ui.theme.capped



@Composable
fun ProgressScreen(vm: AppVm) {
    val nav = LocalNav.current
    val data by vm.data.collectAsStateWithLifecycle()
    val d = data ?: return
    var weight by rememberSaveable { mutableStateOf(false) }
    var size by rememberSaveable { mutableStateOf(false) }
    ProgressContent(d, { weight = true }, { size = true }, { nav.go("calendar") }, { nav.go("strength/$it") })
    if (weight) WeightSheet(d, { weight = false }) { vm.addWeight(it) }
    if (size) SizeSheet(d, { size = false }) { a, b, w -> vm.addSize(a, b, w) }
}

private fun signed(v: Double, unit: String) = when { v > 0.04 -> "+${Logic.num(v)} $unit"; v < -0.04 -> "−${Logic.num(-v)} $unit"; else -> "Same" }

@Composable
fun ProgressContent(d: GymData, onWeight: () -> Unit, onSize: () -> Unit, onCalendar: () -> Unit, onStrength: (String) -> Unit) {
    val sp = LocalSpacing.current
    val s = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = sp.screen)) {
        TabTitle("Progress")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).testTag("progress_list")) {
            WeightCard(d, onWeight)
            Spacer(Modifier.height(sp.s))
            val streak = remember(d) { Logic.streak(d.workouts, d.overrides, d.trainingDays, d.today) }
            val longest = remember(d) { Logic.longestStreak(d.workouts, d.overrides, d.trainingDays, d.today) }
            GroupRow(
                0, 1, if (streak == 0) "No streak yet" else "$streak-day streak",
                when { streak == 0 -> "Your first workout starts it"; streak >= longest -> "Longest so far"; else -> "Longest: $longest days" },
                Modifier.testTag("open_calendar"), onClick = onCalendar,
                trailing = { Icon(painterResource(R.drawable.ic_chevron_right), "Open calendar", tint = s.onSurfaceVariant) },
            )
            if (d.history.isEmpty()) {
                Spacer(Modifier.height(sp.s))
                AppCard { Text("After your first workout, your strength and sets per muscle show here.", style = MaterialTheme.typography.bodyLarge) }
            } else {
                Spacer(Modifier.height(sp.s))
                MuscleCard(d)
                StrengthList(d, onStrength)
            }
            SizeList(d, onSize)
            Spacer(Modifier.height(sp.xl))
        }
    }
}

@Composable
private fun WeightCard(d: GymData, onAdd: () -> Unit) {
    val sp = LocalSpacing.current
    val s = MaterialTheme.colorScheme
    val now = d.weights.lastOrNull()
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Bodyweight", style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant)
                Text(if (now == null) "Not added" else "${oneDecimal(now.kg)} kg", style = MaterialTheme.typography.displaySmall.capped(), modifier = Modifier.testTag("weight_now"))
                val left = d.settings.goalKg - (now?.kg ?: 0.0)
                if (now != null) {
                    Text(
                        if (kotlin.math.abs(left) < 0.05) "You are at your ${Logic.num(d.settings.goalKg)} kg goal" else "${Logic.num(kotlin.math.abs(tenths(left)))} kg to your ${Logic.num(d.settings.goalKg)} kg goal",
                        style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant,
                    )
                }
            }
            RoundButton(R.drawable.ic_add, "Add bodyweight", "add_weight", bg = s.secondaryContainer, fg = s.onSecondaryContainer, onClick = onAdd)
        }
        if (d.weights.size >= 2) LineChart(d.weights.map { it.date to it.kg }, Modifier.padding(top = sp.m), Dimens.chartSmall, d.settings.goalKg, grid = false)
    }
}
private fun tenths(v: Double) = Math.round(v * 10) / 10.0
private const val WEEK = 7L
private const val MONTH = 28L

@Composable
private fun MuscleCard(d: GymData) {
    val sp = LocalSpacing.current
    val monday = Logic.monday(d.today)
    val last = remember(d.history) { Logic.setsPerPart(d.history, monday - WEEK, monday - 1) }
    val useLast = last.values.sum() > 0
    val rows = (if (useLast) last else Logic.setsPerPart(d.history, monday, d.today)).entries.sortedByDescending { it.value }
    val top = rows.maxOf { it.value }.coerceAtLeast(1)
    AppCard(Modifier.testTag("muscle_card")) {
        Text(if (useLast) "Sets per muscle last week" else "Sets per muscle this week", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(sp.s))
        rows.forEach { (p, n) ->
            Row(Modifier.fillMaxWidth().padding(vertical = sp.xs).semantics(mergeDescendants = true) { }, verticalAlignment = Alignment.CenterVertically) {
                Text(p.label, style = MaterialTheme.typography.bodyMedium.capped(), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(Dimens.barLabel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(Modifier.weight(1f)) { if (n > 0) Box(Modifier.fillMaxWidth((n.toFloat() / top).coerceAtLeast(MIN_BAR)).height(Dimens.barChart).clip(CircleShape).background(MaterialTheme.colorScheme.primary)) }
                Text("$n", style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, modifier = Modifier.widthIn(min = Dimens.barValue))
            }
        }
    }
}
private const val MIN_BAR = 0.08f

@Composable
private fun StrengthList(d: GymData, onOpen: (String) -> Unit) {
    // main lifts of the plan first, then everything else he has done
    val ids = remember(d.history, d.plan) {
        val done = d.history.map { it.exerciseId }.toSet()
        (d.plan.map { it.exerciseId }.filter { it in done } + done).distinct().sortedBy { if (Library[it].heavy) 0 else 1 }
    }
    var all by rememberSaveable { mutableStateOf(false) }
    val shown = if (all) ids else ids.take(FIRST_LIFTS)
    SectionHeader("Strength")
    GroupColumn {
        shown.forEachIndexed { i, id ->
            val ex = Library[id]
            val s = d.sessions(id)
            val last = s.last()
            val old = s.firstOrNull { it.date >= d.today - MONTH } ?: s.first()
            val (now, diff, unit) = if (ex.kind == Kind.WEIGHT) Triple(Logic.kg(last.topWeight), last.topWeight - old.topWeight, "kg") else Triple(if (ex.kind == Kind.TIME) "${last.topReps} seconds" else "${last.topReps} reps", (last.topReps - old.topReps).toDouble(), if (ex.kind == Kind.TIME) "s" else "reps")
            GroupRow(i, shown.size, ex.name, now, Modifier.testTag("strength_$i"), onClick = { onOpen(id) }, stack = true, trailing = { EndText(signed(diff, unit), diff > 0) })
        }
    }
    if (ids.size > FIRST_LIFTS) TextButton({ all = !all }, Modifier.testTag("strength_all")) { Text(if (all) "Show fewer" else "Show all ${ids.size}") }
}
private const val FIRST_LIFTS = 5

@Composable
private fun SizeList(d: GymData, onAdd: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val sp = LocalSpacing.current
    Row(Modifier.fillMaxWidth().padding(top = sp.s), verticalAlignment = Alignment.CenterVertically) {
        SectionHeader("Body size", Modifier.weight(1f))
        RoundButton(R.drawable.ic_add, "Add body size", "add_size", bg = s.secondaryContainer, fg = s.onSecondaryContainer, onClick = onAdd)
    }
    Spacer(Modifier.height(sp.s))
    val now = d.sizes.lastOrNull()
    if (now == null) {
        AppCard { Text("Arm, chest and waist in cm. Add them whenever you like.", style = MaterialTheme.typography.bodyLarge) }
        return
    }
    val first = d.sizes.first()
    GroupColumn {
        listOf(Triple("Arm", now.arm, first.arm), Triple("Chest", now.chest, first.chest), Triple("Waist", now.waist, first.waist)).forEachIndexed { i, (n, v, f) ->
            GroupRow(i, 3, n, "${Logic.num(v)} cm", stack = true, trailing = { EndText(if (d.sizes.size < 2) "" else signed(v - f, "cm"), v != f) })
        }
    }
}

private const val CM_STEP = 0.5
private const val CM_MIN = 15.0
private const val CM_MAX = 200.0

@Composable
private fun SizeSheet(d: GymData, onClose: () -> Unit, onSave: (Double, Double, Double) -> Unit) {
    val sp = LocalSpacing.current
    val h = rememberHaptics()
    val last = d.sizes.lastOrNull() ?: BodySize(0, 30.0, 90.0, 80.0)
    var arm by rememberSaveable { mutableStateOf(last.arm) }
    var chest by rememberSaveable { mutableStateOf(last.chest) }
    var waist by rememberSaveable { mutableStateOf(last.waist) }
    var type by rememberSaveable { mutableIntStateOf(-1) }
    val get = listOf(arm, chest, waist)
    fun put(i: Int, v: Double) { val x = v.coerceIn(CM_MIN, CM_MAX); when (i) { 0 -> arm = x; 1 -> chest = x; else -> waist = x } }
    Sheet(onClose, "Body size", tag = "size_sheet") {
        Column(verticalArrangement = Arrangement.spacedBy(sp.m)) {
            listOf("Arm", "Chest", "Waist").forEachIndexed { i, n ->
                Stepper(Logic.num(get[i]), "", n.lowercase(), { put(i, get[i] - CM_STEP) }, { put(i, get[i] + CM_STEP) }, { type = i }, size = Dimens.stepperSmall, label = n, style = MaterialTheme.typography.headlineSmall)
            }
        }
        Text("In cm. Measure in the morning, before training.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = sp.l))
        BigButton("Save", { h.confirm(); onSave(arm, chest, waist); onClose() }, Modifier.fillMaxWidth().testTag("size_save"))
    }
    if (type >= 0) NumberDialog("${listOf("Arm", "Chest", "Waist")[type]} in cm", get[type], CM_MIN..CM_MAX, true, { type = -1 }) { put(type, it) }
}
