package com.projectx.pa.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice as PhoneVoice
import java.util.Locale

// The speed and height of the voice (docs/03-AI-AND-MEMORY.md §7).
private const val RATE = 0.98f
private const val PITCH = 1.0f

// Spoken like an assistant: music and videos get quieter while Hayz talks, then come back.
private val ASSISTANT_SOUND: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_ASSISTANT)
    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
    .build()

/**
 * The phone's own text-to-speech. It starts the first time something is said, and uses the best
 * installed voice for each language (see [bestVoice]). All calls come from the screen's thread.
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

    // The voice picked for each language, so the phone's list is read once per language.
    private val picked = mutableMapOf<String, String?>()

    private val audio = context.getSystemService(AudioManager::class.java)
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(ASSISTANT_SOUND)
        .build()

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
        audio?.abandonAudioFocusRequest(focus)
    }

    /** Lets go of the engine when the app closes. */
    fun close() {
        stop()
        engine?.shutdown()
        engine = null
        ready = false
        picked.clear()
    }

    private fun started(status: Int) {
        val next = waiting
        waiting = null
        ready = status == TextToSpeech.SUCCESS && engine != null
        if (ready) {
            engine?.setOnUtteranceProgressListener(progress)
            engine?.setAudioAttributes(ASSISTANT_SOUND)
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
        useBestVoice(speaker, tag)
        speaker.setSpeechRate(RATE)
        speaker.setPitch(PITCH)
        audio?.requestAudioFocus(focus)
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
        audio?.abandonAudioFocusRequest(focus)
        on(event)
    }

    private fun useBestVoice(speaker: TextToSpeech, tag: String) {
        val voices = try {
            speaker.voices.orEmpty()
        } catch (_: RuntimeException) {
            // Some phones' voice software fails to list its voices; the usual voice still works.
            return
        }
        val name = picked.getOrPut(tag) { bestVoice(voices.map(::choiceOf), tag)?.name }
        val voice = voices.find { it.name == name } ?: return
        if (speaker.voice?.name != voice.name) speaker.voice = voice
    }

    private fun choiceOf(voice: PhoneVoice) = VoiceChoice(
        name = voice.name,
        tag = voice.locale.toLanguageTag(),
        quality = voice.quality,
        delay = voice.latency,
        needsInternet = voice.isNetworkConnectionRequired,
        installed = TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in voice.features.orEmpty(),
    )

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
