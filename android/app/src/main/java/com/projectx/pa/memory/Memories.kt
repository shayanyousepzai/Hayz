package com.projectx.pa.memory

import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// Saved memory stays on this phone and is never sent to the AI (D-013, D-024, D-026). Only the
// Memory screen and the phone's own "remember …" command make one, never the AI
// (docs/03-AI-AND-MEMORY.md §5).

/** The longest one memory may be. */
const val MAX_MEMORY_CHARS = 1_000

/** @param updatedAt when it was saved or last changed, in milliseconds since 1970. */
data class Memory(val id: Long, val text: String, val createdAt: Long, val updatedAt: Long)

/** Where memories are kept: on the phone only. */
interface MemoryStore {
    /** Every memory, the one last changed first. */
    suspend fun all(): List<Memory>

    /** Saves a new memory and returns its number. */
    suspend fun insert(text: String, at: Long): Long

    suspend fun update(id: Long, text: String, at: Long)

    /** Removes one memory for good. */
    suspend fun delete(id: Long)

    /** Removes every memory for good. */
    suspend fun deleteAll()
}

/** What memory could not do. */
enum class MemoryProblem { UNREADABLE, NOT_SAVED, NOT_DELETED }

/** @param memories null until they have been read. */
data class MemoryState(val memories: List<Memory>? = null, val problem: MemoryProblem? = null)

/**
 * Saving, changing, finding and deleting memories. Plain Kotlin so it is tested on the computer.
 * Storage calls happen one at a time.
 */
class Memories(
    private val store: MemoryStore,
    private val clock: () -> Long,
    private val onChange: (MemoryState) -> Unit = {},
) {
    var state = MemoryState()
        private set(value) {
            field = value
            onChange(value)
        }

    private val storage = Mutex()

    suspend fun refresh() = storage.withLock { read(problem = null) }

    /** Saves a memory. Returns its number, or null if it is empty, too long or could not be saved. */
    suspend fun add(text: String): Long? {
        val words = usableMemory(text) ?: return null
        return storage.withLock {
            val id = attempt { store.insert(words, clock()) }
            read(problem = if (id == null) MemoryProblem.NOT_SAVED else null)
            id
        }
    }

    suspend fun edit(id: Long, text: String): Boolean {
        val words = usableMemory(text) ?: return false
        return change(MemoryProblem.NOT_SAVED) { store.update(id, words, clock()) }
    }

    suspend fun delete(id: Long): Boolean = change(MemoryProblem.NOT_DELETED) { store.delete(id) }

    suspend fun deleteAll(): Boolean = change(MemoryProblem.NOT_DELETED) { store.deleteAll() }

    /** The memories about [topic], read on the phone. Null if they could not be read. */
    suspend fun about(topic: String): List<Memory>? = storage.withLock {
        attempt { store.all() }?.let { matching(it, topic) }
    }

    private suspend fun change(failure: MemoryProblem, call: suspend () -> Unit): Boolean = storage.withLock {
        val done = attempt { call() } != null
        read(problem = if (done) null else failure)
        done
    }

    private suspend fun read(problem: MemoryProblem?) {
        val found = attempt { store.all() }
        state = if (found != null) {
            MemoryState(found, problem)
        } else {
            state.copy(problem = problem ?: MemoryProblem.UNREADABLE)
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

/** The words of a memory without surrounding spaces, or null if they are empty or too long. */
fun usableMemory(text: String): String? =
    text.trim().takeIf { it.isNotEmpty() && it.codePointCount(0, it.length) <= MAX_MEMORY_CHARS }

// Small words that say nothing about what a memory is about.
private val SMALL_WORDS = setOf(
    "a", "an", "the", "my", "me", "i", "is", "are", "was", "of", "to", "in", "on", "at", "for", "and",
    "or", "it", "that", "this", "about", "what", "where", "do", "you", "your", "did", "remember",
)

/** The words that carry meaning, for finding things. */
fun meaningfulWords(text: String): Set<String> = text.lowercase(Locale.ROOT)
    .split(Regex("""[^\p{L}\p{N}]+"""))
    .filter { it.isNotEmpty() && it !in SMALL_WORDS }
    .toSet()

/** True for the same word or two forms of one ("parking" and "parked" share "park"). */
private fun alike(a: String, b: String): Boolean {
    if (a == b) return true
    val common = a.commonPrefixWith(b).length
    return common >= 4 && common * 10 >= minOf(a.length, b.length) * 6
}

/**
 * The items that share a meaningful word, or a form of one, with [query]. An empty query finds
 * nothing.
 */
fun <T> matchingBy(items: List<T>, query: String, text: (T) -> String): List<T> {
    val wanted = meaningfulWords(query)
    if (wanted.isEmpty()) return emptyList()
    return items.filter { item ->
        val words = meaningfulWords(text(item))
        wanted.any { want -> words.any { alike(it, want) } }
    }
}

fun matching(memories: List<Memory>, topic: String): List<Memory> = matchingBy(memories, topic) { it.text }

private val SECRET_WORDS = Regex(
    """\b(password|passcode|passwd|pwd|pin|otp|cvv|cvc|security code|secret code|login code)\b""",
    RegexOption.IGNORE_CASE,
)

// 13 to 19 digits, maybe split by spaces or dashes: the length of a payment card number.
private val CARD_NUMBER = Regex("""(?:\d[ -]?){12,18}\d""")

/** True if the words look like a password or a card number, which is better not saved (§5). */
fun looksSecret(text: String): Boolean {
    if (SECRET_WORDS.containsMatchIn(text)) return true
    return CARD_NUMBER.findAll(text).any { match -> passesLuhn(match.value.filter { it.isDigit() }) }
}

/** The check every payment card number passes, so a long phone or order number is not mistaken for one. */
private fun passesLuhn(digits: String): Boolean {
    if (digits.length !in 13..19) return false
    var sum = 0
    for ((i, c) in digits.reversed().withIndex()) {
        var d = c - '0'
        if (i % 2 == 1) {
            d *= 2
            if (d > 9) d -= 9
        }
        sum += d
    }
    return sum % 10 == 0
}
