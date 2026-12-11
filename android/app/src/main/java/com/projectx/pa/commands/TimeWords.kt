package com.projectx.pa.commands

import java.time.ZonedDateTime
import java.util.Locale

// Times and lengths of time as people type them, in English (D-015). A time that is missing or could
// mean two things is asked for, never guessed (docs/02-FEATURES.md §3).

/** Which day a time was said for. [ANY] means no day was said. */
enum class Day { ANY, TODAY, TOMORROW }

/** What some words say about when. */
sealed interface TimeWords {
    /** A clock time, for example "6:30 pm" or "18:30". */
    data class Exact(val hour: Int, val minute: Int, val day: Day) : TimeWords

    /** A clock time from 1 to 12 with no am or pm, for example "at 6". */
    data class Ambiguous(val hour: Int, val minute: Int, val day: Day) : TimeWords

    /** "in 10 minutes". */
    data class After(val seconds: Long) : TimeWords

    /** A day with no time, for example "tomorrow". */
    data class NoTime(val day: Day) : TimeWords
}

/** A time pinned to the calendar. @param tomorrow true if it falls on the next day. */
data class Moment(val at: ZonedDateTime, val tomorrow: Boolean)

private const val DAY_WORDS = "today|tomorrow|tmrw|tmr|tonight"
private const val PARTS = "in the morning|this morning|in the afternoon|this afternoon|in the evening|" +
    "this evening|at night|tonight"

private val CLOCK = Regex(
    """^(?:(?<d1>$DAY_WORDS)\s+)?(?:(?<at>at|by|around)\s+)?""" +
        """(?:(?<h>\d{1,2})(?:[:.](?<m>\d{2}))?\s*(?<ap>a\.?\s?m\.?|p\.?\s?m\.?)?(?:\s*o'?clock)?|(?<word>noon|midday|midnight))""" +
        """(?:\s+(?<part>$PARTS))?(?:\s+(?<d2>$DAY_WORDS))?$""",
)
private val DAY_ONLY = Regex("""^(?<d>$DAY_WORDS)$""")
private val RELATIVE = Regex("""^in\s+(?<span>.+)$""")

// "1 hour 30 minutes", "an hour and a half", "half an hour", "90 seconds", "10 min".
private val SPAN_PART = Regex(
    """(?<n>\d+|an?|one|half an?|a half)\s*(?<unit>hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)\b""",
)

private fun clean(words: String): String = words.lowercase(Locale.ROOT)
    .replace('’', '\'')
    .trim()
    .trim('.', ',', '!', '?', ' ')
    .replace(Regex("""\s+"""), " ")

private fun dayOf(word: String?): Day = when (word) {
    null -> Day.ANY
    "today", "tonight" -> Day.TODAY
    else -> Day.TOMORROW
}

/**
 * How many seconds some words say, for example "10 minutes" or "an hour and a half", or null if
 * they say something else. Nothing but the length may be in the words.
 */
fun secondsIn(words: String): Long? {
    var rest = clean(words)
    var total = 0.0
    var found = false
    while (rest.isNotEmpty()) {
        val match = SPAN_PART.find(rest)?.takeIf { it.range.first == 0 }
        if (match != null) {
            val amount = when (val n = match.groups["n"]!!.value) {
                "a", "an", "one" -> 1.0
                "half a", "half an", "a half" -> 0.5
                else -> n.toDoubleOrNull() ?: return null
            }
            val unit = match.groups["unit"]!!.value
            total += amount * when {
                unit.startsWith("h") -> 3600
                unit.startsWith("m") -> 60
                else -> 1
            }
            found = true
            rest = rest.substring(match.range.last + 1).trim()
        } else {
            // "and a half" after an hour, and the joining "and".
            val half = Regex("""^and a half\b""").find(rest)
            if (half != null && found) {
                total += 1800
                rest = rest.substring(half.range.last + 1).trim()
                continue
            }
            val and = Regex("""^(and|,)\s*""").find(rest) ?: return null
            if (!found) return null
            rest = rest.substring(and.range.last + 1).trim()
        }
    }
    return if (found && total >= 1) total.toLong() else null
}

/** What [words] say about when, or null if they are not only a time. */
fun timeIn(words: String): TimeWords? {
    val text = clean(words)
    if (text.isEmpty()) return null
    DAY_ONLY.matchEntire(text)?.let { return TimeWords.NoTime(dayOf(it.groups["d"]?.value)) }
    RELATIVE.matchEntire(text)?.let { match ->
        return secondsIn(match.groups["span"]!!.value)?.let { TimeWords.After(it) }
    }
    val match = CLOCK.matchEntire(text) ?: return null
    val g = match.groups
    val d1 = g["d1"]?.value
    val d2 = g["d2"]?.value
    if (d1 != null && d2 != null) return null
    val part = g["part"]?.value
    val dayWord = d1 ?: d2 ?: part?.takeIf { it == "tonight" }
    val day = dayOf(dayWord)
    val evening = part != null && (part.contains("afternoon") || part.contains("evening") || part == "tonight") ||
        dayWord == "tonight"
    val night = part == "at night"
    val morning = part != null && part.contains("morning")

    when (g["word"]?.value) {
        "noon", "midday" -> return TimeWords.Exact(12, 0, day)
        "midnight" -> return TimeWords.Exact(0, 0, day)
    }
    val hourText = g["h"]!!.value
    val hour = hourText.toInt()
    val minute = g["m"]?.value?.toInt() ?: 0
    if (minute > 59) return null
    val ap = g["ap"]?.value?.firstOrNull()
    // A bare number such as "2" is only a time after "at", or with minutes or am/pm.
    if (g["at"] == null && g["m"] == null && ap == null && part == null) return null

    return when {
        ap != null -> {
            if (hour !in 1..12) return null
            TimeWords.Exact(if (ap == 'p') hour % 12 + 12 else hour % 12, minute, day)
        }
        hour > 23 -> null
        hour == 0 || hour >= 13 -> if (morning) null else TimeWords.Exact(hour, minute, day)
        // "06:30" is written the 24-hour way.
        hourText.length == 2 && hourText.startsWith("0") && g["m"] != null -> TimeWords.Exact(hour, minute, day)
        morning -> TimeWords.Exact(hour % 12, minute, day)
        night -> TimeWords.Exact(if (hour == 12) 0 else if (hour <= 4) hour else hour % 12 + 12, minute, day)
        evening -> TimeWords.Exact(hour % 12 + 12, minute, day)
        else -> TimeWords.Ambiguous(hour, minute, day)
    }
}

/**
 * The next moment a clock time happens, from [now]. A time already past today means tomorrow, and
 * says so (docs/02-FEATURES.md §3).
 */
fun nextMoment(time: TimeWords.Exact, now: ZonedDateTime): Moment {
    val today = now.toLocalDate()
    val date = if (time.day == Day.TOMORROW) today.plusDays(1) else today
    var at = date.atTime(time.hour, time.minute).atZone(now.zone)
    if (!at.isAfter(now)) at = date.plusDays(1).atTime(time.hour, time.minute).atZone(now.zone)
    return Moment(at, at.toLocalDate() != today)
}

/** The moment "in 10 minutes" means, from [now]. */
fun momentAfter(time: TimeWords.After, now: ZonedDateTime): Moment {
    val at = now.plusSeconds(time.seconds)
    return Moment(at, at.toLocalDate() != now.toLocalDate())
}

/** Ambiguous "6" turned into 6 am or 6 pm, by the answer to "am or pm?". */
fun TimeWords.Ambiguous.choose(pm: Boolean): TimeWords.Exact =
    TimeWords.Exact(if (pm) hour % 12 + 12 else hour % 12, minute, day)
