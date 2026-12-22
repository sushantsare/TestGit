package com.sushant.chatone.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.chatone.App
import com.sushant.chatone.R
import com.sushant.chatone.data.AccountState
import com.sushant.chatone.data.UserEntity
import com.sushant.chatone.ui.AppVm
import com.sushant.chatone.ui.LocalNav
import com.sushant.chatone.ui.LocalSnack
import com.sushant.chatone.ui.UsernameRules
import com.sushant.chatone.ui.components.AppCard
import com.sushant.chatone.ui.components.Avatar
import com.sushant.chatone.ui.components.EmptyState
import com.sushant.chatone.ui.components.EmptyType
import com.sushant.chatone.ui.components.ScreenScaffold
import com.sushant.chatone.ui.components.SectionHeader
import com.sushant.chatone.ui.components.SwitchRow
import com.sushant.chatone.ui.components.lastSeenText
import com.sushant.chatone.ui.problemTexts
import com.sushant.chatone.ui.theme.Dimens
import com.sushant.chatone.ui.theme.LocalSpacing

/** Edit my name, bio and @username (once every 30 days). One Save button; leaving asks if unsaved. */
@Composable
fun ProfileEditScreen(vm: AppVm) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val sp = LocalSpacing.current
    val texts = problemTexts()
    val account by vm.account.collectAsStateWithLifecycle()
    val me = (account as? AccountState.Ready)?.me ?: return
    var name by rememberSaveable { mutableStateOf(me.displayName) }
    var bio by rememberSaveable { mutableStateOf(me.bio) }
    var username by rememberSaveable { mutableStateOf(me.username) }
    var busy by remember { mutableStateOf(false) }
    var askLeave by remember { mutableStateOf(false) }
    val saved = stringResource(R.string.saved)
    val u = UsernameRules.normalise(username)
    val dirty = name != me.displayName || bio != me.bio || u != me.username
    val back: () -> Unit = { if (dirty) { askLeave = true } else { nav.popBackStack() } }
    androidx.activity.compose.BackHandler(dirty) { askLeave = true }

    ScreenScaffold(title = stringResource(R.string.profile), onBack = { back() }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(sp.l),
            verticalArrangement = Arrangement.spacedBy(sp.m), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Avatar(name.ifBlank { me.displayName }, me.id, Dimens.avatarLarge)
            OutlinedTextField(
                name, { name = it.take(MAX_NAME) }, Modifier.fillMaxWidth().testTag("edit_name"),
                label = { Text(stringResource(R.string.display_name)) }, singleLine = true, isError = name.isBlank(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
            OutlinedTextField(
                username, { username = it.take(MAX_USER).lowercase().filter { c -> c.isLetterOrDigit() || c == '_' || c == '.' } },
                Modifier.fillMaxWidth().testTag("edit_username"),
                label = { Text(stringResource(R.string.username)) }, singleLine = true, prefix = { Text("@") },
                isError = !UsernameRules.valid(u),
                supportingText = { Text(stringResource(R.string.username_change_rule)) },
            )
            OutlinedTextField(
                bio, { bio = it.take(MAX_BIO) }, Modifier.fillMaxWidth().testTag("edit_bio"),
                label = { Text(stringResource(R.string.bio)) }, minLines = 2,
                supportingText = { Text("${bio.length} / $MAX_BIO") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            Button(
                onClick = {
                    if (busy || name.isBlank() || !UsernameRules.valid(u)) return@Button
                    busy = true
                    vm.act(onError = { busy = false; snack.show(texts(it)) }, onDone = { busy = false; snack.show(saved) }) {
                        if (u != me.username) vm.repo.changeUsername(u)
                        val row = vm.repo.myProfileRow()
                        vm.repo.updateProfile(name, bio, row?.hiddenFromSearch ?: false)
                    }
                },
                enabled = dirty, modifier = Modifier.fillMaxWidth().height(Dimens.touchTarget).testTag("save_profile_edit"),
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(Dimens.progressSmall), color = MaterialTheme.colorScheme.onPrimary)
                else Text(stringResource(R.string.save))
            }
        }
    }
    if (askLeave) {
        AlertDialog(
            onDismissRequest = { askLeave = false },
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_body)) },
            confirmButton = { TextButton(onClick = { askLeave = false; nav.popBackStack() }) { Text(stringResource(R.string.discard)) } },
            dismissButton = { TextButton(onClick = { askLeave = false }) { Text(stringResource(R.string.keep_editing)) } },
        )
    }
}

/** Chat info: the person (or group members), pin and mute, invite link for admins, block / leave. */
@Composable
fun ChatInfoScreen(vm: AppVm, chatId: String) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val sp = LocalSpacing.current
    val ctx = LocalContext.current
    val texts = problemTexts()
    val app = ctx.applicationContext as App
    val item by remember(chatId) { vm.repo.observeChatItem(chatId) }.collectAsStateWithLifecycle(null)
    val chat by remember(chatId) { vm.repo.observeChat(chatId) }.collectAsStateWithLifecycle(null)
    val members by remember(chatId) { vm.repo.observeMembers(chatId) }.collectAsStateWithLifecycle(emptyList())
    val people = remember { mutableStateMapOf<String, UserEntity>() }
    var confirm by remember { mutableStateOf<String?>(null) } // "leave" | "block"
    LaunchedEffect(members) { app.db.users().getAll(members.map { it.userId }).forEach { people[it.id] = it } }
    val c = chat ?: return
    val group = c.kind == "group"
    val other = item?.otherUserId?.let { people[it] }
    val title = item?.title?.ifEmpty { null } ?: stringResource(R.string.deleted_account)
    val shareTitle = stringResource(R.string.share_invite)
    val groupShare = c.inviteCode?.let { stringResource(R.string.group_share_text, title, "chatone://g/$it") }

    ScreenScaffold(title = stringResource(if (group) R.string.group_info else R.string.contact_info), onBack = { nav.popBackStack() }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = sp.screen)) {
            item {
                Column(Modifier.fillMaxWidth().padding(vertical = sp.l), horizontalAlignment = Alignment.CenterHorizontally) {
                    Avatar(title, item?.otherUserId ?: chatId, Dimens.avatarLarge, group = group)
                    Spacer(Modifier.height(sp.m))
                    Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    if (other != null) {
                        Text("@${other.username}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val seen = lastSeenText(other.lastSeen)
                        if (seen.isNotEmpty()) Text(seen, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (other.bio.isNotEmpty()) { Spacer(Modifier.height(sp.s)); Text(other.bio, textAlign = TextAlign.Center) }
                    } else if (group) {
                        Text(stringResource(R.string.members_count, members.size), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    SwitchRow(Icons.Outlined.PushPin, stringResource(R.string.pin_chat), null, c.pinned, tag = "info_pin") { vm.setPinned(chatId, it) }
                    SwitchRow(
                        if (c.muted) Icons.Outlined.NotificationsOff else Icons.Outlined.NotificationsActive,
                        stringResource(R.string.mute_notifications), null, c.muted, tag = "info_mute",
                    ) { vm.setMuted(chatId, it) }
                }
            }
            if (group && c.myRole == "admin" && groupShare != null) {
                item {
                    SectionHeader(stringResource(R.string.invite_link))
                    AppCard(Modifier.fillMaxWidth()) {
                        com.sushant.chatone.ui.components.NavRow(Icons.Outlined.Share, stringResource(R.string.share_invite), stringResource(R.string.invite_admin_note), "share_group_link") {
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, groupShare)
                            ctx.startActivity(Intent.createChooser(send, shareTitle))
                        }
                    }
                }
            }
            if (group) {
                item { SectionHeader(stringResource(R.string.members)) }
                items(members.sortedByDescending { it.role == "admin" }, key = { it.userId }) { m ->
                    val u = people[m.userId]
                    if (u != null) {
                        PersonRow(u, trailing = {
                            if (m.role == "admin") Text(stringResource(R.string.admin), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }) {}
                    }
                }
            }
            item {
                Spacer(Modifier.height(sp.l))
                AppCard(Modifier.fillMaxWidth()) {
                    if (!group && other != null) {
                        com.sushant.chatone.ui.components.NavRow(Icons.Outlined.Block, stringResource(R.string.block_name, other.displayName), tag = "info_block") { confirm = "block" }
                    }
                    if (group) {
                        com.sushant.chatone.ui.components.NavRow(Icons.AutoMirrored.Outlined.ExitToApp, stringResource(R.string.leave_group), tag = "info_leave") { confirm = "leave" }
                    }
                }
                Spacer(Modifier.height(sp.xl))
            }
        }
    }
    val what = confirm
    if (what != null) {
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (what == "block") stringResource(R.string.block_title, title) else stringResource(R.string.leave_title, title)) },
            text = { Text(stringResource(if (what == "block") R.string.block_body else R.string.leave_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    vm.act(onError = { snack.show(texts(it)) }, onDone = { nav.popBackStack("chats", inclusive = false) }) {
                        if (what == "block") other?.let { vm.repo.block(it.id) }
                        vm.repo.leaveChat(chatId)
                    }
                }, modifier = Modifier.testTag("confirm_$what")) { Text(stringResource(if (what == "block") R.string.block else R.string.leave)) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Starred messages (starring arrives with the next update). */
@Composable
fun StarredScreen() {
    ScreenScaffold(stringResource(R.string.tab_starred)) { pad ->
        EmptyState(
            EmptyType.FIRST_TIME, stringResource(R.string.starred_empty_title), stringResource(R.string.starred_empty_body),
            icon = Icons.Outlined.StarOutline, modifier = Modifier.padding(pad),
        )
    }
}

private const val MAX_NAME = 40
private const val MAX_USER = 24
private const val MAX_BIO = 140
