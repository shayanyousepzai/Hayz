package com.projectx.pa.chat

import com.projectx.pa.actions.ActionStatus

/**
 * The chat on the screen.
 *
 * @param waitingFor the message a reply is awaited for, or null.
 * @param provider who sent the latest reply, for example "fake" for the practice AI.
 * @param conversationId its number in the phone's storage, or 0 before it is first saved.
 * @param latestFailure a failure that has just happened, for the cat. Not set on a reopened chat.
 * @param unsaved true when the phone could not save the chat.
 */
data class ChatState(
    val messages: List<ChatMessage> = emptyList(),
    val waitingFor: Long? = null,
    val provider: String? = null,
    val conversationId: Long = 0,
    val latestFailure: ChatFailure? = null,
    val unsaved: Boolean = false,
) {
    private val nextId: Long get() = (messages.maxOfOrNull { it.id } ?: 0) + 1

    /**
     * Adds what the user wrote and starts waiting, unless it must stay on the phone. Unchanged if it
     * cannot be sent now.
     */
    fun withNewMessage(typed: String, at: Long = 0, photo: ByteArray? = null): ChatState {
        val text = typed.trim()
        if (waitingFor != null || text.isEmpty() || !fitsInOneMessage(text)) return this
        // A question about a photo is for the AI even if it says "remember".
        val kept = if (photo == null && asksToRemember(text)) ChatFailure.KeptOnPhone else null
        val message = ChatMessage(nextId, Role.USER, text, createdAt = at, failure = kept, photo = photo)
        return copy(
            messages = messages + message,
            waitingFor = if (kept == null) message.id else null,
            latestFailure = kept,
        )
    }

    /**
     * Adds a command handled on the phone and the phone's answer, both "local only". Unchanged if
     * the message cannot be added now.
     */
    fun withLocalExchange(typed: String, reply: String, suggestions: List<Suggestion>, at: Long = 0): ChatState {
        val text = typed.trim()
        if (waitingFor != null || text.isEmpty() || !fitsInOneMessage(text)) return this
        val asked = ChatMessage(nextId, Role.USER, text, createdAt = at, local = true)
        val answer = ChatMessage(asked.id + 1, Role.ASSISTANT, reply, suggestions, createdAt = at, local = true)
        return copy(messages = messages + asked + answer, latestFailure = null)
    }

    /** Adds a further answer from the phone, for example after Undo. */
    fun withLocalReply(reply: String, at: Long = 0): ChatState =
        copy(messages = messages + ChatMessage(nextId, Role.ASSISTANT, reply, createdAt = at, local = true))

    /** The suggestion at [index] under a message, or null if there is none. */
    fun suggestion(messageId: Long, index: Int): Suggestion? =
        messages.find { it.id == messageId }?.suggestions?.getOrNull(index)

    /** Records what became of one suggestion. */
    fun answeredSuggestion(messageId: Long, index: Int, status: ActionStatus): ChatState = copy(
        messages = messages.map { message ->
            if (message.id != messageId) {
                message
            } else {
                message.copy(
                    suggestions = message.suggestions.mapIndexed { i, suggestion ->
                        if (i == index) suggestion.copy(status = status) else suggestion
                    },
                )
            }
        },
    )

    /** Sends a failed message again, as the newest one. */
    fun retrying(id: Long, at: Long = 0): ChatState {
        val failed = messages.find { it.id == id && it.failure != null }
        if (waitingFor != null || failed == null || failed.failure == ChatFailure.KeptOnPhone) return this
        val again = failed.copy(failure = null, createdAt = at)
        return copy(messages = messages - failed + again, waitingFor = id, latestFailure = null)
    }

    fun answered(id: Long, result: ChatResult, at: Long = 0): ChatState {
        if (waitingFor != id) return this
        return when (result) {
            is ChatResult.Reply -> copy(
                // Answered, a photo is let go: it is only kept while it may still need sending again.
                messages = messages.map { if (it.id == id && it.photo != null) it.copy(photo = null) else it } +
                    ChatMessage(nextId, Role.ASSISTANT, result.text, result.suggestions, createdAt = at),
                waitingFor = null,
                provider = result.provider,
            )
            is ChatResult.Failed -> copy(
                messages = messages.map { if (it.id == id) it.copy(failure = result.failure) else it },
                waitingFor = null,
                latestFailure = result.failure,
            )
        }
    }
}

/** Whether a Retry button can help with this failure. Never while AI is off. */
fun canRetry(failure: ChatFailure, setUp: Boolean, aiOn: Boolean = true): Boolean = aiOn && when (failure) {
    ChatFailure.Quota, ChatFailure.Blocked, ChatFailure.KeptOnPhone -> false
    ChatFailure.NotSetUp -> setUp
    ChatFailure.Unreachable, ChatFailure.AiNotAnswering, ChatFailure.Other, ChatFailure.Interrupted,
    ChatFailure.AiOff, is ChatFailure.TooMany,
    -> true
}
