package com.projectx.pa.voice

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel

/** Voice for the screens, kept while a screen is rebuilt. The work itself is in [Voice]. */
class VoiceViewModel(application: Application) : AndroidViewModel(application) {
    private val mouth = AndroidMouth(application)

    var state by mutableStateOf(VoiceState())
        private set

    /** Words that have just been heard and not yet sent. */
    var heard by mutableStateOf<String?>(null)
        private set

    private val voice = Voice(
        AndroidEars(application),
        mouth,
        heard = { heard = it },
        onChange = { state = it },
    )

    fun listen(language: VoiceLanguage) = voice.listen(language)

    fun cancel() = voice.cancel()

    fun refused() = voice.refused()

    fun answer(text: String, chosen: VoiceLanguage) = voice.answer(text, chosen)

    fun stopSpeaking() = voice.stopSpeaking()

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
