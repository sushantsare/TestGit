package com.sushant.vidone.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.sushant.vidone.R
import com.sushant.vidone.data.*
import com.sushant.vidone.playback.PlayItem
import com.sushant.vidone.ui.*
import com.sushant.vidone.ui.components.*
import com.sushant.vidone.ui.theme.Dimens
import com.sushant.vidone.ui.theme.LocalVp
import com.sushant.vidone.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun looksLikeUrl(s: String): Boolean {
    val t = s.trim().lowercase()
    return (t.startsWith("http://") || t.startsWith("https://") || t.startsWith("rtsp://") || t.startsWith("rtmp://")) && t.length > 10 && ' ' !in t
}

@UnstableApi
@Composable
fun NetworkScreen(vm: MainVm) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val urls by vm.urls.collectAsStateWithLifecycle()
    val servers by vm.servers.collectAsStateWithLifecycle()
    var url by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf(false) }
    var help by remember { mutableStateOf(false) }
    val bad = tried && !looksLikeUrl(url)
    TabScaffold(vm, "network", topBar = { TabTopBar(stringResource(R.string.network)) { IconButton(onClick = { help = true }) { Icon(Icons.Outlined.HelpOutline, stringResource(R.string.help)) } } }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = Space.xl)) {
            item { GroupTitle(stringResource(R.string.play_link)) }
            item {
                OutlinedTextField(url, { url = it.trim() }, label = { Text(stringResource(R.string.video_link)) }, singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Link, null) },
                    trailingIcon = { if (url.isNotEmpty()) IconButton(onClick = { url = ""; tried = false }) { Icon(Icons.Outlined.Close, stringResource(R.string.clear)) } },
                    isError = bad, supportingText = { Text(if (bad) stringResource(R.string.link_bad) else stringResource(R.string.link_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { tried = true; if (looksLikeUrl(url)) vm.playUrl(ctx, url) }),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Space.l).testTag("urlField"))
            }
            item {
                Button(onClick = { tried = true; if (looksLikeUrl(url)) vm.playUrl(ctx, url) }, enabled = url.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = LocalVp.current.saffron, contentColor = LocalVp.current.onSaffron),
                    modifier = Modifier.fillMaxWidth().padding(Space.l, (Space.xs + Space.xxs)).heightIn(min = Dimens.touchTarget).testTag("playLink")) {
                    Icon(Icons.Outlined.PlayArrow, null); Spacer(Modifier.width((Space.xs + Space.xxs))); Text(stringResource(R.string.play_link_btn))
                }
            }
            if (urls.isNotEmpty()) {
                item { GroupTitle(stringResource(R.string.recent_links)) }
                items(urls, key = { it.url }) { u ->
                    var menu by remember { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth().clickable { vm.playUrl(ctx, u.url) }.heightIn(min = Dimens.searchBarHeight).padding(start = Space.xl, end = Space.s), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.width(Space.l))
                        Column(Modifier.weight(1f)) {
                            Text(u.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(u.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_options)) }
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.edit_link)) }, onClick = { menu = false; url = u.url })
                                DropdownMenuItem(text = { Text(stringResource(R.string.remove)) }, onClick = { menu = false; vm.deleteUrl(u.url) })
                            }
                        }
                    }
                }
            }
            item { GroupTitle(stringResource(R.string.computers_wifi)) }
            item {
                VpCard(Modifier.padding(horizontal = Space.l).fillMaxWidth()) {
                    servers.forEach { sv ->
                        Row(Modifier.fillMaxWidth().clickable { nav.navigate("smb/${sv.id}?path=") }.heightIn(min = Space.huge).padding(start = Space.l, end = Space.xs).testTag("server:${sv.name}"),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(Dimens.avatar), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Computer, null, tint = LocalVp.current.onInfo)
                            }
                            Spacer(Modifier.width(Space.m))
                            Column(Modifier.weight(1f)) {
                                Text(sv.name, style = MaterialTheme.typography.titleMedium)
                                Text("\\\\${sv.host}\\${sv.share}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { nav.navigate("addserver?id=${sv.id}") }) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit_x, sv.name)) }
                        }
                        HorizontalDivider(color = LocalVp.current.cardBorder)
                    }
                    Row(Modifier.fillMaxWidth().clickable { nav.navigate("addserver?id=0") }.heightIn(min = Dimens.searchBarHeight).padding(horizontal = Space.l).testTag("addComputer"), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Add, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(Space.m))
                        Text(stringResource(R.string.add_computer), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
    if (help) {
        AlertDialog(onDismissRequest = { help = false }, title = { Text(stringResource(R.string.network_help_t)) }, text = { Text(stringResource(R.string.network_help_b)) },
            confirmButton = { TextButton(onClick = { help = false }) { Text(stringResource(R.string.close)) } })
    }
}

@UnstableApi
@Composable
fun AddServerScreen(vm: MainVm, id: Long) {
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val servers by vm.servers.collectAsStateWithLifecycle()
    val existing = servers.firstOrNull { it.id == id }
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var host by rememberSaveable(existing?.id) { mutableStateOf(existing?.host ?: "") }
    var share by rememberSaveable(existing?.id) { mutableStateOf(existing?.share ?: "") }
    var user by rememberSaveable(existing?.id) { mutableStateOf(existing?.username ?: "") }
    var pass by rememberSaveable(existing?.id) { mutableStateOf(existing?.let { Vault.decrypt(it.passwordEnc) } ?: "") }
    var save by rememberSaveable(existing?.id) { mutableStateOf(existing?.savePassword ?: true) }
    var show by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var confirmDel by remember { mutableStateOf(false) }
    fun entity() = SmbServerEntity(existing?.id ?: 0, name.trim().ifEmpty { host.trim() }, host.trim(), share.trim().trim('\\', '/'), user.trim(), if (save) Vault.encrypt(pass) else "", save)
    val okFields = host.isNotBlank() && share.isNotBlank()
    InnerScaffold(stringResource(if (existing == null) R.string.add_computer else R.string.edit_computer), actions = {
        if (existing != null) IconButton(onClick = { confirmDel = true }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.l).imePadding()) {
            Text(stringResource(R.string.add_computer_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(Space.xs, Space.xs, Space.xs, (Space.m + Space.xxs)))
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.name_optional)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(Space.s))
            OutlinedTextField(host, { host = it.trim() }, label = { Text(stringResource(R.string.computer_ip)) }, singleLine = true, leadingIcon = { Icon(Icons.Outlined.Computer, null) },
                isError = tried && host.isBlank(), supportingText = { Text(if (tried && host.isBlank()) stringResource(R.string.need_ip) else stringResource(R.string.ip_hint)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth().testTag("host"))
            OutlinedTextField(share, { share = it }, label = { Text(stringResource(R.string.shared_folder)) }, singleLine = true, leadingIcon = { Icon(Icons.Outlined.Folder, null) },
                isError = tried && share.isBlank(), supportingText = { Text(if (tried && share.isBlank()) stringResource(R.string.need_share) else stringResource(R.string.share_hint)) },
                modifier = Modifier.fillMaxWidth().testTag("share"))
            OutlinedTextField(user, { user = it }, label = { Text(stringResource(R.string.username)) }, singleLine = true, leadingIcon = { Icon(Icons.Outlined.Person, null) },
                supportingText = { Text(stringResource(R.string.username_hint)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(pass, { pass = it }, label = { Text(stringResource(R.string.password)) }, singleLine = true, leadingIcon = { Icon(Icons.Outlined.Key, null) },
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { IconButton(onClick = { show = !show }) { Icon(if (show) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, stringResource(if (show) R.string.hide_password else R.string.show_password)) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
            SettingRow(null, stringResource(R.string.save_password), stringResource(R.string.save_password_b), checked = save) { save = !save }
            Row(Modifier.fillMaxWidth().padding(vertical = (Space.s + Space.xxs)), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                OutlinedButton(onClick = {
                    tried = true; if (!okFields) return@OutlinedButton
                    testing = true; result = null
                    scope.launch {
                        result = withContext(Dispatchers.IO) { runCatching { SmbPool.test(entity(), pass) } }.fold({ true to it.toString() }, { false to (it.message ?: "Couldn't connect") })
                        testing = false
                    }
                }, enabled = !testing, modifier = Modifier.weight(1f).heightIn(min = Dimens.touchTarget).testTag("testConn")) {
                    if (testing) CircularProgressIndicator(Modifier.size(Dimens.iconSmall), strokeWidth = Space.xxs) else Text(stringResource(R.string.test_connection))
                }
                Button(onClick = {
                    tried = true; if (!okFields) return@Button
                    vm.saveServer(entity()) { newId -> nav.popBackStack(); if (existing == null) nav.navigate("smb/$newId?path=") }
                }, modifier = Modifier.weight(1f).heightIn(min = Dimens.touchTarget).testTag("saveServer")) { Text(stringResource(R.string.save)) }
            }
            result?.let { (ok, msg) ->
                Surface(color = if (ok) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(Space.m), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(Space.m), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline, null,
                            tint = if (ok) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer)
                        Spacer(Modifier.width(Space.s))
                        Text(if (ok) (msg.toIntOrNull() ?: 0).let { n -> androidx.compose.ui.res.pluralStringResource(R.plurals.connected_n, n, n) } else msg, style = MaterialTheme.typography.bodyMedium,
                            color = if (ok) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
            Spacer(Modifier.height(Space.xl))
        }
    }
    if (confirmDel && existing != null) {
        ConfirmDialog(stringResource(R.string.remove_computer_q), stringResource(R.string.remove_computer_b), stringResource(R.string.remove), onDismiss = { confirmDel = false }) {
            vm.deleteServer(existing.id); confirmDel = false; nav.popBackStack()
        }
    }
}

@UnstableApi
@Composable
fun SmbBrowseScreen(vm: MainVm, id: Long, path: String) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val servers by vm.servers.collectAsStateWithLifecycle()
    val server = servers.firstOrNull { it.id == id }
    var entries by remember { mutableStateOf<List<SmbEntry>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    val states by vm.states.collectAsStateWithLifecycle()
    LaunchedEffect(server, path, reload) {
        val s = server ?: return@LaunchedEffect
        error = null; entries = null
        val r = withContext(Dispatchers.IO) {
            runCatching {
                val base = splitShare(s.share).second
                val full = listOf(base, path).filter { it.isNotEmpty() }.joinToString("/")
                SmbPool.list(SmbPool.share(s), full).map { e -> e.copy(path = if (base.isEmpty()) e.path else e.path.removePrefix("$base/")) }
            }
        }
        r.onSuccess { entries = it }.onFailure { error = SmbPool.plain(it) }
    }
    val title = if (path.isEmpty()) server?.name ?: "" else Fmt.folderName(path)
    InnerScaffold(title) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Text(listOf(server?.name ?: "", server?.share ?: "").plus(path.split('/').filter { it.isNotEmpty() }).joinToString("  ›  "),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(Dimens.iconSmall, 0.dp, Dimens.iconSmall, (Space.s + Space.xxs)))
            when {
                error != null -> EmptyState(Icons.Outlined.WifiOff, stringResource(R.string.cant_reach_t), error!!, Modifier.padding(top = Space.xl), action = stringResource(R.string.retry), onAction = { reload++ })

                entries == null -> Box(Modifier.fillMaxWidth().padding(Dimens.avatar), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

                entries!!.isEmpty() -> EmptyState(Icons.Outlined.FolderOpen, stringResource(R.string.no_videos_here_t), stringResource(R.string.no_videos_here_b), Modifier.padding(top = Space.xl))

                else -> {
                    val list = entries!!
                    val vids = list.filter { !it.isDir && Scanner.isVideo(it.name) }
                    val items = vids.map { e ->
                        val key = SmbPool.uri(id, e.path).toString()
                        PlayItem(key, key, Fmt.titleOf(e.name), "", 0, isStream = true)
                    }
                    LazyColumn(contentPadding = PaddingValues(bottom = Space.xl)) {
                        items(list.filter { it.isDir }, key = { "d" + it.path }) { d ->
                            Row(Modifier.fillMaxWidth().clickable { nav.navigate("smb/$id?path=" + enc(d.path)) }.heightIn(min = Dimens.tileH).padding(horizontal = Dimens.iconSmall), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Folder, null, tint = MaterialTheme.colorScheme.onSecondaryContainer); Spacer(Modifier.width(Space.l))
                                Text(d.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        items(vids, key = { "v" + it.path }) { e ->
                            val key = SmbPool.uri(id, e.path).toString()
                            val st = states.firstOrNull { it.key == key }
                            Row(Modifier.fillMaxWidth().clickable { vm.playItems(ctx, items, vids.indexOf(e)) }.heightIn(min = Space.huge).padding(horizontal = Dimens.iconSmall), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Movie, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(Space.l))
                                Column(Modifier.weight(1f)) {
                                    Text(Fmt.titleOf(e.name), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(listOfNotNull(Fmt.size(e.size), st?.let { if (it.watched) stringResource(R.string.watched) else stringResource(R.string.stopped_at, Fmt.duration(it.positionMs)) }).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
