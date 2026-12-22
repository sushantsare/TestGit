package com.sushant.chatone.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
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
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.QrCode2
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.chatone.R
import com.sushant.chatone.data.ThemeMode
import com.sushant.chatone.ui.AppVm
import com.sushant.chatone.ui.components.AppCard
import com.sushant.chatone.ui.components.IconBadge
import com.sushant.chatone.ui.components.MorphButton
import com.sushant.chatone.ui.components.SegmentRow
import com.sushant.chatone.ui.components.SwitchRow
import com.sushant.chatone.ui.theme.AppMotion
import com.sushant.chatone.ui.theme.Dimens
import com.sushant.chatone.ui.theme.LocalAppColors
import com.sushant.chatone.ui.theme.LocalSpacing
import com.sushant.chatone.ui.theme.isDark
import com.sushant.chatone.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay

private const val STEPS = 4

/**
 * Fresh installs only: a short opening animation, then the setup guide: Welcome → notifications (core) →
 * background running (core, for reliable notifications) → done. Each permission step moves on only when granted
 * or skipped. Optional permissions (camera, mic, photos) are asked when the feature is used. No "show again".
 */
@Composable
fun SetupScreen(vm: AppVm) {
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
            Box(Modifier.size(Dimens.heroIcon).scale(pop.value).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(Dimens.heroIcon))
            }
            Spacer(Modifier.height(LocalSpacing.current.l))
            Text(appName, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.graphicsLayer { alpha = title.value })
        }
    }
}

@Composable
private fun Guide(vm: AppVm) {
    val sp = LocalSpacing.current
    var step by rememberSaveable { mutableIntStateOf(1) }
    var forward by remember { mutableStateOf(true) }
    fun go(to: Int) { forward = to > step; step = to.coerceIn(1, STEPS) }
    val next: () -> Unit = { if (step == STEPS) vm.finishSetup() else go(step + 1) }
    val nextLabel = stringResource(
        when (step) { 1 -> R.string.setup_start; STEPS -> R.string.setup_open; else -> R.string.setup_next },
    )
    BackHandler(step > 1) { go(step - 1) } // system Back goes to the previous step, not out of the app
    val context = LocalContext.current
    var notifGranted by remember { mutableStateOf(Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> notifGranted = ok; if (ok) go(step + 1) }
    var batteryOk by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        batteryOk = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.xs), verticalAlignment = Alignment.CenterVertically) {
            if (step > 1) {
                IconButton(onClick = { go(step - 1) }, modifier = Modifier.testTag("back")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back))
                }
            }
            Spacer(Modifier.weight(1f))
            if (step == 2 && !notifGranted || step == 3 && !batteryOk) {
                TextButton(onClick = { go(step + 1) }, modifier = Modifier.testTag("skip_step")) { Text(stringResource(R.string.setup_skip_step)) }
            }
        }
        AnimatedContent(step, modifier = Modifier.weight(1f), transitionSpec = {
            val dir = if (forward) 1 else -1
            (slideInHorizontally(AppMotion.stepIn()) { it / 5 * dir } + fadeIn(AppMotion.stepIn())) togetherWith
                (slideOutHorizontally(AppMotion.stepOut()) { -it / 6 * dir } + fadeOut(AppMotion.stepOut()))
        }, label = "step") { st ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = sp.xl).widthIn(max = Dimens.formMaxWidth)) {
                when (st) {
                    1 -> Page(stringResource(R.string.setup_welcome_title), stringResource(R.string.setup_welcome_body)) {
                        Feature(Icons.Outlined.Lock, stringResource(R.string.setup_feature_1))
                        Feature(Icons.Outlined.Groups, stringResource(R.string.setup_feature_2))
                        Feature(Icons.Outlined.QrCode2, stringResource(R.string.setup_feature_3))
                    }

                    2 -> Page(stringResource(R.string.setup_notif_title), stringResource(R.string.setup_notif_body)) {
                        PermissionCard(
                            granted = notifGranted, icon = Icons.Outlined.Notifications,
                            label = stringResource(R.string.setup_notif_action), done = stringResource(R.string.setup_notif_done), tag = "allow_notif",
                        ) {
                            if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else notifGranted = true
                        }
                    }

                    3 -> Page(stringResource(R.string.setup_battery_title), stringResource(R.string.setup_battery_body)) {
                        PermissionCard(
                            granted = batteryOk, icon = Icons.Outlined.BatteryChargingFull,
                            label = stringResource(R.string.setup_battery_action), done = stringResource(R.string.setup_battery_done), tag = "allow_battery",
                        ) { requestBatteryExemption(context) }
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
private fun PermissionCard(granted: Boolean, icon: ImageVector, label: String, done: String, tag: String, onClick: () -> Unit) {
    val sp = LocalSpacing.current
    val c = LocalAppColors.current
    AppCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(sp.l), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(if (granted) Icons.Outlined.Check else icon)
            Spacer(Modifier.width(sp.l))
            if (granted) {
                Text(done, style = MaterialTheme.typography.titleSmall, color = c.success, modifier = Modifier.weight(1f).testTag("${tag}_done"))
            } else {
                Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Button(onClick = onClick, modifier = Modifier.testTag(tag)) { Text(stringResource(R.string.allow)) }
            }
        }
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
    val c = LocalAppColors.current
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
