package com.projectx.pa.ui.heard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.GlassButton
import com.projectx.pa.ui.common.GlassRow
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.theme.BrandTheme

/** An app that can be picked: its name and its package. */
data class PickableApp(val label: String, val pkg: String)

/**
 * Reading messages aloud (D-062): switched on here, with the apps to read from. Phone only: nothing
 * is sent anywhere. Built from the shared pieces in ui/common, so a new look reaches it too.
 */
@Composable
fun MessagesScreen(
    on: Boolean,
    accessAllowed: Boolean,
    apps: List<PickableApp>,
    picked: Set<String>,
    waiting: Int,
    onSwitch: (Boolean) -> Unit,
    onAllowAccess: () -> Unit,
    onPick: (String, Boolean) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = BrandTheme.colors
    SignalScreen {
        BackBar(stringResource(R.string.screen_messages), onBack)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Text(stringResource(R.string.messages_intro), style = MaterialTheme.typography.bodyMedium) }
            item {
                GlassRow {
                    Row(
                        modifier = Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.messages_switch), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = on, onCheckedChange = onSwitch)
                    }
                }
            }
            if (on) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (accessAllowed) {
                        Text(stringResource(R.string.messages_access_on), color = colors.textMuted, style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text(stringResource(R.string.messages_access_needed), color = colors.warning, style = MaterialTheme.typography.bodyMedium)
                        GlassButton(stringResource(R.string.messages_allow_access), onClick = onAllowAccess, modifier = Modifier.fillMaxWidth())
                    }
                    }
                }
                if (waiting > 0) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.messages_waiting, waiting), modifier = Modifier.weight(1f))
                            TextButton(onClick = onClear) { Text(stringResource(R.string.messages_clear)) }
                        }
                    }
                }
                item {
                    Column {
                        Text(stringResource(R.string.messages_pick_apps), style = MaterialTheme.typography.titleSmall)
                        if (picked.isEmpty()) {
                            Text(stringResource(R.string.messages_no_apps), color = colors.warning, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                items(apps, key = { it.pkg }) { app ->
                    val isPicked = app.pkg in picked
                    val described = stringResource(if (isPicked) R.string.messages_app_on else R.string.messages_app_off, app.label)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Checkbox) { onPick(app.pkg, !isPicked) }
                            .semantics { stateDescription = described }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = isPicked, onCheckedChange = null)
                        Text(app.label, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
}
