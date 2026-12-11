package com.projectx.pa.actions

import com.projectx.pa.chat.Suggestion
import com.projectx.pa.notes.MAX_NOTE_CHARS
import com.projectx.pa.reminders.MAX_REMINDER_CHARS
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

/**
 * What became of a suggestion. [WAITING] until you answer. [HANDED]: another app is ready and you
 * press the last button there. [UNCONFIRMED]: sent off, but the phone never said how it went.
 * [NO_NUMBER]: the number lacks what WhatsApp needs.
 */
enum class ActionStatus {
    WAITING, DONE, HANDED, UNCONFIRMED, DISMISSED, NO_APP, NOT_FOUND, SEVERAL, NO_NUMBER, FAILED
}

/** Something the phone can do, with every detail already checked. */
sealed interface PhoneAction {
    data class Timer(val seconds: Int, val label: String?) : PhoneAction
    data class Alarm(val hour: Int, val minute: Int, val label: String?) : PhoneAction
    data class OpenApp(val name: String) : PhoneAction
    data class Directions(val destination: String) : PhoneAction

    /** Kept by P.A. itself, on the phone. */
    data class Note(val text: String) : PhoneAction

    /** Kept and shown by Hayz itself, on the phone. @param atMs when, in milliseconds since 1970. */
    data class Reminder(val text: String, val atMs: Long) : PhoneAction

    /** Something for another person. The phone finds their number itself. */
    sealed interface ToContact : PhoneAction {
        val name: String
    }

    data class Call(override val name: String) : ToContact
    data class TextMessage(override val name: String, val body: String) : ToContact
    data class WhatsApp(override val name: String, val body: String) : ToContact

    /** @param startMs and [endMs] in milliseconds since 1970. */
    data class CalendarEvent(val title: String, val startMs: Long, val endMs: Long, val location: String?) : PhoneAction
}

// The details each tool may carry (docs/03-AI-AND-MEMORY.md §3). Anything else is refused.
private val ARGUMENTS = mapOf(
    "set_timer" to setOf("seconds", "label"),
    "set_alarm" to setOf("hour", "minute", "label"),
    "open_app" to setOf("name"),
    "open_navigation" to setOf("destination"),
    "create_calendar_event" to setOf("title", "start", "end", "location"),
    "create_note" to setOf("text"),
    "create_reminder" to setOf("text", "at"),
    "call_contact" to setOf("name"),
    "send_sms" to setOf("name", "body"),
    "whatsapp_message" to setOf("name", "body"),
)

/** False for something this app cannot do yet, whatever its details are. */
fun canEverRun(tool: String): Boolean = tool in ARGUMENTS

/**
 * The action a suggestion asks for, or null if it cannot be run: not built yet, a detail missing,
 * extra or out of range, or a time that has passed. The phone checks again even though the server
 * already has.
 */
fun phoneActionOf(suggestion: Suggestion, nowMs: Long): PhoneAction? {
    val allowed = ARGUMENTS[suggestion.tool] ?: return null
    val args = suggestion.args
    if (!allowed.containsAll(args.keys)) return null

    fun whole(name: String, range: IntRange): Int? = args[name]?.toIntOrNull()?.takeIf { it in range }

    fun words(name: String, max: Int): String? = args[name]?.trim()
        ?.takeIf { it.isNotEmpty() && it.codePointCount(0, it.length) <= max }

    // A detail that may be left out must still be a good one if it is there.
    fun badOptional(name: String, max: Int) = name in args && words(name, max) == null

    fun time(name: String): Long? = try {
        args[name]?.let { OffsetDateTime.parse(it).toInstant().toEpochMilli() }
    } catch (_: DateTimeParseException) {
        null
    }

    return when (suggestion.tool) {
        "set_timer" -> {
            val seconds = whole("seconds", 1..86_400)
            if (seconds == null || badOptional("label", 80)) null else PhoneAction.Timer(seconds, words("label", 80))
        }
        "set_alarm" -> {
            val hour = whole("hour", 0..23)
            val minute = whole("minute", 0..59)
            if (hour == null || minute == null || badOptional("label", 80)) {
                null
            } else {
                PhoneAction.Alarm(hour, minute, words("label", 80))
            }
        }
        "open_app" -> words("name", 60)?.let { PhoneAction.OpenApp(it) }
        "open_navigation" -> words("destination", 200)?.let { PhoneAction.Directions(it) }
        "create_note" -> words("text", MAX_NOTE_CHARS)?.let { PhoneAction.Note(it) }
        "create_reminder" -> {
            val text = words("text", MAX_REMINDER_CHARS)
            val at = time("at")
            if (text == null || at == null || at <= nowMs) null else PhoneAction.Reminder(text, at)
        }
        "call_contact" -> words("name", 80)?.let { PhoneAction.Call(it) }
        "send_sms", "whatsapp_message" -> {
            val sms = suggestion.tool == "send_sms"
            val name = words("name", 80)
            val body = words("body", if (sms) 500 else 1_000)
            if (name == null || body == null) {
                null
            } else if (sms) {
                PhoneAction.TextMessage(name, body)
            } else {
                PhoneAction.WhatsApp(name, body)
            }
        }
        else -> {
            val title = words("title", 200)
            val start = time("start")
            val end = time("end")
            if (title == null || start == null || end == null || start <= nowMs || end <= start ||
                badOptional("location", 200)
            ) {
                null
            } else {
                PhoneAction.CalendarEvent(title, start, end, words("location", 200))
            }
        }
    }
}
