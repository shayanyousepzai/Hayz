package com.projectx.pa.voice

private val HEADING_OR_BULLET = Regex("""^\s*(#{1,6}|[*\-•])\s+""")
private val DOUBLE_MARKS = Regex("""\*\*|__|`""")
private val EMPHASIS = Regex("""(?<![\w*])\*(\S(?:[^*]*\S)?)\*(?![\w*])""")
private val SENTENCE_END = Regex("""(?<=[.!?।؟۔])\s+""")
private val LINK_WITH_WORDS = Regex("""\[([^\]]+)]\((?:https?://|www\.)[^)\s]*\)""")
private val BARE_LINK = Regex("""(?:https?://|www\.)\S+""")
private val SPACES = Regex("""\s{2,}""")

/** Letters Urdu uses and Arabic does not. */
private const val URDU_LETTERS = "ٹڈڑںھہۂۃیےۓپچژگک"

/** Letters Arabic uses and Urdu rarely does. */
private const val ARABIC_LETTERS = "ةيكىأإه"

/**
 * The answer as it should sound: without the marks that make text bold or a list, with a link read
 * as its words (or as "a link"), and without emoji, none of which should be read out.
 */
fun readable(text: String): String = text.lines()
    .joinToString(" ") { line ->
        line.replace(HEADING_OR_BULLET, "").replace(DOUBLE_MARKS, "").replace(EMPHASIS, "$1")
            .replace(LINK_WITH_WORDS, "$1").replace(BARE_LINK, "a link").let(::withoutEmoji).trim()
    }
    .replace(SPACES, " ")
    .trim()

/** [text] without emoji and the joining marks that build them. */
private fun withoutEmoji(text: String): String = buildString {
    text.codePoints().forEach { point -> if (!isEmojiPart(point)) appendCodePoint(point) }
}

// Plain ranges, because the emoji checks in Java's Character class are missing on Android 14.
private fun isEmojiPart(point: Int): Boolean =
    point in 0x1F000..0x1FAFF || // faces, objects, flags, skin tones
        point in 0x2600..0x27BF || // weather, hands, ticks and stars
        point in 0x2300..0x23FF || // watch, hourglass, alarm clock
        point in 0x2B50..0x2B55 || // star, circle
        point in 0xE0020..0xE007F || // flag tags
        point == 0x200D || point == 0xFE0F || point == 0x20E3
