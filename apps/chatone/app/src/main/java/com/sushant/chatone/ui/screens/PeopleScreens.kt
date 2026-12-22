package com.sushant.chatone.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MarkChatUnread
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.sushant.chatone.R
import com.sushant.chatone.data.AccountState
import com.sushant.chatone.data.UserEntity
import com.sushant.chatone.ui.AppVm
import com.sushant.chatone.ui.LocalNav
import com.sushant.chatone.ui.LocalSnack
import com.sushant.chatone.ui.components.Avatar
import com.sushant.chatone.ui.components.EmptyState
import com.sushant.chatone.ui.components.EmptyType
import com.sushant.chatone.ui.components.ScreenScaffold
import com.sushant.chatone.ui.go
import com.sushant.chatone.ui.problemTexts
import com.sushant.chatone.ui.theme.Dimens
import com.sushant.chatone.ui.theme.LocalSpacing

/** My QR code and invite link (share sheet; nothing goes to the clipboard). */
@Composable
fun MyQrScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val ctx = LocalContext.current
    val account by vm.account.collectAsStateWithLifecycle()
    val me = (account as? AccountState.Ready)?.me ?: return
    val link = "chatone://u/${me.username}"
    val fg = MaterialTheme.colorScheme.onSurface
    val bg = MaterialTheme.colorScheme.surfaceContainerLowest
    val qr = remember(link, fg, bg) { qrBitmap(link, fg.toArgbInt(), bg.toArgbInt()) }
    val shareText = stringResource(R.string.invite_share_text, me.displayName, me.username, link)
    val shareTitle = stringResource(R.string.share_invite)
    ScreenScaffold(title = stringResource(R.string.my_qr), onBack = { nav.popBackStack() }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(sp.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Avatar(me.displayName, me.id, Dimens.avatarLarge)
            Spacer(Modifier.height(sp.m))
            Text(me.displayName, style = MaterialTheme.typography.headlineSmall)
            Text("@${me.username}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(sp.xl))
            Box(Modifier.clip(MaterialTheme.shapes.large).background(bg).padding(sp.l)) {
                Image(qr.asImageBitmap(), stringResource(R.string.cd_qr, me.username), Modifier.size(Dimens.qr).testTag("my_qr_image"))
            }
            Spacer(Modifier.height(sp.l))
            Text(
                stringResource(R.string.my_qr_hint), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = Dimens.bodyMaxWidth),
            )
            Spacer(Modifier.height(sp.xl))
            Button(onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText)
                ctx.startActivity(Intent.createChooser(send, shareTitle))
            }, modifier = Modifier.testTag("share_invite")) {
                Icon(Icons.Outlined.Share, null); Spacer(Modifier.size(sp.s)); Text(shareTitle)
            }
        }
    }
}

private fun androidx.compose.ui.graphics.Color.toArgbInt(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt(),
)

fun qrBitmap(text: String, fg: Int, bg: Int, size: Int = 720): Bitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 1))
    val px = IntArray(size * size) { i -> if (m.get(i % size, i / size)) fg else bg }
    return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
}

/** A profile opened from an invite link or QR code (works even when the person is hidden from search). */
@Composable
fun UserScreen(vm: AppVm, username: String) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val sp = LocalSpacing.current
    val texts = problemTexts()
    var user by remember { mutableStateOf<UserEntity?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val account by vm.account.collectAsStateWithLifecycle()
    val meId = (account as? AccountState.Ready)?.me?.id
    LaunchedEffect(username) {
        vm.act(onError = { loaded = true; snack.show(texts(it)) }) { user = vm.repo.findByUsername(username); loaded = true }
    }
    ScreenScaffold(title = stringResource(R.string.profile), onBack = { nav.popBackStack() }) { pad ->
        val u = user
        when {
            !loaded -> Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            u == null -> EmptyState(EmptyType.NO_RESULTS, stringResource(R.string.user_missing_title), stringResource(R.string.user_missing_body), modifier = Modifier.padding(pad))
            else -> Column(Modifier.padding(pad).fillMaxSize().padding(sp.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(u.displayName, u.id, Dimens.avatarLarge)
                Spacer(Modifier.height(sp.m))
                Text(u.displayName, style = MaterialTheme.typography.headlineSmall)
                Text("@${u.username}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (u.bio.isNotEmpty()) {
                    Spacer(Modifier.height(sp.m))
                    Text(u.bio, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(sp.xl))
                if (u.id != meId) {
                    Button(onClick = {
                        if (busy) return@Button
                        busy = true
                        vm.act(onError = { busy = false; snack.show(texts(it)) }) {
                            val id = vm.repo.openDirect(u.id)
                            busy = false
                            nav.navigate("chat/$id") { popUpTo("user/{username}") { inclusive = true } }
                        }
                    }, modifier = Modifier.testTag("message_user")) { Text(stringResource(R.string.message_action)) }
                }
            }
        }
    }
}

/** A group invite link or QR: asks the admins to let this user in. */
@Composable
fun JoinScreen(vm: AppVm, code: String) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val texts = problemTexts()
    var state by remember { mutableStateOf<String?>(null) } // null busy, "" sent, else error
    LaunchedEffect(code) {
        vm.act(onError = { state = texts(it) }) { vm.repo.requestJoin(code); state = "" }
    }
    ScreenScaffold(title = stringResource(R.string.join_group), onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(sp.xl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            when (val s = state) {
                null -> CircularProgressIndicator()
                "" -> {
                    Icon(Icons.Outlined.Check, null, Modifier.size(Dimens.iconLarge), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(sp.m))
                    Text(stringResource(R.string.join_sent_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.join_sent_body), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> Text(s, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.testTag("join_error"))
            }
            Spacer(Modifier.height(sp.xl))
            OutlinedButton(onClick = { nav.popBackStack() }) { Text(stringResource(R.string.close)) }
        }
    }
}

/** New group: pick people you already chat with, then name it. */
@Composable
fun NewGroupScreen(vm: AppVm) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val sp = LocalSpacing.current
    val texts = problemTexts()
    val chats by vm.chats.collectAsStateWithLifecycle()
    var people by remember { mutableStateOf<List<UserEntity>>(emptyList()) }
    val picked = remember { mutableStateListOf<String>() }
    var name by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val app = vm.getApplication<com.sushant.chatone.App>()
    LaunchedEffect(chats) {
        val ids = chats.mapNotNull { it.otherUserId }.distinct()
        people = app.db.users().getAll(ids).sortedBy { it.displayName.lowercase() }
    }
    ScreenScaffold(
        title = stringResource(R.string.new_group), onBack = { nav.popBackStack() },
        fab = {
            ExtendedFloatingActionButton(
                onClick = {
                    tried = true
                    if (name.isBlank() || picked.isEmpty() || busy) return@ExtendedFloatingActionButton
                    busy = true
                    vm.act(onError = { busy = false; snack.show(texts(it)) }) {
                        val id = vm.repo.createGroup(name, picked.toList())
                        busy = false
                        nav.navigate("chat/$id") { popUpTo("newgroup") { inclusive = true } }
                    }
                },
                icon = { if (busy) CircularProgressIndicator(Modifier.size(Dimens.progressSmall)) else Icon(Icons.Outlined.Check, null) },
                text = { Text(stringResource(R.string.create_group)) },
                modifier = Modifier.testTag("create_group"),
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                name, { name = it.take(MAX_GROUP_NAME) }, Modifier.fillMaxWidth().padding(horizontal = sp.l).testTag("group_name"),
                label = { Text(stringResource(R.string.group_name)) }, singleLine = true,
                isError = tried && name.isBlank(),
                supportingText = {
                    Text(
                        if (tried && picked.isEmpty()) stringResource(R.string.group_pick_someone)
                        else stringResource(R.string.group_picked, picked.size),
                    )
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            if (people.isEmpty()) {
                EmptyState(EmptyType.FIRST_TIME, stringResource(R.string.group_nobody_title), stringResource(R.string.group_nobody_body), icon = Icons.Outlined.MarkChatUnread)
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(people, key = { it.id }) { u ->
                        val on = u.id in picked
                        val toggle = { if (on) picked.remove(u.id) else if (picked.size < MAX_GROUP - 1) picked.add(u.id) else Unit }
                        PersonRow(u, trailing = { Checkbox(checked = on, onCheckedChange = { toggle() }) }) { toggle() }
                    }
                }
            }
        }
    }
}

/** Strangers' first messages wait here until accepted. */
@Composable
fun RequestsScreen(vm: AppVm) {
    val nav = LocalNav.current
    val requests by vm.requests.collectAsStateWithLifecycle()
    ScreenScaffold(title = stringResource(R.string.requests_title), onBack = { nav.popBackStack() }) { pad ->
        if (requests.isEmpty()) {
            EmptyState(EmptyType.CLEARED, stringResource(R.string.requests_empty_title), stringResource(R.string.requests_empty_body), icon = Icons.Outlined.MarkChatUnread, modifier = Modifier.padding(pad))
        } else {
            LazyColumn(Modifier.padding(pad).fillMaxSize()) {
                items(requests, key = { it.id }) { c -> ChatRow(c, null, onClick = { nav.go("chat/${c.id}") }, onLongClick = {}) }
            }
        }
    }
}

private const val MAX_GROUP_NAME = 60
private const val MAX_GROUP = 50
