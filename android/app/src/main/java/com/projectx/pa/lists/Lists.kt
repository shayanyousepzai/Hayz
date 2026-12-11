package com.projectx.pa.lists

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// Lists you add to by voice or on the Lists screen, such as "shopping" or "to-do". They are kept on
// the phone only and are never sent to the AI.

/** The longest one item may be. */
const val MAX_LIST_ITEM_CHARS = 200

/** The longest a list's name may be. */
const val MAX_LIST_NAME_CHARS = 40

/** The list used when none is named ("add milk to my list"). */
const val DEFAULT_LIST = "to-do"

/** One thing on a list. [done] once it has been ticked off; it stays until done items are cleared. */
data class ListItem(
    val id: Long,
    val list: String,
    val text: String,
    val done: Boolean,
    val createdAt: Long,
)

/** Where list items are kept: on the phone only. */
interface ListStore {
    /** Every item, list by list, oldest first. */
    suspend fun all(): List<ListItem>

    suspend fun insert(list: String, text: String, createdAt: Long): Long
    suspend fun setDone(id: Long, done: Boolean)
    suspend fun delete(id: Long)

    /** Removes the ticked-off items of one list. */
    suspend fun deleteDone(list: String)

    /** Removes one whole list. */
    suspend fun deleteList(list: String)
    suspend fun deleteAll()
}

enum class ListProblem { UNREADABLE, NOT_SAVED, NOT_DELETED }

/** @param items null until they have been read. */
data class ListsState(val items: List<ListItem>? = null, val problem: ListProblem? = null) {
    /** The names of the lists, in the order they were started. */
    val names: List<String> get() = items.orEmpty().map { it.list }.distinct()

    fun itemsOf(list: String): List<ListItem> = items.orEmpty().filter { it.list == list }
}

/** Lists, plain Kotlin so it is tested on the computer. Storage calls happen one at a time. */
class Lists(
    private val store: ListStore,
    private val clock: () -> Long,
    private val onChange: (ListsState) -> Unit = {},
) {
    var state = ListsState()
        private set(value) {
            field = value
            onChange(value)
        }

    private val storage = Mutex()

    suspend fun refresh() = storage.withLock { read(null) }

    /** Adds items to a list and returns their numbers, or null if nothing could be added. */
    suspend fun add(list: String, texts: List<String>): List<Long>? {
        val name = usableListName(list) ?: return null
        val words = texts.mapNotNull(::usableListItem)
        if (words.isEmpty()) return null
        return storage.withLock {
            val ids = words.mapNotNull { text -> attempt { store.insert(name, text, clock()) } }
            read(if (ids.size < words.size) ListProblem.NOT_SAVED else null)
            ids.ifEmpty { null }
        }
    }

    /** Ticks an item off, or back on. */
    suspend fun setDone(id: Long, done: Boolean): Boolean = change { store.setDone(id, done) }

    suspend fun delete(id: Long): Boolean = change { store.delete(id) }

    suspend fun clearDone(list: String): Boolean = change { store.deleteDone(list) }

    suspend fun deleteList(list: String): Boolean = change { store.deleteList(list) }

    suspend fun deleteAll(): Boolean = change { store.deleteAll() }

    private suspend fun change(call: suspend () -> Unit): Boolean = storage.withLock {
        val done = attempt { call() } != null
        read(if (done) null else ListProblem.NOT_DELETED)
        done
    }

    private suspend fun read(problem: ListProblem?) {
        val found = attempt { store.all() }
        state = if (found != null) ListsState(found, problem) else state.copy(problem = problem ?: ListProblem.UNREADABLE)
    }

    private suspend fun <T> attempt(call: suspend () -> T): T? = try {
        call()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}

/** An item's words, or null if empty or too long. */
fun usableListItem(text: String): String? =
    text.trim(' ', '.', ',').takeIf { it.isNotEmpty() && it.codePointCount(0, it.length) <= MAX_LIST_ITEM_CHARS }

/**
 * A list's name as it is kept: lower case, without "list" at the end, with "todo" and "to do" as
 * "to-do". Null if it is empty or too long.
 */
fun usableListName(name: String): String? {
    val clean = name.trim().lowercase()
        .removeSuffix(" list").trim()
        .replace(Regex("""\s+"""), " ")
        .let { if (it == "todo" || it == "to do" || it == "to-do" || it == "todos") DEFAULT_LIST else it }
    return clean.takeIf { it.isNotEmpty() && it.length <= MAX_LIST_NAME_CHARS }
}

/** "milk, eggs and bread" as three items. */
fun splitItems(words: String): List<String> =
    words.split(Regex("""\s*,\s*(?:and\s+)?|\s+and\s+|\s*&\s*"""))
        .map { it.trim(' ', '.') }
        .filter { it.isNotEmpty() }

/** Items that match [words], for ticking off: the exact one first, otherwise those containing them. */
fun matchingItems(items: List<ListItem>, words: String): List<ListItem> {
    val wanted = words.trim().lowercase()
    if (wanted.isEmpty()) return emptyList()
    val open = items.filterNot { it.done }
    return open.filter { it.text.lowercase() == wanted }.ifEmpty { open.filter { it.text.lowercase().contains(wanted) } }
}
