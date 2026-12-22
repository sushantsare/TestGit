package com.sushant.gymone.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.gymone.R
import com.sushant.gymone.data.Kind
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Logic
import com.sushant.gymone.data.SetLog
import com.sushant.gymone.data.Workout
import com.sushant.gymone.ui.AppVm
import com.sushant.gymone.ui.LocalNav
import com.sushant.gymone.ui.LocalSnack
import com.sushant.gymone.ui.components.BigButton
import com.sushant.gymone.ui.components.Btn
import com.sushant.gymone.ui.components.ConfirmDialog
import com.sushant.gymone.ui.components.GroupColumn
import com.sushant.gymone.ui.components.GroupRow
import com.sushant.gymone.ui.components.NumberDialog
import com.sushant.gymone.ui.components.ScreenScaffold
import com.sushant.gymone.ui.components.SectionHeader
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.LocalSpacing


private const val MAX_KG = 500.0
private const val MAX_REPS = 1200.0

/** Fix wrong numbers in a past workout. Nothing changes until Save. */
@Composable
fun EditWorkoutScreen(vm: AppVm, id: Long) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val data by vm.data.collectAsStateWithLifecycle()
    val sets by remember(id) { vm.setsOf(id) }.collectAsStateWithLifecycle(null)
    val w = data?.workouts?.firstOrNull { it.id == id }
    val list = sets ?: return
    if (data != null && (w == null || list.isEmpty())) { LaunchedEffect(Unit) { nav.popBackStack() }; return }
    if (w == null) return
    val sp = LocalSpacing.current
    val s = MaterialTheme.colorScheme
    // set id → "kg|reps"; only changed sets are here, and they survive rotation
    var changed by rememberSaveable { mutableStateOf(hashMapOf<Long, String>()) }
    fun now(x: SetLog): SetLog = changed[x.id]?.split('|')?.let { x.copy(weight = it[0].toDouble(), reps = it[1].toInt()) } ?: x
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    var discard by rememberSaveable { mutableStateOf(false) }
    var delete by rememberSaveable { mutableStateOf(false) }
    val leave = { if (changed.isEmpty()) { nav.popBackStack(); Unit } else discard = true }
    BackHandler(changed.isNotEmpty()) { discard = true }
    ScreenScaffold(
        Logic.dateText(w.date), { leave() },
        actions = {
            TextButton({ vm.saveSets(list.map { now(it) }) { nav.popBackStack(); snack.show("Workout updated") } }, Modifier.testTag("edit_save"), enabled = changed.isNotEmpty()) { Text("Save", style = MaterialTheme.typography.labelLarge) }
        },
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
            list.groupBy { it.itemId }.values.forEach { group ->
                val ex = Library[group.first().exerciseId]
                SectionHeader(ex.name)
                GroupColumn {
                    group.forEachIndexed { i, raw ->
                        val x = now(raw)
                        GroupRow(i, group.size, "Set ${x.setNo}", trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(sp.s)) {
                                if (ex.kind == Kind.WEIGHT) Field(Logic.kg(x.weight), "Weight, set ${x.setNo}", "edit_kg_${x.id}") { type = "k${x.id}" }
                                Field(if (ex.kind == Kind.TIME) "${x.reps} s" else "${x.reps} reps", if (ex.kind == Kind.TIME) "Seconds, set ${x.setNo}" else "Reps, set ${x.setNo}", "edit_reps_${x.id}") { type = "r${x.id}" }
                            }
                        })
                    }
                }
            }
            Spacer(Modifier.height(sp.l))
            BigButton("Delete workout", { delete = true }, Modifier.fillMaxWidth().testTag("edit_delete"), Btn.OUTLINE, R.drawable.ic_delete)
            Spacer(Modifier.height(sp.xl))
        }
    }
    val t = type
    val target = t?.let { k -> list.firstOrNull { it.id == k.drop(1).toLong() } }?.let { now(it) }
    if (t != null && target != null) {
        val kg = t.startsWith("k")
        NumberDialog(if (kg) "Weight in kg" else "Reps", if (kg) target.weight else target.reps.toDouble(), if (kg) 0.0..MAX_KG else 1.0..MAX_REPS, kg, { type = null }) { v ->
            changed = HashMap(changed).apply { put(target.id, if (kg) "$v|${target.reps}" else "${target.weight}|${v.toInt()}") }
        }
    }
    if (discard) ConfirmDialog("Leave without saving?", "Your changes to this workout will be lost.", "Leave", { discard = false }) { changed = hashMapOf(); nav.popBackStack() }
    if (delete) ConfirmDialog("Delete this workout?", "All its sets are removed from your history and graphs. This can not be undone.", "Delete", { delete = false }) {
        vm.deleteWorkout(id) { nav.popBackStack(); snack.show("Workout deleted") }
    }
}

@Composable
private fun Field(text: String, label: String, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.widthIn(min = Dimens.setField).heightIn(min = Dimens.touchTarget).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(role = Role.Button, onClickLabel = "Change", onClick = onClick).semantics { contentDescription = "$label: $text" }.padding(horizontal = LocalSpacing.current.s).testTag(tag),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics { }) }
}
