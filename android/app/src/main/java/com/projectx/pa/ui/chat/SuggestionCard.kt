package com.projectx.pa.ui.chat

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import com.projectx.pa.R
import com.projectx.pa.actions.ActionStatus
import com.projectx.pa.actions.CardState
import com.projectx.pa.actions.cardState
import com.projectx.pa.chat.Detail
import com.projectx.pa.chat.Suggestion
import com.projectx.pa.chat.detailsOf
import com.projectx.pa.ui.common.GlassButton
import com.projectx.pa.ui.common.GlassCard
import com.projectx.pa.ui.common.GradientButton
import com.projectx.pa.ui.theme.BrandTheme

/**
 * What the AI proposes, with every detail, and your yes or no. Nothing happens without the yes,
 * except opening an app or the map.
 *
 * @param live true if it arrived since the app was started.
 * @param onAnswer true for "Do it", false for "No thanks".
 */
@Composable
fun SuggestionCard(suggestion: Suggestion, live: Boolean, onAnswer: (Boolean) -> Unit) {
    GlassCard {
        Text(
            stringResource(R.string.suggestion_title, stringResource(toolName(suggestion.tool))),
            style = MaterialTheme.typography.titleMedium,
        )
        for (detail in detailsOf(suggestion)) {
            Text(
                words(detail),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
            )
        }
        when (val state = cardState(suggestion, live, System.currentTimeMillis())) {
            CardState.Ask -> {
                GradientButton(stringResource(R.string.suggestion_do), { onAnswer(true) })
                GlassButton(
                    stringResource(R.string.suggestion_no),
                    { onAnswer(false) },
                    Modifier.fillMaxWidth(),
                )
            }
            CardState.Expired -> Note(R.string.suggestion_expired)
            CardState.NotBuilt -> Note(R.string.suggestion_later)
            CardState.Unusable -> Note(R.string.suggestion_unusable)
            is CardState.Answered -> Note(resultWords(state.status, suggestion.tool), announce = true)
        }
    }
}

@Composable
private fun Note(@StringRes words: Int, announce: Boolean = false) {
    Text(
        stringResource(words),
        modifier = if (announce) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = BrandTheme.colors.textMuted,
    )
}

@StringRes
private fun resultWords(status: ActionStatus, tool: String): Int = when (status) {
    // P.A. saves notes itself; everything else is another app's job.
    ActionStatus.DONE -> if (tool == "create_note") R.string.result_note_saved else R.string.result_done
    ActionStatus.DISMISSED -> R.string.result_dismissed
    ActionStatus.NO_APP -> R.string.result_no_app
    ActionStatus.NOT_FOUND -> R.string.result_not_found
    ActionStatus.SEVERAL -> R.string.result_several
    ActionStatus.FAILED, ActionStatus.WAITING -> R.string.result_failed
}

@Composable
private fun words(detail: Detail): String = when (detail) {
    is Detail.Words -> detail.text
    is Detail.Duration -> listOf(
        R.plurals.wait_hours to detail.hours,
        R.plurals.wait_minutes to detail.minutes,
        R.plurals.wait_seconds to detail.seconds,
    ).filter { it.second > 0 }
        .map { (plural, amount) -> pluralStringResource(plural, amount, amount) }
        .joinToString(" ")
}

@StringRes
private fun toolName(tool: String): Int = when (tool) {
    "open_app" -> R.string.tool_open_app
    "set_alarm" -> R.string.tool_set_alarm
    "set_timer" -> R.string.tool_set_timer
    "create_reminder" -> R.string.tool_create_reminder
    "create_note" -> R.string.tool_create_note
    "open_navigation" -> R.string.tool_open_navigation
    "create_calendar_event" -> R.string.tool_create_calendar_event
    "call_contact" -> R.string.tool_call_contact
    "send_sms" -> R.string.tool_send_sms
    // Only the ten known tools get this far (chat/ChatJson.kt), so this is the last one.
    else -> R.string.tool_whatsapp_message
}
