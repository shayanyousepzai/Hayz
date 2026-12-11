package com.projectx.pa.ui.settings

import com.projectx.pa.ui.theme.useAppearance
import com.projectx.pa.ui.theme.savedAppearance
import com.projectx.pa.ui.theme.Appearance
import androidx.compose.runtime.remember
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.selection.selectable
import com.projectx.pa.voice.VoiceLanguage
import com.projectx.pa.ui.voice.nameOf
import com.projectx.pa.ui.voice.LanguageChoice
import com.projectx.pa.ui.common.glass
import com.projectx.pa.ui.common.GlassRow
import com.projectx.pa.ui.common.CatAvatar
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.annotation.DrawableRes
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
    language: VoiceLanguage,
    onLanguage: (VoiceLanguage) -> Unit,
    handsFree: Boolean,
    onHandsFreeChange: (Boolean) -> Unit,
    bottomBar: @Composable () -> Unit,
) {
    val colors = BrandTheme.colors
    val text = textFor(status)
    var confirming by rememberSaveable { mutableStateOf(false) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    var advanced by rememberSaveable { mutableStateOf(false) }

    // Which line is open. Connection starts open until the phone is set up.
    var open by rememberSaveable { mutableStateOf(if (setUp && notice == null) "" else CONNECTION) }
    LaunchedEffect(notice) { if (notice != null && open.isEmpty()) open = CONNECTION }
    val toggle = { line: String -> open = if (open == line) "" else line }
    val version = "v" + LocalContext.current.let { it.packageManager.getPackageInfo(it.packageName, 0).versionName }

    val context = LocalContext.current
    var look by remember { mutableStateOf(savedAppearance(context)) }

    SignalScreen {
        ScrollingBody {
            CatAvatar(88.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )
            }
            GlassCard(padding = 12.dp, gap = 2.dp) {
                Line(R.drawable.ic_sun, R.string.row_appearance, { toggle(LOOK) }, value = stringResource(look.words))
                if (open == LOOK) {
                    for (choice in Appearance.entries) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(selected = choice == look, role = Role.RadioButton) {
                                    look = choice
                                    useAppearance(context, choice)
                                }
                                .heightIn(min = 48.dp)
                                .padding(start = 52.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = choice == look, onClick = null)
                            Text(stringResource(choice.words), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                Line(R.drawable.ic_wave, R.string.row_voice, { toggle(VOICE) }, value = stringResource(nameOf(language)))
                if (open == VOICE) {
                    Box { LanguageChoice(language, onLanguage) }
                    VoiceCard(readAloud, enabled = !working, onReadAloudChange)
                    HandsFreeCard(handsFree, onHandsFreeChange)
                }
                Line(R.drawable.ic_lock, R.string.row_privacy, { toggle(PRIVACY) }, hint = stringResource(R.string.row_privacy_hint))
                if (open == PRIVACY) {
                    AiCard(aiOn, enabled = !working, onAiChange)
                    PrivacyCard(address)
                    DeleteCard(deleted, aiOn, enabled = !working) { confirmingDelete = true }
                }
                Line(R.drawable.ic_settings, R.string.settings_connection, { toggle(CONNECTION) })
                if (open == CONNECTION) GlassCard {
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
            }
            Text(
                stringResource(R.string.app_name) + " " + version,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
            )
            // Signing out is disconnecting this phone from your server; it asks first.
            if (setUp) {
                GlassRow {
                    TextButton(
                        onClick = { confirming = true },
                        enabled = !working,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_logout), contentDescription = null, tint = colors.error)
                        Text("  " + stringResource(R.string.log_out), color = colors.error)
                    }
                }
            }
        }
        bottomBar()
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

/** Hands-free: listening for "Hey Z" (D-040, D-057). Off until switched on. */
@Composable
private fun HandsFreeCard(on: Boolean, onChange: (Boolean) -> Unit) {
    SwitchCard(
        R.string.settings_hands_free,
        if (on) R.string.settings_hands_free_on else R.string.settings_hands_free_off,
        on,
        enabled = true,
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

private const val VOICE = "voice"
private const val LOOK = "look"
private const val PRIVACY = "privacy"
private const val CONNECTION = "connection"

/** One line of the list: an icon in a circle, a name, and what it is set to. The whole line can be tapped. */
@Composable
private fun Line(
    @DrawableRes icon: Int,
    @StringRes title: Int,
    onClick: () -> Unit,
    hint: String? = null,
    value: String? = null,
    tint: Color = BrandTheme.colors.text,
) {
    val colors = BrandTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 50.dp)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).glass(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        }
        if (value != null) Text(value, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, modifier = Modifier.size(16.dp))
    }
}
