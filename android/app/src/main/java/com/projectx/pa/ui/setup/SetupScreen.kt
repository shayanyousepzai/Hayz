package com.projectx.pa.ui.setup

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.projectx.pa.R
import com.projectx.pa.connection.DisconnectResult
import com.projectx.pa.connection.PAIRING_CODE_LENGTH
import com.projectx.pa.connection.SetupProgress
import com.projectx.pa.connection.cleanCode
import com.projectx.pa.ui.cat.CatHero
import com.projectx.pa.ui.cat.CatSays
import com.projectx.pa.ui.cat.MIN_ROOM_FOR_CAT_DP
import com.projectx.pa.ui.cat.setupMood
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.DisconnectNotice
import com.projectx.pa.ui.common.GlassCard
import com.projectx.pa.ui.common.GradientButton
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.theme.BrandTextStyles
import com.projectx.pa.ui.theme.BrandTheme
import com.projectx.pa.ui.theme.MASCOT_MIN_ANIMATED_DP

private const val ROOM_FOR_STEPS_AND_CAT_DP = 320f

/** Keeps only what a code can contain: capital letters and digits, eight at most. */
private val CodeOnly = InputTransformation {
    val typed = asCharSequence().toString()
    val clean = cleanCode(typed)
    if (clean != typed) replace(0, length, clean)
}

/** Draws the dash in the middle of the code. It is not part of what was typed. */
private val DashInTheMiddle = OutputTransformation {
    if (length > 4) insert(4, "-")
}

/**
 * Connects the phone to the server with a one-time code.
 *
 * @param setUp whether the phone already has a key; if not, the screen offers "Skip for now".
 * @param notice set when a changed server address left the old server untold.
 */
@Composable
fun SetupScreen(
    progress: SetupProgress,
    setUp: Boolean,
    notice: DisconnectResult?,
    catMoves: Boolean,
    onConnect: (String) -> Unit,
    onClose: () -> Unit,
) {
    val colors = BrandTheme.colors
    val typed = rememberTextFieldState()
    val code = typed.text.toString()
    val done = progress == SetupProgress.CONNECTED || progress == SetupProgress.CONNECTED_FIRST
    val canConnect = code.length == PAIRING_CODE_LENGTH && progress != SetupProgress.CONNECTING
    val focus = LocalFocusManager.current
    val connect = {
        focus.clearFocus() // puts the keyboard away so the result can be seen
        onConnect(code)
    }
    val scroll = rememberScrollState()
    // The cat at the top says what happened, so bring it into view.
    LaunchedEffect(progress) { scroll.animateScrollTo(0) }

    SignalScreen {
        BackBar(stringResource(R.string.screen_setup), onClose)
        BoxWithConstraints(Modifier.weight(1f)) {
            // In little height (a phone sideways) the cat's words stand in for it, so the steps show.
            // The success screen has little else on it, so its cat needs less.
            val roomForCat = maxHeight >= (if (done) MIN_ROOM_FOR_CAT_DP else ROOM_FOR_STEPS_AND_CAT_DP).dp
            Column(Modifier.fillMaxSize()) {
                ScrollingBody(scroll) {
                    val mood = setupMood(progress)
                    if (roomForCat) {
                        CatHero(mood, catMoves, size = if (done) 176.dp else MASCOT_MIN_ANIMATED_DP.dp)
                    } else {
                        CatSays(mood)
                    }
                    if (done) {
                        Text(stringResource(R.string.setup_connected_hint), style = MaterialTheme.typography.bodyLarge)
                    } else {
                        val hint = when (progress) {
                            SetupProgress.BAD_CODE -> R.string.setup_bad_code_hint
                            SetupProgress.UNREACHABLE -> R.string.setup_unreachable_hint
                            SetupProgress.FAILED -> R.string.setup_failed_hint
                            else -> R.string.setup_intro
                        }
                        Text(
                            stringResource(hint),
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                        )
                        if (notice == DisconnectResult.ONLY_FORGOTTEN) DisconnectNotice(notice)
                        GlassCard {
                            Text(stringResource(R.string.setup_step_command), style = MaterialTheme.typography.bodyMedium)
                            SelectionContainer {
                                Text(
                                    stringResource(R.string.setup_command),
                                    style = BrandTextStyles.mono,
                                    color = colors.accentGlow,
                                )
                            }
                            Text(stringResource(R.string.setup_step_code), style = MaterialTheme.typography.bodyMedium)
                            OutlinedTextField(
                                state = typed,
                                inputTransformation = CodeOnly,
                                outputTransformation = DashInTheMiddle,
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.setup_code_label)) },
                                lineLimits = TextFieldLineLimits.SingleLine,
                                textStyle = BrandTextStyles.mono.copy(fontSize = 24.sp, lineHeight = 32.sp),
                                shape = RoundedCornerShape(16.dp),
                                // A password keyboard neither suggests nor learns what is typed.
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    autoCorrectEnabled = false,
                                    imeAction = ImeAction.Done,
                                ),
                                onKeyboardAction = { if (canConnect) connect() },
                            )
                        }
                        Text(
                            stringResource(R.string.setup_other_phones),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted,
                            textAlign = TextAlign.Center,
                        )
                        if (!setUp) {
                            TextButton(onClick = onClose) { Text(stringResource(R.string.setup_skip)) }
                        }
                    }
                }
            }
        }
        // Below the scrolling part, so it stays in view above the keyboard.
        if (done) {
            GradientButton(stringResource(R.string.setup_done), onClick = onClose)
        } else {
            GradientButton(
                stringResource(
                    if (progress == SetupProgress.CONNECTING) R.string.setup_connecting else R.string.setup_connect,
                ),
                onClick = connect,
                enabled = canConnect,
            )
        }
    }
}
