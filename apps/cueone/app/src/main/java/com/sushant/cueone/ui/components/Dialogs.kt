@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.sushant.cueone.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign

@Composable
fun ConfirmDialog(
    title: String, body: String, yes: String, no: String, @DrawableRes icon: Int? = null, danger: Boolean = false,
    onDismiss: () -> Unit, onNo: () -> Unit = onDismiss, onYes: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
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
