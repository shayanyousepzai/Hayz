package com.projectx.pa.ui.home

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.projectx.pa.R
import com.projectx.pa.connection.LinkStatus
import com.projectx.pa.ui.cat.Cat
import com.projectx.pa.ui.cat.CatMood
import com.projectx.pa.ui.common.AiOffNote
import com.projectx.pa.ui.common.GlassCard
import com.projectx.pa.ui.common.GradientButton
import com.projectx.pa.ui.common.RoundButton
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.common.StatusChip
import com.projectx.pa.ui.common.glassEdge
import com.projectx.pa.ui.common.saySoon
import com.projectx.pa.ui.theme.BrandTheme
import com.projectx.pa.ui.theme.MascotState
import com.projectx.pa.ui.voice.Composer
import com.projectx.pa.ui.voice.VoiceUi
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** A shortcut: it puts [words] in the message box, or opens Notes when there are none. */
class Shortcut(@DrawableRes val icon: Int, @StringRes val label: Int, @StringRes val words: Int?)

val IDEAS = listOf(
    Shortcut(R.drawable.ic_note, R.string.try_summarize, R.string.try_summarize_words),
    Shortcut(R.drawable.ic_calendar, R.string.try_plan, R.string.try_plan_words),
    Shortcut(R.drawable.ic_music, R.string.try_music, R.string.try_music_words),
    Shortcut(R.drawable.ic_video, R.string.try_youtube, R.string.try_youtube_words),
)

val TOOLS = listOf(
    Shortcut(R.drawable.ic_timer, R.string.tool_timer, R.string.tool_timer_words),
    Shortcut(R.drawable.ic_note, R.string.tool_notes, null),
    Shortcut(R.drawable.ic_translate, R.string.tool_translate, R.string.tool_translate_words),
    Shortcut(R.drawable.ic_calculator, R.string.tool_calculator, R.string.tool_calculator_words),
)

/**
 * Where the app opens: the cat peeking over the greeting card with the "Ask anything" field, ideas,
 * your day, quick tools and the bottom bar. Until Setup is done, a "Finish setup" button stands
 * where the field would be, and while AI is off a note that nothing can be sent.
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
    onNotes: () -> Unit,
    onTools: () -> Unit,
    onSettings: () -> Unit,
    voice: VoiceUi,
    bottomBar: @Composable () -> Unit,
) {
    val colors = BrandTheme.colors
    val ready = status != LinkStatus.AI_OFF && status != LinkStatus.SETUP_NEEDED
    SignalScreen {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(R.drawable.ic_sparkle),
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.padding(end = 10.dp).size(30.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        stringResource(R.string.home_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                }
                // Only speaks up when something needs attention.
                if (status != LinkStatus.ONLINE) StatusChip(status)
                RoundButton(R.drawable.ic_settings, R.string.screen_settings, onSettings, Modifier.padding(start = 8.dp))
            }

            Column {
                // The cat peeks over the card, with a speech bubble beside it.
                Row(
                    modifier = Modifier.fillMaxWidth().zIndex(1f).offset(y = 22.dp).padding(start = 40.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Cat(mood.pose, 134.dp, catMoves)
                    val calm = mood.pose == MascotState.IDLE
                    Surface(
                        modifier = Modifier
                            .padding(start = 8.dp, top = 12.dp)
                            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                        shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
                        color = colors.surface,
                        contentColor = colors.text,
                        border = glassEdge(),
                    ) {
                        Text(
                            stringResource(if (calm) R.string.hey_there else mood.words) + if (calm) " ✦" else "",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        )
                    }
                }
                GlassCard(padding = 16.dp, gap = 6.dp) {
                    Text(stringResource(greeting()), style = MaterialTheme.typography.headlineMedium)
                    Text(
                        stringResource(R.string.home_question),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                    )
                    when (status) {
                        LinkStatus.AI_OFF -> AiOffNote(onSettings)
                        LinkStatus.SETUP_NEEDED ->
                            GradientButton(stringResource(R.string.home_finish_setup), onClick = onSetUp)
                        else -> Composer(draft, onDraftChange, onSend, canSend, voice, home = true)
                    }
                }
            }

            if (ready) {
                for (pair in IDEAS.chunked(2)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        for (idea in pair) {
                            val words = stringResource(idea.words!!)
                            // Never overwrites something already typed.
                            IdeaTile(idea, { if (draft.isBlank()) onDraftChange(words) }, Modifier.weight(1f))
                        }
                    }
                }
            }
            YourDay()
            GlassCard(padding = 14.dp, gap = 8.dp) {
                Text(stringResource(R.string.quick_tools), style = MaterialTheme.typography.titleMedium)
                Row {
                    for (tool in TOOLS) {
                        val words = tool.words?.let { stringResource(it) }
                        ToolButton(tool, Modifier.weight(1f)) {
                            when {
                                words == null -> onNotes()
                                !ready -> onTools()
                                draft.isBlank() -> onDraftChange(words)
                            }
                        }
                    }
                }
            }
        }
        // With the keyboard open there is no room for it.
        if (!WindowInsets.isImeVisible) bottomBar()
    }
}

@StringRes
private fun greeting(): Int = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> R.string.greeting_morning
    in 12..16 -> R.string.greeting_afternoon
    else -> R.string.greeting_evening
}

/** Today's date and a way into the phone's calendar. Hayz does not read the calendar. */
@Composable
private fun YourDay() {
    val colors = BrandTheme.colors
    val context = LocalContext.current
    val missing = saySoon(R.string.day_missing)
    val open = {
        try {
            context.startActivity(
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: ActivityNotFoundException) {
            missing()
        }
    }
    val today = Calendar.getInstance().time
    GlassCard(padding = 14.dp, gap = 8.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = open),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.your_day), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.view_all) + "  →", style = MaterialTheme.typography.labelMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(18.dp), color = colors.surface, border = glassEdge()) {
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(SimpleDateFormat("d", Locale.ENGLISH).format(today), style = MaterialTheme.typography.headlineSmall, color = colors.text)
                    Text(SimpleDateFormat("MMM", Locale.ENGLISH).format(today), style = MaterialTheme.typography.labelMedium, color = colors.text)
                }
            }
            Surface(
                onClick = open,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(18.dp),
                color = colors.surfaceAlt,
                contentColor = colors.text,
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(stringResource(R.string.day_title), style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(R.string.day_hint), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                }
            }
        }
    }
}

@Composable
fun IdeaTile(idea: Shortcut, onClick: () -> Unit, modifier: Modifier) {
    val colors = BrandTheme.colors
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        shape = RoundedCornerShape(24.dp),
        color = colors.surface,
        contentColor = colors.text,
        border = glassEdge(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val youtube = idea.icon == R.drawable.ic_video
            Icon(
                painterResource(idea.icon),
                contentDescription = null,
                tint = if (youtube) Color(0xFFD0284A) else colors.accent,
            )
            Text(stringResource(idea.label), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ToolButton(tool: Shortcut, modifier: Modifier, onClick: () -> Unit) {
    val colors = BrandTheme.colors
    Column(
        modifier = modifier.clip(RoundedCornerShape(20.dp)).clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(shape = CircleShape, color = colors.surface, contentColor = colors.text, border = glassEdge()) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(painterResource(tool.icon), contentDescription = null)
            }
        }
        Text(stringResource(tool.label), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1)
    }
}
