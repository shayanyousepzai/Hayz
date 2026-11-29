package com.projectx.pa.ui.voice

import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
            // The words as they are heard, or the invitation to speak.
            Text(
                state.heard.ifEmpty { stringResource(R.string.speak_now) },
                // The words read in their own direction, for example right to left for Urdu.
                style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Content),
                color = BrandTheme.colors.textMuted,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.StartEllipsis,
            )
            Box(contentAlignment = Alignment.Center) {
                Orb(240.dp, active = true)
                Icon(
                    painterResource(R.drawable.ic_mic),
                    contentDescription = null,
                    tint = Color(0xFF1C1C1E),
                    modifier = Modifier.size(64.dp),
                )
            }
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
        Button(
            onClick = voice.onMic,
            shape = CircleShape,
            border = glassEdge(),
            colors = ButtonDefaults.buttonColors(
                containerColor = BrandTheme.colors.surface,
                contentColor = BrandTheme.colors.text,
            ),
            modifier = Modifier.heightIn(min = 52.dp),
        ) {
            Icon(painterResource(R.drawable.ic_stop), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.listening_stop), style = MaterialTheme.typography.labelLarge)
        }
    }
}
