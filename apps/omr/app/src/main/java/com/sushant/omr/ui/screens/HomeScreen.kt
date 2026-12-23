@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.omr.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.omr.Notifier
import com.sushant.omr.R
import com.sushant.omr.data.Draft
import com.sushant.omr.data.Format
import com.sushant.omr.data.TestRow
import com.sushant.omr.ui.AppVm
import com.sushant.omr.ui.LocalNav
import com.sushant.omr.ui.LocalSnack
import com.sushant.omr.ui.components.ConfirmDialog
import com.sushant.omr.ui.components.GroupRow
import com.sushant.omr.ui.components.MainButton
import com.sushant.omr.ui.components.PlainIcon
import com.sushant.omr.ui.components.QuietButton
import com.sushant.omr.ui.components.SectionLabel
import com.sushant.omr.ui.go
import com.sushant.omr.ui.theme.CapFontScale
import com.sushant.omr.ui.theme.Dimens
import com.sushant.omr.ui.theme.LocalSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(vm: AppVm) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val ctx = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val s by vm.settings.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()
    val ready by vm.ready.collectAsStateWithLifecycle()
    val past by vm.past.collectAsStateWithLifecycle()
    val draft = s.draft
    // a new text state when the app itself renames the draft ("Mock 7" → "Mock 8"), never while he types
    // key(), not an input: coming back from another screen, rememberSaveable restores the old text whatever its inputs say
    val name = key(draft.rev) { rememberSaveable(saver = TextFieldState.Saver) { TextFieldState(draft.name) } }
    val subject = key(draft.rev) { rememberSaveable(saver = TextFieldState.Saver) { TextFieldState(draft.subject) } }
    LaunchedEffect(name) { snapshotFlow { name.text.toString() }.drop(1).distinctUntilChanged().collect { vm.setName(it) } }
    LaunchedEffect(subject) { snapshotFlow { subject.text.toString() }.drop(1).distinctUntilChanged().collect { vm.setSubject(it) } }

    var edit by rememberSaveable { mutableStateOf<Edit?>(null) }
    var askNotifications by rememberSaveable { mutableStateOf(false) }
    var askDiscard by rememberSaveable { mutableStateOf(false) }
    val nameHint = stringResource(R.string.test_name_hint, (past?.size ?: 0) + 1)
    val begin = {
        focus.clearFocus()
        if (vm.start(draft, name.text.toString().ifBlank { nameHint }, subject.text.toString())) nav.go("sheet")
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { begin() }
    val notifier = remember { Notifier(ctx.applicationContext) }
    val failed = stringResource(R.string.share_failed)

    HomeContent(
        paused = live?.test, ready = ready, past = past, draft = draft, name = name, subject = subject, nameHint = nameHint,
        actions = HomeActions(
            onSettings = { nav.go("settings") },
            onEdit = {
                focus.clearFocus()
                edit = it
            },
            onStart = {
                scope.launch {
                    // asked once, at the first test, when it is clear why
                    val ask = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifier.allowed && !vm.askedNotifications()
                    withContext(Dispatchers.Main) { if (ask) askNotifications = true else begin() }
                }
            },
            onResume = {
                vm.resume()
                nav.go("sheet")
            },
            onDiscard = { askDiscard = true },
            onOpen = { nav.go("finished/$it") },
            onShare = { id ->
                scope.launch {
                    val ok = runCatching { vm.pdf(id)?.let { sharePdf(ctx, it) } }.getOrNull() != null
                    if (!ok) snack.show(failed)
                }
            },
        ),
    )
    edit?.let { e -> EditSheet(e, draft, FormActions(vm::setQuestions, vm::setMinutes, vm::setPaperSet, vm::setOptions)) { edit = null } }
    if (askNotifications) {
        NotificationSheet(
            onAllow = {
                askNotifications = false
                vm.setAskedNotifications()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            },
            onSkip = {
                askNotifications = false
                vm.setAskedNotifications()
                begin()
            },
            onClose = { askNotifications = false },
        )
    }
    val test = live?.test
    if (askDiscard && test != null) {
        ConfirmDialog(
            title = stringResource(R.string.discard_title), body = stringResource(R.string.discard_body, test.name),
            yes = stringResource(R.string.discard), no = stringResource(R.string.keep_it), danger = true, onDismiss = { askDiscard = false },
        ) {
            askDiscard = false
            vm.discard()
        }
    }
}

class HomeActions(
    val onSettings: () -> Unit = {}, val onEdit: (Edit) -> Unit = {}, val onStart: () -> Unit = {}, val onResume: () -> Unit = {},
    val onDiscard: () -> Unit = {}, val onOpen: (Long) -> Unit = {}, val onShare: (Long) -> Unit = {},
)

@Composable
fun HomeContent(
    paused: TestRow?, ready: Boolean, past: List<TestRow>?, draft: Draft, name: TextFieldState, subject: TextFieldState, nameHint: String, actions: HomeActions,
) {
    val sp = LocalSpacing.current
    val top: @Composable () -> Unit = {
        when {
            paused != null -> PausedCard(paused, actions)
            ready -> NewTestForm(draft, name, subject, nameHint, actions.onEdit, actions.onStart)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()) {
        if (maxWidth >= Dimens.twoPane) {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(FORM_SHARE).verticalScroll(rememberScrollState()).padding(horizontal = sp.xl)) {
                    TitleRow(actions.onSettings)
                    top()
                    Spacer(Modifier.height(sp.xl))
                }
                LazyColumn(Modifier.weight(LIST_SHARE).testTag("home_list"), contentPadding = PaddingValues(end = sp.xl, bottom = sp.xl)) { pastSheets(past, actions) }
            }
        } else {
            LazyColumn(
                Modifier.widthIn(max = Dimens.formMaxWidth + sp.xxxl).fillMaxWidth().align(Alignment.TopCenter).testTag("home_list"),
                contentPadding = PaddingValues(start = sp.screen, end = sp.screen, bottom = sp.xl),
            ) {
                item("title", "title") { TitleRow(actions.onSettings) }
                item("top", "top") { top() }
                pastSheets(past, actions)
            }
        }
    }
}

private fun LazyListScope.pastSheets(past: List<TestRow>?, actions: HomeActions) {
    item("past_label", "label") { SectionLabel(stringResource(R.string.past_sheets)) }
    if (past == null) return
    if (past.isEmpty()) {
        item("past_empty", "empty") {
            Text(
                stringResource(R.string.past_empty), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("past_empty"),
            )
        }
    }
    itemsIndexed(past, key = { _, t -> t.id }, contentType = { _, _ -> "sheet" }) { i, t ->
        val paperSet = if (t.paperSet.isEmpty()) "" else stringResource(R.string.set_letter, t.paperSet)
        val now = remember { System.currentTimeMillis() }
        GroupRow(
            i, past.size, t.name, subtitle = Format.details(t.subject, paperSet, Format.day(t.submittedAt ?: t.startedAt, now)),
            tag = "past_$i", onClick = { actions.onOpen(t.id) },
        ) {
            PlainIcon(
                R.drawable.ic_share, stringResource(R.string.cd_share_sheet, t.name), "share_$i", Modifier.padding(end = LocalSpacing.current.s).size(Dimens.touchTarget),
                content = MaterialTheme.colorScheme.primary,
            ) { actions.onShare(t.id) }
        }
    }
}

@Composable
private fun TitleRow(onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = Dimens.buttonBig), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f).semantics { heading() })
        PlainIcon(R.drawable.ic_settings, stringResource(R.string.home_settings), "open_settings", onClick = onSettings)
    }
}

@Composable
private fun PausedCard(t: TestRow, actions: HomeActions) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val paperSet = if (t.paperSet.isEmpty()) "" else stringResource(R.string.set_letter, t.paperSet)
    Surface(color = cs.primaryContainer, contentColor = cs.onPrimaryContainer, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().testTag("paused_card")) {
        Column(Modifier.padding(start = sp.xl, end = sp.xl, top = sp.xl, bottom = sp.s)) {
            Text(stringResource(R.string.paused), style = MaterialTheme.typography.titleSmall)
            CapFontScale(CLOCK_CAP) { Text(Format.clock(t.remainingMs), style = MaterialTheme.typography.displayMedium, maxLines = 1, modifier = Modifier.testTag("paused_left")) }
            Text(Format.details(t.name, paperSet), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(sp.xl))
            MainButton(stringResource(R.string.resume), "resume", icon = R.drawable.ic_play_arrow_filled, onClick = actions.onResume)
            QuietButton(stringResource(R.string.discard_test), "discard", Modifier.fillMaxWidth(), color = cs.onPrimaryContainer, onClick = actions.onDiscard)
        }
    }
}

const val CLOCK_CAP = 1.15f
private const val FORM_SHARE = 2f
private const val LIST_SHARE = 3f

@Composable
fun NotificationSheet(onAllow: () -> Unit, onSkip: () -> Unit, onClose: () -> Unit) {
    val sp = LocalSpacing.current
    BottomSheet(stringResource(R.string.perm_title), "notif_sheet", onClose) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = sp.xl)) {
            Icon(painterResource(R.drawable.ic_notifications), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(Dimens.iconLarge))
            Spacer(Modifier.width(sp.l))
            Text(stringResource(R.string.perm_body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        MainButton(stringResource(R.string.perm_allow), "notif_allow", onClick = onAllow)
        QuietButton(stringResource(R.string.perm_not_now), "notif_skip", Modifier.fillMaxWidth(), onClick = onSkip)
    }
}
