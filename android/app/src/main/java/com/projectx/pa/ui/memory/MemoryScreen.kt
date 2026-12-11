package com.projectx.pa.ui.memory

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.memory.MAX_MEMORY_CHARS
import com.projectx.pa.memory.Memory
import com.projectx.pa.memory.MemoryProblem
import com.projectx.pa.memory.MemoryState
import com.projectx.pa.memory.looksSecret
import com.projectx.pa.ui.cat.CatHero
import com.projectx.pa.ui.cat.CatMood
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.EmptyNote
import com.projectx.pa.ui.common.GlassRow
import com.projectx.pa.ui.common.GradientButton
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.theme.BrandTheme

/** Stands for "a new memory" where a memory's number would be. */
private const val NEW_MEMORY = 0L

/**
 * Every saved memory with its date (docs/02-FEATURES.md §2): add, change, delete one, delete all.
 * They stay on this phone and are never sent to the AI (D-013). Deleting asks first (D-029).
 */
@Composable
fun MemoryScreen(
    state: MemoryState,
    mood: CatMood,
    catMoves: Boolean,
    onSave: (Long?, String) -> Unit,
    onDelete: (Long) -> Unit,
    onDeleteAll: () -> Unit,
    onBack: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var typed by rememberSaveable { mutableStateOf("") }
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingAll by rememberSaveable { mutableStateOf(false) }
    val memories = state.memories

    SignalScreen {
        BackBar(stringResource(R.string.screen_memory), onBack) {
            if (!memories.isNullOrEmpty()) {
                TextButton(onClick = { deletingAll = true }) { Text(stringResource(R.string.button_delete_all)) }
            }
        }
        Text(
            stringResource(R.string.memory_private),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = BrandTheme.colors.textMuted,
            textAlign = TextAlign.Center,
        )
        state.problem?.let { Warning(wordsFor(it)) }
        when {
            memories == null -> ScrollingBody {}
            memories.isEmpty() -> ScrollingBody {
                CatHero(mood, catMoves, size = 132.dp)
                EmptyNote(stringResource(R.string.memory_empty_title), stringResource(R.string.memory_empty_hint))
            }
            else -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(memories, key = { it.id }) { memory ->
                    MemoryLine(
                        memory,
                        onOpen = {
                            typed = memory.text
                            editing = memory.id
                        },
                        onDelete = { deleting = memory.id },
                    )
                }
            }
        }
        GradientButton(
            stringResource(R.string.button_new_memory),
            onClick = {
                typed = ""
                editing = NEW_MEMORY
            },
        )
    }

    editing?.let { id ->
        Editor(
            title = stringResource(if (id == NEW_MEMORY) R.string.button_new_memory else R.string.memory_change),
            text = typed,
            onTextChange = { typed = it },
            onSave = {
                editing = null
                onSave(id.takeIf { it != NEW_MEMORY }, typed)
            },
            onCancel = { editing = null },
        )
    }
    val asked = memories?.find { it.id == deleting }
    if (asked != null) {
        Question(
            title = stringResource(R.string.delete_memory_question),
            warning = stringResource(R.string.delete_memory_warning),
            yes = stringResource(R.string.button_delete),
            onYes = {
                deleting = null
                onDelete(asked.id)
            },
            onNo = { deleting = null },
        )
    }
    if (deletingAll) {
        Question(
            title = stringResource(R.string.delete_memories_question),
            warning = stringResource(R.string.delete_memories_warning),
            yes = stringResource(R.string.button_delete_all),
            onYes = {
                deletingAll = false
                onDeleteAll()
            },
            onNo = { deletingAll = false },
        )
    }
}

@Composable
private fun MemoryLine(memory: Memory, onOpen: () -> Unit, onDelete: () -> Unit) {
    val start = memory.text.lineSequence().first().take(60)
    val deleteLabel = stringResource(R.string.delete_memory_label, start)
    val date = DateUtils.formatDateTime(
        LocalContext.current,
        memory.updatedAt,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
    )
    GlassRow {
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(onClickLabel = stringResource(R.string.memory_change), onClick = onOpen)
                .padding(start = 20.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                memory.text,
                modifier = Modifier.fillMaxWidth(),
                // Each memory reads in its own direction, for example right to left for Urdu.
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                date,
                style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                color = BrandTheme.colors.textMuted,
            )
        }
        TextButton(
            onClick = onDelete,
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .padding(end = 8.dp)
                .semantics { contentDescription = deleteLabel },
        ) {
            Text(stringResource(R.string.button_delete))
        }
    }
}

/**
 * Writing or changing a memory. Something that looks like a password or card number gets a warning:
 * it is better not saved (docs/03-AI-AND-MEMORY.md §5), but it is your choice.
 */
@Composable
private fun Editor(
    title: String,
    text: String,
    onTextChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    val fits = text.trim().let { it.codePointCount(0, it.length) <= MAX_MEMORY_CHARS }
    val secret = looksSecret(text)
    AlertDialog(
        // A tap outside must not throw away what was typed.
        onDismissRequest = {},
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { onTextChange(it.take(MAX_TYPED)) },
                modifier = Modifier.fillMaxWidth(),
                textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                placeholder = { Text(stringResource(R.string.memory_hint)) },
                maxLines = 8,
                isError = !fits || secret,
                supportingText = when {
                    !fits -> {
                        { Text(stringResource(R.string.memory_too_long)) }
                    }
                    secret -> {
                        { Text(stringResource(R.string.memory_secret_warning)) }
                    }
                    else -> null
                },
            )
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = fits && text.isNotBlank()) {
                Text(stringResource(R.string.button_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.button_cancel)) }
        },
    )
}

// Far above what can be saved, so a huge paste cannot overload the app when it saves its state.
private const val MAX_TYPED = 10_000

/** "Are you sure?" before anything is deleted. */
@Composable
private fun Question(title: String, warning: String, yes: String, onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        title = { Text(title) },
        text = { Text(warning) },
        confirmButton = { TextButton(onClick = onYes) { Text(yes) } },
        dismissButton = {
            TextButton(onClick = onNo) { Text(stringResource(R.string.button_cancel)) }
        },
    )
}

@Composable
private fun Warning(@StringRes words: Int) {
    Text(
        stringResource(words),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
        color = BrandTheme.colors.warning,
        textAlign = TextAlign.Center,
    )
}

@StringRes
private fun wordsFor(problem: MemoryProblem): Int = when (problem) {
    MemoryProblem.UNREADABLE -> R.string.memory_unreadable
    MemoryProblem.NOT_SAVED -> R.string.memory_not_saved
    MemoryProblem.NOT_DELETED -> R.string.history_not_deleted
}
