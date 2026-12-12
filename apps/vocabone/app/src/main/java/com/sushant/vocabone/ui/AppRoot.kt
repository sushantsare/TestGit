@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.vocabone.ui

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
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
import com.sushant.vocabone.BuildConfig
import com.sushant.vocabone.R
import com.sushant.vocabone.ui.components.FitText
import com.sushant.vocabone.ui.screens.AboutScreen
import com.sushant.vocabone.ui.screens.DiagnosticsScreen
import com.sushant.vocabone.ui.screens.EditWordScreen
import com.sushant.vocabone.ui.screens.FlashcardScreen
import com.sushant.vocabone.ui.screens.MistakesScreen
import com.sushant.vocabone.ui.screens.PracticeScreen
import com.sushant.vocabone.ui.screens.ProgressScreen
import com.sushant.vocabone.ui.screens.QuizScreen
import com.sushant.vocabone.ui.screens.QuizSetupScreen
import com.sushant.vocabone.ui.screens.SearchScreen
import com.sushant.vocabone.ui.screens.SettingsScreen
import com.sushant.vocabone.ui.screens.SetupScreen
import com.sushant.vocabone.ui.screens.WordDetailScreen
import com.sushant.vocabone.ui.screens.WordsScreen
import com.sushant.vocabone.ui.theme.AppNavTransitions
import com.sushant.vocabone.ui.theme.Dimens
import com.sushant.vocabone.ui.theme.rememberReducedMotion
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

data class Tab(val route: String, val label: Int, val icon: Int, val selectedIcon: Int)

/** Bottom bar / rail order is fixed: Words · Practice · Progress · Settings. */
val tabs = listOf(
    Tab("home", R.string.nav_words, R.drawable.ic_dictionary, R.drawable.ic_dictionary_filled),
    Tab("practice", R.string.nav_practice, R.drawable.ic_quiz, R.drawable.ic_quiz_filled),
    Tab("progress", R.string.nav_progress, R.drawable.ic_insights, R.drawable.ic_insights_filled),
    Tab("settings", R.string.nav_settings, R.drawable.ic_settings, R.drawable.ic_settings_filled),
)
private val TAB_ROUTES = tabs.map { it.route }.toSet()

/** Routes another app or a notification may open (the launcher activity is exported). */
// Diagnostics stays hidden: other apps can't open it through the launch extra (debug test builds only)
val SAFE_ROUTE = Regex("^(home|practice|progress|settings|about|mistakes|search|flash|edit\\?id=0&word=[^&]{0,240})$")

fun NavHostController.go(route: String) = navigate(route) { launchSingleTop = !route.contains('/') && !route.contains('?') }

/** Bottom bar / rail: each tab keeps its own back stack. Home is the root, so going Home just pops back to it
 *  (restoring Home's saved state would bring the other tab's screens back). */
fun NavHostController.tab(route: String) {
    if (route == "home") {
        if (!popBackStack("home", inclusive = false)) navigate("home") { launchSingleTop = true }
        return
    }
    navigate(route) {
        popUpTo("home") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Notifications, shortcuts, deep links and re-tapping the active tab: that tab's top screen, nothing stacked on it. */
fun NavHostController.root(route: String) {
    popBackStack("home", inclusive = false)
    if (route != "home") navigate(route) { launchSingleTop = true }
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
    val start = rememberSaveable { if (s.setupDone) "home" else "setup" }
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
        if (s.setupDone && route == "setup") nav.navigate("home") { popUpTo("setup") { inclusive = true } }
    }
    LaunchedEffect(pendingRoute, back) {
        val r = pendingRoute ?: return@LaunchedEffect
        if (back == null) return@LaunchedEffect
        onRouteConsumed()
        if (!s.setupDone || !(SAFE_ROUTE.matches(r) || (BuildConfig.DEBUG && r == "diagnostics"))) return@LaunchedEffect
        if (r in TAB_ROUTES) nav.root(r) else nav.go(r)
    }

    CompositionLocalProvider(LocalSnack provides snack, LocalNav provides nav) {
        // debug builds expose test tags to UI Automator so e2e scripts can tap real elements
        Row(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                .semantics { testTagsAsResourceId = BuildConfig.DEBUG },
        ) {
            if (rail && route != null && route != "setup") {
                // M3 Expressive collapsed wide navigation rail (the old rail is superseded)
                WideNavigationRail(modifier = Modifier.testTag("nav_rail")) {
                    tabs.forEach { t ->
                        WideNavigationRailItem(
                            railExpanded = false,
                            selected = route == t.route, onClick = { if (route == t.route) nav.root(t.route) else nav.tab(t.route) },
                            icon = { Icon(painterResource(if (route == t.route) t.selectedIcon else t.icon), null) },
                            label = { FitText(stringResource(t.label)) },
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
                        Modifier.navigationBarsPadding().padding(bottom = if (!onTab) {
                            Dimens.zero
                        } else if (rail) {
                            Dimens.railFabLift
                        } else {
                            Dimens.bottomBarLift
                        }),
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
                    ShortNavigationBar(modifier = Modifier.testTag("bottom_nav")) {
                        tabs.forEach { t ->
                            ShortNavigationBarItem(
                                selected = me == t.route, onClick = { if (me == t.route) nav.root(t.route) else nav.tab(t.route) },
                                icon = { Icon(painterResource(if (me == t.route) t.selectedIcon else t.icon), null) },
                                label = { FitText(stringResource(t.label)) },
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
        page("home") { WordsScreen(vm) }
        page("search") { SearchScreen() }
        page("word/{id}", listOf(navArgument("id") { type = NavType.LongType })) { e -> WordDetailScreen(e.arguments?.getLong("id") ?: 0L) }
        page(
            "edit?id={id}&word={word}",
            listOf(navArgument("id") {
                type = NavType.LongType
                defaultValue = 0L
            }, navArgument("word") {
                type = NavType.StringType
                defaultValue = ""
            }),
        ) { EditWordScreen(vm) }
        page("practice") { PracticeScreen(vm) }
        page("setup_quiz?exam={exam}", listOf(navArgument("exam") {
            type = NavType.BoolType
            defaultValue = false
        })) { e ->
            QuizSetupScreen(vm, exam = e.arguments?.getBoolean("exam") ?: false)
        }
        page("quiz?mode={mode}", listOf(navArgument("mode") {
            type = NavType.StringType
            defaultValue = "quick"
        })) { QuizScreen(vm) }
        page("flash") { FlashcardScreen() }
        page("mistakes") { MistakesScreen(vm) }
        page("progress") { ProgressScreen(vm) }
        page("settings") { SettingsScreen(vm) }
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
        if (tab && !rail) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) { content(entry) }
                LocalTabBar.current(me)
            }
        } else {
            Box(
                Modifier.fillMaxHeight().navigationBarsPadding()
                    // Words uses the full width on expanded windows for its list-detail layout
                    .then(if (wide && me != "home") Modifier.widthIn(max = Dimens.contentMaxWidth) else Modifier.fillMaxWidth()),
            ) { content(entry) }
        }
    }
}
