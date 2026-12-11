package com.projectx.pa.commands

import com.projectx.pa.reminders.Repeat
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

// "Every day", "every weekday" and "every Monday" in a reminder (repeating reminders). English, like
// the other command words (D-015).

/**
 * A repeat said in a reminder.
 *
 * @param weekday the day a weekly reminder is on, or null to start on the next good day.
 * @param pm true for "every evening", false for "every morning", null when no part of the day was said.
 */
data class RepeatSaid(val repeat: Repeat, val weekday: DayOfWeek? = null, val pm: Boolean? = null)

private val DAYS = "monday|tuesday|wednesday|thursday|friday|saturday|sunday"

private val REPEAT = Regex(
    """(?:^|\s)(?<words>(?:every|each)\s+(?<every>day|morning|evening|night|weekday|working day|week|$DAYS)|""" +
        """everyday|daily|weekly|(?:on\s+)?weekdays|on\s+(?<on>$DAYS)s)(?=\s|$)""",
    RegexOption.IGNORE_CASE,
)

/**
 * The words without their repeat, and the repeat; null if no repeat was said. A repeat counts only
 * at the start, at the end, or just before the time, so "check the daily report at 5" is a one-off.
 */
fun repeatIn(words: String): Pair<String, RepeatSaid>? {
    val match = REPEAT.findAll(words).firstOrNull { found ->
        val tail = words.substring(found.range.last + 1).trim()
        words.substring(0, found.range.first).isBlank() || tail.isEmpty() || timeIn(tail) != null
    } ?: return null
    val every = match.groups["every"]?.value?.lowercase()
    val on = match.groups["on"]?.value?.lowercase()
    val said = when {
        on != null -> RepeatSaid(Repeat.WEEKLY, DayOfWeek.valueOf(on.uppercase()))
        every == null -> when (match.groups["words"]!!.value.lowercase().removePrefix("on ").trim()) {
            "weekly" -> RepeatSaid(Repeat.WEEKLY)
            "weekdays" -> RepeatSaid(Repeat.WEEKDAYS)
            else -> RepeatSaid(Repeat.DAILY)
        }
        every == "day" -> RepeatSaid(Repeat.DAILY)
        every == "morning" -> RepeatSaid(Repeat.DAILY, pm = false)
        every == "evening" || every == "night" -> RepeatSaid(Repeat.DAILY, pm = true)
        every == "weekday" || every == "working day" -> RepeatSaid(Repeat.WEEKDAYS)
        every == "week" -> RepeatSaid(Repeat.WEEKLY)
        else -> RepeatSaid(Repeat.WEEKLY, DayOfWeek.valueOf(every.uppercase()))
    }
    val rest = (words.substring(0, match.range.first) + " " + words.substring(match.range.last + 1))
        .replace(Regex("""\s+"""), " ").trim(' ', ',')
    return rest to said
}

/** The first time a repeating reminder goes off: the next good day at its clock time. */
fun firstRepeat(time: TimeWords.Exact, said: RepeatSaid, now: ZonedDateTime): Moment {
    var date = now.toLocalDate()
    if (said.weekday != null) date = date.with(TemporalAdjusters.nextOrSame(said.weekday))
    repeat(8) {
        val at = date.atTime(time.hour, time.minute).atZone(now.zone)
        val fits = said.repeat != Repeat.WEEKDAYS ||
            (date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY)
        if (fits && at.isAfter(now)) return Moment(at, at.toLocalDate() != now.toLocalDate())
        date = if (said.weekday != null) date.plusWeeks(1) else date.plusDays(1)
    }
    return nextMoment(time, now)
}
