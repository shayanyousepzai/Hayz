package com.projectx.pa.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.projectx.pa.actions.ActionStatus

class HistoryTest {

    private fun user(text: String, failure: ChatFailure? = null) = ChatMessage(0, Role.USER, text, failure = failure)
    private fun reply(text: String) = ChatMessage(0, Role.ASSISTANT, text)

    @Test
    fun messagesGoOldestFirstWithWhoSaidThem() {
        val sent = historyToSend(listOf(user("hi"), reply("hello"), user("bye")))

        assertEquals(
            listOf(Turn(Role.USER, "hi"), Turn(Role.ASSISTANT, "hello"), Turn(Role.USER, "bye")),
            sent,
        )
    }

    @Test
    fun failedAndEmptyMessagesAreNeverSent() {
        val sent = historyToSend(
            listOf(user("lost", ChatFailure.Unreachable), user("kept"), reply(""), user("last")),
        )

        assertEquals(listOf("kept", "last"), sent.map { it.text })
    }

    @Test
    fun aReplyThatWasOnlyACardIsSentAsAShortNoteWithoutItsDetailsOrOutcome() {
        val card = reply("").copy(
            suggestions = listOf(
                Suggestion("create_note", mapOf("text" to "private words"), ActionStatus.DISMISSED),
                Suggestion("set_timer", mapOf("seconds" to "60")),
            ),
        )

        val sent = historyToSend(listOf(user("take a note"), card, user("set an alarm")))

        assertEquals(listOf(Role.USER, Role.ASSISTANT, Role.USER), sent.map { it.role })
        assertEquals("[Card shown for: create_note, set_timer. That request is dealt with.]", sent[1].text)
    }

    @Test
    fun onlyTheNewestTwentyMessagesAreSent() {
        val sent = historyToSend((1..30).map { user("m$it") })

        assertEquals(20, sent.size)
        assertEquals("m11", sent.first().text)
        assertEquals("m30", sent.last().text)
    }

    @Test
    fun theTotalStaysWithinTwelveThousandCharactersCountingEachEmojiOnce() {
        // 4,000 emoji are 8,000 UTF-16 units but 4,000 characters to the server.
        val big = "😀".repeat(4000)

        assertEquals(3, historyToSend(listOf(user("old"), user(big), reply(big), user("a".repeat(4000)))).size)
        assertEquals(4, historyToSend(listOf(user("old"), user("b".repeat(3990)), reply(big), user(big))).size)
    }

    @Test
    fun anOverlongOlderReplyIsCutToWhatTheServerAccepts() {
        val sent = historyToSend(listOf(user("q"), reply("😀".repeat(4001)), user("next")))

        assertEquals(4000, sent[1].text.codePointCount(0, sent[1].text.length))
        assertEquals("😀".repeat(4000), sent[1].text)
    }

    @Test
    fun theRequestStaysUnderTheServersSizeLimit() {
        // Control characters take six bytes each once written as JSON.
        val awkward = "\u0001".repeat(4000)
        val sent = historyToSend(listOf(user(awkward), reply(awkward), user(awkward)))

        val body = chatRequestBody(sent, "2026-11-29T10:00:00+05:30", "id")

        assertTrue(body.toByteArray().size <= 64 * 1024)
        assertEquals(awkward, sent.last().text)
        assertTrue(sent.size < 3)
    }
}

class PhotoHistoryTest {
    private fun user(id: Long, text: String, photo: ByteArray? = null) = ChatMessage(id, Role.USER, text, photo = photo)
    private fun reply(id: Long, text: String) = ChatMessage(id, Role.ASSISTANT, text)

    @org.junit.Test
    fun aPhotoGoesWithTheNewestMessageOnly() {
        val jpeg = ByteArray(200_000) { 1 }
        val turns = historyToSend(listOf(user(1, "hi"), reply(2, "hello"), user(3, "Photo: what is this?", jpeg)))
        org.junit.Assert.assertEquals(listOf(null, null, jpeg), turns.map { it.photo })
        // The photo does not push the earlier turns out, even though it is larger than a request.
        org.junit.Assert.assertEquals(3, turns.size)
    }

    @org.junit.Test
    fun theRequestCarriesThePhotoAsBase64() {
        val body = chatRequestBody(listOf(Turn(Role.USER, "Photo: x", byteArrayOf(-1, -40, -1))), "t", "id")
        org.junit.Assert.assertTrue(body.contains(""""image":{"mime_type":"image/jpeg","data":"/9j/"}"""))
        org.junit.Assert.assertFalse(chatRequestBody(listOf(Turn(Role.USER, "x")), "t", "id").contains("image"))
    }

    @org.junit.Test
    fun anAnswerLetsThePhotoGo() {
        val state = ChatState().withNewMessage("Photo: what is this?", photo = byteArrayOf(1))
        val id = state.waitingFor!!
        org.junit.Assert.assertNotNull(state.messages.single().photo)
        val answered = state.answered(id, ChatResult.Reply("A cat.", emptyList(), "fake"))
        org.junit.Assert.assertNull(answered.messages.first().photo)
    }
}
