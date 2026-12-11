package com.projectx.pa.chat

import com.projectx.pa.actions.ActionStatus
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Where chats are kept. */
interface ChatStore {
    /** The chat something was last said in, or null if there is none. */
    suspend fun latest(): StoredChat?

    /** Saves a whole chat and returns its number. A number of 0 makes a new one. */
    suspend fun save(chat: StoredChat): Long

    /** Every saved chat, the one last said something in first. */
    suspend fun list(): List<ChatSummary>

    /** The chat with this number, or null if there is none. */
    suspend fun chat(id: Long): StoredChat?

    /** Removes one chat for good. */
    suspend fun delete(id: Long)

    /** Removes every chat for good. */
    suspend fun deleteAll()
}

/**
 * The current chat, keeping it saved, and the saved ones. Plain Kotlin so it is tested on the
 * computer. All calls come from one thread, the screen's. Storage calls happen one at a time, in
 * the order asked for.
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

    // The ones deleted while showing: nothing more is saved for them.
    private val deleted = HashSet<Int>()
    private val storage = Mutex()

    // The suggestions being carried out right now, as message and place under it.
    private val running = HashSet<Pair<Long, Int>>()

    /** Brings back the latest chat. Nothing can be sent before this has finished. */
    suspend fun load() {
        if (loaded) return
        storage.withLock {
            // Unreadable storage must not stop the app: it starts with an empty chat.
            val saved = attempt { store.latest()?.let(::fromStored) }
            if (saved != null) state = saved
            loaded = true
        }
    }

    /** Puts the message on screen. Returns what to pass to [send], or null if nothing can be sent. */
    fun send(typed: String, photo: ByteArray? = null): ChatState? = begin(state.withNewMessage(typed, clock(), photo))

    fun retry(id: Long): ChatState? = begin(state.retrying(id, clock()))

    private fun begin(next: ChatState): ChatState? {
        if (!loaded || next === state) return null
        state = next
        return next
    }

    /** True if a command typed now could be handled on the phone and shown. */
    fun canTakeLocal(typed: String): Boolean =
        loaded && state.withLocalExchange(typed, "", emptyList()) !== state

    /**
     * Shows a command handled on the phone with its answer, both "local only", and saves them.
     * Nothing is sent. False if they could not be shown.
     */
    suspend fun addLocal(typed: String, reply: String, suggestions: List<Suggestion> = emptyList()): Boolean {
        if (!loaded) return false
        val next = state.withLocalExchange(typed, reply, suggestions, clock())
        if (next === state) return false
        state = next
        save()
        return true
    }

    /** Adds a further answer from the phone, for example after Undo, and saves it. */
    suspend fun addLocalReply(reply: String) {
        if (!loaded) return
        state = state.withLocalReply(reply, clock())
        save()
    }

    /**
     * Saves the message, sends it, and saves what came back. Returns null if there is nothing to
     * show: the message stays on the phone, or its chat was deleted meanwhile.
     */
    suspend fun deliver(next: ChatState): ChatResult? {
        val id = next.waitingFor
        val shown = chat
        save()
        if (id == null) return null
        val result = deliver.invoke(next.messages)
        // The chat was deleted while the reply was on its way, so the reply has nowhere to go.
        if (shown != chat) return null
        state = state.answered(id, result, clock())
        save()
        return result
    }

    /**
     * Answers a suggestion once: [run] does it, or turns it down, and says what happened. Nothing
     * happens if it was already answered or is being carried out.
     */
    suspend fun answerSuggestion(messageId: Long, index: Int, run: suspend (Suggestion) -> ActionStatus) {
        val waiting = state.suggestion(messageId, index)?.takeIf { it.status == ActionStatus.WAITING } ?: return
        val place = messageId to index
        if (!running.add(place)) return
        val shown = chat
        try {
            val status = run(waiting)
            // The chat was deleted meanwhile, so there is nothing left to note it on.
            if (shown != chat) return
            state = state.answeredSuggestion(messageId, index, status)
        } finally {
            running -= place
        }
        save()
    }

    /** Starts an empty chat; the old one stays saved. Not while a reply or an action is awaited. */
    fun newChat(): Boolean {
        if (!loaded || state.waitingFor != null || running.isNotEmpty() || state.messages.isEmpty()) return false
        chat++
        state = ChatState()
        return true
    }

    /** The saved chats for History, or null if they cannot be read. */
    suspend fun history(): List<ChatSummary>? = storage.withLock { attempt { store.list() } }

    /**
     * Shows a saved chat so it can be read or continued. False if it cannot be read, or if another
     * chat is still waiting for its reply.
     */
    suspend fun open(id: Long): Boolean {
        if (!loaded) return false
        // Already showing: reading it again would lose what has not been saved yet.
        if (id == state.conversationId) return true
        return storage.withLock {
            val saved = attempt { store.chat(id) }
            if (saved == null || state.waitingFor != null || running.isNotEmpty()) {
                false
            } else {
                chat++
                state = fromStored(saved)
                true
            }
        }
    }

    /** Removes one saved chat for good. False if the phone could not do it. */
    suspend fun delete(id: Long): Boolean = storage.withLock {
        val done = attempt { store.delete(id) } != null
        if (done && state.conversationId == id) leaveDeletedChat()
        done
    }

    /** Removes every chat for good, including the one showing. False if the phone could not. */
    suspend fun deleteAll(): Boolean = storage.withLock {
        val done = attempt { store.deleteAll() } != null
        if (done) leaveDeletedChat()
        done
    }

    private fun leaveDeletedChat() {
        deleted += chat
        chat++
        state = ChatState()
    }

    private suspend fun save() {
        val shown = chat
        val snapshot = state
        if (snapshot.messages.isEmpty()) return
        storage.withLock {
            if (shown in deleted) return
            val number = numbers[shown] ?: snapshot.conversationId
            val saved = attempt { store.save(toStored(snapshot.copy(conversationId = number))) }
            if (saved != null) numbers[shown] = saved
            if (shown == chat) {
                state = if (saved != null) {
                    state.copy(conversationId = saved, unsaved = false)
                } else {
                    state.copy(unsaved = true)
                }
            }
        }
    }

    /** Runs a storage call. Null if it failed: trouble with storage must never stop the app. */
    private suspend fun <T> attempt(call: suspend () -> T): T? = try {
        call()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}
