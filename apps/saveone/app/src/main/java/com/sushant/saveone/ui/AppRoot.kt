package com.sushant.saveone.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.saveone.R
import kotlinx.coroutines.launch
import com.sushant.saveone.ui.home.HomeScreen
import com.sushant.saveone.ui.settings.AboutScreen
import com.sushant.saveone.ui.settings.FolderCheckScreen
import com.sushant.saveone.ui.setup.ImportScreen
import com.sushant.saveone.ui.settings.BinScreen
import com.sushant.saveone.ui.settings.DiagnosticsScreen
import com.sushant.saveone.ui.settings.LockScreen
import com.sushant.saveone.ui.settings.SettingsScreen
import com.sushant.saveone.ui.setup.OnboardingScreen
import com.sushant.saveone.ui.setup.SetupScreen
import com.sushant.saveone.ui.viewer.ViewerScreen

/**
 * Root: screens, adaptive layout (bottom-free phone layout; navigation rail from 600dp; grid + viewer side by
 * side from 840dp), the viewer overlay, snackbars, lock screen and Back handling.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AppRoot(
    vm: MainViewModel,
    authenticate: (onOk: () -> Unit) -> Unit,
    lockAvailable: Boolean,
    onUnlockRequest: () -> Unit,
    onExit: () -> Unit,
) {
    val screen by vm.screen.collectAsStateWithLifecycle()
    val viewer by vm.viewer.collectAsStateWithLifecycle()
    val locked by vm.locked.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val tab by vm.tab.collectAsStateWithLifecycle()
    val snackHost = remember { SnackbarHostState() }
    val ctx = LocalContext.current

    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        val ids = vm.pendingDeleteIds
        val hide = vm.pendingIsHide
        vm.pendingDeleteIds = emptyList()
        if (r.resultCode == android.app.Activity.RESULT_OK) { if (hide) vm.hideConfirmed(ids) else vm.deleteConfirmed(ids) }
    }
    var privateInfo by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }

    val noWhatsApp = stringResource(R.string.snack_no_whatsapp)
    LaunchedEffect(vm) {
        var snackJob: kotlinx.coroutines.Job? = null
        vm.events.collect { e ->
            when (e) {
                is UiEvent.Snack -> {
                    // a new message replaces the current one right away (no queue of stale snackbars)
                    snackJob?.cancel()
                    snackJob = launch {
                        val r = snackHost.showSnackbar(e.text, e.action, duration = if (e.action != null) SnackbarDuration.Long else SnackbarDuration.Short)
                        if (r == SnackbarResult.ActionPerformed) e.onAction?.invoke()
                    }
                }
                is UiEvent.Launch -> runCatching { ctx.startActivity(e.intent) }.onFailure { vm.showSnack(noWhatsApp) }
                UiEvent.DismissSnack -> snackHost.currentSnackbarData?.dismiss()
                is UiEvent.ConfirmDelete -> { vm.pendingDeleteIds = e.ids; vm.pendingIsHide = false; deleteLauncher.launch(IntentSenderRequest.Builder(e.sender).build()) }
                is UiEvent.ConfirmHide -> { vm.pendingDeleteIds = e.ids; vm.pendingIsHide = true; deleteLauncher.launch(IntentSenderRequest.Builder(e.sender).build()) }
                UiEvent.PrivateInfo -> privateInfo = true
            }
        }
    }

    LaunchedEffect(screen) { snackHost.currentSnackbarData?.dismiss() }

    BackHandler(enabled = !locked) { if (!vm.back()) onExit() }
    BackHandler(enabled = locked) { onExit() }

    androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rail = maxWidth >= 600.dp && screen != Screen.ONBOARD && screen != Screen.SETUP
        val twoPane = maxWidth >= 840.dp && screen == Screen.HOME
        val shortWindow = maxHeight < 520.dp
        vm.twoPane = twoPane
        val selection by vm.selection.collectAsStateWithLifecycle()
        // Phones: bottom navigation bar on the two main screens (hidden while selecting or viewing)
        val bottomBar = !rail && (screen == Screen.HOME || screen == Screen.SETTINGS) && selection == null && viewer == null
        val statuses by vm.statuses.collectAsStateWithLifecycle()
        val savedList by vm.saved.collectAsStateWithLifecycle()
        // Two panes: always show something on the right
        LaunchedEffect(twoPane, viewer == null, tab, statuses.isEmpty(), savedList.isEmpty()) {
            if (twoPane && viewer == null) (if (tab == 0) statuses else savedList).firstOrNull()?.let { vm.openViewer(tab == 1, it.key) }
        }
        androidx.compose.runtime.CompositionLocalProvider(com.sushant.saveone.ui.home.LocalShortWindow provides shortWindow) {
        Column(Modifier.fillMaxSize()) {
        Row(Modifier.weight(1f).fillMaxWidth().then(if (bottomBar) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)) {
            if (rail) SideRail(
                current = if (screen == Screen.HOME) tab else 2,
                onTab = { t -> vm.closeViewer(); if (t == 2) vm.go(Screen.SETTINGS) else { vm.go(Screen.HOME); vm.setTab(t) } },
            )
            Box(Modifier.weight(1f).fillMaxHeight()) {
                // Crossfade (not AnimatedContent): children always get exactly this pane's size, even while the window resizes
                androidx.compose.animation.Crossfade(screen, animationSpec = com.sushant.saveone.ui.theme.AppNavTransitions.screenFade(), label = "screen") { s ->
                    Box(Modifier.fillMaxSize().then(if (s == Screen.HOME) Modifier else Modifier.widthIn(max = com.sushant.saveone.ui.theme.Dimens.maxContent))) {
                        when (s) {
                            Screen.ONBOARD -> OnboardingScreen(vm)
                            Screen.SETUP -> SetupScreen(vm, onContinue = {
                                if (!settings.onboarded) vm.finishOnboarding() else vm.back()
                            }, onBack = { vm.back() })
                            Screen.HOME -> HomeScreen(vm)
                            Screen.SETTINGS -> SettingsScreen(vm, authenticate, lockAvailable, onBack = { vm.back() })
                            Screen.BIN -> BinScreen(vm, onBack = { vm.back() })
                            Screen.DIAG -> DiagnosticsScreen(vm, onBack = { vm.back() })
                            Screen.ABOUT -> AboutScreen(onBack = { vm.back() }, onSecret = { vm.go(Screen.DIAG) })
                            Screen.FOLDER_CHECK -> FolderCheckScreen(vm, onBack = { vm.back() })
                            Screen.IMPORT -> ImportScreen(vm, onBack = { vm.back() })
                        }
                    }
                }
                // Phone / medium: viewer covers the screen
                if (!twoPane) androidx.compose.animation.AnimatedVisibility(viewer != null && screen == Screen.HOME, enter = com.sushant.saveone.ui.theme.AppNavTransitions.viewerEnter, exit = com.sushant.saveone.ui.theme.AppNavTransitions.viewerExit) {
                    viewer?.let { androidx.compose.runtime.key(it) { ViewerScreen(vm, it, inPane = false) } }
                }
            }
            if (twoPane) Box(Modifier.weight(0.85f).fillMaxHeight()) {
                val v = viewer
                // key(v): a tap on another thumbnail starts a new session, so the preview jumps to it (tablet fix)
                if (v != null) androidx.compose.runtime.key(v) { ViewerScreen(vm, v, inPane = true) }
                else PanePlaceholder()
            }
        }
        if (bottomBar) BottomBar(
            current = if (screen == Screen.HOME) tab else 2,
            onTab = { t -> vm.closeViewer(); if (t == 2) vm.go(Screen.SETTINGS) else { vm.go(Screen.HOME); vm.setTab(t) } },
        )
        }
        }
        SnackbarHost(snackHost, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = (if (viewer != null && !twoPane) 112.dp else if (screen == Screen.HOME) 84.dp else 8.dp) + (if (bottomBar) 80.dp else 0.dp)).widthIn(max = 560.dp).testTag("snackbar")) { d ->
            androidx.compose.runtime.key(d) { com.sushant.saveone.ui.components.SwipeableSnackbar(d) }
        }
        if (privateInfo) PrivateInfoSheet { privateInfo = false }
        if (locked && settings.appLock) LockScreen(onUnlock = onUnlockRequest)
    }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PrivateInfoSheet(onDismiss: () -> Unit) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 28.dp)) {
            Text(stringResource(R.string.private_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.private_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.private_warn), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(20.dp))
            com.sushant.saveone.ui.components.GlossyButton(stringResource(R.string.got_it), onDismiss, Modifier.fillMaxWidth().testTag("got_it"))
        }
    }
}

private data class NavDest(val label: Int, val filled: androidx.compose.ui.graphics.vector.ImageVector, val outlined: androidx.compose.ui.graphics.vector.ImageVector, val tag: String)

private val NavDests = listOf(
    NavDest(R.string.tab_statuses, Icons.Rounded.GridView, Icons.Outlined.GridView, "tab_statuses"),
    NavDest(R.string.tab_saved, Icons.Rounded.Collections, Icons.Outlined.Collections, "tab_saved"),
    NavDest(R.string.settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "tab_settings"),
)

/** Selected = filled icon, unselected = outlined (Grabbit / Material 3). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BottomBar(current: Int, onTab: (Int) -> Unit) {
    val haptics = com.sushant.saveone.ui.components.rememberHaptics()
    androidx.compose.material3.ShortNavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.testTag("bottom_nav")) {
        NavDests.forEachIndexed { i, d ->
            androidx.compose.material3.ShortNavigationBarItem(
                selected = current == i, onClick = { if (current != i) haptics.tick(); onTab(i) },
                icon = { Icon(if (current == i) d.filled else d.outlined, null) },
                label = { Text(stringResource(d.label), style = MaterialTheme.typography.labelMedium) },
                modifier = Modifier.testTag(d.tag),
            )
        }
    }
}

@Composable
private fun SideRail(current: Int, onTab: (Int) -> Unit) {
    NavigationRail(Modifier.fillMaxHeight().statusBarsPadding(), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Spacer(Modifier.height(20.dp))
        com.sushant.saveone.ui.components.AppIcon(40.dp)
        Spacer(Modifier.height(20.dp))
        NavDests.forEachIndexed { i, d ->
            NavigationRailItem(current == i, { onTab(i) }, icon = { Icon(if (current == i) d.filled else d.outlined, null) },
                label = { Text(stringResource(d.label), style = MaterialTheme.typography.labelMedium) }, modifier = Modifier.testTag(d.tag))
        }
    }
}

@Composable
private fun PanePlaceholder() {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Icon(Icons.Rounded.Collections, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.pane_hint), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(260.dp))
        }
    }
}
