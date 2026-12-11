package com.projectx.pa.ui.chat

import android.content.res.Resources
import com.projectx.pa.R
import com.projectx.pa.actions.Ask
import com.projectx.pa.actions.PhoneAction
import com.projectx.pa.chat.Suggestion
import com.projectx.pa.chat.detailsOf
import com.projectx.pa.contacts.numberEnding

/**
 * What is said aloud about a suggestion. A question reads back everything that would happen: for a
 * call or message the name, the end of the number and the whole message (D-034).
 */
fun spokenText(ask: Ask, suggestion: Suggestion, resources: Resources): String = when (ask) {
    Ask.Several -> resources.getString(R.string.say_several)
    Ask.NeedsContacts -> resources.getString(R.string.say_needs_contacts)
    is Ask.Nobody -> resources.getString(R.string.say_nobody, ask.name)
    is Ask.Confirm -> {
        val action = ask.action
        val contact = ask.contact
        if (action is PhoneAction.ToContact && contact != null) {
            // Read one by one, "4 2", so it is not heard as "forty-two".
            val ending = numberEnding(contact.number).toList().joinToString(" ")
            when (action) {
                is PhoneAction.Call -> resources.getString(R.string.say_call, contact.name, ending)
                is PhoneAction.TextMessage ->
                    resources.getString(R.string.say_text, contact.name, ending, action.body)
                is PhoneAction.WhatsApp ->
                    resources.getString(R.string.say_whatsapp, contact.name, ending, action.body)
            }
        } else {
            val details = detailsOf(suggestion).joinToString(", ") { words(it, resources) }
            val kind = resources.getString(
                when (action) {
                    is PhoneAction.Timer -> R.string.tool_set_timer
                    is PhoneAction.Alarm -> R.string.tool_set_alarm
                    is PhoneAction.Note -> R.string.tool_create_note
                    is PhoneAction.Reminder -> R.string.tool_create_reminder
                    is PhoneAction.CalendarEvent -> R.string.tool_create_calendar_event
                    is PhoneAction.Directions -> R.string.tool_open_navigation
                    else -> R.string.tool_open_app
                },
            )
            resources.getString(R.string.say_confirm, kind, details)
        }
    }
}
