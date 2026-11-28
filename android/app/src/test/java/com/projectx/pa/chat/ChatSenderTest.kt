package com.projectx.pa.chat

import com.projectx.pa.connection.Credentials
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatSenderTest {

    private class PretendApi(
        var answer: ChatResult = ChatResult.Reply("ok", emptyList(), "fake"),
        var sleepMs: Long = 0,
        var crash: Boolean = false,
    ) : ChatApi {
        val calls = mutableListOf<List<Any>>()
        override fun send(
            address: String,
            token: String,
            turns: List<Turn>,
            clientTime: String,
            requestId: String,
        ): ChatResult {
            calls += listOf(address, token, turns, clientTime, requestId)
            Thread.sleep(sleepMs)
            if (crash) throw IllegalStateException("boom")
            return answer
        }
    }

    private val api = PretendApi()
    private var credentials: Credentials? = Credentials("http://127.0.0.1:8000", "key")
    private val rejected = mutableListOf<String>()
    private var ids = 0
    private var aiOn = true

    private fun sender(timeoutMs: Long = 5_000) = ChatSender(
        api,
        credentials = { credentials },
        keyRejected = { rejected += it },
        now = { "2026-11-29T10:00:00+05:30" },
        newId = { "id-${++ids}" },
        timeoutMs = timeoutMs,
        aiOn = { aiOn },
    )

    private val hello = listOf(ChatMessage(1, Role.USER, "hello"))

    @Test
    fun itSendsTheHistoryWithTheTimeAndANewIdEachTime() = runBlocking {
        val sender = sender()

        sender.send(hello)
        sender.send(hello)

        assertEquals(
            listOf(
                "http://127.0.0.1:8000", "key", listOf(Turn(Role.USER, "hello")),
                "2026-11-29T10:00:00+05:30", "id-1",
            ),
            api.calls[0],
        )
        assertEquals("id-2", api.calls[1][4])
    }

    @Test
    fun aPhoneThatIsNotSetUpSendsNothing() = runBlocking {
        credentials = null

        assertEquals(ChatResult.Failed(ChatFailure.NotSetUp), sender().send(hello))
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun withAiOffNothingIsSent() = runBlocking {
        aiOn = false

        assertEquals(ChatResult.Failed(ChatFailure.AiOff), sender().send(hello))
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun aRefusedKeyIsReportedSoItCanBeForgotten() = runBlocking {
        api.answer = ChatResult.Failed(ChatFailure.NotSetUp)

        sender().send(hello)

        assertEquals(listOf("key"), rejected)
    }

    @Test
    fun otherFailuresKeepTheKey() = runBlocking {
        api.answer = ChatResult.Failed(ChatFailure.Unreachable)

        assertEquals(ChatResult.Failed(ChatFailure.Unreachable), sender().send(hello))
        assertTrue(rejected.isEmpty())
    }

    @Test
    fun itStopsWaitingAtTheTimeLimit() = runBlocking {
        api.sleepMs = 2_000
        val started = System.nanoTime()

        val result = sender(timeoutMs = 100).send(hello)

        assertEquals(ChatResult.Failed(ChatFailure.AiNotAnswering), result)
        assertTrue((System.nanoTime() - started) / 1_000_000 < 1_500)
    }

    @Test
    fun somethingUnexpectedIsAFailureNotACrash() = runBlocking {
        api.crash = true

        assertEquals(ChatResult.Failed(ChatFailure.Other), sender().send(hello))
    }

    @Test
    fun theTimeLimitIsThirtySeconds() {
        assertEquals(30_000L, REPLY_TIMEOUT_MS)
    }
}
