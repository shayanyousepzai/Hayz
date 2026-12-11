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

/**
 * Which voice should read [text], judged by the letters used most. [chosen] decides only when the
 * letters give no clue.
 */
fun speechTagFor(text: String, chosen: VoiceLanguage): String {
    var latin = 0
    var devanagari = 0
    var arabic = 0
    text.codePoints().forEach { point ->
        when (Character.UnicodeScript.of(point)) {
            Character.UnicodeScript.LATIN -> latin++
            Character.UnicodeScript.DEVANAGARI -> devanagari++
            Character.UnicodeScript.ARABIC -> if (Character.isLetter(point)) arabic++
            else -> Unit
        }
    }
    val most = maxOf(latin, devanagari, arabic)
    return when {
        most == 0 -> chosen.tag
        most == devanagari -> VoiceLanguage.HINDI.tag
        most == arabic -> urduOrArabic(text, chosen).tag
        else -> VoiceLanguage.ENGLISH.tag
    }
}

private fun urduOrArabic(text: String, chosen: VoiceLanguage): VoiceLanguage {
    val urdu = text.count { it in URDU_LETTERS }
    val arabic = text.count { it in ARABIC_LETTERS }
    return when {
        urdu > 0 && urdu >= arabic -> VoiceLanguage.URDU
        arabic > 0 -> VoiceLanguage.ARABIC
        chosen == VoiceLanguage.URDU -> VoiceLanguage.URDU
        else -> VoiceLanguage.ARABIC
    }
}

/** Cuts [text] into parts of at most [max] characters, at sentence ends where it can. */
fun speechParts(text: String, max: Int): List<String> {
    val parts = mutableListOf<String>()
    var part = ""
    for (sentence in text.split(SENTENCE_END)) {
        if (part.isNotEmpty() && part.length + 1 + sentence.length <= max) {
            part = "$part $sentence"
            continue
        }
        if (part.isNotEmpty()) parts += part
        var rest = sentence
        while (rest.length > max) {
            // Break at the last space that fits, or in the middle of a word if there is none.
            val space = rest.lastIndexOf(' ', max)
            val end = if (space > 0) space else max
            parts += rest.substring(0, end)
            rest = rest.substring(end).trimStart()
        }
        part = rest
    }
    if (part.isNotEmpty()) parts += part
    return parts
}
