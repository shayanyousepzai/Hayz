package com.projectx.pa.ui.notes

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
import com.projectx.pa.notes.Note
import com.projectx.pa.notes.NoteProblem
import com.projectx.pa.notes.NotesState
import com.projectx.pa.notes.fitsInANote
import com.projectx.pa.ui.cat.CatHero
import com.projectx.pa.ui.cat.CatMood
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.EmptyNote
import com.projectx.pa.ui.common.GlassRow
import com.projectx.pa.ui.common.GradientButton
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.theme.BrandTheme

/** Stands for "a new note" where a note's number would be. */
private const val NEW_NOTE = 0L

/** Your notes, the one last changed first. Tapping one changes it. Deleting asks first. */
@Composable
fun NotesScreen(
    state: NotesState,
    mood: CatMood,
    catMoves: Boolean,
    onSave: (Long?, String) -> Unit,
    onDelete: (Long) -> Unit,
    onDeleteAll: () -> Unit,
    onBack: () -> Unit,
) {
    // What is on top of the list. Kept when the phone turns.
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var typed by rememberSaveable { mutableStateOf("") }
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingAll by rememberSaveable { mutableStateOf(false) }
    val notes = state.notes

    SignalScreen {
        BackBar(stringResource(R.string.screen_notes), onBack) {
            if (!notes.isNullOrEmpty()) {
                TextButton(onClick = { deletingAll = true }) { Text(stringResource(R.string.button_delete_all)) }
            }
        }
        state.problem?.let { Warning(wordsFor(it)) }
        when {
            notes == null -> ScrollingBody {}
            notes.isEmpty() -> ScrollingBody {
                CatHero(mood, catMoves, size = 132.dp)
                EmptyNote(stringResource(R.string.notes_empty_title), stringResource(R.string.notes_empty_hint))
            }
            else -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(notes, key = { it.id }) { note ->
                    NoteLine(
                        note,
                        onOpen = {
                            typed = note.text
                            editing = note.id
                        },
                        onDelete = { deleting = note.id },
                    )
                }
            }
        }
        GradientButton(
            stringResource(R.string.button_new_note),
            onClick = {
                typed = ""
                editing = NEW_NOTE
            },
        )
    }

    editing?.let { id ->
        Editor(
            title = stringResource(if (id == NEW_NOTE) R.string.button_new_note else R.string.note_change),
            text = typed,
            onTextChange = { typed = it },
            onSave = {
                editing = null
                onSave(id.takeIf { it != NEW_NOTE }, typed)
            },
            onCancel = { editing = null },
        )
    }
    val asked = notes?.find { it.id == deleting }
    if (asked != null) {
        Question(
            title = stringResource(R.string.delete_note_question),
            warning = stringResource(R.string.delete_note_warning),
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
            title = stringResource(R.string.delete_notes_question),
            warning = stringResource(R.string.delete_notes_warning),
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
private fun NoteLine(note: Note, onOpen: () -> Unit, onDelete: () -> Unit) {
    val colors = BrandTheme.colors
    val start = note.text.lineSequence().first().take(60)
    val deleteLabel = stringResource(R.string.delete_note_label, start)
    val date = DateUtils.formatDateTime(
        LocalContext.current,
        note.updatedAt,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
    )
    GlassRow {
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(onClickLabel = stringResource(R.string.note_change), onClick = onOpen)
                .padding(start = 20.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                note.text,
                modifier = Modifier.fillMaxWidth(),
                // The note reads in its own direction, for example right to left for Urdu.
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                date,
                style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                color = colors.textMuted,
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

/** Writing or changing a note. An empty or overlong note cannot be saved. */
@Composable
private fun Editor(
    title: String,
    text: String,
    onTextChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    val fits = fitsInANote(text)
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
                placeholder = { Text(stringResource(R.string.note_hint)) },
                maxLines = 8,
                isError = !fits,
                supportingText = if (fits) null else {
                    { Text(stringResource(R.string.note_too_long)) }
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
private fun wordsFor(problem: NoteProblem): Int = when (problem) {
    NoteProblem.UNREADABLE -> R.string.notes_unreadable
    NoteProblem.NOT_SAVED -> R.string.notes_not_saved
    NoteProblem.NOT_DELETED -> R.string.history_not_deleted
}
