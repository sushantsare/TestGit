@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.sushant.cueone.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.cueone.R
import com.sushant.cueone.data.ScriptLook
import com.sushant.cueone.data.Settings
import com.sushant.cueone.data.ThemeMode
import com.sushant.cueone.ui.AppVm
import com.sushant.cueone.ui.components.ChoiceCard
import com.sushant.cueone.ui.components.GroupRow
import com.sushant.cueone.ui.components.LookPreview
import com.sushant.cueone.ui.components.MainButton
import com.sushant.cueone.ui.components.ShapeMorphNextButton
import com.sushant.cueone.ui.components.ThemeChoice
import com.sushant.cueone.ui.components.rememberHaptics
import com.sushant.cueone.ui.theme.AppMotion
import com.sushant.cueone.ui.theme.AppShape
import com.sushant.cueone.ui.theme.CapFontScale
import com.sushant.cueone.ui.theme.Dimens
import com.sushant.cueone.ui.theme.LocalCamColors
import com.sushant.cueone.ui.theme.LocalSpacing
import com.sushant.cueone.ui.theme.ScriptPairs
import com.sushant.cueone.ui.theme.rememberReducedMotion
import com.sushant.cueone.ui.theme.scriptStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val STEPS = 5
private const val SLIDE_PART = 5

/** Fresh installs only: the opening animation, then the five-page guide. */
@Composable
fun SetupScreen(vm: AppVm) {
    var intro by rememberSaveable { mutableStateOf(true) }
    if (intro) Intro { intro = false } else Guide(vm)
}

/** The icon comes alive: a phone pops in, its top half lights up with the script, the record dot appears, then the name. */
@Composable
private fun Intro(onDone: () -> Unit) {
    val reduced = rememberReducedMotion()
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val cc = LocalCamColors.current
    val phone = remember { Animatable(0f) }
    val light = remember { Animatable(0f) }
    val dot = remember { Animatable(0f) }
    val name = remember { Animatable(0f) }
    val out = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        if (!reduced) {
            phone.animateTo(1f, AppMotion.introPop())
            light.animateTo(1f, AppMotion.introLight())
            dot.animateTo(1f, AppMotion.introPop())
            name.animateTo(1f, AppMotion.introPop())
            delay(AppMotion.INTRO_HOLD_MS)
            out.animateTo(0f, AppMotion.introOut())
        }
        onDone()
    }
    val app = stringResource(R.string.app_name)
    Column(
        Modifier.fillMaxSize().background(cs.background).clickable(remember { MutableInteractionSource() }, null) { onDone() }.graphicsLayer { alpha = out.value }
            .clearAndSetSemantics { contentDescription = app }.testTag("intro"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        val edge = RoundedCornerShape(Dimens.introCorner)
        Box(Modifier.graphicsLayer {
            scaleX = phone.value
            scaleY = phone.value
        }.size(Dimens.introWidth, Dimens.introHeight).clip(edge).background(cs.primary).border(Dimens.ring, cs.onBackground, edge)) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(HALF_UP * light.value).background(ScriptPairs[2].second))
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = sp.xl).graphicsLayer {
                scaleX = dot.value
                scaleY = dot.value
            }.size(Dimens.introDot).clip(CircleShape).background(cc.record).border(Dimens.ring, cc.onVideo, CircleShape))
        }
        Spacer(Modifier.height(sp.xl))
        Text(app, style = MaterialTheme.typography.displayMedium, modifier = Modifier.graphicsLayer {
            alpha = name.value.coerceIn(0f, 1f)
            scaleX = name.value
            scaleY = name.value
        })
    }
}

private const val HALF_UP = 0.5f

@Composable
private fun Guide(vm: AppVm) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(1) }
    var forward by remember { mutableStateOf(true) }
    var asked by rememberSaveable { mutableStateOf(false) }
    fun has() = listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO).all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }
    var allowed by remember { mutableStateOf(has()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        asked = true
        allowed = has()
    }
    val request = { ask.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) }
    LifecycleResumeEffect(Unit) {
        allowed = has()
        onPauseOrDispose { }
    }
    fun go(to: Int) {
        forward = to > step
        step = to.coerceIn(1, STEPS)
    }
    BackHandler(step > 1) { go(step - 1) }
    GuideContent(
        step, forward, s, allowed, asked,
        GuideActions(next = {
            when {
                step == 2 && !allowed && !asked -> request()
                step == STEPS -> vm.finishSetup()
                else -> go(step + 1)
            }
        }, allow = request, auto = { on -> vm.setLook { it.copy(auto = on) } }, pair = { p -> vm.setLook { it.copy(back = p.first.toArgb(), text = p.second.toArgb()) } }, theme = { vm.setTheme(ThemeMode.entries[it]) }, black = { vm.setPureBlack(it) }),
    )
}

class GuideActions(val next: () -> Unit = {}, val allow: () -> Unit = {}, val auto: (Boolean) -> Unit = {}, val pair: (Pair<Color, Color>) -> Unit = {}, val theme: (Int) -> Unit = {}, val black: (Boolean) -> Unit = {})

@Composable
fun GuideContent(step: Int, forward: Boolean, s: Settings, allowed: Boolean, asked: Boolean, act: GuideActions) {
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(step, modifier = Modifier.weight(1f), transitionSpec = {
            val dir = if (forward) 1 else -1
            (slideInHorizontally(AppMotion.stepIn()) { it / SLIDE_PART * dir } + fadeIn(AppMotion.stepIn())) togetherWith (slideOutHorizontally(AppMotion.stepOut()) { -it / SLIDE_PART * dir } + fadeOut(AppMotion.stepOut()))
        }, contentAlignment = Alignment.TopCenter, label = "step") { st ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.widthIn(max = Dimens.formMaxWidth).fillMaxWidth().padding(horizontal = sp.xl).padding(top = sp.xxl, bottom = sp.l)) {
                    when (st) {
                        1 -> Page(R.string.guide_1_title, R.string.guide_1_body) { MiniApp(s.look, Modifier.align(Alignment.CenterHorizontally)) }

                        2 -> Page(R.string.guide_2_title, R.string.guide_2_body) {
                            GroupRow(0, 2, stringResource(R.string.camera), "guide_camera", subtitle = stringResource(R.string.camera_why), icon = R.drawable.ic_photo_camera)
                            GroupRow(1, 2, stringResource(R.string.microphone), "guide_mic", subtitle = stringResource(R.string.mic_why), icon = R.drawable.ic_mic)
                            Spacer(Modifier.height(sp.l))
                            MainButton(stringResource(if (allowed) R.string.allowed else R.string.allow_both), "guide_allow", Modifier.fillMaxWidth(), icon = if (allowed) R.drawable.ic_check else null, enabled = !allowed,
                                colors = ButtonDefaults.buttonColors(disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer, disabledContentColor = MaterialTheme.colorScheme.onSecondaryContainer), onClick = act.allow)
                            if (asked && !allowed) Text(stringResource(R.string.guide_denied), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = sp.m))
                        }

                        STEP_SCROLL -> Page(R.string.guide_3_title, R.string.guide_3_body) {
                            Column(Modifier.selectableGroup()) {
                                ChoiceCard(R.drawable.ic_speed, stringResource(R.string.guide_auto), s.look.auto, "guide_auto") {
                                    haptics.tick()
                                    act.auto(true)
                                }
                                ChoiceCard(R.drawable.ic_swipe_vertical, stringResource(R.string.guide_manual), !s.look.auto, "guide_manual") {
                                    haptics.tick()
                                    act.auto(false)
                                }
                            }
                        }

                        STEP_COLOURS -> Page(R.string.guide_4_title, R.string.guide_4_body) {
                            LookPreview(s.look, stringResource(R.string.sample), Modifier.fillMaxWidth().height(Dimens.look))
                            PairRow(s.look, Modifier.padding(top = sp.l), onPick = act.pair)
                        }

                        else -> Page(R.string.guide_5_title, R.string.guide_5_body) { ThemeChoice(s.theme.ordinal, s.pureBlack, act.theme, act.black) }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.xl, vertical = sp.l), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.setup_step, step, STEPS), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).testTag("step_count"))
            ShapeMorphNextButton(step, STEPS, stringResource(if (step == STEPS) R.string.setup_open else R.string.setup_next), act.next)
        }
    }
}

@Composable
private fun ColumnScope.Page(title: Int, body: Int, content: @Composable ColumnScope.() -> Unit) {
    val sp = LocalSpacing.current
    Text(stringResource(title), style = MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() })
    Text(stringResource(body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = sp.s, bottom = sp.xl))
    content()
}

/** A small picture of the real camera screen in his script colours. */
@Composable
private fun MiniApp(look: ScriptLook, modifier: Modifier) {
    val sp = LocalSpacing.current
    val cc = LocalCamColors.current
    Column(modifier.width(Dimens.miniWidth).clip(AppShape.mini).background(cc.black).border(Dimens.hairline, MaterialTheme.colorScheme.outlineVariant, AppShape.mini).clearAndSetSemantics { }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(Dimens.miniScript).background(Color(look.back)).padding(sp.l).clipToBounds()) {
            CapFontScale(1f) { Text(stringResource(R.string.sample), style = scriptStyle(MINI_SIZE, look.spacing), color = Color(look.text), maxLines = MINI_LINES, modifier = Modifier.wrapContentHeight(Alignment.Top, unbounded = true)) }
        }
        Box(Modifier.padding(vertical = sp.m).size(Dimens.miniVideoWidth, Dimens.miniVideoHeight).clip(AppShape.video).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_person_filled), null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(Dimens.iconHero))
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = sp.m).size(Dimens.introDot).border(Dimens.hairline * 2, cc.onVideo, CircleShape).padding(sp.xs).clip(CircleShape).background(cc.record))
        }
    }
}

private const val MINI_SIZE = 15
private const val STEP_SCROLL = 3
private const val STEP_COLOURS = 4
private const val MINI_LINES = 6 // whole lines only, nothing cut
