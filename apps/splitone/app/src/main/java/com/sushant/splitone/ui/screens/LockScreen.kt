package com.sushant.splitone.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.sushant.splitone.R
import com.sushant.splitone.ui.components.AccentButton
import com.sushant.splitone.ui.theme.Dimens
import com.sushant.splitone.ui.theme.LocalSpacing

/** App lock: covers everything until fingerprint / screen lock succeeds. Back closes the app. */
@Composable
fun LockScreen(onUnlock: () -> Unit, onBack: () -> Unit) {
    val sp = LocalSpacing.current
    BackHandler(onBack = onBack)
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(sp.xl).testTag("lock_screen"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(Dimens.iconLarge))
        Spacer(Modifier.height(sp.l))
        Wordmark()
        Spacer(Modifier.height(sp.s))
        Text(stringResource(R.string.lock_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(sp.xl))
        AccentButton(stringResource(R.string.unlock), null, Modifier.testTag("unlock")) { onUnlock() }
    }
}
