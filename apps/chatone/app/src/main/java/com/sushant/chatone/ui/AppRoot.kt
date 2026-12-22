package com.sushant.chatone.ui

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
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
import com.sushant.chatone.BuildConfig
import com.sushant.chatone.R
import com.sushant.chatone.ui.components.FitText
import com.sushant.chatone.data.AccountState
import com.sushant.chatone.ui.screens.AboutScreen
import com.sushant.chatone.ui.screens.ChatInfoScreen
import com.sushant.chatone.ui.screens.ChatScreen
import com.sushant.chatone.ui.screens.ChatsScreen
import com.sushant.chatone.ui.screens.DiagnosticsScreen
import com.sushant.chatone.ui.screens.FindScreen
import com.sushant.chatone.ui.screens.JoinScreen
import com.sushant.chatone.ui.screens.MyQrScreen
import com.sushant.chatone.ui.screens.NewGroupScreen
import com.sushant.chatone.ui.screens.ProfileEditScreen
import com.sushant.chatone.ui.screens.ProfileSetupScreen
import com.sushant.chatone.ui.screens.RequestsScreen
import com.sushant.chatone.ui.screens.SettingsScreen
import com.sushant.chatone.ui.screens.SetupScreen
import com.sushant.chatone.ui.screens.SignInScreen
import com.sushant.chatone.ui.screens.StarredScreen
import com.sushant.chatone.ui.screens.UserScreen
import com.sushant.chatone.ui.theme.AppNavTransitions
import com.sushant.chatone.ui.theme.Dimens
import com.sushant.chatone.ui.theme.rememberReducedMotion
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

data class Tab(val route: String, val label: Int, val icon: ImageVector, val selectedIcon: ImageVector)

val tabs = listOf(
    Tab("chats", R.string.tab_chats, Icons.AutoMirrored.Outlined.Chat, Icons.AutoMirrored.Filled.Chat),
    Tab("starred", R.string.tab_starred, Icons.Outlined.StarOutline, Icons.Filled.Star),
    Tab("settings", R.string.tab_settings, Icons.Outlined.Settings, Icons.Filled.Settings),
)
private val TAB_ROUTES = tabs.map { it.route }.toSet()

/** Routes another app or a notification may open (the launcher activity is exported). */
val SAFE_ROUTE = Regex("^(chats|starred|settings|about|find|myqr|requests|archived|newgroup|profile|chat/[0-9a-f-]{36}|info/[0-9a-f-]{36}|user/[a-z0-9_.]{3,24}|join/[a-f0-9]{8,64})$")

fun NavHostController.go(route: String) = navigate(route) { launchSingleTop = !route.contains('/') && !route.contains('?') }

/** Bottom bar / rail: each tab keeps its own back stack. Chats is the root, so going to Chats just pops back to it. */
fun NavHostController.tab(route: String) {
    if (route == "chats") {
        if (!popBackStack("chats", inclusive = false)) navigate("chats") { launchSingleTop = true }
        return
    }
    navigate(route) {
        popUpTo("chats") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Notifications, shortcuts, deep links and re-tapping the active tab: that tab's top screen, nothing stacked on it. */
fun NavHostController.root(route: String) {
    popBackStack("chats", inclusive = false)
    if (route != "chats") navigate(route) { launchSingleTop = true }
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
    val account by vm.account.collectAsStateWithLifecycle()
    val elsewhere by vm.signedOutElsewhere.collectAsStateWithLifecycle()
    val start = "chats"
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
    val ready = s.setupDone && account is AccountState.Ready
    LaunchedEffect(pendingRoute, back, ready) {
        val r = pendingRoute ?: return@LaunchedEffect
        if (back == null || !ready) return@LaunchedEffect
        onRouteConsumed()
        if (!SAFE_ROUTE.matches(r)) return@LaunchedEffect
        if (r in TAB_ROUTES) nav.root(r) else nav.go(r)
    }

    if (elsewhere) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.signed_out_elsewhere_title)) },
            text = { Text(stringResource(R.string.signed_out_elsewhere_body)) },
            confirmButton = { TextButton(onClick = { vm.repo.ackSignedOutElsewhere() }) { Text(stringResource(R.string.ok)) } },
        )
    }

    CompositionLocalProvider(LocalSnack provides snack, LocalNav provides nav) {
        // debug builds expose test tags to UI Automator so e2e scripts can tap real elements
        Row(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                .semantics { testTagsAsResourceId = BuildConfig.DEBUG },
        ) {
            if (rail && ready && route != null) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    tabs.forEach { t ->
                        NavigationRailItem(
                            selected = route == t.route, onClick = { if (route == t.route) nav.root(t.route) else nav.tab(t.route) },
                            icon = { Icon(if (route == t.route) t.selectedIcon else t.icon, null) },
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
                        Modifier.navigationBarsPadding().padding(bottom = if (onTab && !rail) Dimens.bottomBarLift else Dimens.zero),
                    )
                },
                contentWindowInsets = WindowInsets(0),
            ) { pad ->
                val bar: @Composable (String) -> Unit = { me ->
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        tabs.forEach { t ->
                            NavigationBarItem(
                                selected = me == t.route, onClick = { if (me == t.route) nav.root(t.route) else nav.tab(t.route) },
                                icon = { Icon(if (me == t.route) t.selectedIcon else t.icon, null) },
                                label = { FitText(stringResource(t.label)) },
                                modifier = Modifier.testTag("tab_${t.route}"),
                            )
                        }
                    }
                }
                CompositionLocalProvider(LocalTabBar provides bar) {
                    Box(Modifier.padding(pad).fillMaxSize().imePadding()) {
                        val a = account
                        when {
                            !s.setupDone -> SetupScreen(vm)
                            a is AccountState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                            a is AccountState.SignedOut -> SignInScreen(vm)
                            a is AccountState.NeedsProfile -> ProfileSetupScreen(vm, a.email)
                            else -> Graph(nav, vm, start)
                        }
                    }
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
        page("chats") { ChatsScreen(vm) }
        page("starred") { StarredScreen() }
        page("settings") { SettingsScreen(vm) }
        page("archived") { ChatsScreen(vm, archived = true) }
        page("requests") { RequestsScreen(vm) }
        page("find") { FindScreen(vm) }
        page("myqr") { MyQrScreen(vm) }
        page("newgroup") { NewGroupScreen(vm) }
        page("profile") { ProfileEditScreen(vm) }
        page("chat/{id}") { e -> ChatScreen(vm, e.arguments?.getString("id").orEmpty()) }
        page("info/{id}") { e -> ChatInfoScreen(vm, e.arguments?.getString("id").orEmpty()) }
        page("user/{username}") { e -> UserScreen(vm, e.arguments?.getString("username").orEmpty()) }
        page("join/{code}") { e -> JoinScreen(vm, e.arguments?.getString("code").orEmpty()) }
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
                    .then(if (wide) Modifier.widthIn(max = Dimens.contentMaxWidth) else Modifier.fillMaxWidth()),
            ) { content(entry) }
        }
    }
}
