package com.projectx.pa.reminders

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/**
 * How often a reminder comes back. [code] is what the database keeps, so it never changes. A weekly
 * reminder comes back on the same day of the week as its first time.
 */
enum class Repeat(val code: Int) {
    NONE(0),
    DAILY(1),
    WEEKDAYS(2),
    WEEKLY(3),
    ;

    companion object {
        /** A code this version does not know is read as "once", so nothing repeats by mistake. */
        fun of(code: Int): Repeat = entries.find { it.code == code } ?: NONE
    }
}

private val WEEKEND = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

/**
 * The next time a repeating reminder goes off after [now], keeping its clock time in [zone], or null
 * for one that does not repeat. All times are in milliseconds since 1970.
 */
fun nextRepeat(at: Long, repeat: Repeat, now: Long, zone: ZoneId): Long? {
    if (repeat == Repeat.NONE) return null
    val first = Instant.ofEpochMilli(at).atZone(zone)
    val time = first.toLocalTime()
    var date = first.toLocalDate()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    // Far behind (the phone was off for weeks): start from today instead of stepping day by day.
    if (date.isBefore(today.minusDays(7))) date = today.minusDays(7)
    // At most a year of days is looked at; every rule matches within a week.
    repeat(400) {
        date = date.plusDays(1)
        val fits = when (repeat) {
            Repeat.DAILY -> true
            Repeat.WEEKDAYS -> date.dayOfWeek !in WEEKEND
            Repeat.WEEKLY -> date.dayOfWeek == first.dayOfWeek
            Repeat.NONE -> false
        }
        val next = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
        if (fits && next > now) return next
    }
    return null
}

/** "every day", "every weekday", "every Monday": how a repeat is said in a reply. */
fun repeatWords(repeat: Repeat, at: Long, zone: ZoneId): String? = when (repeat) {
    Repeat.NONE -> null
    Repeat.DAILY -> "every day"
    Repeat.WEEKDAYS -> "every weekday"
    Repeat.WEEKLY -> "every " + Instant.ofEpochMilli(at).atZone(zone).dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
}
