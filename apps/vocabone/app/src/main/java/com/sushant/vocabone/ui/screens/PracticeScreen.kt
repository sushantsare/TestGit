package com.sushant.vocabone.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.vocabone.R
import com.sushant.vocabone.data.QType
import com.sushant.vocabone.ui.AppVm
import com.sushant.vocabone.ui.LocalNav
import com.sushant.vocabone.ui.components.Group
import com.sushant.vocabone.ui.components.GroupPos
import com.sushant.vocabone.ui.components.GroupedItem
import com.sushant.vocabone.ui.components.ItemRow
import com.sushant.vocabone.ui.components.LeadIcon
import com.sushant.vocabone.ui.components.TabTitle
import com.sushant.vocabone.ui.go
import com.sushant.vocabone.ui.theme.LocalSemanticColors
import com.sushant.vocabone.ui.theme.LocalSpacing

const val MIN_QUIZ_WORDS = 4

@Composable
fun PracticeScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val p by vm.progress.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val enough = p.words >= MIN_QUIZ_WORDS
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().verticalScroll(rememberScrollState())) {
        TabTitle(stringResource(R.string.nav_practice))
        StreakLine(p.streak, p.revisedToday, p.goal)
        // due card (plain: his pick — nothing on this screen stands out; only its button is filled)
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = sp.l, vertical = sp.m)) {
            Column(Modifier.padding(sp.l + sp.xs)) {
                if (p.due > 0) {
                    Text(p.due.toString(), style = MaterialTheme.typography.displayMedium, modifier = Modifier.testTag("due_count"))
                    Text(stringResource(R.string.due_today), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(sp.l))
                    Button(onClick = { nav.go("flash") }, modifier = Modifier.testTag("revise_now")) {
                        Icon(painterResource(R.drawable.ic_play_arrow_filled), null)
                        Spacer(Modifier.width(sp.s))
                        Text(stringResource(R.string.revise_now))
                    }
                } else {
                    Text(stringResource(if (p.words == 0) R.string.no_words_to_revise else R.string.nothing_due), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(sp.m))
                    FilledTonalButton(onClick = { nav.go(if (p.words == 0) "edit?id=0&word=" else "setup_quiz?exam=false") }, modifier = Modifier.testTag("revise_now")) {
                        Text(stringResource(if (p.words == 0) R.string.add_word else R.string.quick_quiz))
                    }
                }
            }
        }
        Group(Modifier.padding(horizontal = sp.l)) {
            val q = s.quiz
            val res = LocalContext.current.resources
            val types = q.types.sortedBy { it.ordinal }.joinToString(", ") { res.getString(typeLabel(it)).lowercase() }
            GroupedItem(GroupPos.FIRST, onClick = if (enough) ({ nav.go("setup_quiz?exam=false") }) else null, modifier = Modifier.testTag("open_quiz")) {
                ItemRow(stringResource(R.string.quick_quiz), if (enough) pluralStringResource(R.plurals.n_questions, q.count, q.count) + " · " + types else stringResource(R.string.need_four_words),
                    lead = { LeadIcon(R.drawable.ic_bolt) }, trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
            }
            GroupedItem(GroupPos.MIDDLE, onClick = { nav.go("mistakes") }, modifier = Modifier.testTag("open_mistakes")) {
                ItemRow(stringResource(R.string.practise_mistakes), pluralStringResource(R.plurals.mistakes_to_fix, p.mistakes, p.mistakes),
                    lead = { LeadIcon(R.drawable.ic_replay) }, trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
            }
            GroupedItem(GroupPos.LAST, onClick = if (enough) ({ nav.go("setup_quiz?exam=true") }) else null, modifier = Modifier.testTag("open_exam")) {
                ItemRow(stringResource(R.string.exam_mode), stringResource(if (enough) R.string.exam_mode_sub else R.string.need_four_words),
                    lead = { LeadIcon(R.drawable.ic_timer) }, trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
            }
        }
        Spacer(Modifier.height(sp.xl))
    }
}

@Composable
fun StreakLine(streak: Int, today: Int, goal: Int) {
    val sp = LocalSpacing.current
    Row(Modifier.padding(horizontal = sp.l + sp.xs), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_local_fire_department_filled), null, tint = LocalSemanticColors.current.streak, modifier = Modifier.size(sp.l + sp.xxs))
        Spacer(Modifier.width(sp.s - sp.xxs))
        Text(stringResource(R.string.streak_line, streak, today, goal), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun typeLabel(t: QType) = when (t) { QType.SYNONYM -> R.string.type_synonym;
    QType.ANTONYM -> R.string.type_antonym;
    QType.REVERSE -> R.string.type_reverse;
    QType.ODD -> R.string.type_odd }
