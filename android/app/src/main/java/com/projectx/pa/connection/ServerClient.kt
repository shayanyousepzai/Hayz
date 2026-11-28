package com.projectx.pa.connection

import java.io.IOException
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL

sealed interface PairResult {
    /** [token] is the secret that identifies this phone. Never log or show it. */
    data class Connected(val token: String) : PairResult {
        override fun toString() = "Connected(token=hidden)"
    }
    data object BadCode : PairResult
    data object Unreachable : PairResult
    data object Failed : PairResult
}

interface ServerApi {
    /** Swaps a one-time code for this phone's key. Blocks: call off the main thread. */
    fun pair(address: String, code: String): PairResult

    /** True when the server no longer accepts the key. Blocks: call off the main thread. */
    fun unpair(address: String, token: String): Boolean
}

// The only shape a good answer to /v1/pair can have. Anything else is not a key.
private val TOKEN_BODY = Regex("""\s*\{\s*"token"\s*:\s*"([A-Za-z0-9_-]{20,200})"\s*\}\s*""")
private const val MAX_REPLY_CHARS = 512

/** Talks to `POST /v1/pair` and `POST /v1/unpair`. Plain Kotlin so it is tested on the computer. */
class ServerClient(private val timeoutMs: Int = 10_000) : ServerApi {

    // [code] has been through cleanCode, so it needs no escaping.
    override fun pair(address: String, code: String): PairResult = try {
        post("$address/v1/pair", body = """{"code":"$code"}""", token = null) { status, reply ->
            when (status) {
                HttpURLConnection.HTTP_OK -> TOKEN_BODY.matchEntire(reply)
                    ?.let { PairResult.Connected(it.groupValues[1]) } ?: PairResult.Failed
                HttpURLConnection.HTTP_UNAUTHORIZED -> PairResult.BadCode
                else -> PairResult.Failed
            }
        }
    } catch (_: IOException) {
        PairResult.Unreachable
    }

    override fun unpair(address: String, token: String): Boolean = try {
        post("$address/v1/unpair", body = "", token = token) { status, _ ->
            // 401: the server already refuses this key, which is what disconnecting is for.
            status == HttpURLConnection.HTTP_OK || status == HttpURLConnection.HTTP_UNAUTHORIZED
        }
    } catch (_: IOException) {
        false
    }

    private fun <T> post(url: String, body: String, token: String?, read: (Int, String) -> T): T {
        val connection = URL(url).openConnection(Proxy.NO_PROXY) as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            // A redirect could carry the code or the key somewhere else.
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            // A fresh connection every time, as for the health check.
            connection.setRequestProperty("Connection", "close")
            connection.setRequestProperty("Content-Type", "application/json")
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            connection.doOutput = true
            // Streaming a known length stops Java from quietly sending the request a second time,
            // which would use up one of the code's few tries.
            val bytes = body.toByteArray()
            connection.setFixedLengthStreamingMode(bytes.size)
            connection.outputStream.use { it.write(bytes) }
            val status = connection.responseCode
            val reply = if (status == HttpURLConnection.HTTP_OK) {
                connection.inputStream.reader().use { reader ->
                    val buffer = CharArray(MAX_REPLY_CHARS)
                    var length = 0
                    while (length < buffer.size) {
                        val count = reader.read(buffer, length, buffer.size - length)
                        if (count < 0) break
                        length += count
                    }
                    String(buffer, 0, length)
                }
            } else {
                ""
            }
            return read(status, reply)
        } finally {
            connection.disconnect()
        }
    }
}
