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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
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
val SAFE_ROUTE = Regex("^(home|courses|network|playlists|recent|settings|about|private|search)$")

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
        if (SAFE_ROUTE.matches(r)) runCatching { nav.navigate(r) { launchSingleTop = true } }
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
            composable("courses") { CoursesScreen(vm) }
            composable("network") { NetworkScreen(vm) }
            composable("playlists") { PlaylistsScreen(vm) }
            composable("recent") { RecentTabScreen(vm) }
            composable("settings") { SettingsScreen(vm) }
            composable("custom/{id}", listOf(navArgument("id") { type = NavType.LongType })) { CustomTabScreen(vm, it.arguments?.getLong("id") ?: 0) }
            composable("folder/{path}") { FolderScreen(vm, Uri.decode(it.arguments?.getString("path").orEmpty())) }
            composable("search?folder={folder}", listOf(navArgument("folder") { type = NavType.StringType; defaultValue = "" })) {
                SearchScreen(vm, Uri.decode(it.arguments?.getString("folder").orEmpty()))
            }
            composable("playlist/{id}", listOf(navArgument("id") { type = NavType.LongType })) { PlaylistScreen(vm, it.arguments?.getLong("id") ?: 0) }
            composable("addserver?id={id}", listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L })) { AddServerScreen(vm, it.arguments?.getLong("id") ?: 0) }
            composable("smb/{id}?path={path}", listOf(navArgument("id") { type = NavType.LongType }, navArgument("path") { type = NavType.StringType; defaultValue = "" })) {
                SmbBrowseScreen(vm, it.arguments?.getLong("id") ?: 0, Uri.decode(it.arguments?.getString("path").orEmpty()))
            }
            composable("private") { PrivateGate(vm, asTab = false) }
            composable("tabs") { CustomizeTabsScreen(vm) }
            composable("tabedit?id={id}&add={add}", listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L }, navArgument("add") { type = NavType.StringType; defaultValue = "" })) {
                EditTabScreen(vm, it.arguments?.getLong("id") ?: 0, Uri.decode(it.arguments?.getString("add").orEmpty()))
            }
            composable("diagnostics") { DiagnosticsScreen(vm) }
            composable("about") { AboutScreen() }
            composable("subtitles") { SubtitleStyleScreen(vm) }
            composable("sound") { SoundScreen(vm) }
            composable("gestures") { GesturesScreen(vm) }
            composable("hidden") { HiddenFoldersScreen(vm) }
        }
    }
}

/** Width classes: compact phones use a bottom bar; ≥ 600 dp wide and ≥ 480 dp tall use a navigation rail. */
@Composable
fun isWide(): Boolean = windowDp().let { (w, h) -> w >= Dimens.railMinWidth && h >= Dimens.railMinHeight }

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

/** The one Settings entry on phones: a gear at the top right of each tab page (designer §43.5 #13). On wide windows
 *  Settings is the last rail item instead, so the gear is not drawn (never the same action twice). */
@Composable
fun GearButton() {
    if (isWide()) return
    val nav = LocalNav.current
    IconButton(onClick = { nav.go("settings") }, modifier = Modifier.testTag("open_settings")) { Icon(Sym.Settings, stringResource(R.string.settings)) }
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

/** Content insets next to a rail: the rail already takes the start edge, so the page must not add it again. */
@Composable
private fun pageInsets(wide: Boolean): WindowInsets =
    if (wide) ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Vertical + WindowInsetsSides.End) else ScaffoldDefaults.contentWindowInsets

/**
 * Scaffold for top-level pages. Phones: Material 3 Expressive short navigation bar (Library, Courses, Network,
 * Playlists or his own tabs). Wide windows: a wide navigation rail with Settings pinned at the bottom.
 * Each page draws its own bar so nothing jumps during back.
 */
@UnstableApi
@Composable
fun TabScaffold(
    vm: MainVm, route: String,
    topBar: @Composable () -> Unit = {},
    fab: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val nav = LocalNav.current
    val tabs by vm.navTabs.collectAsStateWithLifecycle()
    val vp = LocalVp.current
    val sp = LocalSpacing.current
    val wide = isWide()
    val haptics = rememberHaptics()
    fun go(r: String) {
        if (r == route) return
        haptics.tick()
        if (r == "home") { if (!nav.popBackStack("home", inclusive = false)) nav.navigate("home") { launchSingleTop = true }; return }
        nav.navigate(r) { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true }
    }

    @Composable fun itemColors(t: NavTab): NavigationItemColors {
        val base = ShortNavigationBarItemDefaults.colors()
        return if (t.color >= 0) {
            val (bg, fg) = vp.cat[t.color % vp.cat.size]
            base.copy(selectedIndicatorColor = bg, selectedIconColor = fg)
        } else {
            base
        }
    }

    Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        if (wide) {
            WideNavigationRail(
                colors = WideNavigationRailDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                arrangement = Arrangement.SpaceBetween,
                contentPadding = PaddingValues(vertical = sp.xl),
                modifier = Modifier.fillMaxHeight().testTag("rail"),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(sp.xs)) {
                    tabs.forEach { t ->
                        val on = t.route == route
                        WideNavigationRailItem(
                            selected = on, onClick = { go(t.route) }, railExpanded = false,
                            icon = { Icon(if (on) t.selectedIcon else t.icon, null) }, label = { FitText(t.label, Modifier.widthIn(max = Dimens.railLabelMax)) },
                            colors = itemColors(t), modifier = Modifier.testTag("nav:${t.key}"),
                        )
                    }
                }
                val s = BuiltIn.settings
                WideNavigationRailItem(
                    selected = route == s.route, onClick = { go(s.route) }, railExpanded = false,
                    icon = { Icon(if (route == s.route) s.selectedIcon else s.icon, null) }, label = { FitText(stringResource(R.string.settings), Modifier.widthIn(max = Dimens.railLabelMax)) },
                    modifier = Modifier.testTag("nav:settings"),
                )
            }
        }
        Scaffold(
            modifier = Modifier.weight(1f),
            topBar = topBar,
            floatingActionButton = fab,
            snackbarHost = { SwipeSnackbarHost(LocalSnack.current.host) },
            bottomBar = {
                if (!wide) {
                    // the bar gives labels unbounded width, so each label is capped at its share of the window
                    // (otherwise large fonts run the labels into each other instead of shrinking them)
                    val labelMax = (windowDp().first.dp / tabs.size.coerceAtLeast(1)) - sp.s
                    ShortNavigationBar(modifier = Modifier.testTag("navbar")) {
                        tabs.forEach { t ->
                            val on = t.route == route
                            ShortNavigationBarItem(
                                selected = on, onClick = { go(t.route) },
                                icon = { Icon(if (on) t.selectedIcon else t.icon, null) },
                                label = { FitText(t.label, Modifier.widthIn(max = labelMax), style = MaterialTheme.typography.labelMedium) },
                                colors = itemColors(t), modifier = Modifier.testTag("nav:${t.key}"),
                            )
                        }
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = pageInsets(wide),
            content = { pad ->
                // on wide windows the content is capped at the max width and centred
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.fillMaxHeight().widthIn(max = Dimens.contentMaxWidth)) { content(pad) }
                }
            },
        )
    }
}

/** Scaffold for inner screens: back arrow, title (+ subtitle), actions; no bottom bar. Medium flexible app bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InnerScaffold(
    title: String, actions: @Composable RowScope.() -> Unit = {}, fab: @Composable () -> Unit = {},
    onBack: (() -> Unit)? = null, bottomBar: @Composable () -> Unit = {}, subtitle: String? = null, large: Boolean = false,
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
            val colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer)
            if (large) {
                LargeFlexibleTopAppBar(title = t, subtitle = sub, navigationIcon = navIcon, actions = actions, colors = colors, scrollBehavior = scroll)
            } else {
                MediumFlexibleTopAppBar(title = t, subtitle = sub, navigationIcon = navIcon, actions = actions, colors = colors, scrollBehavior = scroll)
            }
        },
        floatingActionButton = fab,
        bottomBar = bottomBar,
        snackbarHost = { SwipeSnackbarHost(LocalSnack.current.host) },
        containerColor = MaterialTheme.colorScheme.background,
        content = { pad ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.fillMaxHeight().widthIn(max = Dimens.contentMaxWidth)) { content(pad) }
            }
        },
    )
}

/** Big title bar for tab pages (Large flexible app bar); the gear sits last on phones. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabTopBar(title: String, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    LargeFlexibleTopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        subtitle = subtitle?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("page_total")) } },
        actions = { actions(); GearButton() },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}

/**
 * MX-style "play last video" button, bottom right: the one decorative shape in the app (a 9-sided cookie).
 * One tap resumes the last video where it stopped; a long press says which one. Hidden until something has been
 * played, and on course folders (their Continue button does the same job). It grows in softly (FabMotion).
 */
@OptIn(ExperimentalFoundationApi::class)
@UnstableApi
@Composable
fun ResumeFab(vm: MainVm, visible: Boolean = true) {
    val last by vm.lastPlayed.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    var tip by remember { mutableStateOf(false) }
    val item = last
    val label = item?.let { stringResource(R.string.resume_x, it.title) }.orEmpty()
    val want = item != null && visible
    // hysteresis: a condition that flips back within FabMotion.SETTLE_MS never starts an animation
    var shown by remember { mutableStateOf(want) }
    LaunchedEffect(want) { if (want != shown) { kotlinx.coroutines.delay(if (shown) FabMotion.SETTLE_MS else 0L); shown = want } }
    val cookie = MaterialShapes.Cookie9Sided.toShape()
    val bg = MaterialTheme.colorScheme.primaryContainer
    val fg = MaterialTheme.colorScheme.onPrimaryContainer
    AnimatedVisibility(
        shown,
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
            // The shadow is cast by a plain circle under the cookie (inside the same animated layer, so it scales and
            // fades with it), never by the cookie itself: a shadow on a concave shape is re-tessellated every frame,
            // and while the window scales (back swipe) that froze the app.
            Box(Modifier.size(Dimens.resumeFab), contentAlignment = Alignment.Center) {
                Box(Modifier.matchParentSize().padding(sp.xs).graphicsLayer { shadowElevation = sp.s.toPx(); shape = CircleShape }.background(bg, CircleShape))
                Box(
                    Modifier.matchParentSize().clip(cookie).background(bg)
                        .combinedClickable(onClick = { if (item != null) vm.resumeLast(ctx) }, onLongClick = { haptics.longPress(); tip = true })
                        .semantics { contentDescription = label }.testTag("resume_fab"),
                    contentAlignment = Alignment.Center,
                ) { Icon(Sym.PlayArrowFilled, null, tint = fg, modifier = Modifier.size(Dimens.iconLarge)) }
            }
        }
    }
}
