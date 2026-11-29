package com.projectx.pa.ui.chat

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.chat.ChatState
import com.projectx.pa.ui.cat.CatMood
import com.projectx.pa.ui.cat.CatRow
import com.projectx.pa.ui.cat.MIN_ROOM_FOR_CAT_DP
import com.projectx.pa.ui.common.AiOffNote
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.EmptyNote
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.common.Tag
import com.projectx.pa.ui.theme.BrandTheme
import com.projectx.pa.ui.voice.Composer
import com.projectx.pa.ui.voice.VoiceUi

/** The current chat: the cat, the messages and the message box. */
@Composable
fun ChatScreen(
    chat: ChatState,
    setUp: Boolean,
    aiOn: Boolean,
    mood: CatMood,
    catMoves: Boolean,
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: (Long) -> Unit,
    onNewChat: () -> Unit,
    onSetUp: () -> Unit,
    onSettings: () -> Unit,
    onBack: () -> Unit,
    voice: VoiceUi,
    liveSince: Long,
    cardActions: @Composable (Long, Int) -> CardActions,
) {
    SignalScreen {
        BackBar(stringResource(R.string.screen_chat), onBack) {
            // Says who answered, once someone has. "fake" is the practice AI.
            chat.provider?.let {
                Tag(stringResource(if (it == "fake") R.string.provider_practice else R.string.provider_ai))
            }
            TextButton(
                onClick = onNewChat,
                // Nothing to start over from an empty chat, and a reply on its way stays on screen.
                enabled = chat.messages.isNotEmpty() && chat.waitingFor == null,
            ) {
                Text(stringResource(R.string.button_new_chat))
            }
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            // On a very short screen (sideways with the keyboard open) the messages come first.
            val roomForCat = maxHeight >= MIN_ROOM_FOR_CAT_DP.dp
            Column(Modifier.fillMaxSize()) {
                if (roomForCat) CatRow(mood, catMoves)
                if (chat.messages.isEmpty()) {
                    ScrollingBody {
                        EmptyNote(
                            stringResource(R.string.chat_empty_title),
                            stringResource(R.string.chat_empty_hint),
                        )
                    }
                } else {
                    MessageList(
                        chat.messages,
                        setUp,
                        aiOn,
                        onRetry,
                        onSetUp,
                        liveSince,
                        cardActions,
                        Modifier.weight(1f),
                    )
                }
            }
        }
        if (chat.unsaved) {
            Text(
                stringResource(R.string.chat_unsaved),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                color = BrandTheme.colors.warning,
            )
        }
        if (aiOn) {
            // One message at a time: wait for the reply first.
            Composer(draft, onDraftChange, onSend, canSend = chat.waitingFor == null, voice)
        } else {
            AiOffNote(onSettings)
        }
    }
}
