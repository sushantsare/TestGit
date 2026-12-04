@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.sushant.videoplayer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.videoplayer.R
import com.sushant.videoplayer.data.ThemeMode
import com.sushant.videoplayer.ui.MainVm
import com.sushant.videoplayer.data.Access
import com.sushant.videoplayer.data.PlayerLayout
import androidx.media3.common.util.UnstableApi
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sushant.videoplayer.ui.components.AppCard
import com.sushant.videoplayer.ui.components.IconBadge
import com.sushant.videoplayer.ui.components.MorphButton
import com.sushant.videoplayer.ui.components.SegmentRow
import com.sushant.videoplayer.ui.components.SwitchRow
import com.sushant.videoplayer.ui.theme.AppMotion
import com.sushant.videoplayer.ui.theme.Dimens
import com.sushant.videoplayer.ui.theme.LocalVp
import com.sushant.videoplayer.ui.theme.LocalSpacing
import com.sushant.videoplayer.ui.theme.isDark
import com.sushant.videoplayer.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay

private const val STEPS = 5

/**
 * Fresh installs only: a short opening animation, then the step-by-step setup guide (Welcome → this app's CORE
 * permission or choice, if any → look incl. pure black → done). Optional permissions never appear here; they are
 * asked when the user taps the feature. To add a core-permission step: one page, one-line reason, skippable,
 * moves on only when granted or skipped. No "show again" anywhere; no "What's new" screen.
 */
@Composable
@UnstableApi
fun SetupScreen(vm: MainVm) {
    var intro by rememberSaveable { mutableStateOf(true) }
    if (intro) Intro { intro = false } else Guide(vm)
}

@Composable
private fun Intro(onDone: () -> Unit) {
    val reduced = rememberReducedMotion()
    val pop = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    val out = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        if (reduced) { onDone(); return@LaunchedEffect }
        pop.animateTo(1f, AppMotion.introPop())
        title.animateTo(1f, AppMotion.introDraw())
        delay(AppMotion.INTRO_HOLD_MS)
        out.animateTo(0f, AppMotion.introOut())
        onDone()
    }
    val appName = stringResource(R.string.app_name)
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDone() }
            .graphicsLayer { alpha = out.value }
            .semantics { contentDescription = appName }.testTag("intro"),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(Dimens.heroIcon).scale(pop.value).rotate((1f - pop.value) * -90f).clip(MaterialShapes.Cookie9Sided.toShape()), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.about_icon), null, Modifier.size(Dimens.heroIcon))
            }
            Spacer(Modifier.height(LocalSpacing.current.l))
            Text(appName, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.graphicsLayer { alpha = title.value })
        }
    }
}

@Composable
@UnstableApi
private fun Guide(vm: MainVm) {
    val sp = LocalSpacing.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val access by vm.hasAccess.collectAsStateWithLifecycle()
    var filesSkipped by rememberSaveable { mutableStateOf(false) }
    val legacy = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.hasAccess.value = Access.has(ctx) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.hasAccess.value = Access.has(ctx) }
    var step by rememberSaveable { mutableIntStateOf(1) }
    var forward by remember { mutableStateOf(true) }
    fun go(to: Int) { forward = to > step; step = to.coerceIn(1, STEPS) }
    val next: () -> Unit = {
        when {
            step == STEPS -> vm.finishSetup()
            // the core permission step moves on only once access is allowed or "Not now" was tapped
            step == 2 && !access && !filesSkipped -> { if (!Access.openAllFilesPage(ctx)) legacy.launch(Access.legacyPermissions) }
            else -> go(step + 1)
        }
    }
    val nextLabel = stringResource(
        when {
            step == 1 -> R.string.setup_start
            step == STEPS -> R.string.setup_open
            step == 2 && !access && !filesSkipped -> R.string.setup_files_allow
            else -> R.string.setup_next
        },
    )
    BackHandler(step > 1) { go(step - 1) } // system Back goes to the previous step, not out of the app

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.xs), verticalAlignment = Alignment.CenterVertically) {
            if (step > 1) {
                IconButton(onClick = { go(step - 1) }, modifier = Modifier.testTag("back")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back))
                }
            }
            Spacer(Modifier.weight(1f))
            if (step == 1) TextButton(onClick = { vm.finishSetup() }, modifier = Modifier.testTag("skip_setup")) { Text(stringResource(R.string.setup_skip)) }
        }
        AnimatedContent(step, modifier = Modifier.weight(1f), transitionSpec = {
            val dir = if (forward) 1 else -1
            (slideInHorizontally(AppMotion.stepIn()) { it / 5 * dir } + fadeIn(AppMotion.stepIn())) togetherWith
                (slideOutHorizontally(AppMotion.stepOut()) { -it / 6 * dir } + fadeOut(AppMotion.stepOut()))
        }, label = "step") { st ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = sp.xl).widthIn(max = Dimens.formMaxWidth)) {
                when (st) {
                    1 -> Page(stringResource(R.string.setup_welcome_title), stringResource(R.string.setup_welcome_body)) {
                        Feature(Icons.Outlined.VideoLibrary, stringResource(R.string.setup_feature_1))
                        Feature(Icons.Outlined.School, stringResource(R.string.setup_feature_2))
                        Feature(Icons.Outlined.GraphicEq, stringResource(R.string.setup_feature_3))
                    }

                    2 -> Page(stringResource(R.string.perm_files_t), stringResource(R.string.perm_files_b)) {
                        if (access) {
                            Feature(Icons.Outlined.CheckCircle, stringResource(R.string.perm_files_granted))
                        } else {
                            Feature(Icons.Outlined.FolderOpen, stringResource(if (filesSkipped) R.string.perm_files_denied_b else R.string.perm_files_b))
                            Spacer(Modifier.height(sp.l))
                            Button(onClick = { if (!Access.openAllFilesPage(ctx)) legacy.launch(Access.legacyPermissions) }, modifier = Modifier.fillMaxWidth().testTag("setup_allow_files")) {
                                Text(stringResource(R.string.setup_files_allow))
                            }
                            Spacer(Modifier.height(sp.s))
                            OutlinedButton(onClick = { filesSkipped = true; go(3) }, modifier = Modifier.fillMaxWidth().testTag("setup_skip_files")) {
                                Text(stringResource(R.string.setup_files_skip))
                            }
                        }
                    }

                    3 -> Page(stringResource(R.string.setup_layout_title), stringResource(R.string.setup_layout_body)) {
                        LayoutCards(s.playerLayout) { v -> vm.updateSettings { it.copy(playerLayout = v) } }
                    }

                    4 -> Page(stringResource(R.string.setup_look_title), stringResource(R.string.setup_look_body)) {
                        SegmentRow(
                            listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                            s.theme.ordinal, "setup_theme",
                        ) { i -> vm.updateSettings { it.copy(theme = ThemeMode.entries[i]) } }
                        Spacer(Modifier.height(sp.m))
                        val dark = isDark(s.theme)
                        AppCard(Modifier.fillMaxWidth()) {
                            SwitchRow(
                                Icons.Outlined.Contrast, stringResource(R.string.pure_black),
                                stringResource(if (dark) R.string.pure_black_sub else R.string.pure_black_sub_off),
                                s.pureBlack && dark, enabled = dark, tag = "setup_black",
                            ) { on -> vm.updateSettings { it.copy(pureBlack = on) } }
                        }
                    }

                    else -> Done()
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(sp.l), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.setup_step, step, STEPS), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("step_count"),
            )
            Spacer(Modifier.weight(1f))
            MorphButton(step, step == STEPS, nextLabel, next)
        }
    }
}

@Composable
private fun Page(title: String, body: String, content: @Composable () -> Unit) {
    val sp = LocalSpacing.current
    Column(Modifier.fillMaxWidth().padding(top = sp.xxl)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(sp.s))
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(sp.xl))
        content()
        Spacer(Modifier.height(sp.xl))
    }
}

@Composable
private fun Feature(icon: ImageVector, text: String) {
    val sp = LocalSpacing.current
    Row(Modifier.padding(vertical = sp.s), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon)
        Spacer(Modifier.width(sp.l))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Done() {
    val sp = LocalSpacing.current
    val c = LocalVp.current
    val tick = remember { Animatable(0f) }
    LaunchedEffect(Unit) { tick.animateTo(1f, AppMotion.celebrate()) }
    Column(Modifier.fillMaxWidth().padding(top = sp.huge), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Top) {
        Box(Modifier.size(Dimens.heroIcon).scale(tick.value).clip(CircleShape).background(c.successContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Check, null, tint = c.success, modifier = Modifier.size(Dimens.iconLarge))
        }
        Spacer(Modifier.height(sp.xl))
        Text(stringResource(R.string.setup_done_title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(sp.s))
        Text(
            stringResource(R.string.setup_done_body), style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
    }
}

/** The two player layouts as tappable cards (same pictures as Settings → Player layout). */
@Composable
private fun LayoutCards(current: PlayerLayout, onPick: (PlayerLayout) -> Unit) {
    val sp = LocalSpacing.current
    androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(sp.m)) {
        listOf(PlayerLayout.CLEAN to (R.string.layout_clean to R.string.layout_clean_b), PlayerLayout.EVERYTHING to (R.string.layout_every to R.string.layout_every_b)).forEach { (k, t) ->
            val on = k == current
            androidx.compose.material3.Surface(
                onClick = { onPick(k) }, shape = com.sushant.videoplayer.ui.theme.VpShapes.tile,
                border = androidx.compose.foundation.BorderStroke(if (on) Dimens.border * 2 else Dimens.border, if (on) MaterialTheme.colorScheme.primary else LocalVp.current.cardBorder),
                color = LocalVp.current.card, modifier = Modifier.fillMaxWidth().testTag("setup_layout_${k.name}"),
            ) {
                Row(Modifier.padding(sp.l), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.RadioButton(selected = on, onClick = null)
                    Spacer(Modifier.width(sp.m))
                    androidx.compose.foundation.layout.Column {
                        Text(stringResource(t.first), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(t.second), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
