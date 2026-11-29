package com.projectx.pa.actions

import com.projectx.pa.chat.Suggestion
import com.projectx.pa.contacts.Contact
import com.projectx.pa.contacts.Lookup

/** What to say aloud about a suggestion that came from a spoken request. */
sealed interface Ask {
    /** Read it back and listen for a yes. @param contact who it is for, if it is for someone. */
    data class Confirm(val action: PhoneAction, val contact: Contact?) : Ask

    /** More than one person or number fits: they are chosen on the screen. */
    data object Several : Ask

    data class Nobody(val name: String) : Ask

    data object NeedsContacts : Ask
}

/** The first suggestion that waits for a yes, or null if none does. */
fun firstToAsk(suggestions: List<Suggestion>, nowMs: Long): Int? = suggestions
    .indexOfFirst { !runsAtOnce(it.tool) && cardState(it, live = true, nowMs) == CardState.Ask }
    .takeIf { it >= 0 }

/** A call or message is confirmed only once exactly one number is known (docs/01-PRD.md FR-17). */
fun askFor(action: PhoneAction, lookup: Lookup?): Ask {
    if (action !is PhoneAction.ToContact) return Ask.Confirm(action, null)
    if (lookup !is Lookup.Found) return Ask.NeedsContacts
    return when (lookup.contacts.size) {
        0 -> Ask.Nobody(action.name)
        1 -> Ask.Confirm(action, lookup.contacts.single())
        else -> Ask.Several
    }
}
