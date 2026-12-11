package com.projectx.pa.chat

// The server's limits (docs/05-ARCHITECTURE.md §6). It counts characters, so an emoji is one,
// although it takes two units in Kotlin text.

const val MAX_MESSAGE_CHARS = 4000
private const val MAX_TURNS = 20
private const val MAX_TOTAL_CHARS = 12_000
private const val MAX_BODY_BYTES = 64 * 1024

// Longer than any real value, so the size check holds for whatever time and id are sent.
private const val LONGEST_TIME = "0000-00-00T00:00:00.000000000+00:00"
private const val LONGEST_ID = "00000000-0000-0000-0000-000000000000"

fun characters(text: String): Int = text.codePointCount(0, text.length)

private fun cut(text: String): String =
    if (characters(text) <= MAX_MESSAGE_CHARS) text else text.substring(0, text.offsetByCodePoints(0, MAX_MESSAGE_CHARS))

/**
 * What to send with a message: the newest turns that fit every limit, oldest first. Messages that
 * failed and empty replies are left out, and the newest message is always kept.
 */
fun historyToSend(messages: List<ChatMessage>): List<Turn> {
    // Failed messages, and everything handled on the phone, are never sent (docs/03 §4).
    val usable = messages.filter { it.failure == null && !it.local }
        .mapNotNull { message ->
            val text = message.text.ifEmpty { cardNote(message) }
            if (text.isEmpty()) null else Turn(message.role, cut(text))
        }
        .takeLast(MAX_TURNS)

    var total = 0
    var kept = usable.takeLastWhile {
        total += characters(it.text)
        total <= MAX_TOTAL_CHARS
    }
    while (kept.size > 1 &&
        chatRequestBody(kept, LONGEST_TIME, LONGEST_ID).toByteArray().size > MAX_BODY_BYTES
    ) {
        kept = kept.drop(1)
    }
    // A photo goes with the newest message only, and is left out of the size check above: the server
    // takes larger requests when they carry a photo (D-061).
    val photo = messages.lastOrNull()?.takeIf { it.role == Role.USER && it.failure == null && !it.local }?.photo
    return if (photo == null || kept.isEmpty()) kept else kept.dropLast(1) + kept.last().copy(photo = photo)
}

/**
 * Stands for a reply that was only a card. Without it the AI sees its earlier requests unanswered and
 * proposes them again. It carries no details and not what became of them (D-026).
 */
private fun cardNote(message: ChatMessage): String =
    if (message.suggestions.isEmpty()) {
        ""
    } else {
        "[Card shown for: ${message.suggestions.joinToString { it.tool }}. That request is dealt with.]"
    }
