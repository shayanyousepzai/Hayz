package com.projectx.pa.memory

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeMemoryStore : MemoryStore {
    val rows = mutableListOf<Memory>()
    var broken = false
    private var next = 1L

    private fun check() {
        if (broken) throw IllegalStateException("storage broken")
    }

    override suspend fun all() = rows.also { check() }.sortedByDescending { it.updatedAt }
    override suspend fun insert(text: String, at: Long): Long {
        check()
        rows += Memory(next, text, at, at)
        return next++
    }
    override suspend fun update(id: Long, text: String, at: Long) {
        check()
        rows.replaceAll { if (it.id == id) it.copy(text = text, updatedAt = at) else it }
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

class MemoriesTest {
    private var now = 100L
    private val store = FakeMemoryStore()
    private val memories = Memories(store, clock = { now })

    @Test
    fun aMemoryIsSavedWithoutSurroundingSpaces() = runBlocking {
        assertEquals(1L, memories.add("  I parked on level 3  "))
        assertEquals("I parked on level 3", store.rows.single().text)
        assertEquals(1, memories.state.memories?.size)
    }

    @Test
    fun emptyOrTooLongMemoriesAreRefused() = runBlocking {
        assertNull(memories.add("  "))
        assertNull(memories.add("x".repeat(MAX_MEMORY_CHARS + 1)))
        assertTrue(store.rows.isEmpty())
    }

    @Test
    fun editingChangesTheWordsAndTheTime() = runBlocking {
        val id = memories.add("parked on level 3")!!
        now = 200

        assertTrue(memories.edit(id, "parked on level 4"))
        assertEquals(Memory(id, "parked on level 4", 100, 200), store.rows.single())
        assertFalse(memories.edit(id, ""))
    }

    @Test
    fun deletingOneOrAll() = runBlocking {
        val first = memories.add("one")!!
        memories.add("two")

        assertTrue(memories.delete(first))
        assertEquals(listOf("two"), store.rows.map { it.text })
        assertTrue(memories.deleteAll())
        assertTrue(store.rows.isEmpty())
    }

    @Test
    fun brokenStorageIsReported() = runBlocking {
        store.broken = true
        assertNull(memories.add("one"))
        assertEquals(MemoryProblem.NOT_SAVED, memories.state.problem)
        assertFalse(memories.delete(1))
        assertEquals(MemoryProblem.NOT_DELETED, memories.state.problem)
        assertNull(memories.about("one"))
    }

    @Test
    fun findingMemoriesAboutSomething() = runBlocking {
        memories.add("I parked on level 3")
        memories.add("Wifi password is on the fridge")
        memories.add("Ali's birthday is 3 May")

        assertEquals(listOf("I parked on level 3"), memories.about("parking")?.map { it.text })
        assertEquals(listOf("Ali's birthday is 3 May"), memories.about("Ali birthday")?.map { it.text })
        assertEquals(emptyList<Memory>(), memories.about("the"))
        assertEquals(emptyList<Memory>(), memories.about("pizza"))
    }

    @Test
    fun passwordsAndCardNumbersLookSecret() {
        assertTrue(looksSecret("my bank password is hunter2"))
        assertTrue(looksSecret("ATM PIN 4821"))
        assertTrue(looksSecret("card 4111 1111 1111 1111"))
        assertTrue(looksSecret("4111-1111-1111-1111"))
    }

    @Test
    fun ordinaryThingsDoNotLookSecret() {
        assertFalse(looksSecret("I parked on level 3"))
        assertFalse(looksSecret("Ali's number is +91 98765 43210"))
        // 16 digits, but not a card number.
        assertFalse(looksSecret("order 1234 5678 9012 3456"))
        assertFalse(looksSecret("spinach is in the fridge"))
    }
}
