package com.sushant.splitone.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.splitone.R
import com.sushant.splitone.data.SplitState
import com.sushant.splitone.data.SplitWithParts
import com.sushant.splitone.media.Notes
import com.sushant.splitone.ui.AppVm
import com.sushant.splitone.ui.LocalNav
import com.sushant.splitone.ui.LocalPoster
import com.sushant.splitone.ui.components.AppCard
import com.sushant.splitone.ui.components.DeletePartsDialog
import com.sushant.splitone.ui.components.SplitCard
import com.sushant.splitone.ui.components.UpNextCard
import com.sushant.splitone.ui.go
import com.sushant.splitone.ui.isExpanded
import com.sushant.splitone.ui.theme.Dimens
import com.sushant.splitone.ui.theme.LocalAppColors
import com.sushant.splitone.ui.theme.LocalSpacing
import com.sushant.splitone.ui.upNextOf

/** Home: "Up next" + all splits + Pick a video. Wide windows: list on the left, the selected split on the right. */
@Composable
fun HomeScreen(vm: AppVm) {
    val nav = LocalNav.current
    val all by vm.splits.collectAsStateWithLifecycle()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) { vm.setSource(uri); nav.go("new") }
    }
    val onPick = {
        // the system photo picker is another app; automated crash crawls block it (see AppRoot's poster)
        if (!android.app.ActivityManager.isUserAMonkey()) pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
    }
    val list = all
    val expanded = isExpanded()
    var selected by rememberSaveable { mutableLongStateOf(-1L) }
    val upNext = list?.let { upNextOf(it) }
    LaunchedEffect(list, expanded) {
        if (expanded && list != null && list.none { it.split.id == selected }) selected = (upNext ?: list.firstOrNull())?.split?.id ?: -1L
    }
    val open: (SplitWithParts) -> Unit = { s ->
        when {
            expanded && s.split.splitState != SplitState.SPLITTING -> selected = s.split.id
            s.split.splitState == SplitState.SPLITTING -> nav.go("splitting/${s.split.id}")
            else -> nav.go("split/${s.split.id}")
        }
    }

    if (expanded && !list.isNullOrEmpty()) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(Dimens.listPaneWidth).fillMaxHeight()) {
                HomeList(vm, list, upNext, selected, onOpen = open, showUpNextPost = selected != upNext?.split?.id, onPick = onPick)
            }
            VerticalDivider(color = LocalAppColors.current.cardBorder)
            Box(Modifier.weight(1f).fillMaxHeight().statusBarsPadding()) {
                if (selected > 0) SplitDetailContent(vm, selected, onBack = null)
            }
        }
    } else {
        HomeList(vm, list, upNext, null, onOpen = open, showUpNextPost = true, onPick = onPick)
    }
}

@Composable
private fun HomeList(
    vm: AppVm,
    list: List<SplitWithParts>?,
    upNext: SplitWithParts?,
    selected: Long?,
    onOpen: (SplitWithParts) -> Unit,
    showUpNextPost: Boolean,
    onPick: () -> Unit,
) {
    val sp = LocalSpacing.current
    val nav = LocalNav.current
    val post = LocalPoster.current
    var deleting by remember { mutableStateOf<SplitWithParts?>(null) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = sp.screen + sp.xs, end = sp.xs).height(Dimens.touchTarget + sp.l), verticalAlignment = Alignment.CenterVertically) {
                Wordmark(Modifier.weight(1f))
                IconButton(onClick = { nav.go("settings") }, modifier = Modifier.testTag("open_settings")) {
                    Icon(Icons.Outlined.Settings, stringResource(R.string.settings_title), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            when {
                list == null -> Unit

                list.isEmpty() -> EmptyHome()

                else -> LazyColumn(
                    Modifier.fillMaxSize().testTag("home_list"),
                    contentPadding = PaddingValues(start = sp.screen, end = sp.screen, top = sp.xs, bottom = Dimens.fabLift + sp.xl),
                    verticalArrangement = Arrangement.spacedBy(sp.s + sp.xxs),
                ) {
                    item(key = "banner", contentType = "banner") { NotificationsBanner() }
                    if (upNext != null) {
                        item(key = "up_next", contentType = "up_next") {
                            UpNextCard(
                                upNext, onOpen = { onOpen(upNext) }, onPost = { upNext.nextPart?.let { post(upNext, listOf(it), null) } },
                                selected = selected == upNext.split.id, showPost = showUpNextPost,
                            )
                        }
                    }
                    val rest = list.filter { it.split.id != upNext?.split?.id }
                    if (rest.isNotEmpty()) {
                        item(key = "header", contentType = "header") {
                            Row(Modifier.fillMaxWidth().padding(start = sp.xs, end = sp.xs, top = sp.m), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.all_splits), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).semantics { heading() })
                                Text(list.size.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    items(rest, key = { it.split.id }, contentType = { "split" }) { s ->
                        SplitCard(
                            s, onOpen = { onOpen(s) },
                            onPost = { s.nextPart?.let { post(s, listOf(it), null) } },
                            onRetry = { vm.retry(s.split.id) },
                            onDelete = { deleting = s },
                            selected = selected == s.split.id,
                        )
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = onPick,
            icon = { Icon(Icons.Outlined.Add, null) },
            text = { Text(stringResource(R.string.pick_video)) },
            containerColor = LocalAppColors.current.accent,
            contentColor = LocalAppColors.current.onAccent,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(sp.l).testTag("pick_video"),
        )
    }
    deleting?.let { s ->
        DeletePartsDialog(s, stringResource(R.string.delete_parts_title), icon = false, onDismiss = { deleting = null }, onDelete = { deleting = null; vm.deleteSplit(s.split.id) })
    }
}

@Composable
fun Wordmark(modifier: Modifier = Modifier, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.headlineSmall) {
    val accent = LocalAppColors.current.accent
    Text(
        buildAnnotatedString {
            append(stringResource(R.string.wordmark_split))
            withStyle(SpanStyle(color = accent)) { append(stringResource(R.string.wordmark_one)) }
        },
        style = style, modifier = modifier.semantics { heading() }.testTag("wordmark"),
    )
}

@Composable
private fun EmptyHome() {
    val sp = LocalSpacing.current
    Column(
        Modifier.fillMaxSize().padding(horizontal = sp.xl).testTag("empty_first_time"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.fillMaxHeight(EMPTY_TOP))
        AppCard(Modifier.size(Dimens.illustrationFirst)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Movie, null, tint = LocalAppColors.current.accent, modifier = Modifier.size(Dimens.emptyIcon))
            }
        }
        Spacer(Modifier.height(sp.xl))
        Text(stringResource(R.string.home_empty_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(sp.s))
        Text(
            stringResource(R.string.home_empty_body), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = sp.l),
        )
        Spacer(Modifier.height(sp.l))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.IosShare, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(Dimens.iconSmall))
            Spacer(Modifier.width(sp.s))
            Text(stringResource(R.string.home_share_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}

private const val EMPTY_TOP = 0.12f

/** Notifications off: splitting still works, but progress and reminders can't show. */
@Composable
private fun NotificationsBanner() {
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val c = LocalAppColors.current
    var allowed by remember { mutableStateOf(Notes.allowed(ctx)) }
    // turned on in the phone's settings while away: the banner goes as soon as the app is back
    LifecycleResumeEffect(Unit) {
        allowed = Notes.allowed(ctx)
        onPauseOrDispose { }
    }
    var asked by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it || Notes.allowed(ctx); asked = true }
    if (allowed || Build.VERSION.SDK_INT < 33) return
    Row(
        Modifier.fillMaxWidth().padding(bottom = sp.xs).clip(MaterialTheme.shapes.large).background(c.info).padding(start = sp.m, end = sp.xs, top = sp.xs, bottom = sp.xs).testTag("notif_banner"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.NotificationsOff, null, tint = c.onInfo, modifier = Modifier.size(Dimens.iconSmall))
        Spacer(Modifier.width(sp.s))
        Text(stringResource(R.string.notif_banner), style = MaterialTheme.typography.bodySmall, color = c.onInfo, modifier = Modifier.weight(1f))
        TextButton(onClick = {
            // once refused, Android may not show the prompt again: then the app's notification settings open instead
            if (!asked) {
                ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }
            }
        }) { Text(stringResource(R.string.turn_on)) }
    }
}
