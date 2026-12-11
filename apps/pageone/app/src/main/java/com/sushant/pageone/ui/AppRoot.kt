@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.pageone.ui

import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sushant.pageone.Incoming
import com.sushant.pageone.MainActivity
import com.sushant.pageone.data.DocRef
import com.sushant.pageone.ui.components.Tab
import com.sushant.pageone.ui.reader.ReaderScreen
import com.sushant.pageone.ui.screens.*
import kotlinx.coroutines.launch

object Routes {
    const val SETUP = "setup"
    const val HOME = "home"
    const val RECENT = "recent"
    const val STARRED = "starred"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val DIAGNOSTICS = "diagnostics"
    const val DUPLICATES = "duplicates"
    fun folder(path: String) = "folder?path=${Uri.encode(path)}"
    fun merge(seed: String? = null) = "merge?seed=${Uri.encode(seed ?: "")}"
    fun split(uri: String? = null) = "split?uri=${Uri.encode(uri ?: "")}"
    fun compress(uri: String? = null) = "compress?uri=${Uri.encode(uri ?: "")}"
    fun organise(uri: String? = null) = "organise?uri=${Uri.encode(uri ?: "")}"
    const val SCAN = "scan"
    fun edit(ref: DocRef, page: Int) = "edit?uri=${Uri.encode(ref.uri)}&path=${Uri.encode(ref.path ?: "")}&name=${Uri.encode(ref.name)}&page=$page"
}

fun NavHostController.goTab(tab: Tab) {
    val route = when (tab) { Tab.HOME -> Routes.HOME; Tab.RECENT -> Routes.RECENT; Tab.STARRED -> Routes.STARRED }
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun AppRoot(vm: MainVm, activity: MainActivity) {
    val nav = rememberNavController()
    val s by vm.settings.collectAsState()
    val locked by vm.locked.collectAsState()
    val incoming by activity.incoming.collectAsState()
    val scope = rememberCoroutineScope()
    val start = remember { if (s.setupDone) Routes.HOME else Routes.SETUP }
    val entry by nav.currentBackStackEntryAsState()
    val inTabs = entry?.destination?.route in setOf(Routes.HOME, Routes.RECENT, Routes.STARRED)
    val inReader = entry?.destination?.route?.startsWith("reader") == true
    val inHome = entry?.destination?.route == Routes.HOME

    // PDFs from other apps and launcher shortcuts
    LaunchedEffect(incoming, s.setupDone, locked) {
        val inc = incoming ?: return@LaunchedEffect
        if (locked) return@LaunchedEffect
        activity.incoming.value = null
        when (inc) {
            is Incoming.Open -> nav.navigate(MainVm.readerRoute(inc.ref))
            Incoming.Search -> if (s.setupDone) nav.navigate(Routes.SEARCH)
            Incoming.Starred -> if (s.setupDone) nav.goTab(Tab.STARRED)
            Incoming.Continue -> scope.launch {
                val r = vm.lib.lastRecent()
                if (r != null) nav.navigate(MainVm.readerRoute(vm.lib.resolve(r.fingerprint, r.name, r.uri, r.path)))
                else vm.message("Nothing opened yet")
            }
        }
    }

    val reduced = com.sushant.pageone.ui.theme.rememberReducedMotion()
    val enter = if (reduced) com.sushant.pageone.ui.theme.AppNavTransitions.enterNone else com.sushant.pageone.ui.theme.AppNavTransitions.enter
    val exit = if (reduced) com.sushant.pageone.ui.theme.AppNavTransitions.exitNone else com.sushant.pageone.ui.theme.AppNavTransitions.exit
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).semantics { testTagsAsResourceId = true }) {
        NavHost(
            nav, startDestination = start,
            enterTransition = enter, exitTransition = exit, popEnterTransition = enter, popExitTransition = exit,
            // a held back swipe uses the same fade (otherwise navigation shrinks/zooms the page)
            predictivePopEnterTransition = { enter(this) }, predictivePopExitTransition = { exit(this) },
        ) {
            composable(Routes.SETUP) { SetupScreen(vm) { vm.update { it.copy(setupDone = true) }; nav.navigate(Routes.HOME) { popUpTo(Routes.SETUP) { inclusive = true } } } }
            composable(Routes.HOME) { HomeScreen(vm, nav) }
            composable(Routes.RECENT) { RecentScreen(vm, nav) }
            composable(Routes.STARRED) { StarredScreen(vm, nav) }
            composable("folder?path={path}", listOf(navArgument("path") { type = NavType.StringType; defaultValue = "" })) {
                FolderScreen(vm, nav, it.arguments?.getString("path").orEmpty())
            }
            composable(Routes.SEARCH) { SearchScreen(vm, nav) }
            composable(Routes.SETTINGS) { SettingsScreen(vm, nav) }
            composable(Routes.ABOUT) { AboutScreen(vm, nav) }
            composable(Routes.DIAGNOSTICS) { DiagnosticsScreen(vm, nav) }
            composable(Routes.DUPLICATES) { DuplicatesScreen(vm, nav) }
            composable("merge?seed={seed}", listOf(navArgument("seed") { type = NavType.StringType; defaultValue = "" })) {
                MergeScreen(vm, nav, it.arguments?.getString("seed").orEmpty())
            }
            composable("split?uri={uri}", listOf(navArgument("uri") { type = NavType.StringType; defaultValue = "" })) {
                SplitScreen(vm, nav, it.arguments?.getString("uri").orEmpty())
            }
            composable("edit?uri={uri}&path={path}&name={name}&page={page}", listOf("uri", "path", "name").map { k -> navArgument(k) { type = NavType.StringType; defaultValue = "" } } +
                listOf(navArgument("page") { type = NavType.IntType; defaultValue = 0 })) {
                val a = it.arguments
                com.sushant.pageone.ui.edit.EditScreen(vm, nav, DocRef(a?.getString("uri").orEmpty(), a?.getString("path")?.takeIf { p -> p.isNotEmpty() }, a?.getString("name").orEmpty()), a?.getInt("page") ?: 0)
            }
            composable("organise?uri={uri}", listOf(navArgument("uri") { type = NavType.StringType; defaultValue = "" })) {
                com.sushant.pageone.ui.screens.OrganiseScreen(vm, nav, it.arguments?.getString("uri").orEmpty())
            }
            composable("compress?uri={uri}", listOf(navArgument("uri") { type = NavType.StringType; defaultValue = "" })) {
                CompressScreen(vm, nav, it.arguments?.getString("uri").orEmpty())
            }
            composable(com.sushant.pageone.ui.reader.SideRoute.PATTERN, listOf("ua", "pa", "na", "ub", "pb", "nb").map { k -> navArgument(k) { type = NavType.StringType; defaultValue = "" } } +
                listOf("ga", "gb").map { k -> navArgument(k) { type = NavType.IntType; defaultValue = 0 } }) {
                val a = it.arguments
                fun ref(u: String, p: String, n: String) = DocRef(a?.getString(u).orEmpty(), a?.getString(p)?.takeIf { x -> x.isNotEmpty() }, a?.getString(n).orEmpty())
                com.sushant.pageone.ui.reader.SideBySideScreen(nav, ref("ua", "pa", "na"), a?.getInt("ga") ?: 0, ref("ub", "pb", "nb"), a?.getInt("gb") ?: 0)
            }
            composable(
                "reader?uri={uri}&path={path}&name={name}&page={page}&find={find}",
                listOf(
                    navArgument("page") { type = NavType.IntType; defaultValue = -1 },
                    navArgument("find") { type = NavType.StringType; defaultValue = "" },
                    navArgument("uri") { type = NavType.StringType; defaultValue = "" },
                    navArgument("path") { type = NavType.StringType; defaultValue = "" },
                    navArgument("name") { type = NavType.StringType; defaultValue = "" },
                ),
            ) {
                val a = it.arguments
                val ref = DocRef(a?.getString("uri").orEmpty(), a?.getString("path")?.takeIf { p -> p.isNotEmpty() }, a?.getString("name").orEmpty())
                ReaderScreen(vm, nav, ref, a?.getInt("page") ?: -1, a?.getString("find").orEmpty())
            }
        }
        SnackbarHost(
            vm.snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = when { inHome && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < com.sushant.pageone.ui.screens.WIDE_DP -> 160.dp; inHome -> 96.dp; inTabs && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < com.sushant.pageone.ui.screens.WIDE_DP -> 76.dp; inReader -> 108.dp; entry?.destination?.route?.startsWith("edit") == true -> 104.dp; else -> 16.dp }, start = 12.dp, end = 12.dp).testTag("snackbar"),
        ) { data -> SwipeableSnackbar(data) }
        com.sushant.pageone.ui.edit.BatchPill(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 100.dp))
        if (locked) LockScreen(activity, onUnlocked = { vm.locked.value = false }, onClose = { activity.finish() })
    }
}


/** Every snackbar can be swiped away sideways (house rule); a swipe dismisses it without running its action. */
@androidx.compose.runtime.Composable
private fun SwipeableSnackbar(data: androidx.compose.material3.SnackbarData) {
    val state = androidx.compose.material3.rememberSwipeToDismissBoxState()
    androidx.compose.runtime.LaunchedEffect(state.currentValue) {
        if (state.currentValue != androidx.compose.material3.SwipeToDismissBoxValue.Settled) data.dismiss()
    }
    androidx.compose.material3.SwipeToDismissBox(state, backgroundContent = {}, modifier = Modifier.testTag("snackbar_swipe")) {
        androidx.compose.material3.Snackbar(data)
    }
}
