package com.sushant.vocabone.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.vocabone.R
import com.sushant.vocabone.data.MistakeRules
import com.sushant.vocabone.data.NegMark
import com.sushant.vocabone.data.Negative
import com.sushant.vocabone.data.formatScoreX100
import com.sushant.vocabone.ui.AppVm
import com.sushant.vocabone.ui.LocalNav
import com.sushant.vocabone.ui.components.BottomCta
import com.sushant.vocabone.ui.components.EmptyState
import com.sushant.vocabone.ui.components.EmptyType
import com.sushant.vocabone.ui.components.FitText
import com.sushant.vocabone.ui.components.Group
import com.sushant.vocabone.ui.components.GroupPos
import com.sushant.vocabone.ui.components.GroupedItem
import com.sushant.vocabone.ui.components.ItemRow
import com.sushant.vocabone.ui.components.Label
import com.sushant.vocabone.ui.components.StatTiles
import com.sushant.vocabone.ui.components.TabTitle
import com.sushant.vocabone.ui.components.VTopBar
import com.sushant.vocabone.ui.components.groupPos
import com.sushant.vocabone.ui.go
import com.sushant.vocabone.ui.theme.LocalSemanticColors
import com.sushant.vocabone.ui.theme.LocalSpacing
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale

@Composable
fun ProgressScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val p by vm.progress.collectAsStateWithLifecycle()
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN")) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().verticalScroll(rememberScrollState())) {
        TabTitle(stringResource(R.string.nav_progress))
        // streak card (plain, his pick)
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = sp.l, vertical = sp.m)) {
            Row(Modifier.padding(sp.l + sp.xs), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(sp.ringSize), contentAlignment = Alignment.Center) {
                    val f = if (p.goal <= 0) 0f else (p.revisedToday.toFloat() / p.goal).coerceIn(0f, 1f)
                    CircularProgressIndicator(progress = { f }, modifier = Modifier.size(sp.ringSize), strokeWidth = sp.ringStroke, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
                    // shrinks inside the ring at large font sizes instead of spilling over it
                    FitText("${p.revisedToday}/${p.goal}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(sp.ringStroke + sp.xxs).testTag("goal_ring"))
                }
                Spacer(Modifier.width(sp.l))
                Column(Modifier.weight(1f)) {
                    Text(pluralStringResource(R.plurals.streak_days, p.streak, p.streak), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.testTag("streak"))
                    val left = (p.goal - p.revisedToday).coerceAtLeast(0)
                    Text(if (left == 0) stringResource(R.string.goal_met) else pluralStringResource(R.plurals.to_goal, left, left), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(sp.m))
                    Week(p.week)
                }
            }
        }
        Column(Modifier.padding(horizontal = sp.l)) {
            StatTiles(listOf(fmt.format(p.words) to stringResource(R.string.stat_words), fmt.format(p.mastered) to stringResource(R.string.stat_mastered), fmt.format(p.due) to stringResource(R.string.stat_due)))
            Label(stringResource(R.string.needs_work))
            GroupedItem(GroupPos.SINGLE, onClick = { nav.go("mistakes") }, modifier = Modifier.testTag("open_mistakes")) {
                ItemRow(stringResource(R.string.mistakes_list), pluralStringResource(R.plurals.mistakes_to_fix, p.mistakes, p.mistakes) + " · " + stringResource(R.string.mistakes_rule_short),
                    lead = { Icon(painterResource(R.drawable.ic_replay), null, tint = LocalSemanticColors.current.onAntContainer) },
                    trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
            }
            Label(stringResource(R.string.recent_tests))
            if (p.results.isEmpty()) {
                Text(stringResource(R.string.no_tests_yet), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = sp.xs))
            } else {
                val df = remember { SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH) }
                Group {
                    p.results.forEachIndexed { i, r ->
                        GroupedItem(groupPos(i, p.results.size)) {
                            val neg = NegMark.decode(r.negative)
                            ItemRow(
                                if (r.exam) pluralStringResource(R.plurals.result_exam_title, r.total, r.total) else stringResource(R.string.result_quiz_title, r.total),
                                df.format(Date(r.takenAt)) + if (r.exam && !neg.off) " · ${neg.label}" else "",
                                trailing = {
                                    Text(if (r.exam) "${formatScoreX100(r.netScoreX100)}/${r.total}" else "${r.correct}/${r.total}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(sp.xl))
        }
    }
}

@Composable
private fun Week(days: List<Boolean>) {
    val sp = LocalSpacing.current
    val today = LocalDate.now()
    val done = stringResource(R.string.cd_day_done)
    val notDone = stringResource(R.string.cd_day_missed)
    Row(horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
        days.forEachIndexed { i, on ->
            val d = today.minusDays((6 - i).toLong())
            val name = d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH)
            val full = d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            Box(
                Modifier.weight(1f).height(sp.xl + sp.s).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.small)
                    .semantics { contentDescription = "$full: " + if (on) done else notDone },
                contentAlignment = Alignment.Center,
            ) {
                // never colour alone: done days also carry a tick
                if (on) {
                    Icon(painterResource(R.drawable.ic_check), null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(sp.l))
                } else {
                    Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
fun MistakesScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val list by vm.mistakes.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    if (confirmClear) {
        // clearing every mistake at once is a bulk action, so it asks first
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.clear_mistakes_title)) },
            text = { Text(stringResource(R.string.clear_mistakes_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    vm.clearMistakes()
                }, modifier = Modifier.testTag("confirm_clear")) { Text(stringResource(R.string.clear_list)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        VTopBar(stringResource(R.string.mistakes), onNav = { nav.popBackStack() }) {
            if (list.isNotEmpty()) {
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.testTag("mistakes_menu")) { Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.more_options)) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(modifier = Modifier.testTag("clear_list"), text = { Text(stringResource(R.string.clear_list)) }, onClick = {
                            menu = false
                            confirmClear = true
                        })
                    }
                }
            }
        }
        if (list.isEmpty()) {
            Box(Modifier.weight(1f)) { EmptyState(EmptyType.CLEARED, stringResource(R.string.no_mistakes_title), stringResource(R.string.no_mistakes_body)) }
        } else {
            Text(stringResource(R.string.mistakes_rule), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = sp.l + sp.xs, vertical = sp.xs))
            val sem = LocalSemanticColors.current
            LazyColumn(Modifier.weight(1f).padding(horizontal = sp.l).testTag("mistakes_list"), verticalArrangement = Arrangement.spacedBy(sp.groupGap)) {
                itemsIndexed(list, key = { _, m -> m.mistake.wordId }) { i, m ->
                    GroupedItem(groupPos(i, list.size), onClick = { nav.go("word/${m.mistake.wordId}") }) {
                        val streak = m.mistake.correctStreak
                        ItemRow(
                            m.text, if (m.mistake.wrongAnswer.isNotBlank()) stringResource(R.string.you_chose, m.mistake.wrongAnswer) else null,
                            trailing = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(sp.xs - sp.xxs / 2),
                                    modifier = Modifier.semantics { contentDescription = "$streak / ${MistakeRules.TO_CLEAR}" },
                                ) {
                                    repeat(MistakeRules.TO_CLEAR) { k -> Box(Modifier.size(sp.dot).background(if (k < streak) sem.onSynContainer else MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)) }
                                }
                            },
                        )
                    }
                }
            }
            BottomCta(pluralStringResource(R.plurals.practise_n_mistakes, list.size, list.size), icon = R.drawable.ic_play_arrow_filled, tag = "practise_mistakes", enabled = list.isNotEmpty()) { nav.go("quiz?mode=mistakes") }
        }
    }
}
