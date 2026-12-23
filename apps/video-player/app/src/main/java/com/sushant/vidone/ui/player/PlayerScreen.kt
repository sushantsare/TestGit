@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.vidone.ui.player

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.sushant.vidone.PlayerActivity
import com.sushant.vidone.R
import com.sushant.vidone.VpApp
import com.sushant.vidone.data.*
import com.sushant.vidone.playback.PlayerUi
import com.sushant.vidone.ui.components.AppSlider
import com.sushant.vidone.ui.components.SubtitleText
import com.sushant.vidone.ui.theme.Dimens
import com.sushant.vidone.ui.theme.LocalSpacing
import com.sushant.vidone.ui.theme.PlayerColors
import com.sushant.vidone.ui.theme.PlayerMotion
import com.sushant.vidone.ui.theme.PlayerNumber
import com.sushant.vidone.ui.theme.PlayerNumberSmall
import com.sushant.vidone.ui.theme.Space
import com.sushant.vidone.ui.theme.Sym
import com.sushant.vidone.ui.theme.UpNextMotion
import com.sushant.vidone.ui.theme.VpShapes
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class RotationMode { AUTO, LANDSCAPE, PORTRAIT }
enum class Aspect(val label: Int) { FIT(R.string.a_fit), CROP(R.string.a_crop), STRETCH(R.string.a_stretch), R16_9(R.string.a_169), R4_3(R.string.a_43), ORIGINAL(R.string.a_original) }
enum class Panel { NONE, TOOLS, SPEED, SUBS, BOOKMARKS, ASPECT, SOUND, SLEEP }

private val PC = PlayerColors

@UnstableApi
@Composable
fun PlayerHost(activity: PlayerActivity, app: VpApp, onBack: () -> Unit) {
    val engine = app.engine
    val ui by engine.ui.collectAsStateWithLifecycle()
    val s by app.prefs.settings.collectAsStateWithLifecycle()
    val player by engine.playerFlow.collectAsStateWithLifecycle()
    val popup by engine.popupActive.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val res = LocalResources.current
    val (winW, winH) = com.sushant.vidone.ui.windowDp()
    val side = winW > winH || winW >= 600

    var controls by remember { mutableStateOf(true) }
    var panel by remember { mutableStateOf(Panel.NONE) }
    var locked by remember { mutableStateOf(false) }
    var kidsLocked by rememberSaveable { mutableStateOf(false) }
    var kidsBanner by remember { mutableStateOf(false) }
    val kids = remember { KidsUnlock() }
    var aspect by remember { mutableStateOf(Aspect.FIT) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var toast by remember { mutableStateOf<String?>(null) }
    var hud by remember { mutableStateOf<Hud?>(null) }
    var seekPreview by remember { mutableStateOf<Long?>(null) }
    var holding by remember { mutableStateOf(false) }
    var tapSide by remember { mutableStateOf<Pair<Boolean, Int>?>(null) } // left?, seconds
    var bookmarkDialog by remember { mutableStateOf(false) }
    var noticeHidden by remember(ui.item?.key) { mutableStateOf(false) }
    var texture by remember { mutableStateOf<TextureView?>(null) }
    var interaction by remember { mutableIntStateOf(0) }
    val holdHintShown = remember { app.flags.holdHintShown }
    // small frames for the timeline preview (local files); released when the player closes
    val previews = remember { com.sushant.vidone.playback.SeekPreview() }
    DisposableEffect(Unit) { onDispose { app.appScope.launch { previews.release() } } }
    val frameFor: suspend (Long) -> android.graphics.Bitmap? = { pos -> ui.item?.key?.let { previews.frame(it, pos) } }

    fun say(t: String) { toast = t }
    LaunchedEffect(toast) { if (toast != null) { delay(2200); toast = null } }
    LaunchedEffect(controls, ui.isPlaying, panel, interaction, locked) {
        if (controls && ui.isPlaying && panel == Panel.NONE) { delay(3500); controls = false }
    }
    LaunchedEffect(ui.item?.key) { zoom = 1f; pan = Offset.Zero; panel = Panel.NONE }
    LaunchedEffect(Unit) {
        if (!holdHintShown && s.gestureHold2x) { delay(1500); say(res.getString(R.string.hint_hold)); app.flags.holdHintShown = true }
    }

    // The phone's Back (button or swipe) never leaves on the first press: it shows the pill, a second press within
    // the window leaves. The on-screen back arrow (onBack) leaves at once.
    var exitArmed by remember { mutableStateOf(false) }
    LaunchedEffect(exitArmed) { if (exitArmed) { delay(PlayerMotion.EXIT_WINDOW_MS); exitArmed = false } }
    BackHandler(!(panel != Panel.NONE || locked || kidsLocked)) { if (exitArmed) onBack() else exitArmed = true }

    // Close panels / unlock before leaving the player
    BackHandler(panel != Panel.NONE || locked || kidsLocked) {
        when {
            kidsLocked -> kidsBanner = true
            panel != Panel.NONE -> panel = Panel.NONE
            else -> say(res.getString(R.string.unlock_hint))
        }
    }
    LaunchedEffect(kidsBanner) { if (kidsBanner) { delay(2500); kidsBanner = false } }

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun toggleBackground() {
        activity.sessionBackground = !activity.sessionBackground
        activity.refreshPip()
        if (activity.sessionBackground && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED && !app.flags.askedNotifications) {
            app.flags.askedNotifications = true
            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        say(res.getString(if (activity.sessionBackground) R.string.bg_on else R.string.bg_off))
    }
    fun screenshot() {
        val bmp = texture?.bitmap
        if (bmp == null) { say(res.getString(R.string.shot_failed)); return }
        scope.launch {
            val name = Fmt.safeFileName("${ui.item?.title ?: "frame"} ${Fmt.duration(ui.positionMs).replace(':', '.')}")
            val uri = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { app.repo.savePicture(bmp, name) }.getOrNull() }
            say(res.getString(if (uri != null) R.string.shot_saved else R.string.shot_failed))
        }
    }

    // ------------------------------------------------------------------ touch handling
    var tapJob by remember { mutableStateOf<Job?>(null) }
    var lastTap by remember { mutableLongStateOf(0L) }
    var holdBack by remember { mutableFloatStateOf(1f) }
    var vStartLevel by remember { mutableFloatStateOf(0f) }
    var vLeft by remember { mutableStateOf(true) }
    var seekStart by remember { mutableLongStateOf(0L) }
    val gestures = remember {
        object : PlayerGestures {
            override fun onTap(at: Offset, width: Int) {
                interaction++
                if (locked) { controls = !controls; return }
                if (panel != Panel.NONE) { panel = Panel.NONE; return }
                val now = System.currentTimeMillis()
                val left = at.x < width / 2f
                val cur = app.prefs.now
                if (cur.gestureDoubleTap && now - lastTap < 300) {
                    tapJob?.cancel()
                    val step = cur.doubleTapSec
                    val prev = tapSide?.takeIf { it.first == left }?.second ?: 0
                    tapSide = left to (prev + step)
                    engine.seekBy(if (left) -step * 1000L else step * 1000L)
                    lastTap = now
                    tapJob = scope.launch { delay(700); tapSide = null }
                } else {
                    lastTap = now
                    tapJob?.cancel()
                    tapJob = scope.launch { delay(if (cur.gestureDoubleTap) 280 else 0); if (tapSide == null) controls = !controls }
                }
            }
            override fun onHoldStart() {
                if (locked || !app.prefs.now.gestureHold2x || !engine.ui.value.isPlaying) return
                holdBack = engine.ui.value.speed; holding = true; engine.holdFast(true, holdBack)
            }
            override fun onHoldEnd() { if (holding) { holding = false; engine.holdFast(false, holdBack) } }
            override fun onPinch(zoom2: Float, pan2: Offset) {
                if (locked || !app.prefs.now.gesturePinch) return
                zoom = (zoom * zoom2).coerceIn(0.5f, 4f)
                pan = if (zoom <= 1f) Offset.Zero else pan + pan2
                hud = Hud(Sym.ZoomIn, "${(zoom * 100).roundToInt()}%", (zoom - 0.5f) / 3.5f)
            }
            override fun onVerticalStart(leftSide: Boolean) {
                if (locked) return
                vLeft = leftSide
                vStartLevel = if (leftSide) activity.brightness() else activity.volumeLevel()
            }
            override fun onVertical(deltaFraction: Float) {
                if (locked) return
                val cur = app.prefs.now
                if (vLeft && cur.gestureBrightness) {
                    vStartLevel = (vStartLevel + deltaFraction * 1.4f).coerceIn(0.01f, 1f)
                    activity.setBrightness(vStartLevel)
                    hud = Hud(Sym.LightModeFilled, "${(vStartLevel * 100).roundToInt()}%", vStartLevel)
                } else if (!vLeft && cur.gestureVolume) {
                    val max = cur.boostMax / 100f
                    vStartLevel = (vStartLevel + deltaFraction * 1.4f).coerceIn(0f, max)
                    val l = activity.setVolumeLevel(vStartLevel)
                    hud = Hud(if (l > 1f) {
                        Sym.VolumeUpFilled
                    } else if (l == 0f) {
                        Sym.VolumeOffFilled
                    } else {
                        Sym.VolumeUpFilled
                    },
                        "${(l * 100).roundToInt()}%", l / max, boost = l > 1f)
                }
            }
            override fun onVerticalEnd() { scope.launch { delay(600); hud = null } }
            override fun onSeekStart() { if (!locked && app.prefs.now.gestureSeek) { seekStart = engine.ui.value.positionMs; seekPreview = seekStart } }
            override fun onSeek(totalFraction: Float) {
                if (seekPreview == null) return
                val dur = engine.ui.value.durationMs.coerceAtLeast(1)
                val range = minOf(dur, 180_000L).coerceAtLeast(60_000L) // full swipe = up to 3 minutes
                seekPreview = (seekStart + (totalFraction * range).toLong()).coerceIn(0, dur)
            }
            override fun onSeekEnd() { seekPreview?.let { engine.seekTo(it) }; seekPreview = null }
            override fun onScroll(delta: Float) {
                vLeft = false; vStartLevel = activity.volumeLevel(); onVertical(delta * 0.03f); onVerticalEnd()
            }
        }
    }

    Box(Modifier.fillMaxSize().background(PC.black).semantics {
        customActions = listOf(
            CustomAccessibilityAction(res.getString(R.string.back_10)) { engine.seekBy(-10_000); true },
            CustomAccessibilityAction(res.getString(R.string.forward_10)) { engine.seekBy(10_000); true },
        )
    }) {
        // ---------------- video
        VideoSurface(player, popup, aspect, zoom, pan, ui, onBounds = { activity.videoRect = it }) { texture = it }
        // ---------------- touch layer
        Box(Modifier.fillMaxSize().playerGestures(Unit, gestures).testTag("playerSurface"))
        // ---------------- subtitles
        if (ui.subtitle.isNotBlank()) {
            SubtitleText(ui.subtitle, s, Modifier.align(Alignment.BottomCenter).padding(start = Space.xl, end = if (side && panel != Panel.NONE) (Dimens.panelWidth + Space.l + Space.s) else Space.xl,
                bottom = (if (controls && !activity.inPip) 120 else s.subBottomPad).dp).testTag("subtitle"), scale = if (activity.inPip) 0.6f else 1f)
        }
        if (activity.inPip) return@Box

        // ---------------- hold 2x / double tap / seek preview / HUD
        if (holding) Pill(Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.displayCutout).padding(top = Dimens.playerTipTop), Sym.FastForwardFilled, stringResource(R.string.hold_2x))
        tapSide?.let { (left, sec) ->
            Box(Modifier.fillMaxHeight().fillMaxWidth(0.42f).align(if (left) Alignment.CenterStart else Alignment.CenterEnd)
                .background(Brush.horizontalGradient(if (left) listOf(PC.track, Color.Transparent) else listOf(Color.Transparent, PC.track))), contentAlignment = Alignment.Center) {
                Text((if (left) "−" else "+") + "$sec s", color = PC.white, style = MaterialTheme.typography.headlineSmall)
            }
        }
        seekPreview?.let { p ->
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                FramePreview(p, frameFor)
                Text(Fmt.signed(p - seekStart), color = PC.white, style = PlayerNumber)
                Text("${Fmt.duration(p)} / ${Fmt.duration(ui.durationMs)}", color = PC.dim2, style = MaterialTheme.typography.titleSmall)
            }
        }
        hud?.let { h -> HudBar(h, Modifier.align(if (h.icon == Sym.LightModeFilled) Alignment.CenterStart else Alignment.CenterEnd).padding(horizontal = Dimens.chipHeight)) }

        // ---------------- controls
        AnimatedVisibility(controls && !locked, enter = fadeIn(PlayerMotion.show()), exit = fadeOut(PlayerMotion.hide()), modifier = Modifier.fillMaxSize()) {
            Controls(engine, ui, s, activity, side, aspect,
                onBack = onBack,
                onPanel = { panel = it; interaction++ },
                onLock = { locked = true; panel = Panel.NONE; say(res.getString(R.string.locked_hint)) },
                onBackground = { toggleBackground() },
                onBookmark = { bookmarkDialog = true },
                onInteract = { interaction++ },
                onShot = { screenshot() }, onPopup = { activity.goPopup() }, onSay = { say(it) }, frameFor = frameFor)
        }
        // ---------------- up next: the last 10 seconds, with Cancel (auto-next must be on and a next video queued)
        val upNext = if (!ui.ended && ui.error == null && ui.durationMs > 20_000 && ui.durationMs - ui.positionMs in 1..10_000) engine.upNext() else null
        androidx.compose.animation.AnimatedVisibility(upNext != null && !locked && !kidsLocked && panel == Panel.NONE,
            Modifier.align(Alignment.BottomEnd).windowInsetsPadding(WindowInsets.displayCutout).padding(end = Space.l, bottom = Dimens.upNextBottom),
            enter = fadeIn(UpNextMotion.show()) + scaleIn(UpNextMotion.show(), initialScale = 0.9f), exit = fadeOut(UpNextMotion.hide())) {
            val n = upNext ?: return@AnimatedVisibility
            UpNextCard(n.title, ((ui.durationMs - ui.positionMs) / 1000).toInt().coerceAtLeast(0), onCancel = { engine.cancelAutoNext() }, onPlay = { engine.next() })
        }
        if (locked && controls) {
            Box(Modifier.align(Alignment.BottomStart).padding(Dimens.iconMedium).size(Dimens.searchBarHeight).clip(CircleShape).background(PC.chipBg)
                .combinedClickable(onClick = { say(res.getString(R.string.unlock_hint)) }, onLongClick = { locked = false; controls = true; say(res.getString(R.string.unlocked)) })
                .semantics { contentDescription = res.getString(R.string.unlock_desc) }.testTag("unlock"), contentAlignment = Alignment.Center) {
                Icon(Sym.LockFilled, null, tint = PC.accent)
            }
        }

        // ---------------- panels
        PanelHost(panel != Panel.NONE, side, Modifier.align(if (side) Alignment.CenterEnd else Alignment.BottomCenter)) {
            when (panel) {
                Panel.TOOLS -> ToolsPanel(ui, activity, side, s.playerLayout == PlayerLayout.EVERYTHING, onPick = { panel = it }, onShot = { panel = Panel.NONE; screenshot() },
                    onBackground = { toggleBackground() }, onPopup = { panel = Panel.NONE; activity.goPopup() }, onLock = { panel = Panel.NONE; locked = true; controls = true; say(res.getString(R.string.locked_hint)) },
                    onSkipSilence = { engine.setSkipSilence(!ui.skipSilence); say(res.getString(if (!ui.skipSilence) R.string.skip_silence_on else R.string.skip_silence_off)) },
                    onRepeat = { engine.setRepeatOne(!ui.repeatOne) },
                    onKids = { panel = Panel.NONE; controls = false; kidsLocked = true; kids.reset(); kidsBanner = true })

                Panel.SPEED -> SpeedPanel(app, ui)

                Panel.SUBS -> SubsPanel(app, ui)

                // the top bar already has "Add bookmark" except in MX style on a portrait phone
                Panel.BOOKMARKS -> BookmarksPanel(app, ui, showAdd = s.playerLayout == PlayerLayout.EVERYTHING && !side, onAdd = { bookmarkDialog = true })

                Panel.ASPECT -> AspectPanel(aspect, zoom) { a -> if (a == null) { zoom = 1f; pan = Offset.Zero } else { aspect = a; zoom = 1f; pan = Offset.Zero }; say(res.getString(a?.label ?: R.string.zoom_reset)) }

                Panel.SOUND -> SoundPanel(app, ui)

                Panel.SLEEP -> SleepPanel(app, ui) { panel = Panel.NONE }

                Panel.NONE -> {}
            }
        }

        // ---------------- messages
        if (ui.audioNotice != null && !noticeHidden && ui.error == null) {
            Row(Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.displayCutout).padding(top = Dimens.playerTipTop, start = Space.xl, end = Space.xl).clip(RoundedCornerShape((Space.m + Space.xxs))).background(PC.sheet).padding(start = (Space.m + Space.xxs), end = Space.xs, top = (Space.xs + Space.xxs), bottom = (Space.xs + Space.xxs)),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Sym.VolumeOff, null, tint = PC.peach); Spacer(Modifier.width((Space.s + Space.xxs)))
                Text(ui.audioNotice!!, color = PC.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f, fill = false))
                IconButton(onClick = { noticeHidden = true }) { Icon(Sym.Close, stringResource(R.string.close), tint = PC.sub) }
            }
        }
        // "Press back again to exit": dark see-through pill near the bottom (MX style)
        androidx.compose.animation.AnimatedVisibility(exitArmed, Modifier.align(Alignment.BottomCenter).padding(bottom = Dimens.heroIcon),
            enter = fadeIn(PlayerMotion.show()), exit = fadeOut(PlayerMotion.hide())) {
            Text(stringResource(R.string.press_back_again), color = PC.white, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.clip(CircleShape).background(PC.toolbar).padding(horizontal = Space.l, vertical = Space.s + Space.xxs).testTag("exit_pill"))
        }
        toast?.let { t ->
            Text(t, color = PC.text, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.displayCutout).padding(top = Dimens.playerTipTop, start = Space.xxl, end = Space.xxl).clip(RoundedCornerShape(Space.m)).background(PC.sheet).padding(horizontal = (Space.m + Space.xxs), vertical = Space.s).testTag("toast"))
        }
        if (ui.buffering && ui.error == null) LoadingIndicator(color = PC.accent, modifier = Modifier.align(Alignment.Center).size(Dimens.playerBigPlay).testTag("buffering"))
        ui.error?.let { err ->
            ErrorOverlay(err, ui.canTrySoftware, onRetry = { engine.clearError(); engine.player.prepare(); engine.player.play() },
                onSoftware = { engine.clearError(); engine.trySoftwareDecoder() }, onNext = if (engine.hasNext()) ({ engine.clearError(); engine.next(); Unit }) else null, onBack = onBack)
        }
        if (ui.ended && ui.error == null) EndedOverlay(engine.hasNext(), onReplay = { engine.seekTo(0); engine.player.play() }, onNext = { engine.next() }, onBack = onBack)
        // ---------------- kids lock: swallows every touch; tap the four corners clockwise to unlock
        if (kidsLocked) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) {
                detectTapGestures(onTap = { o ->
                    val c = cornerOf(o.x, o.y, size.width.toFloat(), size.height.toFloat())
                    if (c == null) { kids.reset(); kidsBanner = true } else if (kids.tap(c)) { kidsLocked = false; controls = true; say(res.getString(R.string.kids_unlocked)) }
                }, onLongPress = { kidsBanner = true })
            }.pointerInput(Unit) { awaitPointerEventScope { while (true) { awaitPointerEvent().changes.forEach { if (it.positionChanged()) it.consume() } } } }
                .semantics { contentDescription = res.getString(R.string.kids_locked) }.testTag("kids_lock"))
            if (kidsBanner) {
                Row(Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.displayCutout).padding(top = Dimens.playerTipTop).clip(VpShapes.chipOn).background(PC.chipBg).padding(horizontal = Space.l, vertical = Space.s),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Sym.ChildCareFilled, null, tint = PC.accent); Spacer(Modifier.width(Space.s))
                    Text(stringResource(R.string.kids_locked), color = PC.text, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (bookmarkDialog) {
        val pos = ui.positionMs
        var note by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { bookmarkDialog = false }, title = { Text(stringResource(R.string.bookmark_at, Fmt.duration(pos))) },
            text = { OutlinedTextField(note, { note = it.take(300) }, label = { Text(stringResource(R.string.note_optional)) }, modifier = Modifier.fillMaxWidth().testTag("bookmarkNote")) },
            confirmButton = {
                TextButton(onClick = {
                    val item = ui.item
                    if (item != null) {
                        scope.launch {
                            app.repo.dao.addBookmark(BookmarkEntity(videoKey = item.key, videoTitle = item.title, folder = item.folder, positionMs = pos, note = note.trim(), createdAt = System.currentTimeMillis()))
                            say(res.getString(R.string.bookmark_saved))
                        }
                    }
                    bookmarkDialog = false
                }, modifier = Modifier.testTag("saveBookmark")) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { bookmarkDialog = false }) { Text(stringResource(R.string.cancel)) } })
    }
}

data class Hud(val icon: ImageVector, val label: String, val fraction: Float, val boost: Boolean = false)

@UnstableApi
@Composable
private fun VideoSurface(
    player: androidx.media3.exoplayer.ExoPlayer?,
    popup: Boolean,
    aspect: Aspect,
    zoom: Float,
    pan: Offset,
    ui: PlayerUi,
    onBounds: (android.graphics.Rect) -> Unit = {},
    onTexture: (TextureView) -> Unit,
) {
    var tv by remember { mutableStateOf<TextureView?>(null) }
    LaunchedEffect(player, tv, popup) { val t = tv; if (player != null && t != null && !popup) player.setVideoTextureView(t) }
    DisposableEffect(Unit) { onDispose { tv?.let { t -> runCatching { player?.clearVideoTextureView(t) } } } }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val cw = constraints.maxWidth.toFloat(); val ch = constraints.maxHeight.toFloat()
        val vr = if (ui.videoW > 0 && ui.videoH > 0) ui.videoW.toFloat() / ui.videoH else cw / ch
        val r = when (aspect) { Aspect.R16_9 -> 16f / 9; Aspect.R4_3 -> 4f / 3; else -> vr }
        val (w, h) = when (aspect) {
            Aspect.STRETCH -> cw to ch
            Aspect.CROP -> if (cw / ch > r) cw to cw / r else ch * r to ch
            Aspect.ORIGINAL -> if (ui.videoW > 0) minOf(ui.videoW.toFloat(), cw) to minOf(ui.videoW.toFloat(), cw) / r else cw to ch
            else -> if (cw / ch > r) ch * r to ch else cw to cw / r
        }
        AndroidView(
            factory = { c -> TextureView(c).also { tv = it; onTexture(it) } },
            modifier = Modifier.size(with(density) { w.toDp() }, with(density) { h.toDp() })
                .graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y }
                .onGloballyPositioned { c ->
                    val b = c.boundsInWindow()
                    onBounds(android.graphics.Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt()))
                },
        )
    }
}

@Composable
private fun HudBar(h: Hud, modifier: Modifier) {
    Column(modifier.width(Dimens.searchBarHeight).clip(RoundedCornerShape(Dimens.iconMedium)).background(PC.chipBg).padding(vertical = Space.m), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(h.label, color = if (h.boost) PC.accent else PC.white, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(Space.s))
        Box(Modifier.width(Space.s).height((Dimens.heroIcon + Space.s + Space.xxs)).clip(RoundedCornerShape(Space.xs)).background(PC.track), contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(h.fraction.coerceIn(0f, 1f)).background(if (h.boost) PC.accent else PC.lilac))
        }
        Spacer(Modifier.height(Space.s))
        Icon(h.icon, null, tint = PC.white, modifier = Modifier.size(Dimens.iconSmall))
    }
}

@Composable
private fun Pill(modifier: Modifier, icon: ImageVector, text: String) {
    Row(modifier.clip(RoundedCornerShape(50)).background(PC.chipBg).padding(horizontal = Space.l, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = PC.white, modifier = Modifier.size(Dimens.iconSmall)); Spacer(Modifier.width((Space.xs + Space.xxs)))
        Text(text, color = PC.white, style = MaterialTheme.typography.labelLarge)
    }
}

// ---------------------------------------------------------------- controls

/**
 * Player controls (1.2.0 mockup 5). Clean + Tools panel (default): top bar with Subtitles & audio and Add bookmark,
 * only Play/Pause in the centre, the seek bar between the two times, and a floating toolbar (Lock · speed · Tools ·
 * Zoom · Rotate · PiP). MX style: Subtitles & audio, Add bookmark (landscape) and ⋮ on top, a scrolling row of
 * quick tools, and Lock · Previous · Play/Pause · Next · Rotate · Zoom along the bottom. Each action appears once.
 */
@UnstableApi
@Composable
private fun Controls(
    engine: com.sushant.vidone.playback.Engine, ui: PlayerUi, s: Settings, activity: PlayerActivity, side: Boolean, aspect: Aspect,
    onBack: () -> Unit, onPanel: (Panel) -> Unit, onLock: () -> Unit, onBackground: () -> Unit, onBookmark: () -> Unit, onInteract: () -> Unit,
    onShot: () -> Unit, onPopup: () -> Unit, onSay: (String) -> Unit, frameFor: suspend (Long) -> android.graphics.Bitmap?,
) {
    val every = s.playerLayout == PlayerLayout.EVERYTHING
    val sp = LocalSpacing.current
    val res = LocalResources.current
    val dao = (activity.application as VpApp).repo.dao
    val marksFlow = remember(ui.item?.key) { dao.bookmarksFor(ui.item?.key ?: "") }
    val marks by marksFlow.collectAsStateWithLifecycle(emptyList())
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(Dimens.illustrationFirst - sp.xl).align(Alignment.TopCenter).background(Brush.verticalGradient(listOf(PC.scrimTop, Color.Transparent))))
        Box(Modifier.fillMaxWidth().height(Dimens.gestureBarH).align(Alignment.BottomCenter).background(Brush.verticalGradient(listOf(Color.Transparent, PC.scrimBottom))))
        // top bar
        Column(Modifier.fillMaxWidth().align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.displayCutout).padding(start = sp.s, end = sp.s, top = sp.m)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PIcon(Sym.ArrowBackFilled, stringResource(R.string.back), "back", tonal = true) { onBack() }
                Column(Modifier.weight(1f).padding(start = sp.s)) {
                    Text(ui.item?.title ?: "", color = PC.text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sub = listOf(ui.item?.let { com.sushant.vidone.playback.Fmtx.folderLabel(it) } ?: "", if (ui.count > 1) "${ui.index + 1} / ${ui.count}" else "").filter { it.isNotEmpty() }.joinToString(" · ")
                    if (sub.isNotEmpty()) Text(sub, color = PC.sub, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                }
                // one button for subtitles and audio (they share one panel)
                PIcon(Sym.Subtitles, stringResource(R.string.subtitles_audio), "subs", active = ui.externalSel >= 0 || ui.embeddedTextOn) { onPanel(Panel.SUBS) }
                if (!every || side) PIcon(Sym.BookmarkAdd, stringResource(R.string.add_bookmark), "bookmarkAdd") { onBookmark() }
                // MX style has no Tools button in a toolbar, so ⋮ is its way in to the few tools not on screen
                if (every) PIcon(Sym.MoreVertFilled, stringResource(R.string.tools), "more") { onPanel(Panel.TOOLS) }
            }
            if (every) {
                Spacer(Modifier.height(sp.s))
                QuickRow(ui, activity, onPanel, onShot, onPopup, onBackground, onSkipSilence = {
                    engine.setSkipSilence(!ui.skipSilence); onSay(res.getString(if (!ui.skipSilence) R.string.skip_silence_on else R.string.skip_silence_off))
                })
            }
        }
        // centre: only Play/Pause in the Clean layout (seeking is by swipe and double-tap)
        if (!every) BigPlay(ui, Dimens.playerBigPlay, Modifier.align(Alignment.Center)) { engine.playPause(); onInteract() }
        // bottom
        Column(Modifier.fillMaxWidth().align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.displayCutout).padding(start = sp.l + sp.xs, end = sp.l + sp.xs, bottom = sp.m)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Fmt.duration(ui.positionMs), color = PC.text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("time_pos"))
                Box(Modifier.weight(1f).padding(horizontal = sp.m)) {
                    SeekBar(ui, marks, frameFor, onSeek = { engine.seekTo(it); onInteract() }, onDrag = onInteract, onBookmarkJump = { b -> engine.seekTo(b.positionMs); onInteract() })
                }
                Text(Fmt.duration(ui.durationMs), color = PC.text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("time_total"))
            }
            Spacer(Modifier.height(sp.s))
            if (every) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Ctrl(Sym.LockOpen, stringResource(R.string.lock_screen), "lock") { onLock() }
                    Spacer(Modifier.weight(1f))
                    Ctrl(Sym.SkipPreviousFilled, stringResource(R.string.previous), "prev") { engine.previous(); onInteract() }
                    Spacer(Modifier.width(sp.m))
                    BigPlay(ui, Dimens.playerMxPlay) { engine.playPause(); onInteract() }
                    Spacer(Modifier.width(sp.m))
                    Ctrl(Sym.SkipNextFilled, stringResource(R.string.next), "next", enabled = engine.hasNext()) { engine.next(); onInteract() }
                    Spacer(Modifier.weight(1f))
                    Ctrl(Sym.ScreenRotation, stringResource(R.string.rotate), "rotate") { activity.toggleRotation() }
                    if (side) { Spacer(Modifier.width(sp.s)); Ctrl(Sym.AspectRatio, stringResource(R.string.zoom_fit), "aspect") { onPanel(Panel.ASPECT) } }
                }
            } else {
                // Material 3 Expressive floating toolbar
                HorizontalFloatingToolbar(
                    expanded = true, modifier = Modifier.align(Alignment.CenterHorizontally).testTag("toolbar"),
                    colors = FloatingToolbarDefaults.standardFloatingToolbarColors(),
                ) {
                    IconButton(onClick = onLock, modifier = Modifier.testTag("p:lock")) { Icon(Sym.LockOpen, stringResource(R.string.lock_screen)) }
                    TextButton(onClick = { onPanel(Panel.SPEED) }, modifier = Modifier.testTag("p:speed").semantics { contentDescription = res.getString(R.string.speed_x, Fmt.speed(ui.speed)) }) {
                        Text(Fmt.speed(ui.speed), style = MaterialTheme.typography.labelLarge)
                    }
                    IconButton(onClick = { onPanel(Panel.TOOLS) }, modifier = Modifier.testTag("p:tools")) { Icon(Sym.Tune, stringResource(R.string.tools)) }
                    IconButton(onClick = { onPanel(Panel.ASPECT) }, modifier = Modifier.testTag("p:aspect")) { Icon(Sym.AspectRatio, stringResource(R.string.zoom_fit)) }
                    IconButton(onClick = { activity.toggleRotation() }, modifier = Modifier.testTag("p:rotate")) { Icon(Sym.ScreenRotation, stringResource(R.string.rotate)) }
                    IconButton(onClick = { activity.enterPip() }, modifier = Modifier.testTag("p:pip")) { Icon(Sym.PictureInPictureAlt, stringResource(R.string.pip)) }
                }
            }
        }
    }
}

/** The hero of the player: a round Play/Pause (the cookie shape is kept for the app's resume button). */
@Composable
private fun BigPlay(ui: PlayerUi, size: Dp, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val desc = stringResource(if (ui.isPlaying) R.string.pause else R.string.play)
    Box(modifier.size(size).clip(CircleShape).background(PC.accent).clickable(onClick = onClick)
        .semantics { contentDescription = desc }.testTag("playPause"), contentAlignment = Alignment.Center) {
        Icon(if (ui.isPlaying) Sym.PauseFilled else Sym.PlayArrowFilled, null, tint = PC.onAccent, modifier = Modifier.size(size / 2))
    }
}

/** Rounded-square control button of the MX-format bottom row. */
@Composable
private fun Ctrl(icon: ImageVector, desc: String, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.size(Dimens.playerControl).clip(VpShapes.control).background(PC.control).clickable(enabled = enabled, onClick = onClick)
        .semantics { contentDescription = desc }.testTag("p:$tag"), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (enabled) PC.text else PC.sub)
    }
}

/** A small frame of the video at [positionMs] while dragging (local files; nothing for streams). */
@Composable
private fun FramePreview(positionMs: Long, frameFor: suspend (Long) -> android.graphics.Bitmap?) {
    var frame by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    val step = positionMs / 2_000
    LaunchedEffect(step) { frame = frameFor(positionMs) ?: frame }
    frame?.let {
        androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.size(Dimens.previewW, Dimens.previewW * 9 / 16).clip(VpShapes.thumbSmall).testTag("frame_preview"),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        Spacer(Modifier.height(Space.xs))
    }
}

/** Up next card (last 10 seconds): the next title, a countdown, Cancel and Play now. */
@Composable
private fun UpNextCard(title: String, seconds: Int, onCancel: () -> Unit, onPlay: () -> Unit) {
    Column(Modifier.widthIn(max = Dimens.upNextW).clip(MaterialTheme.shapes.extraLarge).background(PC.sheet).padding(Space.l).testTag("up_next")) {
        Text(stringResource(R.string.up_next_in, seconds), color = PC.sub, style = MaterialTheme.typography.labelLarge)
        Text(title, color = PC.text, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(Modifier.padding(top = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            TextButton(onClick = onCancel, modifier = Modifier.testTag("up_next_cancel")) { Text(stringResource(R.string.cancel), color = PC.text) }
            Button(onClick = onPlay, colors = ButtonDefaults.buttonColors(containerColor = PC.accent, contentColor = PC.onAccent), modifier = Modifier.testTag("up_next_play")) {
                Text(stringResource(R.string.play_now))
            }
        }
    }
}

/** MX-format quick tools: a sideways-scrolling row of chips under the top bar. */
@Composable
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun QuickRow(ui: PlayerUi, activity: PlayerActivity, onPanel: (Panel) -> Unit, onShot: () -> Unit, onPopup: () -> Unit, onBackground: () -> Unit, onSkipSilence: () -> Unit) {
    val sp = LocalSpacing.current
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = sp.s), horizontalArrangement = Arrangement.spacedBy(sp.s)) {
        QuickChip(Sym.Speed, Fmt.speed(ui.speed), "q_speed", on = ui.speed != 1f) { onPanel(Panel.SPEED) }
        QuickChip(Sym.Repeat, stringResource(R.string.ab), "q_ab", on = ui.ab.active) { onPanel(Panel.BOOKMARKS) }
        QuickChip(Sym.Bedtime, stringResource(R.string.sleep), "q_sleep", on = ui.sleepEndsAt > 0 || ui.sleepEndOfVideo) { onPanel(Panel.SLEEP) }
        QuickChip(Sym.PhotoCamera, stringResource(R.string.screenshot), "q_shot") { onShot() }
        QuickChip(Sym.Equalizer, stringResource(R.string.sound), "q_sound", on = ui.boostPct > 100) { onPanel(Panel.SOUND) }
        QuickChip(Sym.FastForward, stringResource(R.string.skip_silence), "q_silence", on = ui.skipSilence) { onSkipSilence() }
        QuickChip(Sym.OpenInNew, stringResource(R.string.popup), "q_popup") { onPopup() }
        QuickChip(Sym.Headphones, stringResource(R.string.background), "q_bg", on = activity.sessionBackground) { onBackground() }
    }
}

@Composable
private fun QuickChip(icon: ImageVector, label: String, tag: String, on: Boolean = false, onClick: () -> Unit) {
    val sp = LocalSpacing.current
    Row(Modifier.heightIn(min = Dimens.touchTarget).clip(if (on) VpShapes.chipOn else VpShapes.chip).background(if (on) PC.toolbarOn else PC.chipBg)
        .clickable(onClick = onClick).padding(horizontal = sp.m).testTag("p:$tag"), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (on) PC.peach else PC.text, modifier = Modifier.size(Dimens.iconSmall))
        Spacer(Modifier.width(sp.xs + sp.xxs))
        Text(label, color = if (on) PC.peach else PC.text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
private fun PIcon(icon: ImageVector, desc: String, tag: String, big: Boolean = false, active: Boolean = false, enabled: Boolean = true, tonal: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.size(if (big) Dimens.playerControl else Dimens.touchTarget).clip(CircleShape).background(if (big || tonal) {
        PC.chip
    } else if (active) {
        PC.toolbarOn
    } else {
        Color.Transparent
    })
        .clickable(enabled = enabled, onClick = onClick).semantics { contentDescription = desc }.testTag("p:$tag"), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (!enabled) {
            PC.sub
        } else if (active) {
            PC.accent
        } else {
            PC.text
        }, modifier = Modifier.size(if (big) Dimens.iconMedium else Dimens.icon))
    }
}

/**
 * Wavy Expressive seek bar with buffered part, bookmark dots and A-B markers. Drag to preview, release to jump.
 * Tapping a bookmark dot jumps there and shows its note for a moment.
 */
@Composable
private fun SeekBar(ui: PlayerUi, marks: List<BookmarkEntity>, frameFor: suspend (Long) -> android.graphics.Bitmap?, onSeek: (Long) -> Unit, onDrag: () -> Unit, onBookmarkJump: (BookmarkEntity) -> Unit) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    var tip by remember { mutableStateOf<BookmarkEntity?>(null) }
    LaunchedEffect(tip) { if (tip != null) { delay(2500); tip = null } }
    val dur = ui.durationMs.coerceAtLeast(1)
    val frac = dragging ?: (ui.positionMs.toFloat() / dur).coerceIn(0f, 1f)
    val density = LocalDensity.current
    val sp = LocalSpacing.current
    val dotHit = with(density) { Dimens.touchTarget.toPx() / 2 }
    val markDesc = marks.map { b -> stringResource(R.string.cd_bookmark_at, Fmt.duration(b.positionMs), b.note.ifBlank { b.videoTitle }) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wPx = with(density) { maxWidth.toPx() }
        Box(Modifier.fillMaxWidth().height(Dimens.seekTouch)
            .pointerInputSeek(dur, onStart = { dragging = it; onDrag() }, onMove = { dragging = it; onDrag() }, onEnd = { dragging?.let { f -> onSeek((f * dur).toLong()) }; dragging = null },
                onTap = { f ->
                    // a tap near a bookmark dot jumps to that bookmark
                    val hit = marks.minByOrNull { kotlin.math.abs(it.positionMs.toFloat() / dur - f) }
                        ?.takeIf { kotlin.math.abs(it.positionMs.toFloat() / dur - f) * wPx <= dotHit }
                    if (hit != null) { tip = hit; onBookmarkJump(hit) } else onSeek((f * dur).toLong())
                })
            .semantics { contentDescription = "Seek bar, ${Fmt.duration(ui.positionMs)} of ${Fmt.duration(ui.durationMs)}" }
            .testTag("seekbar")) {
            LinearWavyProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth().height(Dimens.seekLine).align(Alignment.Center), color = PC.accent, trackColor = PC.track)
            // A-B markers
            listOf(ui.ab.a, ui.ab.b).filter { it >= 0 }.forEach { m ->
                Box(Modifier.align(Alignment.CenterStart).offset(x = with(density) { (wPx * m / dur).toDp() } - Dimens.knobW / 2)
                    .size(Dimens.knobW, Dimens.abMark).clip(CircleShape).background(PC.green))
            }
            // bookmark dots (each one also a TalkBack button)
            marks.forEachIndexed { i, b ->
                val big = tip?.id == b.id
                val d = if (big) Dimens.bookmarkDotActive else Dimens.bookmarkDot
                Box(Modifier.align(Alignment.CenterStart).offset(x = with(density) { (wPx * b.positionMs / dur).toDp() } - d / 2)
                    .size(d).clip(CircleShape).background(PC.dotRing).padding(Dimens.hairline * 2).clip(CircleShape).background(PC.lilac)
                    .semantics { contentDescription = markDesc.getOrElse(i) { "" } }.testTag("bmdot:${b.id}"))
            }
            // knob
            Box(Modifier.align(Alignment.CenterStart).offset(x = with(density) { (wPx * frac).toDp() } - Dimens.knobW / 2)
                .size(Dimens.knobW, Dimens.knobH).clip(CircleShape).background(PC.accent))
        }
        // while dragging: the frame at that spot (local files) and its time, above the thumb
        dragging?.let { f ->
            val x = with(density) { (wPx * f).toDp() }
            Column(Modifier.offset(x = (x - Dimens.previewW / 2).coerceIn(Dimens.zero, maxWidth - Dimens.previewW), y = -(Dimens.previewW * 9 / 16 + Dimens.seekTouch + sp.s))
                .width(Dimens.previewW), horizontalAlignment = Alignment.CenterHorizontally) {
                FramePreview((f * dur).toLong(), frameFor)
                Text(Fmt.duration((f * dur).toLong()), color = PC.white, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.background(PC.chipBg, VpShapes.badge).padding(horizontal = sp.xs + sp.xxs, vertical = sp.xxs).testTag("seek_time"))
            }
        }
        tip?.let { b ->
            val x = with(density) { (wPx * b.positionMs / dur).toDp() }
            Column(Modifier.offset(x = (x - Dimens.bookmarkTipW / 2).coerceIn(Dimens.zero, maxWidth - Dimens.bookmarkTipW), y = -(Dimens.illustrationCleared))
                .width(Dimens.bookmarkTipW).clip(VpShapes.tile).background(PC.sheet).padding(sp.m).testTag("bookmark_tip")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Sym.BookmarkFilled, null, tint = PC.lilac, modifier = Modifier.size(Dimens.iconSmall))
                    Spacer(Modifier.width(sp.s))
                    Text(Fmt.duration(b.positionMs), color = PC.accent, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.weight(1f))
                    Text(stringResource(R.string.bookmark_jumped), color = PC.lilac, style = MaterialTheme.typography.labelMedium)
                }
                Text(b.note.ifBlank { stringResource(R.string.no_note) }, color = PC.text, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun Modifier.pointerInputSeek(dur: Long, onStart: (Float) -> Unit, onMove: (Float) -> Unit, onEnd: () -> Unit, onTap: (Float) -> Unit): Modifier = this
    .pointerInput(dur) {
        detectHorizontalDragGestures(
            onDragStart = { o -> onStart((o.x / size.width).coerceIn(0f, 1f)) },
            onDragEnd = { onEnd() }, onDragCancel = { onEnd() },
            onHorizontalDrag = { change, _ -> change.consume(); onMove((change.position.x / size.width).coerceIn(0f, 1f)) },
        )
    }
    .pointerInput(dur) { detectTapGestures(onTap = { o -> onTap((o.x / size.width).coerceIn(0f, 1f)) }) }

// ---------------------------------------------------------------- overlays

@Composable
private fun ErrorOverlay(msg: String, canSoftware: Boolean, onRetry: () -> Unit, onSoftware: () -> Unit, onNext: (() -> Unit)?, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(PC.errorScrim).clickable(enabled = false) {}, contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = (Dimens.panelWidth + Space.huge + Space.l)).padding(Dimens.iconMedium), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Sym.ErrorOutline, null, tint = PC.peach, modifier = Modifier.size(Dimens.touchTarget))
            Spacer(Modifier.height((Space.m + Space.xxs)))
            Text(msg, color = PC.text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.testTag("errorText"))
            Spacer(Modifier.height(Dimens.iconSmall))
            if (canSoftware) {
                Button(onClick = onSoftware, colors = ButtonDefaults.buttonColors(containerColor = PC.accent, contentColor = PC.onAccent), modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget)) {
                    Text(stringResource(R.string.try_software)) }
            }
            Row(Modifier.padding(top = Space.s), horizontalArrangement = Arrangement.spacedBy((Space.s + Space.xxs))) {
                OutlinedButton(onClick = onRetry, modifier = Modifier.heightIn(min = Dimens.touchTarget)) { Text(stringResource(R.string.retry), color = PC.text) }
                if (onNext != null) OutlinedButton(onClick = onNext, modifier = Modifier.heightIn(min = Dimens.touchTarget)) { Text(stringResource(R.string.next_video), color = PC.text) }
                OutlinedButton(onClick = onBack, modifier = Modifier.heightIn(min = Dimens.touchTarget)) { Text(stringResource(R.string.back), color = PC.text) }
            }
        }
    }
}

@Composable
private fun EndedOverlay(hasNext: Boolean, onReplay: () -> Unit, onNext: () -> Unit, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(PC.endScrim), contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.iconMedium)) {
            EndBtn(Sym.ReplayFilled, stringResource(R.string.replay), onReplay)
            if (hasNext) EndBtn(Sym.SkipNextFilled, stringResource(R.string.next_video), onNext)
            EndBtn(Sym.ArrowBackFilled, stringResource(R.string.back), onBack)
        }
    }
}

@Composable
private fun EndBtn(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(Space.l)).clickable(onClick = onClick).padding(Space.m), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(Space.huge).clip(CircleShape).background(PC.chip), contentAlignment = Alignment.Center) { Icon(icon, null, tint = PC.white, modifier = Modifier.size(Space.xxl)) }
        Spacer(Modifier.height((Space.xs + Space.xxs))); Text(label, color = PC.white, style = MaterialTheme.typography.titleSmall)
    }
}

// ---------------------------------------------------------------- panels

@Composable
private fun PanelHost(visible: Boolean, side: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(visible, modifier = modifier,
        enter = if (side) slideInHorizontally(PlayerMotion.slideIn()) { it } + fadeIn(PlayerMotion.show()) else slideInVertically(PlayerMotion.slideIn()) { it } + fadeIn(PlayerMotion.show()),
        exit = if (side) slideOutHorizontally(PlayerMotion.slideOut()) { it } + fadeOut(PlayerMotion.hide()) else slideOutVertically(PlayerMotion.slideOut()) { it } + fadeOut(PlayerMotion.hide())) {
        val shape = if (side) RoundedCornerShape(topStart = Dimens.iconSmall, bottomStart = Dimens.iconSmall) else RoundedCornerShape(topStart = Dimens.iconMedium, topEnd = Dimens.iconMedium)
        Box((if (side) Modifier.fillMaxHeight().width(Dimens.panelWidth) else Modifier.fillMaxWidth().heightIn(max = (Dimens.panelWidth + Dimens.illustrationFirst)))
            .clip(shape).background(PC.panel).border(Dimens.hairline, PC.panelBorder, shape)
            .clickable(enabled = false) {}.windowInsetsPadding(WindowInsets.navigationBars).padding(Space.l).testTag("panel")) {
            CompositionLocalProvider(LocalContentColor provides PC.text) { content() }
        }
    }
}

@Composable
private fun PanelTitle(icon: ImageVector, text: String, trailing: @Composable (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(bottom = (Space.s + Space.xxs)), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = PC.peach); Spacer(Modifier.width(Space.s))
        Text(text, color = PC.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
private fun SectionHead(text: String) {
    Text(text.uppercase(), color = PC.lilac, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = Space.m, bottom = (Space.xs + Space.xxs)))
}

@Composable
private fun Tile(icon: ImageVector, label: String, tag: String, modifier: Modifier = Modifier, active: Boolean = false, onClick: () -> Unit) {
    Column(modifier.height(Dimens.ring).clip(RoundedCornerShape((Space.m + Space.xxs))).background(if (active) PC.toolbarOn else PC.tile).clickable(onClick = onClick).padding(Space.xs).testTag("tool:$tag"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = if (active) PC.accent else PC.peach, modifier = Modifier.size(Space.xl))
        Spacer(Modifier.height(Space.xs))
        Text(label, color = PC.text, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/**
 * Tools: only what is not already on the player screen (action inventory, no duplicates). Clean layout: Bookmarks,
 * Sound, Screenshot, Sleep timer, Skip silence, Background, Pop-up, Repeat one, Kids lock. MX style keeps those in
 * its quick-tools row, so its ⋮ holds Repeat one, Kids lock, and Zoom when the bottom row has no room for it.
 */
@UnstableApi
@Composable
private fun ToolsPanel(ui: PlayerUi, activity: PlayerActivity, side: Boolean, every: Boolean, onPick: (Panel) -> Unit, onShot: () -> Unit, onBackground: () -> Unit,
    onPopup: () -> Unit, onLock: () -> Unit, onSkipSilence: () -> Unit, onRepeat: () -> Unit, onKids: () -> Unit) {
    data class T(val icon: ImageVector, val label: String, val tag: String, val active: Boolean, val go: () -> Unit)
    val bookmarks = T(Sym.Bookmarks, stringResource(R.string.bookmarks), "bookmark", ui.ab.active) { onPick(Panel.BOOKMARKS) }
    val sound = T(Sym.Equalizer, stringResource(R.string.sound), "sound", ui.boostPct > 100) { onPick(Panel.SOUND) }
    val shot = T(Sym.PhotoCamera, stringResource(R.string.screenshot), "shot", false) { onShot() }
    val sleep = T(Sym.Bedtime, stringResource(R.string.sleep_timer), "sleep", ui.sleepEndsAt > 0 || ui.sleepEndOfVideo) { onPick(Panel.SLEEP) }
    val silence = T(Sym.FastForward, stringResource(R.string.skip_silence), "silence", ui.skipSilence) { onSkipSilence() }
    val bg = T(Sym.Headphones, stringResource(R.string.background), "bg", activity.sessionBackground) { onBackground() }
    val popup = T(Sym.OpenInNew, stringResource(R.string.popup), "popup", false) { onPopup() }
    val repeat = T(Sym.RepeatOne, stringResource(R.string.repeat_one), "repeat", ui.repeatOne) { onRepeat() }
    val kids = T(Sym.ChildCare, stringResource(R.string.kids_lock), "kidsLock", false) { onKids() }
    val aspect = T(Sym.AspectRatio, stringResource(R.string.zoom_fit), "aspect", false) { onPick(Panel.ASPECT) }
    val tools = if (every) listOfNotNull(repeat, kids, aspect.takeIf { !side }) else listOf(bookmarks, sound, shot, sleep, silence, bg, popup, repeat, kids)
    Column(Modifier.verticalScroll(rememberScrollState())) {
        PanelTitle(Sym.Tune, stringResource(R.string.tools))
        val cols = 3
        tools.chunked(cols).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                row.forEach { t -> Tile(t.icon, t.label, t.tag, Modifier.weight(1f), t.active, t.go) }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@UnstableApi
@Composable
private fun SpeedPanel(app: VpApp, ui: PlayerUi) {
    val e = app.engine
    val lib by app.repo.library.collectAsStateWithLifecycle()
    val folder = ui.item?.folder?.let { lib.folder(it) }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        PanelTitle(Sym.Speed, stringResource(R.string.playback_speed))
        Text(Fmt.speed(ui.speed), color = PC.text, style = PlayerNumber, modifier = Modifier.align(Alignment.CenterHorizontally).testTag("speedValue"))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { e.setSpeed((ui.speed - 0.05f).coerceAtLeast(0.25f)) }) { Icon(Sym.Remove, stringResource(R.string.slower), tint = PC.text) }
            AppSlider(ui.speed, { e.setSpeed((it * 20).roundToInt() / 20f) }, range = 0.25f..4f, modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(thumbColor = PC.accent, activeTrackColor = PC.accent, inactiveTrackColor = PC.panelBorder))
            IconButton(onClick = { e.setSpeed((ui.speed + 0.05f).coerceAtMost(4f)) }) { Icon(Sym.Add, stringResource(R.string.faster), tint = PC.text) }
        }
        val presets = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 3f)
        presets.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                row.forEach { p ->
                    val on = kotlin.math.abs(ui.speed - p) < 0.01f
                    Box(Modifier.weight(1f).height((Dimens.avatar + Space.xxs)).clip(RoundedCornerShape(Space.m)).background(if (on) PC.accent else PC.tile).clickable { e.setSpeed(p) }.testTag("speed:$p"), contentAlignment = Alignment.Center) {
                        Text(Fmt.speed(p), color = if (on) PC.onAccent else PC.text, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
        if (folder?.isCourse == true) Text(stringResource(R.string.speed_course_note), color = PC.sub, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = Space.xs))
    }
}

@UnstableApi
@Composable
private fun SubsPanel(app: VpApp, ui: PlayerUi) {
    val e = app.engine
    val ctx = LocalContext.current
    val res = LocalResources.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = runCatching { ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } }.getOrNull() ?: "subtitle.srt"
            val text = runCatching { ctx.contentResolver.openInputStream(uri)?.use { String(it.readBytes(), Charsets.UTF_8) } }.getOrNull()
            if (text != null) e.loadSubtitleText(name, text)
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        PanelTitle(Sym.Subtitles, stringResource(R.string.subtitles_audio))
        Opt(stringResource(R.string.off), ui.externalSel < 0 && !ui.embeddedTextOn, "subOff") { e.selectExternal(-1); e.selectEmbeddedText(null) }
        ui.externalSubs.forEachIndexed { i, n -> Opt(n, ui.externalSel == i, "sub:$n", hint = stringResource(R.string.from_file)) { e.selectExternal(i) } }
        ui.textTracks.forEach { t -> Opt(t.label, ui.embeddedTextOn && t.selected, "emb:${t.label}", hint = stringResource(R.string.inside_video)) { e.selectEmbeddedText(t) } }
        Row(Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget).clickable { picker.launch(arrayOf("*/*")) }, verticalAlignment = Alignment.CenterVertically) {
            Icon(Sym.FolderOpen, null, tint = PC.peach); Spacer(Modifier.width(Space.m)); Text(stringResource(R.string.load_subtitle), color = PC.text, fontWeight = FontWeight.SemiBold)
        }
        if (ui.externalSel >= 0) {
            SectionHead(stringResource(R.string.subtitle_delay))
            DelayRow(ui.subDelayMs, 100, -10_000, 10_000) { e.setSubDelay(it) }
        }
        SectionHead(stringResource(R.string.audio_track))
        if (ui.audioTracks.isEmpty()) Text(stringResource(R.string.no_audio), color = PC.sub, style = MaterialTheme.typography.bodyMedium)
        ui.audioTracks.forEach { t ->
            Opt(t.label, t.selected, "aud:${t.label}", hint = if (!t.supported) stringResource(R.string.not_playable) else null) { e.selectAudio(t) }
        }
        SectionHead(stringResource(R.string.audio_delay))
        DelayRow(ui.audioDelayMs, 50, -1000, 2000) { e.setAudioDelay(it) }
    }
}

@Composable
private fun Opt(label: String, on: Boolean, tag: String, hint: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget).clickable(onClick = onClick).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (on) Sym.RadioButtonCheckedFilled else Sym.RadioButtonUncheckedFilled, null, tint = if (on) PC.accent else PC.sub)
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(label, color = PC.text, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (hint != null) Text(hint, color = PC.sub, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun DelayRow(value: Long, step: Int, min: Int, max: Int, onChange: (Long) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onChange((value - step).coerceAtLeast(min.toLong())) }) { Icon(Sym.Remove, stringResource(R.string.earlier_btn), tint = PC.text) }
        Text((if (value > 0) "+" else "") + "%.2f s".format(value / 1000f), color = PC.text, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        IconButton(onClick = { onChange((value + step).coerceAtMost(max.toLong())) }) { Icon(Sym.Add, stringResource(R.string.later_btn), tint = PC.text) }
        TextButton(onClick = { onChange(0) }) { Text(stringResource(R.string.reset), color = PC.accent) }
    }
}

@UnstableApi
@Composable
private fun BookmarksPanel(app: VpApp, ui: PlayerUi, showAdd: Boolean, onAdd: () -> Unit) {
    val e = app.engine
    val ctx = LocalContext.current
    val res = LocalResources.current
    val marksFlow = remember(ui.item?.key) { app.repo.dao.bookmarksFor(ui.item?.key ?: "") }
    val marks by marksFlow.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    LazyColumn {
        item {
            PanelTitle(Sym.Bookmarks, stringResource(R.string.bookmarks)) {
                if (marks.isNotEmpty()) {
                    TextButton(onClick = { com.sushant.vidone.data.Export.shareText(ctx, ui.item?.title ?: "Video", com.sushant.vidone.data.Export.text(ui.item?.title ?: "Video", marks)) }) {
                        Text(stringResource(R.string.export), color = PC.accent) }
                }
            }
        }
        if (showAdd) {
            item {
                Button(onClick = onAdd, colors = ButtonDefaults.buttonColors(containerColor = PC.accent, contentColor = PC.onAccent), modifier = Modifier.fillMaxWidth().heightIn(min = (Dimens.avatar + Space.xs + Space.xxs)).testTag("addBookmark")) {
                    Icon(Sym.BookmarkAdd, null); Spacer(Modifier.width((Space.xs + Space.xxs))); Text(stringResource(R.string.add_bookmark_at, Fmt.duration(ui.positionMs)))
                }
            }
        }
        if (marks.isEmpty()) item { Text(stringResource(R.string.no_bookmarks_player), color = PC.sub, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = (Space.s + Space.xxs))) }
        items(marks, key = { it.id }) { b ->
            Row(Modifier.fillMaxWidth().clickable { e.seekTo(b.positionMs) }.padding(vertical = (Space.s + Space.xxs)), verticalAlignment = Alignment.CenterVertically) {
                Text(Fmt.duration(b.positionMs), color = PC.accent, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(Space.huge))
                Text(b.note.ifBlank { stringResource(R.string.no_note) }, color = PC.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = { scope.launch { app.repo.dao.deleteBookmark(b) } }) { Icon(Sym.Delete, stringResource(R.string.delete), tint = PC.sub) }
            }
        }
        item {
            SectionHead(stringResource(R.string.ab_repeat))
            Text(when {
                ui.ab.a < 0 -> stringResource(R.string.ab_step1)
                ui.ab.b < 0 -> stringResource(R.string.ab_step2, Fmt.duration(ui.ab.a))
                else -> stringResource(R.string.ab_active, Fmt.duration(ui.ab.a), Fmt.duration(ui.ab.b))
            }, color = PC.sub, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.padding(top = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                Button(onClick = { e.abPoint() }, colors = ButtonDefaults.buttonColors(containerColor = PC.tile, contentColor = PC.text), modifier = Modifier.weight(1f).testTag("abSet")) {
                    Text(stringResource(if (ui.ab.a < 0 || ui.ab.b >= 0) R.string.set_a else R.string.set_b)) }
                if (ui.ab.a >= 0) OutlinedButton(onClick = { e.abClear() }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.clear), color = PC.text) }
            }
        }
    }
}

@Composable
private fun AspectPanel(current: Aspect, zoom: Float, onPick: (Aspect?) -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
        PanelTitle(Sym.AspectRatio, stringResource(R.string.zoom_fit))
        Aspect.entries.forEach { a -> Opt(stringResource(a.label), a == current && zoom == 1f, "aspect:${a.name}") { onPick(a) } }
        if (zoom != 1f) TextButton(onClick = { onPick(null) }) { Text(stringResource(R.string.zoom_reset_x, (zoom * 100).roundToInt()), color = PC.accent) }
        Text(stringResource(R.string.pinch_hint), color = PC.sub, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = Space.s))
    }
}

@UnstableApi
@Composable
private fun SoundPanel(app: VpApp, ui: PlayerUi) {
    val e = app.engine
    val s by app.prefs.settings.collectAsStateWithLifecycle()
    val eq = e.eqInfo()
    Column(Modifier.verticalScroll(rememberScrollState())) {
        PanelTitle(Sym.Equalizer, stringResource(R.string.sound))
        SectionHead(stringResource(R.string.volume_boost))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppSlider(ui.boostPct.toFloat(), { e.setBoost(((it / 10).roundToInt() * 10)) }, range = 100f..s.boostMax.coerceAtLeast(101).toFloat(), modifier = Modifier.weight(1f).testTag("boost"),
                colors = SliderDefaults.colors(thumbColor = PC.accent, activeTrackColor = PC.accent, inactiveTrackColor = PC.panelBorder))
            Text("${ui.boostPct}%", color = PC.text, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(Dimens.searchBarHeight), textAlign = TextAlign.End)
        }
        Text(stringResource(R.string.boost_warn), color = PC.sub, style = MaterialTheme.typography.bodySmall)
        SectionHead(stringResource(R.string.equalizer))
        Row(Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget).clickable { app.prefs.update { it.copy(eqEnabled = !it.eqEnabled) }; e.applyFx() }, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.equalizer_on), color = PC.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Switch(checked = s.eqEnabled, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = PC.accent, checkedThumbColor = PC.onAccent))
        }
        if (eq != null) {
            val presets = (0 until eq.numberOfPresets).map { it to eq.getPresetName(it.toShort()) }
            presets.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = (Space.xs + Space.xxs)), horizontalArrangement = Arrangement.spacedBy((Space.xs + Space.xxs))) {
                    row.forEach { (i, n) ->
                        val on = s.eqEnabled && s.eqPreset == i
                        Box(Modifier.weight(1f).height((Dimens.chipHeight + Space.xxs)).clip(RoundedCornerShape((Space.s + Space.xxs))).background(if (on) PC.accent else PC.tile)
                            .clickable { app.prefs.update { it.copy(eqPreset = i, eqEnabled = true) }; e.applyFx() }, contentAlignment = Alignment.Center) {
                            Text(n, color = if (on) PC.onAccent else PC.text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        } else {
            Text(stringResource(R.string.eq_unavailable), color = PC.sub, style = MaterialTheme.typography.bodySmall)
        }
        SectionHead(stringResource(R.string.bass_boost))
        AppSlider(s.bassBoost.toFloat(), { v -> app.prefs.update { it.copy(bassBoost = v.toInt()) }; e.applyFx() }, range = 0f..1000f,
            colors = SliderDefaults.colors(thumbColor = PC.accent, activeTrackColor = PC.accent, inactiveTrackColor = PC.panelBorder))
    }
}

@UnstableApi
@Composable
private fun SleepPanel(app: VpApp, ui: PlayerUi, onDone: () -> Unit) {
    val e = app.engine
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(ui.sleepEndsAt) { while (ui.sleepEndsAt > 0) { now = System.currentTimeMillis(); delay(1000) } }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        PanelTitle(Sym.Bedtime, stringResource(R.string.sleep_timer))
        if (ui.sleepEndsAt > 0) Text(stringResource(R.string.sleep_left, Fmt.duration(ui.sleepEndsAt - now)), color = PC.accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = (Space.xs + Space.xxs)))
        Opt(stringResource(R.string.off), ui.sleepEndsAt == 0L && !ui.sleepEndOfVideo, "sleep:0") { e.sleep(0); onDone() }
        listOf(15, 30, 45, 60, 90).forEach { m -> Opt(androidx.compose.ui.res.pluralStringResource(R.plurals.n_minutes, m, m), false, "sleep:$m") { e.sleep(m); onDone() } }
        Opt(stringResource(R.string.end_of_video), ui.sleepEndOfVideo, "sleep:end") { e.sleepEndOfVideo(); onDone() }
    }
}
