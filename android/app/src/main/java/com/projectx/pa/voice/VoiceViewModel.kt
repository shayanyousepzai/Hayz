package com.projectx.pa.voice

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.projectx.pa.chat.ChatMessage
import com.projectx.pa.wake.WakeGate

/** What was answered about the suggestion at [index] under a message. */
data class Verdict(val messageId: Long, val index: Int, val answer: SpokenAnswer)

/** Voice for the screens, kept while a screen is rebuilt. The work itself is in [Voice]. */
class VoiceViewModel(application: Application) : AndroidViewModel(application) {
    private val mouth = AndroidMouth(application)

    var state by mutableStateOf(VoiceState())
        private set

    /** Words that have just been heard and not yet sent. */
    var heard by mutableStateOf<String?>(null)
        private set

    /** The reply to a spoken message, waiting to be read aloud or asked about. */
    var toRead by mutableStateOf<ChatMessage?>(null)

    /** The spoken yes or no, waiting to be acted on. */
    var verdict by mutableStateOf<Verdict?>(null)

    private val voice = Voice(
        AndroidEars(application),
        mouth,
        heard = { heard = it },
        onChange = {
            state = it
            // Hands-free lets go of the microphone while Hayz listens or talks, so it cannot wake itself.
            WakeGate.hayzUsingMic.value = it.listening || it.speaking
        },
    )

    // How many "Hey Z" wakes have been answered by opening the microphone.
    private var wakesAnswered = 0L

    /** True once for each new "Hey Z" wake, counted by [WakeGate.wanted]. */
    fun takeWake(count: Long): Boolean {
        if (count <= wakesAnswered) return false
        wakesAnswered = count
        return true
    }

    fun listen(language: VoiceLanguage) = voice.listen(language)

    fun cancel() = voice.cancel()

    fun refused() = voice.refused()

    fun answer(text: String, chosen: VoiceLanguage) = voice.answer(text, chosen)

    fun stopSpeaking() = voice.stopSpeaking()

    fun confirm(question: String, language: VoiceLanguage, onAnswer: (SpokenAnswer) -> Unit) =
        voice.confirm(question, language, onAnswer)

    fun leave() = voice.leave()

    fun comeBack() = voice.comeBack()

    fun clearProblem() = voice.clearProblem()

    /** The heard words have been dealt with. */
    fun taken() {
        heard = null
    }

    override fun onCleared() {
        voice.leave()
        mouth.close()
    }
}
