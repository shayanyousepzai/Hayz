package com.projectx.pa.chat

import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs on the computer against a tiny pretend server, so no phone or backend is needed. */
class ChatClientTest {

    private class Asked(val headers: List<String>, val body: String)

    /** Answers one request with [status] and [reply] after [delayMs], and returns what was sent. */
    private fun ask(
        status: String,
        reply: String,
        extraHeader: String = "",
        delayMs: Long = 0,
        client: ChatClient = ChatClient(),
        turns: List<Turn> = listOf(Turn(Role.USER, "hi \"you\"\nنیا")),
    ): Pair<ChatResult, Asked> {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            var asked = Asked(emptyList(), "")
            val worker = thread {
                server.accept().use { socket ->
                    val input = socket.getInputStream()
                    fun line(): String {
                        val bytes = java.io.ByteArrayOutputStream()
                        while (true) {
                            val next = input.read()
                            if (next < 0 || next == '\n'.code) break
                            if (next != '\r'.code) bytes.write(next)
                        }
                        return bytes.toString("UTF-8")
                    }
                    val headers = generateSequence { line() }.takeWhile { it.isNotEmpty() }.toList()
                    val length = headers.first { it.startsWith("Content-Length:", ignoreCase = true) }
                        .substringAfter(':').trim().toInt()
                    val body = ByteArray(length)
                    var read = 0
                    while (read < length) read += input.read(body, read, length - read).also { check(it >= 0) }
                    asked = Asked(headers, String(body, Charsets.UTF_8))
                    Thread.sleep(delayMs)
                    runCatching {
                        socket.getOutputStream().write(
                            ("HTTP/1.1 $status\r\nContent-Type: application/json\r\n$extraHeader" +
                                "Content-Length: ${reply.toByteArray().size}\r\nConnection: close\r\n\r\n$reply")
                                .toByteArray(),
                        )
                    }
                }
            }
            val result = client.send(
                "http://127.0.0.1:${server.localPort}", "key-123", turns,
                clientTime = "2026-11-29T10:00:00+05:30", requestId = "6f1c2b0e-8a4e-4d0b-9a63-2a7f8c2d1e55",
            )
            worker.join()
            return result to asked
        }
    }

    private fun error(code: String, extra: String = "") =
        """{"error":{"code":"$code","message":"words from the server"$extra}}"""

    @Test
    fun theMessageIsSentWithTheKeyTimeAndId() {
        val (_, asked) = ask("200 OK", """{"reply":"ok","actions":[],"provider":"fake"}""")

        assertEquals("POST /v1/chat HTTP/1.1", asked.headers.first())
        assertTrue(asked.headers.contains("Authorization: Bearer key-123"))
        assertEquals(
            """{"messages":[{"role":"user","text":"hi \"you\"\nنیا"}],""" +
                """"client_time":"2026-11-29T10:00:00+05:30","request_id":"6f1c2b0e-8a4e-4d0b-9a63-2a7f8c2d1e55"}""",
            asked.body,
        )
    }

    @Test
    fun aReplyCarriesItsWordsSuggestionsAndWhoAnswered() {
        val (result, _) = ask(
            "200 OK",
            """{"reply":"Fake reply: نمسته","provider":"fake","actions":[
               {"id":"a1","tool":"set_timer","args":{"seconds":300,"label":"Fake timer"}}]}""",
        )

        assertEquals(
            ChatResult.Reply(
                "Fake reply: نمسته",
                listOf(Suggestion("set_timer", mapOf("seconds" to "300", "label" to "Fake timer"))),
                "fake",
            ),
            result,
        )
    }

    @Test
    fun unknownSuggestionsAreDroppedAndNoMoreThanThreeAreKept() {
        val timer = """{"id":"a","tool":"set_timer","args":{"seconds":1}}"""
        val (result, _) = ask(
            "200 OK",
            """{"reply":"r","provider":"fake","actions":[
               {"id":"x","tool":"delete_everything","args":{}},$timer,$timer,$timer,$timer]}""",
        )

        assertEquals(3, (result as ChatResult.Reply).suggestions.size)
        assertTrue(result.suggestions.all { it.tool == "set_timer" })
    }

    @Test
    fun eachRefusalIsRecognised() {
        for ((status, body, expected) in listOf(
            Triple("401 Unauthorized", error("unauthorized"), ChatFailure.NotSetUp),
            Triple("429 Too Many Requests", error("rate_limited", ""","retry_after":42"""), ChatFailure.TooMany(42)),
            Triple("503 Service Unavailable", error("provider_unavailable"), ChatFailure.AiNotAnswering),
            Triple("503 Service Unavailable", error("provider_quota"), ChatFailure.Quota),
            Triple("422 Unprocessable Content", error("provider_blocked"), ChatFailure.Blocked),
            Triple("400 Bad Request", error("invalid_request"), ChatFailure.Other),
            Triple("500 Internal Server Error", error("internal"), ChatFailure.Other),
            Triple("502 Bad Gateway", "<html>", ChatFailure.Other),
        )) {
            val header = if (status.startsWith("401")) "WWW-Authenticate: Bearer\r\n" else ""
            val (result, _) = ask(status, body, extraHeader = header)

            assertEquals("$status $body", ChatResult.Failed(expected), result)
        }
    }

    @Test
    fun anAnswerThatMakesNoSenseIsAFailure() {
        for (body in listOf("", "not json", "[]", """{"actions":[]}""", """{"reply":5,"provider":"fake"}""")) {
            val (result, _) = ask("200 OK", body)

            assertEquals(body, ChatResult.Failed(ChatFailure.Other), result)
        }
    }

    @Test
    fun aRedirectIsNotFollowed() {
        val (result, _) = ask("307 Temporary Redirect", "", "Location: http://127.0.0.1:1/steal\r\n")

        assertEquals(ChatResult.Failed(ChatFailure.Other), result)
    }

    @Test
    fun aServerThatIsSlowToAnswerCountsAsTheAiNotAnswering() {
        val (result, _) = ask("200 OK", "{}", delayMs = 600, client = ChatClient(readTimeoutMs = 150))

        assertEquals(ChatResult.Failed(ChatFailure.AiNotAnswering), result)
    }

    @Test
    fun aServerThatIsNotThereIsUnreachable() {
        val unused = ServerSocket(0).use { it.localPort }

        val result = ChatClient().send("http://127.0.0.1:$unused", "k", listOf(Turn(Role.USER, "hi")), "t", "i")

        assertEquals(ChatResult.Failed(ChatFailure.Unreachable), result)
    }

    @Test
    fun aConnectionThatClosesWithoutAnAnswerIsUnreachableAndNotSentAgain() {
        // This is what adb does when the server on the computer is stopped.
        val connections = AtomicInteger()
        ServerSocket(0, 5, InetAddress.getByName("127.0.0.1")).use { server ->
            thread(isDaemon = true) {
                runCatching {
                    while (true) {
                        server.accept().close()
                        connections.incrementAndGet()
                    }
                }
            }

            val result = ChatClient(readTimeoutMs = 3_000).send(
                "http://127.0.0.1:${server.localPort}", "k", listOf(Turn(Role.USER, "hi")), "t", "i",
            )
            Thread.sleep(200)

            assertEquals(ChatResult.Failed(ChatFailure.Unreachable), result)
            assertEquals(1, connections.get())
        }
    }
}
