package com.projectx.pa.ui.cat

import androidx.annotation.StringRes
import com.projectx.pa.R
import com.projectx.pa.chat.ChatFailure
import com.projectx.pa.connection.SetupProgress
import com.projectx.pa.health.HealthState
import com.projectx.pa.ui.theme.MascotState

/** How long without a touch before the cat sleeps. */
const val REST_AFTER_MS = 120_000L

/** A pose and the words that go with it. The cat is never the only clue. */
data class CatMood(val pose: MascotState, @param:StringRes val words: Int)

/** The cat on the Setup screen: it says what happened, and is excited the first time it works. */
fun setupMood(progress: SetupProgress): CatMood = when (progress) {
    SetupProgress.WAITING -> CatMood(MascotState.IDLE, R.string.cat_ready)
    SetupProgress.CONNECTING -> CatMood(MascotState.IDLE, R.string.cat_connecting)
    SetupProgress.BAD_CODE -> CatMood(MascotState.ERROR, R.string.cat_bad_code)
    SetupProgress.UNREACHABLE -> CatMood(MascotState.ERROR, R.string.cat_unreachable)
    SetupProgress.FAILED -> CatMood(MascotState.ERROR, R.string.cat_failed)
    SetupProgress.CONNECTED_FIRST -> CatMood(MascotState.EXCITED, R.string.cat_all_set)
    SetupProgress.CONNECTED -> CatMood(MascotState.IDLE, R.string.cat_all_set)
}

/**
 * Which cat to show elsewhere. When more than one thing is true, the first of these wins: sleeping
 * because AI is off, listening, thinking, error, speaking, offline, sleeping because untouched, ready
 * (docs/09-SCREEN-PLAN.md §5, docs/02-FEATURES.md §5).
 *
 * @param failure why the newest message got no reply, if it got none.
 */
fun catMood(
    connection: HealthState,
    resting: Boolean,
    thinking: Boolean = false,
    failure: ChatFailure? = null,
    aiOff: Boolean = false,
    listening: Boolean = false,
    speaking: Boolean = false,
): CatMood = when {
    aiOff -> CatMood(MascotState.SLEEPING, R.string.cat_sleeping)
    listening -> CatMood(MascotState.LISTENING, R.string.cat_listening)
    thinking -> CatMood(MascotState.THINKING, R.string.cat_thinking)
    // A message kept on the phone is not something that went wrong.
    failure != null && failure != ChatFailure.KeptOnPhone -> CatMood(MascotState.ERROR, wordsFor(failure))
    speaking -> CatMood(MascotState.SPEAKING, R.string.cat_speaking)
    connection == HealthState.OFFLINE -> CatMood(MascotState.OFFLINE, R.string.cat_offline)
    resting -> CatMood(MascotState.SLEEPING, R.string.cat_sleeping)
    else -> CatMood(MascotState.IDLE, R.string.cat_ready)
}

@StringRes
private fun wordsFor(failure: ChatFailure): Int = when (failure) {
    ChatFailure.Unreachable -> R.string.cat_unreachable
    ChatFailure.AiNotAnswering -> R.string.cat_ai_not_answering
    ChatFailure.Quota -> R.string.cat_quota
    ChatFailure.Blocked -> R.string.cat_blocked
    is ChatFailure.TooMany -> R.string.cat_too_many
    ChatFailure.NotSetUp -> R.string.cat_not_set_up
    ChatFailure.Other, ChatFailure.Interrupted, ChatFailure.AiOff, ChatFailure.KeptOnPhone ->
        R.string.cat_failed
}
