package com.projectx.pa.ui.history

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.projectx.pa.R
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.EmptyNote
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen

/** Past chats. Empty until chats are saved, in a later step. */
@Composable
fun HistoryScreen(onBack: () -> Unit) {
    SignalScreen {
        BackBar(stringResource(R.string.screen_history), onBack)
        ScrollingBody {
            EmptyNote(stringResource(R.string.history_empty_title), stringResource(R.string.history_empty_hint))
        }
    }
}
