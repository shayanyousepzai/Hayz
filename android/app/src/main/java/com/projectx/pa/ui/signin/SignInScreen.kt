package com.projectx.pa.ui.signin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.auth.MIN_PASSWORD_LENGTH
import com.projectx.pa.auth.SignInProgress
import com.projectx.pa.auth.SignInState
import com.projectx.pa.auth.looksLikeEmail
import com.projectx.pa.ui.common.BackBar
import com.projectx.pa.ui.common.GlassButton
import com.projectx.pa.ui.common.GlassCard
import com.projectx.pa.ui.common.GradientButton
import com.projectx.pa.ui.common.ScrollingBody
import com.projectx.pa.ui.common.SignalScreen
import com.projectx.pa.ui.theme.BrandTheme

/** What happened, in words, or null when there is nothing to say. */
private fun SignInProgress.message(): Int? = when (this) {
    SignInProgress.WAITING, SignInProgress.VERIFY_EMAIL, SignInProgress.DONE, SignInProgress.DONE_FIRST -> null
    SignInProgress.RESET_SENT -> R.string.signin_reset_sent
    SignInProgress.CANCELLED -> R.string.signin_cancelled
    SignInProgress.WRONG_DETAILS -> R.string.signin_wrong_details
    SignInProgress.NO_ACCOUNT -> R.string.signin_no_account
    SignInProgress.EMAIL_TAKEN -> R.string.signin_email_taken
    SignInProgress.WEAK_PASSWORD -> R.string.signin_weak_password
    SignInProgress.NO_GOOGLE_ACCOUNT -> R.string.signin_no_google_account
    SignInProgress.TOO_MANY_TRIES -> R.string.signin_too_many_tries
    SignInProgress.OFFLINE -> R.string.signin_offline
    SignInProgress.NOT_SET_UP -> R.string.signin_not_set_up
    SignInProgress.REFUSED -> R.string.signin_refused
    SignInProgress.UNREACHABLE -> R.string.signin_unreachable
    SignInProgress.FAILED -> R.string.signin_failed
}

/** What the sign-in screen can ask for. Each is one tap; the view model does the work. */
class SignInActions(
    val google: () -> Unit,
    val email: (email: String, password: String) -> Unit,
    val create: (email: String, password: String) -> Unit,
    val reset: (email: String) -> Unit,
    val checkVerified: () -> Unit,
    val sendAgain: () -> Unit,
    val usePairingCode: () -> Unit,
)

/**
 * Sign in with Google or with an email address (D-066). Shown the first time the app opens, and
 * from Settings. The one-time pairing code stays one tap away, for the owner's own server.
 *
 * @param available false in a build without a Firebase project, which can only use pairing codes.
 */
@Composable
fun SignInScreen(
    state: SignInState,
    available: Boolean,
    actions: SignInActions,
    onClose: () -> Unit,
) {
    val colors = BrandTheme.colors
    val emailField = rememberTextFieldState(state.email)
    val passwordField = rememberTextFieldState()
    val email = emailField.text.toString().trim()
    val password = passwordField.text.toString()
    val detailsOk = looksLikeEmail(email) && password.length >= MIN_PASSWORD_LENGTH
    val focus = LocalFocusManager.current
    val scroll = rememberScrollState()
    LaunchedEffect(state.progress) { scroll.animateScrollTo(0) }

    SignalScreen {
        BackBar(stringResource(R.string.screen_signin), onClose)
        ScrollingBody(scroll) {
            when {
                state.done -> {
                    Text(
                        stringResource(if (state.progress == SignInProgress.DONE_FIRST) R.string.signin_done_first else R.string.signin_done),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                    )
                }
                state.progress == SignInProgress.VERIFY_EMAIL -> {
                    Text(
                        stringResource(R.string.signin_verify_title),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                    )
                    GlassCard {
                        Text(
                            stringResource(R.string.signin_verify_body, state.email),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        GlassButton(
                            stringResource(R.string.signin_send_again),
                            onClick = actions.sendAgain,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.working,
                        )
                    }
                }
                !available -> {
                    Text(
                        stringResource(R.string.signin_not_set_up),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                }
                else -> {
                    Text(
                        stringResource(R.string.signin_intro),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    GlassButton(
                        stringResource(R.string.signin_google),
                        onClick = actions.google,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.working,
                    )
                    Text(
                        stringResource(R.string.signin_or_email),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                    )
                    GlassCard {
                        OutlinedTextField(
                            state = emailField,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.signin_email_label)) },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                autoCorrectEnabled = false,
                                imeAction = ImeAction.Next,
                            ),
                        )
                        OutlinedSecureTextField(
                            state = passwordField,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.signin_password_label)) },
                            supportingText = { Text(stringResource(R.string.signin_password_hint, MIN_PASSWORD_LENGTH)) },
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            onKeyboardAction = {
                                if (detailsOk && !state.working) {
                                    focus.clearFocus()
                                    actions.email(email, password)
                                }
                            },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = {
                                    focus.clearFocus()
                                    actions.create(email, password)
                                },
                                enabled = detailsOk && !state.working,
                            ) { Text(stringResource(R.string.signin_create)) }
                            TextButton(
                                onClick = { actions.reset(email) },
                                enabled = looksLikeEmail(email) && !state.working,
                            ) { Text(stringResource(R.string.signin_forgot)) }
                        }
                    }
                }
            }
            state.progress.message()?.let { said ->
                Text(
                    stringResource(said),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (state.progress == SignInProgress.RESET_SENT) colors.text else colors.warning,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (!state.done) {
                TextButton(onClick = actions.usePairingCode) { Text(stringResource(R.string.signin_use_code)) }
            }
        }
        // Below the scrolling part, so it stays in view above the keyboard.
        when {
            state.done -> GradientButton(stringResource(R.string.setup_done), onClick = onClose)
            state.progress == SignInProgress.VERIFY_EMAIL -> GradientButton(
                stringResource(if (state.working) R.string.signin_working else R.string.signin_verified),
                onClick = actions.checkVerified,
                enabled = !state.working,
            )
            available -> GradientButton(
                stringResource(if (state.working) R.string.signin_working else R.string.signin_email_button),
                onClick = {
                    focus.clearFocus()
                    actions.email(email, password)
                },
                enabled = detailsOk && !state.working,
            )
        }
    }
}
