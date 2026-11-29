package com.projectx.pa.actions

import com.projectx.pa.chat.Suggestion

/** What a suggestion's card offers. */
sealed interface CardState {
    /** "Do it" or "No thanks". */
    data object Ask : CardState

    /** Never answered, and the app has been restarted since (docs/04-ANDROID-PERMISSIONS.md §3). */
    data object Expired : CardState

    data object NotBuilt : CardState

    /** A detail is missing or wrong, or its time has passed. */
    data object Unusable : CardState

    data class Answered(val status: ActionStatus) : CardState
}

/** @param live true if the suggestion arrived since the app was started. */
fun cardState(suggestion: Suggestion, live: Boolean, nowMs: Long): CardState = when {
    suggestion.status != ActionStatus.WAITING -> CardState.Answered(suggestion.status)
    !canEverRun(suggestion.tool) -> CardState.NotBuilt
    !live -> CardState.Expired
    phoneActionOf(suggestion, nowMs) == null -> CardState.Unusable
    else -> CardState.Ask
}

/** Opening an app or the map changes nothing, so it happens without a question (F-10). */
fun runsAtOnce(tool: String): Boolean = tool == "open_app" || tool == "open_navigation"
