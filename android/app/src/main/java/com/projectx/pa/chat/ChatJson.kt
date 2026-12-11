package com.projectx.pa.chat

import com.projectx.pa.actions.ActionStatus
import java.util.Base64
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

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
    // The newest message's photo, if it has one (D-061).
    turns.lastOrNull()?.photo?.let { photo ->
        putJsonObject("image") {
            put("mime_type", "image/jpeg")
            put("data", Base64.getEncoder().encodeToString(photo))
        }
    }
}.toString()

private fun parse(body: String): JsonObject? = parseElement(body) as? JsonObject

private fun parseElement(text: String): JsonElement? = try {
    Json.parseToJsonElement(text)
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
    return ChatResult.Reply(text, suggestionsIn(actions, saved = false), provider)
}

/**
 * The suggestions in a list of actions: known tools only, three at most.
 *
 * @param saved true for the phone's own saved chats. Only there is "status" believed: the server
 *   cannot say something was already done.
 */
private fun suggestionsIn(actions: JsonArray, saved: Boolean): List<Suggestion> = actions.mapNotNull { action ->
    val fields = action as? JsonObject ?: return@mapNotNull null
    val tool = fields["tool"].string()?.takeIf { it in KNOWN_TOOLS } ?: return@mapNotNull null
    val args = fields["args"] as? JsonObject ?: return@mapNotNull null
    val status = fields["status"].string()?.takeIf { saved }
        ?.let { name -> ActionStatus.entries.find { it.name == name } }
    Suggestion(
        tool,
        args.filterValues { it !is JsonNull }
            .mapValues { (_, value) -> (value as? JsonPrimitive)?.content ?: value.toString() },
        status ?: ActionStatus.WAITING,
    )
}.take(MAX_SUGGESTIONS)

/** Suggestions as the text kept with a saved message. */
fun suggestionsToText(suggestions: List<Suggestion>): String = buildJsonArray {
    for (suggestion in suggestions) {
        addJsonObject {
            put("tool", suggestion.tool)
            putJsonObject("args") { for ((name, value) in suggestion.args) put(name, value) }
            put("status", suggestion.status.name)
        }
    }
}.toString()

/** Reads them back. Anything damaged is left out rather than stopping the chat from opening. */
fun suggestionsFromText(saved: String): List<Suggestion> = (parseElement(saved) as? JsonArray)
    ?.let { suggestionsIn(it, saved = true) }
    .orEmpty()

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
