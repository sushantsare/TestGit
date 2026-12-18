package com.sushant.grabbit.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sushant.grabbit.data.Sites
import com.sushant.grabbit.engine.FormatCheck
import com.sushant.grabbit.ui.components.Loading
import kotlinx.coroutines.launch

/** Settings → Check YouTube formats: one link, every way Grabbit can ask, one report to share. */
@Composable
fun FormatCheckDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var link by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var step by remember { mutableStateOf("") }
    var report by remember { mutableStateOf<String?>(null) }
    val valid = Sites.siteName(link.trim()) == "YouTube"

    AlertDialog(
        onDismissRequest = { if (!running) onDismiss() },
        title = { Text("Check YouTube formats") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    report != null -> Text(
                        report!!, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 14.sp,
                        modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()).testTag("fcReport"),
                    )
                    running -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Loading(Modifier.size(40.dp))
                        Text(step, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("fcStep"))
                    }
                    else -> {
                        Text("Paste a YouTube or YouTube Music link. Grabbit asks YouTube for its formats in every way it can " +
                            "and puts what came back in one report you can share.", style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(
                            link, { link = it }, singleLine = true, label = { Text("YouTube link") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier.fillMaxWidth().testTag("fcLink"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            when {
                report != null -> Button(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Grabbit format check")
                        putExtra(Intent.EXTRA_TEXT, report)
                    }
                    runCatching { ctx.startActivity(Intent.createChooser(send, "Share report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }, modifier = Modifier.testTag("fcShare")) { Text("Share report") }
                !running -> Button(onClick = {
                    running = true
                    scope.launch {
                        report = runCatching { FormatCheck.run(ctx.applicationContext, link.trim()) { step = it } }
                            .getOrElse { "The check failed: ${it.message}" }
                        running = false
                    }
                }, enabled = valid, modifier = Modifier.testTag("fcRun")) { Text("Check") }
            }
        },
        dismissButton = { if (!running) TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
