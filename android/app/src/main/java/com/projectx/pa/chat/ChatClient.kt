package com.projectx.pa.chat

import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.SocketTimeoutException
import java.net.URL

interface ChatApi {
    /** Sends a conversation and returns the answer. Blocks: call off the main thread. */
    fun send(address: String, token: String, turns: List<Turn>, clientTime: String, requestId: String): ChatResult
}

// Far more than the server sends; a limit so a wrong server cannot fill the phone's memory.
private const val MAX_REPLY_CHARS = 200_000

/** Talks to `POST /v1/chat`. Nothing here is ever logged. */
class ChatClient(
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = 30_000,
) : ChatApi {

    override fun send(
        address: String,
        token: String,
        turns: List<Turn>,
        clientTime: String,
        requestId: String,
    ): ChatResult {
        var connection: HttpURLConnection? = null
        val body = chatRequestBody(turns, clientTime, requestId).toByteArray()
        return try {
            connection = (URL("$address/v1/chat").openConnection(Proxy.NO_PROXY) as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                // A redirect could carry the key or the messages somewhere else.
                instanceFollowRedirects = false
                useCaches = false
                // A fresh connection every time, as for the health check.
                setRequestProperty("Connection", "close")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer $token")
                doOutput = true
                // Streaming a known length stops Java from quietly sending the message a second time.
                setFixedLengthStreamingMode(body.size)
            }
            // Failing to connect at all means the server is not there, even if it timed out.
            connection.connect()
            exchange(connection, body)
        } catch (_: IOException) {
            ChatResult.Failed(ChatFailure.Unreachable)
        } finally {
            connection?.disconnect()
        }
    }

    private fun exchange(connection: HttpURLConnection, body: ByteArray): ChatResult = try {
        connection.outputStream.use { it.write(body) }
        val status = connection.responseCode
        // -1 means something answered that is not a web reply at all, such as a closed link.
        if (status < 0) throw IOException("no reply")
        if (status == HttpURLConnection.HTTP_OK) {
            parseReply(readLimited(connection.inputStream)) ?: ChatResult.Failed(ChatFailure.Other)
        } else {
            val refusal = connection.errorStream?.let(::readLimited).orEmpty()
            ChatResult.Failed(parseRefusal(status, refusal))
        }
    } catch (_: SocketTimeoutException) {
        // The server was reached but no answer came in time.
        ChatResult.Failed(ChatFailure.AiNotAnswering)
    }

    private fun readLimited(stream: InputStream): String = stream.reader().use { reader ->
        val buffer = CharArray(4096)
        val text = StringBuilder()
        while (text.length < MAX_REPLY_CHARS) {
            val count = reader.read(buffer)
            if (count < 0) break
            text.append(buffer, 0, count)
        }
        text.toString()
    }
}
