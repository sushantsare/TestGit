package com.sushant.gymone.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.gymone.R
import com.sushant.gymone.data.AppClock
import com.sushant.gymone.data.DeviceState
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Reminder
import com.sushant.gymone.data.Settings
import com.sushant.gymone.ui.AppVm
import com.sushant.gymone.ui.GymData
import com.sushant.gymone.ui.LocalSnack
import com.sushant.gymone.ui.WhiteBarIcons
import com.sushant.gymone.ui.components.AppCard
import com.sushant.gymone.ui.components.BigButton
import com.sushant.gymone.ui.components.Btn
import com.sushant.gymone.ui.components.EndText
import com.sushant.gymone.ui.components.GroupColumn
import com.sushant.gymone.ui.components.GroupRow
import com.sushant.gymone.ui.components.NumberDialog
import com.sushant.gymone.ui.components.ShapeMorphNextButton
import com.sushant.gymone.ui.components.Stepper
import com.sushant.gymone.ui.components.SwitchRow
import com.sushant.gymone.ui.components.groupShape
import com.sushant.gymone.ui.components.rememberFlower
import com.sushant.gymone.ui.components.rememberHaptics
import com.sushant.gymone.ui.go
import com.sushant.gymone.ui.theme.AppMotion
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.HeroShapes
import com.sushant.gymone.ui.theme.LocalAppColors
import com.sushant.gymone.ui.theme.LocalSpacing
import com.sushant.gymone.ui.theme.capped
import com.sushant.gymone.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


private const val STEPS = 5
private const val REMIND = 3
private const val BACKUP = 4
private const val HOUR = 60

/** Fresh installs only: a short opening animation, then five pages that each set something. */
@Composable
fun SetupScreen(vm: AppVm) {
    var intro by rememberSaveable { mutableStateOf(true) }
    if (intro) Intro { intro = false } else Guide(vm)
}

@Composable
private fun Intro(onDone: () -> Unit) {
    val reduced = rememberReducedMotion()
    val c = LocalAppColors.current
    val grow = remember { Animatable(0f) }
    val pop = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    val out = remember { Animatable(1f) }
    WhiteBarIcons(nav = true)
    LaunchedEffect(Unit) {
        if (reduced) { onDone(); return@LaunchedEffect }
        launch { grow.animateTo(1f, AppMotion.introDraw()) }
        pop.animateTo(1f, AppMotion.introPop())
        title.animateTo(1f, AppMotion.introGrow())
        delay(AppMotion.INTRO_HOLD_MS)
        out.animateTo(0f, AppMotion.introOut())
        onDone()
    }
    val flower = rememberFlower(8)
    Box(
        Modifier.fillMaxSize().background(c.hero).clickable(remember { MutableInteractionSource() }, null) { onDone() }.semantics { contentDescription = "GymOne" }.testTag("intro"),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.requiredSize(Dimens.introBig).graphicsLayer { scaleX = grow.value; scaleY = grow.value; rotationZ = 45f * (1 - grow.value); alpha = 0.5f * out.value }.clip(flower).background(c.heroShape))
        Box(Modifier.requiredSize(Dimens.introMid).graphicsLayer { scaleX = grow.value; scaleY = grow.value; rotationZ = -45f * (1 - grow.value); alpha = out.value }.clip(flower).background(c.heroShape))
        Box(Modifier.size(Dimens.introIcon).graphicsLayer { scaleX = pop.value; scaleY = pop.value; rotationZ = -90f * (1 - pop.value); alpha = out.value }.clip(flower).background(c.ice), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_barbell), null, Modifier.size(Dimens.introIconInner), tint = c.onIce)
        }
        Text("GymOne", style = MaterialTheme.typography.displaySmall.capped(), color = c.onHero, modifier = Modifier.offset(y = Dimens.introIcon * 0.93f).graphicsLayer { alpha = title.value * out.value })
    }
}

@Composable
private fun Guide(vm: AppVm) {
    val sp = LocalSpacing.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val dev by vm.device.collectAsStateWithLifecycle()
    val data by vm.data.collectAsStateWithLifecycle()
    val snack = LocalSnack.current
    val h = rememberHaptics()
    var step by rememberSaveable { mutableIntStateOf(1) }
    var weight by rememberSaveable { mutableStateOf(72.0) }
    var goal by rememberSaveable { mutableStateOf(75.0) }
    var remind by rememberSaveable { mutableStateOf(true) }
    var at by rememberSaveable { mutableIntStateOf(s.reminderAt) }
    var phone by rememberSaveable { mutableStateOf(true) }
    var forward by remember { mutableStateOf(true) }
    fun go(to: Int) { forward = to > step; step = to.coerceIn(1, STEPS) }
    // a refused notification permission turns the reminder off and moves on; Settings can turn it on again
    val ask = rememberReminderAsk(vm) { remind = false }
    val restore = rememberRestore(vm) { snack.show("Backup restored") }
    val connect = rememberDriveConnect(vm) { ok -> snack.show(if (ok) "Google Drive is connected" else "Could not write the backup file") }
    val next = {
        h.tick()
        when (step) {
            REMIND -> { if (remind) ask(at) else vm.reminder(false, at); go(step + 1) }
            BACKUP -> { vm.deviceSet({ it.copy(phoneCopy = phone && android.os.Build.VERSION.SDK_INT >= 29) }); go(step + 1) }
            STEPS -> vm.finishSetup(weight, goal)
            else -> go(step + 1)
        }
    }
    BackHandler(step > 1) { go(step - 1) }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = Dimens.formMaxWidth).fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            AnimatedContent(step, Modifier.weight(1f), transitionSpec = {
                val dir = if (forward) 1 else -1
                (slideInHorizontally(AppMotion.stepIn()) { it / 5 * dir } + fadeIn(AppMotion.stepIn())) togetherWith (slideOutHorizontally(AppMotion.stepOut()) { -it / 6 * dir } + fadeOut(AppMotion.stepOut()))
            }, label = "step") { st ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = sp.xl).padding(top = sp.xxxl, bottom = sp.l)) {
                    when (st) {
                        1 -> Body(weight, goal, { weight = it }, { goal = it })
                        2 -> Week()
                        REMIND -> Remind(remind, at, { remind = it }) { at = it }
                        BACKUP -> Keep(dev, phone, { phone = it }, connect) { restore(false) }
                        else -> Ready(data)
                    }
                }
            }
            GuideBar(step, { go(step - 1) }, next)
        }
    }
}

@Composable
private fun GuideBar(step: Int, onBack: () -> Unit, onNext: () -> Unit) {
    val sp = LocalSpacing.current
    Row(Modifier.fillMaxWidth().padding(start = sp.m, end = sp.xl, bottom = sp.xl), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.widthIn(min = Dimens.nextShape)) { if (step > 1) TextButton(onBack, Modifier.testTag("setup_back")) { Text("Back", style = MaterialTheme.typography.labelLarge) } }
        Row(Modifier.weight(1f).semantics { contentDescription = "Step $step of $STEPS" }.testTag("step_count"), horizontalArrangement = Arrangement.spacedBy(sp.s, Alignment.CenterHorizontally)) {
            repeat(STEPS) { i ->
                val w by animateDpAsState(if (i + 1 == step) Dimens.pageDotWide else Dimens.pageDot, label = "dot")
                Box(Modifier.size(w, Dimens.pageDot).clip(CircleShape).background(if (i + 1 == step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest))
            }
        }
        ShapeMorphNextButton(step, STEPS, if (step == STEPS) "Finish" else "Next", onNext)
    }
}

@Composable
private fun Head(title: String, body: String) {
    val sp = LocalSpacing.current
    Text(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
    Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = sp.s, bottom = sp.xl))
}

@Composable
private fun Body(weight: Double, goal: Double, onWeight: (Double) -> Unit, onGoal: (Double) -> Unit) {
    val sp = LocalSpacing.current
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    val st = MaterialTheme.typography.headlineLarge
    Head("Your body", "GymOne shows how far you are from your goal.")
    AppCard {
        Text("Weight now", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = sp.s))
        Stepper(oneDecimal(weight), "kg", "setup_weight", { onWeight(tenth(weight - 0.5)) }, { onWeight(tenth(weight + 0.5)) }, { type = "w" }, size = Dimens.stepperSmall, style = st)
        Text("Goal weight", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = sp.gutter, bottom = sp.s))
        Stepper(oneDecimal(goal), "kg", "setup_goal", { onGoal(tenth(goal - 0.5)) }, { onGoal(tenth(goal + 0.5)) }, { type = "g" }, size = Dimens.stepperSmall, style = st)
    }
    when (type) {
        "w" -> NumberDialog("Weight now in kg", weight, 30.0..200.0, true, { type = null }) { onWeight(tenth(it)) }
        "g" -> NumberDialog("Goal weight in kg", goal, 30.0..200.0, true, { type = null }) { onGoal(tenth(it)) }
    }
}

@Composable
private fun Week() {
    val sp = LocalSpacing.current
    Head("Your week", "This is your plan. You can change it any time in the Plan tab.")
    GroupColumn {
        Library.dayNames.forEachIndexed { i, n ->
            Row(Modifier.fillMaxWidth().clip(groupShape(i, 7)).background(MaterialTheme.colorScheme.surfaceContainer).heightIn(min = Dimens.touchTarget).padding(horizontal = sp.l, vertical = sp.m), verticalAlignment = Alignment.CenterVertically) {
                Text(n, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(Dimens.thumbSmall))
                Text(Library.planTitles[i + 1].orEmpty(), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun Remind(on: Boolean, at: Int, onOn: (Boolean) -> Unit, onAt: (Int) -> Unit) {
    val sp = LocalSpacing.current
    val h = rememberHaptics()
    var pick by rememberSaveable { mutableStateOf(false) }
    Head("Morning reminder", "Get a notification with the day's workout.")
    AppCard {
        Row(Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget).clickable(role = Role.Switch) { h.tick(); onOn(!on) }.semantics { stateDescription = if (on) "On" else "Off" }.testTag("setup_remind"), verticalAlignment = Alignment.CenterVertically) {
            Text("Remind me", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Switch(on, null)
        }
        if (on) {
            val t = timeText(at).split(' ')
            Row(Modifier.fillMaxWidth().padding(vertical = sp.l), horizontalArrangement = Arrangement.spacedBy(sp.s, Alignment.CenterHorizontally)) {
                Text(t.first(), style = MaterialTheme.typography.displayMedium.capped(), modifier = Modifier.alignByBaseline())
                Text(t.last(), style = MaterialTheme.typography.headlineSmall.capped(), modifier = Modifier.alignByBaseline())
            }
            BigButton("Change time", { pick = true }, Modifier.fillMaxWidth().testTag("setup_time"), Btn.TONAL, R.drawable.ic_schedule, Dimens.touchTarget)
        }
    }
    val ctx = LocalContext.current
    if (on && !Reminder.canNotify(ctx)) Text("Android will ask you to allow notifications when you tap next.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = sp.l))
    if (pick) TimeDialog(at, { pick = false }, onAt)
}

@Composable
private fun Keep(dev: DeviceState, phone: Boolean, onPhone: (Boolean) -> Unit, onConnect: () -> Unit, onRestore: () -> Unit) {
    val sp = LocalSpacing.current
    Head("Keep your history", "A new phone should not mean starting again.")
    AppCard {
        Text("Google Drive backup", style = MaterialTheme.typography.titleMedium)
        Text("Saves after every workout. Android opens its file screen: choose Drive, then Save.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(sp.m))
        if (dev.driveUri.isEmpty()) {
            BigButton("Connect Google Drive", onConnect, Modifier.fillMaxWidth().testTag("setup_drive"), Btn.TONAL, R.drawable.ic_add_to_drive)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(painterResource(R.drawable.ic_check_circle_filled), null, tint = MaterialTheme.colorScheme.primary); Text("Connected", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = sp.s)) }
        }
    }
    Spacer(Modifier.height(sp.s))
    if (android.os.Build.VERSION.SDK_INT >= 29) { SwitchRow(0, 1, "Copy on this phone", "In Downloads", phone, "setup_phone", onChange = onPhone); Spacer(Modifier.height(sp.s)) }
    GroupRow(0, 1, "I have an old backup", modifier = Modifier.testTag("setup_restore"), onClick = onRestore, trailing = { EndText("Restore", true) })
}

@Composable
private fun Ready(d: GymData?) {
    val c = LocalAppColors.current
    val today = AppClock.today()
    val list = d?.planned(d.day(today), today).orEmpty()
    val name = d?.let { x -> (0L..6L).map { today + it }.firstOrNull { x.planned(x.day(it), it).isNotEmpty() }?.let { Library.title(x.day(it).planDay, true) } } ?: "Push"
    Head("Ready to lift", if (list.isEmpty() && d != null) "Today is a rest day. Your first workout is $name. Start light and do 2 sets of each for two weeks." else "Your first workout is $name. Start light and do 2 sets of each for two weeks.")
    Box(Modifier.fillMaxWidth().height(Dimens.guideHero).clip(HeroShapes.card).background(c.hero), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.requiredSize(Dimens.guideHero).clip(rememberFlower()).background(c.heroShape))
        Image(painterResource(R.drawable.body_push), null, Modifier.fillMaxWidth().padding(top = LocalSpacing.current.xl).requiredHeight(Dimens.workoutHeroMax).offset(y = LocalSpacing.current.xxxl), contentScale = ContentScale.FillHeight, alignment = Alignment.TopCenter)
    }
}
