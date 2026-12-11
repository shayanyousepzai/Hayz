package com.projectx.pa.voice

/**
 * How the phone's listener is asked to listen. Plain Kotlin so it is tested on the computer.
 *
 * @param silenceMs quiet time after which you are taken to have finished.
 * @param maybeDoneMs quiet time after which you may have finished.
 * @param shortestMs the listener keeps going at least this long, so a slow start is not cut off.
 * @param guesses how many readings of what you said the listener returns.
 * @param alsoListenFor other languages the listener may switch to mid-sentence (D-014).
 * @param hints words the listener should expect, such as the assistant's name.
 */
data class ListenSettings(
    val silenceMs: Long,
    val maybeDoneMs: Long,
    val shortestMs: Long,
    val guesses: Int,
    val alsoListenFor: List<String>,
    val hints: List<String>,
)

/** Words the listener should expect. Nothing private, such as contact names, goes here. */
val LISTEN_HINTS = listOf("Hayz", "hey z", "remind me", "remember", "WhatsApp", "YouTube")

/** Settings for listening in [language]: patient with pauses, and open to the other languages you use. */
fun listenSettings(language: VoiceLanguage): ListenSettings = ListenSettings(
    silenceMs = 1_800,
    maybeDoneMs = 1_400,
    shortestMs = 2_000,
    guesses = 5,
    alsoListenFor = VoiceLanguage.entries.map { it.tag }.distinct().filter { it != language.tag },
    hints = LISTEN_HINTS,
)

/**
 * The words to use when listening ends: the listener's best reading, or, if it gave none, the last
 * words it showed while you were talking, so a sentence it heard is not lost.
 */
fun finalWords(readings: List<String>?, lastPartial: String): String =
    readings.orEmpty().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: lastPartial.trim()

/**
 * One voice the phone can speak with.
 *
 * @param tag its language, such as "en-IN".
 * @param quality higher is better, as the phone rates it.
 * @param delay higher is slower to start, as the phone rates it.
 * @param needsInternet true if the words would be sent to the voice maker's servers.
 * @param installed false if the voice still has to be downloaded.
 */
data class VoiceChoice(
    val name: String,
    val tag: String,
    val quality: Int,
    val delay: Int,
    val needsInternet: Boolean,
    val installed: Boolean,
)

/**
 * The best installed voice on the phone for [tag], or null to keep the phone's usual one. A voice
 * that sends the words over the internet is never picked, so replies stay on the phone (D-024).
 * The exact language and region come first, then the same language from another region.
 */
fun bestVoice(choices: List<VoiceChoice>, tag: String): VoiceChoice? {
    val usable = choices.filter { it.installed && !it.needsInternet }
    val language = tag.substringBefore('-').lowercase()
    val exact = usable.filter { it.tag.equals(tag, ignoreCase = true) }
    val sameLanguage = usable.filter { it.tag.substringBefore('-').lowercase() == language }
    val pool = exact.ifEmpty { sameLanguage }
    return pool.sortedWith(compareByDescending<VoiceChoice> { it.quality }.thenBy { it.delay }.thenBy { it.name })
        .firstOrNull()
}
