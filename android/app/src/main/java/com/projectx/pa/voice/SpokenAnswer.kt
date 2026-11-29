package com.projectx.pa.voice

/** What was said to a yes-or-no question. Only a clear yes is a yes (D-034). */
enum class SpokenAnswer { YES, NO, UNCLEAR }

// The whole of what was said must be one of these; anything more or less is doubt.
private val YES = setOf(
    "yes", "yes please", "yeah", "yep",
    "haan", "haan ji", "ji haan",
    "हाँ", "हां", "जी हाँ", "जी हां",
    "ہاں", "جی ہاں",
    "نعم",
)
private val NO = setOf(
    "no", "no thanks", "nope", "cancel", "stop",
    "nahi", "nahin",
    "नहीं", "जी नहीं",
    "نہیں", "جی نہیں",
    "لا",
)

fun spokenAnswer(heard: String): SpokenAnswer {
    val said = heard.lowercase()
        .split(Regex("""[^\p{L}\p{M}]+"""))
        .filter { it.isNotEmpty() }
        .joinToString(" ")
    return when (said) {
        in YES -> SpokenAnswer.YES
        in NO -> SpokenAnswer.NO
        else -> SpokenAnswer.UNCLEAR
    }
}
