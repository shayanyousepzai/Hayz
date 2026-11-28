package com.projectx.pa.chat

import com.projectx.pa.connection.Credentials
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull

/** How long the phone waits for a reply before giving up (requirement FR-01). */
const val REPLY_TIMEOUT_MS = 30_000L

/** Sends the conversation for one message. Plain Kotlin so it is tested on the computer. */
class ChatSender(
    private val api: ChatApi,
    private val credentials: suspend () -> Credentials?,
    private val keyRejected: suspend (String) -> Unit,
    private val now: () -> String,
    private val newId: () -> String,
    private val aiOn: suspend () -> Boolean,
    private val timeoutMs: Long = REPLY_TIMEOUT_MS,
) {
    // The blocking call runs on its own, so giving up does not have to wait for it to finish.
    private val network = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun send(messages: List<ChatMessage>): ChatResult = try {
        // Checked here too, so that with AI off no screen can send anything by mistake.
        val allowed = aiOn()
        val who = if (allowed) credentials() else null
        if (!allowed) {
            ChatResult.Failed(ChatFailure.AiOff)
        } else if (who == null) {
            ChatResult.Failed(ChatFailure.NotSetUp)
        } else {
            val turns = historyToSend(messages)
            val time = now()
            val id = newId()
            val call = network.async { api.send(who.address, who.token, turns, time, id) }
            val result = withTimeoutOrNull(timeoutMs) { call.await() }
                ?: ChatResult.Failed(ChatFailure.AiNotAnswering)
            if (result == ChatResult.Failed(ChatFailure.NotSetUp)) keyRejected(who.token)
            result
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // Nothing that goes wrong while sending may crash the app.
        ChatResult.Failed(ChatFailure.Other)
    }
}
