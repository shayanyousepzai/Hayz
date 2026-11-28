package com.projectx.pa.ui.cat

import androidx.annotation.StringRes
import com.projectx.pa.R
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
 * Which cat to show elsewhere. Offline wins over sleeping (docs/09-SCREEN-PLAN.md §5). Thinking and
 * "AI off" join this order in the steps that build them.
 */
fun catMood(connection: HealthState, resting: Boolean): CatMood = when {
    connection == HealthState.OFFLINE -> CatMood(MascotState.OFFLINE, R.string.cat_offline)
    resting -> CatMood(MascotState.SLEEPING, R.string.cat_sleeping)
    else -> CatMood(MascotState.IDLE, R.string.cat_ready)
}
