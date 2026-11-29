package com.projectx.pa.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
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
import com.projectx.pa.ui.common.MessageBox
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.common.StatusChip
import com.projectx.pa.ui.theme.BrandTheme

/**
 * Where the app opens: connection label, the cat, greeting, the other screens and the message box.
 * Until Setup is done, a "Finish setup" button stands where the message box will be, and while AI is
 * off a note that nothing can be sent. The microphone beside the box waits for voice to be built.
 */
@Composable
fun HomeScreen(
    status: LinkStatus,
    mood: CatMood,
    catMoves: Boolean,
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onSetUp: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
) {
    var voiceAsked by rememberSaveable { mutableStateOf(false) }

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
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        GlassButton(stringResource(R.string.screen_history), onHistory, Modifier.weight(1f))
                        GlassButton(stringResource(R.string.screen_settings), onSettings, Modifier.weight(1f))
                    }
                }
            }
        }

        when (status) {
            LinkStatus.AI_OFF -> AiOffNote(onSettings)
            LinkStatus.SETUP_NEEDED ->
                GradientButton(stringResource(R.string.home_finish_setup), onClick = onSetUp)
            else -> {
                if (voiceAsked) {
                    Text(
                        stringResource(R.string.voice_later),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrandTheme.colors.textMuted,
                        textAlign = TextAlign.End,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MessageBox(draft, onDraftChange, onSend, canSend = true, Modifier.weight(1f))
                    MicButton { voiceAsked = true }
                }
            }
        }
    }
}

/** Voice is not built yet, so the button is dimmed and says so when tapped. */
@Composable
private fun MicButton(onClick: () -> Unit) {
    val colors = BrandTheme.colors
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(56.dp)
            .alpha(0.4f)
            .background(Brush.linearGradient(listOf(colors.accentGlow, colors.primary)), CircleShape),
    ) {
        Icon(
            painterResource(R.drawable.ic_mic),
            contentDescription = stringResource(R.string.mic_label),
            tint = colors.onPrimary,
        )
    }
}
