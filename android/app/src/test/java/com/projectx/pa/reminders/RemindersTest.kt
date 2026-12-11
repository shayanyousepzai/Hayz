package com.projectx.pa.reminders

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeReminderStore : ReminderStore {
    val rows = mutableListOf<Reminder>()
    var broken = false
    private var next = 1L

    private fun check() {
        if (broken) throw IllegalStateException("storage broken")
    }

    override suspend fun all() = rows.also { check() }.sortedBy { it.at }
    override suspend fun find(id: Long) = rows.also { check() }.find { it.id == id }
    override suspend fun insert(text: String, at: Long, createdAt: Long, repeat: Repeat): Long {
        check()
        rows += Reminder(next, text, at, createdAt, repeat = repeat)
        return next++
    }
    override suspend fun moveTo(id: Long, at: Long) {
        check()
        rows.replaceAll { if (it.id == id) it.copy(at = at) else it }
    }
    override suspend fun markShown(id: Long, shownAt: Long) {
        check()
        rows.replaceAll { if (it.id == id) it.copy(shownAt = shownAt) else it }
    }
    override suspend fun delete(id: Long) {
        check()
        rows.removeAll { it.id == id }
    }
    override suspend fun deleteAll() {
        check()
        rows.clear()
    }
}

class FakeAlarms : ReminderAlarms {
    val set = mutableMapOf<Long, Long>()
    override fun schedule(id: Long, at: Long) {
        set[id] = at
    }
    override fun cancel(id: Long) {
        set -= id
    }
}

class RemindersTest {
    private var now = 1_000L
    private val store = FakeReminderStore()
    private val alarms = FakeAlarms()
    private val reminders = Reminders(store, alarms, clock = { now })

    @Test
    fun aNewReminderIsSavedAndScheduled() = runBlocking {
        val id = reminders.add("  call mum  ", at = 5_000)

        assertEquals(1L, id)
        assertEquals(listOf(Reminder(1, "call mum", 5_000, 1_000)), store.rows)
        assertEquals(mapOf(1L to 5_000L), alarms.set)
        assertEquals(1, reminders.state.upcoming.size)
    }

    @Test
    fun emptyTooLongOrPastRemindersAreRefused() = runBlocking {
        assertNull(reminders.add("   ", at = 5_000))
        assertNull(reminders.add("x".repeat(MAX_REMINDER_CHARS + 1), at = 5_000))
        assertNull(reminders.add("too late", at = 1_000))
        assertTrue(store.rows.isEmpty())
        assertTrue(alarms.set.isEmpty())
    }

    @Test
    fun exactly200CharactersFit() = runBlocking {
        assertEquals(1L, reminders.add("x".repeat(MAX_REMINDER_CHARS), at = 5_000))
    }

    @Test
    fun brokenStorageSchedulesNothingAndSaysSo() = runBlocking {
        store.broken = true

        assertNull(reminders.add("call mum", at = 5_000))
        assertTrue(alarms.set.isEmpty())
        assertEquals(ReminderProblem.NOT_SAVED, reminders.state.problem)
    }

    @Test
    fun cancellingRemovesTheAlarmAndTheReminder() = runBlocking {
        val id = reminders.add("call mum", at = 5_000)!!

        assertTrue(reminders.delete(id))
        assertTrue(alarms.set.isEmpty())
        assertTrue(store.rows.isEmpty())
    }

    @Test
    fun deleteAllCancelsEveryUpcomingAlarm() = runBlocking {
        reminders.add("one", at = 5_000)
        reminders.add("two", at = 6_000)

        assertTrue(reminders.deleteAll())
        assertTrue(alarms.set.isEmpty())
        assertTrue(store.rows.isEmpty())
    }

    @Test
    fun aDueReminderIsShownOnce() = runBlocking {
        val id = reminders.add("call mum", at = 5_000)!!
        now = 5_000

        assertEquals("call mum", reminders.due(id)?.text)
        assertNull(reminders.due(id))
        assertEquals(5_000L, store.rows.single().shownAt)
        assertEquals(1, reminders.state.past.size)
        assertTrue(reminders.state.upcoming.isEmpty())
    }

    @Test
    fun aCancelledReminderIsNotShownWhenItsAlarmArrivesAnyway() = runBlocking {
        val id = reminders.add("call mum", at = 5_000)!!
        reminders.delete(id)

        assertNull(reminders.due(id))
    }

    @Test
    fun afterARestartUpcomingRemindersAreScheduledAgainAndMissedOnesShown() = runBlocking {
        reminders.add("missed", at = 2_000)
        reminders.add("later", at = 9_000)
        alarms.set.clear() // the phone forgets alarms when it restarts
        now = 3_000

        val missed = reminders.restore()

        assertEquals(listOf("missed"), missed.map { it.text })
        assertEquals(mapOf(2L to 9_000L), alarms.set)
        assertEquals(3_000L, store.rows.first { it.text == "missed" }.shownAt)
        // Restoring again shows nothing twice.
        assertTrue(reminders.restore().isEmpty())
    }

    @Test
    fun pastRemindersAreNotScheduledAgain() = runBlocking {
        val id = reminders.add("done", at = 2_000)!!
        now = 2_000
        reminders.due(id)
        alarms.set.clear()

        reminders.restore()
        assertTrue(alarms.set.isEmpty())
    }

    @Test
    fun unreadableStorageIsReported() = runBlocking {
        store.broken = true
        reminders.refresh()
        assertEquals(ReminderProblem.UNREADABLE, reminders.state.problem)
    }
}
