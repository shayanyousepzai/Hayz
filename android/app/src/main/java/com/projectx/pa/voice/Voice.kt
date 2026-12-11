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

    /**
     * The finished words. [sure] is false when the listener gave none and these are the last words
     * it showed; those never count as a spoken yes (D-034).
     */
    data class Heard(val text: String, val sure: Boolean = true) : EarEvent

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
 * @param confirming true while the microphone waits for a yes or no.
 */
data class VoiceState(
    val listening: Boolean = false,
    val heard: String = "",
    val secondTry: Boolean = false,
    val speaking: Boolean = false,
    val problem: VoiceProblem? = null,
    val onPhone: Boolean? = null,
    val confirming: Boolean = false,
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

    // Who waits for a yes or no, while the microphone is open for one.
    private var answerTo: ((SpokenAnswer) -> Unit)? = null

    fun listen(language: VoiceLanguage) {
        if (away || state.listening) return
        stopSpeaking()
        answerTo = null
        state = VoiceState(listening = true)
        openEars(language)
    }

    /**
     * Asks [question] aloud and then listens once for a yes or no (D-034). The microphone opens only
     * after the question ends. Silence and doubt come back as [SpokenAnswer.UNCLEAR]. There is no
     * answer at all if the question cannot be spoken, is stopped, or the app is left: the buttons
     * remain for that.
     */
    fun confirm(question: String, language: VoiceLanguage, onAnswer: (SpokenAnswer) -> Unit) {
        if (away) return
        cancel()
        say(question, language) {
            answerTo = onAnswer
            state = VoiceState(listening = true, confirming = true)
            openEars(language)
        }
    }

    /** Closes the microphone and throws away what was heard. */
    fun cancel() {
        if (!state.listening) return
        closeEars()
        answerTo = null
        state = VoiceState()
    }

    /** The user said no to the microphone. */
    fun refused() {
        stopSpeaking()
        state = VoiceState(problem = VoiceProblem.NO_PERMISSION)
    }

    /** Reads an answer aloud, unless the microphone is open or the app is hidden. */
    fun answer(text: String, chosen: VoiceLanguage) = say(text, chosen) {}

    private fun say(text: String, chosen: VoiceLanguage, finished: () -> Unit) {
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
                if (event == MouthEvent.FINISHED) finished()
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
                    val waiting = answerTo
                    answerTo = null
                    when {
                        waiting == null -> heard(words)
                        event.sure -> waiting(spokenAnswer(words))
                        else -> waiting(SpokenAnswer.UNCLEAR)
                    }
                }
            }
            is EarEvent.Failed -> failed(event.problem, language)
        }
    }

    // Nothing heard is worth one more go (docs/02-FEATURES.md F-02).
    private fun failed(problem: VoiceProblem, language: VoiceLanguage) {
        closeEars()
        val waiting = answerTo
        if (waiting != null) {
            // No second go at a yes: silence or trouble cancels.
            answerTo = null
            state = VoiceState()
            waiting(SpokenAnswer.UNCLEAR)
        } else if (problem == VoiceProblem.NOT_HEARD && !state.secondTry) {
            state = VoiceState(listening = true, secondTry = true)
            openEars(language)
        } else {
            state = VoiceState(problem = problem)
        }
    }
}
