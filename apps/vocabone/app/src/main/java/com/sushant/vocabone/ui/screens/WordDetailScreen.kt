package com.sushant.vocabone.ui.screens

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sushant.vocabone.App
import com.sushant.vocabone.R
import com.sushant.vocabone.data.WordFull
import com.sushant.vocabone.data.normalize
import com.sushant.vocabone.data.today
import com.sushant.vocabone.ui.LocalNav
import com.sushant.vocabone.ui.LocalSnack
import com.sushant.vocabone.ui.components.Caption
import com.sushant.vocabone.ui.components.ChipWrap
import com.sushant.vocabone.ui.components.Relation
import com.sushant.vocabone.ui.components.RelationChip
import com.sushant.vocabone.ui.components.VTopBar
import com.sushant.vocabone.ui.go
import com.sushant.vocabone.ui.theme.LocalSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WordVm(application: Application, saved: SavedStateHandle) : AndroidViewModel(application) {
    private val app = application as App
    val id: Long = saved.get<Long>("id") ?: 0L
    val word: StateFlow<WordFull?> = app.repo.observe(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Auto-fill suggestions fetched in the background for a word saved offline. */
    val suggestionsReady: StateFlow<Boolean> = app.repo.observePending(id).map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Synonyms/antonyms that are themselves saved words (normalized text → id), so their chips can open them. */
    val linked: StateFlow<Map<String, Long>> = word.map { w ->
        if (w == null) {
            emptyMap()
        } else {
            (w.synonyms + w.antonyms).mapNotNull { t -> app.repo.findByText(t)?.id?.takeIf { it != id }?.let { normalize(t) to it } }.toMap()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())
    fun delete(w: WordFull, done: () -> Unit) = app.appScope.launch {
        app.repo.delete(w.word.id)
        done()
    }
    fun restore(w: WordFull) = app.appScope.launch { app.repo.restore(w) }
}

@Composable
fun WordDetailScreen(id: Long, vm: WordVm = viewModel(key = "word_$id"), onBack: (() -> Unit)? = null) {
    val nav = LocalNav.current
    // in the tablet list-detail pane, "back" clears the selection instead of leaving the Words tab
    val goBack: () -> Unit = onBack ?: { nav.popBackStack() }
    val w by vm.word.collectAsStateWithLifecycle()
    // the word was deleted (e.g. from another screen or an import): leave its page instead of showing a blank one
    var seen by remember { mutableStateOf(false) }
    if (w != null) seen = true
    if (seen && w == null) LaunchedEffect(Unit) { goBack() }
    val linked by vm.linked.collectAsStateWithLifecycle()
    val ready by vm.suggestionsReady.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        val word = w
        var menu by remember { mutableStateOf(false) }
        val snack = LocalSnack.current
        val deleted = stringResource(R.string.word_deleted, word?.word?.text.orEmpty())
        val undo = stringResource(R.string.undo)
        VTopBar("", onNav = goBack) {
            if (word != null) {
                IconButton(onClick = { nav.go("edit?id=${word.word.id}&word=") }, modifier = Modifier.testTag("edit_word")) {
                    Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_word))
                }
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.testTag("word_menu")) { Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.more_options)) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete_word)) },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null) },
                            onClick = {
                                menu = false
                                // leave the page first, then offer Undo, then delete (in the app scope, so it outlives this page)
                                goBack()
                                snack.show(deleted, undo) { vm.restore(word) }
                                vm.delete(word) { }
                            },
                            modifier = Modifier.testTag("delete_word"),
                        )
                    }
                }
            }
        }
        if (word != null && ready) {
            // the editor opens the suggestions sheet for review straight away
            FilledTonalButton(
                onClick = { nav.go("edit?id=${word.word.id}&word=") },
                modifier = Modifier.padding(horizontal = LocalSpacing.current.l).testTag("suggestions_ready"),
            ) {
                Icon(painterResource(R.drawable.ic_auto_awesome), null)
                Spacer(Modifier.width(LocalSpacing.current.s))
                Text(stringResource(R.string.suggestions_ready))
            }
        }
        if (word != null) WordDetailContent(word, linked, onOpenWord = { nav.go("word/$it") })
    }
}

@Composable
fun WordDetailContent(w: WordFull, linked: Map<String, Long>, onOpenWord: (Long) -> Unit) {
    val sp = LocalSpacing.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = sp.xl)) {
        Text(w.word.text, style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(horizontal = sp.l + sp.xs).semantics { heading() }.testTag("detail_word"))
        val added = remember(w.word.createdAt) { SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(w.word.createdAt)) }
        Text(
            pluralStringResource(R.plurals.meaning_count, w.meanings.size, w.meanings.size) + " · " + stringResource(R.string.added_on, added),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = sp.l + sp.xs, vertical = sp.xs),
        )
        w.sorted.forEach { m ->
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = sp.l, vertical = sp.s - sp.xxs)) {
                Column(Modifier.padding(sp.l)) {
                    if (m.meaning.pos.isNotBlank()) {
                        Text(
                            m.meaning.pos, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.small).padding(horizontal = sp.m, vertical = sp.xs),
                        )
                    }
                    if (m.meaning.definition.isNotBlank()) Text(m.meaning.definition, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = sp.s + sp.xxs))
                    if (m.meaning.example.isNotBlank()) {
                        Text("“${m.meaning.example}”", style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = sp.s - sp.xxs))
                    }
                    if (m.synonyms.isNotEmpty()) { Caption(stringResource(R.string.synonyms))
                        ChipWrap { m.synonyms.forEach { t -> RelationChip(t, Relation.SYN, large = true, onOpen = linked[normalize(t)]?.let { id -> { onOpenWord(id) } }) } } }
                    if (m.antonyms.isNotEmpty()) { Caption(stringResource(R.string.antonyms))
                        ChipWrap { m.antonyms.forEach { t -> RelationChip(t, Relation.ANT, large = true, onOpen = linked[normalize(t)]?.let { id -> { onOpenWord(id) } }) } } }
                }
            }
        }
        val days = (w.word.dueDay - today()).coerceAtLeast(0)
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().padding(horizontal = sp.l, vertical = sp.s)) {
            Row(Modifier.padding(horizontal = sp.l, vertical = sp.m), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_event_repeat), null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(sp.m))
                val whenText = if (days == 0L) stringResource(R.string.revise_today) else pluralStringResource(R.plurals.in_days, days.toInt(), days.toInt())
                Text(stringResource(R.string.next_revision, whenText, pluralStringResource(R.plurals.answered_right, w.word.correctTotal, w.word.correctTotal)), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(sp.xl))
    }
}
