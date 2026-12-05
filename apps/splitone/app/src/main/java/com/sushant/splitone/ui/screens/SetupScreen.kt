package com.sushant.splitone.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.sushant.splitone.R
import com.sushant.splitone.ui.AppVm
import com.sushant.splitone.ui.components.AccentButton
import com.sushant.splitone.ui.components.AppCard
import com.sushant.splitone.ui.theme.AppMotion
import com.sushant.splitone.ui.theme.Dimens
import com.sushant.splitone.ui.theme.LocalAppColors
import com.sushant.splitone.ui.theme.LocalSpacing
import com.sushant.splitone.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay

private const val STEPS = 3

/**
 * Fresh installs only: the opening animation, then three guide pages (what SplitOne does → the three steps →
 * notifications, the one core permission). No "show again" anywhere; no "What's new" screen.
 */
@Composable
fun SetupScreen(vm: AppVm) {
    var intro by rememberSaveable { mutableStateOf(true) }
    if (intro) Intro { intro = false } else Guide(vm)
}

/** Icon pops in, the scissors snip once, the wordmark and tagline fade in. Tap skips. */
@Composable
private fun Intro(onDone: () -> Unit) {
    val reduced = rememberReducedMotion()
    val pop = remember { Animatable(0f) }
    val snip = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    val out = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        if (reduced) { delay(AppMotion.INTRO_STATIC_MS); onDone(); return@LaunchedEffect }
        pop.animateTo(1f, AppMotion.introPop())
        snip.animateTo(1f, AppMotion.snip())
        snip.animateTo(0f, AppMotion.snip())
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
            Box(
                Modifier.size(Dimens.wordmarkIcon).scale(pop.value).rotate(snip.value * AppMotion.SNIP_DEG)
                    .clip(MaterialTheme.shapes.extraLarge).background(LocalAppColors.current.card),
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(Dimens.wordmarkIcon * ICON_SCALE))
            }
            Spacer(Modifier.height(LocalSpacing.current.l))
            Wordmark(Modifier.graphicsLayer { alpha = title.value }, MaterialTheme.typography.headlineMedium)
            Text(
                stringResource(R.string.tagline), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer { alpha = title.value },
            )
        }
    }
}

private const val ICON_SCALE = 1.5f

@Composable
private fun Guide(vm: AppVm) {
    val sp = LocalSpacing.current
    var step by rememberSaveable { mutableIntStateOf(1) }
    var forward by remember { mutableStateOf(true) }
    fun go(to: Int) { forward = to > step; step = to.coerceIn(1, STEPS) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.finishSetup() }
    BackHandler(step > 1) { go(step - 1) } // system Back goes to the previous step, not out of the app

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget).padding(horizontal = sp.xs), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            if (step < STEPS) TextButton(onClick = { go(STEPS) }, modifier = Modifier.testTag("skip_setup")) { Text(stringResource(R.string.skip)) }
        }
        AnimatedContent(step, modifier = Modifier.weight(1f), transitionSpec = {
            val dir = if (forward) 1 else -1
            (slideInHorizontally(AppMotion.stepIn()) { it / 5 * dir } + fadeIn(AppMotion.stepIn())) togetherWith
                (slideOutHorizontally(AppMotion.stepOut()) { -it / 6 * dir } + fadeOut(AppMotion.stepOut()))
        }, label = "step") { st ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = sp.xl + sp.xs),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = Dimens.formMaxWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (st) {
                        1 -> Page(R.string.guide1_title, R.string.guide1_body) {
                            AppCard(Modifier.size(Dimens.guideCard)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(Dimens.guideArt * ICON_SCALE))
                                }
                            }
                        }

                        2 -> Page(R.string.guide2_title, R.string.guide2_body, artFirst = true) {
                            Step(1, R.string.step1_title, R.string.step1_body)
                            Step(2, R.string.step2_title, R.string.step2_body)
                            Step(3, R.string.step3_title, R.string.step3_body)
                        }

                        else -> Page(R.string.guide3_title, if (Build.VERSION.SDK_INT >= 33) R.string.guide3_body else R.string.guide3_body_old) {
                            AppCard(Modifier.size(Dimens.guideCard)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.NotificationsActive, null, tint = LocalAppColors.current.accent, modifier = Modifier.size(Dimens.guideIcon))
                                }
                            }
                        }
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = sp.xl, vertical = sp.l), horizontalAlignment = Alignment.CenterHorizontally) {
            Dots(step)
            Spacer(Modifier.height(sp.l))
            if (step < STEPS) {
                AccentButton(stringResource(R.string.next), null, Modifier.fillMaxWidth().testTag("setup_next")) { go(step + 1) }
            } else if (Build.VERSION.SDK_INT >= 33) {
                AccentButton(stringResource(R.string.allow_notifications), null, Modifier.fillMaxWidth().testTag("setup_allow")) {
                    ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                TextButton(onClick = { vm.finishSetup() }, modifier = Modifier.testTag("setup_not_now")) { Text(stringResource(R.string.not_now)) }
            } else {
                AccentButton(stringResource(R.string.get_started), null, Modifier.fillMaxWidth().testTag("setup_allow")) { vm.finishSetup() }
            }
        }
    }
}

@Composable
private fun Page(title: Int, body: Int, artFirst: Boolean = false, art: @Composable () -> Unit) {
    val sp = LocalSpacing.current
    Column(Modifier.fillMaxWidth().padding(top = sp.xxl).testTag("step_page"), horizontalAlignment = Alignment.CenterHorizontally) {
        if (!artFirst) { art(); Spacer(Modifier.height(sp.xxl)) } else { art(); Spacer(Modifier.height(sp.xl)) }
        Text(stringResource(title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(sp.m))
        Text(stringResource(body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(sp.xl))
    }
}

@Composable
private fun Step(n: Int, title: Int, body: Int) {
    val sp = LocalSpacing.current
    AppCard(Modifier.fillMaxWidth().padding(bottom = sp.s)) {
        Row(Modifier.padding(horizontal = sp.m + sp.xxs, vertical = sp.s), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(Dimens.stepNumber).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                Text(n.toString(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Spacer(Modifier.width(sp.m + sp.xxs))
            Column {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Dots(step: Int) {
    val sp = LocalSpacing.current
    val label = stringResource(R.string.setup_step, step, STEPS)
    Row(horizontalArrangement = Arrangement.spacedBy(sp.xs + sp.xxs), modifier = Modifier.semantics { contentDescription = label }.testTag("step_count")) {
        (1..STEPS).forEach { i ->
            Box(
                Modifier.size(if (i == step) Dimens.dotWide else Dimens.dot, Dimens.dot).clip(CircleShape)
                    .background(if (i == step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}
