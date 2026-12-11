package com.projectx.pa.reminders

import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepeatTest {
    private val zone = ZoneId.of("Asia/Kolkata")

    // Friday 11 December 2026.
    private fun at(day: Int, hour: Int, minute: Int = 0) =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun aOneOffReminderHasNoNextTime() {
        assertNull(nextRepeat(at(11, 9), Repeat.NONE, at(11, 9), zone))
    }

    @Test
    fun dailyComesBackTheNextDayAtTheSameTime() {
        assertEquals(at(12, 9), nextRepeat(at(11, 9), Repeat.DAILY, at(11, 9), zone))
    }

    @Test
    fun weekdaysSkipTheWeekend() {
        // Friday's alert is followed by Monday's.
        assertEquals(at(14, 7), nextRepeat(at(11, 7), Repeat.WEEKDAYS, at(11, 7), zone))
    }

    @Test
    fun weeklyKeepsItsDayOfTheWeek() {
        assertEquals(at(18, 18, 30), nextRepeat(at(11, 18, 30), Repeat.WEEKLY, at(11, 18, 30), zone))
    }

    @Test
    fun aLongMissedRepeatJumpsToTheNextTimeAfterNow() {
        val now = ZonedDateTime.of(2027, 3, 3, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
        val next = ZonedDateTime.of(2027, 3, 4, 9, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(next, nextRepeat(at(11, 9), Repeat.DAILY, now, zone))
    }

    @Test
    fun unknownCodesAreReadAsOnce() {
        assertEquals(Repeat.NONE, Repeat.of(99))
        assertEquals(Repeat.WEEKLY, Repeat.of(3))
    }

    @Test
    fun aRepeatingReminderMovesOnInsteadOfBeingMarkedShown() = runBlocking {
        var now = at(11, 8)
        val store = FakeReminderStore()
        val alarms = FakeAlarms()
        val reminders = Reminders(store, alarms, clock = { now }, zone = { zone })
        val id = reminders.add("vitamins", at(11, 9), Repeat.DAILY)!!

        now = at(11, 9)
        assertEquals("vitamins", reminders.due(id)?.text)
        assertTrue(store.rows.single().upcoming)
        assertEquals(at(12, 9), store.rows.single().at)
        assertEquals(at(12, 9), alarms.set[id])
    }

    @Test
    fun aMissedRepeatIsShownOnceAndScheduledAgain() = runBlocking {
        var now = at(11, 8)
        val store = FakeReminderStore()
        val alarms = FakeAlarms()
        val reminders = Reminders(store, alarms, clock = { now }, zone = { zone })
        val id = reminders.add("standup", at(11, 9), Repeat.WEEKDAYS)!!

        now = at(14, 12)
        assertEquals(listOf("standup"), reminders.restore().map { it.text })
        assertEquals(at(15, 9), alarms.set[id])
        assertTrue(store.rows.single().upcoming)
    }

    @Test
    fun repeatsAreSaidInWords() {
        assertEquals("every Friday", repeatWords(Repeat.WEEKLY, at(11, 9), zone))
        assertEquals("every weekday", repeatWords(Repeat.WEEKDAYS, at(11, 9), zone))
        assertNull(repeatWords(Repeat.NONE, at(11, 9), zone))
    }
}
