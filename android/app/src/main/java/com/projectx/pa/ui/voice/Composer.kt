package com.projectx.pa.ui.voice

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.ui.common.GlassButton
import com.projectx.pa.ui.common.GlassCard
import com.projectx.pa.ui.common.MessageBox
import com.projectx.pa.ui.theme.BrandTheme
import com.projectx.pa.voice.VoiceLanguage
import com.projectx.pa.voice.VoiceProblem
import com.projectx.pa.voice.VoiceState

/** What the screens show about voice, and what can be asked of it. */
class VoiceUi(
    val state: VoiceState,
    val language: VoiceLanguage,
    val onMic: () -> Unit,
    val onStopSpeaking: () -> Unit,
    val onLanguage: (VoiceLanguage) -> Unit,
    val onPhoneSettings: () -> Unit,
)

@StringRes
private fun nameOf(language: VoiceLanguage): Int = when (language) {
    VoiceLanguage.ENGLISH -> R.string.language_english
    VoiceLanguage.HINDI -> R.string.language_hindi
    VoiceLanguage.HINGLISH -> R.string.language_hinglish
    VoiceLanguage.URDU -> R.string.language_urdu
    VoiceLanguage.ARABIC -> R.string.language_arabic
}

/**
 * The bottom of Home and Chat: what voice is doing, the language choice, the message box and the
 * microphone.
 *
 * @param canSend false while a reply is awaited; the microphone waits too.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Composer(
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    canSend: Boolean,
    voice: VoiceUi,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        VoicePanel(voice)
        // With the keyboard open there is no room to spare, and typing needs no spoken language.
        if (!WindowInsets.isImeVisible) {
            Box(Modifier.align(Alignment.End)) { LanguageChoice(voice.language, voice.onLanguage) }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MessageBox(draft, onDraftChange, onSend, canSend, Modifier.weight(1f))
            MicButton(voice.state.listening, enabled = canSend || voice.state.listening, voice.onMic)
        }
    }
}

/** What is being heard, a way to stop the talking, or what went wrong. Nothing when voice is idle. */
@Composable
private fun VoicePanel(voice: VoiceUi) {
    val state = voice.state
    val muted = BrandTheme.colors.textMuted
    when {
        state.listening -> GlassCard(
            // Screen readers announce that the microphone is open.
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(
                stringResource(
                    when {
                        state.confirming -> R.string.voice_yes_or_no
                        state.secondTry -> R.string.voice_again
                        else -> R.string.voice_listening
                    },
                ),
                style = MaterialTheme.typography.titleMedium,
            )
            if (state.heard.isNotEmpty()) {
                Text(
                    state.heard,
                    // The words read in their own direction, for example right to left for Urdu.
                    style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                    maxLines = 3,
                    overflow = TextOverflow.StartEllipsis,
                )
            }
            state.onPhone?.let { onPhone ->
                Text(
                    stringResource(if (onPhone) R.string.voice_on_phone else R.string.voice_maybe_sent),
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                )
            }
        }
        state.speaking -> GlassButton(
            stringResource(R.string.voice_stop_speaking),
            voice.onStopSpeaking,
            Modifier.fillMaxWidth(),
        )
        state.problem != null -> {
            val language = stringResource(nameOf(voice.language))
            Text(
                stringResource(messageFor(state.problem), language),
                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = BrandTheme.colors.warning,
            )
            if (state.problem == VoiceProblem.NO_PERMISSION) {
                GlassButton(
                    stringResource(R.string.voice_phone_settings),
                    voice.onPhoneSettings,
                    Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@StringRes
private fun messageFor(problem: VoiceProblem): Int = when (problem) {
    VoiceProblem.NOT_HEARD -> R.string.voice_not_heard
    VoiceProblem.NO_PERMISSION -> R.string.voice_no_permission
    VoiceProblem.NO_LISTENER -> R.string.voice_no_listener
    VoiceProblem.NO_LANGUAGE -> R.string.voice_no_language
    VoiceProblem.NEEDS_INTERNET -> R.string.voice_needs_internet
    VoiceProblem.NO_VOICE -> R.string.voice_no_voice
    VoiceProblem.FAILED -> R.string.voice_failed
}

/** Which language you will speak. */
@Composable
private fun LanguageChoice(chosen: VoiceLanguage, onChoose: (VoiceLanguage) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val name = stringResource(nameOf(chosen))
    val label = stringResource(R.string.voice_language_label, name)
    TextButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = label }) {
        Text(stringResource(R.string.voice_language_button, name))
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        for (language in VoiceLanguage.entries) {
            DropdownMenuItem(
                text = { Text(stringResource(nameOf(language))) },
                onClick = {
                    open = false
                    onChoose(language)
                },
            )
        }
    }
}

/** Opens the microphone, or closes it while it is open. Solid while it is open. */
@Composable
private fun MicButton(listening: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = BrandTheme.colors
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(56.dp)
            .background(if (listening) colors.primary else colors.surfaceAlt, CircleShape),
    ) {
        Icon(
            painterResource(R.drawable.ic_mic),
            contentDescription = stringResource(if (listening) R.string.mic_stop else R.string.mic_label),
            tint = when {
                listening -> colors.onPrimary
                enabled -> colors.text
                else -> colors.textMuted
            },
        )
    }
}
