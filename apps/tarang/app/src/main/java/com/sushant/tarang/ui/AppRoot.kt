@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang.ui

import android.Manifest
import android.app.Activity
import android.content.ContentUris
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.sushant.tarang.ui.components.LocalHapticsOn
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sushant.tarang.MainActivity
import com.sushant.tarang.data.Song
import com.sushant.tarang.ui.components.LocalCovers
import com.sushant.tarang.ui.player.PlayerLayer
import com.sushant.tarang.ui.player.SheetState
import com.sushant.tarang.ui.player.rememberSheetState
import com.sushant.tarang.ui.screens.*
import com.sushant.tarang.ui.sheets.*
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object R0 {
    const val HOME = "home"; const val FOLDERS = "folders"; const val LIBRARY = "library"; const val STATS = "stats"
    const val SEARCH = "search"; const val SETTINGS = "settings"; const val SCAN_FOLDERS = "scan_folders"
    const val DIAGNOSTICS = "diagnostics"; const val ABOUT = "about"; const val LIKED = "liked"
    fun folder(path: String) = "folder?path=${Uri.encode(path)}"
    fun album(id: Long) = "album/$id"
    fun artist(name: String) = "artist?name=${Uri.encode(name)}"
    fun playlist(id: Long) = "playlist/$id"
    const val GENRES = "genres"
    const val YEAR = "year"
    fun genre(name: String) = "genre?name=${Uri.encode(name)}"
    fun mix(kind: String) = "mix/$kind"
    fun edit(id: Long) = "edit/$id"
    fun lyrics(id: Long) = "lyrics/$id"
    val TABS = listOf(HOME, LIBRARY, FOLDERS)
}

/** Everything a screen needs to move around and open sheets. */
class AppNav(
    val nav: NavHostController,
    private val sheetSetter: (Sheet?) -> Unit,
    val player: SheetState,
    private val openPlayerFn: () -> Unit,
    private val scope: kotlinx.coroutines.CoroutineScope,
) {
    /**
     * Opens [route] from a menu (Go to folder / album / artist, Edit details…). One motion only: the page opens first,
     * behind the full player, and then the player shrinks down into the mini player over it (Up next / Lyrics closes
     * in the same move). Before, the player shrank onto the old page and only then did the page change, so the bottom
     * bar and the mini player moved a second time. Runs in the app's scope so it can't be cut off.
     */
    fun goFromPlayer(route: String) {
        scope.launch {
            go(route)
            if (player.progress.value <= 0f) return@launch
            val settle = spring<Float>(dampingRatio = 0.86f, stiffness = 380f)
            if (player.panel.value > 0f) launch { player.panel.animateTo(0f, settle) }
            player.progress.animateTo(0f, settle)
        }
    }
    fun collapsePlayer() { scope.launch { player.progress.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 380f)) } }
    fun go(route: String) = nav.navigate(route) { launchSingleTop = true }
    /** Tapping the tab of the page you are already on: that page scrolls back to the top (no reload). */
    val reselect = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 4)
    /** Bottom tabs always open the tab's own page (inner screens above it are closed). */
    fun tab(route: String) {
        if (nav.currentDestination?.route == route) { reselect.tryEmit(route); return }
        nav.navigate(route) {
            popUpTo(R0.HOME)
            launchSingleTop = true
        }
    }
    fun back() { if (!nav.popBackStack()) Unit }
    fun sheet(s: Sheet?) = sheetSetter(s)
    fun songMenu(song: Song, playlistId: Long? = null) = sheetSetter(Sheet.SongMenu(song, playlistId))
    fun openPlayer() = openPlayerFn()
}

val LocalNav = staticCompositionLocalOf<AppNav> { error("no nav") }
/** Space the screens leave at the bottom so the mini player and nav bar never cover content. */
val LocalDockPadding = compositionLocalOf { 0.dp }

fun hasAudioPermission(ctx: android.content.Context) = ContextCompat.checkSelfPermission(
    ctx, if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE,
) == PackageManager.PERMISSION_GRANTED

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun AppRoot(vm: MainVm, activity: MainActivity) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(hasAudioPermission(ctx)) }
    var askedOnce by remember { mutableStateOf(vm.prefs.ask.getBoolean("audio_asked", false)) }
    LaunchedEffect(granted) { if (granted) vm.onPermissionGranted() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = hasAudioPermission(ctx) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok; askedOnce = true; vm.prefs.ask.edit().putBoolean("audio_asked", true).apply()
    }
    val perm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    val permanentlyDenied = askedOnce && !granted && !activity.shouldShowRequestPermissionRationale(perm)

    var setupDone by remember { mutableStateOf(vm.prefs.setupDone) }
    val settings by vm.settings.collectAsState()
    CompositionLocalProvider(LocalCovers provides vm.repo.covers, LocalVm provides vm, LocalHapticsOn provides settings.haptics) {
      // test tags double as resource ids so the real-device checks (e2e.sh) can find buttons
      Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
        if (!setupDone) {
            SetupGuide(onDone = { vm.prefs.setupDone = true; setupDone = true; granted = hasAudioPermission(ctx) })
        } else if (!granted) {
            WelcomeScreen(denied = askedOnce, permanentlyDenied = permanentlyDenied,
                onAllow = { launcher.launch(perm) },
                onOpenSettings = { ctx.startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))) })
        } else Shell(vm, activity)
      }
    }
}

@Composable
private fun Shell(vm: MainVm, activity: MainActivity) {
    val ctx = LocalContext.current
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val sheetState = rememberSheetState()
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    val snackHost = remember { SnackbarHostState() }
    val ui by vm.player.ui.collectAsState()
    val song by vm.currentSong.collectAsState()
    val liked by vm.liked.collectAsState()
    val sleepEnds by vm.hub.sleepEndsAt.collectAsState()
    val sleepAfter by vm.hub.sleepAfterSong.collectAsState()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: R0.HOME
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val onTab = route in R0.TABS
    val navVisible = !wide && onTab
    // the last song is remembered across app restarts: the mini player shows it (paused, at the saved spot) right away
    // the year-in-music story is full screen: no mini player over it
    val miniVisible = song != null && ui.hasSong && route != R0.YEAR
    // keep showing the last song while the full player is open (e.g. after switching to an empty queue)
    var lastSong by remember { mutableStateOf<Song?>(null) }
    LaunchedEffect(song) { if (song != null) lastSong = song }
    val openPlayer: () -> Unit = { scope.launch { sheetState.progress.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 380f)) } }
    val appNav = remember(nav) { AppNav(nav, { sheet = it }, sheetState, openPlayer, scope) }

    // (the newest message replaces the one showing, so quick actions never queue up old messages)
    LaunchedEffect(Unit) { vm.snack.collectLatest { snackHost.currentSnackbarData?.dismiss(); snackHost.showSnackbar(it) } }
    // something was hidden or deleted: Undo brings it back
    LaunchedEffect(Unit) {
        vm.undos.collectLatest { u ->
            snackHost.currentSnackbarData?.dismiss()
            if (snackHost.showSnackbar(u.text, actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) u.undo()
        }
    }
    // tapping a song replaced the queue: offer Undo for a few seconds
    LaunchedEffect(Unit) {
        vm.player.replaced.collect { snap ->
            snackHost.currentSnackbarData?.dismiss()
            val r = snackHost.showSnackbar("Queue replaced", actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) vm.player.undoReplace(snap) { id -> vm.library.value.byId[id] }
        }
    }
    // the mini player was swiped down: playback stopped, Undo brings it back at the same spot
    LaunchedEffect(Unit) {
        vm.player.stopped.collect { snap ->
            snackHost.currentSnackbarData?.dismiss()
            val r = snackHost.showSnackbar("Queue cleared", actionLabel = "Undo", duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) vm.player.undoReplace(snap) { id -> vm.library.value.byId[id] }
        }
    }
    var saveQueue by remember { mutableStateOf(false) }

    // requests from the notification, the widget or other apps
    val pending by activity.pendingIntent.collectAsState()
    val lib by vm.library.collectAsState()
    LaunchedEffect(pending, lib.loaded) {
        val i = pending ?: return@LaunchedEffect
        val r = i.getStringExtra(MainActivity.EXTRA_ROUTE)
        val shortcut = i.getStringExtra(MainActivity.EXTRA_SHORTCUT)
        if (shortcut == "shuffle") {
            // home-screen shortcut "Shuffle all": waits for the library and the player, then shuffles every song
            if (!lib.loaded) return@LaunchedEffect
            kotlinx.coroutines.withTimeoutOrNull(5000) { vm.player.ui.first { it.connected } }
            if (lib.songs.isNotEmpty()) vm.player.playList(lib.songs, shuffle = true, kind = "Library", label = "All songs")
            else vm.snack.tryEmit("No songs to shuffle yet")
            activity.pendingIntent.value = null
        } else if (r != null) {
            sheetState.progress.snapTo(0f)
            if (r in R0.TABS) appNav.tab(r) else nav.navigate(r) { launchSingleTop = true }
            activity.pendingIntent.value = null
        } else if (i.getBooleanExtra(MainActivity.EXTRA_OPEN_PLAYER, false)) {
            // from the notification or the widget: when the app was closed, the player connects a moment after the
            // screen opens, so wait for the song (up to 5 s) instead of giving up and landing on Home
            val ready = kotlinx.coroutines.withTimeoutOrNull(5000) { vm.player.ui.first { it.hasSong } } != null
            if (ready) sheetState.progress.snapTo(1f)
            activity.pendingIntent.value = null      // cleared last: clearing restarts this effect
        }
        else if (i.action == Intent.ACTION_VIEW && i.data != null && lib.loaded) {
            val id = runCatching { ContentUris.parseId(i.data!!) }.getOrNull()
            val s = id?.let { lib.byId[it] }
            if (s != null) {
                kotlinx.coroutines.withTimeoutOrNull(5000) { vm.player.ui.first { it.connected } }
                vm.player.tapSong(s, listOf(s), "Folder", s.folderName); openPlayer()
            }
            else vm.snack.tryEmit("This song isn't in your library")
            activity.pendingIntent.value = null
        } else if (i.action != Intent.ACTION_VIEW) activity.pendingIntent.value = null
    }

    // Android's own "Allow" boxes for deleting / editing a song file
    val ask by vm.systemAsk.collectAsState()
    val senderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        when (val a = vm.systemAsk.value) {
            is SystemAsk.Delete -> if (r.resultCode == Activity.RESULT_OK) vm.afterDelete(a.song) else vm.snack.tryEmit("Nothing was deleted")
            is SystemAsk.DeleteMany -> if (r.resultCode == Activity.RESULT_OK) vm.afterDeleteMany(a.songs) else vm.snack.tryEmit("Nothing was deleted")
            is SystemAsk.WriteLyrics -> if (r.resultCode == Activity.RESULT_OK) vm.writeLyricsToFile(a.song, a.text) else vm.snack.tryEmit("Nothing was changed")
            is SystemAsk.Write -> if (r.resultCode == Activity.RESULT_OK) vm.writeTags(a.song, a.edit) else vm.snack.tryEmit("Nothing was changed")
            else -> {}
        }
        vm.systemAsk.value = null
    }
    val legacyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val a = vm.systemAsk.value as? SystemAsk.LegacyWrite
        if (a != null) {
            if (!ok) vm.snack.tryEmit("Storage access is needed for this")
            else legacyDo(vm, a)
        }
        vm.systemAsk.value = null
    }
    LaunchedEffect(ask) {
        when (val a = ask) {
            is SystemAsk.Delete -> senderLauncher.launch(IntentSenderRequest.Builder(a.sender).build())
            is SystemAsk.DeleteMany -> senderLauncher.launch(IntentSenderRequest.Builder(a.sender).build())
            is SystemAsk.WriteLyrics -> senderLauncher.launch(IntentSenderRequest.Builder(a.sender).build())
            is SystemAsk.Write -> senderLauncher.launch(IntentSenderRequest.Builder(a.sender).build())
            is SystemAsk.LegacyWrite -> {
                if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
                    legacyDo(vm, a); vm.systemAsk.value = null
                } else legacyLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
            null -> {}
        }
    }

    val actions = remember(vm) {
        PlayerActions(
            next = vm.player::next, previous = vm.player::previous, togglePlay = vm.player::togglePlay,
            swipeNext = vm.player::swipeNext, swipePrevious = vm.player::swipePrevious, toast = { vm.snack.tryEmit(it) },
            like = { vm.toggleLike(it) }, seekTo = vm.player::seekTo, toggleShuffle = vm.player::toggleShuffle,
            cycleRepeat = vm.player::cycleRepeat, playAt = vm.player::playAt, removeAt = vm.player::removeAt, move = vm.player::move,
            clearQueue = { vm.player.clearQueue() }, saveQueueAsPlaylist = { saveQueue = true },
            openLyricsEditor = { id -> appNav.goFromPlayer(R0.lyrics(id)) },
            openEdit = { id -> appNav.goFromPlayer(R0.edit(id)) },
            stop = { vm.player.stopAndClear() },
        )
    }

    val density = LocalDensity.current
    val sysBottom = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
    // the space kept free for the floating bars glides open/closed when the mini player comes or goes
    val miniSpace by androidx.compose.animation.core.animateDpAsState(if (miniVisible) (if (navVisible) 72.dp else 82.dp) else 0.dp,
        androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow), label = "dock")
    // the bottom bar slides away (and back) when leaving (returning to) the tabs; the mini player glides with it
    val navShown by androidx.compose.animation.core.animateFloatAsState(if (navVisible) 1f else 0f,
        spring(dampingRatio = 0.9f, stiffness = 420f), label = "navShown")
    val dock: Dp = sysBottom + 76.dp * navShown + miniSpace + 12.dp
    val statusTop = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()

    val tabPill = remember { com.sushant.tarang.ui.components.TabPill() }
    CompositionLocalProvider(LocalNav provides appNav, LocalPlayerActions provides actions, LocalDockPadding provides dock,
        com.sushant.tarang.ui.components.LocalTabPill provides tabPill,
        com.sushant.tarang.ui.components.LocalNowPlaying provides com.sushant.tarang.ui.components.NowPlaying(if (miniVisible) ui.currentId else null, ui.isPlaying)) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            // the screen behind shrinks a little while the player opens (finished by 70% of the way)
            val p = sheetState.progress.value
            val k = (p / 0.7f).coerceIn(0f, 1f)
            Row(Modifier.fillMaxSize().graphicsLayer { val sc = 1f - 0.06f * k; scaleX = sc; scaleY = sc; alpha = if (p >= 0.999f && lastSong != null) 0f else 1f }) {
                if (wide) Rail(route) { appNav.tab(it) }
                Box(Modifier.weight(1f).fillMaxHeight()) { Routes(nav, vm) }
            }
            // a soft fade behind the floating bars, so lists don't show through around them near the gesture line
            // (drawn only: touches pass through to the list underneath)
            if ((navVisible || miniVisible) && !com.sushant.tarang.ui.screens.SelectionBarState.shown && p < 0.999f) {
                val bgc = MaterialTheme.colorScheme.background
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(dock).graphicsLayer { alpha = 1f - p }
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to bgc.copy(alpha = 0f), 0.4f to bgc.copy(alpha = 0.92f), 1f to bgc))
                    .testTag("dock_fade"))
            }
            // the tabs' Search | … pill, drawn once above all three tabs (see TabPill)
            TabPillOverlay(tabPill, route, p)
            PlayerLayer(
                state = sheetState, ui = ui, song = if (miniVisible) song else if (sheetState.progress.value > 0f) (song ?: lastSong) else null,
                liked = song?.id?.let { it in liked } == true, navShown = navShown, wide = wide,
                sleepActive = sleepEnds > System.currentTimeMillis() || sleepAfter,
                sleepEndsAt = sleepEnds, sleepAfterSong = sleepAfter,
                onOpenMenu = { (song ?: lastSong)?.let { sheet = Sheet.PlayerMenu(it) } },
                onSleep = { sheet = Sheet.Sleep },
                onPlaylist = { song?.let { sheet = Sheet.AddToPlaylist(listOf(it.id)) } },
                navBar = { m, tint, gone -> BottomBar(route, gone, m, tint) { appNav.tab(it) } },
            )
            // full player: messages show at the top, under "Now playing" (or under the bar while Up next / Lyrics is open),
            // so a long message never covers the controls; elsewhere they sit just above the floating bars
            // messages always show at the bottom, one line each (long ones end with …): in the full player in the gap
            // above the "Up next" strip, elsewhere just above the floating bars
            SnackbarHost(snackHost, Modifier.align(Alignment.BottomCenter).padding(bottom = if (sheetState.progress.value > 0.5f) sysBottom + 68.dp
                else dock + (if (com.sushant.tarang.ui.screens.SelectionBarState.shown) 68.dp else 0.dp))) { SwipeSnackbar(it) }
            SheetHost(sheet, vm) { sheet = it }
            if (saveQueue) com.sushant.tarang.ui.components.TextInputDialog("Save queue as playlist", "", "Save", { saveQueue = false },
                onConfirm = { name -> vm.saveQueueAsPlaylist(name) }, label = "Playlist name")
        }
    }
}

/**
 * Every message can be swiped away sideways, left or right: it follows the finger, fades and is dismissed (the next
 * message then shows). It still times out by itself, and swiping never presses its button (no Undo).
 */
@Composable
private fun SwipeSnackbar(data: SnackbarData) {
    key(data) {
        val st = rememberSwipeToDismissBoxState()
        LaunchedEffect(st.currentValue) { if (st.currentValue != SwipeToDismissBoxValue.Settled) data.dismiss() }
        SwipeToDismissBox(st, backgroundContent = {}, modifier = Modifier.testTag("snackbar")) {
            Snackbar(Modifier.padding(12.dp), action = data.visuals.actionLabel?.let { label -> { TextButton(onClick = { data.performAction() }, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = androidx.compose.material3.SnackbarDefaults.actionColor), modifier = Modifier.testTag("snack_action")) { Text(label) } } }) {
                Text(data.visuals.message, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }
}

private val TAB_ORDER = mapOf(R0.HOME to 0, R0.LIBRARY to 1, R0.FOLDERS to 2)

/**
 * The three tabs' Search | … pill, drawn once and never faded by tab changes. It sits where the open tab keeps its
 * empty spot; on a tab change it glides to the new spot, Search stays still
 * and the right-hand button rolls to the new icon like an odometer: up when moving right (Home → Library → Folders),
 * down when moving left. It fades away off the tabs and while the player opens.
 */
@Composable
private fun TabPillOverlay(host: com.sushant.tarang.ui.components.TabPill, route: String, playerOpen: Float) {
    val entry = host.entries[route]
    val onTabs = route in R0.TABS && entry != null
    var last by remember { mutableStateOf<Pair<String, com.sushant.tarang.ui.components.TabPill.Entry>?>(null) }
    if (onTabs) SideEffect { last = route to entry!! }
    val vis by androidx.compose.animation.core.animateFloatAsState(if (onTabs) 1f else 0f, tween(if (onTabs) 180 else 120), label = "pillVis")
    val (r, e) = (if (onTabs) route to entry!! else last) ?: return
    if (vis <= 0.01f || playerOpen >= 0.999f) return
    var shownRoute by remember { mutableStateOf(r) }
    var rollUp by remember { mutableStateOf(true) }
    var fromPos by remember { mutableStateOf(androidx.compose.ui.geometry.Offset(e.pos.x + e.w, e.pos.y)) }
    var lastPos by remember { mutableStateOf(androidx.compose.ui.geometry.Offset(e.pos.x + e.w, e.pos.y)) }
    val move = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(r) {
        if (r != shownRoute) {
            rollUp = (TAB_ORDER[r] ?: 0) > (TAB_ORDER[shownRoute] ?: 0)
            fromPos = lastPos; shownRoute = r
            move.snapTo(0f); move.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 500f))
        }
    }
    val d = LocalDensity.current
    val statusTop = with(d) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
    // one fixed spot on all three tabs (where it sits on Home); it never scrolls away. It is anchored by its right
    // edge, so when the right-hand button folds away (Library → Playlists) the pill shrinks into Search smoothly.
    val right0 = e.pos.x + e.w
    val y0 = if (r == R0.HOME) e.pos.y else statusTop + with(d) { 6.dp.toPx() }
    val k = move.value
    val anchor = androidx.compose.ui.geometry.Offset(fromPos.x + (right0 - fromPos.x) * k, fromPos.y + (y0 - fromPos.y) * k)
    SideEffect { lastPos = anchor }
    val cs = MaterialTheme.colorScheme
    val search = e.actions.firstOrNull() ?: return
    val right = e.actions.getOrNull(1)
    var lastRight by remember { mutableStateOf<com.sushant.tarang.ui.components.TopAction?>(null) }
    val rightW by androidx.compose.animation.core.animateDpAsState(if (right != null) 52.dp else 0.dp, spring(dampingRatio = 0.8f, stiffness = 600f), label = "pillRight")
    val searchW by androidx.compose.animation.core.animateDpAsState(if (right != null) 52.dp else 44.dp, spring(dampingRatio = 0.8f, stiffness = 600f), label = "pillSearch")
    val pair = rightW > 0.5.dp
    if (right != null) SideEffect { lastRight = right }
    val totalPx = with(d) { (searchW + (if (pair) 3.dp + rightW else 0.dp)).toPx() }
    Row(Modifier.offset { androidx.compose.ui.unit.IntOffset((anchor.x - totalPx).toInt(), anchor.y.toInt()) }
        .graphicsLayer { alpha = vis * (1f - playerOpen) }.testTag("tab_pill"),
        horizontalArrangement = Arrangement.spacedBy(if (pair) 3.dp else 0.dp)) {
        PillPart(search, searchW, first = true, last = !pair, cs) { Icon(search.icon, null, tint = cs.onSurface, modifier = Modifier.size(22.dp)) }
        if (pair) {
            val shown = right ?: lastRight
            if (shown != null) PillPart(shown, rightW, first = false, last = true, cs) {
                androidx.compose.animation.AnimatedContent(shown.icon, transitionSpec = {
                    val up = rollUp
                    (androidx.compose.animation.slideInVertically(spring(dampingRatio = 0.8f, stiffness = 700f)) { h -> if (up) h else -h } + fadeIn(tween(120))) togetherWith
                        (androidx.compose.animation.slideOutVertically(spring(dampingRatio = 0.8f, stiffness = 700f)) { h -> if (up) -h else h } + fadeOut(tween(100)))
                }, label = "roll") { ic -> Icon(ic, null, tint = cs.onSurface, modifier = Modifier.size(22.dp)) }
            }
        }
    }
}

/** One part of the tab pill: round outer ends, small inner corners that round out while pressed. */
@Composable
private fun PillPart(a: com.sushant.tarang.ui.components.TopAction, width: Dp, first: Boolean, last: Boolean, cs: ColorScheme, content: @Composable () -> Unit) {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val press by androidx.compose.animation.core.animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 600f), label = "pp")
    val outer = 22.dp; val inner = 6.dp + (22.dp - 6.dp) * press
    val start = if (first) outer else inner; val end = if (last) outer else inner
    Box(Modifier.size(width, 44.dp).graphicsLayer { scaleX = 1f - 0.06f * press; scaleY = 1f - 0.03f * press }
        .clip(RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end)).background(cs.surfaceContainerHigh)
        .clickable(interactionSource = src, indication = androidx.compose.material3.ripple(), onClickLabel = a.desc, onClick = a.onClick)
        .semantics { contentDescription = a.desc }.let { m -> if (a.tag != null) m.testTag(a.tag) else m },
        contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun Routes(nav: NavHostController, vm: MainVm) {
    // one overlapping fade for every move: tabs, opening screens, back button and back swipe
    val inT = fadeIn(tween(250, delayMillis = 50, easing = LinearEasing))
    val outT = fadeOut(tween(250, easing = LinearEasing))
    NavHost(nav, startDestination = R0.HOME, enterTransition = { inT }, exitTransition = { outT }, popEnterTransition = { inT }, popExitTransition = { outT }) {
        composable(R0.HOME) { HomeScreen() }
        composable(R0.FOLDERS) { FoldersScreen() }
        composable(R0.LIBRARY) { LibraryScreen() }
        composable(R0.STATS) { StatsScreen() }
        composable(R0.SEARCH) { SearchScreen() }
        composable(R0.SETTINGS) { SettingsScreen() }
        composable(R0.SCAN_FOLDERS) { ScanFoldersScreen() }
        composable(R0.DIAGNOSTICS) { DiagnosticsScreen() }
        composable(R0.ABOUT) { AboutScreen() }
        composable(R0.LIKED) { SongListScreen(ListKind.Liked) }
        composable("folder?path={path}") { SongListScreen(ListKind.FolderList(it.arguments?.getString("path").orEmpty())) }
        composable("album/{id}") { SongListScreen(ListKind.AlbumList(it.arguments?.getString("id")?.toLongOrNull() ?: 0)) }
        composable("artist?name={name}") { SongListScreen(ListKind.ArtistList(it.arguments?.getString("name").orEmpty())) }
        composable(R0.GENRES) { GenresScreen() }
        composable(R0.YEAR) { YearStoryScreen() }
        composable("genre?name={name}") { SongListScreen(ListKind.GenreList(it.arguments?.getString("name").orEmpty())) }
        composable("playlist/{id}") { SongListScreen(ListKind.PlaylistList(it.arguments?.getString("id")?.toLongOrNull() ?: 0)) }
        composable("mix/{kind}") { SongListScreen(ListKind.Mix(it.arguments?.getString("kind").orEmpty())) }
        composable("edit/{id}") { EditDetailsScreen(it.arguments?.getString("id")?.toLongOrNull() ?: 0) }
        composable("lyrics/{id}") { LyricsEditScreen(it.arguments?.getString("id")?.toLongOrNull() ?: 0) }
    }
}

private data class TabItem(val route: String, val label: String, val on: ImageVector, val off: ImageVector)
private val TAB_ITEMS = listOf(
    TabItem(R0.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    TabItem(R0.LIBRARY, "Library", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
    TabItem(R0.FOLDERS, "Folders", Icons.Rounded.Folder, Icons.Outlined.Folder),
)

/** Android 8–9: after the storage permission was granted. */
private fun legacyDo(vm: MainVm, a: SystemAsk.LegacyWrite) {
    when {
        a.many.isNotEmpty() -> vm.deleteLegacyMany(a.many)
        a.lyrics != null -> vm.writeLyricsToFile(a.song, a.lyrics)
        a.edit == null -> vm.deleteLegacy(a.song)
        else -> vm.writeTags(a.song, a.edit)
    }
}

/**
 * Bottom part of the capsule dock (old-Tarang shape): flat-ish top that meets the mini player, round bottom.
 * [gone] says how far the mini player has left it (0 = sitting on it, 1 = no mini player): the top corners round out from
 * 10 to 34 dp and the colour turns from the song's [tint] to the normal bar colour, frame by frame with no jump.
 */
@Composable
private fun BottomBar(route: String, gone: Float, modifier: Modifier, tint: androidx.compose.ui.graphics.Color?, onTab: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val sysBottom = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
    val g = gone.coerceIn(0f, 1f)
    val top = 10.dp + 24.dp * g
    val barColor = androidx.compose.ui.graphics.lerp(tint ?: cs.surfaceContainerHigh, cs.surfaceContainerHigh, g)
    // tight control: labels keep their size whatever the phone's font size
    com.sushant.tarang.ui.components.FixedFontScale {
    Box(modifier.fillMaxWidth().padding(bottom = sysBottom + 4.dp, start = 16.dp, end = 16.dp), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier.widthIn(max = 580.dp).fillMaxWidth().height(68.dp)
                // same height as the mini player: its own shadow, the same base colour (picks up the song's colour)
                .shadow(3.dp, RoundedCornerShape(top, top, 34.dp, 34.dp), clip = false)
                .clip(RoundedCornerShape(top, top, 34.dp, 34.dp)).background(barColor).testTag("nav_bar"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TAB_ITEMS.forEach { t ->
                val sel = route == t.route
                // the whole quarter is tappable, but only the pill shows the press ripple
                val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val pillW by androidx.compose.animation.core.animateDpAsState(if (sel) 56.dp else 0.dp,
                    androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 600f), label = "pill")
                Column(Modifier.weight(1f).fillMaxHeight()
                    .clickable(interactionSource = press, indication = null, onClickLabel = t.label) { onTab(t.route) }
                    .semantics { selected = sel }.testTag("tab_${t.route}"),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(56.dp, 32.dp).clip(RoundedCornerShape(16.dp)).indication(press, androidx.compose.material3.ripple()),
                        contentAlignment = Alignment.Center) {
                        // selected pill grows out from the icon's centre
                        Box(Modifier.size(pillW, 32.dp).clip(RoundedCornerShape(16.dp)).background(cs.secondaryContainer))
                        Icon(if (sel) t.on else t.off, null, tint = if (sel) cs.onSecondaryContainer else cs.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(t.label, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        color = if (sel) cs.onSurface else cs.onSurfaceVariant)
                }
            }
        }
    }
    }
}

@Composable
private fun Rail(route: String, onTab: (String) -> Unit) {
    NavigationRail(containerColor = MaterialTheme.colorScheme.surface, modifier = Modifier.testTag("nav_rail")) {
        Spacer(Modifier.height(12.dp))
        TAB_ITEMS.forEach { t ->
            val sel = route == t.route
            NavigationRailItem(sel, { onTab(t.route) }, icon = { Icon(if (sel) t.on else t.off, null) }, label = { Text(t.label) },
                modifier = Modifier.testTag("tab_${t.route}"))
        }
    }
}
