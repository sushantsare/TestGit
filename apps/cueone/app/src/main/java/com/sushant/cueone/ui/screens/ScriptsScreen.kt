@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.sushant.cueone.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.cueone.R
import com.sushant.cueone.data.Logic
import com.sushant.cueone.data.ScriptFile
import com.sushant.cueone.data.ScriptRow
import com.sushant.cueone.ui.AppVm
import com.sushant.cueone.ui.LocalNav
import com.sushant.cueone.ui.LocalSnack
import com.sushant.cueone.ui.components.GroupItem
import com.sushant.cueone.ui.components.MainButton
import com.sushant.cueone.ui.components.PlainIcon
import com.sushant.cueone.ui.go
import com.sushant.cueone.ui.theme.AppShape
import com.sushant.cueone.ui.theme.Dimens
import com.sushant.cueone.ui.theme.LocalSpacing
import kotlinx.coroutines.launch

@Composable
fun ScriptsScreen(vm: AppVm) {
    val list by vm.scripts.collectAsStateWithLifecycle()
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val res = LocalResources.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.open(uri) { id, problem -> if (problem == null) nav.go("edit/$id") else snack.show(res.getString(textFor(problem))) }
        }
    }
    val noFiles = stringResource(R.string.no_file_app)
    ScriptsContent(
        list,
        ScriptsActions(
            open = { nav.go("camera/$it") }, edit = { nav.go("edit/$it") }, settings = { nav.go("settings") }, new = { nav.go("edit/0") },
            file = { runCatching { pick.launch(ScriptFile.MIME) }.onFailure { snack.show(noFiles) } },
            delete = { id -> vm.delete(id) { undo -> snack.show(res.getString(R.string.script_deleted), res.getString(R.string.undo), undo) } },
        ),
    )
}

private fun textFor(p: ScriptFile.Problem): Int = when (p) {
    ScriptFile.Problem.UNREADABLE -> R.string.file_unreadable
    ScriptFile.Problem.NO_TEXT -> R.string.file_no_text
    ScriptFile.Problem.OLD_WORD -> R.string.file_old_word
    ScriptFile.Problem.PDF_TOO_NEW -> R.string.file_pdf_android
    ScriptFile.Problem.TOO_BIG -> R.string.file_too_big
}

class ScriptsActions(
    val open: (Long) -> Unit = {}, val edit: (Long) -> Unit = {}, val delete: (Long) -> Unit = {}, val settings: () -> Unit = {},
    val new: () -> Unit = {}, val file: () -> Unit = {},
)

@Composable
fun ScriptsContent(list: List<ScriptRow>?, act: ScriptsActions, now: Long = remember(list) { System.currentTimeMillis() }) {
    val sp = LocalSpacing.current
    var adding by rememberSaveable { mutableStateOf(false) }
    BackHandler(adding) { adding = false }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background, contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.scripts), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() }) },
                actions = { PlainIcon(R.drawable.ic_settings, stringResource(R.string.settings_title), "open_settings", onClick = act.settings) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when {
                list == null -> Unit

                list.isEmpty() -> NoScripts(act)

                else -> LazyColumn(contentPadding = PaddingValues(start = sp.screen, end = sp.screen, top = sp.xs, bottom = Dimens.barsH), modifier = Modifier.fillMaxSize().testTag("script_list")) {
                    itemsIndexed(list, key = { _, r -> r.id }) { i, r -> ScriptItem(i, list.size, r, now, act, Modifier.animateItem()) }
                }
            }
            if (adding) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = VEIL)).clickable(remember { MutableInteractionSource() }, null) { adding = false }.clearAndSetSemantics { })
            }
            if (!list.isNullOrEmpty()) AddMenu(adding, { adding = it }, act, Modifier.align(Alignment.BottomEnd))
        }
    }
}

private const val VEIL = 0.72f

@Composable
private fun AddMenu(open: Boolean, onOpen: (Boolean) -> Unit, act: ScriptsActions, modifier: Modifier) {
    val label = stringResource(if (open) R.string.close else R.string.add_script)
    FloatingActionButtonMenu(
        expanded = open, modifier = modifier,
        button = {
            ToggleFloatingActionButton(checked = open, onCheckedChange = onOpen, modifier = Modifier.semantics { contentDescription = label }.testTag("add")) {
                Icon(painterResource(if (checkedProgress > SWITCH) R.drawable.ic_close else R.drawable.ic_add), null, modifier = Modifier.animateIcon({ checkedProgress }))
            }
        },
    ) {
        FloatingActionButtonMenuItem(onClick = {
            onOpen(false)
            act.new()
        }, text = { Text(stringResource(R.string.type_or_paste)) }, icon = { Icon(painterResource(R.drawable.ic_keyboard), null) }, modifier = Modifier.testTag("add_type"))
        FloatingActionButtonMenuItem(onClick = {
            onOpen(false)
            act.file()
        }, text = { Text(stringResource(R.string.open_file)) }, icon = { Icon(painterResource(R.drawable.ic_file_open), null) }, modifier = Modifier.testTag("add_file"))
    }
}

private const val SWITCH = 0.5f

@Composable
private fun ScriptItem(i: Int, count: Int, r: ScriptRow, now: Long, act: ScriptsActions, modifier: Modifier) {
    val sp = LocalSpacing.current
    val title = Logic.titleOf(r.title, r.start)
    var menu by remember { mutableStateOf(false) }
    GroupItem(i, count, modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.weight(1f).clickable(onClickLabel = stringResource(R.string.open_camera)) { act.open(r.id) }.heightIn(min = Dimens.listRow)
                    .padding(start = sp.l, end = sp.s, top = sp.s, bottom = sp.s).testTag("script_$i"),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(R.string.words_and_day, pluralStringResource(R.plurals.words, r.words, r.words), dayText(r.updatedAt, now)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Box(Modifier.padding(end = sp.xs)) {
                PlainIcon(R.drawable.ic_more_vert, stringResource(R.string.more_for, title), "more_$i", content = MaterialTheme.colorScheme.onSurfaceVariant) { menu = true }
                DropdownMenu(menu, { menu = false }, shape = AppShape.menu, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    DropdownMenuItem({ Text(stringResource(R.string.edit)) }, {
                        menu = false
                        act.edit(r.id)
                    }, leadingIcon = { Icon(painterResource(R.drawable.ic_edit), null) }, modifier = Modifier.widthIn(min = Dimens.menuWidth).testTag("edit"))
                    val red = MaterialTheme.colorScheme.error
                    DropdownMenuItem(
                        { Text(stringResource(R.string.delete)) }, {
                            menu = false
                            act.delete(r.id)
                        }, leadingIcon = { Icon(painterResource(R.drawable.ic_delete), null) },
                        colors = MenuDefaults.itemColors(textColor = red, leadingIconColor = red), modifier = Modifier.testTag("delete"),
                    )
                }
            }
        }
    }
}

@Composable
fun dayText(at: Long, now: Long): String = when (Logic.day(at, now)) {
    Logic.Day.TODAY -> stringResource(R.string.today)
    Logic.Day.YESTERDAY -> stringResource(R.string.yesterday)
    Logic.Day.OTHER -> Logic.shortDate(at, now)
}

@Composable
private fun NoScripts(act: ScriptsActions) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(sp.xl).testTag("no_scripts"), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(sp.huge))
        Box(Modifier.size(Dimens.heroShape).clip(AppShape.hero).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_description), null, tint = cs.onPrimaryContainer, modifier = Modifier.size(Dimens.iconHero))
        }
        Spacer(Modifier.height(sp.xl))
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(stringResource(R.string.empty_body), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = sp.s, bottom = sp.xl))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.s, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(sp.s)) {
            MainButton(stringResource(R.string.type_or_paste), "empty_type", icon = R.drawable.ic_keyboard, onClick = act.new)
            MainButton(stringResource(R.string.open_file), "empty_file", icon = R.drawable.ic_file_open, colors = ButtonDefaults.filledTonalButtonColors(), onClick = act.file)
        }
    }
}
