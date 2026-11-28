package com.projectx.pa.chat

/**
 * The current chat. It is kept only while the app runs; saving it comes in the next step.
 *
 * @param waitingFor the message a reply is awaited for, or null.
 * @param provider who sent the latest reply, for example "fake" for the practice AI.
 */
data class ChatState(
    val messages: List<ChatMessage> = emptyList(),
    val waitingFor: Long? = null,
    val provider: String? = null,
) {
    /** The failure to show now, if the newest message did not get through. */
    val latestFailure: ChatFailure? get() = messages.lastOrNull()?.failure

    private val nextId: Long get() = (messages.maxOfOrNull { it.id } ?: 0) + 1

    /** Adds what the user wrote and starts waiting. Unchanged if it cannot be sent now. */
    fun withNewMessage(typed: String): ChatState {
        val text = typed.trim()
        if (waitingFor != null || text.isEmpty() || !fitsInOneMessage(text)) return this
        val message = ChatMessage(nextId, Role.USER, text)
        return copy(messages = messages + message, waitingFor = message.id)
    }

    /** Sends a failed message again, as the newest one. */
    fun retrying(id: Long): ChatState {
        val failed = messages.find { it.id == id && it.failure != null }
        if (waitingFor != null || failed == null) return this
        return copy(messages = messages - failed + failed.copy(failure = null), waitingFor = id)
    }

    fun answered(id: Long, result: ChatResult): ChatState {
        if (waitingFor != id) return this
        return when (result) {
            is ChatResult.Reply -> copy(
                messages = messages + ChatMessage(nextId, Role.ASSISTANT, result.text, result.suggestions),
                waitingFor = null,
                provider = result.provider,
            )
            is ChatResult.Failed -> copy(
                messages = messages.map { if (it.id == id) it.copy(failure = result.failure) else it },
                waitingFor = null,
            )
        }
    }
}

/** Whether a Retry button can help with this failure. */
fun canRetry(failure: ChatFailure, setUp: Boolean): Boolean = when (failure) {
    ChatFailure.Quota, ChatFailure.Blocked -> false
    ChatFailure.NotSetUp -> setUp
    ChatFailure.Unreachable, ChatFailure.AiNotAnswering, ChatFailure.Other, is ChatFailure.TooMany -> true
}
