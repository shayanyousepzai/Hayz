package com.projectx.pa.commands

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeWordsTest {
    // Friday 4 December 2026, 14:00 in India.
    private val now = ZonedDateTime.of(2026, 12, 4, 14, 0, 0, 0, ZoneId.of("Asia/Kolkata"))

    @Test
    fun clockTimesWithAmOrPm() {
        assertEquals(TimeWords.Exact(18, 30, Day.ANY), timeIn("at 6:30 pm"))
        assertEquals(TimeWords.Exact(18, 30, Day.ANY), timeIn("6.30pm"))
        assertEquals(TimeWords.Exact(6, 0, Day.ANY), timeIn("6 a.m."))
        assertEquals(TimeWords.Exact(0, 15, Day.ANY), timeIn("at 12:15 am"))
        assertEquals(TimeWords.Exact(12, 0, Day.ANY), timeIn("12 pm"))
        assertNull(timeIn("13 pm"))
    }

    @Test
    fun twentyFourHourTimes() {
        assertEquals(TimeWords.Exact(18, 30, Day.ANY), timeIn("18:30"))
        assertEquals(TimeWords.Exact(6, 30, Day.ANY), timeIn("at 06:30"))
        assertEquals(TimeWords.Exact(0, 5, Day.ANY), timeIn("00:05"))
        assertNull(timeIn("24:00"))
        assertNull(timeIn("at 7:75"))
    }

    @Test
    fun hoursFromOneToTwelveWithoutAmOrPmAreAskedAbout() {
        assertEquals(TimeWords.Ambiguous(6, 0, Day.ANY), timeIn("at 6"))
        assertEquals(TimeWords.Ambiguous(6, 30, Day.TOMORROW), timeIn("tomorrow at 6:30"))
        assertEquals(TimeWords.Ambiguous(12, 0, Day.ANY), timeIn("at 12 o'clock"))
    }

    @Test
    fun partsOfTheDaySettleAmOrPm() {
        assertEquals(TimeWords.Exact(7, 0, Day.ANY), timeIn("at 7 in the morning"))
        assertEquals(TimeWords.Exact(19, 0, Day.ANY), timeIn("at 7 in the evening"))
        assertEquals(TimeWords.Exact(21, 0, Day.TODAY), timeIn("tonight at 9"))
        assertEquals(TimeWords.Exact(2, 0, Day.ANY), timeIn("at 2 at night"))
        assertEquals(TimeWords.Exact(22, 0, Day.ANY), timeIn("at 10 at night"))
    }

    @Test
    fun wordsForNoonAndMidnight() {
        assertEquals(TimeWords.Exact(12, 0, Day.TOMORROW), timeIn("tomorrow at noon"))
        assertEquals(TimeWords.Exact(0, 0, Day.ANY), timeIn("at midnight"))
    }

    @Test
    fun daysOnTheirOwnHaveNoTime() {
        assertEquals(TimeWords.NoTime(Day.TOMORROW), timeIn("tomorrow"))
        assertEquals(TimeWords.NoTime(Day.TODAY), timeIn("today"))
    }

    @Test
    fun aBareNumberIsNotATime() {
        assertNull(timeIn("2"))
        assertNull(timeIn("buy 2"))
        assertNull(timeIn(""))
        assertNull(timeIn("tomorrow at 6 pm today"))
    }

    @Test
    fun timesFromNow() {
        assertEquals(TimeWords.After(600), timeIn("in 10 minutes"))
        assertEquals(TimeWords.After(5_400), timeIn("in 1 hour and 30 minutes"))
        assertEquals(TimeWords.After(1_800), timeIn("in half an hour"))
        assertEquals(TimeWords.After(5_400), timeIn("in an hour and a half"))
        assertNull(timeIn("in a while"))
    }

    @Test
    fun lengthsOfTime() {
        assertEquals(600L, secondsIn("10 minutes"))
        assertEquals(90L, secondsIn("90 seconds"))
        assertEquals(3_900L, secondsIn("1 hr 5 min"))
        assertEquals(3_600L, secondsIn("an hour"))
        assertNull(secondsIn("ten minutes of fun"))
        assertNull(secondsIn("0 seconds"))
        assertNull(secondsIn("pizza"))
    }

    @Test
    fun aTimeAlreadyPastTodayMeansTomorrow() {
        val morning = nextMoment(TimeWords.Exact(9, 0, Day.ANY), now)
        assertTrue(morning.tomorrow)
        assertEquals(5, morning.at.dayOfMonth)

        val evening = nextMoment(TimeWords.Exact(18, 0, Day.ANY), now)
        assertFalse(evening.tomorrow)
        assertEquals(4, evening.at.dayOfMonth)
        assertEquals(18, evening.at.hour)
    }

    @Test
    fun tomorrowIsAlwaysTheNextDay() {
        val moment = nextMoment(TimeWords.Exact(18, 0, Day.TOMORROW), now)
        assertTrue(moment.tomorrow)
        assertEquals(5, moment.at.dayOfMonth)
    }

    @Test
    fun fromNow() {
        assertEquals(now.plusMinutes(10), momentAfter(TimeWords.After(600), now).at)
        assertTrue(momentAfter(TimeWords.After(12 * 3600), now).tomorrow)
    }

    @Test
    fun anAnswerSettlesAnAmbiguousTime() {
        assertEquals(TimeWords.Exact(18, 30, Day.ANY), TimeWords.Ambiguous(6, 30, Day.ANY).choose(pm = true))
        assertEquals(TimeWords.Exact(0, 0, Day.ANY), TimeWords.Ambiguous(12, 0, Day.ANY).choose(pm = false))
    }
}
