package com.projectx.pa.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.projectx.pa.BuildConfig
import com.projectx.pa.R
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.home.IDEAS
import com.projectx.pa.ui.home.IdeaTile
import com.projectx.pa.ui.home.Shortcut
import com.projectx.pa.ui.home.TOOLS

// Reminders and Memory open their screens, like Notes.
private val REMINDERS = Shortcut(R.drawable.ic_timer, R.string.tool_reminders, null)
private val MEMORY = Shortcut(R.drawable.ic_lock, R.string.tool_memory, null)
private val LISTS = Shortcut(R.drawable.ic_list, R.string.tool_lists, null)
private val PHOTO = Shortcut(R.drawable.ic_camera, R.string.tool_photo, null)
private val MESSAGES = Shortcut(R.drawable.ic_message, R.string.tool_messages, null)
private val BRIEF = Shortcut(R.drawable.ic_sun, R.string.tool_brief, R.string.tool_brief_words)

/** Every shortcut in one place. */
@Composable
fun ToolsScreen(
    onWords: (String) -> Unit,
    onNotes: () -> Unit,
    onReminders: () -> Unit,
    onMemory: () -> Unit,
    onLists: () -> Unit,
    onPhoto: () -> Unit,
    onMessages: () -> Unit,
    onBack: () -> Unit,
    bottomBar: @Composable () -> Unit,
) {
    SignalScreen {
        BackBar(stringResource(R.string.screen_tools), onBack)
        ScrollingBody {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IdeaTile(REMINDERS, onReminders, Modifier.weight(1f))
                IdeaTile(MEMORY, onMemory, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IdeaTile(LISTS, onLists, Modifier.weight(1f))
                IdeaTile(PHOTO, onPhoto, Modifier.weight(1f))
            }
            val briefWords = stringResource(R.string.tool_brief_words)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Reading messages is left out of the downloadable app (D-069), so its tile is too.
                if (BuildConfig.READS_NOTIFICATIONS) IdeaTile(MESSAGES, onMessages, Modifier.weight(1f))
                IdeaTile(BRIEF, { onWords(briefWords) }, Modifier.weight(1f))
                if (!BuildConfig.READS_NOTIFICATIONS) Spacer(Modifier.weight(1f))
            }
            for (pair in (TOOLS + IDEAS).chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (tool in pair) {
                        val words = tool.words?.let { stringResource(it) }
                        IdeaTile(tool, { if (words == null) onNotes() else onWords(words) }, Modifier.weight(1f))
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        bottomBar()
    }
}
