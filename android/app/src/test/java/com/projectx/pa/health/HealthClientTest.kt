package com.projectx.pa.health

import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs on the laptop against a tiny pretend server, so no phone or backend is needed. */
class HealthClientTest {

    /** Answers one request with [status] and [body], then returns the lines that were asked. */
    private fun askServer(status: String, body: String): Pair<Boolean, List<String>> {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            val request = mutableListOf<String>()
            val worker = thread {
                server.accept().use { socket ->
                    val reader = socket.getInputStream().bufferedReader()
                    request += generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }
                    socket.getOutputStream().write(
                        ("HTTP/1.1 $status\r\nContent-Type: application/json\r\n" +
                            "Content-Length: ${body.toByteArray().size}\r\nConnection: close\r\n\r\n$body")
                            .toByteArray(),
                    )
                }
            }
            val healthy = HealthClient("http://127.0.0.1:${server.localPort}").isHealthy()
            worker.join()
            return healthy to request
        }
    }

    @Test
    fun okReplyMeansHealthy() {
        val (healthy, request) = askServer("200 OK", """{"status":"ok"}""")
        assertTrue(healthy)
        assertEquals("GET /v1/health HTTP/1.1", request.first())
    }

    @Test
    fun doesNotKeepTheConnectionForNextTime() {
        val (_, request) = askServer("200 OK", """{"status":"ok"}""")
        assertTrue(request.any { it.equals("Connection: close", ignoreCase = true) })
    }

    @Test
    fun otherBodyIsNotHealthy() {
        assertFalse(askServer("200 OK", """{"status":"down"}""").first)
    }

    @Test
    fun errorStatusIsNotHealthy() {
        assertFalse(askServer("500 Internal Server Error", """{"status":"ok"}""").first)
    }

    @Test
    fun noServerIsNotHealthy() {
        val freePort = ServerSocket(0).use { it.localPort }
        assertFalse(HealthClient("http://127.0.0.1:$freePort", timeoutMs = 1_000).isHealthy())
    }
}
