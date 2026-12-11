package com.projectx.pa.chat

import java.util.Locale

// The free AI may keep what it is sent, so a request to remember something is recognised here and
// never leaves the phone (D-013, D-015, D-046). The offline command list (commands/OfflineRouter.kt)
// saves the ones it can read as a memory; anything else this matches is kept on the phone unsent.
// Matching words can miss unusual wording, and the privacy note says so.

// "remember ..." at the start, after the usual polite or calling words.
private val ENGLISH_AT_START = Regex(
    """^[^\p{L}\p{N}]*(?:(?:hey|hi|ok|okay)[\s,]+)?(?:(?:hayz|haze|hays|hayes|p\.?\s?a)\b\.?[\s,]*)?""" +
        """(?:(?:please|pls|plz|kindly|just|can you|could you|will you|would you)[\s,]+)*""" +
        """(?:remember|rmbr|don'?t forget|do not forget|never forget|memori[sz]e|""" +
        """what do you remember|do you remember)\b""",
)

// "..., remember this" after something else.
private val ENGLISH_LATER = Regex(
    """(?:[.,;:!?\n]|\band\b|\bplease\b)\s*(?:remember|don'?t forget)\s+(?:this|that|it|these)\b""",
)

// In Hinglish, Urdu and Hindi the words often come last, so they count anywhere.
private val HINGLISH = Regex("""ya+d\s*rakh""")
private val URDU = Regex("""یاد\s*رکھ""")
private val HINDI = Regex("""याद\s*रख""")

// "تذكر" (remember) or "لا تنس" (don't forget) at the start, but not "تذكرة" (a ticket).
private val ARABIC = Regex(
    """^[^\p{L}]*(?:(?:من فضلك|رجاء|ارجوك|أرجوك|لو سمحت|هل)\s+)*""" +
        """(?:تذكر(?:ي|وا|ن)?|تتذكر(?:ي|ين)?|لا تنس(?:ى|ي|وا)?)(?!\p{L})""",
)

// Arabic marks around letters, and the stretching line, do not change a word.
private val ARABIC_MARKS = Regex("[ً-ٰٟـ]")

/** The same letters typed on an Arabic keyboard, turned into the Urdu ones. */
private fun asUrdu(text: String): String = text
    .replace('ي', 'ی') // yeh
    .replace('ك', 'ک') // kaf
    .replace('ه', 'ھ') // heh
    .replace('ہ', 'ھ')

/** Whether the message asks the assistant to remember something, or asks what it remembers. */
fun asksToRemember(message: String): Boolean {
    val text = message.lowercase(Locale.ROOT).replace('’', '\'').replace(ARABIC_MARKS, "")
    return ENGLISH_AT_START.containsMatchIn(text) ||
        ENGLISH_LATER.containsMatchIn(text) ||
        HINGLISH.containsMatchIn(text) ||
        URDU.containsMatchIn(asUrdu(text)) ||
        HINDI.containsMatchIn(text) ||
        ARABIC.containsMatchIn(text)
}
