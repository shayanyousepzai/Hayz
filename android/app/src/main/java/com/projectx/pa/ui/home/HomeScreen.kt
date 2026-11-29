package com.projectx.pa.ui.home

import com.projectx.pa.ui.theme.BrandTheme
import com.projectx.pa.ui.common.glassEdge
import com.projectx.pa.ui.common.GlassRow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.clickable
import androidx.annotation.StringRes
import androidx.annotation.DrawableRes
import java.util.Calendar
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
@OptIn(ExperimentalLayoutApi::class)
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
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    stringResource(R.string.home_tagline),
                    style = MaterialTheme.typography.bodySmall,
                    color = BrandTheme.colors.textMuted,
                )
            }
            StatusChip(status)
        }

        val ready = status != LinkStatus.AI_OFF && status != LinkStatus.SETUP_NEEDED
        BoxWithConstraints(Modifier.weight(1f)) {
            val catSize = homeCatDp(maxHeight.value).dp
            Column(Modifier.fillMaxSize()) {
                ScrollingBody {
                    if (catSize > 0.dp) CatHero(mood, catMoves, catSize)
                    Text(
                        stringResource(greeting()),
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                    )
                    // Ideas fill the message box; nothing is sent until you press send. They step
                    // aside once something is typed, so they never overwrite it.
                    if (ready && draft.isEmpty()) {
                        for (pair in IDEAS.chunked(2)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                for (idea in pair) {
                                    val words = stringResource(idea.words)
                                    IdeaTile(idea, { onDraftChange(words) }, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        when (status) {
            LinkStatus.AI_OFF -> AiOffNote(onSettings)
            LinkStatus.SETUP_NEEDED ->
                GradientButton(stringResource(R.string.home_finish_setup), onClick = onSetUp)
            else -> Composer(draft, onDraftChange, onSend, canSend, voice)
        }
        // With the keyboard open there is no room for it.
        if (!WindowInsets.isImeVisible) {
            Spacer(Modifier.height(10.dp))
            GlassRow {
                DockItem(R.drawable.ic_history, R.string.screen_history, onHistory, Modifier.weight(1f))
                DockItem(R.drawable.ic_note, R.string.screen_notes, onNotes, Modifier.weight(1f))
                DockItem(R.drawable.ic_settings, R.string.screen_settings, onSettings, Modifier.weight(1f))
            }
        }
    }
}

private class Idea(@DrawableRes val icon: Int, @StringRes val label: Int, @StringRes val words: Int)

private val IDEAS = listOf(
    Idea(R.drawable.ic_timer, R.string.try_timer, R.string.try_timer_words),
    Idea(R.drawable.ic_note, R.string.try_note, R.string.try_note_words),
    Idea(R.drawable.ic_directions, R.string.try_directions, R.string.try_directions_words),
    Idea(R.drawable.ic_apps, R.string.try_app, R.string.try_app_words),
)

@StringRes
private fun greeting(): Int = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> R.string.greeting_morning
    in 12..16 -> R.string.greeting_afternoon
    else -> R.string.greeting_evening
}

@Composable
private fun IdeaTile(idea: Idea, onClick: () -> Unit, modifier: Modifier) {
    val colors = BrandTheme.colors
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 60.dp),
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        contentColor = colors.text,
        border = glassEdge(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(idea.icon), contentDescription = null, tint = colors.accent)
            Text(stringResource(idea.label), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun DockItem(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit, modifier: Modifier) {
    Column(
        modifier = modifier.clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = BrandTheme.colors.accent)
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}
