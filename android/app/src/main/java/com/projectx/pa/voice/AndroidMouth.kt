package com.projectx.pa.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

// The speed and height of the voice (docs/03-AI-AND-MEMORY.md §7).
private const val RATE = 0.98f
private const val PITCH = 1.0f

/**
 * The phone's own text-to-speech. It starts the first time something is said. All calls come from
 * the screen's thread.
 */
class AndroidMouth(private val context: Context) : Mouth {
    private val screenThread = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var ready = false

    // What to say once the engine has started.
    private var waiting: (() -> Unit)? = null

    // Who to tell when the part named [lastPart] has been said.
    private var report: ((MouthEvent) -> Unit)? = null
    private var lastPart = ""
    private var round = 0

    override fun say(text: String, tag: String, on: (MouthEvent) -> Unit) {
        val speak = { speak(text, tag, on) }
        if (ready) {
            speak()
            return
        }
        waiting = speak
        if (engine != null) return
        engine = TextToSpeech(context) { status -> screenThread.post { started(status) } }
    }

    override fun stop() {
        waiting = null
        report = null
        engine?.stop()
    }

    /** Lets go of the engine when the app closes. */
    fun close() {
        stop()
        engine?.shutdown()
        engine = null
        ready = false
    }

    private fun started(status: Int) {
        val next = waiting
        waiting = null
        ready = status == TextToSpeech.SUCCESS && engine != null
        if (ready) {
            engine?.setOnUtteranceProgressListener(progress)
            next?.invoke()
        } else {
            // Try again from the start next time.
            engine?.shutdown()
            engine = null
            next?.invoke()
        }
    }

    private fun speak(text: String, tag: String, on: (MouthEvent) -> Unit) {
        val speaker = engine
        if (!ready || speaker == null ||
            speaker.setLanguage(Locale.forLanguageTag(tag)) < TextToSpeech.LANG_AVAILABLE
        ) {
            on(MouthEvent.NO_VOICE)
            return
        }
        speaker.setSpeechRate(RATE)
        speaker.setPitch(PITCH)
        val parts = speechParts(text, TextToSpeech.getMaxSpeechInputLength())
        round++
        report = on
        lastPart = "$round-${parts.lastIndex}"
        for ((index, part) in parts.withIndex()) {
            val queue = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            if (speaker.speak(part, queue, null, "$round-$index") != TextToSpeech.SUCCESS) {
                end(MouthEvent.NO_VOICE)
                return
            }
        }
    }

    private fun end(event: MouthEvent) {
        val on = report ?: return
        report = null
        engine?.stop()
        on(event)
    }

    private val progress = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit

        override fun onDone(utteranceId: String?) {
            screenThread.post { if (utteranceId == lastPart) end(MouthEvent.FINISHED) }
        }

        @Deprecated("Still required by the base class.")
        override fun onError(utteranceId: String?) = onError(utteranceId, TextToSpeech.ERROR)

        override fun onError(utteranceId: String?, errorCode: Int) {
            screenThread.post {
                if (utteranceId?.startsWith("$round-") == true) end(MouthEvent.NO_VOICE)
            }
        }
    }
}
