package com.sushant.omr.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

@Composable
fun ConfirmDialog(title: String, body: String, yes: String, no: String, danger: Boolean = false, onDismiss: () -> Unit, onYes: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surfaceContainerHigh,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = { Text(body, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            Button(
                onClick = onYes, modifier = Modifier.testTag("dialog_yes"),
                colors = if (danger) ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError) else ButtonDefaults.buttonColors(),
            ) { Text(yes, style = MaterialTheme.typography.labelMedium) }
        },
        dismissButton = { QuietButton(no, "dialog_no", onClick = onDismiss) },
    )
}
