@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.splitone.ui

import android.content.ActivityNotFoundException
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import com.sushant.splitone.BuildConfig
import com.sushant.splitone.R
import com.sushant.splitone.data.Part
import com.sushant.splitone.data.SplitWithParts
import com.sushant.splitone.ui.components.AllPostedDialog
import com.sushant.splitone.ui.components.AskPostSheet
import com.sushant.splitone.ui.components.TargetPickerSheet
import com.sushant.splitone.ui.screens.AboutScreen
import com.sushant.splitone.ui.screens.DiagnosticsScreen
import com.sushant.splitone.ui.screens.HomeScreen
import com.sushant.splitone.ui.screens.NewSplitScreen
import com.sushant.splitone.ui.screens.PreviewScreen
import com.sushant.splitone.ui.screens.SettingsScreen
import com.sushant.splitone.ui.screens.SetupScreen
import com.sushant.splitone.ui.screens.SplitDetailScreen
import com.sushant.splitone.ui.screens.SplittingScreen
import com.sushant.splitone.ui.theme.AppNavTransitions
import com.sushant.splitone.ui.theme.Dimens
import com.sushant.splitone.ui.theme.rememberReducedMotion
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

/** Hands parts to WhatsApp (or the chosen app). On return the "Did it post?" sheet asks. */
val LocalPoster = staticCompositionLocalOf<(SplitWithParts, List<Part>, Int?) -> Unit> { { _, _, _ -> } }

/** Routes another app or a notification may open (the launcher activity is exported). */
val SAFE_ROUTE = Regex("^(home|settings|about|diagnostics|new|split/\\d+|splitting/\\d+)$")

fun NavHostController.go(route: String) = navigate(route) { launchSingleTop = !route.contains('/') && !route.contains('?') }

/** Notifications and deep links: the screen on top of Home, nothing else stacked. */
fun NavHostController.root(route: String) {
    popBackStack("home", inclusive = false)
    if (route != "home") navigate(route) { launchSingleTop = true }
}

/** Window width in dp (the app's own window: split screen and desktop windows count, not the whole display). */
@Composable
fun windowWidthDp(): Int = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp().value.toInt() }

@Composable
fun isExpanded(): Boolean = windowWidthDp() >= Dimens.expandedWidth

@Composable
fun AppRoot(vm: AppVm, pendingRoute: String?, onRouteConsumed: () -> Unit) {
    val nav = rememberNavController()
    val host = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val snack = remember { Snack(host, scope) }
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    // saveable: after a configuration change (rotation, font size) the restored back stack must match the graph
    val start = rememberSaveable { if (s.setupDone) "home" else "setup" }
    val back by nav.currentBackStackEntryAsState()
    val route = back?.destination?.route?.substringBefore('?')?.substringBefore('/')
    val noApp = stringResource(R.string.post_no_app)

    DisposableEffect(nav) {
        // a message belongs to the screen it was shown on; never let it cover the next screen
        val l = androidx.navigation.NavController.OnDestinationChangedListener { _, _, _ -> host.currentSnackbarData?.dismiss() }
        nav.addOnDestinationChangedListener(l)
        onDispose { nav.removeOnDestinationChangedListener(l) }
    }
    // back from WhatsApp: ask whether the part posted
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        var stopped = false
        val o = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_STOP) stopped = true
            if (e == Lifecycle.Event.ON_RESUME && stopped) { stopped = false; vm.returnedFromShare() }
        }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o) }
    }
    LaunchedEffect(s.setupDone, back) {
        if (s.setupDone && route == "setup") nav.navigate("home") { popUpTo("setup") { inclusive = true } }
    }
    LaunchedEffect(pendingRoute, back) {
        val r = pendingRoute ?: return@LaunchedEffect
        if (back == null) return@LaunchedEffect
        if (!s.setupDone) return@LaunchedEffect // shared in during the guide: opens once the guide is done
        onRouteConsumed()
        if (!SAFE_ROUTE.matches(r)) return@LaunchedEffect
        if (r == "new") nav.go("new") else nav.root(r)
    }

    val poster: (SplitWithParts, List<Part>, Int?) -> Unit = remember(vm) {
        { sp, parts, batch ->
            val i = vm.postIntent(sp, parts, batch)
            if (i != null && android.app.ActivityManager.isUserAMonkey()) {
                // automated crash crawls reject other apps' screens, which left the window without focus (ANR); real users never hit this
                vm.launchFailed()
            } else if (i != null) {
                try { ctx.startActivity(i) } catch (e: ActivityNotFoundException) { vm.launchFailed(); snack.show(noApp) }
            }
        }
    }

    CompositionLocalProvider(LocalSnack provides snack, LocalNav provides nav, LocalPoster provides poster) {
        // debug builds expose test tags to UI Automator so e2e scripts can tap real elements
        Scaffold(
            modifier = Modifier.fillMaxSize().semantics { testTagsAsResourceId = BuildConfig.DEBUG },
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(host, Modifier.navigationBarsPadding().padding(bottom = if (route == "home") Dimens.fabLift else Dimens.zero)) },
            contentWindowInsets = WindowInsets(0),
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize().imePadding()) { Graph(nav, vm, start) }
        }
        val ask by vm.ask.collectAsStateWithLifecycle()
        ask?.let { a -> AskPostSheet(a, onAnswer = { vm.answerPosted(it) }) }
        val sheet by vm.targetSheet.collectAsStateWithLifecycle()
        sheet?.takeIf { it.splitId != NEW_SPLIT }?.let { t -> TargetPickerSheet(vm, t) }
        val done by vm.allPosted.collectAsStateWithLifecycle()
        done?.let { id -> AllPostedDialog(vm, id, onDeleted = { if (route != "home") nav.root("home") }) }
    }
}

@Composable
private fun Graph(nav: NavHostController, vm: AppVm, start: String) {
    val reduced = rememberReducedMotion()
    val enter = if (reduced) AppNavTransitions.enterNone else AppNavTransitions.enter
    val exit = if (reduced) AppNavTransitions.exitNone else AppNavTransitions.exit
    val id = listOf(navArgument("id") { type = NavType.LongType })
    // motion tier 1: one overlapping fade for every move (opening screens, back button, back swipe)
    NavHost(
        nav, startDestination = start,
        enterTransition = enter, exitTransition = exit, popEnterTransition = enter, popExitTransition = exit,
        // a held back swipe uses the same fade; navigation 2.10 otherwise shrinks/zooms the page on predictive back
        predictivePopEnterTransition = { enter(this) }, predictivePopExitTransition = { exit(this) },
    ) {
        page("setup", full = true) { SetupScreen(vm) }
        page("home", full = true) { HomeScreen(vm) }
        page("new") { NewSplitScreen(vm) }
        page("splitting/{id}", id) { e -> SplittingScreen(vm, e.arguments?.getLong("id") ?: 0) }
        page("split/{id}", id) { e -> SplitDetailScreen(vm, e.arguments?.getLong("id") ?: 0) }
        page("preview/{id}/{n}", id + navArgument("n") { type = NavType.IntType }, full = true) { e ->
            PreviewScreen(vm, e.arguments?.getLong("id") ?: 0, e.arguments?.getInt("n") ?: 1)
        }
        page("source", full = true) { PreviewScreen(vm, NEW_SPLIT, 1) }
        page("settings") { SettingsScreen(vm) }
        page("about") { AboutScreen() }
        page("diagnostics") { DiagnosticsScreen(vm) }
    }
}

/** A screen in the graph: keeps clear of the gesture bar and, on wide windows, is centred at the content max
 *  width (forms never stretch). [full] screens (Home list-detail, the player, the guide) use the whole window. */
private fun NavGraphBuilder.page(
    route: String,
    arguments: List<androidx.navigation.NamedNavArgument> = emptyList(),
    full: Boolean = false,
    content: @Composable (NavBackStackEntry) -> Unit,
) = composable(route, arguments) { entry ->
    val wide = isExpanded()
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier.fillMaxHeight()
                .then(if (full) Modifier.fillMaxWidth() else Modifier.navigationBarsPadding())
                .then(if (wide && !full) Modifier.widthIn(max = Dimens.contentMaxWidth) else Modifier.fillMaxWidth()),
        ) { content(entry) }
    }
}
