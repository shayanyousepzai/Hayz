package com.projectx.pa.chat

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.projectx.pa.actions.ActionStatus

class ChatSessionTest {

    private class MemoryStore : ChatStore {
        val chats = linkedMapOf<Long, StoredChat>()
        var broken = false
        var gate: CompletableDeferred<Unit>? = null
        private var next = 0L

        private fun check() {
            if (broken) throw IOException("disk")
        }

        override suspend fun latest(): StoredChat? {
            check()
            return chats.values.maxByOrNull { it.conversation.updatedAt }
        }

        override suspend fun save(chat: StoredChat): Long {
            gate?.await()
            check()
            val id = if (chat.conversation.id == 0L) ++next else chat.conversation.id
            chats[id] = chat.copy(conversation = chat.conversation.copy(id = id))
            return id
        }

        override suspend fun list(): List<ChatSummary> {
            check()
            return chats.values.sortedByDescending { it.conversation.updatedAt }.map { chat ->
                ChatSummary(
                    chat.conversation.id,
                    chat.conversation.updatedAt,
                    chat.messages.minBy { it.position }.text,
                )
            }
        }

        override suspend fun chat(id: Long): StoredChat? {
            check()
            return chats[id]
        }

        override suspend fun delete(id: Long) {
            check()
            chats.remove(id)
        }

        override suspend fun deleteAll() {
            check()
            chats.clear()
        }

        fun texts(id: Long) = chats.getValue(id).messages.sortedBy { it.position }.map { it.text }
    }

    private val store = MemoryStore()
    private var answer: ChatResult = ChatResult.Reply("reply", emptyList(), "fake")
    private var replyGate: CompletableDeferred<Unit>? = null
    private var time = 1_000L
    private var savedWhenSent: List<String> = emptyList()
    private var deliveries = 0
    private val seen = mutableListOf<ChatState>()

    private fun session() = ChatSession(
        store,
        deliver = {
            deliveries++
            savedWhenSent = store.chats.values.lastOrNull()?.messages?.map { row -> row.text }.orEmpty()
            val mine = answer
            val wait = replyGate
            replyGate = null
            wait?.await()
            mine
        },
        clock = { time++ },
        onChange = { seen += it },
    )

    private suspend fun ChatSession.say(text: String) = deliver(send(text)!!)

    /** Two saved chats: number 1 begins "older", number 2 begins "newer" and is showing. */
    private suspend fun twoChats() = session().apply {
        load()
        say("older")
        newChat()
        say("newer")
    }

    @Test
    fun nothingCanBeSentUntilTheSavedChatIsLoaded() = runBlocking {
        val session = session()

        assertNull(session.send("too early"))

        session.load()

        assertNotNull(session.send("now"))
        Unit
    }

    @Test
    fun theMessageIsSavedBeforeItIsSentAndTheReplyAfterwards() = runBlocking {
        val session = session().apply { load() }

        session.say("hello")

        assertEquals(listOf("hello"), savedWhenSent)
        assertEquals(listOf("hello", "reply"), store.texts(1))
        assertEquals(1L, session.state.conversationId)
        assertEquals(session.state, seen.last())
    }

    @Test
    fun theLatestChatComesBackAfterARestart() = runBlocking {
        session().apply { load() }.say("come back later")

        val again = session().apply { load() }

        assertEquals(listOf("come back later", "reply"), again.state.messages.map { it.text })
        again.say("and more")
        assertEquals(1, store.chats.size)
        assertEquals(listOf("come back later", "reply", "and more", "reply"), store.texts(1))
    }

    @Test
    fun aNewChatStartsEmptyAndIsSavedSeparately() = runBlocking {
        val session = session().apply { load() }
        session.say("first chat")

        assertTrue(session.newChat())
        assertEquals(ChatState(), session.state)
        session.say("second chat")

        assertEquals(listOf("first chat", "reply"), store.texts(1))
        assertEquals(listOf("second chat", "reply"), store.texts(2))
        assertEquals("second chat", session().apply { load() }.state.messages.first().text)
    }

    @Test
    fun anEmptyChatIsNeverSaved() = runBlocking {
        val session = session().apply { load() }

        assertFalse(session.newChat())

        assertTrue(store.chats.isEmpty())
    }

    @Test
    fun aNewChatWaitsUntilTheReplyHasArrived() = runBlocking {
        val session = session().apply { load() }
        session.send("waiting")

        assertFalse(session.newChat())
        assertEquals(1, session.state.messages.size)
    }

    @Test
    fun aFailureIsSavedAndCanBeRetried() = runBlocking {
        val session = session().apply { load() }
        answer = ChatResult.Failed(ChatFailure.Unreachable)
        session.say("try")
        assertEquals("unreachable", store.chats.getValue(1).messages.single().failure)

        answer = ChatResult.Reply("got it", emptyList(), "fake")
        session.deliver(session.retry(1)!!)

        assertEquals(listOf("try", "got it"), store.texts(1))
        assertNull(store.chats.getValue(1).messages.first().failure)
    }

    @Test
    fun aSlowFirstSaveNeverMakesTwoChats() = runBlocking {
        val session = session().apply { load() }
        store.gate = CompletableDeferred()
        val first = session.send("one")!!

        val sending = launch { session.deliver(first) }
        yield()
        store.gate!!.complete(Unit)
        sending.join()
        session.say("two")

        assertEquals(1, store.chats.size)
    }

    @Test
    fun aChatThatCannotBeSavedStillWorksAndSaysSo() = runBlocking {
        val session = session().apply { load() }
        store.broken = true

        session.say("hello")

        assertEquals(listOf("hello", "reply"), session.state.messages.map { it.text })
        assertTrue(session.state.unsaved)

        store.broken = false
        session.say("again")
        assertFalse(session.state.unsaved)
        assertEquals(4, store.texts(1).size)
    }

    @Test
    fun chatsThatCannotBeReadLeaveAnEmptyChatThatWorks() = runBlocking {
        store.broken = true
        val session = session()

        session.load()

        assertEquals(emptyList<ChatMessage>(), session.state.messages)
        assertNotNull(session.send("hi"))
        Unit
    }

    @Test
    fun aRequestToRememberIsShownAndSavedButNeverDelivered() = runBlocking {
        val session = session().apply { load() }

        val result = session.deliver(session.send("remember my locker is 14")!!)

        assertNull(result)
        assertEquals(listOf<String>(), savedWhenSent)
        assertEquals(0, deliveries)
        assertEquals(listOf("remember my locker is 14"), store.texts(1))
        assertTrue(store.chats.getValue(1).messages.single().localOnly)
        assertNull(session.state.waitingFor)
    }

    private suspend fun suggested(): ChatSession {
        answer = ChatResult.Reply("", listOf(Suggestion("set_timer", mapOf("seconds" to "60"))), "fake")
        return session().apply {
            load()
            say("timer")
        }
    }

    @Test
    fun aSuggestionRunsOnlyOnceAndTheResultIsSaved() = runBlocking {
        val session = suggested()
        val ran = mutableListOf<Suggestion>()
        val run = { s: Suggestion ->
            ran += s
            ActionStatus.DONE
        }

        session.answerSuggestion(2, 0, run)
        session.answerSuggestion(2, 0, run)

        assertEquals(1, ran.size)
        assertEquals(ActionStatus.DONE, session.state.messages.last().suggestions.single().status)
        val reopened = session().apply { load() }
        assertEquals(ActionStatus.DONE, reopened.state.messages.last().suggestions.single().status)
    }

    @Test
    fun aSecondTapWhileTheFirstIsStillRunningDoesNothing() = runBlocking {
        val session = suggested()
        val gate = CompletableDeferred<Unit>()
        var runs = 0
        val run: suspend (Suggestion) -> ActionStatus = {
            runs++
            gate.await()
            ActionStatus.DONE
        }

        val first = launch { session.answerSuggestion(2, 0, run) }
        yield()
        val second = launch { session.answerSuggestion(2, 0, run) }
        yield()
        gate.complete(Unit)
        first.join()
        second.join()

        assertEquals(1, runs)
        assertEquals(ActionStatus.DONE, session.state.messages.last().suggestions.single().status)
    }

    @Test
    fun aChatCannotBeLeftWhileItsActionIsRunning() = runBlocking {
        val session = suggested()
        val gate = CompletableDeferred<Unit>()
        val running = launch {
            session.answerSuggestion(2, 0) {
                gate.await()
                ActionStatus.DONE
            }
        }
        yield()

        assertFalse(session.newChat())
        assertFalse(session.open(99))

        gate.complete(Unit)
        running.join()
        assertTrue(session.newChat())
    }

    @Test
    fun anActionFinishingAfterItsChatWasDeletedBringsNothingBack() = runBlocking {
        val session = suggested()
        val gate = CompletableDeferred<Unit>()
        val running = launch {
            session.answerSuggestion(2, 0) {
                gate.await()
                ActionStatus.DONE
            }
        }
        yield()
        session.deleteAll()

        gate.complete(Unit)
        running.join()

        assertTrue(store.chats.isEmpty())
        assertEquals(ChatState(), session.state)
    }

    @Test
    fun aDismissedSuggestionCannotBeRunLater() = runBlocking {
        val session = suggested()

        session.answerSuggestion(2, 0) { ActionStatus.DISMISSED }
        session.answerSuggestion(2, 0) { throw AssertionError("ran after being dismissed") }

        assertEquals(ActionStatus.DISMISSED, session.state.messages.last().suggestions.single().status)
    }

    @Test
    fun answeringASuggestionThatIsNotThereDoesNothing() = runBlocking {
        val session = suggested()
        val before = session.state

        session.answerSuggestion(2, 5) { throw AssertionError("ran") }
        session.answerSuggestion(99, 0) { throw AssertionError("ran") }

        assertEquals(before, session.state)
    }

    @Test
    fun historyListsSavedChatsNewestFirstByTheirFirstLine() = runBlocking {
        val session = session().apply { load() }
        session.say("Shopping list\nmilk and eggs")
        session.newChat()
        session.say("second")

        val list = session.history()!!

        assertEquals(listOf(2L, 1L), list.map { it.id })
        assertEquals(listOf("second", "Shopping list"), list.map { it.title() })
        assertTrue(list[0].updatedAt > list[1].updatedAt)
    }

    @Test
    fun theListWaitsForASaveThatIsStillRunning() = runBlocking {
        val session = session().apply { load() }
        store.gate = CompletableDeferred()
        val sending = launch { session.say("slow") }
        yield()
        var list: List<ChatSummary>? = null
        val listing = launch { list = session.history() }
        yield()

        store.gate!!.complete(Unit)
        sending.join()
        listing.join()

        assertEquals(listOf("slow"), list!!.map { it.title() })
    }

    @Test
    fun historyThatCannotBeReadSaysSo() = runBlocking {
        val session = session().apply { load() }
        store.broken = true

        assertNull(session.history())
    }

    @Test
    fun anOlderChatCanBeOpenedAndContinued() = runBlocking {
        val session = twoChats()

        assertTrue(session.open(1))

        assertEquals(listOf("older", "reply"), session.state.messages.map { it.text })
        assertEquals(1L, session.state.conversationId)
        session.say("more")
        assertEquals(listOf("older", "reply", "more", "reply"), store.texts(1))
        assertEquals(listOf("newer", "reply"), store.texts(2))
        assertEquals(listOf(1L, 2L), session.history()!!.map { it.id })
    }

    @Test
    fun openingTheChatAlreadyShowingKeepsItAsItIs() = runBlocking {
        val session = session().apply { load() }
        session.say("here")
        session.send("still waiting")
        val before = session.state

        assertTrue(session.open(1))

        assertEquals(before, session.state)
    }

    @Test
    fun anotherChatCannotBeOpenedWhileAReplyIsAwaited() = runBlocking {
        val session = twoChats()
        session.send("waiting")
        val before = session.state

        assertFalse(session.open(1))

        assertEquals(before, session.state)
    }

    @Test
    fun aChatThatIsGoneOrUnreadableIsNotOpened() = runBlocking {
        val session = twoChats()
        val before = session.state

        assertFalse(session.open(99))
        store.broken = true
        assertFalse(session.open(1))

        assertEquals(before, session.state)
    }

    @Test
    fun deletingAnotherChatLeavesTheOneShowing() = runBlocking {
        val session = twoChats()
        val before = session.state

        assertTrue(session.delete(1))

        assertEquals(listOf(2L), store.chats.keys.toList())
        assertEquals(before, session.state)
    }

    @Test
    fun deletingTheChatShowingLeavesAnEmptyOne() = runBlocking {
        val session = twoChats()

        assertTrue(session.delete(2))

        assertEquals(ChatState(), session.state)
        session.say("fresh")
        assertEquals(listOf(1L, 3L), store.chats.keys.toList())
    }

    @Test
    fun deleteAllRemovesEveryChat() = runBlocking {
        val session = twoChats()

        assertTrue(session.deleteAll())

        assertTrue(store.chats.isEmpty())
        assertEquals(ChatState(), session.state)
        assertEquals(ChatState(), session().apply { load() }.state)
    }

    @Test
    fun aReplyToADeletedChatIsDroppedAndTheChatStaysDeleted() = runBlocking {
        val session = session().apply { load() }
        val gate = CompletableDeferred<Unit>()
        replyGate = gate
        var back: ChatResult? = ChatResult.Failed(ChatFailure.Other)
        val sending = launch { back = session.say("delete me") }
        yield()
        assertTrue(session.delete(1))
        // The new chat's first message has the same number as the deleted one had.
        session.send("new question")

        gate.complete(Unit)
        sending.join()

        // Nothing comes back to be shown or read aloud.
        assertNull(back)
        assertTrue(store.chats.isEmpty())
        assertEquals(listOf("new question"), session.state.messages.map { it.text })
        assertNotNull(session.state.waitingFor)
    }

    @Test
    fun aSaveStillRunningCannotBringADeletedChatBack() = runBlocking {
        val session = session().apply { load() }
        store.gate = CompletableDeferred()
        val sending = launch { session.say("going") }
        yield()
        val deleting = launch { session.deleteAll() }
        yield()

        store.gate!!.complete(Unit)
        sending.join()
        deleting.join()

        assertTrue(store.chats.isEmpty())
        assertEquals(ChatState(), session.state)
    }

    @Test
    fun aDeleteThatFailsKeepsTheChatAndSaysSo() = runBlocking {
        val session = twoChats()
        val before = session.state
        store.broken = true

        assertFalse(session.delete(2))
        assertFalse(session.deleteAll())

        assertEquals(before, session.state)
        assertEquals(2, store.chats.size)
    }
}
