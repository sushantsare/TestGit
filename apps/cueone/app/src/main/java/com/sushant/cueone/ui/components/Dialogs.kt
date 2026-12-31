@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.sushant.cueone.ui.components

import android.view.KeyEvent
import android.view.Window
import androidx.annotation.DrawableRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.DialogWindowProvider
import com.sushant.cueone.BuildConfig

@Composable
fun ConfirmDialog(
    title: String, body: String, yes: String, no: String, @DrawableRes icon: Int? = null, danger: Boolean = false,
    onDismiss: () -> Unit, onNo: () -> Unit = onDismiss, onYes: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss, modifier = Modifier.testIds(),
        containerColor = cs.surfaceContainerHigh,
        icon = icon?.let { { Icon(painterResource(it), null, tint = cs.primary) } },
        title = { Text(title, style = MaterialTheme.typography.titleLarge, textAlign = if (icon != null) TextAlign.Center else TextAlign.Start) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            MainButton(yes, "dialog_yes", colors = if (danger) ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError) else ButtonDefaults.buttonColors(), onClick = onYes)
        },
        dismissButton = { QuietButton(no, "dialog_no", onClick = onNo) },
    )
}

/** Pop-ups and sheets live in their own window: test builds name their parts there too. */
fun Modifier.testIds(): Modifier = semantics { testTagsAsResourceId = BuildConfig.DEBUG }

/** A pop-up has its own window and gets the key presses instead of the app. Put this inside one to see them first. */
@Composable
fun DialogKeys(onKey: (KeyEvent) -> Boolean) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val now by rememberUpdatedState(onKey)
    DisposableEffect(window) {
        val before = window.callback
        window.callback = object : Window.Callback by before {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean = now(event) || before.dispatchKeyEvent(event)
        }
        onDispose { window.callback = before }
    }
}
