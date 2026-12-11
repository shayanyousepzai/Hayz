package com.projectx.pa.auth

/** Where signing in with Google or email has got to (D-066). */
enum class SignInProgress {
    WAITING,
    VERIFY_EMAIL,
    RESET_SENT,
    CANCELLED,
    WRONG_DETAILS,
    NO_ACCOUNT,
    EMAIL_TAKEN,
    WEAK_PASSWORD,
    NO_GOOGLE_ACCOUNT,
    TOO_MANY_TRIES,
    OFFLINE,
    NOT_SET_UP,

    /** The server refused the sign-in, for example a blocked account. */
    REFUSED,
    UNREACHABLE,
    FAILED,
    DONE_FIRST,
    DONE,
}

/** [email] is the address waiting to be verified, shown so the person knows where to look. */
data class SignInState(
    val progress: SignInProgress = SignInProgress.WAITING,
    val email: String = "",
    val working: Boolean = false,
) {
    val done: Boolean get() = progress == SignInProgress.DONE || progress == SignInProgress.DONE_FIRST
}

/** What a Firebase answer means for the screen. A [AuthOutcome.Proof] is handled before this. */
fun AuthOutcome.toProgress(): SignInProgress = when (this) {
    is AuthOutcome.Proof -> SignInProgress.WAITING
    is AuthOutcome.VerifyEmail -> SignInProgress.VERIFY_EMAIL
    AuthOutcome.ResetSent -> SignInProgress.RESET_SENT
    AuthOutcome.Cancelled -> SignInProgress.CANCELLED
    AuthOutcome.WrongDetails -> SignInProgress.WRONG_DETAILS
    AuthOutcome.NoAccount -> SignInProgress.NO_ACCOUNT
    AuthOutcome.EmailTaken -> SignInProgress.EMAIL_TAKEN
    AuthOutcome.WeakPassword -> SignInProgress.WEAK_PASSWORD
    AuthOutcome.NoGoogleAccount -> SignInProgress.NO_GOOGLE_ACCOUNT
    AuthOutcome.TooManyTries -> SignInProgress.TOO_MANY_TRIES
    AuthOutcome.Offline -> SignInProgress.OFFLINE
    AuthOutcome.NotSetUp -> SignInProgress.NOT_SET_UP
    AuthOutcome.Failed -> SignInProgress.FAILED
}

/** A rough check before asking Firebase, so a typo is caught on the phone. */
fun looksLikeEmail(text: String): Boolean = Regex("""[^\s@]+@[^\s@]+\.[^\s@]+""").matches(text.trim())

/** Firebase's own minimum is 6 characters. */
const val MIN_PASSWORD_LENGTH = 6
