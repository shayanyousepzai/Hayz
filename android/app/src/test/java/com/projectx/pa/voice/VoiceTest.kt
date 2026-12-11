package com.projectx.pa.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceTest {

    private class FakeEars : Ears {
        val rounds = mutableListOf<(EarEvent) -> Unit>()
        val languages = mutableListOf<VoiceLanguage>()
        var open = false

        override fun listen(language: VoiceLanguage, on: (EarEvent) -> Unit) {
            open = true
            languages += language
            rounds += on
        }

        override fun stop() {
            open = false
        }

        fun report(event: EarEvent) = rounds.last()(event)
    }

    private class FakeMouth : Mouth {
        val said = mutableListOf<Pair<String, String>>()
        val rounds = mutableListOf<(MouthEvent) -> Unit>()
        var talking = false

        override fun say(text: String, tag: String, on: (MouthEvent) -> Unit) {
            talking = true
            said += text to tag
            rounds += on
        }

        override fun stop() {
            talking = false
        }
    }

    private val ears = FakeEars()
    private val mouth = FakeMouth()
    private val heard = mutableListOf<String>()
    private val seen = mutableListOf<VoiceState>()
    private val voice = Voice(ears, mouth, heard = { heard += it }, onChange = { seen += it })

    @Test
    fun theMicrophoneStaysClosedUntilAsked() {
        assertFalse(ears.open)
        assertEquals(VoiceState(), voice.state)
    }

    @Test
    fun listeningShowsTheWordsAsTheyArrive() {
        voice.listen(VoiceLanguage.HINDI)

        assertTrue(ears.open)
        assertTrue(voice.state.listening)
        assertEquals(listOf(VoiceLanguage.HINDI), ears.languages)
        ears.report(EarEvent.Partial("set a"))
        assertEquals("set a", voice.state.heard)
        assertEquals(voice.state, seen.last())
    }

    @Test
    fun theScreenSaysWhetherSpeechStaysOnThePhone() {
        voice.listen(VoiceLanguage.ENGLISH)
        assertNull(voice.state.onPhone)

        ears.report(EarEvent.Ready(onPhone = false))

        assertEquals(false, voice.state.onPhone)
    }

    @Test
    fun whatWasHeardIsHandedOnOnceAndTheMicrophoneCloses() {
        voice.listen(VoiceLanguage.ENGLISH)

        ears.report(EarEvent.Heard("  what is the time  "))
        ears.report(EarEvent.Heard("again"))

        assertEquals(listOf("what is the time"), heard)
        assertFalse(ears.open)
        assertEquals(VoiceState(), voice.state)
    }

    @Test
    fun halfHeardWordsStillBecomeAMessage() {
        voice.listen(VoiceLanguage.ENGLISH)

        ears.report(EarEvent.Heard("set a timer for ten", sure = false))

        assertEquals(listOf("set a timer for ten"), heard)
    }

    @Test
    fun nothingHeardListensOnceMoreAndThenStops() {
        voice.listen(VoiceLanguage.ENGLISH)

        ears.report(EarEvent.Failed(VoiceProblem.NOT_HEARD))

        assertEquals(2, ears.rounds.size)
        assertTrue(voice.state.listening)
        assertTrue(voice.state.secondTry)

        ears.report(EarEvent.Failed(VoiceProblem.NOT_HEARD))

        assertEquals(2, ears.rounds.size)
        assertFalse(ears.open)
        assertEquals(VoiceState(problem = VoiceProblem.NOT_HEARD), voice.state)
    }

    @Test
    fun emptyWordsCountAsNothingHeard() {
        voice.listen(VoiceLanguage.ENGLISH)

        ears.report(EarEvent.Heard("   "))

        assertTrue(voice.state.secondTry)
        assertTrue(heard.isEmpty())
    }

    @Test
    fun otherTroubleStopsAtOnceAndSaysWhich() {
        voice.listen(VoiceLanguage.URDU)

        ears.report(EarEvent.Failed(VoiceProblem.NO_LANGUAGE))

        assertEquals(1, ears.rounds.size)
        assertFalse(ears.open)
        assertEquals(VoiceState(problem = VoiceProblem.NO_LANGUAGE), voice.state)
    }

    @Test
    fun cancellingClosesTheMicrophoneAndIgnoresWhatComesLate() {
        voice.listen(VoiceLanguage.ENGLISH)

        voice.cancel()
        ears.report(EarEvent.Heard("too late"))

        assertFalse(ears.open)
        assertTrue(heard.isEmpty())
        assertEquals(VoiceState(), voice.state)
    }

    @Test
    fun askingTwiceOpensOnlyOneMicrophone() {
        voice.listen(VoiceLanguage.ENGLISH)
        voice.listen(VoiceLanguage.ENGLISH)

        assertEquals(1, ears.rounds.size)
    }

    @Test
    fun aRefusedPermissionIsExplainedWithoutListening() {
        voice.refused()

        assertTrue(ears.rounds.isEmpty())
        assertEquals(VoiceState(problem = VoiceProblem.NO_PERMISSION), voice.state)
    }

    @Test
    fun anAnswerIsReadAloudUntilItFinishes() {
        voice.answer("It is six o'clock.", VoiceLanguage.ENGLISH)

        assertEquals(listOf("It is six o'clock." to "en-IN"), mouth.said)
        assertTrue(voice.state.speaking)

        mouth.rounds.last()(MouthEvent.FINISHED)

        assertEquals(VoiceState(), voice.state)
    }

    @Test
    fun stopSilencesAtOnce() {
        voice.answer("a long answer", VoiceLanguage.ENGLISH)

        voice.stopSpeaking()

        assertFalse(mouth.talking)
        assertFalse(voice.state.speaking)
    }

    @Test
    fun theEndOfAnEarlierAnswerDoesNotEndTheNewOne() {
        voice.answer("first", VoiceLanguage.ENGLISH)
        voice.answer("second", VoiceLanguage.ENGLISH)

        mouth.rounds.first()(MouthEvent.FINISHED)

        assertTrue(voice.state.speaking)
    }

    @Test
    fun aMissingVoiceIsReported() {
        voice.answer("نمستے", VoiceLanguage.URDU)

        mouth.rounds.last()(MouthEvent.NO_VOICE)

        assertEquals(VoiceState(problem = VoiceProblem.NO_VOICE), voice.state)
    }

    @Test
    fun openingTheMicrophoneStopsTheAppTalkingSoItCannotHearItself() {
        voice.answer("a long answer", VoiceLanguage.ENGLISH)

        voice.listen(VoiceLanguage.ENGLISH)

        assertFalse(mouth.talking)
        assertFalse(voice.state.speaking)
        assertTrue(voice.state.listening)
    }

    @Test
    fun anAnswerArrivingWhileListeningIsNotRead() {
        voice.listen(VoiceLanguage.ENGLISH)

        voice.answer("late answer", VoiceLanguage.ENGLISH)

        assertTrue(mouth.said.isEmpty())
    }

    @Test
    fun anEmptyAnswerIsNotRead() {
        voice.answer(" ** ", VoiceLanguage.ENGLISH)

        assertTrue(mouth.said.isEmpty())
        assertFalse(voice.state.speaking)
    }

    @Test
    fun leavingTheAppClosesTheMicrophoneAndStaysQuietUntilReturn() {
        voice.listen(VoiceLanguage.ENGLISH)

        voice.leave()
        voice.answer("said to nobody", VoiceLanguage.ENGLISH)
        voice.listen(VoiceLanguage.ENGLISH)

        assertFalse(ears.open)
        assertEquals(1, ears.rounds.size)
        assertTrue(mouth.said.isEmpty())
        assertEquals(VoiceState(), voice.state)

        voice.comeBack()
        voice.answer("hello again", VoiceLanguage.ENGLISH)

        assertEquals(1, mouth.said.size)
    }

    @Test
    fun anOldProblemCanBeCleared() {
        voice.refused()

        voice.clearProblem()

        assertNull(voice.state.problem)
    }
}
