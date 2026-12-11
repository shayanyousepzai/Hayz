package com.projectx.pa.brief

import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// The morning brief ("good morning"): the date, the weather, today's reminders, open list items and
// the newest note. Everything but the weather comes from the phone itself.

/** A reminder due today, in milliseconds since 1970. */
data class TodayReminder(val text: String, val at: Long)

/**
 * What the phone knows for the brief.
 *
 * @param openItems how many items are still open on each list.
 */
data class BriefFacts(
    val reminders: List<TodayReminder>,
    val openItems: Map<String, Int>,
    val newestNote: String?,
)

/** What came of asking for the weather. */
sealed interface WeatherAnswer {
    /** Temperatures in °C; [rainChance] in percent, or null if the service gave none. */
    data class Report(
        val place: String,
        val now: Int,
        val low: Int,
        val high: Int,
        val rainChance: Int?,
        val sky: String,
    ) : WeatherAnswer

    /** No city has been set yet. */
    data object NoCity : WeatherAnswer

    /** The AI switch is off, and with it every network request (FR-14). */
    data object Offline : WeatherAnswer

    /** The weather service could not be reached or gave nothing usable. */
    data object Unreachable : WeatherAnswer
}

/** What came of setting the weather city. */
sealed interface CityAnswer {
    data class Saved(val place: String) : CityAnswer
    data object NotFound : CityAnswer
    data object Offline : CityAnswer
    data object Unreachable : CityAnswer
}

private val CLOCK = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val DATE = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
private const val MAX_LISTED = 5

/** "Good morning" before noon, then afternoon and evening. */
fun greeting(now: ZonedDateTime): String = when (now.hour) {
    in 4..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

/** The weather as a sentence, or how to get it. */
fun weatherText(answer: WeatherAnswer): String = when (answer) {
    is WeatherAnswer.Report -> buildString {
        append("In ${answer.place} it’s ${answer.now}°C and ${answer.sky}. ")
        append("Today ${answer.low}° to ${answer.high}°")
        if (answer.rainChance != null) append(", with a ${answer.rainChance}% chance of rain")
        append(".")
    }
    WeatherAnswer.NoCity -> "For the weather, say “my weather city is” and your city."
    WeatherAnswer.Offline -> "The weather needs the internet, so it’s off while the AI switch is off."
    WeatherAnswer.Unreachable -> "The weather service didn’t answer just now."
}

/** The reply to setting the weather city. */
fun cityText(answer: CityAnswer, asked: String): String = when (answer) {
    is CityAnswer.Saved ->
        "Weather city set to ${answer.place}. Only the city goes to Open-Meteo, a free weather service."
    CityAnswer.NotFound -> "I couldn’t find a place called $asked. Try its full name, like “New Delhi”."
    CityAnswer.Offline -> "Finding the city needs the internet, so it can’t be set while the AI switch is off."
    CityAnswer.Unreachable -> "The weather service didn’t answer, so the city wasn’t set. Try again in a bit."
}

/** The whole brief, as it is shown and read aloud. */
fun briefText(now: ZonedDateTime, facts: BriefFacts?, weather: WeatherAnswer): String = buildString {
    append("${greeting(now)}! It’s ${now.format(DATE)}.")
    append("\n").append(weatherText(weather))
    if (facts == null) {
        append("\nYour reminders and lists couldn’t be read just now.")
        return@buildString
    }
    val later = facts.reminders.filter { it.at > now.toInstant().toEpochMilli() }.sortedBy { it.at }
    if (later.isEmpty()) {
        append("\nNo more reminders today.")
    } else {
        append("\n").append(if (later.size == 1) "1 reminder today:" else "${later.size} reminders today:")
        for (reminder in later.take(MAX_LISTED)) {
            val time = Instant.ofEpochMilli(reminder.at).atZone(now.zone).format(CLOCK)
            append("\n• $time, ${reminder.text}")
        }
        if (later.size > MAX_LISTED) append("\n• and ${later.size - MAX_LISTED} more")
    }
    val lists = facts.openItems.filterValues { it > 0 }
    if (lists.isNotEmpty()) {
        append("\nOn your lists: ")
        append(lists.entries.joinToString(", ") { (name, count) -> "$count on $name" })
        append(".")
    }
    facts.newestNote?.let { note ->
        val line = note.lineSequence().first().let { if (it.length > 80) it.take(79) + "…" else it }
        append("\nNewest note: $line")
    }
}
