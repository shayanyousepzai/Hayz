package com.projectx.pa.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.home.IDEAS
import com.projectx.pa.ui.home.IdeaTile
import com.projectx.pa.ui.home.TOOLS

/** Every shortcut in one place. */
@Composable
fun ToolsScreen(onWords: (String) -> Unit, onNotes: () -> Unit, onBack: () -> Unit, bottomBar: @Composable () -> Unit) {
    SignalScreen {
        BackBar(stringResource(R.string.screen_tools), onBack)
        ScrollingBody {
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
