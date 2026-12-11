package com.projectx.pa.actions

import com.projectx.pa.chat.Suggestion
import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The phone checks every suggestion again before it can be run (docs/03-AI-AND-MEMORY.md §3). */
class PhoneActionTest {

    private val now = at("2026-11-29T10:00:00+05:30")

    private fun at(time: String) = OffsetDateTime.parse(time).toInstant().toEpochMilli()

    private fun action(tool: String, vararg args: Pair<String, String>) =
        phoneActionOf(Suggestion(tool, mapOf(*args)), now)

    @Test
    fun aTimerNeedsAWholeNumberOfSecondsUpToADay() {
        assertEquals(PhoneAction.Timer(600, null), action("set_timer", "seconds" to "600"))
        assertEquals(PhoneAction.Timer(86_400, "tea"), action("set_timer", "seconds" to "86400", "label" to "tea"))
        for (seconds in listOf("0", "-5", "86401", "1.5", "ten", "", "99999999999")) {
            assertNull(seconds, action("set_timer", "seconds" to seconds))
        }
        assertNull(action("set_timer"))
    }

    @Test
    fun anAlarmNeedsARealClockTime() {
        assertEquals(PhoneAction.Alarm(0, 0, null), action("set_alarm", "hour" to "0", "minute" to "0"))
        assertEquals(
            PhoneAction.Alarm(23, 59, "bins"),
            action("set_alarm", "hour" to "23", "minute" to "59", "label" to "bins"),
        )
        assertNull(action("set_alarm", "hour" to "24", "minute" to "0"))
        assertNull(action("set_alarm", "hour" to "7", "minute" to "60"))
        assertNull(action("set_alarm", "hour" to "7"))
    }

    @Test
    fun openingAnAppNeedsAShortName() {
        assertEquals(PhoneAction.OpenApp("WhatsApp"), action("open_app", "name" to "  WhatsApp "))
        assertNull(action("open_app", "name" to "   "))
        assertNull(action("open_app", "name" to "a".repeat(61)))
    }

    @Test
    fun directionsNeedADestination() {
        assertEquals(
            PhoneAction.Directions("Lal Chowk, Srinagar"),
            action("open_navigation", "destination" to "Lal Chowk, Srinagar"),
        )
        assertNull(action("open_navigation", "destination" to ""))
        assertNull(action("open_navigation", "destination" to "a".repeat(201)))
    }

    @Test
    fun aCalendarEventNeedsFutureTimesInOrderWithAnOffset() {
        val start = "2026-12-04T15:00:00+05:30"
        val end = "2026-12-04T16:00:00+05:30"

        assertEquals(
            PhoneAction.CalendarEvent("Meet Sam", at(start), at(end), "Cafe"),
            action("create_calendar_event", "title" to "Meet Sam", "start" to start, "end" to end, "location" to "Cafe"),
        )
        for ((from, to) in listOf(
            end to start,
            start to start,
            "2026-11-29T09:00:00+05:30" to end,
            "2026-12-04T15:00:00" to end,
            "Friday" to end,
        )) {
            assertNull("$from $to", action("create_calendar_event", "title" to "x", "start" to from, "end" to to))
        }
        assertNull(action("create_calendar_event", "start" to start, "end" to end))
    }

    @Test
    fun anythingExtraOrUnknownIsRefused() {
        assertNull(action("set_timer", "seconds" to "5", "repeat" to "forever"))
        assertNull(action("delete_everything"))
    }

    @Test
    fun aNoteNeedsSomeWords() {
        assertEquals(PhoneAction.Note("buy milk"), action("create_note", "text" to " buy milk "))
        assertNull(action("create_note", "text" to "  "))
        assertNull(action("create_note", "text" to "a".repeat(2001)))
    }

    @Test
    fun callsAndMessagesNeedANameAndAMessageNeedsWords() {
        assertEquals(PhoneAction.Call("Sam"), action("call_contact", "name" to " Sam "))
        assertEquals(PhoneAction.TextMessage("Sam", "on my way"), action("send_sms", "name" to "Sam", "body" to "on my way"))
        assertEquals(
            PhoneAction.WhatsApp("Sam", "hi"),
            action("whatsapp_message", "name" to "Sam", "body" to "hi"),
        )
        assertNull(action("call_contact", "name" to " "))
        assertNull(action("call_contact", "name" to "a".repeat(81)))
        assertNull(action("call_contact", "name" to "Sam", "number" to "123"))
        assertNull(action("send_sms", "name" to "Sam"))
        assertNull(action("send_sms", "name" to "Sam", "body" to "a".repeat(501)))
        assertNull(action("whatsapp_message", "name" to "Sam", "body" to "a".repeat(1001)))
    }

    @Test
    fun aReminderNeedsWordsAndATimeStillToCome() {
        assertEquals(
            PhoneAction.Reminder("call home", at("2026-11-29T18:00:00+05:30")),
            action("create_reminder", "text" to " call home ", "at" to "2026-11-29T18:00:00+05:30"),
        )
        assertEquals(
            PhoneAction.Reminder("a".repeat(200), at("2026-11-29T18:00:00+05:30")),
            action("create_reminder", "text" to "a".repeat(200), "at" to "2026-11-29T18:00:00+05:30"),
        )
        assertNull(action("create_reminder", "text" to "late", "at" to "2026-11-29T10:00:00+05:30"))
        assertNull(action("create_reminder", "text" to "a".repeat(201), "at" to "2026-11-29T18:00:00+05:30"))
        assertNull(action("create_reminder", "text" to " ", "at" to "2026-11-29T18:00:00+05:30"))
        assertNull(action("create_reminder", "text" to "x", "at" to "at six"))
        assertNull(action("create_reminder", "text" to "x"))
        assertNull(action("create_reminder", "text" to "x", "at" to "2026-11-29T18:00:00+05:30", "repeat" to "daily"))
    }

    @Test
    fun everyToolOfVersionOneCanNowBeRun() {
        for (tool in listOf(
            "set_timer", "set_alarm", "open_app", "open_navigation", "create_calendar_event", "create_note",
            "create_reminder", "call_contact", "send_sms", "whatsapp_message",
        )) {
            assertEquals(tool, true, canEverRun(tool))
        }
        assertEquals(false, canEverRun("make_payment"))
    }

    @Test
    fun anAppIsMatchedByItsNameWithoutGuessing() {
        val apps = listOf("WhatsApp", "WhatsApp Business", "Maps", "Google Maps Go", "Clock", "YouTube Music", "YouTube")

        assertEquals(AppMatch.One("WhatsApp"), matchApp("whatsapp", apps))
        assertEquals(AppMatch.One("YouTube"), matchApp("You Tube", apps))
        assertEquals(AppMatch.One("Clock"), matchApp("clo", apps))
        assertEquals(AppMatch.Several, matchApp("whats", apps))
        assertEquals(AppMatch.Several, matchApp("google maps", apps + "Google Maps Lite"))
        assertEquals(AppMatch.None, matchApp("Instagram", apps))
        assertEquals(AppMatch.None, matchApp("  .. ", apps))
    }

    @Test
    fun appNamesInOtherScriptsMatchToo() {
        assertEquals(AppMatch.One("घड़ी"), matchApp("घड़ी", listOf("घड़ी", "कैमरा")))
    }
}
