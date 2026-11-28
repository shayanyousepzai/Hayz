package com.projectx.pa.chat

import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

// Turning chat facts into what the screen shows. Words themselves live in strings.xml.

private const val COUNTER_FROM = 3500

/** The server trims nothing, so the app sends and counts the message without surrounding spaces. */
fun fitsInOneMessage(typed: String): Boolean = characters(typed.trim()) <= MAX_MESSAGE_CHARS

/** "3,500 / 4,000" when a message is getting long, otherwise null. */
fun counterFor(typed: String): String? {
    val count = characters(typed.trim())
    return if (count < COUNTER_FROM) null else String.format(Locale.ENGLISH, "%,d / %,d", count, MAX_MESSAGE_CHARS)
}

enum class WaitUnit { SECONDS, MINUTES, HOURS }

data class Wait(val amount: Int, val unit: WaitUnit)

/** How long to wait, rounded up so trying then really works. */
fun waitFor(seconds: Int): Wait = when {
    seconds < 60 -> Wait(seconds, WaitUnit.SECONDS)
    seconds < 3600 -> Wait((seconds + 59) / 60, WaitUnit.MINUTES)
    else -> Wait((seconds + 3599) / 3600, WaitUnit.HOURS)
}

/** One line of a suggestion card. */
sealed interface Detail {
    data class Words(val text: String) : Detail
    data class Duration(val hours: Int, val minutes: Int, val seconds: Int) : Detail
}

private val READABLE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)
private val TIME_FIELDS = setOf("at", "start", "end")

private fun readable(time: String): String = try {
    OffsetDateTime.parse(time).format(READABLE_TIME)
} catch (_: DateTimeParseException) {
    time
}

/** Everything the AI proposed, so nothing about a suggestion is hidden. */
fun detailsOf(suggestion: Suggestion): List<Detail> {
    val args = suggestion.args
    val hour = args["hour"]?.toIntOrNull()
    val minute = args["minute"]?.toIntOrNull()
    val clock = if (suggestion.tool == "set_alarm" && hour != null && minute != null) {
        listOf(Detail.Words(String.format(Locale.ENGLISH, "%02d:%02d", hour, minute)))
    } else {
        emptyList()
    }
    val rest = args.entries
        .filterNot { clock.isNotEmpty() && (it.key == "hour" || it.key == "minute") }
        .map { (name, value) ->
            val seconds = if (name == "seconds") value.toIntOrNull() else null
            when {
                seconds != null -> Detail.Duration(seconds / 3600, seconds % 3600 / 60, seconds % 60)
                name in TIME_FIELDS -> Detail.Words(readable(value))
                else -> Detail.Words(value)
            }
        }
    return clock + rest
}
