package com.projectx.pa.actions

import com.projectx.pa.chat.Suggestion
import com.projectx.pa.contacts.Contact
import com.projectx.pa.contacts.Lookup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What is asked aloud after a spoken request. */
class AskingTest {

    private val timer = Suggestion("set_timer", mapOf("seconds" to "60"))
    private val ali = Contact("Ali Khan", "+91 98765 43210", "Mobile")
    private val call = PhoneAction.Call("Ali")

    @Test
    fun theFirstCardThatNeedsAYesIsTheOneAskedAbout() {
        val list = listOf(
            Suggestion("open_app", mapOf("name" to "Clock")),
            timer.copy(status = ActionStatus.DONE),
            Suggestion("set_timer", mapOf("seconds" to "0")),
            // Its time has passed, so it cannot be asked about.
            Suggestion("create_reminder", mapOf("text" to "x", "at" to "1970-01-01T00:00:00Z")),
            timer,
            timer,
        )

        assertEquals(4, firstToAsk(list, nowMs = 0))
        assertNull(firstToAsk(list.take(4), nowMs = 0))
    }

    @Test
    fun somethingForThisPhoneIsSimplyConfirmed() {
        val action = PhoneAction.Timer(60, null)

        assertEquals(Ask.Confirm(action, null), askFor(action, null))
    }

    @Test
    fun aCallIsConfirmedOnlyWithExactlyOneNumber() {
        assertEquals(Ask.Confirm(call, ali), askFor(call, Lookup.Found(listOf(ali))))
        assertEquals(Ask.Several, askFor(call, Lookup.Found(listOf(ali, ali.copy(number = "123456")))))
        assertEquals(Ask.Nobody("Ali"), askFor(call, Lookup.Found(emptyList())))
        assertEquals(Ask.NeedsContacts, askFor(call, Lookup.NoPermission))
        assertEquals(Ask.NeedsContacts, askFor(call, null))
    }
}
