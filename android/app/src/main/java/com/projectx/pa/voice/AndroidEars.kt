package com.projectx.pa.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/** What an error number from the phone's listener means. */
fun voiceProblemFor(code: Int): VoiceProblem = when (code) {
    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceProblem.NOT_HEARD
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceProblem.NO_PERMISSION
    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
        VoiceProblem.NO_LANGUAGE
    SpeechRecognizer.ERROR_NETWORK,
    SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
    SpeechRecognizer.ERROR_SERVER,
    SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
    -> VoiceProblem.NEEDS_INTERNET
    else -> VoiceProblem.FAILED
}

/** True when the listener on the phone lacks the language, so the usual one is tried instead. */
fun triesOtherListener(code: Int, onPhone: Boolean): Boolean =
    onPhone && voiceProblemFor(code) == VoiceProblem.NO_LANGUAGE

/**
 * The phone's own speech-to-text. The listener that works on the phone is preferred; the usual one,
 * which may send the sound to its maker's servers, is used only if that cannot do the job (R-11).
 * The screen is told which is in use. All calls come from the screen's thread.
 */
class AndroidEars(private val context: Context) : Ears {
    private var recognizer: SpeechRecognizer? = null

    // The words shown so far, kept in case the listener ends with no finished words.
    private var lastPartial = ""

    override fun listen(language: VoiceLanguage, on: (EarEvent) -> Unit) {
        when {
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context) -> start(language, on, onPhone = true)
            SpeechRecognizer.isRecognitionAvailable(context) -> start(language, on, onPhone = false)
            else -> on(EarEvent.Failed(VoiceProblem.NO_LISTENER))
        }
    }

    override fun stop() {
        recognizer?.destroy()
        recognizer = null
    }

    private fun start(language: VoiceLanguage, on: (EarEvent) -> Unit, onPhone: Boolean) {
        stop()
        try {
            val next = if (onPhone) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
            recognizer = next
            next.setRecognitionListener(listener(next, language, on, onPhone))
            lastPartial = ""
            next.startListening(listenIntent(language))
        } catch (_: RuntimeException) {
            // Phone makers' speech software can fail in its own ways; the app must carry on.
            stop()
            on(EarEvent.Failed(VoiceProblem.FAILED))
        }
    }

    private fun listener(
        mine: SpeechRecognizer,
        language: VoiceLanguage,
        on: (EarEvent) -> Unit,
        onPhone: Boolean,
    ) = object : RecognitionListener {
        // News from a listener that has been replaced or closed is dropped.
        private fun report(event: EarEvent) {
            if (recognizer === mine) on(event)
        }

        override fun onReadyForSpeech(params: Bundle?) = report(EarEvent.Ready(onPhone))

        override fun onPartialResults(partialResults: Bundle?) {
            val words = firstWords(partialResults)
            if (words.isNotBlank() && recognizer === mine) {
                lastPartial = words
                report(EarEvent.Partial(words))
            }
        }

        override fun onResults(results: Bundle?) {
            val readings = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val sure = readings.orEmpty().any { it.isNotBlank() }
            report(EarEvent.Heard(finalWords(readings, lastPartial), sure))
        }

        override fun onError(error: Int) {
            if (recognizer !== mine) return
            // Words already on the screen count, rather than "nothing heard".
            if (voiceProblemFor(error) == VoiceProblem.NOT_HEARD && lastPartial.isNotBlank()) {
                on(EarEvent.Heard(lastPartial, sure = false))
                return
            }
            if (triesOtherListener(error, onPhone) && SpeechRecognizer.isRecognitionAvailable(context)) {
                start(language, on, onPhone = false)
            } else {
                on(EarEvent.Failed(voiceProblemFor(error)))
            }
        }

        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun firstWords(results: Bundle?): String =
        results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

    /** What the listener is asked for (see [listenSettings]). Extras a listener does not know are ignored. */
    private fun listenIntent(language: VoiceLanguage): Intent {
        val settings = listenSettings(language)
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.tag)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, settings.guesses)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, settings.silenceMs)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, settings.maybeDoneMs)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, settings.shortestMs)
            .putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
            .putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(settings.hints))
            .putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH, RecognizerIntent.LANGUAGE_SWITCH_BALANCED)
            .putStringArrayListExtra(
                RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES,
                ArrayList(listOf(language.tag) + settings.alsoListenFor),
            )
    }
}
