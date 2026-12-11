package com.projectx.pa.ui.chat

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import com.projectx.pa.R
import com.projectx.pa.actions.ActionStatus
import com.projectx.pa.actions.CardState
import com.projectx.pa.actions.cardState
import com.projectx.pa.chat.Suggestion
import com.projectx.pa.chat.detailsOf
import com.projectx.pa.contacts.Contact
import com.projectx.pa.contacts.Lookup
import com.projectx.pa.contacts.numberEnding
import com.projectx.pa.ui.common.GlassButton
import com.projectx.pa.ui.common.GlassCard
import com.projectx.pa.ui.common.GradientButton
import com.projectx.pa.ui.theme.BrandTheme

/** What a card knows beyond the suggestion itself, and what can be answered. */
class CardActions(
    /** Who a call or message may be for; null while that is being looked up. */
    val lookup: Lookup?,
    /** True while it is being carried out. */
    val busy: Boolean,
    val find: () -> Unit,
    val allowContacts: () -> Unit,
    val choose: (Contact) -> Unit,
    val yes: () -> Unit,
    val no: () -> Unit,
)

private val CONTACT_TOOLS = setOf("call_contact", "send_sms", "whatsapp_message")

/**
 * What the AI proposes, with every detail, and your yes or no. Nothing happens without the yes,
 * except opening an app or the map. For a call or message, the person and the end of the number are
 * shown first (D-034).
 *
 * @param live true if it arrived since the app was started.
 */
@Composable
fun SuggestionCard(suggestion: Suggestion, live: Boolean, actions: CardActions) {
    GlassCard {
        Text(
            stringResource(R.string.suggestion_title, stringResource(toolName(suggestion.tool))),
            style = MaterialTheme.typography.titleMedium,
        )
        for (detail in detailsOf(suggestion)) Line(words(detail))
        when (val state = cardState(suggestion, live, System.currentTimeMillis())) {
            CardState.Ask -> when {
                actions.busy -> Note(R.string.suggestion_working, announce = true)
                suggestion.tool in CONTACT_TOOLS -> ForSomeone(actions)
                else -> YesOrNo(R.string.suggestion_do, actions)
            }
            CardState.Expired -> Note(R.string.suggestion_expired)
            CardState.NotBuilt -> Note(R.string.suggestion_later)
            CardState.Unusable -> Note(R.string.suggestion_unusable)
            is CardState.Answered -> Note(resultWords(state.status, suggestion.tool), announce = true)
        }
    }
}

@Composable
private fun ForSomeone(actions: CardActions) {
    LaunchedEffect(actions.lookup == null) { if (actions.lookup == null) actions.find() }
    when (val lookup = actions.lookup) {
        null -> Note(R.string.contact_looking)
        Lookup.NoPermission -> {
            Note(R.string.contact_needed)
            GradientButton(stringResource(R.string.contact_allow), actions.allowContacts)
            Refuse(actions)
        }
        is Lookup.Found -> when (lookup.contacts.size) {
            0 -> {
                Note(R.string.contact_nobody, announce = true)
                GlassButton(stringResource(R.string.contact_look_again), actions.find, Modifier.fillMaxWidth())
                Refuse(actions)
            }
            1 -> {
                Line(described(lookup.contacts.single()))
                YesOrNo(R.string.suggestion_do, actions)
            }
            else -> {
                Note(R.string.contact_which, announce = true)
                for (contact in lookup.contacts) {
                    GlassButton(described(contact), { actions.choose(contact) }, Modifier.fillMaxWidth())
                }
                Refuse(actions)
            }
        }
    }
}

/** "Ali Khan, Mobile, number ending 10". */
@Composable
private fun described(contact: Contact): String = stringResource(
    R.string.contact_line,
    listOfNotNull(contact.name, contact.kind).joinToString(", "),
    numberEnding(contact.number),
)

@Composable
private fun YesOrNo(@StringRes yes: Int, actions: CardActions) {
    GradientButton(stringResource(yes), actions.yes)
    Refuse(actions)
}

@Composable
private fun Refuse(actions: CardActions) {
    GlassButton(stringResource(R.string.suggestion_no), actions.no, Modifier.fillMaxWidth())
}

@Composable
private fun Line(text: String) {
    Text(
        text,
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
    )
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
    ActionStatus.DONE -> when (tool) {
        // P.A. saves notes itself and hears whether a text went; the rest is another app's job.
        "create_note" -> R.string.result_note_saved
        "create_reminder" -> R.string.result_reminder_set
        "send_sms" -> R.string.result_sent
        "call_contact" -> R.string.result_calling
        else -> R.string.result_done
    }
    ActionStatus.HANDED -> when (tool) {
        "call_contact" -> R.string.result_tap_call
        else -> R.string.result_tap_send
    }
    ActionStatus.UNCONFIRMED -> R.string.result_unconfirmed
    ActionStatus.NO_NUMBER -> R.string.result_no_number
    ActionStatus.DISMISSED -> R.string.result_dismissed
    ActionStatus.NO_APP -> R.string.result_no_app
    ActionStatus.NOT_FOUND -> R.string.result_not_found
    ActionStatus.SEVERAL -> R.string.result_several
    ActionStatus.FAILED, ActionStatus.WAITING -> R.string.result_failed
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
