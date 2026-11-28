package com.projectx.pa.health

import java.io.IOException
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL

/** On the phone, 127.0.0.1 reaches the laptop through `adb reverse tcp:8000 tcp:8000`. */
const val BACKEND_BASE_URL = "http://127.0.0.1:8000"

// The backend answers exactly {"status":"ok"}. Anything else counts as not reachable.
private val OK_BODY = Regex("""\s*\{\s*"status"\s*:\s*"ok"\s*\}\s*""")
private const val MAX_REPLY_CHARS = 256

/** Asks `GET /v1/health`. Plain Kotlin so it can be tested on the laptop without a phone. */
class HealthClient(
    private val baseUrl: String = BACKEND_BASE_URL,
    private val timeoutMs: Int = 5_000,
) {
    /** True only when the backend answers 200 with the expected body. Blocks: call off the main thread. */
    fun isHealthy(): Boolean = try {
        val connection = URL("$baseUrl/v1/health").openConnection(Proxy.NO_PROXY) as HttpURLConnection
        try {
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            // A fresh connection every time: a reused one can outlive the link to the laptop
            // and still answer "ok" after the link is gone.
            connection.setRequestProperty("Connection", "close")
            connection.responseCode == HttpURLConnection.HTTP_OK &&
                OK_BODY.matches(connection.inputStream.reader().use { readLimited(it) })
        } finally {
            connection.disconnect()
        }
    } catch (_: IOException) {
        false
    }

    private fun readLimited(reader: java.io.Reader): String {
        val buffer = CharArray(MAX_REPLY_CHARS)
        var length = 0
        while (length < buffer.size) {
            val count = reader.read(buffer, length, buffer.size - length)
            if (count < 0) break
            length += count
        }
        return String(buffer, 0, length)
    }
}
