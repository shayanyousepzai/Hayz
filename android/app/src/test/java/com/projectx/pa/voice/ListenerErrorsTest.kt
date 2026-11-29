package com.projectx.pa.voice

import android.speech.SpeechRecognizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenerErrorsTest {

    @Test
    fun silenceAndUnclearSpeechCountAsNothingHeard() {
        for (code in listOf(SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT)) {
            assertEquals(VoiceProblem.NOT_HEARD, voiceProblemFor(code))
        }
    }

    @Test
    fun eachKindOfTroubleIsNamed() {
        for ((code, problem) in listOf(
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS to VoiceProblem.NO_PERMISSION,
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED to VoiceProblem.NO_LANGUAGE,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE to VoiceProblem.NO_LANGUAGE,
            SpeechRecognizer.ERROR_NETWORK to VoiceProblem.NEEDS_INTERNET,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT to VoiceProblem.NEEDS_INTERNET,
            SpeechRecognizer.ERROR_SERVER to VoiceProblem.NEEDS_INTERNET,
            SpeechRecognizer.ERROR_AUDIO to VoiceProblem.FAILED,
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY to VoiceProblem.FAILED,
            999 to VoiceProblem.FAILED,
        )) {
            assertEquals("code $code", problem, voiceProblemFor(code))
        }
    }

    @Test
    fun aLanguageThePhoneLacksIsTriedWithTheInternetListener() {
        assertTrue(triesOtherListener(SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, onPhone = true))
        assertTrue(triesOtherListener(SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE, onPhone = true))
    }

    @Test
    fun otherTroubleDoesNotSendSpeechElsewhere() {
        assertFalse(triesOtherListener(SpeechRecognizer.ERROR_NO_MATCH, onPhone = true))
        assertFalse(triesOtherListener(SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE, onPhone = false))
    }
}
