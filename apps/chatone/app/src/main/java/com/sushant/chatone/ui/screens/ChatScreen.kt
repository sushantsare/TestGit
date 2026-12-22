@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
// clipboard-approved: "Copy text" in the message menu — Sushant asked for it (ChatOne interview, Dec 2026)

package com.sushant.chatone.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import android.content.ClipData
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.chatone.App
import com.sushant.chatone.R
import com.sushant.chatone.data.AccountState
import com.sushant.chatone.data.MemberEntity
import com.sushant.chatone.data.MessageEntity
import com.sushant.chatone.data.MsgStatus
import com.sushant.chatone.ui.AppVm
import com.sushant.chatone.ui.LocalNav
import com.sushant.chatone.ui.LocalSnack
import com.sushant.chatone.ui.components.Avatar
import com.sushant.chatone.ui.components.BackButton
import com.sushant.chatone.ui.components.clockTime
import com.sushant.chatone.ui.components.dayLabel
import com.sushant.chatone.ui.components.lastSeenText
import com.sushant.chatone.ui.components.rememberHaptics
import com.sushant.chatone.ui.components.sameDay
import com.sushant.chatone.ui.go
import com.sushant.chatone.ui.problemTexts
import com.sushant.chatone.ui.theme.Dimens
import com.sushant.chatone.ui.theme.LocalAppColors
import com.sushant.chatone.ui.theme.LocalSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

private enum class Tick { PENDING, FAILED, SENT, DELIVERED, READ }

@Composable
fun ChatScreen(vm: AppVm, chatId: String) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val sp = LocalSpacing.current
    val repo = vm.repo
    val app = vm.getApplication<App>()
    val texts = problemTexts()
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()

    val account by vm.account.collectAsStateWithLifecycle()
    val me = (account as? AccountState.Ready)?.me?.id.orEmpty()
    val item by remember(chatId) { repo.observeChatItem(chatId) }.collectAsStateWithLifecycle(null)
    val chat by remember(chatId) { repo.observeChat(chatId) }.collectAsStateWithLifecycle(null)
    val members by remember(chatId) { repo.observeMembers(chatId) }.collectAsStateWithLifecycle(emptyList())
    var limit by rememberSaveable { mutableIntStateOf(PAGE) }
    val messages by remember(chatId, limit) { repo.observeMessages(chatId, limit) }.collectAsStateWithLifecycle(emptyList())
    val other by remember(item?.otherUserId) { repo.observeUser(item?.otherUserId ?: "") }.collectAsStateWithLifecycle(null)
    val names = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(members) {
        members.forEach { m -> if (m.userId !in names) app.db.users().get(m.userId)?.let { names[m.userId] = it.displayName } }
    }

    var text by rememberSaveable(chatId) { mutableStateOf("") }
    var replyTo by rememberSaveable(chatId) { mutableStateOf<String?>(null) }
    var menuFor by remember { mutableStateOf<MessageEntity?>(null) }
    var confirmBlock by remember { mutableStateOf(false) }
    val typing = remember { mutableStateMapOf<String, Long>() }
    val list = rememberLazyListState()
    val clipboard = LocalClipboard.current

    // this chat is on screen: no notifications or unread count for it; draft restored and saved
    DisposableEffect(chatId) {
        repo.openChat.value = chatId
        app.notifier.cancel(chatId)
        onDispose {
            if (repo.openChat.value == chatId) repo.openChat.value = null
        }
    }
    LaunchedEffect(chat?.draft) { if (text.isEmpty() && !chat?.draft.isNullOrEmpty()) text = chat?.draft.orEmpty() }
    LaunchedEffect(chatId) { snapshotFlow { text }.collectLatest { delay(DRAFT_SAVE_MS); repo.setDraft(chatId, it) } }
    LaunchedEffect(messages.firstOrNull()?.id) { repo.markRead(chatId) }
    LaunchedEffect(item?.otherUserId) {
        val o = item?.otherUserId ?: return@LaunchedEffect
        while (true) { repo.refreshUser(o); delay(LAST_SEEN_POLL_MS) }
    }
    // older messages load when the list reaches the top
    LaunchedEffect(list) {
        snapshotFlow { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged().filter { it >= messages.size - LOAD_MORE_AT && messages.size >= limit }
            .collect { limit += PAGE }
    }
    // typing indicator over Realtime broadcast (never stored)
    val channel = remember(chatId) { repo.typingChannel(chatId) }
    LaunchedEffect(channel) {
        launch { repo.typingFlow(channel).collect { e -> if (e.user != me) { if (e.typing) typing[e.user] = System.currentTimeMillis() else typing.remove(e.user) } } }
        launch { runCatching { channel.subscribe() } }
        while (true) {
            delay(TYPING_SWEEP_MS)
            val now = System.currentTimeMillis()
            typing.keys.filter { now - (typing[it] ?: 0) > TYPING_TTL_MS }.forEach { typing.remove(it) }
        }
    }
    DisposableEffect(channel) { onDispose { app.appScope.launch { repo.closeChannel(channel) } } }
    LaunchedEffect(channel) {
        var last = false
        snapshotFlow { text.isNotBlank() }.collect { now ->
            if (now != last) { repo.sendTyping(channel, now); last = now }
        }
    }

    val c = chat
    val group = c?.kind == "group"
    val title = item?.title?.ifEmpty { null } ?: stringResource(R.string.deleted_account)
    val typingNames = typing.keys.mapNotNull { names[it] }
    val subtitle = when {
        typingNames.isNotEmpty() && group -> stringResource(R.string.typing_named, typingNames.first())
        typingNames.isNotEmpty() -> stringResource(R.string.typing)
        group -> stringResource(R.string.members_count, members.size)
        else -> other?.let { lastSeenText(it.lastSeen) }.orEmpty()
    }
    val canSend = c != null && c.myState == "accepted" && (!c.onlyAdminsSend || c.myRole == "admin")
    val byId = remember(messages) { messages.associateBy { it.id } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                navigationIcon = { BackButton { nav.popBackStack() } },
                title = {
                    Row(Modifier.clickable { nav.go("info/$chatId") }.testTag("chat_header"), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(title, item?.otherUserId ?: chatId, Dimens.avatar, group = group)
                        Spacer(Modifier.width(sp.m))
                        Column {
                            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (subtitle.isNotEmpty()) {
                                Text(
                                    subtitle, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    color = if (typingNames.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("chat_status"),
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            )
        },
        bottomBar = {
            when {
                c == null -> Unit
                c.myState == "request" -> RequestBar(
                    onAccept = { vm.act(onError = { snack.show(texts(it)) }) { repo.acceptRequest(chatId) } },
                    onBlock = { confirmBlock = true },
                    onDelete = { vm.act(onError = { snack.show(texts(it)) }, onDone = { nav.popBackStack() }) { repo.leaveChat(chatId) } },
                )
                !canSend -> NoticeBar(stringResource(R.string.only_admins_send))
                else -> InputBar(
                    text = text, onText = { text = it.take(MAX_TEXT) },
                    replyText = replyTo?.let { byId[it] }?.let { q -> (names[q.senderId] ?: "") to q.text },
                    onCancelReply = { replyTo = null },
                    onSend = {
                        val t = text.trim()
                        if (t.isNotEmpty()) {
                            haptics.tick()
                            val r = replyTo
                            text = ""; replyTo = null
                            app.appScope.launch { repo.send(chatId, t, r) }
                            scope.launch { list.animateScrollToItem(0) }
                        }
                    },
                )
            }
        },
    ) { pad ->
        if (messages.isEmpty()) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(if (c?.myState == "request") R.string.request_hint else R.string.say_hi),
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("chat_empty"),
                )
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier.padding(pad).fillMaxSize().testTag("messages"), state = list, reverseLayout = true,
            contentPadding = PaddingValues(horizontal = sp.m, vertical = sp.s),
            verticalArrangement = Arrangement.spacedBy(sp.xxs),
        ) {
            itemsIndexed(messages, key = { _, m -> m.id }) { i, m ->
                val older = messages.getOrNull(i + 1)
                val mine = m.senderId == me
                val firstOfRun = older == null || older.senderId != m.senderId || !sameDay(older.createdAt, m.createdAt)
                Column {
                    if (older == null || !sameDay(older.createdAt, m.createdAt)) DayChip(dayLabel(m.createdAt))
                    if (firstOfRun) Spacer(Modifier.padding(top = sp.xs))
                    Bubble(
                        m = m, mine = mine,
                        sender = if (group && !mine && firstOfRun) names[m.senderId] ?: stringResource(R.string.someone) else null,
                        quote = m.replyTo?.let { byId[it] }?.let { q -> (if (q.senderId == me) stringResource(R.string.you) else names[q.senderId].orEmpty()) to q.text },
                        tick = if (mine) tickFor(m, members, me) else null,
                        onLongClick = { haptics.longPress(); menuFor = m },
                        onTickClick = if (m.status == MsgStatus.FAILED) ({ menuFor = m }) else null,
                    )
                }
            }
        }
    }

    val target = menuFor
    if (target != null) {
        ModalBottomSheet(onDismissRequest = { menuFor = null }) {
            if (!target.deleted && target.status == MsgStatus.SENT && canSend) {
                SheetAction(Icons.AutoMirrored.Outlined.Reply, stringResource(R.string.reply), "msg_reply") { replyTo = target.id; menuFor = null }
            }
            if (!target.deleted && target.text.isNotEmpty()) {
                SheetAction(Icons.Outlined.ContentCopy, stringResource(R.string.copy_text), "msg_copy") {
                    val t = target.text
                    scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("message", t))) }
                    menuFor = null
                }
            }
            if (target.status == MsgStatus.FAILED) {
                SheetAction(Icons.Outlined.Refresh, stringResource(R.string.retry), "msg_retry") {
                    app.appScope.launch { repo.retry(target.id) }; menuFor = null
                }
            }
            if (target.status != MsgStatus.SENT) {
                SheetAction(Icons.Outlined.Delete, stringResource(R.string.delete_unsent), "msg_delete") {
                    app.appScope.launch { repo.deletePending(target.id) }; menuFor = null
                }
            }
            Spacer(Modifier.padding(bottom = sp.xl))
        }
    }
    if (confirmBlock) {
        val who = item?.otherUserId
        AlertDialog(
            onDismissRequest = { confirmBlock = false },
            title = { Text(stringResource(R.string.block_title, title)) },
            text = { Text(stringResource(R.string.block_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmBlock = false
                    vm.act(onError = { snack.show(texts(it)) }, onDone = { nav.popBackStack() }) {
                        if (who != null) repo.block(who)
                        repo.leaveChat(chatId)
                    }
                }, modifier = Modifier.testTag("confirm_block")) { Text(stringResource(R.string.block)) }
            },
            dismissButton = { TextButton(onClick = { confirmBlock = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private fun tickFor(m: MessageEntity, members: List<MemberEntity>, me: String): Tick {
    if (m.status == MsgStatus.PENDING) return Tick.PENDING
    if (m.status == MsgStatus.FAILED) return Tick.FAILED
    val others = members.filter { it.userId != me && it.state == "accepted" }
    if (others.isEmpty()) return Tick.SENT
    return when {
        others.all { it.lastReadAt >= m.createdAt } -> Tick.READ
        others.all { it.lastDeliveredAt >= m.createdAt } -> Tick.DELIVERED
        else -> Tick.SENT
    }
}

@Composable
private fun DayChip(label: String) {
    val sp = LocalSpacing.current
    Box(Modifier.fillMaxWidth().padding(vertical = sp.s), contentAlignment = Alignment.Center) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = sp.m, vertical = sp.xs))
        }
    }
}

@Composable
private fun Bubble(
    m: MessageEntity,
    mine: Boolean,
    sender: String?,
    quote: Pair<String, String>?,
    tick: Tick?,
    onLongClick: () -> Unit,
    onTickClick: (() -> Unit)?,
) {
    val sp = LocalSpacing.current
    val ac = LocalAppColors.current
    val bg = if (mine) ac.bubbleOut else ac.bubbleIn
    val fg = if (mine) ac.onBubbleOut else ac.onBubbleIn
    val r = Dimens.bubbleRadius
    val t = Dimens.bubbleTail
    val shape = if (mine) RoundedCornerShape(r, r, t, r) else RoundedCornerShape(r, r, r, t)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Box(Modifier.fillMaxWidth(BUBBLE_FRACTION).wrapContentWidth(if (mine) Alignment.End else Alignment.Start)) {
            Column(
                Modifier.widthIn(max = Dimens.bubbleMaxWidth).clip(shape).background(bg).combinedClickable(onClick = { onTickClick?.invoke() }, onLongClick = onLongClick)
                    .padding(horizontal = sp.m, vertical = sp.s).testTag("msg_${m.id}"),
            ) {
                if (sender != null) Text(sender, style = MaterialTheme.typography.labelLarge, color = fg, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                if (quote != null) Quote(quote.first, quote.second, fg)
                val body = when {
                    m.deleted -> stringResource(R.string.msg_deleted)
                    m.unreadable -> stringResource(R.string.msg_unreadable)
                    else -> m.text
                }
                Text(
                    body, style = MaterialTheme.typography.bodyLarge, color = fg,
                    fontStyle = if (m.deleted || m.unreadable) FontStyle.Italic else null,
                )
                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    if (m.edited && !m.deleted) Text(stringResource(R.string.edited), style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = META_ALPHA))
                    Spacer(Modifier.width(sp.xs))
                    Text(clockTime(m.createdAt), style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = META_ALPHA))
                    if (tick != null) {
                        Spacer(Modifier.width(sp.xs))
                        TickIcon(tick, fg, ac.readTick)
                    }
                }
            }
        }
    }
}

@Composable
private fun TickIcon(tick: Tick, fg: Color, read: Color) {
    val (icon, cd) = when (tick) {
        Tick.PENDING -> Icons.Outlined.Schedule to R.string.tick_pending
        Tick.FAILED -> Icons.Outlined.ErrorOutline to R.string.tick_failed
        Tick.SENT -> Icons.Outlined.Done to R.string.tick_sent
        Tick.DELIVERED -> Icons.Outlined.DoneAll to R.string.tick_delivered
        Tick.READ -> Icons.Outlined.DoneAll to R.string.tick_read
    }
    val tint = when (tick) {
        Tick.READ -> read
        Tick.FAILED -> MaterialTheme.colorScheme.error
        else -> fg.copy(alpha = META_ALPHA)
    }
    Icon(icon, stringResource(cd), Modifier.size(Dimens.tick), tint = tint)
}

@Composable
private fun Quote(who: String, text: String, fg: Color) {
    val sp = LocalSpacing.current
    Row(Modifier.padding(bottom = sp.xs).clip(RoundedCornerShape(sp.s)).background(fg.copy(alpha = QUOTE_ALPHA))) {
        Box(Modifier.width(Dimens.replyBar).heightIn(min = Dimens.touchTarget).background(fg))
        Column(Modifier.padding(horizontal = sp.s, vertical = sp.xs)) {
            Text(who, style = MaterialTheme.typography.labelMedium, color = fg, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1)
            Text(text, style = MaterialTheme.typography.bodySmall, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun InputBar(
    text: String,
    onText: (String) -> Unit,
    replyText: Pair<String, String>?,
    onCancelReply: () -> Unit,
    onSend: () -> Unit,
) {
    val sp = LocalSpacing.current
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(horizontal = sp.s, vertical = sp.s)) {
            if (replyText != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = sp.s), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Outlined.Reply, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(sp.s))
                    Column(Modifier.weight(1f)) {
                        Text(replyText.first, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                        Text(replyText.second, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    androidx.compose.material3.IconButton(onClick = onCancelReply, modifier = Modifier.testTag("cancel_reply")) {
                        Icon(Icons.Outlined.Close, stringResource(R.string.cancel_reply))
                    }
                }
            }
            Row(verticalAlignment = Alignment.Bottom) {
                TextField(
                    value = text, onValueChange = onText,
                    modifier = Modifier.weight(1f).heightIn(max = Dimens.inputMaxHeight).testTag("message_input"),
                    placeholder = { Text(stringResource(R.string.message_hint)) },
                    shape = RoundedCornerShape(Dimens.bubbleRadius),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Spacer(Modifier.width(sp.s))
                FilledIconButton(
                    onClick = onSend, enabled = text.isNotBlank(),
                    modifier = Modifier.size(Dimens.touchTarget + sp.s).testTag("send"),
                ) { Icon(Icons.AutoMirrored.Outlined.Send, stringResource(R.string.send)) }
            }
        }
    }
}

@Composable
private fun RequestBar(onAccept: () -> Unit, onBlock: () -> Unit, onDelete: () -> Unit) {
    val sp = LocalSpacing.current
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(sp.l), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.request_bar), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.padding(top = sp.m))
            Row(horizontalArrangement = Arrangement.spacedBy(sp.s)) {
                OutlinedButton(onClick = onBlock, modifier = Modifier.testTag("req_block")) {
                    Icon(Icons.Outlined.Block, null); Spacer(Modifier.width(sp.xs)); Text(stringResource(R.string.block))
                }
                OutlinedButton(onClick = onDelete, modifier = Modifier.testTag("req_delete")) { Text(stringResource(R.string.delete)) }
                Button(onClick = onAccept, modifier = Modifier.testTag("req_accept")) { Text(stringResource(R.string.accept)) }
            }
        }
    }
}

@Composable
private fun NoticeBar(text: String) {
    val sp = LocalSpacing.current
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Text(
            text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(sp.l).testTag("notice_bar"),
        )
    }
}

private const val PAGE = 60
private const val LOAD_MORE_AT = 10
private const val MAX_TEXT = 4000
private const val DRAFT_SAVE_MS = 600L
private const val LAST_SEEN_POLL_MS = 30_000L
private const val TYPING_SWEEP_MS = 1_000L
private const val TYPING_TTL_MS = 6_000L
private const val BUBBLE_FRACTION = 0.82f
private const val META_ALPHA = 0.7f
private const val QUOTE_ALPHA = 0.12f
