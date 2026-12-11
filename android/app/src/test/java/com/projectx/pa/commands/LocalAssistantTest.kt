package com.projectx.pa.commands

import com.projectx.pa.actions.ActionStatus
import com.projectx.pa.actions.PhoneAction
import com.projectx.pa.memory.Memory
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FakePhone : PhoneSide {
    val ran = mutableListOf<PhoneAction>()
    var status = ActionStatus.DONE
    val notes = mutableListOf<String>()
    val reminders = mutableListOf<Pair<String, Long>>()
    val memories = mutableListOf<String>()
    var saving = true
    var notifications = true
    var exact = true
    var found: List<FoundItem>? = emptyList()

    override suspend fun run(action: PhoneAction): ActionStatus {
        ran += action
        return status
    }
    override suspend fun addNote(text: String) = if (saving) { notes += text; notes.size.toLong() } else null
    override suspend fun addReminder(text: String, at: Long) =
        if (saving) { reminders += text to at; reminders.size.toLong() } else null
    override suspend fun addMemory(text: String) = if (saving) { memories += text; memories.size.toLong() } else null
    override suspend fun memoriesAbout(topic: String) =
        memories.withIndex().filter { it.value.contains(topic) }.map { Memory(it.index + 1L, it.value, 0, 0) }
    override suspend fun find(words: String, kind: ItemKind?, all: Boolean) = found
    override fun notificationsAllowed() = notifications
    override fun exactTimingAllowed() = exact
}

class LocalAssistantTest {
    private val now = ZonedDateTime.of(2026, 12, 4, 14, 5, 0, 0, ZoneId.of("Asia/Kolkata"))
    private val phone = FakePhone()

    private fun h(command: LocalCommand) = runBlocking { handle(command, now, phone) }

    @Test
    fun timeAndDate() {
        assertEquals("It’s 2:05 PM.", h(LocalCommand.TellTime).text)
        assertEquals("It’s Friday, 4 December 2026.", h(LocalCommand.TellDate).text)
    }

    @Test
    fun alarmsAndTimersGoToTheClockApp() {
        assertEquals("Alarm for 6:30 AM. Check the clock app that opened.", h(LocalCommand.Alarm(6, 30)).text)
        assertEquals("Timer for 1 hour 30 minutes. Check the clock app that opened.", h(LocalCommand.Timer(5_400)).text)
        assertEquals(listOf(PhoneAction.Alarm(6, 30, null), PhoneAction.Timer(5_400, null)), phone.ran)

        phone.status = ActionStatus.NO_APP
        assertEquals("No clock app on this phone could take it.", h(LocalCommand.Timer(60)).text)
    }

    @Test
    fun openingAnApp() {
        assertEquals("Opening YouTube.", h(LocalCommand.OpenApp("YouTube")).text)
        phone.status = ActionStatus.NOT_FOUND
        assertEquals("No app called Snapdeal was found.", h(LocalCommand.OpenApp("Snapdeal")).text)
    }

    @Test
    fun aNoteIsSavedWithUndo() {
        val reply = h(LocalCommand.Note("buy milk"))
        assertEquals("Saved in your notes.", reply.text)
        assertEquals(Undo(ItemKind.NOTE, 1), reply.undo)
        assertEquals(listOf("buy milk"), phone.notes)
    }

    @Test
    fun aNoteThatCannotBeSavedSaysSo() {
        phone.saving = false
        val reply = h(LocalCommand.Note("buy milk"))
        assertNull(reply.undo)
        assertEquals("That note couldn’t be saved. Try again.", reply.text)
    }

    @Test
    fun aReminderSaysWhenAndCanBeUndone() {
        val at = ZonedDateTime.of(2026, 12, 5, 9, 0, 0, 0, now.zone)
        val reply = h(LocalCommand.Remind("call Mum", Moment(at, tomorrow = true)))

        assertEquals("Reminder set for 9:00 AM tomorrow: call Mum.", reply.text)
        assertEquals(Undo(ItemKind.REMINDER, 1), reply.undo)
        assertEquals(listOf("call Mum" to at.toInstant().toEpochMilli()), phone.reminders)
    }

    @Test
    fun aReminderWarnsWhenItCannotAlertOnTime() {
        phone.notifications = false
        phone.exact = false
        val at = now.plusHours(1)
        val text = h(LocalCommand.Remind("stretch", Moment(at, false))).text

        assertTrue(text.startsWith("Reminder set for 3:05 PM today: stretch."))
        assertTrue(text.contains("you won’t be alerted"))
        assertTrue(text.contains("a few minutes late"))
    }

    @Test
    fun aTooLongReminderIsRefused() {
        val reply = h(LocalCommand.Remind("x".repeat(201), Moment(now.plusHours(1), false)))
        assertTrue(reply.text.contains("too long"))
        assertTrue(phone.reminders.isEmpty())
    }

    @Test
    fun rememberingSavesOnThePhone() {
        val reply = h(LocalCommand.Remember("I parked on level 3"))
        assertEquals(listOf("I parked on level 3"), phone.memories)
        assertEquals(Undo(ItemKind.MEMORY, 1), reply.undo)
        assertTrue(reply.text.contains("never sent to the AI"))
    }

    @Test
    fun aPasswordIsNotRememberedByCommand() {
        val reply = h(LocalCommand.Remember("my wifi password is hunter2"))
        assertTrue(phone.memories.isEmpty())
        assertNull(reply.undo)
        assertTrue(reply.text.contains("password or card number"))
    }

    @Test
    fun recallingListsWhatWasSaved() {
        phone.memories += "parked on level 3"
        assertEquals("You asked me to remember:\n• parked on level 3", h(LocalCommand.Recall("parked")).text)
        assertEquals("Nothing saved about pizza.", h(LocalCommand.Recall("pizza")).text)
    }

    @Test
    fun deletingAsksFirst() {
        phone.found = listOf(
            FoundItem(ItemKind.NOTE, 4, "buy milk"),
            FoundItem(ItemKind.REMINDER, 7, "get milk", at = now.plusHours(2).toInstant().toEpochMilli()),
        )
        val reply = h(LocalCommand.Delete("milk", null))

        assertEquals(phone.found, reply.toDelete)
        assertEquals(
            "Delete these 2? It can’t be undone.\n• Note: buy milk\n• Reminder: get milk (4:05 PM today)",
            reply.text,
        )
    }

    @Test
    fun deletingWithNoMatchDeletesNothing() {
        val reply = h(LocalCommand.Delete("milk", ItemKind.NOTE))
        assertTrue(reply.toDelete.isEmpty())
        assertEquals("No notes match “milk”.", reply.text)
    }

    @Test
    fun deleteAllDataOpensProfileInstead() {
        val reply = h(LocalCommand.DeleteEverything)
        assertEquals(LocalScreen.SETTINGS, reply.open)
        assertTrue(reply.toDelete.isEmpty())
    }

    @Test
    fun showingOpensTheScreen() {
        assertEquals(LocalScreen.NOTES, h(LocalCommand.ShowNotes).open)
        assertEquals(LocalScreen.REMINDERS, h(LocalCommand.ShowReminders).open)
        assertEquals(LocalScreen.MEMORY, h(LocalCommand.ShowMemories).open)
    }

    @Test
    fun callsAndMessagesStillNeedAYes() {
        val call = h(LocalCommand.Call("Ali"))
        assertEquals("call_contact", call.suggestion?.tool)
        assertEquals(ActionStatus.WAITING, call.suggestion?.status)
        assertEquals(mapOf("name" to "Ali", "body" to "late"), h(LocalCommand.Text("Ali", "late")).suggestion?.args)
        assertEquals("whatsapp_message", h(LocalCommand.WhatsApp("Sara", "hi")).suggestion?.tool)
        assertTrue(phone.ran.isEmpty())
    }

    @Test
    fun questionsKeepWhatTheyWaitFor() {
        val pending = Pending.ReminderAmPm("call Mum", TimeWords.Ambiguous(6, 0, Day.ANY))
        val reply = h(LocalCommand.Ask(pending))
        assertEquals("Is that 6 am or 6 pm?", reply.text)
        assertEquals(pending, reply.pending)
    }

    @Test
    fun followUpWords() {
        assertEquals("Undone. The note is gone.", undoneText(ItemKind.NOTE, true))
        assertTrue(undoneText(ItemKind.MEMORY, false).contains("couldn’t"))
        assertEquals("Deleted all 3.", deletedText(3, 0))
        assertEquals("Kept. Nothing was deleted.", deletedText(0, 0))
    }
}
