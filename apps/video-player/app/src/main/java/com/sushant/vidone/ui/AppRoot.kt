@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.vidone.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sushant.vidone.BuildConfig
import com.sushant.vidone.R
import com.sushant.vidone.ui.components.FitText
import com.sushant.vidone.ui.components.rememberHaptics
import com.sushant.vidone.ui.screens.*
import com.sushant.vidone.ui.theme.AppNavTransitions
import com.sushant.vidone.ui.theme.Dimens
import com.sushant.vidone.ui.theme.FabMotion
import com.sushant.vidone.ui.theme.LocalSpacing
import com.sushant.vidone.ui.theme.LocalVp
import com.sushant.vidone.ui.theme.Sym
import com.sushant.vidone.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** One message at a time from the Scaffold's SnackbarHost (no Toasts in app UI). */
class Snack(val host: SnackbarHostState, private val scope: CoroutineScope) {
    fun show(msg: String, action: String? = null, onAction: (() -> Unit)? = null) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            val r = host.showSnackbar(msg, actionLabel = action, withDismissAction = action == null,
                duration = if (action != null) SnackbarDuration.Long else SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }
}

val LocalNav = staticCompositionLocalOf<NavHostController> { error("no nav") }
val LocalSnack = staticCompositionLocalOf<Snack> { error("no snack") }

fun enc(s: String): String = Uri.encode(s)

/** Routes another app or a shortcut may open (the launcher activity is exported). */
val SAFE_ROUTE = Regex("^(home|network|settings|about|private|search)$")

fun NavHostController.go(route: String) = navigate(route) { launchSingleTop = true }

@UnstableApi
@Composable
fun AppRoot(vm: MainVm, startRoute: String?, onRouteConsumed: () -> Unit) {
    val nav = rememberNavController()
    val host = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val snack = remember { Snack(host, scope) }
    val s by vm.settings.collectAsStateWithLifecycle()
    // saveable: after rotation or a font change the restored back stack must match the graph
    val start = rememberSaveable { if (s.setupDone) "home" else "setup" }
    val back by nav.currentBackStackEntryAsState()
    LaunchedEffect(Unit) { vm.messages.collect { m -> snack.show(m.text, m.action, m.onAction) } }
    DisposableEffect(nav) {
        // a message belongs to the screen it was shown on; never let it cover the next screen
        val l = androidx.navigation.NavController.OnDestinationChangedListener { _, _, _ -> host.currentSnackbarData?.dismiss() }
        nav.addOnDestinationChangedListener(l)
        onDispose { nav.removeOnDestinationChangedListener(l) }
    }
    LaunchedEffect(s.setupDone, back) {
        if (s.setupDone && back?.destination?.route == "setup") nav.navigate("home") { popUpTo("setup") { inclusive = true } }
    }
    LaunchedEffect(startRoute, back, s.setupDone) {
        val r = startRoute ?: return@LaunchedEffect
        if (back == null || !s.setupDone) return@LaunchedEffect
        onRouteConsumed()
        if (SAFE_ROUTE.matches(r) || com.sushant.vidone.BuildConfig.DEBUG) runCatching { nav.navigate(r) { launchSingleTop = true } }
    }
    val reduced = rememberReducedMotion()
    val enter = if (reduced) AppNavTransitions.enterNone else AppNavTransitions.enter
    val exit = if (reduced) AppNavTransitions.exitNone else AppNavTransitions.exit

    CompositionLocalProvider(LocalNav provides nav, LocalSnack provides snack) {
        // motion tier 1: one overlapping fade for every move (tabs, opening screens, back button, back swipe)
        // Safety net: a page other than Library must never be the only page left (after tab switches clear the
        // history). Back then goes to Library inside the app instead of closing it (the shrinking window).
        val route = back?.destination?.route
        BackHandler(route != null && route != "home" && route != "setup" && nav.previousBackStackEntry == null) {
            nav.navigate("home") { popUpTo(0) { inclusive = true }; launchSingleTop = true }
        }
        NavHost(
            nav, startDestination = start,
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).semantics { testTagsAsResourceId = BuildConfig.DEBUG },
            enterTransition = enter, exitTransition = exit, popEnterTransition = enter, popExitTransition = exit,
            // Back (button, swipe, arrow) uses the same fade: navigation 2.10 otherwise zooms on predictive back
            predictivePopEnterTransition = { enter(this) }, predictivePopExitTransition = { exit(this) },
        ) {
            composable("setup") { SetupScreen(vm) }
            composable("home") { LibraryScreen(vm) }
            composable("network") { NetworkScreen(vm) }
            composable("settings") { SettingsScreen(vm) }
            composable("folder/{path}") { FolderScreen(vm, Uri.decode(it.arguments?.getString("path").orEmpty())) }
            composable("usb/{id}?path={path}", listOf(navArgument("path") { type = NavType.StringType; defaultValue = "" })) {
                UsbScreen(vm, Uri.decode(it.arguments?.getString("id").orEmpty()), Uri.decode(it.arguments?.getString("path").orEmpty()))
            }
            composable("search?folder={folder}", listOf(navArgument("folder") { type = NavType.StringType; defaultValue = "" })) {
                SearchScreen(vm, Uri.decode(it.arguments?.getString("folder").orEmpty()))
            }
            composable("bookmarks/{path}") { FolderBookmarksScreen(vm, Uri.decode(it.arguments?.getString("path").orEmpty())) }
            composable("addserver?id={id}", listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L })) { AddServerScreen(vm, it.arguments?.getLong("id") ?: 0) }
            composable("smb/{id}?path={path}", listOf(navArgument("id") { type = NavType.LongType }, navArgument("path") { type = NavType.StringType; defaultValue = "" })) {
                SmbBrowseScreen(vm, it.arguments?.getLong("id") ?: 0, Uri.decode(it.arguments?.getString("path").orEmpty()))
            }
            composable("private") { PrivateGate(vm) }
            composable("diagnostics") { DiagnosticsScreen(vm) }
            composable("about") { AboutScreen() }
            composable("subtitles") { SubtitleStyleScreen(vm) }
            composable("sound") { SoundScreen(vm) }
            composable("gestures") { GesturesScreen(vm) }
            composable("hidden") { HiddenFoldersScreen(vm) }
        }
    }
}

@Composable
fun isExpanded(): Boolean = windowDp().first >= Dimens.expandedWidth

/**
 * The app window's own size in dp (split screen, freeform windows and PiP included), from
 * LocalWindowInfo.containerSize; Configuration.screenWidthDp describes the screen, not the window (audit AD1/AD3).
 */
@Composable
fun windowDp(): Pair<Int, Int> {
    val size = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val d = androidx.compose.ui.platform.LocalDensity.current
    return with(d) { size.width.toDp().value.toInt() to size.height.toDp().value.toInt() }
}

/** Snackbars can be swiped away sideways (both directions) without running their action (house rule, Dec 2026). */
@Composable
fun SwipeSnackbarHost(host: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(host, modifier) { data ->
        key(data) {
            val state = rememberSwipeToDismissBoxState()
            SwipeToDismissBox(state, backgroundContent = {}, onDismiss = { data.dismiss() }, modifier = Modifier.testTag("snackbar")) { Snackbar(data) }
        }
    }
}

/**
 * The home page's scaffold: "VidOne" at the top left, the lens and the gear at the top right, on every window size.
 * No tabs, no rail (Sushant, Dec 2026). The content hides and shows the floating play button as it scrolls.
 */
@UnstableApi
@Composable
fun HomeScaffold(scroll: FabScroll, fab: @Composable () -> Unit, content: @Composable (PaddingValues) -> Unit) {
    val nav = LocalNav.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name), modifier = Modifier.testTag("app_title")) },
                actions = {
                    IconButton(onClick = { nav.go("search") }, modifier = Modifier.testTag("open_search")) { Icon(Sym.Search, stringResource(R.string.search)) }
                    IconButton(onClick = { nav.go("settings") }, modifier = Modifier.testTag("open_settings")) { Icon(Sym.Settings, stringResource(R.string.settings)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = fab,
        snackbarHost = { SwipeSnackbarHost(LocalSnack.current.host) },
        containerColor = MaterialTheme.colorScheme.background,
        content = { pad -> PageBox(pad, scroll, wide = true, content = content) },
    )
}

/** Page content, capped at the max width and centred on wide windows (not [wide]: home uses the whole tablet), reporting its scrolling to [scroll]. */
@Composable
private fun PageBox(pad: PaddingValues, scroll: FabScroll?, wide: Boolean = false, content: @Composable (PaddingValues) -> Unit) {
    val watched = if (scroll != null) Modifier.nestedScroll(scroll) else Modifier
    Box(Modifier.fillMaxSize().then(watched), contentAlignment = Alignment.TopCenter) {
        Box(if (wide) Modifier.fillMaxSize() else Modifier.fillMaxHeight().widthIn(max = Dimens.contentMaxWidth)) { content(pad) }
    }
}

/**
 * Tells the floating play button about scrolling: down through the list hides it, up brings it back at once, and a
 * list too short to scroll never hides it. Moves under [slopPx] in one direction are ignored (finger wobble).
 */
class FabScroll(private val slopPx: Float) : NestedScrollConnection {
    var visible by mutableStateOf(true)
        private set
    private var run = 0f

    /** A new list (another tab, filter or folder) starts with the button shown. */
    fun reset() { visible = true; run = 0f }

    /** [dy] is what the list really moved: negative = further down the list. Pure, unit-tested. */
    fun moved(dy: Float) {
        if (dy == 0f) return
        run = if (run != 0f && (run > 0f) != (dy > 0f)) dy else run + dy
        if (run <= -slopPx) {
            visible = false
        } else if (run >= slopPx) {
            visible = true
        }
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        moved(consumed.y)
        if (consumed.y == 0f && available.y > 0f) reset() // pulled at the very top
        return Offset.Zero
    }
}

@Composable
fun rememberFabScroll(): FabScroll {
    val slop = with(LocalDensity.current) { LocalSpacing.current.m.toPx() }
    return remember(slop) { FabScroll(slop) }
}

/** Scaffold for inner screens: back arrow, title (+ subtitle), actions; no bottom bar. Medium flexible app bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InnerScaffold(
    title: String, actions: @Composable RowScope.() -> Unit = {}, fab: @Composable () -> Unit = {},
    onBack: (() -> Unit)? = null, subtitle: String? = null, large: Boolean = false, fabScroll: FabScroll? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val nav = LocalNav.current
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            val t: @Composable () -> Unit = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            // "12 videos · 1.8 GB" under a folder's name
            val sub: (@Composable () -> Unit)? = subtitle?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("page_total")) } }
            val navIcon: @Composable () -> Unit = {
                IconButton(onClick = { onBack?.invoke() ?: nav.popBackStack() }, modifier = Modifier.testTag("back")) { Icon(Sym.ArrowBack, stringResource(R.string.back)) }
            }
            val colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.background)
            if (large) {
                LargeFlexibleTopAppBar(title = t, subtitle = sub, navigationIcon = navIcon, actions = actions, colors = colors, scrollBehavior = scroll)
            } else {
                MediumFlexibleTopAppBar(title = t, subtitle = sub, navigationIcon = navIcon, actions = actions, colors = colors, scrollBehavior = scroll)
            }
        },
        floatingActionButton = fab,
        snackbarHost = { SwipeSnackbarHost(LocalSnack.current.host) },
        containerColor = MaterialTheme.colorScheme.background,
        content = { pad -> PageBox(pad, fabScroll, content = content) },
    )
}

/**
 * MX-style "play last video" button, bottom right: a plain circle in the selected pill's colours (Sushant, Dec 2026).
 * One tap resumes the last video where it stopped; a long press says which one. Hidden until something has been
 * played, when switched off in Settings, and while the list scrolls down. It grows in and out softly (FabMotion);
 * a change of direction halfway carries on from the current size.
 */
@OptIn(ExperimentalFoundationApi::class)
@UnstableApi
@Composable
fun ResumeFab(vm: MainVm, scroll: FabScroll) {
    val last by vm.lastPlayed.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    if (!s.floatingPlay) return
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    var tip by remember { mutableStateOf(false) }
    val item = last
    val label = item?.let { stringResource(R.string.resume_x, it.title) }.orEmpty()
    AnimatedVisibility(
        item != null && scroll.visible,
        enter = scaleIn(FabMotion.enter(), initialScale = FabMotion.FROM_SCALE) + fadeIn(FabMotion.enter()),
        exit = scaleOut(FabMotion.exit(), targetScale = FabMotion.FROM_SCALE) + fadeOut(FabMotion.exit()),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (tip && item != null) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.inverseOnSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = Dimens.bodyMaxWidth).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.inverseSurface).padding(horizontal = sp.m, vertical = sp.s).testTag("resume_tip"))
                Spacer(Modifier.width(sp.m))
                LaunchedEffect(tip) { kotlinx.coroutines.delay(2500); tip = false }
            }
            Box(
                Modifier.size(Dimens.resumeFab).graphicsLayer { shadowElevation = sp.s.toPx(); shape = CircleShape; clip = true }
                    .background(MaterialTheme.colorScheme.primary)
                    .combinedClickable(onClick = { if (item != null) vm.resumeLast(ctx) }, onLongClick = { haptics.longPress(); tip = true })
                    .semantics { contentDescription = label }.testTag("resume_fab"),
                contentAlignment = Alignment.Center,
            ) { Icon(Sym.PlayArrowFilled, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(Dimens.resumeIcon)) }
        }
    }
}
