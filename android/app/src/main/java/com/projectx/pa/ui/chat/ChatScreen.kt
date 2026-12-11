package com.projectx.pa.ui.chat

import com.projectx.pa.ui.theme.MascotState
import com.projectx.pa.ui.common.RoundButton
import com.projectx.pa.ui.common.CatAvatar
import com.projectx.pa.connection.LinkStatus
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.projectx.pa.ui.common.EmptyNote
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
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
    status: LinkStatus,
    onHistory: () -> Unit,
    offer: OfferUi? = null,
) {
    SignalScreen {
        var menu by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The face is also the way back.
            val backWords = stringResource(R.string.back)
            CatAvatar(
                52.dp,
                Modifier.clickable(role = Role.Button, onClick = onBack).semantics { contentDescription = backWords },
            )
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                // Says who answered, once someone has. "fake" is the practice AI.
                val who = chat.provider?.takeIf { it == "fake" }?.let { stringResource(R.string.provider_practice) }
                StatusLine(status, who)
            }
            if (aiOn) RoundButton(R.drawable.ic_wave, R.string.mic_label, voice.onMic)
            Box {
                RoundButton(R.drawable.ic_more, R.string.menu_more, { menu = true })
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.button_new_chat)) },
                        // Nothing to start over from an empty chat, and a reply on its way stays on screen.
                        enabled = chat.messages.isNotEmpty() && chat.waitingFor == null,
                        onClick = {
                            menu = false
                            onNewChat()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.screen_history)) },
                        onClick = {
                            menu = false
                            onHistory()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.screen_settings)) },
                        onClick = {
                            menu = false
                            onSettings()
                        },
                    )
                }
            }
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val roomForCat = maxHeight >= MIN_ROOM_FOR_CAT_DP.dp
            Column(Modifier.fillMaxSize()) {
                // The cat speaks up when it is doing something or something went wrong.
                if (mood.pose != MascotState.IDLE && roomForCat) CatRow(mood, catMoves)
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
                        offer,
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

/** A green dot and "Online", or whatever is true instead. */
@Composable
private fun StatusLine(status: LinkStatus, who: String?) {
    val colors = BrandTheme.colors
    val (words, dot) = when (status) {
        LinkStatus.NOT_CHECKED -> R.string.chip_not_checked to colors.textMuted
        LinkStatus.CHECKING -> R.string.chip_checking to colors.warning
        LinkStatus.ONLINE -> R.string.chip_online to colors.success
        LinkStatus.OFFLINE -> R.string.chip_offline to colors.error
        LinkStatus.SETUP_NEEDED -> R.string.chip_setup_needed to colors.warning
        LinkStatus.AI_OFF -> R.string.chip_ai_off to colors.textMuted
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(dot, CircleShape))
        Text(
            stringResource(words) + if (who != null) " · $who" else "",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
        )
    }
}
