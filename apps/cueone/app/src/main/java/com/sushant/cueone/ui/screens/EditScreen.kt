@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.sushant.cueone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sushant.cueone.R
import com.sushant.cueone.data.Logic
import com.sushant.cueone.ui.AppVm
import com.sushant.cueone.ui.LocalNav
import com.sushant.cueone.ui.components.MainButton
import com.sushant.cueone.ui.components.PlainIcon
import com.sushant.cueone.ui.theme.Dimens
import com.sushant.cueone.ui.theme.LocalSpacing
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Saves by itself while he types and when he leaves. [startId] 0 is a new script. */
@OptIn(FlowPreview::class)
@Composable
fun EditScreen(vm: AppVm, startId: Long) {
    val nav = LocalNav.current
    var id by rememberSaveable { mutableLongStateOf(startId) }
    val title = rememberTextFieldState()
    val body = rememberTextFieldState()
    var loaded by rememberSaveable { mutableStateOf(startId == 0L) }
    val scope = rememberCoroutineScope()
    val now by rememberUpdatedState(Triple(id, loaded, Unit))

    LaunchedEffect(Unit) {
        if (!loaded) {
            vm.byId(id)?.let {
                title.setTextAndPlaceCursorAtEnd(it.title)
                body.edit {
                    replace(0, length, it.body)
                    selection = TextRange.Zero
                }
                body.undoState.clearHistory()
                title.undoState.clearHistory()
            }
            loaded = true
        }
        snapshotFlow { title.text.toString() to body.text.toString() }.debounce(SAVE_MS).collect { (t, b) -> id = vm.save(id, t, b) }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (now.second) scope.launch { id = vm.save(id, title.text.toString(), body.text.toString()) } }
    DisposableEffect(Unit) { onDispose { if (now.second) vm.saveLater(now.first, title.text.toString(), body.text.toString()) } }

    val empty = body.text.isBlank()
    EditContent(title, body, empty, onBack = { nav.popBackStack() }, onCamera = {
        scope.launch {
            id = vm.save(id, title.text.toString(), body.text.toString())
            if (id > 0) nav.navigate("camera/$id") { popUpTo("home") }
        }
    }, focusTitle = startId == 0L)
}

private const val SAVE_MS = 500L

@Composable
fun EditContent(title: TextFieldState, body: TextFieldState, empty: Boolean, onBack: () -> Unit, onCamera: () -> Unit, focusTitle: Boolean = false) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (focusTitle) runCatching { focus.requestFocus() } }
    Column(Modifier.fillMaxSize().background(cs.background).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).testTag("edit_screen"), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.xs, vertical = sp.s)) { PlainIcon(R.drawable.ic_arrow_back, stringResource(R.string.cd_back), "back", onClick = onBack) }
        Column(Modifier.weight(1f).widthIn(max = Dimens.contentMaxWidth).fillMaxWidth().padding(horizontal = sp.l + sp.xs)) {
            Field(title, stringResource(R.string.title), MaterialTheme.typography.headlineSmall, "field_title", Modifier.focusRequester(focus), TextFieldLineLimits.MultiLine(maxHeightInLines = 2), limit = MAX_TITLE)
            Spacer(Modifier.height(sp.m))
            Field(body, stringResource(R.string.script_hint), MaterialTheme.typography.bodyLarge, "field_body", Modifier.weight(1f), TextFieldLineLimits.MultiLine())
        }
        Row(
            Modifier.fillMaxWidth().background(cs.surfaceContainer).windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime).only(WindowInsetsSides.Bottom)).padding(horizontal = sp.l + sp.xs, vertical = sp.m),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val words by remember { derivedStateOf { Logic.words(body.text.toString()) } }
            Text(pluralStringResource(R.plurals.words, words, words), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f).testTag("word_count"))
            MainButton(stringResource(R.string.open_camera), "open_camera", icon = R.drawable.ic_videocam_filled, enabled = !empty, onClick = onCamera)
        }
    }
}

private const val MAX_TITLE = 120

@Composable
private fun Field(state: TextFieldState, hint: String, style: TextStyle, tag: String, modifier: Modifier, lines: TextFieldLineLimits, limit: Int = Int.MAX_VALUE) {
    val cs = MaterialTheme.colorScheme
    BasicTextField(
        state, modifier = modifier.fillMaxWidth().semantics { contentDescription = hint }.testTag(tag), textStyle = style.copy(color = cs.onBackground), cursorBrush = SolidColor(cs.primary), lineLimits = lines,
        inputTransformation = if (limit < Int.MAX_VALUE) InputTransformation.maxLengthTrim(limit) else null,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        decorator = { inner ->
            Box {
                if (state.text.isEmpty()) Text(hint, style = style, color = cs.onSurfaceVariant)
                inner()
            }
        },
    )
}
