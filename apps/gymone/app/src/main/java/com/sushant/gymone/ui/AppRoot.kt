@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.gymone.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sushant.gymone.BuildConfig
import com.sushant.gymone.R
import com.sushant.gymone.ui.components.FitText
import com.sushant.gymone.ui.screens.AboutScreen
import com.sushant.gymone.ui.screens.BackupScreen
import com.sushant.gymone.ui.screens.CalendarScreen
import com.sushant.gymone.ui.screens.DiagnosticsScreen
import com.sushant.gymone.ui.screens.EditWorkoutScreen
import com.sushant.gymone.ui.screens.ExerciseScreen
import com.sushant.gymone.ui.screens.ExercisesScreen
import com.sushant.gymone.ui.screens.FinishScreen
import com.sushant.gymone.ui.screens.FullModel
import com.sushant.gymone.ui.screens.PickScreen
import com.sushant.gymone.ui.screens.PlanScreen
import com.sushant.gymone.ui.screens.ProgressScreen
import com.sushant.gymone.ui.screens.SettingsScreen
import com.sushant.gymone.ui.screens.SetupScreen
import com.sushant.gymone.ui.screens.StrengthScreen
import com.sushant.gymone.ui.screens.TodayScreen
import com.sushant.gymone.ui.screens.WorkoutScreen
import com.sushant.gymone.ui.theme.AppNavTransitions
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.capped
import com.sushant.gymone.ui.theme.isDark
import com.sushant.gymone.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** One message at a time from the Scaffold's SnackbarHost (no Toasts in app UI). */
class Snack(private val host: SnackbarHostState, private val scope: CoroutineScope) {
    fun show(msg: String, action: String? = null, onAction: (() -> Unit)? = null) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            val r = host.showSnackbar(
                msg, actionLabel = action, withDismissAction = action == null,
                duration = if (action != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (r == SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }
}

val LocalSnack = staticCompositionLocalOf<Snack> { error("no snack") }
val LocalNav = staticCompositionLocalOf<NavHostController> { error("no nav") }

/** The bottom bar, drawn by each tab screen itself, so it moves with the screen during back and never jumps. */
val LocalTabBar = staticCompositionLocalOf<@Composable (String) -> Unit> { {} }

data class Tab(val route: String, val label: String, val icon: Int, val selectedIcon: Int)

val tabs = listOf(
    Tab("today", "Today", R.drawable.ic_today, R.drawable.ic_today_filled),
    Tab("plan", "Plan", R.drawable.ic_calendar_month, R.drawable.ic_calendar_month_filled),
    Tab("exercises", "Exercises", R.drawable.ic_exercise, R.drawable.ic_exercise_filled),
    Tab("progress", "Progress", R.drawable.ic_monitoring, R.drawable.ic_monitoring_filled),
)
private val TAB_ROUTES = tabs.map { it.route }.toSet()

/** Edge-to-edge screens without the rail; they keep clear of the gesture bar themselves. */
private val FULL_ROUTES = setOf("setup", "workout", "finish", "model")

/** Screens with a graphite top (or bottom) ask for white system bar icons; everything else follows the theme. */
class Bars {
    var status by mutableIntStateOf(0)
    var nav by mutableIntStateOf(0)
}
val LocalBars = staticCompositionLocalOf { Bars() }

@Composable
fun WhiteBarIcons(status: Boolean = true, nav: Boolean = false) {
    val bars = LocalBars.current
    DisposableEffect(status, nav) {
        if (status) bars.status++
        if (nav) bars.nav++
        onDispose {
            if (status) bars.status--
            if (nav) bars.nav--
        }
    }
}

/** Routes another app or a notification may open (the launcher activity is exported). */
// Diagnostics stays hidden: other apps can't open it through the launch extra (debug test builds only)
val SAFE_ROUTE = Regex("^(today|plan|exercises|progress|settings|about|backup|calendar|workout|finish|exercise/[a-z_]+|strength/[a-z_]+|pick/[1-7]|edit/[0-9]+)$")

fun NavHostController.go(route: String) = navigate(route) { launchSingleTop = !route.contains('/') && !route.contains('?') }

/** Bottom bar / rail: each tab keeps its own back stack. Home is the root, so going Home just pops back to it
 *  (restoring Home's saved state would bring the other tab's screens back). */
fun NavHostController.tab(route: String) {
    if (route == "today") {
        if (!popBackStack("today", inclusive = false)) navigate("today") { launchSingleTop = true }
        return
    }
    navigate(route) {
        popUpTo("today") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Notifications, shortcuts, deep links and re-tapping the active tab: that tab's top screen, nothing stacked on it. */
fun NavHostController.root(route: String) {
    popBackStack("today", inclusive = false)
    if (route != "today") navigate(route) { launchSingleTop = true }
}

/** Rail (window size class medium+) needs width and height for the destinations; otherwise the bottom bar. */
@Composable
fun railShown(): Boolean {
    val c = LocalConfiguration.current
    return c.screenWidthDp >= Dimens.railMinWidth && c.screenHeightDp >= Dimens.railMinHeight
}

@Composable
fun AppRoot(vm: AppVm, pendingRoute: String?, onRouteConsumed: () -> Unit) {
    val nav = rememberNavController()
    val host = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val snack = remember { Snack(host, scope) }
    val s by vm.settings.collectAsStateWithLifecycle()
    // saveable: after a configuration change (rotation, font size) the restored back stack must match the graph
    val start = rememberSaveable { if (s.setupDone) "today" else "setup" }
    val rail = railShown()
    val back by nav.currentBackStackEntryAsState()
    val route = back?.destination?.route?.substringBefore('?')?.substringBefore('/')
    val onTab = route in TAB_ROUTES

    DisposableEffect(nav) {
        // a message belongs to the screen it was shown on; never let it cover the next screen
        val l = androidx.navigation.NavController.OnDestinationChangedListener { _, _, _ -> host.currentSnackbarData?.dismiss() }
        nav.addOnDestinationChangedListener(l)
        onDispose { nav.removeOnDestinationChangedListener(l) }
    }
    LaunchedEffect(s.setupDone, back) {
        if (s.setupDone && route == "setup") nav.navigate("today") { popUpTo("setup") { inclusive = true } }
    }
    LaunchedEffect(pendingRoute, back) {
        val r = pendingRoute ?: return@LaunchedEffect
        if (back == null) return@LaunchedEffect
        onRouteConsumed()
        if (!s.setupDone || !(SAFE_ROUTE.matches(r) || (BuildConfig.DEBUG && r == "diagnostics"))) return@LaunchedEffect
        if (r in TAB_ROUTES) nav.root(r) else nav.go(r)
    }

    val bars = remember { Bars() }
    val dark = isDark(s.theme)
    val window = LocalActivity.current?.window
    val view = LocalView.current
    val lightStatus = !dark && bars.status == 0
    val lightNav = !dark && bars.nav == 0
    SideEffect {
        if (window != null) {
            WindowCompat.getInsetsController(window, view).let { it.isAppearanceLightStatusBars = lightStatus; it.isAppearanceLightNavigationBars = lightNav }
        }
    }

    CompositionLocalProvider(LocalSnack provides snack, LocalNav provides nav, LocalBars provides bars) {
        // debug builds expose test tags to UI Automator so e2e scripts can tap real elements
        Row(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                .semantics { testTagsAsResourceId = BuildConfig.DEBUG },
        ) {
            if (rail && route != null && route.substringBefore('/') !in FULL_ROUTES) {
                // M3 Expressive collapsed wide navigation rail (the old rail is superseded)
                WideNavigationRail(modifier = Modifier.testTag("nav_rail")) {
                    tabs.forEach { t ->
                        WideNavigationRailItem(
                            railExpanded = false,
                            selected = route == t.route, onClick = { if (route == t.route) nav.root(t.route) else nav.tab(t.route) },
                            icon = { Icon(painterResource(if (route == t.route) t.selectedIcon else t.icon), null) },
                            label = { FitText(t.label, style = MaterialTheme.typography.labelSmall.capped()) },
                            modifier = Modifier.testTag("tab_${t.route}"),
                        )
                    }
                }
            }
            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = {
                    SnackbarHost(
                        host,
                        Modifier.navigationBarsPadding().padding(bottom = if (onTab && !rail) Dimens.bottomBarLift else Dimens.zero),
                    ) { data ->
                        // every snackbar can be swiped away left or right (his rule); swiping never runs its action
                        key(data) {
                            val state = rememberSwipeToDismissBoxState()
                            LaunchedEffect(state.currentValue) { if (state.currentValue != SwipeToDismissBoxValue.Settled) data.dismiss() }
                            SwipeToDismissBox(state, backgroundContent = {}, modifier = Modifier.testTag("snackbar")) { Snackbar(data) }
                        }
                    }
                },
                contentWindowInsets = WindowInsets(0),
            ) { pad ->
                val bar: @Composable (String) -> Unit = { me ->
                    // short navigation bar: the 80 dp navigation bar is deprecated in M3 Expressive
                    ShortNavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.testTag("bottom_nav")) {
                        tabs.forEach { t ->
                            ShortNavigationBarItem(
                                selected = me == t.route, onClick = { if (me == t.route) nav.root(t.route) else nav.tab(t.route) },
                                icon = { Icon(painterResource(if (me == t.route) t.selectedIcon else t.icon), null) },
                                label = { FitText(t.label, style = MaterialTheme.typography.labelSmall.capped()) },
                                modifier = Modifier.testTag("tab_${t.route}"),
                            )
                        }
                    }
                }
                CompositionLocalProvider(LocalTabBar provides bar) {
                    Box(Modifier.padding(pad).fillMaxSize().imePadding()) { Graph(nav, vm, start) }
                }
            }
        }
    }
}

@Composable
private fun Graph(nav: NavHostController, vm: AppVm, start: String) {
    val reduced = rememberReducedMotion()
    val enter = if (reduced) AppNavTransitions.enterNone else AppNavTransitions.enter
    val exit = if (reduced) AppNavTransitions.exitNone else AppNavTransitions.exit
    // motion tier 1: one overlapping fade for every move (tabs, opening screens, back button, back swipe)
    NavHost(
        nav, startDestination = start,
        enterTransition = enter, exitTransition = exit, popEnterTransition = enter, popExitTransition = exit,
        // a held back swipe uses the same fade; navigation 2.10 otherwise shrinks/zooms the page on predictive back
        predictivePopEnterTransition = { enter(this) }, predictivePopExitTransition = { exit(this) },
    ) {
        page("setup") { SetupScreen(vm) }
        page("today") { TodayScreen(vm) }
        page("plan") { PlanScreen(vm) }
        page("exercises") { ExercisesScreen(vm) }
        page("progress") { ProgressScreen(vm) }
        page("pick/{day}", listOf(navArgument("day") { type = NavType.IntType })) { e -> PickScreen(vm, e.arguments?.getInt("day") ?: 1) }
        page("exercise/{id}") { e -> ExerciseScreen(vm, e.arguments?.getString("id").orEmpty()) }
        page("model/{id}") { e -> FullModel(e.arguments?.getString("id").orEmpty()) { nav.popBackStack() } }
        page("workout") { WorkoutScreen(vm) }
        page("finish") { FinishScreen(vm) }
        page("strength/{id}") { e -> StrengthScreen(vm, e.arguments?.getString("id").orEmpty()) }
        page("calendar") { CalendarScreen(vm) }
        page("edit/{id}", listOf(navArgument("id") { type = NavType.LongType })) { e -> EditWorkoutScreen(vm, e.arguments?.getLong("id") ?: 0) }
        page("settings") { SettingsScreen(vm) }
        page("backup") { BackupScreen(vm) }
        page("about") { AboutScreen() }
        page("diagnostics") { DiagnosticsScreen(vm) }
    }
}

/** A screen in the graph. Tab screens draw the bottom bar themselves; other screens keep clear of the gesture bar
 *  and, on wide windows, are centred at the content max width (forms never stretch). */
private fun NavGraphBuilder.page(
    route: String,
    arguments: List<androidx.navigation.NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) = composable(route, arguments) { entry ->
    val me = route.substringBefore('?').substringBefore('/')
    val tab = me in TAB_ROUTES
    val rail = railShown()
    val wide = LocalConfiguration.current.screenWidthDp >= Dimens.expandedWidth
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
        if (me in FULL_ROUTES) {
            content(entry)
        } else if (tab && !rail) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) { content(entry) }
                LocalTabBar.current(me)
            }
        } else {
            Box(
                Modifier.fillMaxHeight().navigationBarsPadding()
                    .then(if (wide) Modifier.widthIn(max = Dimens.contentMaxWidth) else Modifier.fillMaxWidth()),
            ) { content(entry) }
        }
    }
}
