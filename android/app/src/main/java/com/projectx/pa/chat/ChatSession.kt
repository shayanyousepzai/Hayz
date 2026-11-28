package com.projectx.pa.chat

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Where chats are kept. */
interface ChatStore {
    /** The chat something was last said in, or null if there is none. */
    suspend fun latest(): StoredChat?

    /** Saves a whole chat and returns its number. A number of 0 makes a new one. */
    suspend fun save(chat: StoredChat): Long
}

/**
 * The current chat and keeping it saved. Plain Kotlin so it is tested on the computer. All calls
 * come from one thread, the screen's.
 */
class ChatSession(
    private val store: ChatStore,
    private val deliver: suspend (List<ChatMessage>) -> ChatResult,
    private val clock: () -> Long,
    private val onChange: (ChatState) -> Unit,
) {
    var state = ChatState()
        private set(value) {
            field = value
            onChange(value)
        }

    private var loaded = false

    // Counts the chats shown, so a save that finishes late cannot touch a newer chat.
    private var chat = 0

    // The storage number each of those chats was given.
    private val numbers = HashMap<Int, Long>()
    private val saving = Mutex()

    /** Brings back the latest chat. Nothing can be sent before this has finished. */
    suspend fun load() {
        if (loaded) return
        val saved = try {
            store.latest()?.let(::fromStored)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null // Unreadable storage must not stop the app: start with an empty chat.
        }
        if (saved != null) state = saved
        loaded = true
    }

    /** Puts the message on screen. Returns what to pass to [send], or null if nothing can be sent. */
    fun send(typed: String): ChatState? = begin(state.withNewMessage(typed, clock()))

    fun retry(id: Long): ChatState? = begin(state.retrying(id, clock()))

    private fun begin(next: ChatState): ChatState? {
        if (!loaded || next === state || next.waitingFor == null) return null
        state = next
        return next
    }

    /** Saves the message, sends it, and saves what came back. */
    suspend fun deliver(next: ChatState): ChatResult {
        val id = checkNotNull(next.waitingFor)
        save()
        val result = deliver.invoke(next.messages)
        state = state.answered(id, result, clock())
        save()
        return result
    }

    /** Starts an empty chat; the old one stays saved. Not while a reply is awaited. */
    fun newChat(): Boolean {
        if (!loaded || state.waitingFor != null || state.messages.isEmpty()) return false
        chat++
        state = ChatState()
        return true
    }

    private suspend fun save() {
        val shown = chat
        val snapshot = state
        if (snapshot.messages.isEmpty()) return
        saving.withLock {
            val number = numbers[shown] ?: snapshot.conversationId
            try {
                val saved = store.save(toStored(snapshot.copy(conversationId = number)))
                numbers[shown] = saved
                if (shown == chat) state = state.copy(conversationId = saved, unsaved = false)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (shown == chat) state = state.copy(unsaved = true)
            }
        }
    }
}
