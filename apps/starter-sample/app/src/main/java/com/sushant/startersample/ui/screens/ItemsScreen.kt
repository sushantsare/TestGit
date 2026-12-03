package com.sushant.startersample.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.startersample.R
import com.sushant.startersample.data.Item
import com.sushant.startersample.ui.AppVm
import com.sushant.startersample.ui.ItemRules
import com.sushant.startersample.ui.LocalSnack
import com.sushant.startersample.ui.TitleError
import com.sushant.startersample.ui.components.AppCard
import com.sushant.startersample.ui.components.EmptyState
import com.sushant.startersample.ui.components.EmptyType
import com.sushant.startersample.ui.components.ScreenScaffold
import com.sushant.startersample.ui.components.rememberHaptics
import com.sushant.startersample.ui.theme.LocalSpacing

@Composable
fun ItemsScreen(vm: AppVm, openAdd: Boolean) {
    val items by vm.items.collectAsStateWithLifecycle()
    val snack = LocalSnack.current
    val haptics = rememberHaptics()
    var adding by rememberSaveable { mutableStateOf(openAdd) }
    val deleted = stringResource(R.string.item_deleted)
    val undo = stringResource(R.string.undo)
    ScreenScaffold(
        stringResource(R.string.tab_items),
        fab = {
            ExtendedFloatingActionButton(
                onClick = { adding = true }, icon = { Icon(Icons.Outlined.Add, null) },
                text = { Text(stringResource(R.string.item_add)) }, modifier = Modifier.testTag("fab_add"),
            )
        },
    ) { pad ->
        ItemsContent(items, pad, onAdd = { adding = true }) { item ->
            // reversible single delete: instant + Undo (no dialog) — designer §17 matrix
            vm.delete(item)
            haptics.confirm()
            snack.show(deleted, undo) { vm.restore(item) }
        }
    }
    if (adding) {
        AddItemDialog(onDismiss = { adding = false }) { title, note ->
            vm.save(title, note)
            haptics.confirm()
            adding = false
        }
    }
}

/** Stateless list (used by the screen and by the Roborazzi screenshot tests). */
@Composable
fun ItemsContent(items: List<Item>, pad: PaddingValues, onAdd: () -> Unit, onDelete: (Item) -> Unit) {
    val sp = LocalSpacing.current
    if (items.isEmpty()) {
        EmptyState(
            EmptyType.FIRST_TIME, stringResource(R.string.items_empty_title), stringResource(R.string.items_empty_body),
            icon = Icons.Outlined.Inventory2, actionLabel = stringResource(R.string.item_add), onAction = onAdd,
            modifier = Modifier.padding(pad),
        )
        return
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(pad).testTag("items_list"),
        contentPadding = PaddingValues(start = sp.screen, end = sp.screen, bottom = sp.huge + sp.xxl),
    ) {
        item(key = "card") {
            AppCard(Modifier.fillMaxWidth()) {
                items.forEach { item ->
                    ListItem(
                        headlineContent = { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = item.note.takeIf { it.isNotBlank() }?.let { n -> { Text(n, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
                        trailingContent = {
                            IconButton(onClick = { onDelete(item) }, modifier = Modifier.testTag("delete_${item.id}")) {
                                Icon(Icons.Outlined.Delete, stringResource(R.string.cd_delete_item, item.title))
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0f)),
                        modifier = Modifier.testTag("item_${item.id}"),
                    )
                }
            }
        }
    }
}

/**
 * Form rule (one for every app): Save is always enabled. Tapping it with invalid input shows the error under the
 * field, moves focus there and announces it; nothing is saved. Errors appear only after a save attempt.
 */
@Composable
private fun AddItemDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val haptics = rememberHaptics()
    val error = if (tried) ItemRules.titleError(title) else null
    val errorText = when (error) {
        TitleError.EMPTY -> stringResource(R.string.item_title_error_empty)
        TitleError.TOO_LONG -> stringResource(R.string.item_title_error_long, ItemRules.MAX_TITLE)
        null -> null
    }
    var focusTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(focusTick) { if (focusTick > 0) focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.item_add)) },
        text = {
            Column {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text(stringResource(R.string.item_title)) },
                    isError = errorText != null,
                    supportingText = errorText?.let { t -> { Text(t, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("field_title"),
                )
                Spacer(Modifier.height(LocalSpacing.current.s))
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text(stringResource(R.string.item_note_optional)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().testTag("field_note"),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                tried = true
                if (ItemRules.titleError(title) == null) onSave(title, note) else { haptics.reject(); focusTick++ }
            }, modifier = Modifier.testTag("save")) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.testTag("cancel")) { Text(stringResource(R.string.cancel)) } },
    )
}
