@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.vocabone.ui.screens

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberBottomSheetState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sushant.vocabone.App
import com.sushant.vocabone.R
import com.sushant.vocabone.data.AutoFill
import com.sushant.vocabone.data.Diagnostics
import com.sushant.vocabone.data.FillResult
import com.sushant.vocabone.data.MeaningDraft
import com.sushant.vocabone.data.PendingFill
import com.sushant.vocabone.data.SuggestedMeaning
import com.sushant.vocabone.data.Suggestions
import com.sushant.vocabone.data.WordDraft
import com.sushant.vocabone.data.mergeSuggestions
import com.sushant.vocabone.data.normalize
import com.sushant.vocabone.data.toDraft
import com.sushant.vocabone.ui.AppVm
import com.sushant.vocabone.ui.LocalNav
import com.sushant.vocabone.ui.LocalSnack
import com.sushant.vocabone.ui.components.Caption
import com.sushant.vocabone.ui.components.ChipWrap
import com.sushant.vocabone.ui.components.Relation
import com.sushant.vocabone.ui.components.VTopBar
import com.sushant.vocabone.ui.go
import com.sushant.vocabone.ui.theme.LocalSemanticColors
import com.sushant.vocabone.ui.theme.LocalSpacing
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class FillState { IDLE, LOADING }

val POS_LIST = listOf("noun", "verb", "adjective", "adverb", "preposition", "conjunction", "pronoun", "interjection", "phrase")

/** Editor state survives rotation and process death (SavedStateHandle, JSON). */
class EditVm(application: Application, private val saved: SavedStateHandle) : AndroidViewModel(application) {
    private val app = application as App
    private val json = Json { ignoreUnknownKeys = true }
    val editId: Long = saved.get<Long>("id") ?: 0L
    private val prefill: String = saved.get<String>("word").orEmpty()

    private val _draft = MutableStateFlow(saved.get<String>("draft")?.let { runCatching { json.decodeFromString(WordDraft.serializer(), it) }.getOrNull() } ?: WordDraft(text = prefill))
    val draft: StateFlow<WordDraft> = _draft

    // the starting point for "Discard changes?" survives process death too
    private var original: WordDraft = saved.get<String>("original")?.let { runCatching { json.decodeFromString(WordDraft.serializer(), it) }.getOrNull() } ?: _draft.value
        set(v) {
            field = v
            saved["original"] = json.encodeToString(WordDraft.serializer(), v)
        }

    /** Text typed in a synonym/antonym "+ Add" field but not confirmed yet, by field tag (syn_0, ant_1…). */
    private val _typing = MutableStateFlow<Map<String, String>>(
        saved.get<String>("typing")?.let { runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull() }.orEmpty(),
    )
    val typing: StateFlow<Map<String, String>> = _typing
    fun setTyping(tag: String, text: String) {
        _typing.value = _typing.value + (tag to text)
        saved["typing"] = json.encodeToString(_typing.value)
    }

    /** Adds every unconfirmed term to its meaning, so Save never drops what was typed. */
    private fun flushTyping() {
        val t = _typing.value.filterValues { it.isNotBlank() }
        if (t.isEmpty()) return
        fun parts(tag: String) = t[tag].orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
        set(
            _draft.value.copy(
                meanings = _draft.value.meanings.mapIndexed { i, m ->
                    m.copy(
                        synonyms = (m.synonyms + parts("syn_$i")).distinctBy(::normalize),
                        antonyms = (m.antonyms + parts("ant_$i")).distinctBy(::normalize),
                    )
                },
            ),
        )
        _typing.value = emptyMap()
        saved["typing"] = json.encodeToString(_typing.value)
    }
    private val _fill = MutableStateFlow(FillState.IDLE)
    val fill: StateFlow<FillState> = _fill
    private val _suggestions = MutableStateFlow<Suggestions?>(null)
    val suggestions: StateFlow<Suggestions?> = _suggestions
    private val _duplicateId = MutableStateFlow<Long?>(null)
    val duplicateId: StateFlow<Long?> = _duplicateId
    var loaded = editId == 0L
        private set

    init {
        viewModelScope.launch {
            if (editId != 0L && saved.get<String>("draft") == null) {
                app.repo.get(editId)?.let { w ->
                    set(w.toDraft())
                    original = w.toDraft()
                }
                // suggestions fetched in the background for a word saved offline
                app.repo.pendingFor(editId)?.let { _suggestions.value = it }
            }
            loaded = true
            checkDuplicate()
        }
    }

    val dirty get() = _draft.value != original || _typing.value.values.any { it.isNotBlank() }

    fun set(d: WordDraft) { _draft.value = d
        saved["draft"] = json.encodeToString(WordDraft.serializer(), d) }
    fun setText(t: String) { set(_draft.value.copy(text = t))
        viewModelScope.launch { checkDuplicate() } }
    fun setMeaning(i: Int, m: MeaningDraft) = set(_draft.value.copy(meanings = _draft.value.meanings.toMutableList().also { it[i] = m }))
    fun addMeaning() = set(_draft.value.copy(meanings = _draft.value.meanings + MeaningDraft()))
    fun removeMeaning(i: Int) = set(_draft.value.copy(meanings = _draft.value.meanings.toMutableList().also { it.removeAt(i) }.ifEmpty { listOf(MeaningDraft()) }))

    private suspend fun checkDuplicate() {
        val t = _draft.value.text
        val hit = if (normalize(t).isEmpty()) null else app.repo.findByText(t)
        _duplicateId.value = hit?.id?.takeIf { it != editId }
    }

    /** Runs auto-fill. Offline: the word is saved with "Details pending" and fetched later. */
    fun autoFill(onResult: (FillResult) -> Unit) = viewModelScope.launch {
        val word = _draft.value.text.trim()
        if (word.isEmpty()) return@launch
        _fill.value = FillState.LOADING
        val r = AutoFill.fetch(word)
        _fill.value = FillState.IDLE
        if (r is FillResult.Found) _suggestions.value = r.s
        Diagnostics.count(app, "autofill_" + r::class.simpleName.orEmpty().lowercase())
        onResult(r)
    }

    fun applySuggestions(picked: List<SuggestedMeaning>) {
        set(_draft.value.mergeSuggestions(picked))
        _suggestions.value = null
        if (editId != 0L) viewModelScope.launch { app.repo.clearPending(editId) }
    }

    /** Closing the sheet without adding counts as reviewed: the word is no longer "Details pending". */
    fun dismissSuggestions() {
        _suggestions.value = null
        if (editId != 0L) viewModelScope.launch { app.repo.clearPending(editId) }
    }

    /** Saves; [pending] marks a word saved offline for background auto-fill. */
    fun save(pending: Boolean = false, done: (Long) -> Unit) = viewModelScope.launch {
        flushTyping()
        val id = app.repo.save(_draft.value, pending)
        if (id > 0) {
            original = _draft.value
            Diagnostics.count(app, "word_saved")
            if (pending) PendingFill.enqueue(app)
        }
        done(id)
    }
}

@Composable
fun EditWordScreen(appVm: AppVm, vm: EditVm = viewModel()) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val sp = LocalSpacing.current
    val d by vm.draft.collectAsStateWithLifecycle()
    val fill by vm.fill.collectAsStateWithLifecycle()
    val sug by vm.suggestions.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val dup by vm.duplicateId.collectAsStateWithLifecycle()
    val settings by appVm.settings.collectAsStateWithLifecycle()
    val typing by vm.typing.collectAsStateWithLifecycle()
    var askDiscard by rememberSaveable { mutableStateOf(false) }
    var tried by rememberSaveable { mutableStateOf(false) }
    val savedMsg = stringResource(R.string.word_saved)
    val offlineMsg = stringResource(R.string.autofill_offline)
    val noneMsg = stringResource(R.string.autofill_none)
    val errMsg = stringResource(R.string.autofill_error)
    val retry = stringResource(R.string.retry)

    val wordFocus = remember { FocusRequester() }

    fun leave() {
        if (vm.dirty) { askDiscard = true } else { nav.popBackStack() }
    }
    BackHandler { leave() }

    fun doSave() {
        tried = true
        if (d.text.isBlank()) {
            // nothing saved: move focus to the empty word field (its error is announced)
            runCatching { wordFocus.requestFocus() }
            return
        }
        if (dup != null) return
        vm.save { id ->
            if (id > 0) { nav.popBackStack()
                snack.show(savedMsg) }
        }
    }

    // opened from another app's text selection with a word: start auto-fill right away
    LaunchedEffect(Unit) {
        if (vm.editId == 0L && d.text.isNotBlank() && settings.autofill && d.meanings.all { it.isBlank }) {
            vm.autoFill { r -> if (r == FillResult.Offline) snack.show(offlineMsg) }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().imePadding()) {
        VTopBar(
            stringResource(if (vm.editId == 0L) R.string.add_word else R.string.edit_word),
            navIcon = R.drawable.ic_close, navLabel = R.string.close, onNav = { leave() },
        ) {
            Button(onClick = { doSave() }, modifier = Modifier.padding(end = sp.s).testTag("save")) { Text(stringResource(R.string.save)) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = sp.l).navigationBarsPadding()) {
            // word field with Auto-fill inside
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = sp.wordFieldHeight).padding(end = sp.s)) {
                    TextField(
                        value = d.text, onValueChange = vm::setText, singleLine = true,
                        textStyle = MaterialTheme.typography.titleLarge,
                        placeholder = { Text(stringResource(R.string.word_field), style = MaterialTheme.typography.titleLarge) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, capitalization = KeyboardCapitalization.Sentences),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                        ),
                        isError = tried && d.text.isBlank(),
                        modifier = Modifier.weight(1f).focusRequester(wordFocus).testTag("field_word"),
                    )
                    if (settings.autofill) {
                        Button(
                            onClick = {
                                if (d.text.isBlank()) { tried = true
                                    return@Button }
                                // close the keyboard first: a panel opening while it moves gets out-of-place tap areas
                                focusManager.clearFocus()
                                keyboard?.hide()
                                vm.autoFill { r ->
                                    when (r) {
                                        FillResult.Offline -> {
                                            // save now with "Details pending"; suggestions arrive later for review
                                            if (dup == null) {
                                                vm.save(pending = true) { id ->
                                                    if (id > 0) { nav.popBackStack()
                                                        snack.show(offlineMsg) }
                                                }
                                            } else {
                                                snack.show(offlineMsg)
                                            }
                                        }

                                        FillResult.NotFound -> snack.show(noneMsg)

                                        FillResult.Error -> snack.show(errMsg, retry) { vm.autoFill { } }

                                        is FillResult.Found -> Unit
                                    }
                                }
                            },
                            enabled = fill == FillState.IDLE,
                            modifier = Modifier.testTag("autofill"),
                        ) {
                            if (fill == FillState.LOADING) LoadingIndicator(Modifier.size(sp.l + sp.xs)) else Icon(painterResource(R.drawable.ic_auto_awesome), null)
                            Spacer(Modifier.width(sp.s))
                            Text(stringResource(R.string.auto_fill))
                        }
                    }
                }
            }
            when {
                tried && d.text.isBlank() -> Text(
                    stringResource(R.string.word_required), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = sp.l, top = sp.xs).semantics { liveRegion = LiveRegionMode.Polite },
                )

                dup != null -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = sp.l, top = sp.xxs)) {
                    Text(
                        stringResource(R.string.already_saved, d.text.trim()), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    TextButton(onClick = {
                        nav.popBackStack()
                        nav.go("word/$dup")
                    }, modifier = Modifier.testTag("open_duplicate")) { Text(stringResource(R.string.open)) }
                }
            }
            d.meanings.forEachIndexed { i, m ->
                MeaningCard(m, canDelete = d.meanings.size > 1, index = i, typing = typing, onTyping = vm::setTyping, onChange = { vm.setMeaning(i, it) }, onDelete = { vm.removeMeaning(i) })
            }
            TextButton(onClick = { vm.addMeaning() }, modifier = Modifier.padding(top = sp.s).testTag("add_meaning")) {
                Icon(painterResource(R.drawable.ic_add), null)
                Spacer(Modifier.width(sp.s))
                Text(stringResource(R.string.add_meaning))
            }
            Spacer(Modifier.height(sp.xxl))
        }
    }

    val s = sug
    if (s != null) {
        // also when the panel opens by itself (suggestions fetched in the background)
        LaunchedEffect(s) {
            focusManager.clearFocus()
            keyboard?.hide()
        }
        SuggestionsSheet(s, onAdd = { vm.applySuggestions(it) }, onDismiss = { vm.dismissSuggestions() })
    }

    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(stringResource(R.string.discard_title)) },
            confirmButton = {
                TextButton(onClick = {
                    askDiscard = false
                    nav.popBackStack()
                }, modifier = Modifier.testTag("discard")) { Text(stringResource(R.string.discard)) }
            },
            dismissButton = { TextButton(onClick = { askDiscard = false }) { Text(stringResource(R.string.keep_editing)) } },
        )
    }
}

@Composable
private fun MeaningCard(
    m: MeaningDraft,
    canDelete: Boolean,
    index: Int,
    typing: Map<String, String>,
    onTyping: (String, String) -> Unit,
    onChange: (MeaningDraft) -> Unit,
    onDelete: () -> Unit,
) {
    val sp = LocalSpacing.current
    var posMenu by remember { mutableStateOf(false) }
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(top = sp.m)) {
        Column(Modifier.padding(horizontal = sp.l, vertical = sp.m)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    Surface(
                        onClick = { posMenu = true }, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.heightIn(min = sp.xxxl).testTag("pos_$index"),
                    ) {
                        Row(Modifier.padding(start = sp.l - sp.xxs, end = sp.s), verticalAlignment = Alignment.CenterVertically) {
                            Text(m.pos.ifBlank { stringResource(R.string.part_of_speech) }, style = MaterialTheme.typography.labelLarge)
                            Icon(painterResource(R.drawable.ic_arrow_drop_down), null)
                        }
                    }
                    DropdownMenu(expanded = posMenu, onDismissRequest = { posMenu = false }) {
                        POS_LIST.forEach { p ->
                            DropdownMenuItem(text = { Text(p) }, onClick = {
                                posMenu = false
                                onChange(m.copy(pos = p))
                            })
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (canDelete) IconButton(onClick = onDelete) { Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.remove)) }
            }
            OutlinedTextField(
                value = m.definition, onValueChange = { onChange(m.copy(definition = it)) }, label = { Text(stringResource(R.string.definition)) },
                modifier = Modifier.fillMaxWidth().padding(top = sp.s).testTag("field_meaning_$index"),
            )
            OutlinedTextField(
                value = m.example, onValueChange = { onChange(m.copy(example = it)) }, label = { Text(stringResource(R.string.example)) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                modifier = Modifier.fillMaxWidth().padding(top = sp.s).testTag("field_example_$index"),
            )
            Caption(stringResource(R.string.synonyms))
            TermEditor(m.synonyms, Relation.SYN, "syn_$index", typing["syn_$index"].orEmpty(), { onTyping("syn_$index", it) }) { onChange(m.copy(synonyms = it)) }
            Caption(stringResource(R.string.antonyms))
            TermEditor(m.antonyms, Relation.ANT, "ant_$index", typing["ant_$index"].orEmpty(), { onTyping("ant_$index", it) }) { onChange(m.copy(antonyms = it)) }
        }
    }
}

/** Input chips with × to remove, plus a dashed "+ Add" chip that opens an inline field (IME Done adds). */
@Composable
private fun TermEditor(terms: List<String>, rel: Relation, tag: String, text: String, onText: (String) -> Unit, onChange: (List<String>) -> Unit) {
    val sp = LocalSpacing.current
    val sem = LocalSemanticColors.current
    var adding by rememberSaveable(tag) { mutableStateOf(text.isNotEmpty()) }
    val (bg, fg) = if (rel == Relation.SYN) sem.synContainer to sem.onSynContainer else sem.antContainer to sem.onAntContainer
    val removeLabel = stringResource(R.string.remove)
    ChipWrap {
        terms.forEach { t ->
            // only the × removes a term (a stray tap on the chip itself does nothing); the × fills the chip height
            Row(
                Modifier.heightIn(min = sp.inputChipHeight).clip(MaterialTheme.shapes.extraSmall).background(bg)
                    .padding(start = sp.m - sp.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(if (rel == Relation.SYN) R.drawable.ic_drag_handle else R.drawable.ic_swap_horiz), null, tint = fg, modifier = Modifier.size(sp.chipIcon + sp.xxs))
                Spacer(Modifier.width(sp.xs))
                Text(t, color = fg, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                Box(
                    Modifier.size(sp.inputChipHeight).clickable(role = Role.Button, onClickLabel = removeLabel) { onChange(terms - t) }
                        .semantics { contentDescription = "$removeLabel $t" }.testTag("remove_${tag}_$t"),
                    contentAlignment = Alignment.Center,
                ) { Icon(painterResource(R.drawable.ic_close), null, tint = fg, modifier = Modifier.size(sp.chipIcon + sp.xxs)) }
            }
        }
        if (!adding) {
            Surface(
                onClick = { adding = true }, shape = MaterialTheme.shapes.extraSmall, color = Color.Transparent,
                border = BorderStroke(sp.xxs / 2, MaterialTheme.colorScheme.outline),
                modifier = Modifier.heightIn(min = sp.inputChipHeight).testTag("add_$tag"),
            ) {
                Row(Modifier.padding(horizontal = sp.m - sp.xxs), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_add), null, modifier = Modifier.size(sp.chipIcon + sp.xxs))
                    Spacer(Modifier.width(sp.xs))
                    Text(stringResource(R.string.add_chip), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
    if (adding) {
        fun commit() {
            val parts = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.isNotEmpty()) onChange((terms + parts).distinctBy(::normalize))
            onText("")
            adding = false
        }
        OutlinedTextField(
            value = text, onValueChange = onText, singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { commit() }),
            trailingIcon = { IconButton(onClick = { commit() }) { Icon(painterResource(R.drawable.ic_check), stringResource(R.string.add_chip)) } },
            modifier = Modifier.fillMaxWidth().padding(top = sp.s).testTag("input_$tag"),
        )
    }
}

/** Auto-fill suggestions: tap chips to keep/remove (colour only, no checkmark, width never changes). */
@Composable
private fun SuggestionsSheet(s: Suggestions, onAdd: (List<SuggestedMeaning>) -> Unit, onDismiss: () -> Unit) {
    val sp = LocalSpacing.current
    // top 3 synonyms + top 2 antonyms of each meaning preselected
    var keepMeaning by remember(s) { mutableStateOf(s.meanings.map { true }) }
    var keepSyn by remember(s) { mutableStateOf(s.meanings.map { m -> m.synonyms.take(3).toSet() }) }
    var keepAnt by remember(s) { mutableStateOf(s.meanings.map { m -> m.antonyms.take(2).toSet() }) }
    val count = s.meanings.indices.filter { keepMeaning[it] }.sumOf { keepSyn[it].size + keepAnt[it].size }
    // opens fully at once so "Add selected" is never pushed below the screen
    // (official replacement for the deprecated rememberModalBottomSheetState(skipPartiallyExpanded = true))
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = sp.l).padding(bottom = sp.xl).navigationBarsPadding()) {
            Text(stringResource(R.string.suggestions_for, s.word), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.suggestions_hint, androidx.compose.ui.res.pluralStringResource(R.plurals.meanings_found, s.meanings.size, s.meanings.size)),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = sp.xxs, bottom = sp.s),
            )
            s.meanings.forEachIndexed { i, m ->
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(top = sp.s)) {
                    Row(Modifier.padding(sp.m), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(listOf(m.pos, m.definition).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                            if (m.example.isNotBlank()) Text("“${m.example}”", style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = keepMeaning[i], onCheckedChange = { on -> keepMeaning = keepMeaning.toMutableList().also { it[i] = on } }, modifier = Modifier.testTag("keep_meaning_$i"))
                    }
                }
                if (keepMeaning[i]) {
                    if (m.synonyms.isNotEmpty()) {
                        Caption(stringResource(R.string.synonyms))
                        ChipWrap { m.synonyms.forEachIndexed { j, t -> PickChip(t, Relation.SYN, t in keepSyn[i], "pick_syn_${i}_$j") { keepSyn = keepSyn.toMutableList().also { l -> l[i] = if (t in l[i]) l[i] - t else l[i] + t } } } }
                    }
                    if (m.antonyms.isNotEmpty()) {
                        Caption(stringResource(R.string.antonyms))
                        ChipWrap { m.antonyms.forEachIndexed { j, t -> PickChip(t, Relation.ANT, t in keepAnt[i], "pick_ant_${i}_$j") { keepAnt = keepAnt.toMutableList().also { l -> l[i] = if (t in l[i]) l[i] - t else l[i] + t } } } }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = sp.l), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                Button(
                    onClick = {
                        onAdd(s.meanings.indices.filter { keepMeaning[it] }.map { i -> s.meanings[i].copy(synonyms = s.meanings[i].synonyms.filter { it in keepSyn[i] }, antonyms = s.meanings[i].antonyms.filter { it in keepAnt[i] }) })
                    },
                    modifier = Modifier.testTag("add_selected"),
                ) { Text(stringResource(R.string.add_selected, count)) }
            }
        }
    }
}

@Composable
private fun PickChip(text: String, rel: Relation, on: Boolean, tag: String, onToggle: () -> Unit) {
    val sp = LocalSpacing.current
    val sem = LocalSemanticColors.current
    val (bg, fg) = if (rel == Relation.SYN) sem.synContainer to sem.onSynContainer else sem.antContainer to sem.onAntContainer
    Surface(
        onClick = onToggle, shape = MaterialTheme.shapes.extraSmall,
        color = if (on) bg else Color.Transparent,
        border = BorderStroke(sp.xxs / 2, if (on) Color.Transparent else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.heightIn(min = sp.inputChipHeight).semantics {
            selected = on
            role = Role.Checkbox
        }.testTag(tag),
    ) {
        Box(Modifier.padding(horizontal = sp.m), contentAlignment = Alignment.Center) {
            Text(text, color = if (on) fg else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
        }
    }
}
