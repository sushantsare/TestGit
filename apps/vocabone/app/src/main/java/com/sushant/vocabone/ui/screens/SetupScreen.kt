package com.sushant.vocabone.ui.screens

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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.vocabone.R
import com.sushant.vocabone.data.Reminders
import com.sushant.vocabone.data.ThemeMode
import com.sushant.vocabone.ui.AppVm
import com.sushant.vocabone.ui.components.Group
import com.sushant.vocabone.ui.components.GroupPos
import com.sushant.vocabone.ui.components.GroupedItem
import com.sushant.vocabone.ui.components.ItemRow
import com.sushant.vocabone.ui.components.LeadIcon
import com.sushant.vocabone.ui.components.Relation
import com.sushant.vocabone.ui.components.RelationChip
import com.sushant.vocabone.ui.components.SegmentRow
import com.sushant.vocabone.ui.components.ShapeMorphNextButton
import com.sushant.vocabone.ui.theme.AppMotion
import com.sushant.vocabone.ui.theme.Dimens
import com.sushant.vocabone.ui.theme.LocalSpacing
import com.sushant.vocabone.ui.theme.isDark
import com.sushant.vocabone.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay

private const val STEPS = 7
private val GUIDE_GOALS = listOf(10, 20, 30, 50)

/**
 * Fresh installs only: a short opening animation, then the setup guide adapted to VocabOne: welcome → adding words
 * → add from any app → practice → daily goal → look (theme + pure black) → daily reminder (the one core
 * permission: notifications, skippable). No "show again", no "What's new".
 */
@Composable
fun SetupScreen(vm: AppVm) {
    var intro by rememberSaveable { mutableStateOf(true) }
    if (intro) Intro { intro = false } else Guide(vm)
}

@Composable
private fun AppBadge(modifier: Modifier = Modifier) {
    Box(
        modifier.size(Dimens.heroIcon).clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.primary))),
        contentAlignment = Alignment.Center,
    ) { Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(Dimens.heroIcon * 1.5f)) }
}

@Composable
private fun Intro(onDone: () -> Unit) {
    val reduced = rememberReducedMotion()
    val pop = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    val out = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        if (reduced) { onDone()
            return@LaunchedEffect }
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
            .graphicsLayer { alpha = out.value }.semantics { contentDescription = appName }.testTag("intro"),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AppBadge(Modifier.scale(pop.value))
            Spacer(Modifier.height(LocalSpacing.current.l))
            Text(appName, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.graphicsLayer { alpha = title.value })
        }
    }
}

@Composable
private fun Guide(vm: AppVm) {
    val sp = LocalSpacing.current
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(1) }
    var forward by remember { mutableStateOf(true) }
    var notifDenied by rememberSaveable { mutableStateOf(false) }
    fun go(to: Int) { forward = to > step
        step = to.coerceIn(1, STEPS) }
    val finish: () -> Unit = { vm.finishSetup() }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            vm.setReminder(true)
        } else { notifDenied = true
            vm.setReminder(false) }
    }
    BackHandler(step > 1) { go(step - 1) }
    val nextLabel = stringResource(if (step == STEPS) R.string.done else R.string.next)

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.xs).heightIn(min = sp.xxxl), verticalAlignment = Alignment.CenterVertically) {
            if (step > 1) IconButton(onClick = { go(step - 1) }, modifier = Modifier.testTag("back")) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back)) }
            Spacer(Modifier.weight(1f))
            if (step <= 4) TextButton(onClick = finish, modifier = Modifier.testTag("skip_setup")) { Text(stringResource(R.string.skip)) }
        }
        AnimatedContent(step, modifier = Modifier.weight(1f), transitionSpec = {
            val dir = if (forward) 1 else -1
            (slideInHorizontally(AppMotion.stepIn()) { it / 5 * dir } + fadeIn(AppMotion.stepIn())) togetherWith
                (slideOutHorizontally(AppMotion.stepOut()) { -it / 6 * dir } + fadeOut(AppMotion.stepOut()))
        }, label = "step") { st ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = sp.xl).widthIn(max = Dimens.formMaxWidth)) {
                when (st) {
                    1 -> Page(R.string.guide_1_title, R.string.guide_1_body) { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { AppBadge() } }

                    2 -> Page(R.string.guide_2_title, R.string.guide_2_body) {
                        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(sp.l), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.sample_word), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                                Row(Modifier.background(MaterialTheme.colorScheme.primary, CircleShape).padding(horizontal = sp.m, vertical = sp.s), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(painterResource(R.drawable.ic_auto_awesome), null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(sp.l + sp.xxs))
                                    Spacer(Modifier.width(sp.xs))
                                    Text(stringResource(R.string.auto_fill), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                        }
                        Spacer(Modifier.height(sp.m))
                        Row(horizontalArrangement = Arrangement.spacedBy(sp.s - sp.xxs)) {
                            RelationChip(stringResource(R.string.sample_syn_1), Relation.SYN, large = true)
                            RelationChip(stringResource(R.string.sample_syn_2), Relation.SYN, large = true)
                            RelationChip(stringResource(R.string.sample_ant_1), Relation.ANT, large = true)
                        }
                    }

                    3 -> Page(R.string.guide_3_title, R.string.guide_3_body) {
                        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
                            Row(Modifier.padding(horizontal = sp.l, vertical = sp.m), horizontalArrangement = Arrangement.spacedBy(sp.l)) {
                                Text(stringResource(R.string.sample_copy), style = MaterialTheme.typography.labelLarge)
                                Text(stringResource(R.string.sample_share), style = MaterialTheme.typography.labelLarge)
                                Text(stringResource(R.string.process_text_label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    4 -> Page(R.string.guide_4_title, R.string.guide_4_body) {
                        Group {
                            GroupedItem(GroupPos.FIRST) { ItemRow(stringResource(R.string.revise_now), lead = { LeadIcon(R.drawable.ic_style) }) }
                            GroupedItem(GroupPos.MIDDLE) { ItemRow(stringResource(R.string.quick_quiz), lead = { LeadIcon(R.drawable.ic_bolt) }) }
                            GroupedItem(GroupPos.LAST) { ItemRow(stringResource(R.string.exam_mode), lead = { LeadIcon(R.drawable.ic_timer) }) }
                        }
                    }

                    5 -> Page(R.string.guide_5_title, R.string.guide_5_body) {
                        SegmentRow(GUIDE_GOALS.map { it.toString() }, GUIDE_GOALS.indexOf(s.dailyGoal).takeIf { it >= 0 } ?: 1, "setup_goal") { vm.setGoal(GUIDE_GOALS[it]) }
                    }

                    6 -> Page(R.string.setup_look_title, R.string.setup_look_body) {
                        SegmentRow(
                            listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                            s.theme.ordinal, "setup_theme",
                        ) { vm.setTheme(ThemeMode.entries[it]) }
                        Spacer(Modifier.height(sp.m))
                        val dark = isDark(s.theme)
                        GroupedItem(GroupPos.SINGLE, onClick = if (dark) ({ vm.setPureBlack(!s.pureBlack) }) else null, modifier = Modifier.testTag("setup_black")) {
                            ItemRow(stringResource(R.string.pure_black), stringResource(if (dark) R.string.pure_black_sub else R.string.pure_black_sub_off), trailing = { Switch(s.pureBlack && dark, null, enabled = dark) })
                        }
                    }

                    else -> Page(R.string.guide_6_title, R.string.guide_6_body) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(timeLabel(s.reminderMinutes), style = MaterialTheme.typography.displayMedium)
                            Spacer(Modifier.height(sp.l))
                            val granted = s.reminderOn && Reminders.canNotify(ctx)
                            FilledTonalButton(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(ctx)) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.setReminder(true)
                                },
                                enabled = !granted, modifier = Modifier.testTag("allow_notifications"),
                            ) {
                                Icon(painterResource(if (granted) R.drawable.ic_check else R.drawable.ic_notifications), null)
                                Spacer(Modifier.width(sp.s))
                                Text(stringResource(if (granted) R.string.reminder_on else R.string.allow_notifications))
                            }
                            if (notifDenied) {
                                Text(stringResource(R.string.notifications_off), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = sp.m))
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(sp.l), verticalAlignment = Alignment.CenterVertically) {
            val stepLabel = stringResource(R.string.step_of, step, STEPS)
            Row(horizontalArrangement = Arrangement.spacedBy(sp.s - sp.xxs), modifier = Modifier.padding(start = sp.s).testTag("step_count").semantics { contentDescription = stepLabel }) {
                repeat(STEPS) { i -> Box(Modifier.height(sp.pageDot).width(if (i + 1 == step) sp.pillActive else sp.pageDot).background(if (i + 1 == step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)) }
            }
            Spacer(Modifier.weight(1f))
            ShapeMorphNextButton(step, STEPS, nextLabel, onClick = { if (step == STEPS) finish() else go(step + 1) })
        }
    }
}

@Composable
private fun Page(title: Int, body: Int, content: @Composable () -> Unit) {
    val sp = LocalSpacing.current
    Column(Modifier.fillMaxWidth().padding(top = sp.xl)) {
        Box(Modifier.fillMaxWidth().heightIn(min = Dimens.introStage * 2), contentAlignment = Alignment.Center) { Column(Modifier.fillMaxWidth()) { content() } }
        Spacer(Modifier.height(sp.xl))
        Text(stringResource(title), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(sp.s))
        Text(stringResource(body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(sp.xl))
    }
}
