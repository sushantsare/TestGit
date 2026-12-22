@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.saveone.ui.setup

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.saveone.R
import com.sushant.saveone.data.Source
import com.sushant.saveone.data.StatusScanner
import com.sushant.saveone.ui.MainViewModel
import com.sushant.saveone.ui.components.AppIcon
import com.sushant.saveone.ui.components.AppSwitch
import com.sushant.saveone.ui.components.ColorIcon
import com.sushant.saveone.ui.components.ConnectedGroup
import com.sushant.saveone.ui.components.GlossyButton
import com.sushant.saveone.ui.components.Group
import com.sushant.saveone.ui.components.SettingRow
import com.sushant.saveone.ui.components.rememberHaptics
import com.sushant.saveone.ui.components.rememberMorphingShape
import com.sushant.saveone.ui.settings.SubTopBar
import com.sushant.saveone.ui.theme.AppMotion
import com.sushant.saveone.ui.theme.Dimens
import com.sushant.saveone.ui.theme.LocalSpacing
import com.sushant.saveone.ui.theme.ThemeMode
import com.sushant.saveone.ui.theme.rememberReducedMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Step { WELCOME, CONNECT, IMPORT, THEME, DONE }

/**
 * First launch: a short opening animation, then the step-by-step setup guide (Welcome → Connect WhatsApp →
 * Bring over Saveo saves (only if Saveo is installed) → Look → Done). One step per page; the bottom-right
 * Next button morphs into the next shape on every page and becomes a circle on the last one.
 */
@Composable
fun OnboardingScreen(vm: MainViewModel) {
    var introDone by rememberSaveable { mutableStateOf(false) }
    if (!introDone) { IntroAnimation { introDone = true }; return }

    val status by vm.status.collectAsStateWithLifecycle()
    val steps = remember { buildList { add(Step.WELCOME); add(Step.CONNECT); if (vm.showImportStep()) add(Step.IMPORT); add(Step.THEME); add(Step.DONE) } }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val step = steps[index]
    val haptics = rememberHaptics()
    val sp = LocalSpacing.current
    val connected = status.connected.isNotEmpty()

    BackHandler(enabled = index > 0) { index-- }
    fun next() {
        haptics.tick()
        if (index < steps.lastIndex) index++ else { haptics.confirm(); vm.finishOnboarding() }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("guide")) {
        // top: progress pills
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.xl, vertical = sp.m), horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
            steps.indices.forEach { i ->
                val w by animateFloatAsState(if (i == index) 2.4f else 1f, AppMotion.select(), label = "pill")
                Box(
                    Modifier.weight(w).height(Dimens.dot).clip(CircleShape)
                        .background(if (i <= index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
                )
            }
        }
        AnimatedContent(
            targetState = index, modifier = Modifier.weight(1f).fillMaxWidth(), label = "step",
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(AppMotion.stepIn()) { it / 6 * dir } + fadeIn(AppMotion.stepIn()))
                    .togetherWith(slideOutHorizontally(AppMotion.stepOut()) { -it / 6 * dir } + fadeOut(AppMotion.stepOut()))
            },
        ) { i ->
            when (steps[i]) {
                Step.WELCOME -> WelcomeStep()
                Step.CONNECT -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    StepHeader(stringResource(R.string.setup_title), stringResource(if (vm.repo.scanner.usesFolderPicker()) R.string.setup_body else R.string.setup_body_legacy))
                    ConnectContent(vm)
                }
                Step.IMPORT -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    StepHeader(stringResource(R.string.import_title), stringResource(R.string.import_body))
                    ImportContent(vm)
                }
                Step.THEME -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    StepHeader(stringResource(R.string.guide_theme_title), stringResource(R.string.guide_theme_body))
                    ThemeContent(vm)
                }
                Step.DONE -> DoneStep()
            }
        }
        // bottom: step counter, skip, morphing next
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.xl, vertical = sp.l), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.step_x_of_y, index + 1, steps.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("step_label"))
                when (step) {
                    Step.CONNECT -> if (!connected) TextButton(onClick = { next() }, modifier = Modifier.testTag("skip")) { Text(stringResource(R.string.skip_for_now)) }
                    Step.IMPORT -> TextButton(onClick = { vm.repo.prefs.importDone = true; next() }, modifier = Modifier.testTag("skip_import")) { Text(stringResource(R.string.not_now)) }
                    else -> {}
                }
            }
            val enabled = step != Step.CONNECT || connected
            MorphingNextButton(index, steps.size, enabled, onClick = {
                if (step == Step.IMPORT) vm.repo.prefs.importDone = true
                next()
            })
        }
    }
}

/** Next button: Pentagon → 6 → 7 → 9 → 12-sided cookies (five or more sides each), a full turn per step, a circle on the last page. */
@Composable
private fun MorphingNextButton(index: Int, count: Int, enabled: Boolean, onClick: () -> Unit) {
    val ladder = listOf(MaterialShapes.Pentagon, MaterialShapes.Cookie6Sided, MaterialShapes.Cookie7Sided, MaterialShapes.Cookie9Sided, MaterialShapes.Cookie12Sided)
    val last = index == count - 1
    val target = if (last) MaterialShapes.Circle else ladder[index.coerceAtMost(ladder.lastIndex)]
    val shape = rememberMorphingShape(target)
    val turn by animateFloatAsState(index * 360f, AppMotion.turn(), label = "turn")
    val cs = MaterialTheme.colorScheme
    val label = stringResource(if (last) R.string.guide_finish else R.string.next)
    Box(
        Modifier.size(Dimens.nextButton).semantics { contentDescription = label }.testTag("guide_next")
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().rotate(turn).clip(shape).background(if (enabled) cs.primary else cs.surfaceContainerHighest))
        Icon(
            if (last) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward, null,
            tint = if (enabled) cs.onPrimary else cs.onSurfaceVariant, modifier = Modifier.size(Dimens.nextIcon),
        )
    }
}

@Composable
private fun StepHeader(title: String, body: String) {
    val sp = LocalSpacing.current
    Column(Modifier.padding(horizontal = sp.xl, vertical = sp.m).widthIn(max = Dimens.maxSheet)) {
        Text(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(sp.s))
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Opening animation: shapes pop in around the app icon, the name rises, then it hands over to the guide. */
@Composable
private fun IntroAnimation(onDone: () -> Unit) {
    val reduced = rememberReducedMotion()
    val pop = remember { Animatable(if (reduced) 1f else 0f) }
    val word = remember { Animatable(if (reduced) 1f else 0f) }
    val out = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        if (!reduced) {
            launch { pop.animateTo(1f, AppMotion.introPop()) }
            delay(220)
            word.animateTo(1f, AppMotion.introDraw())
            delay(AppMotion.INTRO_HOLD_MS)
            out.animateTo(0f, AppMotion.introOut())
        } else delay(AppMotion.INTRO_HOLD_MS)
        onDone()
    }
    val cs = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(cs.surface).clickable(onClick = onDone).graphicsLayer { alpha = out.value }.testTag("intro"), contentAlignment = Alignment.Center) {
        ShapeCollage(pop.value)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.scale(0.6f + 0.4f * pop.value)) { AppIcon(Dimens.introIcon) }
            Spacer(Modifier.height(LocalSpacing.current.xl))
            Text(
                stringResource(R.string.app_name), style = MaterialTheme.typography.displayMedium, color = cs.onSurface,
                modifier = Modifier.graphicsLayer { alpha = word.value; translationY = (1f - word.value) * 40f },
            )
        }
    }
}

/** Expressive shapes scattered around the centre (used by the intro and the Welcome page). */
@Composable
private fun ShapeCollage(progress: Float, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    data class Piece(val shape: Shape, val color: Color, val size: androidx.compose.ui.unit.Dp, val x: Float, val y: Float, val rot: Float)
    val pieces = listOf(
        Piece(MaterialShapes.Cookie9Sided.toShape(), cs.primaryContainer, Dimens.midShape, -0.62f, -0.52f, 15f),
        Piece(MaterialShapes.Clover4Leaf.toShape(), cs.tertiaryContainer, Dimens.smallShape * 1.4f, 0.66f, -0.40f, -20f),
        Piece(MaterialShapes.Sunny.toShape(), cs.secondaryContainer, Dimens.smallShape * 1.6f, 0.60f, 0.55f, 10f),
        Piece(MaterialShapes.Pentagon.toShape(), cs.surfaceContainerHighest, Dimens.smallShape, -0.58f, 0.60f, -12f),
        Piece(MaterialShapes.Pill.toShape(), cs.primary.copy(alpha = 0.18f), Dimens.pillShapeW, -0.05f, 0.78f, 25f),
    )
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val halfW = maxWidth / 2; val halfH = maxHeight / 2
        pieces.forEachIndexed { i, p ->
            val local = ((progress * 1.3f) - i * 0.06f).coerceIn(0f, 1f)
            Box(
                Modifier.offset(halfW * p.x, halfH * p.y).size(p.size).scale(local).rotate(p.rot * (2f - local))
                    .clip(p.shape).background(p.color),
            )
        }
    }
}

@Composable
private fun WelcomeStep() {
    val sp = LocalSpacing.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(Dimens.collageHeight * 0.62f), contentAlignment = Alignment.Center) {
            ShapeCollage(1f)
            Box(Modifier.size(Dimens.bigShape * 0.72f).clip(MaterialShapes.Cookie12Sided.toShape()).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                AppIcon(Dimens.aboutIcon)
            }
        }
        StepHeader(stringResource(R.string.onb_title), stringResource(R.string.onb_body))
        Spacer(Modifier.height(sp.s))
        Group(
            Modifier.widthIn(max = Dimens.maxSheet),
            { Feature(Icons.Rounded.PlayCircle, R.string.onb_1_t, R.string.onb_1_b) },
            { Feature(Icons.Rounded.Lock, R.string.onb_2_t, R.string.onb_2_b) },
            { Feature(Icons.Rounded.History, R.string.onb_3_t, R.string.onb_3_b) },
        )
        Spacer(Modifier.height(sp.l))
    }
}

@Composable
private fun Feature(icon: ImageVector, t: Int, b: Int) {
    val sp = LocalSpacing.current
    Row(Modifier.fillMaxWidth().padding(sp.l).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        ColorIcon(icon)
        Spacer(Modifier.width(sp.l))
        Column {
            Text(stringResource(t), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(b), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DoneStep() {
    val sp = LocalSpacing.current
    val reduced = rememberReducedMotion()
    val pop = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, AppMotion.pop()) }
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(sp.xl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(Dimens.bigShape * 0.8f).scale(pop.value).clip(MaterialShapes.SoftBurst.toShape()).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Check, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(Dimens.lockIcon))
        }
        Spacer(Modifier.height(sp.xl))
        Text(stringResource(R.string.guide_done_title), style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(sp.s))
        Text(stringResource(R.string.guide_done_body), style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = Dimens.maxSheet))
    }
}

/** Theme step: Auto / Light / Dark, Pure black (only for Auto and Dark), wallpaper colours. */
@Composable
private fun ThemeContent(vm: MainViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    val rows = buildList<@Composable () -> Unit> {
        add {
            Column(Modifier.padding(horizontal = sp.l, vertical = sp.m + sp.xxs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ColorIcon(Icons.Rounded.Palette); Spacer(Modifier.width(sp.l))
                    Text(stringResource(R.string.set_theme), style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(sp.m))
                ConnectedGroup(
                    ThemeMode.entries.map { stringResource(themeLabel(it)) }, ThemeMode.entries.indexOf(s.theme),
                    { i -> vm.updateSettings { it.copy(theme = ThemeMode.entries[i]) } },
                    icons = listOf(Icons.Rounded.BrightnessAuto, Icons.Rounded.LightMode, Icons.Rounded.DarkMode), tagPrefix = "guide_theme", fill = true,
                )
            }
        }
        if (s.theme != ThemeMode.LIGHT) add {
            SettingRow(Icons.Rounded.Contrast, Color.Unspecified, stringResource(R.string.set_pure_black), stringResource(R.string.set_pure_black_d), checked = s.pureBlack, modifier = Modifier.testTag("guide_pure_black")) {
                vm.updateSettings { it.copy(pureBlack = !it.pureBlack) }
            }
        }
        if (Build.VERSION.SDK_INT >= 31) add {
            SettingRow(Icons.Rounded.AutoAwesome, Color.Unspecified, stringResource(R.string.set_dynamic), stringResource(R.string.set_dynamic_d), checked = s.dynamicColor) {
                vm.updateSettings { it.copy(dynamicColor = !it.dynamicColor) }
            }
        }
    }
    Group(Modifier.widthIn(max = Dimens.maxContent), *rows.toTypedArray())
}

private fun themeLabel(m: ThemeMode) = when (m) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

/** "WhatsApp folders" opened from Settings (the same list as the guide's Connect page). */
@Composable
fun SetupScreen(vm: MainViewModel, onContinue: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        SubTopBar(stringResource(R.string.set_folders), onBack, subtitle = stringResource(if (vm.repo.scanner.usesFolderPicker()) R.string.setup_body else R.string.setup_body_legacy))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            ConnectContent(vm)
            Spacer(Modifier.height(LocalSpacing.current.s))
            Group(Modifier.widthIn(max = Dimens.maxContent), {
                SettingRow(Icons.Rounded.Search, Color.Unspecified, stringResource(R.string.folder_check), stringResource(R.string.folder_check_d), modifier = Modifier.testTag("setup_folder_check")) {
                    vm.openFolderCheck(com.sushant.saveone.ui.Screen.SETUP)
                }
            })
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(LocalSpacing.current.l), horizontalArrangement = Arrangement.End) {
            GlossyButton(stringResource(R.string.done), onContinue, modifier = Modifier.testTag("continue"))
        }
    }
}

/** Per-app connect list: folder picker per app on Android 11+, one storage permission on Android 8–10. */
@Composable
fun ConnectContent(vm: MainViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val status by vm.status.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val picker = vm.repo.scanner.usesFolderPicker()
    var pending by rememberSaveable { mutableIntStateOf(-1) }
    var permTick by remember { mutableIntStateOf(0) }
    val sp = LocalSpacing.current
    val wrongFolder = stringResource(R.string.wrong_folder)

    val treeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        val source = Source.entries.getOrNull(pending) ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ref = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                vm.repo.scanner.resolvePicked(uri)
            }
            if (ref == null) {
                runCatching { ctx.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                vm.showSnack(wrongFolder)
            } else vm.setFolder(source, ref)
        }
    }
    val legacyPerms = remember {
        if (Build.VERSION.SDK_INT <= 28) arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.repo.prefs.storageAsked = true
        permTick++
        vm.refresh()
    }
    val legacyGranted = remember(permTick) { legacyPerms.all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED } }

    Column(Modifier.widthIn(max = Dimens.maxContent)) {
        if (!picker && !legacyGranted) {
            GlossyButton(stringResource(R.string.allow_access), {
                val activity = ctx as? android.app.Activity
                val blocked = vm.repo.prefs.storageAsked && activity != null && legacyPerms.none { activity.shouldShowRequestPermissionRationale(it) }
                if (blocked) runCatching { ctx.startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))) }
                else permLauncher.launch(legacyPerms)
            }, Modifier.padding(horizontal = sp.xl, vertical = sp.s).testTag("allow_access"))
        }
        Group(Modifier, *Source.entries.mapIndexed { i, s ->
            val row: @Composable () -> Unit = {
                val connected = s in status.connected
                val count = status.items.count { it.source == s }
                val installed = s.pkg == null || vm.isInstalled(s.pkg)
                val sub = when {
                    connected -> pluralStringResource(R.plurals.connected_n, count, count)
                    s == Source.DUAL -> stringResource(R.string.dual_hint)
                    !installed -> stringResource(R.string.not_found)
                    s in status.lost -> stringResource(R.string.lost_title)
                    else -> stringResource(R.string.not_connected)
                }
                SourceRow(
                    s, sub, connected,
                    actionLabel = when {
                        connected && (picker || s == Source.DUAL) -> stringResource(R.string.disconnect)
                        connected -> null
                        s == Source.DUAL -> stringResource(R.string.add_folder)
                        picker -> stringResource(R.string.connect)
                        else -> null
                    },
                ) {
                    if (connected && (picker || s == Source.DUAL)) {
                        folders[s]?.let { ref -> runCatching { ctx.contentResolver.releasePersistableUriPermission(StatusScanner.parseRef(ref).first, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
                        vm.setFolder(s, null)
                    } else {
                        pending = i
                        runCatching { treeLauncher.launch(StatusScanner.initialUri(s)) }.onFailure { vm.showSnack(wrongFolder) }
                    }
                }
            }
            row
        }.toTypedArray())
        // What you'll see: sets expectations so "missing" statuses aren't a surprise.
        Surface(
            shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.padding(sp.l).fillMaxWidth(),
        ) {
            Row(Modifier.padding(sp.l), verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.Visibility, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(Modifier.width(sp.m))
                Column {
                    Text(stringResource(R.string.see_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text(stringResource(if (picker) R.string.see_body else R.string.see_body_legacy), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
    }
}

@Composable
private fun SourceRow(s: Source, sub: String, connected: Boolean, actionLabel: String?, onAction: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val sp = LocalSpacing.current
    Row(Modifier.fillMaxWidth().heightIn(min = Dimens.toolbarHeight + sp.s).padding(horizontal = sp.l, vertical = sp.m), verticalAlignment = Alignment.CenterVertically) {
        val shape = if (connected) MaterialShapes.Cookie9Sided.toShape() else CircleShape
        Box(Modifier.size(Dimens.avatar).clip(shape).background(if (connected) cs.primary else cs.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Icon(if (connected) Icons.Rounded.Check else Icons.Rounded.Folder, null, tint = if (connected) cs.onPrimary else cs.onSurfaceVariant, modifier = Modifier.size(Dimens.iconSmall + sp.xxs))
        }
        Spacer(Modifier.width(sp.l))
        Column(Modifier.weight(1f)) {
            Text(s.label, style = MaterialTheme.typography.titleMedium)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
        if (actionLabel != null) FilledTonalButton(onClick = onAction, shapes = androidx.compose.material3.ButtonDefaults.shapes(), modifier = Modifier.testTag("connect_${s.name}")) { Text(actionLabel) }
    }
}

/** Bring over Saveo saves, opened from Settings. */
@Composable
fun ImportScreen(vm: MainViewModel, onBack: () -> Unit) {
    val p by vm.importProgress.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        SubTopBar(stringResource(R.string.import_title), onBack, subtitle = stringResource(R.string.import_body))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { ImportContent(vm) }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(LocalSpacing.current.l), horizontalArrangement = Arrangement.End) {
            GlossyButton(stringResource(R.string.done), { vm.finishImport() }, enabled = !p.running, modifier = Modifier.testTag("import_done"))
        }
    }
}

/**
 * Two picks — Saveo kept photos in Pictures/Saveo and videos in Movies/Saveo. Each is copied as hidden saves
 * (duplicates skipped). Hidden Saveo saves must first be shown in the gallery from the old app.
 */
@Composable
fun ImportContent(vm: MainViewModel) {
    val p by vm.importProgress.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    var picks by rememberSaveable { mutableStateOf(setOf<String>()) }
    var which by rememberSaveable { mutableStateOf("") }
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            picks = picks + which
            vm.importFolder(uri)
        }
    }
    fun initial(rel: String): Uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$rel")
    Column(Modifier.widthIn(max = Dimens.maxContent)) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.padding(horizontal = sp.l).fillMaxWidth()) {
            Row(Modifier.padding(sp.l)) {
                Icon(Icons.Rounded.DriveFileMove, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                Spacer(Modifier.width(sp.m))
                Text(stringResource(R.string.import_first), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
        }
        Spacer(Modifier.height(sp.m))
        Group(
            Modifier,
            {
                SettingRow(Icons.Rounded.Image, Color.Unspecified, stringResource(R.string.import_photos), stringResource(if ("p" in picks) R.string.import_picked else R.string.import_photos_d),
                    modifier = Modifier.testTag("import_photos"), enabled = !p.running) {
                    which = "p"; runCatching { launcher.launch(initial("Pictures/Saveo")) }
                }
            },
            {
                SettingRow(Icons.Rounded.Movie, Color.Unspecified, stringResource(R.string.import_videos), stringResource(if ("v" in picks) R.string.import_picked else R.string.import_videos_d),
                    modifier = Modifier.testTag("import_videos"), enabled = !p.running) {
                    which = "v"; runCatching { launcher.launch(initial("Movies/Saveo")) }
                }
            },
        )
        AnimatedVisibility(p.running || p.finished) {
            Column(Modifier.padding(sp.l).fillMaxWidth()) {
                if (p.running) {
                    LinearWavyProgressIndicator(
                        progress = { if (p.total == 0) 0f else p.done / p.total.toFloat() },
                        modifier = Modifier.fillMaxWidth().height(Dimens.progressHeight).testTag("import_progress"),
                    )
                    Spacer(Modifier.height(sp.s))
                    Text(stringResource(R.string.import_running, p.done, p.total), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(pluralStringResource(R.plurals.import_added, p.added, p.added), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

