package com.projectx.pa.voice

/** Why speaking or listening did not work. */
enum class VoiceProblem {
    NOT_HEARD,
    NO_PERMISSION,
    NO_LISTENER,
    NO_LANGUAGE,
    NEEDS_INTERNET,
    NO_VOICE,
    FAILED,
}

/** What happens while the phone listens. */
sealed interface EarEvent {
    /** The microphone is open. [onPhone] is false when the sound may be sent to the maker's servers. */
    data class Ready(val onPhone: Boolean) : EarEvent

    /** The words so far. They may still change. */
    data class Partial(val text: String) : EarEvent

    /** The finished words. */
    data class Heard(val text: String) : EarEvent

    data class Failed(val problem: VoiceProblem) : EarEvent
}

/** The phone's speech-to-text. */
interface Ears {
    /** Opens the microphone for one request. What happens is reported to [on], on the screen's thread. */
    fun listen(language: VoiceLanguage, on: (EarEvent) -> Unit)

    /** Closes the microphone. */
    fun stop()
}

enum class MouthEvent { FINISHED, NO_VOICE }

/** The phone's text-to-speech. */
interface Mouth {
    /** Reads [text] aloud in the voice for [tag], and reports how it ended to [on]. */
    fun say(text: String, tag: String, on: (MouthEvent) -> Unit)

    /** Falls silent at once. */
    fun stop()
}

/**
 * What the screen shows about voice.
 *
 * @param heard the words so far, while listening.
 * @param secondTry true when nothing was heard and the phone is listening once more.
 * @param onPhone whether speech is turned into words on the phone itself; null until known.
 */
data class VoiceState(
    val listening: Boolean = false,
    val heard: String = "",
    val secondTry: Boolean = false,
    val speaking: Boolean = false,
    val problem: VoiceProblem? = null,
    val onPhone: Boolean? = null,
)

/**
 * Listening and speaking. Plain Kotlin so it is tested on the computer. The microphone is open only
 * between [listen] and the words arriving, and the app never listens while it is talking, so it
 * cannot hear itself. All calls come from one thread, the screen's.
 *
 * @param heard gets the finished words, once for each time the microphone is opened.
 */
class Voice(
    private val ears: Ears,
    private val mouth: Mouth,
    private val heard: (String) -> Unit,
    private val onChange: (VoiceState) -> Unit,
) {
    var state = VoiceState()
        private set(value) {
            field = value
            onChange(value)
        }

    // Count the rounds, so that news about an earlier one is ignored.
    private var listenRound = 0
    private var speakRound = 0

    // True while the app is hidden: it then neither listens nor talks.
    private var away = false

    fun listen(language: VoiceLanguage) {
        if (away || state.listening) return
        stopSpeaking()
        state = VoiceState(listening = true)
        openEars(language)
    }

    /** Closes the microphone and throws away what was heard. */
    fun cancel() {
        if (!state.listening) return
        closeEars()
        state = VoiceState()
    }

    /** The user said no to the microphone. */
    fun refused() {
        stopSpeaking()
        state = VoiceState(problem = VoiceProblem.NO_PERMISSION)
    }

    /** Reads an answer aloud, unless the microphone is open or the app is hidden. */
    fun answer(text: String, chosen: VoiceLanguage) {
        if (away || state.listening) return
        val words = readable(text)
        if (words.isEmpty()) return
        stopSpeaking()
        val round = ++speakRound
        state = VoiceState(speaking = true)
        mouth.say(words, speechTagFor(words, chosen)) { event ->
            if (round == speakRound) {
                val problem = if (event == MouthEvent.NO_VOICE) VoiceProblem.NO_VOICE else null
                state = VoiceState(problem = problem)
            }
        }
    }

    fun stopSpeaking() {
        if (!state.speaking) return
        speakRound++
        mouth.stop()
        state = state.copy(speaking = false)
    }

    /** The app is being hidden. */
    fun leave() {
        away = true
        cancel()
        stopSpeaking()
    }

    fun comeBack() {
        away = false
    }

    fun clearProblem() {
        if (state.problem != null) state = state.copy(problem = null)
    }

    private fun openEars(language: VoiceLanguage) {
        val round = ++listenRound
        ears.listen(language) { event -> if (round == listenRound) on(event, language) }
    }

    private fun closeEars() {
        listenRound++
        ears.stop()
    }

    private fun on(event: EarEvent, language: VoiceLanguage) {
        when (event) {
            is EarEvent.Ready -> state = state.copy(onPhone = event.onPhone)
            is EarEvent.Partial -> state = state.copy(heard = event.text)
            is EarEvent.Heard -> {
                val words = event.text.trim()
                if (words.isEmpty()) {
                    failed(VoiceProblem.NOT_HEARD, language)
                } else {
                    closeEars()
                    state = VoiceState()
                    heard(words)
                }
            }
            is EarEvent.Failed -> failed(event.problem, language)
        }
    }

    // Nothing heard is worth one more go (docs/02-FEATURES.md F-02).
    private fun failed(problem: VoiceProblem, language: VoiceLanguage) {
        closeEars()
        if (problem == VoiceProblem.NOT_HEARD && !state.secondTry) {
            state = VoiceState(listening = true, secondTry = true)
            openEars(language)
        } else {
            state = VoiceState(problem = problem)
        }
    }
}
