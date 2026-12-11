package com.projectx.pa.reminders

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The longest a reminder may be, the same as the server allows (docs/03-AI-AND-MEMORY.md §3). */
const val MAX_REMINDER_CHARS = 200

/**
 * One reminder.
 *
 * @param at when it goes off, in milliseconds since 1970.
 * @param shownAt when its notification was shown, or null while it is still to come.
 */
data class Reminder(val id: Long, val text: String, val at: Long, val createdAt: Long, val shownAt: Long? = null) {
    val upcoming: Boolean get() = shownAt == null
}

/** Where reminders are kept: on the phone only. */
interface ReminderStore {
    /** Every reminder, the soonest first. */
    suspend fun all(): List<Reminder>

    suspend fun find(id: Long): Reminder?

    /** Saves a new reminder and returns its number. */
    suspend fun insert(text: String, at: Long, createdAt: Long): Long

    suspend fun markShown(id: Long, shownAt: Long)

    /** Removes one reminder for good. */
    suspend fun delete(id: Long)

    /** Removes every reminder for good. */
    suspend fun deleteAll()
}

/** Asks the phone to wake the app when a reminder is due. */
interface ReminderAlarms {
    fun schedule(id: Long, at: Long)
    fun cancel(id: Long)
}

/** What reminders could not do. */
enum class ReminderProblem { UNREADABLE, NOT_SAVED, NOT_DELETED }

/** @param reminders null until they have been read. */
data class RemindersState(val reminders: List<Reminder>? = null, val problem: ReminderProblem? = null) {
    val upcoming: List<Reminder> get() = reminders.orEmpty().filter { it.upcoming }

    /** Shown ones, the latest first. */
    val past: List<Reminder> get() = reminders.orEmpty().filterNot { it.upcoming }.sortedByDescending { it.at }
}

/**
 * Making, cancelling and firing reminders (docs/02-FEATURES.md F-07). Plain Kotlin so it is tested on
 * the computer. Storage calls happen one at a time. A reminder is saved first and then scheduled, so
 * one that the phone forgets to wake (after a restart) can always be scheduled again from storage.
 */
class Reminders(
    private val store: ReminderStore,
    private val alarms: ReminderAlarms,
    private val clock: () -> Long,
    private val onChange: (RemindersState) -> Unit = {},
) {
    var state = RemindersState()
        private set(value) {
            field = value
            onChange(value)
        }

    private val storage = Mutex()

    suspend fun refresh() = storage.withLock { read(problem = null) }

    /**
     * Saves a reminder and schedules it. Returns its number, or null if the words are empty or too
     * long, the time has passed, or it could not be saved.
     */
    suspend fun add(text: String, at: Long): Long? {
        val words = usableReminder(text) ?: return null
        if (at <= clock()) return null
        return storage.withLock {
            val id = attempt { store.insert(words, at, clock()) }
            if (id != null) attempt { alarms.schedule(id, at) }
            read(problem = if (id == null) ReminderProblem.NOT_SAVED else null)
            id
        }
    }

    /** Cancels an upcoming reminder, or removes a past one, for good. */
    suspend fun delete(id: Long): Boolean = storage.withLock {
        attempt { alarms.cancel(id) }
        val done = attempt { store.delete(id) } != null
        read(problem = if (done) null else ReminderProblem.NOT_DELETED)
        done
    }

    /** Removes every reminder and cancels those still to come. */
    suspend fun deleteAll(): Boolean = storage.withLock {
        attempt { store.all() }?.filter { it.upcoming }?.forEach { attempt { alarms.cancel(it.id) } }
        val done = attempt { store.deleteAll() } != null
        read(problem = if (done) null else ReminderProblem.NOT_DELETED)
        done
    }

    /**
     * The phone woke the app for a reminder. Returns it to be shown, or null if it was cancelled or
     * already shown. It is marked as shown, so it is never shown twice.
     */
    suspend fun due(id: Long): Reminder? = storage.withLock {
        val reminder = attempt { store.find(id) }?.takeIf { it.upcoming } ?: return@withLock null
        attempt { store.markShown(id, clock()) }
        read(problem = null)
        reminder
    }

    /**
     * After the phone restarts, or the time or time zone changes, every reminder still to come is
     * scheduled again. Returns the ones whose time passed while the phone could not wake the app, to
     * be shown now (a late alert is better than none).
     */
    suspend fun restore(): List<Reminder> = storage.withLock {
        val now = clock()
        val upcoming = attempt { store.all() }?.filter { it.upcoming }.orEmpty()
        val missed = upcoming.filter { it.at <= now }
        for (reminder in upcoming - missed.toSet()) attempt { alarms.schedule(reminder.id, reminder.at) }
        for (reminder in missed) attempt { store.markShown(reminder.id, now) }
        read(problem = null)
        missed
    }

    private suspend fun read(problem: ReminderProblem?) {
        val found = attempt { store.all() }
        state = if (found != null) {
            RemindersState(found, problem)
        } else {
            state.copy(problem = problem ?: ReminderProblem.UNREADABLE)
        }
    }

    /** Runs a storage call. Null if it failed: trouble with storage must never stop the app. */
    private suspend fun <T> attempt(call: suspend () -> T): T? = try {
        call()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}

/** The words of a reminder without surrounding spaces, or null if they are empty or too long. */
fun usableReminder(text: String): String? =
    text.trim().takeIf { it.isNotEmpty() && it.codePointCount(0, it.length) <= MAX_REMINDER_CHARS }
