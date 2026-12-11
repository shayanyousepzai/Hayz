package com.projectx.pa.lists

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private class FakeListStore : ListStore {
    val rows = mutableListOf<ListItem>()
    private var next = 1L
    override suspend fun all() = rows.toList()
    override suspend fun insert(list: String, text: String, createdAt: Long) =
        next++.also { rows += ListItem(it, list, text, false, createdAt) }
    override suspend fun setDone(id: Long, done: Boolean) {
        rows.replaceAll { if (it.id == id) it.copy(done = done) else it }
    }
    override suspend fun delete(id: Long) {
        rows.removeAll { it.id == id }
    }
    override suspend fun deleteDone(list: String) {
        rows.removeAll { it.list == list && it.done }
    }
    override suspend fun deleteList(list: String) {
        rows.removeAll { it.list == list }
    }
    override suspend fun deleteAll() = rows.clear()
}

class ListsTest {
    @Test
    fun namesAreTidied() {
        assertEquals("shopping", usableListName(" Shopping List "))
        assertEquals("to-do", usableListName("to do"))
        assertEquals("to-do", usableListName("todo"))
        assertNull(usableListName("  "))
    }

    @Test
    fun itemsAreSplit() {
        assertEquals(listOf("milk", "eggs", "bread"), splitItems("milk, eggs, and bread"))
        assertEquals(listOf("milk", "eggs"), splitItems("milk & eggs"))
    }

    @Test
    fun addTickAndClear() = runBlocking {
        val lists = Lists(FakeListStore(), clock = { 5 })
        assertEquals(listOf(1L, 2L), lists.add("Shopping", listOf("milk", "eggs")))
        assertEquals(listOf("shopping"), lists.state.names)
        lists.setDone(1, true)
        assertEquals(listOf("eggs"), matchingItems(lists.state.itemsOf("shopping"), "egg").map { it.text })
        lists.clearDone("shopping")
        assertEquals(listOf("eggs"), lists.state.itemsOf("shopping").map { it.text })
        assertNull(lists.add("shopping", listOf("  ")))
    }
}
