package com.projectx.pa.notes

import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotesTest {

    private class MemoryStore : NoteStore {
        val saved = linkedMapOf<Long, Note>()
        var broken = false
        private var next = 0L

        private fun check() {
            if (broken) throw IOException("disk")
        }

        override suspend fun all(): List<Note> {
            check()
            return saved.values.sortedByDescending { it.updatedAt }
        }

        override suspend fun insert(text: String, at: Long) {
            check()
            val id = ++next
            saved[id] = Note(id, text, at)
        }

        override suspend fun update(id: Long, text: String, at: Long) {
            check()
            if (id in saved) saved[id] = Note(id, text, at)
        }

        override suspend fun delete(id: Long) {
            check()
            saved.remove(id)
        }

        override suspend fun deleteAll() {
            check()
            saved.clear()
        }
    }

    private val store = MemoryStore()
    private var time = 100L
    private val seen = mutableListOf<NotesState>()
    private val notes = Notes(store, clock = { time++ }, onChange = { seen += it })

    private fun texts() = notes.state.notes?.map { it.text }

    @Test
    fun notesAreUnknownUntilRead() = runBlocking {
        assertNull(notes.state.notes)

        notes.refresh()

        assertEquals(emptyList<String>(), texts())
        assertEquals(notes.state, seen.last())
    }

    @Test
    fun aNoteIsKeptWithoutSpacesAroundItAndListedNewestFirst() = runBlocking {
        assertTrue(notes.add("  buy milk \n"))
        assertTrue(notes.add("call the bank"))

        assertEquals(listOf("call the bank", "buy milk"), texts())
    }

    @Test
    fun anEmptyOrOverlongNoteIsRefused() = runBlocking {
        assertFalse(notes.add("   "))
        assertFalse(notes.add("a".repeat(MAX_NOTE_CHARS + 1)))

        assertTrue(store.saved.isEmpty())
        assertTrue(notes.add("a".repeat(MAX_NOTE_CHARS)))
    }

    @Test
    fun anEditedNoteChangesAndMovesToTheTop() = runBlocking {
        notes.add("first")
        notes.add("second")

        assertTrue(notes.edit(1, "first, changed"))
        assertFalse(notes.edit(1, "  "))

        assertEquals(listOf("first, changed", "second"), texts())
    }

    @Test
    fun oneNoteOrAllCanBeDeleted() = runBlocking {
        notes.add("one")
        notes.add("two")
        notes.add("three")

        assertTrue(notes.delete(2))
        assertEquals(listOf("three", "one"), texts())

        assertTrue(notes.deleteAll())
        assertEquals(emptyList<String>(), texts())
    }

    @Test
    fun troubleWithStorageIsReportedAndNothingIsPretended() = runBlocking {
        notes.add("kept")
        store.broken = true

        assertFalse(notes.add("lost"))
        assertEquals(NoteProblem.NOT_SAVED, notes.state.problem)
        assertFalse(notes.edit(1, "lost"))
        assertFalse(notes.delete(1))
        assertEquals(NoteProblem.NOT_DELETED, notes.state.problem)
        assertFalse(notes.deleteAll())
        notes.refresh()
        assertEquals(NoteProblem.UNREADABLE, notes.state.problem)

        store.broken = false
        notes.refresh()
        assertNull(notes.state.problem)
        assertEquals(listOf("kept"), texts())
    }
}
