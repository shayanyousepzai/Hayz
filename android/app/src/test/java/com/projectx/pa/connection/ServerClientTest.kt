package com.projectx.pa.connection

import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs on the computer against a tiny pretend server, so no phone or backend is needed. */
class ServerClientTest {

    private class Asked(val headers: List<String>, val body: String)

    /** Answers one request with [status] and [reply], and returns what the app sent. */
    private fun <T> withServer(
        status: String,
        reply: String,
        extraHeader: String = "",
        call: (String) -> T,
    ): Pair<T, Asked> {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            var asked = Asked(emptyList(), "")
            val worker = thread {
                server.accept().use { socket ->
                    val input = socket.getInputStream()
                    fun line() = buildString {
                        while (true) {
                            val next = input.read()
                            if (next < 0 || next == '\n'.code) break
                            if (next != '\r'.code) append(next.toChar())
                        }
                    }
                    val headers = generateSequence { line() }.takeWhile { it.isNotEmpty() }.toList()
                    val length = headers.firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                        ?.substringAfter(':')?.trim()?.toInt() ?: 0
                    val body = ByteArray(length)
                    var read = 0
                    while (read < length) read += input.read(body, read, length - read).also { check(it >= 0) }
                    asked = Asked(headers, String(body))
                    socket.getOutputStream().write(
                        ("HTTP/1.1 $status\r\nContent-Type: application/json\r\n$extraHeader" +
                            "Content-Length: ${reply.toByteArray().size}\r\nConnection: close\r\n\r\n$reply")
                            .toByteArray(),
                    )
                }
            }
            val result = call("http://127.0.0.1:${server.localPort}")
            worker.join()
            return result to asked
        }
    }

    private val token = "abcDEF123_-abcDEF123_-abcDEF123_-abcDEF1234"

    @Test
    fun aGoodCodeGivesAKey() {
        val (result, asked) = withServer("200 OK", """{"token":"$token"}""") {
            ServerClient().pair(it, "ABCDEFGH")
        }

        assertEquals(PairResult.Connected(token), result)
        assertEquals("POST /v1/pair HTTP/1.1", asked.headers.first())
        assertEquals("""{"code":"ABCDEFGH"}""", asked.body)
    }

    @Test
    fun aWrongOrOldCodeIsReported() {
        val (result, _) = withServer(
            "401 Unauthorized",
            """{"error":{"code":"unauthorized","message":"no"}}""",
            extraHeader = "WWW-Authenticate: Bearer\r\n",
        ) { ServerClient().pair(it, "ABCDEFGH") }

        assertEquals(PairResult.BadCode, result)
    }

    @Test
    fun anUnexpectedAnswerIsAFailureNotAKey() {
        for ((status, reply) in listOf(
            "200 OK" to """{"token":""}""",
            "200 OK" to """<html>sign in to this Wi-Fi</html>""",
            "500 Internal Server Error" to "{}",
        )) {
            val (result, _) = withServer(status, reply) { ServerClient().pair(it, "ABCDEFGH") }

            assertEquals(reply, PairResult.Failed, result)
        }
    }

    @Test
    fun aRedirectIsNotFollowed() {
        val (result, _) = withServer("307 Temporary Redirect", "", "Location: http://127.0.0.1:1/steal\r\n") {
            ServerClient().pair(it, "ABCDEFGH")
        }

        assertEquals(PairResult.Failed, result)
    }

    @Test
    fun aServerThatIsNotThereIsUnreachable() {
        val unused = ServerSocket(0).use { it.localPort }

        assertEquals(PairResult.Unreachable, ServerClient().pair("http://127.0.0.1:$unused", "ABCDEFGH"))
        assertFalse(ServerClient().unpair("http://127.0.0.1:$unused", token))
    }

    @Test
    fun aCodeIsNeverSentTwiceByItself() {
        // A second send would use up a try, or report a code that had just worked as wrong.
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

            val result = ServerClient(timeoutMs = 3_000).pair("http://127.0.0.1:${server.localPort}", "ABCDEFGH")
            Thread.sleep(200)

            assertEquals(PairResult.Unreachable, result)
            assertEquals(1, connections.get())
        }
    }

    @Test
    fun disconnectingSendsTheKeyToTheServer() {
        val (told, asked) = withServer("200 OK", """{"status":"unpaired"}""") {
            ServerClient().unpair(it, token)
        }

        assertTrue(told)
        assertEquals("POST /v1/unpair HTTP/1.1", asked.headers.first())
        assertTrue(asked.headers.contains("Authorization: Bearer $token"))
    }

    @Test
    fun aKeyTheServerAlreadyRefusesCountsAsDisconnected() {
        val (told, _) = withServer("401 Unauthorized", "{}", "WWW-Authenticate: Bearer\r\n") {
            ServerClient().unpair(it, token)
        }

        assertTrue(told)
    }

    @Test
    fun aServerProblemMeansItWasNotTold() {
        val (told, _) = withServer("500 Internal Server Error", "{}") { ServerClient().unpair(it, token) }

        assertFalse(told)
    }

    @Test
    fun aGoodSignInGivesAKey() {
        val (result, asked) = withServer("200 OK", """{"token":"$token"}""") {
            ServerClient().signIn(it, "aaa.bbb.ccc")
        }

        assertEquals(PairResult.Connected(token), result)
        assertTrue(asked.headers.first().startsWith("POST /v1/auth/firebase "))
        assertEquals("""{"id_token":"aaa.bbb.ccc"}""", asked.body)
    }

    @Test
    fun aRefusedSignInIsBadCode() {
        val (result, _) = withServer("401 Unauthorized", "") { ServerClient().signIn(it, "aaa.bbb.ccc") }

        assertEquals(PairResult.BadCode, result)
    }

    @Test
    fun aSignInProofOfTheWrongShapeIsNeverSent() {
        for (bad in listOf("", "a.b", "a.b.c.d", "a\".b.c", "a.b.c\n", "x".repeat(5000))) {
            assertEquals(PairResult.Failed, ServerClient().signIn("http://127.0.0.1:1", bad))
        }
    }
}
