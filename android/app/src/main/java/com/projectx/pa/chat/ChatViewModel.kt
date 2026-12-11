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
import com.projectx.pa.actions.PhoneAction
import com.projectx.pa.actions.phoneActionOf
import com.projectx.pa.actions.runsAtOnce
import com.projectx.pa.commands.FoundItem
import com.projectx.pa.commands.ItemKind
import com.projectx.pa.commands.LocalScreen
import com.projectx.pa.commands.Pending
import com.projectx.pa.commands.PhoneSide
import com.projectx.pa.commands.Undo
import com.projectx.pa.commands.deletedText
import com.projectx.pa.commands.handle
import com.projectx.pa.commands.route
import com.projectx.pa.commands.undoneText
import com.projectx.pa.memory.Memory
import com.projectx.pa.memory.matchingBy
import com.projectx.pa.memory.phoneMemories
import com.projectx.pa.reminders.exactTimingAllowed as exactTimingAllowedOn
import com.projectx.pa.reminders.notificationsAllowed as notificationsAllowedOn
import com.projectx.pa.reminders.phoneReminders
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
import com.projectx.pa.brief.BriefFacts
import com.projectx.pa.brief.PhoneWeather
import com.projectx.pa.brief.TodayReminder
import com.projectx.pa.commands.ControlResult
import com.projectx.pa.commands.PhoneControl
import com.projectx.pa.control.PhoneSettings
import com.projectx.pa.heard.HeardSettings
import com.projectx.pa.lists.ListItem
import com.projectx.pa.lists.phoneLists
import com.projectx.pa.reminders.Repeat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.coroutines.launch

/** Starts a message that was sent with a photo, so the chat and the AI both see that there was one. */
const val PHOTO_PREFIX = "Photo:"

/** Which suggestion card: when its message was said, the message, and its place under it. */
private data class CardPlace(val saidAt: Long, val messageId: Long, val index: Int)

/**
 * What the newest answer from the phone offers: Undo for something just saved, or Delete and Keep
 * for "delete …" (docs/04-ANDROID-PERMISSIONS.md §3).
 */
sealed interface LocalOffer {
    val messageId: Long

    data class CanUndo(override val messageId: Long, val undo: Undo) : LocalOffer

    data class CanDelete(override val messageId: Long, val items: List<FoundItem>) : LocalOffer
}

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
    private val reminders = phoneReminders(application)
    private val memories = phoneMemories(application)
    private val lists = phoneLists(application)
    private val settings = PhoneSettings(application)
    private val heard = HeardSettings(application)

    /** The weather for the brief. Like chat, it makes no request while the AI switch is off. */
    val weather = PhoneWeather(application, online = connection::aiOn)
    private val runner = ActionRunner(
        application,
        saveNote = notes::add,
        saveReminder = { text, at -> (reminders.add(text, at) != null).also { if (it) remindersMade++ } },
    )

    /** A question the phone asked, waiting for the next message (for example "What time?"). */
    private var pending: Pending? = null

    /** Undo, or Delete and Keep, under the phone's newest answer. Forgotten when the app closes. */
    var offer by mutableStateOf<LocalOffer?>(null)
        private set

    /** A screen a command asked to open, until the app has opened it. */
    var wanted by mutableStateOf<LocalScreen?>(null)
        private set

    /** Goes up each time a reminder is made, so the app can ask to show notifications. */
    var remindersMade by mutableIntStateOf(0)
        private set

    fun screenOpened() {
        wanted = null
    }

    // What the phone can do for its own commands. Nothing here reaches the network.
    private val phone = object : PhoneSide {
        override suspend fun run(action: PhoneAction): ActionStatus = runner.run(action)

        override suspend fun addNote(text: String): Long? {
            if (!notes.add(text)) return null
            return notes.state.notes?.maxByOrNull { it.id }?.id
        }

        override suspend fun addReminder(text: String, at: Long): Long? =
            reminders.add(text, at)?.also { remindersMade++ }

        override suspend fun addMemory(text: String): Long? = memories.add(text)

        override suspend fun memoriesAbout(topic: String): List<Memory>? = memories.about(topic)

        override suspend fun find(words: String, kind: ItemKind?, all: Boolean): List<FoundItem>? {
            fun include(k: ItemKind) = kind == null || kind == k
            val found = mutableListOf<FoundItem>()
            if (include(ItemKind.NOTE)) {
                notes.refresh()
                val list = notes.state.notes ?: return null
                found += (if (all) list else matchingBy(list, words) { it.text })
                    .map { FoundItem(ItemKind.NOTE, it.id, it.text) }
            }
            if (include(ItemKind.REMINDER)) {
                reminders.refresh()
                val list = reminders.state.reminders ?: return null
                val upcoming = list.filter { it.upcoming }
                found += (if (all) upcoming else matchingBy(upcoming, words) { it.text })
                    .map { FoundItem(ItemKind.REMINDER, it.id, it.text, it.at) }
            }
            if (include(ItemKind.MEMORY)) {
                memories.refresh()
                val list = memories.state.memories ?: return null
                found += (if (all) list else matchingBy(list, words) { it.text })
                    .map { FoundItem(ItemKind.MEMORY, it.id, it.text) }
            }
            return found
        }

        override fun notificationsAllowed() = notificationsAllowedOn(getApplication<Application>())

        override fun exactTimingAllowed() = exactTimingAllowedOn(getApplication<Application>())

        override suspend fun addRepeatingReminder(text: String, at: Long, repeat: Repeat): Long? =
            reminders.add(text, at, repeat)?.also { remindersMade++ }

        override suspend fun control(control: PhoneControl): ControlResult = settings.run(control)

        override suspend fun addListItems(list: String, items: List<String>): List<Long>? = lists.add(list, items)

        override suspend fun listItems(): List<ListItem>? {
            lists.refresh()
            return lists.state.items
        }

        override suspend fun tickListItems(ids: List<Long>): Boolean = ids.all { lists.setDone(it, true) }

        override suspend fun briefFacts(now: ZonedDateTime): BriefFacts? {
            reminders.refresh()
            notes.refresh()
            lists.refresh()
            val today = now.toLocalDate()
            val due = reminders.state.reminders ?: return null
            val items = lists.state.items ?: return null
            return BriefFacts(
                reminders = due.filter { it.upcoming }
                    .filter { java.time.Instant.ofEpochMilli(it.at).atZone(now.zone).toLocalDate() == today }
                    .map { TodayReminder(it.text, it.at) },
                openItems = items.filterNot { it.done }.groupingBy { it.list }.eachCount(),
                newestNote = notes.state.notes?.maxByOrNull { it.updatedAt }?.text,
            )
        }

        override suspend fun weather() = weather.today()

        override suspend fun setCity(city: String) = weather.setCity(city)

        override suspend fun takeHeardMessages() = withContext(Dispatchers.IO) { heard.take() }
    }

    /** True if the phone handles [typed] itself, so nothing is sent and no AI notice is needed. */
    fun handledOnPhone(typed: String): Boolean = route(typed, ZonedDateTime.now(), pending) != null

    /**
     * Handles a command on the phone (docs/02-FEATURES.md §1): the command and its answer are shown
     * as "local only" and nothing is sent. False if [typed] is not a command, or cannot be shown now.
     */
    private fun handleOnPhone(typed: String, onReply: (ChatMessage) -> Unit): Boolean {
        val now = ZonedDateTime.now()
        val command = route(typed, now, pending) ?: return false
        if (!session.canTakeLocal(typed)) return false
        pending = null
        offer = null
        viewModelScope.launch {
            val reply = handle(command, now, phone)
            if (!session.addLocal(typed, reply.text, listOfNotNull(reply.suggestion))) return@launch
            val answer = state.messages.last()
            pending = reply.pending
            offer = when {
                reply.undo != null -> LocalOffer.CanUndo(answer.id, reply.undo)
                reply.toDelete.isNotEmpty() -> LocalOffer.CanDelete(answer.id, reply.toDelete)
                else -> null
            }
            wanted = reply.open
            onReply(answer)
        }
        return true
    }

    /** Undoes what the phone's newest answer saved. */
    fun undo() {
        val undo = (offer as? LocalOffer.CanUndo)?.undo ?: return
        offer = null
        viewModelScope.launch {
            val done = when (undo.kind) {
                ItemKind.NOTE -> notes.delete(undo.id)
                ItemKind.REMINDER -> reminders.delete(undo.id)
                ItemKind.MEMORY -> memories.delete(undo.id)
                ItemKind.LIST_ITEM -> if (undo.untick) {
                    undo.ids.all { lists.setDone(it, false) }
                } else {
                    undo.ids.all { lists.delete(it) }
                }
            }
            session.addLocalReply(undoneText(undo.kind, done, undo.untick))
        }
    }

    /** The answer to "Delete these?": [yes] deletes them, otherwise they are kept. */
    fun answerDelete(yes: Boolean) {
        val items = (offer as? LocalOffer.CanDelete)?.items ?: return
        offer = null
        viewModelScope.launch {
            if (!yes) {
                session.addLocalReply(deletedText(0, 0))
                return@launch
            }
            var failed = 0
            for (item in items) {
                val done = when (item.kind) {
                    ItemKind.NOTE -> notes.delete(item.id)
                    ItemKind.REMINDER -> reminders.delete(item.id)
                    ItemKind.MEMORY -> memories.delete(item.id)
                    ItemKind.LIST_ITEM -> lists.delete(item.id)
                }
                if (!done) failed++
            }
            session.addLocalReply(deletedText(items.size - failed, failed))
        }
    }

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
    fun send(typed: String, onReply: (ChatMessage) -> Unit = {}): Boolean {
        if (handleOnPhone(typed, onReply)) return true
        // Anything else drops a question the phone asked, and any Undo under an older answer.
        pending = null
        val next = session.send(typed) ?: return false
        offer = null
        return start(next, onReply)
    }

    /**
     * Asks the AI about a photo (D-061). The photo goes with this one message only and is never
     * saved; the chat keeps "Photo:" and the question. False if nothing was sent.
     */
    fun sendPhoto(question: String, jpeg: ByteArray, onReply: (ChatMessage) -> Unit = {}): Boolean {
        pending = null
        val next = session.send("$PHOTO_PREFIX ${question.trim()}", jpeg) ?: return false
        offer = null
        return start(next, onReply)
    }

    fun retry(id: Long) {
        start(session.retry(id))
    }

    fun newChat() {
        if (session.newChat()) {
            pending = null
            offer = null
        }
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
            val showing = state.conversationId
            if (session.open(id)) {
                // Undo and questions belong to the chat they were asked in.
                if (id != showing) forgetOffer()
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

    /** Forgets the weather city and the message choices, for Delete all data. */
    fun eraseExtras(): Boolean {
        weather.forget()
        heard.forget()
        return true
    }

    /** Removes every chat, for Delete all data. False if the phone could not. */
    suspend fun eraseChats(): Boolean {
        val done = session.deleteAll()
        forgetOffer()
        readHistory()
        return done
    }

    private suspend fun afterDeleting(done: Boolean) {
        // The chat showing may be the one deleted; message numbers start again in the next one.
        if (state.messages.none { it.id == offer?.messageId }) forgetOffer()
        historyProblem = if (done) null else HistoryProblem.NOT_DELETED
        readHistory()
    }

    private fun forgetOffer() {
        offer = null
        pending = null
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
