@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.sushant.chatone.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MarkChatUnread
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.WindowInsets
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.chatone.R
import com.sushant.chatone.data.AccountState
import com.sushant.chatone.data.ChatListItem
import com.sushant.chatone.ui.AppVm
import com.sushant.chatone.ui.LocalNav
import com.sushant.chatone.ui.components.Avatar
import com.sushant.chatone.ui.components.EmptyState
import com.sushant.chatone.ui.components.EmptyType
import com.sushant.chatone.ui.components.listTime
import com.sushant.chatone.ui.components.rememberHaptics
import com.sushant.chatone.ui.go
import com.sushant.chatone.ui.theme.Dimens
import com.sushant.chatone.ui.theme.LocalSpacing

private enum class Filter(val label: Int) { ALL(R.string.filter_all), UNREAD(R.string.filter_unread), GROUPS(R.string.filter_groups), PERSONAL(R.string.filter_personal) }

/** Chats tab: filter chips, message requests and archived rows, the chat list, and the New chat button. */
@Composable
fun ChatsScreen(vm: AppVm, archived: Boolean = false) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val all by vm.chats.collectAsStateWithLifecycle()
    val requests by vm.requests.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val me = (account as? AccountState.Ready)?.me?.id
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    var menuFor by rememberSaveable { mutableStateOf<String?>(null) }
    val haptics = rememberHaptics()

    val visible = all.filter { it.archived == archived }
    val shown = visible.filter {
        when (filter) {
            Filter.ALL -> true
            Filter.UNREAD -> it.unread > 0
            Filter.GROUPS -> it.kind == "group"
            Filter.PERSONAL -> it.kind == "direct"
        }
    }
    val archivedCount = all.count { it.archived }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (archived) R.string.archived else R.string.app_name)) },
                navigationIcon = { if (archived) com.sushant.chatone.ui.components.BackButton { nav.popBackStack() } },
                actions = {
                    if (!archived) {
                        IconButton(onClick = { nav.go("find") }, modifier = Modifier.testTag("open_search")) {
                            Icon(Icons.Outlined.Search, stringResource(R.string.find_people))
                        }
                        IconButton(onClick = { nav.go("myqr") }, modifier = Modifier.testTag("open_myqr")) {
                            Icon(Icons.Outlined.QrCode2, stringResource(R.string.my_qr))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            if (!archived) {
                ExtendedFloatingActionButton(
                    onClick = { nav.go("find") },
                    icon = { Icon(Icons.Outlined.Edit, null) },
                    text = { Text(stringResource(R.string.new_chat)) },
                    modifier = Modifier.testTag("fab_new_chat"),
                )
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (!online) OfflineBanner()
            if (!archived && all.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = sp.l, vertical = sp.xs),
                    horizontalArrangement = Arrangement.spacedBy(sp.s),
                ) {
                    Filter.entries.forEach { f ->
                        FilterChip(
                            selected = filter == f, onClick = { haptics.tick(); filter = f },
                            label = { Text(stringResource(f.label)) },
                            modifier = Modifier.testTag("filter_${f.name.lowercase()}"),
                        )
                    }
                }
            }
            if (all.isEmpty() && requests.isEmpty() && !archived) {
                EmptyState(
                    EmptyType.FIRST_TIME, stringResource(R.string.chats_empty_title), stringResource(R.string.chats_empty_body),
                    icon = Icons.Outlined.ChatBubbleOutline,
                    actionLabel = stringResource(R.string.find_people), onAction = { nav.go("find") },
                )
                return@Column
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Dimens.bottomBarLift)) {
                if (!archived && requests.isNotEmpty() && filter == Filter.ALL) {
                    item(key = "requests") {
                        SpecialRow(
                            Icons.Outlined.MarkChatUnread,
                            pluralStringResource(R.plurals.message_requests, requests.size, requests.size), "row_requests",
                        ) { nav.go("requests") }
                    }
                }
                if (!archived && archivedCount > 0 && filter == Filter.ALL) {
                    item(key = "archived") {
                        SpecialRow(Icons.Outlined.Archive, stringResource(R.string.archived_count, archivedCount), "row_archived") { nav.go("archived") }
                    }
                }
                if (shown.isEmpty()) {
                    item(key = "none") {
                        EmptyState(
                            EmptyType.NO_RESULTS, stringResource(R.string.filter_empty_title),
                            stringResource(if (archived) R.string.archived_empty else R.string.filter_empty_body),
                            modifier = Modifier.heightIn(min = Dimens.heroIcon),
                        )
                    }
                }
                items(shown, key = { it.id }) { c ->
                    ChatRow(c, me, onClick = { nav.go("chat/${c.id}") }, onLongClick = { haptics.longPress(); menuFor = c.id })
                }
            }
        }
    }

    val target = menuFor?.let { id -> all.firstOrNull { it.id == id } }
    if (target != null) {
        ModalBottomSheet(onDismissRequest = { menuFor = null }) {
            Text(
                target.title, style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = sp.xl, vertical = sp.s),
            )
            SheetAction(Icons.Outlined.PushPin, stringResource(if (target.pinned) R.string.unpin else R.string.pin), "menu_pin") {
                vm.setPinned(target.id, !target.pinned); menuFor = null
            }
            SheetAction(
                if (target.muted) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                stringResource(if (target.muted) R.string.unmute else R.string.mute), "menu_mute",
            ) { vm.setMuted(target.id, !target.muted); menuFor = null }
            SheetAction(
                if (target.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                stringResource(if (target.archived) R.string.unarchive else R.string.archive), "menu_archive",
            ) { vm.setArchived(target.id, !target.archived); menuFor = null }
            Spacer(Modifier.padding(bottom = sp.xl))
        }
    }
}

@Composable
fun SheetAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tag: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { Icon(icon, null) },
        modifier = Modifier.fillMaxWidth().combinedClickable(onClick = onClick).testTag(tag),
    )
}

@Composable
private fun SpecialRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tag: String, onClick: () -> Unit) {
    val sp = LocalSpacing.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget).combinedClickable(onClick = onClick)
            .padding(horizontal = sp.l, vertical = sp.m).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(Dimens.avatarList), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(sp.l))
        Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun ChatRow(c: ChatListItem, me: String?, onClick: () -> Unit, onLongClick: () -> Unit) {
    val sp = LocalSpacing.current
    val unread = c.unread > 0
    val youPrefix = stringResource(R.string.you_prefix)
    val preview = when {
        c.lastPreview.isEmpty() -> stringResource(if (c.kind == "group") R.string.group_created else R.string.say_hi)
        c.lastSenderId != null && c.lastSenderId == me -> "$youPrefix ${c.lastPreview}"
        else -> c.lastPreview
    }
    Row(
        Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = sp.l, vertical = sp.m).testTag("chat_${c.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(c.title, c.otherUserId ?: c.id, Dimens.avatarList, group = c.kind == "group")
        Spacer(Modifier.width(sp.l))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    c.title.ifEmpty { stringResource(R.string.deleted_account) }, style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (unread) FontWeight.Bold else null,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                if (c.pinned) Icon(Icons.Outlined.PushPin, stringResource(R.string.pinned), Modifier.padding(start = sp.xs).size(Dimens.tick), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                if (c.muted) Icon(Icons.Outlined.NotificationsOff, stringResource(R.string.muted), Modifier.padding(start = sp.xs).size(Dimens.tick), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text(
                    listTime(c.lastMessageAt), style = MaterialTheme.typography.labelMedium,
                    color = if (unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    preview, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (unread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (unread) {
                    val cd = pluralStringResource(R.plurals.unread_count, c.unread, c.unread)
                    Box(
                        Modifier.padding(start = sp.s).widthIn(min = Dimens.badge).heightIn(min = Dimens.badge).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary).semantics { contentDescription = cd },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (c.unread > MAX_BADGE) "$MAX_BADGE+" else c.unread.toString(),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = sp.xs),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OfflineBanner() {
    val sp = LocalSpacing.current
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = sp.l, vertical = sp.s)
            .testTag("offline_banner"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.CloudOff, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(Dimens.iconSmall))
        Spacer(Modifier.width(sp.s))
        Text(stringResource(R.string.waiting_network), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

private const val MAX_BADGE = 99
