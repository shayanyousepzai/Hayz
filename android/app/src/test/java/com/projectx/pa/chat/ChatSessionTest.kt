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

class ChatSessionTest {

    private class MemoryStore : ChatStore {
        val chats = linkedMapOf<Long, StoredChat>()
        var broken = false
        var gate: CompletableDeferred<Unit>? = null
        private var next = 0L

        override suspend fun latest(): StoredChat? {
            if (broken) throw IOException("disk")
            return chats.values.maxByOrNull { it.conversation.updatedAt }
        }

        override suspend fun save(chat: StoredChat): Long {
            gate?.await()
            if (broken) throw IOException("disk")
            val id = if (chat.conversation.id == 0L) ++next else chat.conversation.id
            chats[id] = chat.copy(conversation = chat.conversation.copy(id = id))
            return id
        }

        fun texts(id: Long) = chats.getValue(id).messages.sortedBy { it.position }.map { it.text }
    }

    private val store = MemoryStore()
    private var answer: ChatResult = ChatResult.Reply("reply", emptyList(), "fake")
    private var time = 1_000L
    private var savedWhenSent: List<String> = emptyList()
    private val seen = mutableListOf<ChatState>()

    private fun session() = ChatSession(
        store,
        deliver = {
            savedWhenSent = store.chats.values.lastOrNull()?.messages?.map { row -> row.text }.orEmpty()
            answer
        },
        clock = { time++ },
        onChange = { seen += it },
    )

    private suspend fun ChatSession.say(text: String) = deliver(send(text)!!)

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
        session().apply { load() }.say("remember me")

        val again = session().apply { load() }

        assertEquals(listOf("remember me", "reply"), again.state.messages.map { it.text })
        again.say("and more")
        assertEquals(1, store.chats.size)
        assertEquals(listOf("remember me", "reply", "and more", "reply"), store.texts(1))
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
}
