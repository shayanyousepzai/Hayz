package com.projectx.pa.chat

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Commands handled on the phone, and their answers, are "local only" and never sent (docs/02 §1). */
class LocalOnlyTest {

    private class Store : ChatStore {
        val chats = linkedMapOf<Long, StoredChat>()
        private var next = 0L
        override suspend fun latest() = chats.values.lastOrNull()
        override suspend fun save(chat: StoredChat): Long {
            val id = if (chat.conversation.id == 0L) ++next else chat.conversation.id
            chats[id] = chat.copy(conversation = chat.conversation.copy(id = id))
            return id
        }
        override suspend fun list() = emptyList<ChatSummary>()
        override suspend fun chat(id: Long) = chats[id]
        override suspend fun delete(id: Long) {
            chats.remove(id)
        }
        override suspend fun deleteAll() = chats.clear()
    }

    private var sent = 0

    private fun session(store: ChatStore) = ChatSession(
        store,
        deliver = { messages ->
            sent++
            ChatResult.Reply("ai reply", emptyList(), "fake")
        },
        clock = { 5L },
        onChange = {},
    )

    @Test
    fun aLocalExchangeAddsTheCommandAndTheAnswerAndWaitsForNothing() {
        val chat = ChatState().withLocalExchange("  what time is it  ", "It’s 2:05 PM.", emptyList(), at = 9)

        assertEquals(listOf("what time is it", "It’s 2:05 PM."), chat.messages.map { it.text })
        assertEquals(listOf(Role.USER, Role.ASSISTANT), chat.messages.map { it.role })
        assertTrue(chat.messages.all { it.local && it.failure == null })
        assertNull(chat.waitingFor)
    }

    @Test
    fun nothingLocalIsAddedWhileAReplyIsAwaited() {
        val waiting = ChatState().withNewMessage("hello")
        assertSame(waiting, waiting.withLocalExchange("what time is it", "It’s 2:05 PM.", emptyList()))
        val empty = ChatState()
        assertSame(empty, empty.withLocalExchange("   ", "x", emptyList()))
    }

    @Test
    fun localMessagesAreNeverSentToTheAi() {
        val chat = ChatState()
            .withLocalExchange("remember I parked on level 3", "Saved to memory.", emptyList())
            .withLocalReply("Undone.")
            .withNewMessage("tell me a joke")

        assertEquals(listOf(Turn(Role.USER, "tell me a joke")), historyToSend(chat.messages))
    }

    @Test
    fun localMessagesStayLocalAfterSavingAndReading() {
        val chat = ChatState()
            .withLocalExchange("note buy milk", "Saved in your notes.", emptyList())
            .copy(conversationId = 1)
        val stored = toStored(chat)

        assertTrue(stored.messages.all { it.localOnly && it.failure == null })
        val back = fromStored(stored)
        assertTrue(back.messages.all { it.local && it.failure == null })
        assertTrue(historyToSend(back.messages).isEmpty())
    }

    @Test
    fun aLocalCardKeepsItsSuggestion() {
        val call = Suggestion("call_contact", mapOf("name" to "Ali"))
        val chat = ChatState().withLocalExchange("call Ali", "Check who it’s for.", listOf(call)).copy(conversationId = 1)

        assertEquals(listOf(call), fromStored(toStored(chat)).messages.last().suggestions)
    }

    @Test
    fun theSessionShowsAndSavesALocalExchangeWithoutSendingIt() = runBlocking {
        val store = Store()
        val session = session(store).apply { load() }

        assertTrue(session.canTakeLocal("what time is it"))
        assertTrue(session.addLocal("what time is it", "It’s 2:05 PM."))
        session.addLocalReply("And another thing.")

        assertEquals(0, sent)
        assertEquals(
            listOf("what time is it", "It’s 2:05 PM.", "And another thing."),
            store.chats.getValue(1).messages.sortedBy { it.position }.map { it.text },
        )
    }

    @Test
    fun theSessionTakesNoLocalCommandBeforeLoadingOrWhileWaiting() = runBlocking {
        val store = Store()
        val session = session(store)
        assertFalse(session.canTakeLocal("what time is it"))
        assertFalse(session.addLocal("what time is it", "x"))

        session.load()
        session.send("hello")
        assertFalse(session.canTakeLocal("what time is it"))
    }
}
