package com.projectx.pa.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.health.HealthState
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.GlassCard
import com.projectx.pa.ui.common.GradientButton
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.common.StatusChip
import com.projectx.pa.ui.theme.BrandTheme

private data class ConnectionText(@StringRes val title: Int, @StringRes val hint: Int)

private fun textFor(state: HealthState) = when (state) {
    HealthState.NOT_CHECKED ->
        ConnectionText(R.string.title_not_checked, R.string.hint_not_checked)
    HealthState.CHECKING ->
        ConnectionText(R.string.title_checking, R.string.hint_checking)
    HealthState.ONLINE ->
        ConnectionText(R.string.title_online, R.string.hint_online)
    HealthState.OFFLINE ->
        ConnectionText(R.string.title_offline, R.string.hint_offline)
}

/** Settings. So far only the connection; the other settings arrive in later steps. */
@Composable
fun SettingsScreen(connection: HealthState, onCheckConnection: () -> Unit, onBack: () -> Unit) {
    val colors = BrandTheme.colors
    val text = textFor(connection)
    SignalScreen {
        BackBar(stringResource(R.string.screen_settings), onBack)
        ScrollingBody {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.settings_connection),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    StatusChip(connection, announce = false)
                }
                Column(
                    // Screen readers announce the new result.
                    modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(text.title), style = MaterialTheme.typography.headlineSmall)
                    Text(
                        stringResource(text.hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textMuted,
                    )
                }
                GradientButton(
                    stringResource(R.string.button_check_connection),
                    onClick = onCheckConnection,
                    enabled = connection != HealthState.CHECKING,
                )
            }
            Text(
                stringResource(R.string.settings_more_later),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}
