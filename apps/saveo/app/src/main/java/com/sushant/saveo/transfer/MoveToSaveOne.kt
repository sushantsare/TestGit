package com.sushant.saveo.transfer

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.sushant.saveo.R
import com.sushant.saveo.ui.MainViewModel
import kotlinx.coroutines.launch

/** Starts the one-tap move. Returns a function to call; SaveOne reports how many saves it took. */
@Composable
fun rememberMoveToSaveOne(vm: MainViewModel): () -> Unit {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val nothing = stringResource(R.string.move_nothing)
    val failed = stringResource(R.string.move_failed)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val n = r.data?.getIntExtra("count", 0) ?: 0
            vm.showSnack(ctx.resources.getQuantityString(R.plurals.move_done, n, n))
        }
    }
    return {
        scope.launch {
            val items = vm.repo.allSavedForTransfer()
            val i = Transfer.intent(ctx, items)
            if (i == null) vm.showSnack(nothing)
            else runCatching { launcher.launch(i) }.onFailure { vm.showSnack(failed) }
        }
    }
}

/** Shown once when SaveOne is installed: offers the move straight away. */
@Composable
fun MoveToSaveOneOffer(vm: MainViewModel) {
    val ctx = LocalContext.current
    var show by remember { mutableStateOf(Transfer.installed(ctx) && !vm.repo.prefs.moveOffered) }
    val move = rememberMoveToSaveOne(vm)
    if (show) AlertDialog(
        onDismissRequest = { show = false; vm.repo.prefs.moveOffered = true },
        title = { Text(stringResource(R.string.move_title)) },
        text = { Text(stringResource(R.string.move_body)) },
        confirmButton = {
            TextButton(onClick = { show = false; vm.repo.prefs.moveOffered = true; move() }, modifier = Modifier.testTag("move_now")) {
                Text(stringResource(R.string.move_now))
            }
        },
        dismissButton = { TextButton(onClick = { show = false; vm.repo.prefs.moveOffered = true }) { Text(stringResource(R.string.not_now)) } },
    )
}
