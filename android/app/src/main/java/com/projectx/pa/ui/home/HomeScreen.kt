package com.projectx.pa.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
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
import com.projectx.pa.health.HealthState
import com.projectx.pa.ui.common.GlassButton
import com.projectx.pa.ui.common.MessageBox
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.common.StatusChip

/** Where the app opens: connection label, greeting, the other screens and the message box. */
@Composable
fun HomeScreen(
    connection: HealthState,
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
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
            StatusChip(connection)
        }

        // The cat arrives here in the next step.
        ScrollingBody {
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

        MessageBox(draft, onDraftChange, onSend, canSend = draft.isNotBlank())
    }
}
