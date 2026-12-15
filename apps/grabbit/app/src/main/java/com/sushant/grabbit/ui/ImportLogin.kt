package com.sushant.grabbit.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.sushant.grabbit.data.Cookies
import com.sushant.grabbit.data.Sites

/**
 * Brings in a login from a computer's browser, for when logging in inside Grabbit doesn't work
 * (Instagram holding the login, a loop). Accepts a cookies.txt file, a cookie line, or Instagram's session code.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportLoginDialog(onDone: (String?) -> Unit) {
    val ctx = LocalContext.current
    val sites = remember { Sites.logins.filter { it.key in setOf("instagram", "facebook", "threads", "x", "youtube") } }
    var site by remember { mutableStateOf(sites.first()) }
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runCatching {
            ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty().take(400_000)
        }.onSuccess { text = it; error = null }.onFailure { error = "Couldn't read that file." }
    }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text("Import a login") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Log in to the site on a computer, then save your login with a browser extension such as \"Get cookies.txt LOCALLY\" " +
                        "and open the file here. For Instagram you can also paste just the sessionid value.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sites.forEach { s ->
                        FilterChip(s == site, { site = s; error = null }, label = { Text(s.name) },
                            modifier = Modifier.testTag("imp_${s.key}"))
                    }
                }
                OutlinedButton(onClick = { pick.launch(arrayOf("text/*", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Choose cookies.txt file")
                }
                OutlinedTextField(
                    text, { text = it; error = null },
                    label = { Text("…or paste it here") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp, max = 180.dp).testTag("importField"),
                    isError = error != null,
                    supportingText = { error?.let { Text(it) } },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val n = Cookies.import(site, text)
                if (n > 0) onDone("Imported your ${site.name} login") else
                    error = "No ${site.name} login found in that. It must include \"${site.session}\"."
            }, enabled = text.isNotBlank(), modifier = Modifier.testTag("importOk")) { Text("Import") }
        },
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text("Cancel") } },
    )
}
