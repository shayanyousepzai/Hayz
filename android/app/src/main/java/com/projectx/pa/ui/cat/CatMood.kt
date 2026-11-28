package com.projectx.pa.ui.cat

import androidx.annotation.StringRes
import com.projectx.pa.R
import com.projectx.pa.health.HealthState
import com.projectx.pa.ui.theme.MascotState

/** How long without a touch before the cat sleeps. */
const val REST_AFTER_MS = 120_000L

/** A pose and the words that go with it. The cat is never the only clue. */
data class CatMood(val pose: MascotState, @param:StringRes val words: Int)

/**
 * Which cat to show. Offline wins over sleeping (docs/09-SCREEN-PLAN.md §5). Thinking, excited,
 * error and "AI off" join this order in the steps that build them.
 */
fun catMood(connection: HealthState, resting: Boolean): CatMood = when {
    connection == HealthState.OFFLINE -> CatMood(MascotState.OFFLINE, R.string.cat_offline)
    resting -> CatMood(MascotState.SLEEPING, R.string.cat_sleeping)
    else -> CatMood(MascotState.IDLE, R.string.cat_ready)
}
