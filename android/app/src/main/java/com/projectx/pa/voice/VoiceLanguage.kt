package com.projectx.pa.voice

/**
 * The languages you can speak in (D-014).
 *
 * @param tag what the phone's speech software calls it. Hinglish uses the Indian English listener,
 *   which writes in English letters.
 */
enum class VoiceLanguage(val tag: String) {
    ENGLISH("en-IN"),
    HINDI("hi-IN"),
    HINGLISH("en-IN"),
    URDU("ur-IN"),
    ARABIC("ar-SA"),
    ;

    companion object {
        /** The language saved under [name], or English if there is none. */
        fun of(name: String?): VoiceLanguage = entries.find { it.name == name } ?: ENGLISH
    }
}
