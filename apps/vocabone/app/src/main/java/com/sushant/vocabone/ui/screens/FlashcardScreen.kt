package com.sushant.vocabone.ui.screens

import android.app.Application
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sushant.vocabone.App
import com.sushant.vocabone.R
import com.sushant.vocabone.data.Srs
import com.sushant.vocabone.data.WordFull
import com.sushant.vocabone.ui.LocalNav
import com.sushant.vocabone.ui.LocalSnack
import com.sushant.vocabone.ui.components.ChipWrap
import com.sushant.vocabone.ui.components.Relation
import com.sushant.vocabone.ui.components.RelationChip
import com.sushant.vocabone.ui.components.rememberHaptics
import com.sushant.vocabone.ui.theme.AppEffects
import com.sushant.vocabone.ui.theme.AppGestureSpecs
import com.sushant.vocabone.ui.theme.Dimens
import com.sushant.vocabone.ui.theme.FlashcardShape
import com.sushant.vocabone.ui.theme.LocalSemanticColors
import com.sushant.vocabone.ui.theme.LocalSpacing
import com.sushant.vocabone.ui.theme.rememberReducedMotion
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class FlashUi(val loading: Boolean = true, val cards: List<WordFull> = emptyList(), val index: Int = 0, val flipped: Boolean = false, val got: Int = 0, val missed: Int = 0) {
    val current get() = cards.getOrNull(index)
    val done get() = !loading && index >= cards.size
}

class FlashVm(application: Application, private val saved: SavedStateHandle) : AndroidViewModel(application) {
    private val app = application as App
    private val _ui = MutableStateFlow(FlashUi())
    val ui: StateFlow<FlashUi> = _ui

    init {
        viewModelScope.launch {
            val ids = saved.get<LongArray>("ids")
            val cards = if (ids != null) ids.toList().mapNotNull { app.repo.get(it) } else app.repo.due(SESSION_MAX)
            saved["ids"] = cards.map { it.word.id }.toLongArray()
            _ui.value = FlashUi(false, cards, saved.get<Int>("index") ?: 0, false, saved.get<Int>("got") ?: 0, saved.get<Int>("missed") ?: 0)
        }
    }

    fun flip() { _ui.value = _ui.value.copy(flipped = !_ui.value.flipped) }

    fun answer(got: Boolean) {
        val u = _ui.value
        val w = u.current ?: return
        viewModelScope.launch { app.repo.recordAnswer(w.word.id, got, null, schedule = true) }
        _ui.value = u.copy(index = u.index + 1, flipped = false, got = u.got + if (got) 1 else 0, missed = u.missed + if (got) 0 else 1)
        saved["index"] = _ui.value.index
        saved["got"] = _ui.value.got
        saved["missed"] = _ui.value.missed
    }

    private companion object { const val SESSION_MAX = 200 }
}

@Composable
fun FlashcardScreen(vm: FlashVm = viewModel()) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val sp = LocalSpacing.current
    val ui by vm.ui.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    val reduced = rememberReducedMotion()
    val summary = if (ui.done) pluralStringResource(R.plurals.session_summary, ui.got + ui.missed, ui.got + ui.missed, ui.got) else ""
    if (ui.done) {
        LaunchedEffect(Unit) {
            nav.popBackStack()
            if (ui.cards.isNotEmpty()) snack.show(summary)
        }
        return
    }
    val w = ui.current ?: return
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.xs), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.popBackStack() }, modifier = Modifier.testTag("back")) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close)) }
            Text(stringResource(R.string.card_count, ui.index + 1, ui.cards.size), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Spacer(Modifier.size(sp.xxxl))
        }
        LinearProgressIndicator(progress = { (ui.index + 1f) / ui.cards.size }, modifier = Modifier.fillMaxWidth().padding(horizontal = sp.l + sp.xs).height(sp.progressHeight))
        val rot by animateFloatAsState(if (ui.flipped) 180f else 0f, if (reduced) AppEffects.fade() else AppEffects.flip(), label = "flip")
        val drag = remember(ui.index) { Animatable(0f) }
        val scope = rememberCoroutineScope()
        val threshold = with(LocalDensity.current) { (sp.xxxl * 2).toPx() }
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = sp.xl, vertical = sp.l)
                .offset { IntOffset(drag.value.roundToInt(), 0) }
                .graphicsLayer {
                    rotationY = rot
                    cameraDistance = 12f * density
                    rotationZ = drag.value / 60f
                }
                .background(MaterialTheme.colorScheme.primaryContainer, FlashcardShape)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.tap_to_flip)) { vm.flip() }
                .pointerInput(ui.index) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val v = drag.value
                            if (abs(v) > threshold) { haptics.tick()
                                vm.answer(v > 0) } else {
                                scope.launch { drag.animateTo(0f, AppGestureSpecs.settle()) }
                            }
                        },
                        onDragCancel = { scope.launch { drag.animateTo(0f, AppGestureSpecs.settle()) } },
                    ) { ch, dx ->
                        ch.consume()
                        scope.launch { drag.snapTo(drag.value + dx) }
                    }
                }
                .testTag("flashcard"),
            contentAlignment = Alignment.Center,
        ) {
            val back = rot > 90f
            Column(
                Modifier.fillMaxSize().graphicsLayer { rotationY = if (back) 180f else 0f }.verticalScroll(rememberScrollState()).padding(sp.xl),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Text(w.word.text, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onPrimaryContainer, textAlign = TextAlign.Center)
                if (w.firstPos.isNotBlank()) Text(w.firstPos, style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onPrimaryContainer)
                if (back) {
                    Spacer(Modifier.height(sp.xl))
                    // every meaning of the word (numbered when there is more than one), as in the mockup
                    val defs = w.sorted.map { it.meaning }.filter { it.definition.isNotBlank() }
                    defs.forEachIndexed { i, m ->
                        val prefix = if (defs.size > 1) "${i + 1}. " else ""
                        val pos = if (defs.size > 1 && m.pos.isNotBlank()) " (${m.pos})" else ""
                        Text(
                            prefix + m.definition + pos, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center, modifier = Modifier.padding(top = if (i == 0) Dimens.zero else sp.s),
                        )
                    }
                    Spacer(Modifier.height(sp.l))
                    ChipWrap {
                        w.synonyms.take(4).forEach { RelationChip(it, Relation.SYN, large = true) }
                        w.antonyms.take(3).forEach { RelationChip(it, Relation.ANT, large = true) }
                    }
                }
                Spacer(Modifier.height(sp.xl))
                Text(stringResource(R.string.tap_to_flip), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        val sem = LocalSemanticColors.current
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.xl), horizontalArrangement = Arrangement.spacedBy(sp.m - sp.xxs)) {
            Button(
                onClick = {
                    haptics.reject()
                    vm.answer(false)
                }, colors = ButtonDefaults.buttonColors(containerColor = sem.antContainer, contentColor = sem.onAntContainer),
                modifier = Modifier.weight(1f).heightIn(min = sp.xxxl + sp.s).testTag("missed"),
            ) {
                Icon(painterResource(R.drawable.ic_close), null)
                Spacer(Modifier.width(sp.s))
                Text(stringResource(R.string.missed_it))
            }
            Button(
                onClick = {
                    haptics.confirm()
                    vm.answer(true)
                }, colors = ButtonDefaults.buttonColors(containerColor = sem.synContainer, contentColor = sem.onSynContainer),
                modifier = Modifier.weight(1f).heightIn(min = sp.xxxl + sp.s).testTag("got"),
            ) {
                Icon(painterResource(R.drawable.ic_check), null)
                Spacer(Modifier.width(sp.s))
                Text(stringResource(R.string.got_it))
            }
        }
        val nextDays = Srs.next(w.word.intervalDays, true)
        Text(
            stringResource(R.string.card_schedule_hint, pluralStringResource(R.plurals.days, nextDays, nextDays)),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = sp.m),
        )
    }
}
