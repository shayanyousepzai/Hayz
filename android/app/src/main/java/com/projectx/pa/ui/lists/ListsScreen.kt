package com.projectx.pa.ui.lists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.lists.ListItem
import com.projectx.pa.lists.ListProblem
import com.projectx.pa.lists.ListsState
import com.projectx.pa.lists.MAX_LIST_ITEM_CHARS
import com.projectx.pa.lists.usableListItem
import com.projectx.pa.lists.usableListName
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.EmptyNote
import com.projectx.pa.ui.common.GlassRow
import com.projectx.pa.ui.common.GradientButton
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.theme.BrandTheme

/**
 * Your lists: one list at a time, chosen at the top. Tapping an item ticks it off; ticked items stay
 * until "Clear ticked". Built from the shared pieces in ui/common, so a new look reaches it too.
 */
@Composable
fun ListsScreen(
    state: ListsState,
    onAdd: (list: String, text: String) -> Unit,
    onTick: (id: Long, done: Boolean) -> Unit,
    onDelete: (Long) -> Unit,
    onClearDone: (String) -> Unit,
    onDeleteList: (String) -> Unit,
    onBack: () -> Unit,
) {
    val names = state.names
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    // A list just named has no items yet, so it is shown from its name until its first item is added.
    var newList by rememberSaveable { mutableStateOf<String?>(null) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var named by rememberSaveable { mutableStateOf("") }
    var typed by rememberSaveable { mutableStateOf("") }
    var deletingList by rememberSaveable { mutableStateOf(false) }
    val showing = chosen?.takeIf { it in names || it == newList } ?: names.firstOrNull()

    SignalScreen {
        BackBar(stringResource(R.string.screen_lists), onBack) {
            if (showing != null && showing in names) {
                TextButton(onClick = { deletingList = true }) { Text(stringResource(R.string.button_delete_list)) }
            }
        }
        state.problem?.let { problem ->
            Text(
                stringResource(
                    when (problem) {
                        ListProblem.UNREADABLE -> R.string.lists_unreadable
                        ListProblem.NOT_SAVED -> R.string.lists_not_saved
                        ListProblem.NOT_DELETED -> R.string.lists_not_changed
                    },
                ),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                color = BrandTheme.colors.warning,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (state.items == null) {
            ScrollingBody {}
        } else if (showing == null) {
            ScrollingBody {
                EmptyNote(stringResource(R.string.lists_empty_title), stringResource(R.string.lists_empty_hint))
                Text(stringResource(R.string.lists_note), style = MaterialTheme.typography.bodySmall, color = BrandTheme.colors.textMuted)
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                items((names + listOfNotNull(newList)).distinct()) { name ->
                    FilterChip(selected = name == showing, onClick = { chosen = name }, label = { Text(name) })
                }
            }
            val items = state.itemsOf(showing)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items, key = { it.id }) { item -> ItemLine(item, onTick, onDelete) }
                if (items.any { it.done }) {
                    item {
                        TextButton(onClick = { onClearDone(showing) }) { Text(stringResource(R.string.button_clear_done)) }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it.take(MAX_LIST_ITEM_CHARS) },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.list_item_hint)) },
                    singleLine = true,
                )
                TextButton(
                    onClick = {
                        onAdd(showing, typed)
                        typed = ""
                    },
                    enabled = usableListItem(typed) != null,
                ) { Text(stringResource(R.string.button_add)) }
            }
        }
        GradientButton(stringResource(R.string.button_new_list), onClick = {
            named = ""
            naming = true
        })
    }

    if (naming) {
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text(stringResource(R.string.button_new_list)) },
            text = {
                OutlinedTextField(
                    value = named,
                    onValueChange = { named = it.take(40) },
                    placeholder = { Text(stringResource(R.string.list_name_hint)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        newList = usableListName(named)
                        chosen = newList
                        naming = false
                    },
                    enabled = usableListName(named) != null,
                ) { Text(stringResource(R.string.button_save)) }
            },
            dismissButton = { TextButton(onClick = { naming = false }) { Text(stringResource(R.string.button_cancel)) } },
        )
    }
    if (deletingList && showing != null) {
        AlertDialog(
            onDismissRequest = { deletingList = false },
            title = { Text(stringResource(R.string.delete_list_question, showing)) },
            text = { Text(stringResource(R.string.delete_list_warning)) },
            confirmButton = {
                TextButton(onClick = {
                    deletingList = false
                    chosen = null
                    onDeleteList(showing)
                }) { Text(stringResource(R.string.button_delete)) }
            },
            dismissButton = { TextButton(onClick = { deletingList = false }) { Text(stringResource(R.string.button_cancel)) } },
        )
    }
}

@Composable
private fun ItemLine(item: ListItem, onTick: (Long, Boolean) -> Unit, onDelete: (Long) -> Unit) {
    val state = stringResource(if (item.done) R.string.list_item_done else R.string.list_item_open, item.text)
    GlassRow {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(role = Role.Checkbox) { onTick(item.id, !item.done) }
                .semantics { stateDescription = state }
                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = item.done, onCheckedChange = null)
            Column(Modifier.padding(start = 8.dp)) {
                Text(
                    item.text,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        textDirection = TextDirection.Content,
                        textDecoration = if (item.done) TextDecoration.LineThrough else null,
                    ),
                    color = if (item.done) BrandTheme.colors.textMuted else BrandTheme.colors.text,
                )
            }
        }
        TextButton(onClick = { onDelete(item.id) }, modifier = Modifier.align(Alignment.CenterVertically).padding(end = 8.dp)) {
            Text(stringResource(R.string.button_delete))
        }
    }
}
