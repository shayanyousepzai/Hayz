package com.projectx.pa.ui.voice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.ui.common.GlassButton
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.common.glassEdge
import com.projectx.pa.ui.theme.BrandTheme

/** The whole screen while the microphone is open for a message. */
@Composable
fun ListeningScreen(voice: VoiceUi) {
    // onMic closes the microphone while it is open.
    BackHandler(onBack = voice.onMic)
    val state = voice.state
    SignalScreen {
        IconButton(
            onClick = voice.onMic,
            modifier = Modifier
                .align(Alignment.End)
                .background(BrandTheme.colors.surface, CircleShape)
                .border(glassEdge(), CircleShape),
        ) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.mic_stop))
        }
        ScrollingBody {
            Text(
                stringResource(if (state.secondTry) R.string.voice_again else R.string.voice_listening),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                // Screen readers announce that the microphone is open.
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (state.heard.isNotEmpty()) {
                Text(
                    state.heard,
                    // The words read in their own direction, for example right to left for Urdu.
                    style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.StartEllipsis,
                )
            }
            Orb(200.dp, active = true)
            VoiceWave()
            state.onPhone?.let { onPhone ->
                Text(
                    stringResource(if (onPhone) R.string.voice_on_phone else R.string.voice_maybe_sent),
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrandTheme.colors.textMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
        GlassButton(stringResource(R.string.listening_stop), voice.onMic, Modifier.fillMaxWidth(0.7f))
    }
}
