package com.sushant.gymone.ui.screens

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.gymone.R
import com.sushant.gymone.data.Kind
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Logic
import com.sushant.gymone.data.PlanItem
import com.sushant.gymone.data.Settings
import com.sushant.gymone.ui.AppVm
import com.sushant.gymone.ui.GymData
import com.sushant.gymone.ui.LocalNav
import com.sushant.gymone.ui.LocalSnack
import com.sushant.gymone.ui.components.AppCard
import com.sushant.gymone.ui.components.BigButton
import com.sushant.gymone.ui.components.Btn
import com.sushant.gymone.ui.components.DayRow
import com.sushant.gymone.ui.components.GroupColumn
import com.sushant.gymone.ui.components.GroupRow
import com.sushant.gymone.ui.components.NumberDialog
import com.sushant.gymone.ui.components.Sheet
import com.sushant.gymone.ui.components.Stepper
import com.sushant.gymone.ui.components.TabTitle
import com.sushant.gymone.ui.components.rememberHaptics
import com.sushant.gymone.ui.go
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.LocalSpacing



@Composable
fun PlanScreen(vm: AppVm) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val data by vm.data.collectAsStateWithLifecycle()
    val d = data ?: return
    var day by rememberSaveable { mutableIntStateOf(Logic.weekday(d.today)) }
    var edit by rememberSaveable { mutableStateOf<Long?>(null) }
    PlanContent(
        d, day, onDay = { day = it }, onOpen = { edit = it.id }, onAdd = { nav.go("pick/$day") }, onReorder = { vm.reorder(it) },
        onFullSets = {
            val old = d.settings.easeUntil
            vm.set { it.copy(easeUntil = d.today) }
            snack.show("Full sets from today", "Undo") { vm.set { it.copy(easeUntil = old) } }
        },
    )
    val item = d.plan.firstOrNull { it.id == edit }
    if (item != null) {
        EditSheet(item, d.settings, onClose = { edit = null }, onSave = { vm.savePlan(it); edit = null }) {
            edit = null
            vm.removePlan(item)
            snack.show("${Library[item.exerciseId].name} removed", "Undo") { vm.savePlan(item) }
        }
    }
}

@Composable
fun PlanContent(d: GymData, day: Int, onDay: (Int) -> Unit, onOpen: (PlanItem) -> Unit, onAdd: () -> Unit, onReorder: (List<PlanItem>) -> Unit, onFullSets: () -> Unit) {
    val sp = LocalSpacing.current
    val items = d.plan.filter { it.day == day }.sortedBy { it.pos }
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = sp.screen)) {
        TabTitle("Plan")
        DayRow(setOf(day), "plan_day", onTap = onDay)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            FlowRow(Modifier.fillMaxWidth().padding(start = sp.xs, end = sp.xs, top = sp.gutter, bottom = sp.m), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                Text(Library.title(day, items.isNotEmpty()), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() }.testTag("plan_title"))
                if (items.isNotEmpty()) {
                    Text("${count(items.size)}, ${Logic.minutes(items.sumOf { Logic.easedSets(it.sets, d.today, d.settings.easeUntil) })} min", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (items.isEmpty()) {
                AppCard { Text("No exercises on this day, so it is a rest day.", style = MaterialTheme.typography.bodyLarge) }
            } else {
                ReorderList(items, onOpen, onReorder)
            }
            Spacer(Modifier.height(sp.s))
            BigButton("Add exercise", onAdd, Modifier.fillMaxWidth().testTag("plan_add"), Btn.TONAL, R.drawable.ic_add, Dimens.touchTarget)
            if (d.today < d.settings.easeUntil) {
                Spacer(Modifier.height(sp.s))
                AppCard(Modifier.testTag("ease_card")) {
                    Text("Starting light", style = MaterialTheme.typography.titleMedium)
                    Text("2 sets of each until ${Logic.dateText(d.settings.easeUntil - 1)}, then your full sets.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(sp.m))
                    BigButton("Use full sets now", onFullSets, Modifier.fillMaxWidth().testTag("full_sets"), Btn.OUTLINE, height = Dimens.touchTarget)
                }
            }
            Spacer(Modifier.height(sp.xl))
        }
    }
}

/** Hold a row and drag it. The list owns the gesture, so the row under the finger can move freely. */
@Composable
private fun ReorderList(items: List<PlanItem>, onOpen: (PlanItem) -> Unit, onReorder: (List<PlanItem>) -> Unit) {
    val h = rememberHaptics()
    val sp = LocalSpacing.current
    var order by remember(items) { mutableStateOf(items) }
    var held by remember { mutableStateOf<Long?>(null) }
    var y by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<Long, Int>() }
    val send by rememberUpdatedState(onReorder)
    fun top(gap: Float, id: Long): Float { var t = 0f; for (o in order) { if (o.id == id) return t; t += (heights[o.id] ?: 0) + gap }; return t }
    fun move(from: Int, to: Int) { if (to in order.indices) { order = order.toMutableList().apply { add(to, removeAt(from)) } } }
    GroupColumn(
        Modifier.testTag("plan_list").pointerInput(items) {
            val gap = sp.xxs.toPx()
            detectDragGesturesAfterLongPress(
                onDragStart = { p ->
                    var t = 0f
                    for (o in order) { val b = t + (heights[o.id] ?: 0); if (p.y in t..b) { held = o.id; y = t; h.longPress(); break }; t = b + gap }
                },
                onDrag = { change, by ->
                    val id = held ?: return@detectDragGesturesAfterLongPress
                    change.consume()
                    y += by.y
                    val i = order.indexOfFirst { it.id == id }
                    val mine = heights[id] ?: 0
                    val here = top(gap, id)
                    val up = order.getOrNull(i - 1)
                    val down = order.getOrNull(i + 1)
                    if (down != null && y > here + ((heights[down.id] ?: mine) + gap) / 2) { move(i, i + 1); h.tick() } else if (up != null && y < here - ((heights[up.id] ?: mine) + gap) / 2) { move(i, i - 1); h.tick() }
                },
                onDragEnd = { if (held != null) { held = null; h.tick(); send(order) } },
                onDragCancel = { held = null; order = items },
            )
        },
    ) {
        order.forEachIndexed { i, p ->
            key(p.id) {
                val ex = Library[p.exerciseId]
                val mine = held == p.id
                GroupRow(
                    i, order.size, ex.name, "${Logic.setsText(p.sets)}, ${Logic.repsText(ex.kind, p.repsMin, p.repsMax)}",
                    Modifier.onSizeChanged { heights[p.id] = it.height }.zIndex(if (mine) 1f else 0f)
                        .graphicsLayer { if (mine) { translationY = y - top(sp.xxs.toPx(), p.id); scaleX = LIFT; scaleY = LIFT } }
                        .semantics {
                            customActions = listOfNotNull(
                                if (i > 0) CustomAccessibilityAction("Move up") { move(i, i - 1); send(order); true } else null,
                                if (i < order.lastIndex) CustomAccessibilityAction("Move down") { move(i, i + 1); send(order); true } else null,
                            )
                        }.testTag("plan_row_$i"),
                    selected = mine, onClick = { onOpen(p) },
                    trailing = { Icon(painterResource(R.drawable.ic_drag_indicator), null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                )
            }
        }
    }
}
private const val LIFT = 1.02f
private const val MAX_SETS = 8
private const val MAX_PLAN_REPS = 50
private const val REST_STEP = 15
private const val REST_MIN = 15
private const val REST_MAX = 600
private const val TIME_STEP = 5

@Composable
private fun EditSheet(item: PlanItem, s: Settings, onClose: () -> Unit, onSave: (PlanItem) -> Unit, onRemove: () -> Unit) {
    val ex = Library[item.exerciseId]
    val sp = LocalSpacing.current
    val normal = Logic.restFor(ex, 0, s.restHeavy, s.restSmall)
    var sets by rememberSaveable { mutableIntStateOf(item.sets) }
    var min by rememberSaveable { mutableIntStateOf(item.repsMin) }
    var max by rememberSaveable { mutableIntStateOf(item.repsMax) }
    var rest by rememberSaveable { mutableIntStateOf(if (item.rest > 0) item.rest else normal) }
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    val step = if (ex.kind == Kind.TIME) TIME_STEP else 1
    Sheet(onClose, ex.name, tag = "edit_sheet") {
        Column(verticalArrangement = Arrangement.spacedBy(sp.m)) {
            val small = MaterialTheme.typography.headlineSmall
            Stepper("$sets", "", "sets", { sets = (sets - 1).coerceAtLeast(1) }, { sets = (sets + 1).coerceAtMost(MAX_SETS) }, { type = "sets" }, size = Dimens.stepperSmall, label = "Sets", style = small)
            val shown = if (max <= 0) "Max" else if (min == max) "$max" else "$min–$max"
            Stepper(
                shown, "", "reps", {
                    if (max - step <= 0 || min - step < 0) { min = 0; max = if (ex.kind == Kind.REPS) 0 else max } else { min = (min - step).coerceAtLeast(1); max -= step }
                }, { if (max <= 0) { min = ex.min.coerceAtLeast(1); max = ex.max.coerceAtLeast(FIRST_REPS) } else if (max < MAX_PLAN_REPS || ex.kind == Kind.TIME) { min += step; max += step } },
                { type = "reps" }, size = Dimens.stepperSmall, label = if (ex.kind == Kind.TIME) "Seconds" else "Reps", style = small,
            )
            Stepper(Logic.clock(rest.toLong()), "", "rest", { rest = (rest - REST_STEP).coerceAtLeast(REST_MIN) }, { rest = (rest + REST_STEP).coerceAtMost(REST_MAX) }, { type = "rest" }, size = Dimens.stepperSmall, label = "Rest", style = small)
        }
        Spacer(Modifier.height(sp.l))
        Row(horizontalArrangement = Arrangement.spacedBy(sp.s)) {
            BigButton("Remove", onRemove, Modifier.weight(1f).testTag("plan_remove"), Btn.OUTLINE, R.drawable.ic_delete)
            BigButton("Save", { onSave(item.copy(sets = sets, repsMin = min, repsMax = max, rest = if (rest == normal) 0 else rest)) }, Modifier.weight(1f).testTag("plan_save"))
        }
    }
    when (type) {
        "sets" -> NumberDialog("Sets", sets.toDouble(), 1.0..MAX_SETS.toDouble(), false, { type = null }) { sets = it.toInt() }
        "reps" -> NumberDialog(if (ex.kind == Kind.TIME) "Seconds" else "Most reps", max.coerceAtLeast(1).toDouble(), 1.0..REST_MAX.toDouble(), false, { type = null }) { v ->
            val gap = (max - min).coerceAtLeast(0)
            max = v.toInt()
            min = (max - gap).coerceAtLeast(1)
        }
        "rest" -> NumberDialog("Rest in seconds", rest.toDouble(), REST_MIN.toDouble()..REST_MAX.toDouble(), false, { type = null }) { rest = it.toInt() }
    }
}
private const val FIRST_REPS = 10
