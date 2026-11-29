package com.projectx.pa.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.projectx.pa.actions.ActionStatus

class StoredChatTest {

    private val timer = Suggestion("set_timer", mapOf("seconds" to "300", "label" to "چائے \"now\""))
    private val chat = ChatState(
        messages = listOf(
            ChatMessage(1, Role.USER, "lost", failure = ChatFailure.Quota, createdAt = 100),
            ChatMessage(2, Role.USER, "set a timer", createdAt = 200),
            ChatMessage(3, Role.ASSISTANT, "here", listOf(timer), createdAt = 300),
        ),
        provider = "fake",
        conversationId = 7,
    )

    @Test
    fun aSavedChatComesBackAsItWas() {
        assertEquals(chat, fromStored(toStored(chat)))
    }

    @Test
    fun theChatRemembersWhenItStartedAndWhenSomethingWasLastSaid() {
        val row = toStored(chat).conversation

        assertEquals(100L, row.createdAt)
        assertEquals(300L, row.updatedAt)
    }

    @Test
    fun messagesKeepTheirOrderEvenWhenTheirNumbersAreNotInOrder() {
        val retried = chat.copy(messages = listOf(chat.messages[1], chat.messages[2], chat.messages[0]))

        val stored = toStored(retried)
        val shuffled = stored.copy(messages = stored.messages.reversed())

        assertEquals(listOf(2L, 3L, 1L), fromStored(shuffled).messages.map { it.id })
    }

    @Test
    fun everyKindOfFailureCanBeSaved() {
        for (failure in listOf(
            ChatFailure.Unreachable, ChatFailure.AiNotAnswering, ChatFailure.Quota, ChatFailure.Blocked,
            ChatFailure.NotSetUp, ChatFailure.Other, ChatFailure.Interrupted, ChatFailure.AiOff,
        )) {
            val one = ChatState(listOf(ChatMessage(1, Role.USER, "x", failure = failure)), conversationId = 1)

            assertEquals(failure, fromStored(toStored(one)).messages.single().failure)
        }
    }

    @Test
    fun aKeptMessageIsSavedAsOnePhoneOnlyAndStaysThatWay() {
        val stored = toStored(ChatState().withNewMessage("remember this").copy(conversationId = 1))
        assertTrue(stored.messages.single().localOnly)

        // Even with the reason damaged, a phone-only message must never become sendable.
        val damaged = stored.copy(messages = stored.messages.map { it.copy(failure = "??") })

        assertEquals(ChatFailure.KeptOnPhone, fromStored(stored).messages.single().failure)
        assertEquals(ChatFailure.KeptOnPhone, fromStored(damaged).messages.single().failure)
    }

    @Test
    fun whatHappenedToASuggestionIsSaved() {
        val timer = Suggestion("set_timer", mapOf("seconds" to "60"))
        for (status in ActionStatus.entries) {
            val reply = ChatMessage(2, Role.ASSISTANT, "", listOf(timer.copy(status = status)))
            val chat = ChatState(listOf(reply), conversationId = 1)

            assertEquals(status, fromStored(toStored(chat)).messages.single().suggestions.single().status)
        }
    }

    @Test
    fun aDetailTheServerLeftEmptyIsNotShownAsTheWordNull() {
        val reply = parseReply(
            """{"reply":"","provider":"x","actions":[
               {"tool":"set_timer","args":{"seconds":60,"label":null}}]}""",
        )

        assertEquals(mapOf("seconds" to "60"), reply!!.suggestions.single().args)
    }

    @Test
    fun theServerCannotMarkASuggestionAsAlreadyDone() {
        val reply = parseReply(
            """{"reply":"","provider":"x","actions":[
               {"tool":"set_timer","args":{"seconds":60},"status":"DONE"}]}""",
        )

        assertEquals(ActionStatus.WAITING, reply!!.suggestions.single().status)
    }

    @Test
    fun aWaitThatWillBeOutOfDateIsNotSaved() {
        val one = ChatState(
            listOf(ChatMessage(1, Role.USER, "x", failure = ChatFailure.TooMany(48))),
            conversationId = 1,
        )

        assertEquals(ChatFailure.Interrupted, fromStored(toStored(one)).messages.single().failure)
    }

    @Test
    fun aMessageStillWaitingComesBackAsOneThatGotNoReply() {
        val waiting = ChatState().withNewMessage("are you there")

        val back = fromStored(toStored(waiting))

        assertEquals(ChatFailure.Interrupted, back.messages.single().failure)
        assertNull(back.waitingFor)
    }

    @Test
    fun anOldFailureDoesNotUpsetTheCatWhenTheChatIsOpenedAgain() {
        val failed = ChatState().withNewMessage("x").answered(1, ChatResult.Failed(ChatFailure.Other))

        assertNull(fromStored(toStored(failed)).latestFailure)
    }

    @Test
    fun damagedSavedDetailsDoNotStopTheChatOpening() {
        val stored = toStored(chat)
        val damaged = stored.copy(
            messages = stored.messages.map { it.copy(suggestions = "not json", failure = it.failure?.let { "??" }) },
        )

        val back = fromStored(damaged)

        assertTrue(back.messages.all { it.suggestions.isEmpty() })
        assertEquals(ChatFailure.Interrupted, back.messages.first().failure)
    }
}
