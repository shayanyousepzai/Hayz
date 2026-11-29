package com.projectx.pa.actions

import com.projectx.pa.chat.Suggestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardStateTest {

    private val timer = Suggestion("set_timer", mapOf("seconds" to "60"))

    @Test
    fun aFreshGoodSuggestionAsks() {
        assertEquals(CardState.Ask, cardState(timer, live = true, nowMs = 0))
    }

    @Test
    fun aSuggestionFromBeforeTheAppRestartedHasExpired() {
        assertEquals(CardState.Expired, cardState(timer, live = false, nowMs = 0))
    }

    @Test
    fun anAnsweredSuggestionShowsWhatHappenedEvenAfterARestart() {
        val done = timer.copy(status = ActionStatus.DONE)

        assertEquals(CardState.Answered(ActionStatus.DONE), cardState(done, live = false, nowMs = 0))
    }

    @Test
    fun somethingNotBuiltYetSaysSo() {
        val reminder = Suggestion("create_reminder", mapOf("text" to "x", "at" to "2026-12-01T10:00:00+05:30"))

        assertEquals(CardState.NotBuilt, cardState(reminder, live = true, nowMs = 0))
    }

    @Test
    fun detailsThatCannotBeUsedAreNotOffered() {
        val bad = Suggestion("set_timer", mapOf("seconds" to "0"))

        assertEquals(CardState.Unusable, cardState(bad, live = true, nowMs = 0))
    }

    @Test
    fun onlyOpeningAnAppOrTheMapRunsWithoutAsking() {
        assertTrue(runsAtOnce("open_app"))
        assertTrue(runsAtOnce("open_navigation"))
        for (tool in listOf(
            "set_timer", "set_alarm", "create_calendar_event", "create_note", "create_reminder",
            "call_contact", "send_sms", "whatsapp_message",
        )) {
            assertFalse(tool, runsAtOnce(tool))
        }
    }
}
