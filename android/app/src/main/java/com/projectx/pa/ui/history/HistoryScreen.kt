package com.projectx.pa.ui.history

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.ui.cat.CatHero
import com.projectx.pa.ui.cat.CatMood
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.EmptyNote
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen

/** Past chats. Chats are saved already; listing them comes in a later step. */
@Composable
fun HistoryScreen(mood: CatMood, catMoves: Boolean, onBack: () -> Unit) {
    SignalScreen {
        BackBar(stringResource(R.string.screen_history), onBack)
        ScrollingBody {
            CatHero(mood, catMoves, size = 132.dp)
            EmptyNote(stringResource(R.string.history_empty_title), stringResource(R.string.history_empty_hint))
        }
    }
}
