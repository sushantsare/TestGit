package com.sushant.newsone.ui.screens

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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.newsone.R
import com.sushant.newsone.data.Keep
import com.sushant.newsone.data.Sources
import com.sushant.newsone.data.ThemeMode
import com.sushant.newsone.ui.AppVm
import com.sushant.newsone.ui.components.Group
import com.sushant.newsone.ui.components.GroupPos
import com.sushant.newsone.ui.components.GroupedItem
import com.sushant.newsone.ui.components.ItemRow
import com.sushant.newsone.ui.components.SegmentRow
import com.sushant.newsone.ui.components.ShapeMorphNextButton
import com.sushant.newsone.ui.components.groupPos
import com.sushant.newsone.ui.components.keepLabel
import com.sushant.newsone.ui.theme.AppMotion
import com.sushant.newsone.ui.theme.Dimens
import com.sushant.newsone.ui.theme.LocalSpacing
import com.sushant.newsone.ui.theme.isDark
import com.sushant.newsone.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay

private const val STEPS = 6

/**
 * Fresh installs only: a short opening animation, then the setup guide adapted to NewsOne: welcome → pick sources
 * → when to fetch → keep old news → look (theme + pure black) → all set (starts the first 7-day fetch). No
 * permission is asked here: notifications are asked when he turns them on in Settings. No "show again", no
 * "What's new".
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
    val s by vm.settings.collectAsStateWithLifecycle()
    val sources by vm.sources.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(1) }
    var forward by remember { mutableStateOf(true) }
    fun go(to: Int) {
        forward = to > step
        step = to.coerceIn(1, STEPS)
    }
    val finish: () -> Unit = { vm.finishSetup() }
    BackHandler(step > 1) { go(step - 1) }
    val nextLabel = stringResource(if (step == STEPS) R.string.done else R.string.next)

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.xs).heightIn(min = sp.xxxl), verticalAlignment = Alignment.CenterVertically) {
            if (step > 1) IconButton(onClick = { go(step - 1) }, modifier = Modifier.testTag("back")) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back)) }
            Spacer(Modifier.weight(1f))
            if (step == 1) TextButton(onClick = finish, modifier = Modifier.testTag("skip_setup")) { Text(stringResource(R.string.guide_skip)) }
        }
        AnimatedContent(step, modifier = Modifier.weight(1f), transitionSpec = {
            val dir = if (forward) 1 else -1
            (slideInHorizontally(AppMotion.stepIn()) { it / 5 * dir } + fadeIn(AppMotion.stepIn())) togetherWith
                (slideOutHorizontally(AppMotion.stepOut()) { -it / 6 * dir } + fadeOut(AppMotion.stepOut()))
        }, label = "step") { st ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = sp.xl).widthIn(max = Dimens.formMaxWidth)) {
                when (st) {
                    1 -> Page(R.string.guide1_title, R.string.guide1_body) { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { AppBadge() } }

                    2 -> Page(R.string.guide2_title, R.string.guide2_body) {
                        Group {
                            sources.forEachIndexed { i, src ->
                                GroupedItem(groupPos(i, sources.size), onClick = { vm.setSourceEnabled(src, !src.enabled) }, modifier = Modifier.testTag("setup_src_${src.id}")) {
                                    ItemRow(Sources.name(src.id), trailing = { Switch(src.enabled, null) })
                                }
                            }
                        }
                    }

                    3 -> Page(R.string.guide3_title, R.string.guide3_body) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(sp.groupGap)) {
                            listOf(R.string.time_morning, R.string.time_night).forEachIndexed { i, label ->
                                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.weight(1f)) {
                                    Column(Modifier.padding(sp.l), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(painterResource(if (i == 0) R.drawable.ic_today else R.drawable.ic_event), null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.height(sp.s))
                                        Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(sp.m))
                        GroupedItem(GroupPos.SINGLE, onClick = { vm.setAutoFetch(!s.autoFetch) }, modifier = Modifier.testTag("setup_auto")) {
                            ItemRow(stringResource(R.string.auto_fetch), stringResource(R.string.auto_fetch_body), trailing = { Switch(s.autoFetch, null) })
                        }
                    }

                    4 -> Page(R.string.guide4_title, R.string.guide4_body) {
                        val keeps = listOf(Keep.M3, Keep.M6, Keep.Y1, Keep.FOREVER)
                        Group {
                            keeps.forEachIndexed { i, k ->
                                GroupedItem(groupPos(i, keeps.size), onClick = { vm.setKeep(k) }, selected = s.keep == k, modifier = Modifier.testTag("setup_keep_$i")) {
                                    ItemRow(keepLabel(k, s.customKeepDays), trailing = { RadioButton(s.keep == k, null) })
                                }
                            }
                        }
                    }

                    5 -> Page(R.string.setup_look_title, R.string.setup_look_body) {
                        SegmentRow(
                            listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                            s.theme.ordinal, "setup_theme",
                        ) { vm.setTheme(ThemeMode.entries[it]) }
                        Spacer(Modifier.height(sp.m))
                        val dark = isDark(s.theme)
                        GroupedItem(GroupPos.SINGLE, onClick = if (dark) ({ vm.setPureBlack(!s.pureBlack) }) else null, modifier = Modifier.testTag("setup_black")) {
                            ItemRow(stringResource(R.string.pure_black), stringResource(if (dark) R.string.pure_black_body else R.string.pure_black_sub_off), trailing = { Switch(s.pureBlack && dark, null, enabled = dark) })
                        }
                    }

                    else -> Page(R.string.guide5_title, R.string.guide5_body) { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { AppBadge() } }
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
