package com.projectx.pa.ui.chat

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.chat.ChatState
import com.projectx.pa.ui.cat.CatMood
import com.projectx.pa.ui.cat.CatRow
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.EmptyNote
import com.projectx.pa.ui.common.MessageBox
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.common.Tag

/** The current chat: the cat, the messages and the message box. */
@Composable
fun ChatScreen(
    chat: ChatState,
    setUp: Boolean,
    mood: CatMood,
    catMoves: Boolean,
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: (Long) -> Unit,
    onSetUp: () -> Unit,
    onBack: () -> Unit,
) {
    SignalScreen {
        BackBar(stringResource(R.string.screen_chat), onBack) {
            // Says who answered, once someone has. "fake" is the practice AI.
            chat.provider?.let {
                Tag(stringResource(if (it == "fake") R.string.provider_practice else R.string.provider_ai))
            }
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            // On a very short screen (sideways with the keyboard open) the messages come first.
            val roomForCat = maxHeight >= 240.dp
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
                    MessageList(chat.messages, setUp, onRetry, onSetUp, Modifier.weight(1f))
                }
            }
        }
        MessageBox(
            draft,
            onDraftChange,
            onSend,
            // One message at a time: wait for the reply first.
            canSend = chat.waitingFor == null,
        )
    }
}
