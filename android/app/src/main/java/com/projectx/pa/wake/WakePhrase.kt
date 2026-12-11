package com.projectx.pa.wake

/** The name the spotter reports when it hears the wake phrase. */
const val WAKE_KEYWORD = "HEY_Z"

/**
 * "Hey Z" as speech sounds (D-057), in the spotter's sound alphabet: "hey" then "zee", or "hey"
 * then "zed", the way many people in India and Britain say the letter.
 */
val WAKE_SOUNDS = listOf("HH EY1 Z IY1", "HH EY1 Z EH1 D")

/** Every sound the wake phrase uses, so the build can check the spotter knows them all. */
val WAKE_SOUND_UNITS: Set<String> = WAKE_SOUNDS.flatMap { it.split(' ') }.toSet()

/** The spotter's keyword list: one line per way of saying it, each ending in its name. */
fun wakeKeywords(): String = WAKE_SOUNDS.joinToString("\n", postfix = "\n") { "$it @$WAKE_KEYWORD" }

/** Two wakes closer together than this are one (the phrase can be spotted twice as it ends). */
const val WAKE_GAP_MS = 3_000L

/** True when what the spotter reported is the wake phrase and it is not an echo of the last one. */
fun isNewWake(keyword: String, nowMs: Long, lastWakeMs: Long?): Boolean =
    keyword == WAKE_KEYWORD && (lastWakeMs == null || nowMs - lastWakeMs >= WAKE_GAP_MS)

/**
 * Whether the phone should be spotting the wake phrase right now (D-040): only when you switched
 * hands-free on and allowed the microphone, and never while Hayz itself is listening or talking,
 * so it cannot wake itself or take the microphone from you.
 */
fun shouldSpot(handsFreeOn: Boolean, micAllowed: Boolean, hayzUsingMic: Boolean): Boolean =
    handsFreeOn && micAllowed && !hayzUsingMic
