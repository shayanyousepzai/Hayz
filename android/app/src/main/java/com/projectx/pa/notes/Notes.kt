package com.projectx.pa.notes

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The longest a note may be, the same as the server allows. */
const val MAX_NOTE_CHARS = 2_000

/** @param updatedAt when it was written or last changed, in milliseconds since 1970. */
data class Note(val id: Long, val text: String, val updatedAt: Long)

/** Where notes are kept: on the phone only. */
interface NoteStore {
    /** Every note, the one last changed first. */
    suspend fun all(): List<Note>

    suspend fun insert(text: String, at: Long)
    suspend fun update(id: Long, text: String, at: Long)

    /** Removes one note for good. */
    suspend fun delete(id: Long)

    /** Removes every note for good. */
    suspend fun deleteAll()
}

/** What notes could not do. */
enum class NoteProblem { UNREADABLE, NOT_SAVED, NOT_DELETED }

/** @param notes null until they have been read. */
data class NotesState(val notes: List<Note>? = null, val problem: NoteProblem? = null)

/**
 * Writing, changing and deleting notes. Plain Kotlin so it is tested on the computer. All calls come
 * from one thread, the screen's, and reach storage one at a time. Each returns false if nothing was
 * done.
 */
class Notes(
    private val store: NoteStore,
    private val clock: () -> Long,
    private val onChange: (NotesState) -> Unit,
) {
    var state = NotesState()
        private set(value) {
            field = value
            onChange(value)
        }

    private val storage = Mutex()

    suspend fun refresh() = storage.withLock { read(problem = null) }

    suspend fun add(text: String): Boolean {
        val words = usable(text) ?: return false
        return change(NoteProblem.NOT_SAVED) { store.insert(words, clock()) }
    }

    suspend fun edit(id: Long, text: String): Boolean {
        val words = usable(text) ?: return false
        return change(NoteProblem.NOT_SAVED) { store.update(id, words, clock()) }
    }

    suspend fun delete(id: Long): Boolean = change(NoteProblem.NOT_DELETED) { store.delete(id) }

    suspend fun deleteAll(): Boolean = change(NoteProblem.NOT_DELETED) { store.deleteAll() }

    private fun usable(text: String): String? =
        text.trim().takeIf { it.isNotEmpty() && fitsInANote(it) }

    private suspend fun change(failure: NoteProblem, call: suspend () -> Unit): Boolean = storage.withLock {
        val done = attempt { call() } != null
        read(problem = if (done) null else failure)
        done
    }

    private suspend fun read(problem: NoteProblem?) {
        val found = attempt { store.all() }
        state = if (found != null) {
            NotesState(found, problem)
        } else {
            state.copy(problem = problem ?: NoteProblem.UNREADABLE)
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

fun fitsInANote(text: String): Boolean = text.trim().let { it.codePointCount(0, it.length) <= MAX_NOTE_CHARS }
