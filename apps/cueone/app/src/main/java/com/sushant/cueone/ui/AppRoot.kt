@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.cueone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sushant.cueone.BuildConfig
import com.sushant.cueone.camera.CamVm
import com.sushant.cueone.ui.components.ApplyBarIcons
import com.sushant.cueone.ui.screens.AboutScreen
import com.sushant.cueone.ui.screens.CameraScreen
import com.sushant.cueone.ui.screens.ColoursScreen
import com.sushant.cueone.ui.screens.DiagnosticsScreen
import com.sushant.cueone.ui.screens.EditScreen
import com.sushant.cueone.ui.screens.KeysScreen
import com.sushant.cueone.ui.screens.ScriptLookScreen
import com.sushant.cueone.ui.screens.ScriptsScreen
import com.sushant.cueone.ui.screens.SettingsScreen
import com.sushant.cueone.ui.screens.SetupScreen
import com.sushant.cueone.ui.screens.ThemeScreen
import com.sushant.cueone.ui.screens.VideoScreen
import com.sushant.cueone.ui.theme.AppNavTransitions
import com.sushant.cueone.ui.theme.Dimens
import com.sushant.cueone.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** One message at a time from the Scaffold's SnackbarHost (no Toasts in app UI). */
class Snack(private val host: SnackbarHostState, private val scope: CoroutineScope) {
    fun show(msg: String, action: String? = null, onAction: (() -> Unit)? = null) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            val r = host.showSnackbar(msg, action, withDismissAction = action == null, duration = if (action != null) SnackbarDuration.Long else SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }
}

val LocalSnack = staticCompositionLocalOf<Snack> { error("no snack") }
val LocalNav = staticCompositionLocalOf<NavHostController> { error("no nav") }

/** Routes a notification (or a test) may open; the launcher activity is exported, so anything else is ignored. */
val SAFE_ROUTE = Regex("^(home|settings|script|colours|keys|theme|about|diagnostics|video|(camera|edit)/\\d{1,18})$")

fun NavHostController.go(route: String) = navigate(route) { launchSingleTop = !route.contains('/') }

/** Opens [route] with only Home underneath. */
fun NavHostController.root(route: String) {
    if (route == "home") {
        popBackStack("home", inclusive = false)
    } else {
        navigate(route) {
            popUpTo("home")
            launchSingleTop = true
        }
    }
}

@Composable
fun AppRoot(vm: AppVm, cam: CamVm, pendingRoute: String?, onRouteConsumed: () -> Unit) {
    ApplyBarIcons()
    val nav = rememberNavController()
    val host = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val snack = remember { Snack(host, scope) }
    val s by vm.settings.collectAsStateWithLifecycle()
    // saveable: after a configuration change (rotation, font size) the restored back stack must match the graph
    val start = rememberSaveable { if (s.setupDone) "home" else "setup" }
    val back by nav.currentBackStackEntryAsState()
    val route = back?.destination?.route

    DisposableEffect(nav) {
        // a message belongs to the screen it was shown on; never let it cover the next screen
        val l = NavController.OnDestinationChangedListener { _, d, _ -> if (d.route != "home") host.currentSnackbarData?.dismiss() }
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
        if (!s.setupDone || !SAFE_ROUTE.matches(r)) return@LaunchedEffect
        nav.root(r)
    }

    CompositionLocalProvider(LocalSnack provides snack, LocalNav provides nav) {
        Scaffold(
            // debug builds expose test tags to UI Automator so e2e scripts can tap real elements
            modifier = Modifier.semantics { testTagsAsResourceId = BuildConfig.DEBUG },
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                // clear of the record button on the camera screen and of the + button on the list
                SnackbarHost(host, Modifier.navigationBarsPadding().padding(bottom = if (route == "home" || route?.startsWith("camera") == true) Dimens.barsH else Dimens.zero)) { data ->
                    // swiped away left or right (his rule for every app)
                    key(data) {
                        val state = rememberSwipeToDismissBoxState()
                        LaunchedEffect(state.currentValue) { if (state.currentValue != SwipeToDismissBoxValue.Settled) data.dismiss() }
                        SwipeToDismissBox(state, backgroundContent = {}, modifier = Modifier.testTag("snackbar")) { Snackbar(data) }
                    }
                }
            },
            contentWindowInsets = WindowInsets(0),
        ) { pad -> Box(Modifier.padding(pad).fillMaxSize()) { Graph(nav, vm, cam, start) } }
    }
}

@Composable
private fun Graph(nav: NavHostController, vm: AppVm, cam: CamVm, start: String) {
    val reduced = rememberReducedMotion()
    val enter = if (reduced) AppNavTransitions.enterNone else AppNavTransitions.enter
    val exit = if (reduced) AppNavTransitions.exitNone else AppNavTransitions.exit
    // motion tier 1: one overlapping fade for every move (opening screens, back button, back swipe)
    NavHost(
        nav, startDestination = start,
        enterTransition = enter, exitTransition = exit, popEnterTransition = enter, popExitTransition = exit,
        // a held back swipe uses the same fade; navigation 2.10 otherwise shrinks/zooms the page on predictive back
        predictivePopEnterTransition = { enter(this) }, predictivePopExitTransition = { exit(this) },
    ) {
        page("setup", full = true) { SetupScreen(vm) }
        page("home") { ScriptsScreen(vm) }
        page("edit/{id}", full = true, arguments = ID) { EditScreen(vm, it.id()) }
        page("camera/{id}", full = true, arguments = ID) { CameraScreen(vm, cam, it.id()) }
        page("video", full = true) { VideoScreen(cam) }
        page("settings") { SettingsScreen(vm, cam) }
        page("script") { ScriptLookScreen(vm) }
        page("colours") { ColoursScreen(vm) }
        page("keys") { KeysScreen(vm, cam) }
        page("theme") { ThemeScreen(vm) }
        page("about") { AboutScreen() }
        page("diagnostics") { DiagnosticsScreen(vm) }
    }
}

private val ID = listOf(navArgument("id") { type = NavType.LongType })
private fun NavBackStackEntry.id() = arguments?.getLong("id") ?: 0L

/** A screen in the graph. [full] screens place themselves around the system bars; the others are kept clear of the
 *  gesture bar, cutout and keyboard here and, unless [wide], centred at the content width on big windows. */
private fun NavGraphBuilder.page(
    route: String, full: Boolean = false, wide: Boolean = false,
    arguments: List<androidx.navigation.NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) = composable(route, arguments) { entry ->
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
        if (full) {
            content(entry)
        } else {
            Box(
                Modifier.fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).navigationBarsPadding().imePadding()
                    .then(if (wide) Modifier.fillMaxWidth() else Modifier.widthIn(max = Dimens.contentMaxWidth)),
            ) { content(entry) }
        }
    }
}
