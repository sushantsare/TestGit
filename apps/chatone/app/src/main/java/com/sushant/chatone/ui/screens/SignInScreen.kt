package com.sushant.chatone.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import com.sushant.chatone.R
import com.sushant.chatone.ui.AppVm
import com.sushant.chatone.ui.LocalSnack
import com.sushant.chatone.ui.components.SegmentRow
import com.sushant.chatone.ui.problemTexts
import com.sushant.chatone.ui.theme.Dimens
import com.sushant.chatone.ui.theme.LocalSpacing

/** Email + password sign-in and account creation (Google sign-in appears once its client is set up). */
@Composable
fun SignInScreen(vm: AppVm) {
    val sp = LocalSpacing.current
    val snack = LocalSnack.current
    var mode by rememberSaveable { mutableStateOf(0) } // 0 sign in, 1 create account
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var show by rememberSaveable { mutableStateOf(false) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var busy by rememberSaveable { mutableStateOf(false) }
    val pwFocus = androidx.compose.runtime.remember { FocusRequester() }
    val texts = problemTexts()
    val enterEmail = stringResource(R.string.enter_email_first)
    val resetSent = stringResource(R.string.reset_sent)

    val emailOk = EMAIL.matches(email.trim())
    val pwOk = password.length >= MIN_PASSWORD
    val submit: () -> Unit = {
        tried = true
        if (emailOk && pwOk && !busy) {
            busy = true
            vm.act(
                onError = { p -> busy = false; snack.show(texts(p)) },
                onDone = { busy = false },
            ) { if (mode == 0) vm.repo.signIn(email, password) else vm.repo.signUp(email, password) }
        }
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = sp.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(sp.huge))
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(Dimens.appIcon))
        Text(stringResource(R.string.signin_title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(sp.s))
        Text(
            stringResource(R.string.signin_body), style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(sp.xl))
        Column(Modifier.widthIn(max = Dimens.formMaxWidth).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(sp.m)) {
            SegmentRow(listOf(stringResource(R.string.signin_tab), stringResource(R.string.signup_tab)), mode, "auth_mode") { mode = it; tried = false }
            OutlinedTextField(
                email, { email = it.take(MAX_EMAIL) }, Modifier.fillMaxWidth().testTag("email"),
                label = { Text(stringResource(R.string.email)) }, singleLine = true,
                isError = tried && !emailOk,
                supportingText = if (tried && !emailOk) { { Text(stringResource(R.string.email_invalid)) } } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { pwFocus.requestFocus() }),
            )
            OutlinedTextField(
                password, { password = it.take(MAX_PASSWORD) }, Modifier.fillMaxWidth().focusRequester(pwFocus).testTag("password"),
                label = { Text(stringResource(R.string.password)) }, singleLine = true,
                isError = tried && !pwOk,
                supportingText = if (mode == 1 || (tried && !pwOk)) { { Text(stringResource(R.string.password_rule, MIN_PASSWORD)) } } else null,
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { show = !show }) {
                        Icon(
                            if (show) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            stringResource(if (show) R.string.hide_password else R.string.show_password),
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
            Button(onClick = submit, modifier = Modifier.fillMaxWidth().height(Dimens.touchTarget).testTag("submit")) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(Dimens.progressSmall), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(stringResource(if (mode == 0) R.string.signin_action else R.string.signup_action))
                }
            }
            if (mode == 0) {
                TextButton(
                    onClick = {
                        if (!emailOk) { tried = true; snack.show(enterEmail); return@TextButton }
                        vm.act(onError = { snack.show(texts(it)) }, onDone = { snack.show(resetSent) }) { vm.repo.sendPasswordReset(email) }
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally).testTag("forgot"),
                ) { Text(stringResource(R.string.forgot_password)) }
            }
        }
        Spacer(Modifier.height(sp.xl))
    }
}


private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
private const val MIN_PASSWORD = 8
private const val MAX_PASSWORD = 72
private const val MAX_EMAIL = 120
