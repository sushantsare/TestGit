@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.sushant.cueone.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.viewfinder.core.ImplementationMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.cueone.R
import com.sushant.cueone.camera.Ask
import com.sushant.cueone.camera.CamInfo
import com.sushant.cueone.camera.CamVm
import com.sushant.cueone.camera.Mics
import com.sushant.cueone.camera.Note
import com.sushant.cueone.camera.Phase
import com.sushant.cueone.data.CamSettings
import com.sushant.cueone.data.Logic
import com.sushant.cueone.data.ScriptLook
import com.sushant.cueone.data.ThemeMode
import com.sushant.cueone.ui.AppVm
import com.sushant.cueone.ui.LocalNav
import com.sushant.cueone.ui.LocalSnack
import com.sushant.cueone.ui.components.ConfirmDialog
import com.sushant.cueone.ui.components.MainButton
import com.sushant.cueone.ui.components.PlainIcon
import com.sushant.cueone.ui.components.ScriptPane
import com.sushant.cueone.ui.components.rememberHaptics
import com.sushant.cueone.ui.go
import com.sushant.cueone.ui.theme.AppShape
import com.sushant.cueone.ui.theme.AppTheme
import com.sushant.cueone.ui.theme.CapFontScale
import com.sushant.cueone.ui.theme.Dimens
import com.sushant.cueone.ui.theme.LocalCamColors
import com.sushant.cueone.ui.theme.LocalSpacing
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What the camera screen shows. Kept apart from the camera itself, so every state can be tested as a picture. */
data class CamUi(
    val phase: Phase = Phase.Idle, val seconds: Long = 0, val zoom: Float = 1f, val info: CamInfo = CamInfo(ready = true),
    val locked: Boolean = false, val thumb: Bitmap? = null, val hasLast: Boolean = false, val cameraAllowed: Boolean = true, val micAllowed: Boolean = true,
)

class CamActions(
    val back: () -> Unit = {}, val options: () -> Unit = {}, val zoom: () -> Unit = {}, val flip: () -> Unit = {}, val last: () -> Unit = {},
    val record: () -> Unit = {}, val split: (Float) -> Unit = {}, val allow: () -> Unit = {},
)

private val SPLIT = 0.35f..0.65f
private const val SNAP = 0.015f
private const val FONT_CAP = 1.3f
private const val METER_BARS = 7
private const val PORTRAIT_RATIO = 9f / 16f
private const val WIDE_RATIO = 3f / 4f

@Composable
fun CameraScreen(vm: AppVm, cam: CamVm, id: Long) {
    val s by cam.settings.collectAsStateWithLifecycle()
    val mics by cam.micList.collectAsStateWithLifecycle()
    val script by remember(id) { vm.script(id) }.collectAsStateWithLifecycle(null)
    val phase by cam.phase.collectAsStateWithLifecycle()
    val seconds by cam.seconds.collectAsStateWithLifecycle()
    val paused by cam.paused.collectAsStateWithLifecycle()
    val takes by cam.takes.collectAsStateWithLifecycle()
    val zoom by cam.cam.zoom.collectAsStateWithLifecycle()
    val info by cam.cam.info.collectAsStateWithLifecycle()
    val locked by cam.locked.collectAsStateWithLifecycle()
    val last by cam.last.collectAsStateWithLifecycle()
    val ask by cam.ask.collectAsStateWithLifecycle()
    val request by cam.cam.request.collectAsStateWithLifecycle()
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val res = LocalResources.current
    val haptics = rememberHaptics()
    val owner = LocalLifecycleOwner.current
    val activity = LocalActivity.current
    var options by rememberSaveable { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(cam.granted(Manifest.permission.CAMERA) to cam.granted(Manifest.permission.RECORD_AUDIO)) }
    LifecycleResumeEffect(Unit) {
        allowed = cam.granted(Manifest.permission.CAMERA) to cam.granted(Manifest.permission.RECORD_AUDIO)
        onPauseOrDispose { }
    }
    val askAccess = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        allowed = cam.granted(Manifest.permission.CAMERA) to cam.granted(Manifest.permission.RECORD_AUDIO)
        // refused twice: Android no longer asks, so open the app's page in the phone's settings
        val dead = r.any { !it.value && activity?.shouldShowRequestPermissionRationale(it.key) == false }
        if (dead) activity?.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${activity.packageName}".toUri()))
    }

    val c = s.cam
    val mic = Mics.choose(mics, c.mic)
    // only what needs the camera to be opened again
    LaunchedEffect(allowed, c.height, c.fps, c.front, c.wide, c.steady, mic.key, phase == Phase.Idle) { if (phase == Phase.Idle) cam.show(activity as? LifecycleOwner ?: owner, c, mics) }
    DisposableEffect(Unit) { onDispose { cam.hide() } }
    Turned(activity, c.horizontal, phase != Phase.Idle)
    FollowRotation(cam.cam::setRotation)
    KeepScreenOn(activity)
    LaunchedEffect(Unit) {
        cam.notes.collect { n ->
            if (n == Note.SAVED || n == Note.SAVED_EARLY) haptics.confirm() else haptics.reject()
            snack.show(res.getString(when (n) {
                Note.SAVED -> R.string.note_saved
                Note.SAVED_EARLY -> R.string.note_saved_early
                Note.NOT_SAVED -> R.string.note_not_saved
                Note.NO_WIDE -> R.string.note_no_wide
                Note.VIDEO_GONE -> R.string.note_video_gone
            }))
        }
    }
    BackHandler(phase != Phase.Idle) { cam.recordPressed() }

    AppTheme(ThemeMode.DARK, pureBlack = false) {
        CapFontScale(FONT_CAP) {
            CameraContent(
                ui = CamUi(phase, seconds, zoom, info, locked, last?.thumb, last != null, allowed.first, allowed.second), look = s.look, cam = c, level = { cam.level.value },
                act = CamActions(
                    back = { nav.popBackStack() }, options = { options = true }, zoom = {
                        haptics.tick()
                        cam.nextZoom()
                    },
                    flip = {
                        haptics.tick()
                        cam.setCam { it.copy(front = !it.front) }
                    }, last = { nav.go("video") },
                    record = {
                        haptics.confirm()
                        cam.recordPressed()
                    }, split = { v -> cam.setCam { it.copy(split = v) } },
                    allow = { askAccess.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) },
                ),
                script = { m -> ScriptPane(script?.body.orEmpty(), s.look, moving = phase == Phase.Recording && s.look.auto && !paused, takes = takes, backLine = cam.backLine, modifier = m) },
                video = { m ->
                    request?.let { r ->
                        CameraXViewfinder(
                            surfaceRequest = r, modifier = m, implementationMode = ImplementationMode.EMBEDDED, contentScale = ContentScale.Crop,
                            isTapToFocusEnabled = !locked, isPinchToZoomEnabled = true, onZoomRatioChanged = cam.cam::zoomed,
                        )
                    }
                },
            )
        }
        if (options) {
            // side by side or one above the other: the window decides, the same way as the screen itself (tablets have no turn button)
            val side = LocalWindowInfo.current.containerSize.let { it.width > it.height }
            OptionsSheet(c.copy(horizontal = side), info, locked, onClose = { options = false }, act = OptionActions(
                wide = { cam.setCam { it.copy(wide = !it.wide) } },
                turn = {
                    options = false
                    cam.setCam { it.copy(horizontal = !it.horizontal) }
                },
                swap = {
                    options = false
                    cam.setCam { if (side) it.copy(swapH = !it.swapH) else it.copy(swapV = !it.swapV) }
                },
                grid = { cam.setCam { it.copy(grid = !it.grid) } }, steady = { cam.setCam { it.copy(steady = !it.steady) } }, lock = { cam.toggleLock() },
                settings = {
                    options = false
                    nav.go("settings")
                },
            ))
        }
        when (val a = ask) {
            Ask.Silence -> ConfirmDialog(
                stringResource(R.string.silence_title), stringResource(R.string.silence_body), stringResource(R.string.allow), stringResource(R.string.not_now),
                icon = R.drawable.ic_do_not_disturb_on, onDismiss = { cam.dismissAsk() }, onNo = { cam.silenceAnswered(false) },
            ) {
                cam.silenceAnswered(true)
                activity?.openSilenceAccess()
            }

            is Ask.LowSpace -> ConfirmDialog(
                if (a.minutes == 0L) stringResource(R.string.space_none_title) else pluralStringResource(R.plurals.space_title, a.minutes.toInt(), a.minutes),
                stringResource(R.string.space_body), stringResource(R.string.record_anyway), stringResource(R.string.cancel), icon = R.drawable.ic_movie, onDismiss = { cam.dismissAsk() },
            ) { cam.recordAnyway() }

            null -> Unit
        }
    }
}

/** Script on one side, picture and buttons on the other; which side is his choice, and the line between can be dragged. */
@Composable
fun CameraContent(ui: CamUi, look: ScriptLook, cam: CamSettings, level: () -> Float, act: CamActions, script: @Composable (Modifier) -> Unit, video: @Composable (Modifier) -> Unit) {
    var split by remember(cam.split) { mutableFloatStateOf(cam.split.coerceIn(SPLIT)) }
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).testTag("camera")) {
        val d = LocalDensity.current
        val side = maxWidth > maxHeight
        val scriptFirst = !(if (side) cam.swapH else cam.swapV)
        val total = if (side) maxWidth else maxHeight
        val scriptLen = total * split
        val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical)
        val dir = LocalLayoutDirection.current
        val top = with(d) { insets.getTop(this).toDp() }
        val bottom = with(d) { insets.getBottom(this).toDp() }
        val left = with(d) { insets.getLeft(this, dir).toDp() }
        val right = with(d) { insets.getRight(this, dir).toDp() }
        val sp = LocalSpacing.current

        // script half: its colour reaches the screen's edge, its text never goes under the clock or the gesture bar
        val sx = if (side && !scriptFirst) total - scriptLen else Dimens.zero
        val sy = if (!side && !scriptFirst) total - scriptLen else Dimens.zero
        StatusIcons(dark = !side && scriptFirst && Logic.luminance(look.back) > HALF, navDark = !side && !scriptFirst && Logic.luminance(look.back) > HALF)
        Box(
            Modifier.offset(sx, if (side) top else sy).size(if (side) scriptLen else maxWidth, if (side) maxHeight - top else scriptLen).background(Color(look.back))
                .padding(
                    start = Dimens.scriptSide.coerceAtLeast(if (!side || scriptFirst) left + sp.s else sp.l), end = Dimens.scriptSide.coerceAtLeast(if (!side || !scriptFirst) right + sp.s else sp.l),
                    top = if (!side && scriptFirst) top else sp.m, bottom = if (side || !scriptFirst) bottom else sp.m,
                ).clipToBounds(),
        ) { script(Modifier.fillMaxSize()) }

        // camera half
        val area = Area(
            x = if (side && scriptFirst) scriptLen else Dimens.zero, y = if (!side && scriptFirst) scriptLen else Dimens.zero,
            w = if (side) total - scriptLen else maxWidth, h = if (side) maxHeight else total - scriptLen,
        )
        val pad = Edges(
            left = if (side && scriptFirst) sp.l else left + sp.s, right = if (side && !scriptFirst) sp.l else right + sp.s,
            top = if (side || !scriptFirst) top + sp.xs else sp.m, bottom = if (side || scriptFirst) bottom + sp.xs else sp.m,
        )
        CameraHalf(ui, cam, side, area, pad, level, act, video)

        if (ui.phase == Phase.Idle) {
            DragLine(side, if (scriptFirst) scriptLen else total - scriptLen, maxWidth, maxHeight, onDrag = { px ->
                val by = with(d) { px.toDp() } / total
                split = (split + if (scriptFirst) by else -by).coerceIn(SPLIT)
            }, onEnd = {
                if (abs(split - HALF_SPLIT) < SNAP) split = HALF_SPLIT
                act.split(split)
            })
        }
        if (side) Box(Modifier.fillMaxWidth().height(top).background(MaterialTheme.colorScheme.surface))
    }
}

private const val HALF = 0.5
private const val HALF_SPLIT = 0.5f

private data class Area(val x: Dp, val y: Dp, val w: Dp, val h: Dp)
private data class Edges(val left: Dp, val right: Dp, val top: Dp, val bottom: Dp)

@Composable
private fun CameraHalf(ui: CamUi, cam: CamSettings, side: Boolean, a: Area, e: Edges, level: () -> Float, act: CamActions, video: @Composable (Modifier) -> Unit) {
    val sp = LocalSpacing.current
    val tall = if (cam.wide) WIDE_RATIO else PORTRAIT_RATIO
    val ratio = if (side) 1f / tall else tall
    val barH = if (side) Dimens.record + sp.l else Dimens.zero
    val roomW = a.w - e.left - e.right
    val roomH = (a.h - e.top - e.bottom - barH).coerceAtLeast(Dimens.videoMinHeight)
    val vw = minOf(roomW, roomH * ratio)
    val vh = vw / ratio
    val vx = a.x + e.left + (roomW - vw) / 2
    val vy = a.y + e.top + (roomH - vh) / 2
    val haveBeside = !side && vx - a.x >= Dimens.sideRoom
    val shade = if (side || haveBeside) Color.Transparent else LocalCamColors.current.shade
    val on = LocalCamColors.current.onVideo

    if (ui.cameraAllowed && !ui.info.failed) {
        Box(Modifier.offset(vx, vy).size(vw, vh).clip(AppShape.video).background(LocalCamColors.current.black)) {
            video(Modifier.fillMaxSize())
            if (cam.grid) Grid()
            if (ui.phase is Phase.Counting) {
                Box(Modifier.fillMaxSize().background(LocalCamColors.current.dim), contentAlignment = Alignment.Center) {
                    Text(ui.phase.n.toString(), style = MaterialTheme.typography.displayLarge, color = on, modifier = Modifier.testTag("count").semantics { liveRegion = LiveRegionMode.Assertive })
                }
            }
            Column(Modifier.fillMaxWidth().padding(top = sp.s), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                if (ui.micAllowed) Meter(level) else NoSound(act.allow)
                if (ui.locked) Pill(R.drawable.ic_lock, stringResource(R.string.focus_locked))
            }
        }
    } else {
        NoCamera(ui.info.failed && ui.cameraAllowed, Modifier.offset(a.x + e.left, a.y + e.top).size(roomW, roomH), act)
    }

    val back: @Composable () -> Unit = { PlainIcon(R.drawable.ic_arrow_back, stringResource(R.string.cd_back), "back", container = shade, content = on, onClick = act.back) }
    val opts: @Composable () -> Unit = { PlainIcon(R.drawable.ic_tune, stringResource(R.string.camera_options), "options", container = shade, content = on, onClick = act.options) }
    val flip: @Composable () -> Unit = { if (ui.info.hasFront && ui.info.hasBack) PlainIcon(R.drawable.ic_cameraswitch, stringResource(R.string.flip), "flip", container = shade, content = on, onClick = act.flip) else Spacer(Modifier.size(Dimens.touchTarget)) }
    val zoom: @Composable () -> Unit = { if (ui.cameraAllowed && !ui.info.failed) ZoomButton(ui.zoom, shade, act.zoom) else Spacer(Modifier.size(Dimens.touchTarget)) }
    val last: @Composable () -> Unit = { LastButton(ui.thumb, ui.hasLast, act.last) }
    val usable = ui.cameraAllowed && !ui.info.failed
    val idle = ui.phase == Phase.Idle

    if (side) {
        Row(Modifier.offset(a.x + e.left, a.y + e.top + roomH + sp.s).width(roomW).height(Dimens.record), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                if (idle) { back()
                    last() }
            }
            MainControl(ui.phase, usable, act.record)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                if (idle) { zoom()
                    flip()
                    opts() } else if (ui.phase == Phase.Recording) {
                    Timer(ui.seconds)
                }
            }
        }
        return
    }
    // vertical: buttons beside the picture, or on it when it is too wide for that (3:4)
    val colW = if (haveBeside) vx - a.x else Dimens.touchTarget + sp.s
    val lx = if (haveBeside) a.x else vx + sp.xs
    val rx = if (haveBeside) vx + vw else vx + vw - colW - sp.xs
    Box(Modifier.offset(lx, vy).size(colW, vh).padding(vertical = sp.xs)) {
        if (idle) {
            Box(Modifier.align(Alignment.TopCenter)) { back() }
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = sp.l)) { last() }
        }
    }
    Box(Modifier.offset(rx, vy).size(colW, vh).padding(vertical = sp.xs)) {
        if (idle) {
            Box(Modifier.align(Alignment.TopCenter)) { opts() }
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = sp.l), verticalArrangement = Arrangement.spacedBy(sp.m)) {
                zoom()
                flip()
            }
        } else if (ui.phase == Phase.Recording) {
            Box(Modifier.align(Alignment.TopCenter).padding(top = sp.s)) { Timer(ui.seconds) }
        }
    }
    Box(Modifier.offset(a.x, vy + vh - Dimens.record - sp.m).width(a.w), contentAlignment = Alignment.Center) { MainControl(ui.phase, usable, act.record) }
}

/** Record, Stop, or Cancel during 3-2-1: always in the same place. */
@Composable
private fun MainControl(phase: Phase, enabled: Boolean, onClick: () -> Unit) {
    val cc = LocalCamColors.current
    if (phase is Phase.Counting) {
        MainButton(stringResource(R.string.cancel), "cancel_count", colors = ButtonDefaults.buttonColors(containerColor = cc.cancel, contentColor = cc.onCancel), onClick = onClick)
        return
    }
    val rec = phase == Phase.Recording
    val label = stringResource(if (rec) R.string.stop else R.string.record)
    val size by animateDpAsState(if (rec) Dimens.stopSquare else Dimens.recordDot, MaterialTheme.motionScheme.fastSpatialSpec(), label = "dot")
    Box(
        Modifier.size(Dimens.record).border(Dimens.ring, cc.onVideo.copy(alpha = if (enabled) 1f else DISABLED), CircleShape).clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick).semantics { contentDescription = label }.testTag("record"),
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.size(size).clip(if (rec) AppShape.stop else CircleShape).background(cc.record.copy(alpha = if (enabled) 1f else DISABLED))) }
}

private const val DISABLED = 0.38f

@Composable
private fun ZoomButton(zoom: Float, shade: Color, onClick: () -> Unit) {
    val label = stringResource(R.string.zoom_is, Logic.zoomLabel(zoom))
    Box(
        Modifier.size(Dimens.touchTarget).clip(CircleShape).background(shade).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }.testTag("zoom"),
        contentAlignment = Alignment.Center,
    ) { Text(Logic.zoomLabel(zoom), style = MaterialTheme.typography.labelMedium, color = LocalCamColors.current.onVideo, modifier = Modifier.clearAndSetSemantics { }) }
}

@Composable
private fun LastButton(thumb: Bitmap?, has: Boolean, onClick: () -> Unit) {
    if (!has) {
        Spacer(Modifier.size(Dimens.touchTarget))
        return
    }
    val cc = LocalCamColors.current
    val label = stringResource(R.string.last_video)
    Box(Modifier.size(Dimens.touchTarget).clip(AppShape.thumb).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }.testTag("last_video"), contentAlignment = Alignment.Center) {
        Box(Modifier.size(Dimens.thumb).clip(AppShape.thumb).background(MaterialTheme.colorScheme.surfaceContainerHigh).border(Dimens.hairline * 2, cc.onVideo, AppShape.thumb), contentAlignment = Alignment.Center) {
            if (thumb != null) Image(thumb.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Icon(painterResource(R.drawable.ic_movie), null, tint = cc.onVideo)
        }
    }
}

/** Seven bars that follow the microphone. Drawn from the level directly, so nothing recomposes while he talks. */
@Composable
private fun Meter(level: () -> Float) {
    val cc = LocalCamColors.current
    val label = stringResource(R.string.sound_level)
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) { withFrameNanos { tick = it } } }
    Row(
        Modifier.clip(CircleShape).background(cc.shade).height(Dimens.meterHeight).padding(horizontal = LocalSpacing.current.s).semantics { contentDescription = label }.testTag("meter"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.xs),
    ) {
        Icon(painterResource(R.drawable.ic_mic), null, tint = cc.onVideo, modifier = Modifier.size(Dimens.iconSmall))
        Canvas(Modifier.size(Dimens.meterBar * (METER_BARS * 2 - 1), Dimens.iconSmall)) {
            val lit = if (tick >= 0) Logic.bars(level(), METER_BARS) else 0
            val w = Dimens.meterBar.toPx()
            for (i in 0 until METER_BARS) {
                val h = size.height * (MIN_BAR + (1 - MIN_BAR) * (i + 1) / METER_BARS)
                drawRoundRect(if (i < lit) cc.level else cc.levelOff, Offset(i * w * 2, (size.height - h) / 2), Size(w, h), CornerRadius(w / 2))
            }
        }
    }
}

private const val MIN_BAR = 0.3f

@Composable
private fun Pill(icon: Int, text: String) {
    val cc = LocalCamColors.current
    Row(Modifier.clip(CircleShape).background(cc.shade).padding(horizontal = LocalSpacing.current.s, vertical = LocalSpacing.current.xs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.xs)) {
        Icon(painterResource(icon), null, tint = cc.onVideo, modifier = Modifier.size(Dimens.iconSmall))
        Text(text, style = MaterialTheme.typography.labelSmall, color = cc.onVideo)
    }
}

@Composable
private fun NoSound(onClick: () -> Unit) {
    val cc = LocalCamColors.current
    MainButton(stringResource(R.string.no_sound), "allow_mic", colors = ButtonDefaults.buttonColors(containerColor = cc.shade, contentColor = cc.onVideo), onClick = onClick)
}

@Composable
private fun Timer(seconds: Long) {
    val cc = LocalCamColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.xs), modifier = Modifier.testTag("timer")) {
        Box(Modifier.size(Dimens.timerDot).clip(CircleShape).background(cc.record))
        CapFontScale(1f) { Text(Logic.clock(seconds), style = MaterialTheme.typography.labelMedium, color = cc.onVideo, maxLines = 1, softWrap = false) }
    }
}

private const val THIRDS = 3

@Composable
private fun Grid() {
    val c = LocalCamColors.current.gridLine
    Canvas(Modifier.fillMaxSize()) {
        val w = Dimens.hairline.toPx()
        for (i in 1 until THIRDS) {
            val x = size.width * i / THIRDS
            val y = size.height * i / THIRDS
            drawLine(c, Offset(x, 0f), Offset(x, size.height), w)
            drawLine(c, Offset(0f, y), Offset(size.width, y), w)
        }
    }
}

@Composable
private fun NoCamera(broken: Boolean, modifier: Modifier, act: CamActions) {
    val sp = LocalSpacing.current
    Column(modifier.padding(horizontal = sp.huge).verticalScroll(rememberScrollState()).testTag("no_camera"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(sp.s, Alignment.CenterVertically)) {
        Icon(painterResource(R.drawable.ic_photo_camera), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(Dimens.iconLarge))
        Text(stringResource(if (broken) R.string.camera_broken else R.string.camera_needed), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        if (!broken) MainButton(stringResource(R.string.allow), "allow_camera", onClick = act.allow)
    }
}

/** The line between script and camera. Its touch area is much bigger than what is drawn. */
@Composable
private fun DragLine(side: Boolean, at: Dp, w: Dp, h: Dp, onDrag: (Float) -> Unit, onEnd: () -> Unit) {
    val label = stringResource(R.string.drag_line)
    val drag by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onEnd)
    val across = Dimens.handleTouch
    val along = Dimens.handleTouchLong
    val state = rememberDraggableState { drag(it) }
    Box(
        Modifier.offset(if (side) at - across / 2 else (w - along) / 2, if (side) (h - along) / 2 else at - across / 2).size(if (side) across else along, if (side) along else across)
            .draggable(state, if (side) Orientation.Horizontal else Orientation.Vertical, onDragStopped = { end() }).semantics { contentDescription = label }.testTag("drag_line"),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(if (side) Dimens.handleShort else Dimens.handleLong, if (side) Dimens.handleLong else Dimens.handleShort).clip(CircleShape).background(MaterialTheme.colorScheme.outline))
    }
}

// ---------- the phone around the screen

/** Vertical or horizontal is his choice, never the sensor's. While filming the screen cannot turn at all. */
@Composable
private fun Turned(activity: Activity?, horizontal: Boolean, busy: Boolean) {
    DisposableEffect(horizontal, busy) {
        activity?.requestedOrientation = when {
            busy -> ActivityInfo.SCREEN_ORIENTATION_LOCKED
            horizontal -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        onDispose { }
    }
    DisposableEffect(Unit) { onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED } }
}

/** Upside-down landscape does not change the layout, so the display itself is asked. */
@Composable
private fun FollowRotation(onRotation: (Int) -> Unit) {
    val view = LocalView.current
    DisposableEffect(view) {
        val dm = view.context.getSystemService(DisplayManager::class.java)
        fun send() { view.display?.let { onRotation(it.rotation) } }
        val l = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(id: Int) = Unit
            override fun onDisplayRemoved(id: Int) = Unit
            override fun onDisplayChanged(id: Int) = send()
        }
        send()
        dm.registerDisplayListener(l, null)
        onDispose { dm.unregisterDisplayListener(l) }
    }
}

@Composable
private fun KeepScreenOn(activity: Activity?) {
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

/** The clock stays readable on a white script; everything goes back when he leaves. */
@Composable
private fun StatusIcons(dark: Boolean, navDark: Boolean) {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(dark, navDark) {
        val c = WindowCompat.getInsetsController(window, view)
        val before = c.isAppearanceLightStatusBars to c.isAppearanceLightNavigationBars
        c.isAppearanceLightStatusBars = dark
        c.isAppearanceLightNavigationBars = navDark
        onDispose {
            c.isAppearanceLightStatusBars = before.first
            c.isAppearanceLightNavigationBars = before.second
        }
    }
}

fun Activity.openSilenceAccess() {
    runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
}
