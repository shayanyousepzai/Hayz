package com.projectx.pa.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.connection.LinkStatus
import com.projectx.pa.ui.cat.CatHero
import com.projectx.pa.ui.cat.CatMood
import com.projectx.pa.ui.cat.homeCatDp
import com.projectx.pa.ui.common.AiOffNote
import com.projectx.pa.ui.common.GlassButton
import com.projectx.pa.ui.common.GradientButton
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.common.StatusChip
import com.projectx.pa.ui.voice.Composer
import com.projectx.pa.ui.voice.VoiceUi

/**
 * Where the app opens: connection label, the cat, greeting, the other screens and the message box.
 * Until Setup is done, a "Finish setup" button stands where the message box will be, and while AI is
 * off a note that nothing can be sent.
 */
@Composable
fun HomeScreen(
    status: LinkStatus,
    mood: CatMood,
    catMoves: Boolean,
    draft: String,
    canSend: Boolean,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onSetUp: () -> Unit,
    onHistory: () -> Unit,
    onNotes: () -> Unit,
    onSettings: () -> Unit,
    voice: VoiceUi,
) {
    SignalScreen {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            StatusChip(status)
        }

        BoxWithConstraints(Modifier.weight(1f)) {
            val catSize = homeCatDp(maxHeight.value).dp
            Column(Modifier.fillMaxSize()) {
                ScrollingBody {
                    if (catSize > 0.dp) CatHero(mood, catMoves, catSize)
                    Text(
                        stringResource(R.string.home_greeting),
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        GlassButton(stringResource(R.string.screen_history), onHistory, Modifier.weight(1f))
                        GlassButton(stringResource(R.string.screen_notes), onNotes, Modifier.weight(1f))
                    }
                    GlassButton(stringResource(R.string.screen_settings), onSettings, Modifier.fillMaxWidth())
                }
            }
        }

        when (status) {
            LinkStatus.AI_OFF -> AiOffNote(onSettings)
            LinkStatus.SETUP_NEEDED ->
                GradientButton(stringResource(R.string.home_finish_setup), onClick = onSetUp)
            else -> Composer(draft, onDraftChange, onSend, canSend, voice)
        }
    }
}
