package com.projectx.pa.ui.history

import androidx.compose.foundation.layout.Spacer
import android.text.BidiFormatter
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
import androidx.compose.material3.MaterialTheme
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
import com.projectx.pa.chat.ChatSummary
import com.projectx.pa.chat.HistoryProblem
import com.projectx.pa.ui.cat.CatHero
import com.projectx.pa.ui.cat.CatMood
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.EmptyNote
import com.projectx.pa.ui.common.GlassRow
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.theme.BrandTheme

/**
 * Past chats, newest first. Tapping one opens it in Chat. Deleting asks first.
 *
 * @param chats null until they have been read.
 * @param currentId the chat showing in Chat.
 * @param waiting true while that chat awaits a reply; no other chat can be opened then.
 */
@Composable
fun HistoryScreen(
    chats: List<ChatSummary>?,
    currentId: Long,
    waiting: Boolean,
    problem: HistoryProblem?,
    mood: CatMood,
    catMoves: Boolean,
    onOpen: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onDeleteAll: () -> Unit,
    onBack: () -> Unit,
    bottomBar: @Composable () -> Unit,
) {
    // Which question is on screen. Kept when the phone turns.
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingAll by rememberSaveable { mutableStateOf(false) }

    SignalScreen {
        BackBar(stringResource(R.string.screen_history), onBack) {
            if (!chats.isNullOrEmpty()) {
                TextButton(onClick = { deletingAll = true }) { Text(stringResource(R.string.button_delete_all)) }
            }
        }
        if (problem != null) Note(wordsFor(problem), warning = true)
        if (waiting && !chats.isNullOrEmpty()) Note(R.string.history_waiting, warning = false)
        when {
            chats == null -> Spacer(Modifier.weight(1f))
            chats.isEmpty() -> ScrollingBody {
                CatHero(mood, catMoves, size = 132.dp)
                EmptyNote(stringResource(R.string.history_empty_title), stringResource(R.string.history_empty_hint))
            }
            else -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(chats, key = { it.id }) { chat ->
                    ChatLine(
                        chat,
                        canOpen = !waiting || chat.id == currentId,
                        onOpen = { onOpen(chat.id) },
                        onDelete = { deleting = chat.id },
                    )
                }
            }
        }
        bottomBar()
    }

    val asked = chats?.find { it.id == deleting }
    if (asked != null) {
        Question(
            title = stringResource(R.string.delete_chat_question),
            warning = stringResource(R.string.delete_chat_warning, wrapped(asked.title())),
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
            title = stringResource(R.string.delete_all_question),
            warning = stringResource(R.string.delete_all_warning),
            yes = stringResource(R.string.button_delete_all),
            onYes = {
                deletingAll = false
                onDeleteAll()
            },
            onNo = { deletingAll = false },
        )
    }
}

/** One chat: its first line and when something was last said in it. */
@Composable
private fun ChatLine(chat: ChatSummary, canOpen: Boolean, onOpen: () -> Unit, onDelete: () -> Unit) {
    val colors = BrandTheme.colors
    val title = chat.title()
    val deleteLabel = stringResource(R.string.delete_chat_label, wrapped(title))
    val date = DateUtils.formatDateTime(
        LocalContext.current,
        chat.updatedAt,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
    )
    GlassRow {
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(
                    enabled = canOpen,
                    onClickLabel = stringResource(R.string.open_chat_label),
                    onClick = onOpen,
                )
                .padding(start = 20.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                title,
                modifier = Modifier.fillMaxWidth(),
                // The line reads in its own direction, for example right to left for Urdu.
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                color = if (canOpen) colors.text else colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                date,
                // Written in the phone's own language.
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

/** Marks where someone's own words begin and end, so they cannot reorder the sentence around them. */
private fun wrapped(words: String): String = BidiFormatter.getInstance().unicodeWrap(words)

@Composable
private fun Note(@StringRes words: Int, warning: Boolean) {
    Text(
        stringResource(words),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
        color = if (warning) BrandTheme.colors.warning else BrandTheme.colors.textMuted,
        textAlign = TextAlign.Center,
    )
}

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

@StringRes
private fun wordsFor(problem: HistoryProblem): Int = when (problem) {
    HistoryProblem.UNREADABLE -> R.string.history_unreadable
    HistoryProblem.NOT_OPENED -> R.string.history_not_opened
    HistoryProblem.NOT_DELETED -> R.string.history_not_deleted
}
