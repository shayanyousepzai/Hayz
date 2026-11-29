package com.projectx.pa.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.connection.DisconnectResult
import com.projectx.pa.connection.LOCAL_SERVER_ADDRESS
import com.projectx.pa.connection.LinkStatus
import com.projectx.pa.settings.DeletedAll
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.DisconnectNotice
import com.projectx.pa.ui.common.GlassButton
import com.projectx.pa.ui.common.GlassCard
import com.projectx.pa.ui.common.GradientButton
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.common.StatusChip
import com.projectx.pa.ui.theme.BrandTheme

private data class ConnectionText(@StringRes val title: Int, @StringRes val hint: Int)

private fun textFor(status: LinkStatus) = when (status) {
    LinkStatus.NOT_CHECKED ->
        ConnectionText(R.string.title_not_checked, R.string.hint_not_checked)
    LinkStatus.CHECKING ->
        ConnectionText(R.string.title_checking, R.string.hint_checking)
    LinkStatus.ONLINE ->
        ConnectionText(R.string.title_online, R.string.hint_online)
    LinkStatus.OFFLINE ->
        ConnectionText(R.string.title_offline, R.string.hint_offline)
    LinkStatus.SETUP_NEEDED ->
        ConnectionText(R.string.title_setup_needed, R.string.hint_setup_needed)
    LinkStatus.AI_OFF ->
        ConnectionText(R.string.title_ai_off, R.string.hint_ai_off)
}

/** Everything the Connection card can ask for. */
class ConnectionActions(
    val check: () -> Unit,
    val setUp: () -> Unit,
    val disconnect: () -> Unit,
    val saveAddress: (String) -> Unit,
    val addressEdited: () -> Unit,
)

/** Settings: the connection, the AI switch, the privacy note and Delete all data. */
@Composable
fun SettingsScreen(
    status: LinkStatus,
    setUp: Boolean,
    aiOn: Boolean,
    address: String,
    checking: Boolean,
    working: Boolean,
    notice: DisconnectResult?,
    addressRejected: Boolean,
    deleted: DeletedAll?,
    onAiChange: (Boolean) -> Unit,
    readAloud: Boolean,
    onReadAloudChange: (Boolean) -> Unit,
    onDeleteAll: () -> Unit,
    actions: ConnectionActions,
    onBack: () -> Unit,
) {
    val colors = BrandTheme.colors
    val text = textFor(status)
    var confirming by rememberSaveable { mutableStateOf(false) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    var advanced by rememberSaveable { mutableStateOf(false) }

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
                    StatusChip(status, announce = false)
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
                if (notice != null) DisconnectNotice(notice)

                val full = Modifier.fillMaxWidth()
                if (setUp) {
                    GradientButton(
                        stringResource(R.string.button_check_connection),
                        onClick = actions.check,
                        enabled = aiOn && !checking && !working,
                    )
                    GlassButton(
                        stringResource(R.string.button_set_up_again),
                        actions.setUp,
                        full,
                        aiOn && !working,
                    )
                    GlassButton(stringResource(R.string.button_disconnect), { confirming = true }, full, !working)
                } else {
                    GradientButton(
                        stringResource(R.string.button_set_up),
                        onClick = actions.setUp,
                        enabled = aiOn && !working,
                    )
                    GlassButton(
                        stringResource(R.string.button_check_connection),
                        actions.check,
                        full,
                        aiOn && !checking && !working,
                    )
                }

                TextButton(onClick = { advanced = !advanced }) {
                    Text(stringResource(if (advanced) R.string.button_hide_advanced else R.string.button_advanced))
                }
                if (advanced) {
                    // Starts again from the saved address whenever that changes.
                    var typed by rememberSaveable(address) { mutableStateOf(address) }
                    OutlinedTextField(
                        value = typed,
                        onValueChange = {
                            typed = it
                            actions.addressEdited()
                        },
                        modifier = full,
                        label = { Text(stringResource(R.string.address_label)) },
                        singleLine = true,
                        isError = addressRejected,
                        supportingText = {
                            Text(
                                stringResource(
                                    if (addressRejected) R.string.address_invalid else R.string.address_help,
                                ),
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                    )
                    GlassButton(
                        stringResource(R.string.address_save),
                        { actions.saveAddress(typed) },
                        full,
                        !working && typed.trim() != address,
                    )
                }
            }
            AiCard(aiOn, enabled = !working, onAiChange)
            VoiceCard(readAloud, enabled = !working, onReadAloudChange)
            PrivacyCard(address)
            DeleteCard(deleted, aiOn, enabled = !working) { confirmingDelete = true }
        }
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.delete_data_question)) },
            text = { Text(stringResource(R.string.delete_data_warning)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingDelete = false
                        onDeleteAll()
                    },
                ) { Text(stringResource(R.string.button_delete_everything)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.button_cancel)) }
            },
        )
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.disconnect_question)) },
            text = { Text(stringResource(R.string.disconnect_warning)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirming = false
                        actions.disconnect()
                    },
                ) { Text(stringResource(R.string.button_disconnect)) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.button_cancel)) }
            },
        )
    }
}

/** The AI switch. */
@Composable
private fun AiCard(aiOn: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    SwitchCard(
        R.string.settings_ai,
        if (aiOn) R.string.settings_ai_on else R.string.settings_ai_off,
        aiOn,
        enabled,
        onChange,
    )
}

/** Whether answers to spoken messages are read aloud. */
@Composable
private fun VoiceCard(readAloud: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    SwitchCard(
        R.string.settings_voice,
        if (readAloud) R.string.settings_voice_on else R.string.settings_voice_off,
        readAloud,
        enabled,
        onChange,
    )
}

/** A card with one switch. The whole line can be tapped. */
@Composable
private fun SwitchCard(
    @StringRes title: Int,
    @StringRes hint: Int,
    on: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    GlassCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = on, enabled = enabled, role = Role.Switch, onValueChange = onChange),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = BrandTheme.colors.textMuted,
                )
            }
            Switch(checked = on, onCheckedChange = null, enabled = enabled)
        }
    }
}

/** Where messages and chats go, in plain words. */
@Composable
private fun PrivacyCard(address: String) {
    GlassCard {
        CardTitle(R.string.settings_privacy)
        val where = if (address == LOCAL_SERVER_ADDRESS) {
            stringResource(R.string.privacy_local)
        } else {
            stringResource(R.string.privacy_address, address)
        }
        val lines = listOf(
            where,
            stringResource(R.string.privacy_google),
            stringResource(R.string.privacy_remember),
            stringResource(R.string.privacy_voice),
            stringResource(R.string.privacy_contacts),
            stringResource(R.string.privacy_server),
            stringResource(R.string.privacy_phone),
        )
        for (line in lines) {
            Text(line, style = MaterialTheme.typography.bodyLarge, color = BrandTheme.colors.textMuted)
        }
    }
}

@Composable
private fun DeleteCard(deleted: DeletedAll?, aiOn: Boolean, enabled: Boolean, onDelete: () -> Unit) {
    GlassCard {
        CardTitle(R.string.settings_delete)
        Text(
            stringResource(R.string.delete_data_hint),
            style = MaterialTheme.typography.bodyLarge,
            color = BrandTheme.colors.textMuted,
        )
        if (deleted != null) {
            Column(
                // Screen readers announce the result.
                modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(
                        if (deleted.complete) R.string.delete_data_done else R.string.delete_data_failed,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (deleted.complete) BrandTheme.colors.text else BrandTheme.colors.warning,
                )
                if (!aiOn) {
                    Text(stringResource(R.string.delete_data_ai_stays_off), style = MaterialTheme.typography.bodyLarge)
                }
                if (deleted.connection == DisconnectResult.ONLY_FORGOTTEN) {
                    DisconnectNotice(DisconnectResult.ONLY_FORGOTTEN)
                }
            }
        }
        GlassButton(
            stringResource(R.string.button_delete_all_data),
            onDelete,
            Modifier.fillMaxWidth(),
            enabled,
        )
    }
}

@Composable
private fun CardTitle(@StringRes title: Int) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() },
    )
}
