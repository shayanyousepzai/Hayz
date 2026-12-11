package com.projectx.pa.ui.chat

import androidx.compose.ui.graphics.Color
import com.projectx.pa.ui.common.CatAvatar
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import android.content.ClipboardManager
import android.content.ClipData
import com.projectx.pa.ui.common.glass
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
import com.projectx.pa.chat.Role
import com.projectx.pa.chat.WaitUnit
import com.projectx.pa.chat.canRetry
import com.projectx.pa.chat.waitFor
import com.projectx.pa.ui.theme.BrandTheme

/**
 * Buttons under the phone's newest answer: [undo] for something just saved, or [delete] and [keep]
 * for "delete …". Each is null when not offered.
 */
class OfferUi(
    val messageId: Long,
    val undo: (() -> Unit)? = null,
    val delete: (() -> Unit)? = null,
    val keep: (() -> Unit)? = null,
)

/** The conversation, newest at the bottom, staying there as messages arrive. */
@Composable
fun MessageList(
    messages: List<ChatMessage>,
    setUp: Boolean,
    aiOn: Boolean,
    onRetry: (Long) -> Unit,
    onSetUp: () -> Unit,
    liveSince: Long,
    cardActions: @Composable (Long, Int) -> CardActions,
    modifier: Modifier = Modifier,
    offer: OfferUi? = null,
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
            MessageItem(
                message,
                isNewest = message.id == newest?.id,
                setUp,
                aiOn,
                onRetry,
                onSetUp,
                live = message.createdAt >= liveSince,
                cardActions = { index -> cardActions(message.id, index) },
                offer = offer?.takeIf { it.messageId == message.id },
            )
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
    live: Boolean,
    cardActions: @Composable (Int) -> CardActions,
    offer: OfferUi?,
) {
    val mine = message.role == Role.USER
    // Screen readers announce a new reply or a failure.
    val announce = isNewest && (!mine || message.failure != null)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Space on the other side shows at a glance who is speaking.
            .padding(start = if (mine) 56.dp else 0.dp, end = if (mine) 0.dp else 24.dp)
            .then(if (announce) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
        horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (message.text.isNotEmpty()) {
            if (mine) {
                Bubble(message.text, mine = true)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CatAvatar(40.dp)
                    Bubble(message.text, mine = false)
                }
                if (isNewest) ReplyActions(message.text)
            }
        }
        for ((index, suggestion) in message.suggestions.withIndex()) {
            SuggestionCard(suggestion, live, cardActions(index))
        }
        if (offer != null) {
            Row(
                modifier = Modifier.padding(start = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                offer.undo?.let { TextButton(onClick = it) { Text(stringResource(R.string.button_undo)) } }
                offer.delete?.let { TextButton(onClick = it) { Text(stringResource(R.string.button_delete)) } }
                offer.keep?.let { TextButton(onClick = it) { Text(stringResource(R.string.button_keep)) } }
            }
        }
        // Handled on this phone and never sent to the AI ("local only", docs/02-FEATURES.md §1).
        if (message.local && !mine) {
            Text(
                stringResource(R.string.local_only),
                modifier = Modifier.padding(start = 48.dp),
                style = MaterialTheme.typography.labelSmall,
                color = BrandTheme.colors.textMuted,
            )
        }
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

/** Both sides speak in glass bubbles; yours are tinted and sit on the right. */
@Composable
private fun Bubble(text: String, mine: Boolean) {
    val colors = BrandTheme.colors
    val speaker = stringResource(if (mine) R.string.you_said else R.string.pa_said)
    val shape = RoundedCornerShape(
        topStart = 22.dp,
        topEnd = 22.dp,
        bottomStart = 22.dp,
        bottomEnd = if (mine) 6.dp else 22.dp,
    )
    Surface(
        modifier = Modifier
            .glass(shape, if (mine) colors.surfaceAlt else Color.Transparent)
            .semantics(mergeDescendants = true) { contentDescription = speaker },
        shape = shape,
        color = Color.Transparent,
        contentColor = colors.text,
    ) {
        SelectionContainer {
            Text(
                text,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                // Each message reads in its own direction, for example right to left for Urdu.
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
            )
        }
    }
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

/** Under the newest reply. */
@Composable
private fun ReplyActions(text: String) {
    val context = LocalContext.current
    IconButton(
        onClick = {
            context.getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("Hayz", text))
        },
        modifier = Modifier.padding(start = 48.dp),
    ) {
        Icon(
            painterResource(R.drawable.ic_copy),
            contentDescription = stringResource(R.string.copy),
            tint = BrandTheme.colors.textMuted,
            modifier = Modifier.size(20.dp),
        )
    }
}
