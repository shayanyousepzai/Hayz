package com.projectx.pa.ui.chat

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.chat.ChatFailure
import com.projectx.pa.chat.ChatMessage
import com.projectx.pa.chat.Detail
import com.projectx.pa.chat.Role
import com.projectx.pa.chat.Suggestion
import com.projectx.pa.chat.WaitUnit
import com.projectx.pa.chat.canRetry
import com.projectx.pa.chat.detailsOf
import com.projectx.pa.chat.waitFor
import com.projectx.pa.ui.common.GlassCard
import com.projectx.pa.ui.theme.BrandTextStyles
import com.projectx.pa.ui.theme.BrandTheme

/** The conversation, newest at the bottom, staying there as messages arrive. */
@Composable
fun MessageList(
    messages: List<ChatMessage>,
    setUp: Boolean,
    aiOn: Boolean,
    onRetry: (Long) -> Unit,
    onSetUp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    val newest = messages.lastOrNull()
    LaunchedEffect(newest?.id, newest?.failure) { list.animateScrollToItem(0) }

    // Laid out from the bottom up, so the newest message stays in view when the keyboard opens.
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = list,
        reverseLayout = true,
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
    ) {
        items(messages.asReversed(), key = { it.id }) { message ->
            MessageItem(message, isNewest = message.id == newest?.id, setUp, aiOn, onRetry, onSetUp)
        }
    }
}

@Composable
private fun MessageItem(
    message: ChatMessage,
    isNewest: Boolean,
    setUp: Boolean,
    aiOn: Boolean,
    onRetry: (Long) -> Unit,
    onSetUp: () -> Unit,
) {
    val mine = message.role == Role.USER
    // Screen readers announce a new reply or a failure.
    val announce = isNewest && (!mine || message.failure != null)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Space on the other side shows at a glance who is speaking.
            .padding(start = if (mine) 48.dp else 0.dp, end = if (mine) 0.dp else 48.dp)
            .then(if (announce) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
        horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (message.text.isNotEmpty()) Bubble(message.text, mine)
        for (suggestion in message.suggestions) SuggestionCard(suggestion)
        val failure = message.failure
        if (failure != null) {
            Text(
                failureText(failure),
                style = MaterialTheme.typography.bodyMedium,
                color = if (failure == ChatFailure.KeptOnPhone) {
                    BrandTheme.colors.textMuted
                } else {
                    BrandTheme.colors.warning
                },
            )
            if (canRetry(failure, setUp, aiOn)) {
                TextButton(onClick = { onRetry(message.id) }) { Text(stringResource(R.string.button_retry)) }
            } else if (failure == ChatFailure.NotSetUp && aiOn) {
                TextButton(onClick = onSetUp) { Text(stringResource(R.string.button_set_up)) }
            }
        }
    }
}

/** Your messages in the blue gradient, replies in glass (branding/screen-designs/DESIGN-LOOK.md). */
@Composable
private fun Bubble(text: String, mine: Boolean) {
    val colors = BrandTheme.colors
    val shape = RoundedCornerShape(
        topStart = 16.dp,
        topEnd = 16.dp,
        bottomStart = if (mine) 16.dp else 5.dp,
        bottomEnd = if (mine) 5.dp else 16.dp,
    )
    val speaker = stringResource(if (mine) R.string.you_said else R.string.pa_said)
    Surface(
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = speaker },
        shape = shape,
        color = if (mine) Color.Transparent else Color.White.copy(alpha = 0.06f),
        contentColor = if (mine) colors.onPrimary else colors.text,
        border = if (mine) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
    ) {
        SelectionContainer(
            if (mine) {
                Modifier.background(Brush.linearGradient(listOf(colors.accentGlow, colors.primary)))
            } else {
                Modifier
            },
        ) {
            Text(
                text,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                // Each message reads in its own direction, for example right to left for Urdu.
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
            )
        }
    }
}

/** What the AI proposes. There is deliberately no Yes button: the app cannot do it yet. */
@Composable
private fun SuggestionCard(suggestion: Suggestion) {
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
        Text(
            stringResource(R.string.suggestion_later),
            style = BrandTextStyles.mono,
            color = BrandTheme.colors.textMuted,
        )
    }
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

@Composable
private fun failureText(failure: ChatFailure): String = when (failure) {
    ChatFailure.Unreachable -> stringResource(R.string.failure_unreachable)
    ChatFailure.AiNotAnswering -> stringResource(R.string.failure_ai_not_answering)
    ChatFailure.Quota -> stringResource(R.string.failure_quota)
    ChatFailure.Blocked -> stringResource(R.string.failure_blocked)
    is ChatFailure.TooMany -> {
        val wait = waitFor(failure.retryAfterSeconds)
        val plural = when (wait.unit) {
            WaitUnit.SECONDS -> R.plurals.wait_seconds
            WaitUnit.MINUTES -> R.plurals.wait_minutes
            WaitUnit.HOURS -> R.plurals.wait_hours
        }
        stringResource(R.string.failure_too_many, pluralStringResource(plural, wait.amount, wait.amount))
    }
    ChatFailure.NotSetUp -> stringResource(R.string.failure_not_set_up)
    ChatFailure.Other -> stringResource(R.string.failure_other)
    ChatFailure.Interrupted -> stringResource(R.string.failure_interrupted)
    ChatFailure.AiOff -> stringResource(R.string.failure_ai_off)
    ChatFailure.KeptOnPhone -> stringResource(R.string.failure_kept)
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
