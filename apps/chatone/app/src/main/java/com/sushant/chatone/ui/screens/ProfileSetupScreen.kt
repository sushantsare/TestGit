package com.sushant.chatone.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.sushant.chatone.R
import com.sushant.chatone.ui.AppVm
import com.sushant.chatone.ui.LocalSnack
import com.sushant.chatone.ui.UsernameRules
import com.sushant.chatone.ui.components.Avatar
import com.sushant.chatone.ui.problemTexts
import com.sushant.chatone.ui.theme.Dimens
import com.sushant.chatone.ui.theme.LocalSpacing
import kotlinx.coroutines.delay

/** First sign-in: name and a unique @username (checked live). */
@Composable
fun ProfileSetupScreen(vm: AppVm, email: String?) {
    val sp = LocalSpacing.current
    val snack = LocalSnack.current
    val texts = problemTexts()
    var name by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf(email?.substringBefore('@')?.let(::suggest).orEmpty()) }
    var taken by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var busy by rememberSaveable { mutableStateOf(false) }
    val u = UsernameRules.normalise(username)

    LaunchedEffect(u) {
        taken = null
        if (!UsernameRules.valid(u)) return@LaunchedEffect
        delay(CHECK_DELAY_MS)
        taken = runCatching { vm.repo.usernameTaken(u) }.getOrNull()
    }
    val nameOk = name.isNotBlank()
    val userOk = UsernameRules.valid(u) && taken == false
    val save: () -> Unit = {
        tried = true
        if (nameOk && userOk && !busy) {
            busy = true
            vm.act(onError = { busy = false; snack.show(texts(it)) }, onDone = { busy = false }) { vm.repo.createProfile(u, name) }
        }
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = sp.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(sp.xxl))
        Text(stringResource(R.string.profile_setup_title), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(sp.s))
        Text(
            stringResource(R.string.profile_setup_body), style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(sp.xl))
        Avatar(name.ifBlank { "?" }, u.ifEmpty { "me" }, Dimens.avatarLarge)
        Spacer(Modifier.height(sp.xl))
        Column(Modifier.widthIn(max = Dimens.formMaxWidth).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(sp.m)) {
            OutlinedTextField(
                name, { name = it.take(MAX_NAME) }, Modifier.fillMaxWidth().testTag("display_name"),
                label = { Text(stringResource(R.string.display_name)) }, singleLine = true,
                isError = tried && !nameOk,
                supportingText = if (tried && !nameOk) { { Text(stringResource(R.string.name_needed)) } } else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            )
            OutlinedTextField(
                username, { username = it.take(MAX_USER + 1).lowercase().filter { c -> c.isLetterOrDigit() || c == '_' || c == '.' } },
                Modifier.fillMaxWidth().testTag("username"),
                label = { Text(stringResource(R.string.username)) }, singleLine = true, prefix = { Text("@") },
                isError = (tried || u.isNotEmpty()) && (!UsernameRules.valid(u) || taken == true),
                supportingText = {
                    Text(
                        stringResource(
                            when {
                                u.isNotEmpty() && !UsernameRules.valid(u) -> R.string.username_rule
                                taken == true -> R.string.err_username_taken
                                taken == false -> R.string.username_free
                                else -> R.string.username_rule
                            },
                        ),
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
            )
            Button(onClick = save, modifier = Modifier.fillMaxWidth().height(Dimens.touchTarget).testTag("save_profile")) {
                if (busy) CircularProgressIndicator(Modifier.size(Dimens.progressSmall), color = MaterialTheme.colorScheme.onPrimary)
                else Text(stringResource(R.string.continue_action))
            }
            TextButton(
                onClick = { vm.act(onError = {}) { vm.repo.signOut() } },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) { Text(stringResource(R.string.use_other_account)) }
        }
    }
}

private fun suggest(s: String) = s.lowercase().filter { it.isLetterOrDigit() || it == '_' || it == '.' }.take(MAX_USER)
private const val MAX_NAME = 40
private const val MAX_USER = 24
private const val CHECK_DELAY_MS = 400L
