package com.projectx.pa.commands

import com.projectx.pa.reminders.Repeat
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RepeatWordsTest {
    // Friday 11 December 2026, 4 pm in India.
    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 11, 16, 0, 0, 0, zone)

    private fun at(day: Int, hour: Int, minute: Int = 0) = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone)

    private fun r(text: String, pending: Pending? = null) = route(text, now, pending)

    @Test
    fun everyDay() {
        assertEquals(
            LocalCommand.Remind("take vitamins", Moment(at(12, 8), true), RepeatSaid(Repeat.DAILY)),
            r("remind me to take vitamins every day at 8 am"),
        )
        assertEquals(
            LocalCommand.Remind("stretch", Moment(at(11, 18), false), RepeatSaid(Repeat.DAILY)),
            r("remind me every day to stretch at 6 pm"),
        )
        assertEquals(
            LocalCommand.Remind("drink water", Moment(at(11, 17), false), RepeatSaid(Repeat.DAILY)),
            r("remind me daily at 5 pm to drink water"),
        )
    }

    @Test
    fun everyMorningMeansAm() {
        assertEquals(
            LocalCommand.Remind("check email", Moment(at(12, 8), true), RepeatSaid(Repeat.DAILY, pm = false)),
            r("remind me every morning at 8 to check email"),
        )
    }

    @Test
    fun weekdaysStartOnTheNextWorkingDay() {
        // Friday 4 pm has passed 7 am, and the weekend is skipped: Monday the 14th.
        assertEquals(
            LocalCommand.Remind("go to the gym", Moment(at(14, 7), true), RepeatSaid(Repeat.WEEKDAYS)),
            r("remind me to go to the gym every weekday at 7 am"),
        )
    }

    @Test
    fun aNamedDayIsWeekly() {
        assertEquals(
            LocalCommand.Remind("put the bins out", Moment(at(14, 21), true), RepeatSaid(Repeat.WEEKLY, DayOfWeek.MONDAY)),
            r("remind me every monday at 9 pm to put the bins out"),
        )
        assertEquals(
            LocalCommand.Remind("call grandma", Moment(at(13, 11), true), RepeatSaid(Repeat.WEEKLY, DayOfWeek.SUNDAY)),
            r("remind me to call grandma on sundays at 11 am"),
        )
    }

    @Test
    fun aMissingTimeKeepsTheRepeatForTheAnswer() {
        val asked = r("remind me to water the plants every day") as LocalCommand.Ask
        assertEquals(Pending.ReminderTime("water the plants", Day.ANY, RepeatSaid(Repeat.DAILY)), asked.pending)
        assertEquals(
            LocalCommand.Remind("water the plants", Moment(at(11, 19), false), RepeatSaid(Repeat.DAILY)),
            r("7 pm", asked.pending),
        )
    }

    @Test
    fun anAmbiguousTimeKeepsTheRepeat() {
        val asked = r("remind me every week at 6 to pay rent") as LocalCommand.Ask
        val pending = asked.pending as Pending.ReminderAmPm
        assertEquals(RepeatSaid(Repeat.WEEKLY), pending.repeat)
        assertEquals(
            LocalCommand.Remind("pay rent", Moment(at(11, 18), false), RepeatSaid(Repeat.WEEKLY)),
            r("pm", pending),
        )
    }

    @Test
    fun aWordInTheMiddleIsNotARepeat() {
        assertEquals(
            LocalCommand.Remind("check the daily report", Moment(at(11, 17), false)),
            r("remind me to check the daily report at 5 pm"),
        )
    }

    @Test
    fun noRepeatWithoutRepeatWords() {
        assertNull(repeatIn("call mum at 6 pm"))
    }
}
