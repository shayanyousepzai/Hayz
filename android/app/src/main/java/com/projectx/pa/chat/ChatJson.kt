package com.projectx.pa.chat

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

// The shapes of POST /v1/chat (docs/05-ARCHITECTURE.md §5).

/** The only actions version 1 knows (AI spec §3). Anything else is dropped. */
private val KNOWN_TOOLS = setOf(
    "open_app", "set_alarm", "set_timer", "create_reminder", "create_note", "open_navigation",
    "create_calendar_event", "call_contact", "send_sms", "whatsapp_message",
)
private const val MAX_SUGGESTIONS = 3

fun chatRequestBody(turns: List<Turn>, clientTime: String, requestId: String): String = buildJsonObject {
    putJsonArray("messages") {
        for (turn in turns) {
            addJsonObject {
                put("role", if (turn.role == Role.USER) "user" else "assistant")
                put("text", turn.text)
            }
        }
    }
    put("client_time", clientTime)
    put("request_id", requestId)
}.toString()

private fun parse(body: String): JsonObject? = try {
    Json.parseToJsonElement(body) as? JsonObject
} catch (_: SerializationException) {
    null
} catch (_: IllegalArgumentException) {
    null
}

private fun JsonElement?.string(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

/** A good answer, or null if it is not the shape the server promises. */
fun parseReply(body: String): ChatResult.Reply? {
    val root = parse(body) ?: return null
    val text = root["reply"].string() ?: return null
    val provider = root["provider"].string() ?: return null
    val actions = root["actions"] as? JsonArray ?: return null
    val suggestions = actions.mapNotNull { action ->
        val fields = action as? JsonObject ?: return@mapNotNull null
        val tool = fields["tool"].string()?.takeIf { it in KNOWN_TOOLS } ?: return@mapNotNull null
        val args = fields["args"] as? JsonObject ?: return@mapNotNull null
        Suggestion(tool, args.mapValues { (_, value) -> (value as? JsonPrimitive)?.content ?: value.toString() })
    }
    return ChatResult.Reply(text, suggestions.take(MAX_SUGGESTIONS), provider)
}

/** Why the server refused, from its status and error code. */
fun parseRefusal(status: Int, body: String): ChatFailure {
    val error = parse(body)?.get("error") as? JsonObject
    return when (error?.get("code").string()) {
        "provider_unavailable" -> ChatFailure.AiNotAnswering
        "provider_quota" -> ChatFailure.Quota
        "provider_blocked" -> ChatFailure.Blocked
        else -> when (status) {
            401 -> ChatFailure.NotSetUp
            429 -> ChatFailure.TooMany(
                (error?.get("retry_after") as? JsonPrimitive)?.content?.toIntOrNull()?.coerceAtLeast(1) ?: 60,
            )
            else -> ChatFailure.Other
        }
    }
}
