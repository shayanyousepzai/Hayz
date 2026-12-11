package com.projectx.pa.ui.reminders

import android.text.format.DateUtils
import androidx.annotation.StringRes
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.reminders.Reminder
import com.projectx.pa.reminders.repeatWords
import com.projectx.pa.reminders.ReminderProblem
import com.projectx.pa.reminders.RemindersState
import com.projectx.pa.ui.cat.CatHero
import com.projectx.pa.ui.cat.CatMood
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.EmptyNote
import com.projectx.pa.ui.common.GlassButton
import com.projectx.pa.ui.common.GlassCard
import com.projectx.pa.ui.common.GlassRow
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.theme.BrandTheme

/**
 * Upcoming and past reminders (docs/02-FEATURES.md §2). An upcoming one can be cancelled and a past
 * one deleted; both ask first (D-029). Reminders are made by saying or typing "remind me to …", or by
 * saying yes to the AI's suggestion.
 *
 * @param canNotify false if notifications are off, so reminders would not be seen (F-07).
 * @param onTime false if the phone may run them a little late (exact timing is off by default).
 */
@Composable
fun RemindersScreen(
    state: RemindersState,
    canNotify: Boolean,
    onTime: Boolean,
    mood: CatMood,
    catMoves: Boolean,
    onAllowNotifications: () -> Unit,
    onAllowOnTime: () -> Unit,
    onDelete: (Long) -> Unit,
    onDeletePast: () -> Unit,
    onBack: () -> Unit,
) {
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingPast by rememberSaveable { mutableStateOf(false) }
    val reminders = state.reminders
    val upcoming = state.upcoming
    val past = state.past

    SignalScreen {
        BackBar(stringResource(R.string.screen_reminders), onBack) {
            if (past.isNotEmpty()) {
                TextButton(onClick = { deletingPast = true }) { Text(stringResource(R.string.reminders_clear_past)) }
            }
        }
        state.problem?.let { Warning(wordsFor(it)) }
        if (!canNotify) {
            Permission(R.string.reminders_notifications_off, R.string.reminders_allow_notifications, onAllowNotifications)
        } else if (!onTime) {
            Permission(R.string.reminders_inexact, R.string.reminders_allow_on_time, onAllowOnTime)
        }
        when {
            reminders == null -> ScrollingBody {}
            reminders.isEmpty() -> ScrollingBody {
                CatHero(mood, catMoves, size = 132.dp)
                EmptyNote(stringResource(R.string.reminders_empty_title), stringResource(R.string.reminders_empty_hint))
            }
            else -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { Heading(R.string.reminders_upcoming) }
                if (upcoming.isEmpty()) {
                    item { Muted(R.string.reminders_none_upcoming) }
                }
                items(upcoming, key = { it.id }) { reminder ->
                    ReminderLine(reminder, R.string.button_cancel_reminder) { deleting = reminder.id }
                }
                if (past.isNotEmpty()) {
                    item { Heading(R.string.reminders_past) }
                    items(past, key = { it.id }) { reminder ->
                        ReminderLine(reminder, R.string.button_delete) { deleting = reminder.id }
                    }
                }
            }
        }
    }

    val asked = reminders?.find { it.id == deleting }
    if (asked != null) {
        Question(
            title = stringResource(if (asked.upcoming) R.string.cancel_reminder_question else R.string.delete_reminder_question),
            warning = stringResource(R.string.delete_reminder_warning),
            yes = stringResource(if (asked.upcoming) R.string.button_cancel_reminder else R.string.button_delete),
            onYes = {
                deleting = null
                onDelete(asked.id)
            },
            onNo = { deleting = null },
        )
    }
    if (deletingPast) {
        Question(
            title = stringResource(R.string.delete_past_reminders_question),
            warning = stringResource(R.string.delete_past_reminders_warning),
            yes = stringResource(R.string.button_delete_all),
            onYes = {
                deletingPast = false
                onDeletePast()
            },
            onNo = { deletingPast = false },
        )
    }
}

@Composable
private fun ReminderLine(reminder: Reminder, @StringRes button: Int, onDelete: () -> Unit) {
    val start = reminder.text.lineSequence().first().take(60)
    val label = stringResource(R.string.reminder_action_label, stringResource(button), start)
    val next = DateUtils.formatDateTime(
        LocalContext.current,
        reminder.at,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_WEEKDAY or
            DateUtils.FORMAT_ABBREV_ALL,
    )
    // A repeating reminder says how often, then when it next goes off.
    val time = repeatWords(reminder.repeat, reminder.at, java.time.ZoneId.systemDefault())
        ?.let { "${it.replaceFirstChar(Char::uppercase)} · next $next" } ?: next
    GlassRow {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 20.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                reminder.text,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            Text(time, style = MaterialTheme.typography.bodySmall, color = BrandTheme.colors.textMuted)
        }
        TextButton(
            onClick = onDelete,
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .padding(end = 8.dp)
                .semantics { contentDescription = label },
        ) {
            Text(stringResource(button))
        }
    }
}

@Composable
private fun Permission(@StringRes words: Int, @StringRes button: Int, onClick: () -> Unit) {
    GlassCard {
        Text(
            stringResource(words),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = BrandTheme.colors.warning,
        )
        GlassButton(stringResource(button), onClick, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Heading(@StringRes words: Int) {
    Text(
        stringResource(words),
        modifier = Modifier.padding(top = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
private fun Muted(@StringRes words: Int) {
    Text(stringResource(words), style = MaterialTheme.typography.bodyMedium, color = BrandTheme.colors.textMuted)
}

/** "Are you sure?" before anything is cancelled or deleted. */
@Composable
private fun Question(title: String, warning: String, yes: String, onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        title = { Text(title) },
        text = { Text(warning) },
        confirmButton = { TextButton(onClick = onYes) { Text(yes) } },
        dismissButton = {
            TextButton(onClick = onNo) { Text(stringResource(R.string.button_keep)) }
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
private fun wordsFor(problem: ReminderProblem): Int = when (problem) {
    ReminderProblem.UNREADABLE -> R.string.reminders_unreadable
    ReminderProblem.NOT_SAVED -> R.string.reminders_not_saved
    ReminderProblem.NOT_DELETED -> R.string.history_not_deleted
}
