package com.projectx.pa.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatStateTest {

    private val timer = Suggestion("set_timer", mapOf("seconds" to "300"))

    @Test
    fun aNewMessageIsAddedAndTheAppWaits() {
        val state = ChatState().withNewMessage("  hello \n")

        assertEquals(listOf(ChatMessage(1, Role.USER, "hello")), state.messages)
        assertEquals(1L, state.waitingFor)
    }

    @Test
    fun nothingIsAddedForBlankOrTooLongTextOrWhileWaiting() {
        val waiting = ChatState().withNewMessage("one")

        assertEquals(ChatState(), ChatState().withNewMessage("   "))
        assertEquals(ChatState(), ChatState().withNewMessage("a".repeat(4001)))
        assertEquals(waiting, waiting.withNewMessage("two"))
    }

    @Test
    fun aReplyIsAddedWithItsSuggestionsAndWhoAnswered() {
        val state = ChatState().withNewMessage("hi").answered(1, ChatResult.Reply("hey", listOf(timer), "fake"))

        assertEquals(ChatMessage(2, Role.ASSISTANT, "hey", listOf(timer)), state.messages.last())
        assertEquals("fake", state.provider)
        assertNull(state.waitingFor)
    }

    @Test
    fun aFailureStaysOnTheMessageThatWasSent() {
        val state = ChatState().withNewMessage("hi").answered(1, ChatResult.Failed(ChatFailure.Quota))

        assertEquals(listOf(ChatMessage(1, Role.USER, "hi", failure = ChatFailure.Quota)), state.messages)
        assertEquals(ChatFailure.Quota, state.latestFailure)
        assertNull(state.waitingFor)
    }

    @Test
    fun retryingMovesTheMessageToTheEndAndSendsItAgain() {
        val state = ChatState()
            .withNewMessage("first").answered(1, ChatResult.Failed(ChatFailure.Unreachable))
            .withNewMessage("second").answered(2, ChatResult.Reply("ok", emptyList(), "fake"))
            .retrying(1)

        assertEquals(listOf("second", "ok", "first"), state.messages.map { it.text })
        assertNull(state.messages.last().failure)
        assertEquals(1L, state.waitingFor)
    }

    @Test
    fun retryingIsIgnoredWhileWaitingOrForAMessageThatDidNotFail() {
        val failed = ChatState().withNewMessage("a").answered(1, ChatResult.Failed(ChatFailure.Other))
        val waiting = failed.withNewMessage("b")

        assertEquals(waiting, waiting.retrying(1))
        assertEquals(failed, failed.retrying(99))
    }

    @Test
    fun theLatestFailureClearsWhenSomethingNewHappens() {
        val failed = ChatState().withNewMessage("a").answered(1, ChatResult.Failed(ChatFailure.Other))

        assertNull(failed.withNewMessage("b").latestFailure)
    }

    @Test
    fun messageNumbersNeverRepeat() {
        val state = ChatState()
            .withNewMessage("a").answered(1, ChatResult.Failed(ChatFailure.Other))
            .withNewMessage("b").answered(2, ChatResult.Reply("r", emptyList(), "fake"))
            .withNewMessage("c")

        assertEquals(state.messages.size, state.messages.map { it.id }.toSet().size)
    }

    @Test
    fun messagesCarryTheTimeTheyWereSaidAndARetryCountsAsSaidAgain() {
        val failed = ChatState().withNewMessage("a", at = 10).answered(1, ChatResult.Failed(ChatFailure.Other), at = 20)
        assertEquals(10L, failed.messages.single().createdAt)

        val answered = failed.retrying(1, at = 30).answered(1, ChatResult.Reply("r", emptyList(), "fake"), at = 40)

        assertEquals(listOf(30L, 40L), answered.messages.map { it.createdAt })
    }

    @Test
    fun retryIsOfferedOnlyWhereItCanHelp() {
        for (failure in listOf(
            ChatFailure.Unreachable, ChatFailure.AiNotAnswering, ChatFailure.TooMany(5), ChatFailure.Other,
            ChatFailure.Interrupted,
        )) {
            assertTrue("$failure", canRetry(failure, setUp = true))
        }
        assertFalse(canRetry(ChatFailure.Quota, setUp = true))
        assertFalse(canRetry(ChatFailure.Blocked, setUp = true))
        // Once set up again, the message that found the phone signed out can be sent.
        assertFalse(canRetry(ChatFailure.NotSetUp, setUp = false))
        assertTrue(canRetry(ChatFailure.NotSetUp, setUp = true))
        assertTrue(canRetry(ChatFailure.AiOff, setUp = true))
    }

    @Test
    fun aRequestToRememberStaysOnThePhone() {
        val chat = ChatState().withNewMessage("remember my locker is 14", at = 5)

        val message = chat.messages.single()
        assertEquals(ChatFailure.KeptOnPhone, message.failure)
        assertNull(chat.waitingFor)
        assertFalse(canRetry(ChatFailure.KeptOnPhone, setUp = true))
        // Even if asked to, it is never sent again.
        assertSame(chat, chat.retrying(message.id))
        assertEquals(emptyList<Turn>(), historyToSend(chat.messages))
    }

    @Test
    fun aMessageAfterAKeptOneIsSentWithoutIt() {
        val chat = ChatState().withNewMessage("remember my locker is 14").withNewMessage("hello")

        assertEquals(listOf(Turn(Role.USER, "hello")), historyToSend(chat.messages))
    }

    @Test
    fun nothingCanBeRetriedWhileAiIsOff() {
        for (failure in listOf(ChatFailure.Unreachable, ChatFailure.Interrupted, ChatFailure.AiOff)) {
            assertFalse("$failure", canRetry(failure, setUp = true, aiOn = false))
        }
    }
}
