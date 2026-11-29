package com.projectx.pa.chat

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.projectx.pa.actions.ActionRunner
import com.projectx.pa.actions.ActionStatus
import com.projectx.pa.actions.phoneActionOf
import com.projectx.pa.actions.runsAtOnce
import com.projectx.pa.connection.ConnectionRepository
import com.projectx.pa.connection.DataStoreConnectionStore
import com.projectx.pa.connection.KeystoreBox
import com.projectx.pa.connection.ServerClient
import com.projectx.pa.contacts.Contact
import com.projectx.pa.contacts.Lookup
import com.projectx.pa.contacts.PhoneContacts
import com.projectx.pa.notes.NoteDatabase
import com.projectx.pa.notes.Notes
import com.projectx.pa.notes.RoomNoteStore
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.coroutines.launch

/** Which suggestion card: when its message was said, the message, and its place under it. */
private data class CardPlace(val saidAt: Long, val messageId: Long, val index: Int)

/** What History could not do. */
enum class HistoryProblem { UNREADABLE, NOT_OPENED, NOT_DELETED }

/**
 * The current chat and the saved ones. It lives as long as the app does, so a reply still arrives
 * after leaving the screen or turning the phone. Chats are saved on the phone, and the latest one
 * comes back.
 */
class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val connection = ConnectionRepository(
        DataStoreConnectionStore(application),
        KeystoreBox(),
        ServerClient(),
    )
    private val sender = ChatSender(
        ChatClient(),
        credentials = connection::credentials,
        keyRejected = connection::keyRejected,
        // The phone's own time with its offset, so "at 6" means the user's 6.
        now = { OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME) },
        newId = { UUID.randomUUID().toString() },
        aiOn = connection::aiOn,
    )

    var state by mutableStateOf(ChatState())
        private set

    /** Goes up after each message that gets no reply, so the connection can be checked again. */
    var failures by mutableIntStateOf(0)
        private set

    /** The saved chats, newest first, or null until they have been read. */
    var history by mutableStateOf<List<ChatSummary>?>(null)
        private set

    var historyProblem by mutableStateOf<HistoryProblem?>(null)
        private set

    private val session = ChatSession(
        RoomChatStore(ChatDatabase.of(application).chats()),
        deliver = sender::send,
        clock = System::currentTimeMillis,
        onChange = { state = it },
    )

    private val notes = Notes(
        RoomNoteStore(NoteDatabase.of(application).notes()),
        clock = System::currentTimeMillis,
        onChange = {},
    )
    private val runner = ActionRunner(application, saveNote = notes::add)

    /** Suggestions older than this were made before the app was restarted, and have expired. */
    val startedAt = System.currentTimeMillis()

    /** True while the app can be seen. Nothing is opened from behind another app. */
    var inView = false

    init {
        viewModelScope.launch { session.load() }
    }

    private val contacts = PhoneContacts(application)

    // Who each call or message card may be for, and the cards being carried out.
    private val lookups = mutableStateMapOf<CardPlace, Lookup>()
    private val busy = mutableStateMapOf<CardPlace, Boolean>()

    // Message numbers repeat from chat to chat; with the time it was said, a card is told apart.
    private fun place(messageId: Long, index: Int) =
        CardPlace(state.messages.find { it.id == messageId }?.createdAt ?: 0, messageId, index)

    fun lookupFor(messageId: Long, index: Int): Lookup? = lookups[place(messageId, index)]

    fun isBusy(messageId: Long, index: Int): Boolean = busy[place(messageId, index)] == true

    /** Looks up who a card is for. Null if there is no such card. */
    suspend fun lookUp(messageId: Long, index: Int): Lookup? {
        val where = place(messageId, index)
        val name = state.suggestion(messageId, index)?.args?.get("name") ?: return null
        return contacts.find(name).also { lookups[where] = it }
    }

    fun find(messageId: Long, index: Int) {
        viewModelScope.launch { lookUp(messageId, index) }
    }

    /** You picked one of several people or numbers. */
    fun choose(messageId: Long, index: Int, contact: Contact) {
        lookups[place(messageId, index)] = Lookup.Found(listOf(contact))
    }

    /** Your answer to a suggestion: yes does it, once. */
    fun answerSuggestion(messageId: Long, index: Int, yes: Boolean) {
        val where = place(messageId, index)
        viewModelScope.launch {
            session.answerSuggestion(messageId, index) { suggestion ->
                if (!yes) {
                    ActionStatus.DISMISSED
                } else {
                    // Checked again now: a time may have passed while the card was waiting.
                    val action = phoneActionOf(suggestion, System.currentTimeMillis())
                    if (action == null) {
                        ActionStatus.FAILED
                    } else {
                        busy[where] = true
                        try {
                            runner.run(action, (lookups[where] as? Lookup.Found)?.contacts?.singleOrNull())
                        } finally {
                            busy -= where
                        }
                    }
                }
            }
        }
    }

    /** A spoken "no" stops everything the same reply asked for (docs/01-PRD.md FR-18). */
    fun dismissRest(messageId: Long) {
        val count = state.messages.find { it.id == messageId }?.suggestions?.size ?: 0
        for (index in 0 until count) answerSuggestion(messageId, index, yes = false)
    }

    /** Opens the app or map a reply just asked for. Only the first one, so two never fight. */
    private fun openAtOnce() {
        val reply = state.messages.lastOrNull() ?: return
        val index = reply.suggestions.indexOfFirst { runsAtOnce(it.tool) }
        if (inView && index >= 0) answerSuggestion(reply.id, index, yes = true)
    }

    /**
     * False if nothing was sent, so the caller keeps what was typed. [onReply] gets the reply, if one
     * comes.
     */
    fun send(typed: String, onReply: (ChatMessage) -> Unit = {}): Boolean = start(session.send(typed), onReply)

    fun retry(id: Long) {
        start(session.retry(id))
    }

    fun newChat() {
        session.newChat()
    }

    /** Forgets an old problem, when History is opened afresh. */
    fun clearHistoryProblem() {
        historyProblem = null
    }

    fun refreshHistory() {
        viewModelScope.launch { readHistory() }
    }

    /** Shows a saved chat, then calls [onOpened]. */
    fun open(id: Long, onOpened: () -> Unit) {
        viewModelScope.launch {
            if (session.open(id)) {
                historyProblem = null
                onOpened()
            } else {
                historyProblem = HistoryProblem.NOT_OPENED
                readHistory()
            }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch { afterDeleting(session.delete(id)) }
    }

    fun deleteAll() {
        viewModelScope.launch { afterDeleting(session.deleteAll()) }
    }

    /** Removes every chat, for Delete all data. False if the phone could not. */
    suspend fun eraseChats(): Boolean {
        val done = session.deleteAll()
        readHistory()
        return done
    }

    private suspend fun afterDeleting(done: Boolean) {
        historyProblem = if (done) null else HistoryProblem.NOT_DELETED
        readHistory()
    }

    private suspend fun readHistory() {
        val read = session.history()
        if (read == null) {
            historyProblem = HistoryProblem.UNREADABLE
        } else {
            history = read
            if (historyProblem == HistoryProblem.UNREADABLE) historyProblem = null
        }
    }

    private fun start(next: ChatState?, onReply: (ChatMessage) -> Unit = {}): Boolean {
        if (next == null) return false
        viewModelScope.launch {
            when (val result = session.deliver(next)) {
                is ChatResult.Reply -> {
                    state.messages.lastOrNull()?.let(onReply)
                    openAtOnce()
                }
                is ChatResult.Failed -> failures++
                null -> Unit
            }
        }
        return true
    }
}
