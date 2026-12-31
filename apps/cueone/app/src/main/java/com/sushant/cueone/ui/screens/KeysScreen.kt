@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.sushant.cueone.ui.screens

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.cueone.R
import com.sushant.cueone.camera.CamVm
import com.sushant.cueone.data.KeyAction
import com.sushant.cueone.ui.AppVm
import com.sushant.cueone.ui.LocalNav
import com.sushant.cueone.ui.components.Chevron
import com.sushant.cueone.ui.components.GroupRow
import com.sushant.cueone.ui.components.KeysGoToTheApp
import com.sushant.cueone.ui.components.QuietButton
import com.sushant.cueone.ui.components.ScreenScaffold
import com.sushant.cueone.ui.components.SectionLabel
import com.sushant.cueone.ui.components.testIds
import com.sushant.cueone.ui.theme.LocalSpacing

private const val NONE = "NONE"
private const val REMOVE = "REMOVE"

@Composable
fun KeysScreen(vm: AppVm, cam: CamVm) {
    val nav = LocalNav.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val learning by cam.learning.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) { cam.learned.collect { code -> editing = code } }
    DisposableEffect(Unit) { onDispose { cam.learn(false) } }
    KeysContent(s.keys, onBack = { nav.popBackStack() }, onKey = { editing = it }, onAdd = { cam.learn(true) })
    if (learning) {
        // the pop-up leaves back and touches outside it to the app, so they are answered here
        BackHandler { cam.learn(false) }
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { cam.learn(false) } })
        AlertDialog(
            onDismissRequest = { cam.learn(false) }, modifier = Modifier.testIds(), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = { Icon(painterResource(R.drawable.ic_settings_remote), null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(stringResource(R.string.press_title), style = MaterialTheme.typography.titleLarge) }, text = {
                KeysGoToTheApp()
                Text(stringResource(R.string.press_body), style = MaterialTheme.typography.bodyMedium)
            },
            confirmButton = { QuietButton(stringResource(R.string.cancel), "learn_cancel") { cam.learn(false) } },
        )
    }
    editing?.let { code ->
        val phone = code in PHONE_KEYS
        val end = if (phone) NONE to stringResource(R.string.key_volume) else REMOVE to stringResource(R.string.key_remove)
        ChoiceSheet(keyName(code, s.keys), KeyAction.entries.map { it.name to stringResource(actionName(it)) } + end, s.keys[code]?.name ?: if (phone) NONE else "", { editing = null }) { v ->
            vm.setKey(code, KeyAction.entries.firstOrNull { it.name == v })
        }
    }
}

private val PHONE_KEYS = listOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN)

private fun actionName(a: KeyAction): Int = when (a) {
    KeyAction.RECORD -> R.string.key_record
    KeyAction.PAUSE -> R.string.key_pause
    KeyAction.FASTER -> R.string.key_faster
    KeyAction.SLOWER -> R.string.key_slower
    KeyAction.BACK_LINE -> R.string.key_back_line
}

@Composable
private fun keyName(code: Int, keys: Map<Int, KeyAction>): String = when (code) {
    KeyEvent.KEYCODE_VOLUME_UP -> stringResource(R.string.volume_up)

    KeyEvent.KEYCODE_VOLUME_DOWN -> stringResource(R.string.volume_down)

    else -> {
        val others = keys.keys.filter { it !in PHONE_KEYS }.sorted()
        stringResource(R.string.button_n, (others.indexOf(code).takeIf { it >= 0 } ?: others.size) + 1)
    }
}

@Composable
fun KeysContent(keys: Map<Int, KeyAction>, onBack: () -> Unit, onKey: (Int) -> Unit, onAdd: () -> Unit) {
    val sp = LocalSpacing.current
    val others = keys.keys.filter { it !in PHONE_KEYS }.sorted()
    ScreenScaffold(stringResource(R.string.sec_buttons), onBack = onBack) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen).testTag("keys_screen")) {
            SectionLabel(stringResource(R.string.phone))
            PHONE_KEYS.forEachIndexed { i, k ->
                GroupRow(i, 2, keyName(k, keys), "key_$i", subtitle = stringResource(keys[k]?.let(::actionName) ?: R.string.key_volume), icon = R.drawable.ic_volume_up, onClick = { onKey(k) }) { Chevron() }
            }
            SectionLabel(stringResource(R.string.bt_remote))
            others.forEachIndexed { i, k ->
                GroupRow(i, others.size + 1, keyName(k, keys), "remote_$i", subtitle = stringResource(actionName(keys.getValue(k))), icon = R.drawable.ic_settings_remote, onClick = { onKey(k) }) { Chevron() }
            }
            GroupRow(others.size, others.size + 1, stringResource(R.string.add_button), "add_button", subtitle = stringResource(R.string.add_button_sub), icon = R.drawable.ic_add, onClick = onAdd)
            Text(stringResource(R.string.keys_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = sp.xs, vertical = sp.m))
        }
    }
}
