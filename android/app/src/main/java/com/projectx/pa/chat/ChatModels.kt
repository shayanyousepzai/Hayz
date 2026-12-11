package com.projectx.pa.chat

import com.projectx.pa.actions.ActionStatus

enum class Role { USER, ASSISTANT }

/**
 * One message as the server wants it. [photo] is a JPEG sent with the newest message only (D-061).
 */
data class Turn(val role: Role, val text: String, val photo: ByteArray? = null)

/** Something the AI proposes the phone could do. Nothing runs without the phone checking it again. */
data class Suggestion(
    val tool: String,
    val args: Map<String, String>,
    val status: ActionStatus = ActionStatus.WAITING,
)

/**
 * One message on the screen. [failure] is set on a message that did not get through.
 *
 * @param createdAt when it was said, in milliseconds since 1970.
 * @param local true for a command handled on the phone and its answer ("local only",
 *   docs/02-FEATURES.md §1). They are never sent to the AI.
 * @param photo a JPEG to ask about (D-061). It is only kept in memory while the message is being
 *   sent, never saved, so a chat opened later shows the words alone.
 */
data class ChatMessage(
    val id: Long,
    val role: Role,
    val text: String,
    val suggestions: List<Suggestion> = emptyList(),
    val failure: ChatFailure? = null,
    val createdAt: Long = 0,
    val local: Boolean = false,
    val photo: ByteArray? = null,
)

/** Why a message got no reply (docs/09-SCREEN-PLAN.md §5). */
sealed interface ChatFailure {
    data object Unreachable : ChatFailure
    data object AiNotAnswering : ChatFailure
    data object Quota : ChatFailure
    data object Blocked : ChatFailure
    data class TooMany(val retryAfterSeconds: Int) : ChatFailure
    data object NotSetUp : ChatFailure
    data object Other : ChatFailure

    /** The app closed before a reply came, or an old wait that no longer means anything. */
    data object Interrupted : ChatFailure

    /** The AI switch is off, so nothing was sent. */
    data object AiOff : ChatFailure

    /**
     * A request to remember something that the phone could not make into a memory. It stays on the
     * phone and is never sent (D-046).
     */
    data object KeptOnPhone : ChatFailure
}

sealed interface ChatResult {
    data class Reply(val text: String, val suggestions: List<Suggestion>, val provider: String) : ChatResult
    data class Failed(val failure: ChatFailure) : ChatResult
}
