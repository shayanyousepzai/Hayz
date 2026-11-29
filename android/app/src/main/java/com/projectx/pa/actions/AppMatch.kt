package com.projectx.pa.actions

/** Which installed app a spoken or typed name means. */
sealed interface AppMatch {
    data class One(val label: String) : AppMatch
    data object Several : AppMatch
    data object None : AppMatch
}

/** Only letters and digits, in small letters, so "You Tube" means YouTube. */
private fun plain(name: String): String = name.lowercase().filter {
    // Marks are part of a word in Hindi, Urdu and Arabic.
    it.isLetterOrDigit() || it.category == CharCategory.NON_SPACING_MARK ||
        it.category == CharCategory.COMBINING_SPACING_MARK
}

/**
 * An app with exactly this name, or else the only one whose name starts with it. Never a guess
 * between several (docs/02-FEATURES.md F-04).
 */
fun matchApp(name: String, labels: List<String>): AppMatch {
    val wanted = plain(name)
    if (wanted.isEmpty()) return AppMatch.None
    val found = labels.filter { plain(it) == wanted }.ifEmpty { labels.filter { plain(it).startsWith(wanted) } }
    return when (found.size) {
        0 -> AppMatch.None
        1 -> AppMatch.One(found.single())
        else -> AppMatch.Several
    }
}
