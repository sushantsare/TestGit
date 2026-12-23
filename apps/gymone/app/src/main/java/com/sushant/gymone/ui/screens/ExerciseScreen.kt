package com.sushant.gymone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.gymone.R
import com.sushant.gymone.data.Exercise
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Logic
import com.sushant.gymone.ui.AppVm
import com.sushant.gymone.ui.GymData
import com.sushant.gymone.ui.LocalNav
import com.sushant.gymone.ui.LocalSnack
import com.sushant.gymone.ui.WhiteBarIcons
import com.sushant.gymone.ui.components.AppCard
import com.sushant.gymone.ui.components.DayRow
import com.sushant.gymone.ui.components.GroupRow
import com.sushant.gymone.ui.components.ModelSlider
import com.sushant.gymone.ui.components.ModelView
import com.sushant.gymone.ui.components.Models
import com.sushant.gymone.ui.components.RoundButton
import com.sushant.gymone.ui.components.SectionHeader
import com.sushant.gymone.ui.components.rememberHaptics
import com.sushant.gymone.ui.components.rememberModelState
import com.sushant.gymone.ui.go
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.HeroShapes
import com.sushant.gymone.ui.theme.LocalAppColors
import com.sushant.gymone.ui.theme.LocalSpacing


@Composable
fun ExerciseScreen(vm: AppVm, id: String) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val data by vm.data.collectAsStateWithLifecycle()
    WhiteBarIcons()
    if (!Library.has(id)) { LaunchedEffect(Unit) { nav.popBackStack() }; return }
    val d = data ?: return
    ExerciseContent(
        Library[id], d, onBack = { nav.popBackStack() }, onFav = { vm.favourite(id, it) },
        onDay = { day ->
            val old = d.plan.filter { it.day == day && it.exerciseId == id }
            vm.toggleDay(day, id) { added ->
                // removing can throw away his own sets and reps, so it can be undone; adding shows itself
                if (!added) snack.show("Removed from ${Library.dayNames[day - 1]}", "Undo") { old.forEach { vm.savePlan(it) } }
            }
        },
        onStrength = { nav.go("strength/$id") },
    )
}

@Composable
fun ExerciseContent(ex: Exercise, d: GymData, onBack: () -> Unit, onFav: (Boolean) -> Unit, onDay: (Int) -> Unit, onStrength: () -> Unit) {
    val sp = LocalSpacing.current
    val c = LocalAppColors.current
    val h = rememberHaptics()
    val state = rememberModelState(ex.id)
    val film = Models.has(LocalContext.current, ex.id)
    val fav = ex.id in d.favourites
    var full by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(Dimens.exerciseHero).clip(HeroShapes.workout).background(c.hero)) {
                ModelView(ex.id, ex.name, Modifier.fillMaxSize().padding(bottom = if (film) Dimens.stepper else Dimens.zero).statusBarsPadding().clickable(onClickLabel = "Full screen") { full = true }, state, active = !full)
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(sp.s)) {
                    IconButton(onBack, Modifier.testTag("back")) { Icon(painterResource(R.drawable.ic_arrow_back), "Back", tint = c.onHero) }
                    Spacer(Modifier.weight(1f))
                    IconButton({ h.tick(); onFav(!fav) }, Modifier.testTag("favourite")) {
                        Icon(painterResource(if (fav) R.drawable.ic_star_filled else R.drawable.ic_star), if (fav) "Remove from favourites" else "Add to favourites", tint = if (fav) c.ice else c.onHero)
                    }
                }
                if (film) {
                    Row(Modifier.align(Alignment.BottomCenter).padding(sp.m), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.m)) {
                        RoundButton(if (state.playing) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled, if (state.playing) "Pause" else "Play", "model_play", bg = c.ice, fg = c.onIce) { state.playing = !state.playing }
                        ModelSlider(state, Modifier.weight(1f))
                        SpeedButton(state)
                    }
                }
            }
            Column(Modifier.padding(horizontal = sp.screen)) {
                Column(Modifier.padding(horizontal = sp.xs, vertical = sp.m)) {
                    Text(ex.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = sp.s).semantics { heading() })
                    Muscles(ex, ex.equip.label)
                }
                SectionHeader("Add to day", Modifier.padding(top = Dimens.zero))
                DayRow(d.plan.filter { it.exerciseId == ex.id }.map { it.day }.toSet(), "add_day", onTap = onDay)
                SectionHeader("Form tips")
                AppCard { Tips(ex, Modifier.padding(horizontal = Dimens.zero)) }
                val last = d.last(ex.id)
                if (last != null) {
                    SectionHeader("Your progress")
                    GroupRow(
                        0, 1, "Last time, ${Logic.dateText(last.date)}", Logic.setLine(ex.kind, last.sets), Modifier.testTag("open_strength"), onClick = onStrength,
                        trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    )
                }
                Spacer(Modifier.height(sp.xl))
            }
        }
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(c.hero))
        if (full) FullModel(ex.id) { full = false }
    }
}
