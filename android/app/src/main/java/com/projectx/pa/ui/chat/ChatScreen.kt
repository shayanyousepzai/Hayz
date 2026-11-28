package com.projectx.pa.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.projectx.pa.R
import com.projectx.pa.ui.cat.CatMood
import com.projectx.pa.ui.cat.CatRow
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.EmptyNote
import com.projectx.pa.ui.common.MessageBox
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen

/**
 * The chat screen before chatting is built: it keeps what was typed, and sending is switched off so
 * it never looks as if a message went anywhere.
 */
@Composable
fun ChatScreen(
    mood: CatMood,
    catMoves: Boolean,
    draft: String,
    onDraftChange: (String) -> Unit,
    onBack: () -> Unit,
) {
    SignalScreen {
        BackBar(stringResource(R.string.screen_chat), onBack)
        CatRow(mood, catMoves)
        ScrollingBody {
            EmptyNote(stringResource(R.string.chat_empty_title), stringResource(R.string.chat_empty_hint))
        }
        MessageBox(draft, onDraftChange, onSend = {}, canSend = false)
    }
}
