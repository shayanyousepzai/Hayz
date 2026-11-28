package com.projectx.pa.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatTextTest {

    @Test
    fun theWaitIsRoundedUpToAUnitPeopleUse() {
        assertEquals(Wait(1, WaitUnit.SECONDS), waitFor(1))
        assertEquals(Wait(59, WaitUnit.SECONDS), waitFor(59))
        assertEquals(Wait(1, WaitUnit.MINUTES), waitFor(60))
        assertEquals(Wait(2, WaitUnit.MINUTES), waitFor(61))
        assertEquals(Wait(1, WaitUnit.HOURS), waitFor(3600))
        assertEquals(Wait(6, WaitUnit.HOURS), waitFor(5 * 3600 + 1))
    }

    @Test
    fun theCounterAppearsOnlyNearTheLimit() {
        assertNull(counterFor("a".repeat(3499)))
        assertEquals("3,500 / 4,000", counterFor("a".repeat(3500)))
        assertEquals("4,001 / 4,000", counterFor("a".repeat(4001)))
    }

    @Test
    fun anEmojiCountsAsOneCharacterAsItDoesOnTheServer() {
        assertNull(counterFor("😀".repeat(2000)))
        assertEquals(true, fitsInOneMessage("😀".repeat(4000)))
        assertEquals(false, fitsInOneMessage("😀".repeat(4001)))
    }

    @Test
    fun spacesAroundAMessageDoNotCount() {
        assertEquals(true, fitsInOneMessage("  " + "a".repeat(4000) + "\n"))
    }

    @Test
    fun aTimerSuggestionShowsItsLengthAndName() {
        assertEquals(
            listOf(Detail.Duration(0, 5, 0), Detail.Words("Fake timer")),
            detailsOf(Suggestion("set_timer", mapOf("seconds" to "300", "label" to "Fake timer"))),
        )
        assertEquals(
            listOf(Detail.Duration(1, 1, 5)),
            detailsOf(Suggestion("set_timer", mapOf("seconds" to "3665"))),
        )
    }

    @Test
    fun anAlarmShowsAClockTime() {
        assertEquals(
            listOf(Detail.Words("06:05")),
            detailsOf(Suggestion("set_alarm", mapOf("hour" to "6", "minute" to "5"))),
        )
    }

    @Test
    fun otherSuggestionsShowEveryDetailWithReadableTimes() {
        assertEquals(
            listOf(Detail.Words("Call home"), Detail.Words("28 Nov 2026, 18:00")),
            detailsOf(Suggestion("create_reminder", mapOf("text" to "Call home", "at" to "2026-11-28T18:00:00+05:30"))),
        )
        assertEquals(
            listOf(Detail.Words("Ammi"), Detail.Words("On my way")),
            detailsOf(Suggestion("send_sms", mapOf("name" to "Ammi", "body" to "On my way"))),
        )
    }

    @Test
    fun aDetailThatCannotBeReadIsShownAsItCame() {
        assertEquals(listOf(Detail.Words("soon")), detailsOf(Suggestion("set_timer", mapOf("seconds" to "soon"))))
        assertEquals(listOf(Detail.Words("later")), detailsOf(Suggestion("create_reminder", mapOf("at" to "later"))))
    }
}
