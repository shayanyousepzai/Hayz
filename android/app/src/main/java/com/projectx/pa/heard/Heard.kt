package com.projectx.pa.heard

// Messages kept from the notifications of the apps you pick, so Hayz can read them out ("read my
// messages"). Phone only (owner's choice, 11 Dec 2026, D-062): nothing here is ever sent to the AI or
// anywhere else. Waiting messages are kept in memory only, never on disk, and are gone once read out or
// when Hayz is closed by the phone. Once read out they show in the chat as a "local only" answer, which
// stays on the phone like every other local answer.

/** The most messages kept at once; the oldest go first. */
const val MAX_HEARD = 30

/** The longest a kept message may be; longer ones are cut. */
const val MAX_HEARD_CHARS = 300

/** One message from a notification. [app] is the app's name as the phone shows it. */
data class HeardMessage(val key: String, val app: String, val sender: String?, val text: String, val at: Long)

/** What "read my messages" found. */
sealed interface HeardMessages {
    /** Reading messages is not switched on, or the phone has not allowed it. */
    data object Off : HeardMessages

    /** This build can't see notifications at all (D-069). */
    data object NotInThisVersion : HeardMessages
    data object Unreadable : HeardMessages

    /** The messages, oldest first. */
    data class Found(val messages: List<HeardMessage>) : HeardMessages
}

/**
 * The kept messages. A newer notification with the same key replaces the older one, so a chat that
 * updates its notification is not read twice.
 */
class HeardInbox(private val limit: Int = MAX_HEARD) {
    private val kept = LinkedHashMap<String, HeardMessage>()

    @Synchronized
    fun keep(message: HeardMessage) {
        val text = message.text.trim().replace(Regex("""\s+"""), " ")
        if (text.isEmpty()) return
        kept.remove(message.key)
        kept[message.key] = message.copy(text = if (text.length > MAX_HEARD_CHARS) text.take(MAX_HEARD_CHARS - 1) + "…" else text)
        while (kept.size > limit) kept.remove(kept.keys.first())
    }

    /** Hands over every kept message, oldest first, and forgets them. */
    @Synchronized
    fun takeAll(): List<HeardMessage> = kept.values.sortedBy { it.at }.also { kept.clear() }

    @Synchronized
    fun clear() = kept.clear()

    @Synchronized
    fun count(): Int = kept.size
}

/** Text that is only Android's summary of several chats, such as "3 new messages", is not a message. */
fun isSummary(text: String): Boolean =
    Regex("""^\d+\s+(?:new\s+)?messages?(?:\s+from\s+\d+\s+chats?)?$""", RegexOption.IGNORE_CASE).matches(text.trim())
