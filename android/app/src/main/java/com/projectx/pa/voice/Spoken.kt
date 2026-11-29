package com.projectx.pa.voice

/** What to do with words just heard: the new contents of the message box, and whether to send it. */
data class Spoken(val draft: String, val send: Boolean)

/**
 * Words spoken into an empty box are sent at once (docs/02-FEATURES.md F-02). If something was being
 * typed, they are added to it and nothing is sent, so nothing typed is lost.
 */
fun takeSpoken(draft: String, heard: String): Spoken =
    if (draft.isBlank()) Spoken(heard, send = true) else Spoken("${draft.trimEnd()} $heard", send = false)
