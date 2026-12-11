package com.projectx.pa.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The spoken yes (D-034). */
class ConfirmTest {

    private class FakeEars : Ears {
        val rounds = mutableListOf<(EarEvent) -> Unit>()
        var open = false

        override fun listen(language: VoiceLanguage, on: (EarEvent) -> Unit) {
            open = true
            rounds += on
        }

        override fun stop() {
            open = false
        }

        fun report(event: EarEvent) = rounds.last()(event)
    }

    private class FakeMouth : Mouth {
        val said = mutableListOf<String>()
        val rounds = mutableListOf<(MouthEvent) -> Unit>()

        override fun say(text: String, tag: String, on: (MouthEvent) -> Unit) {
            said += text
            rounds += on
        }

        override fun stop() = Unit

        fun finish(event: MouthEvent = MouthEvent.FINISHED) = rounds.last()(event)
    }

    private val ears = FakeEars()
    private val mouth = FakeMouth()
    private val heardAsMessage = mutableListOf<String>()
    private val answers = mutableListOf<SpokenAnswer>()
    private val voice = Voice(ears, mouth, heard = { heardAsMessage += it }, onChange = {})

    private fun ask() = voice.confirm("Call Ali, number ending 4 2?", VoiceLanguage.ENGLISH) { answers += it }

    @Test
    fun onlyAClearYesIsAYes() {
        for (yes in listOf("yes", " Yes. ", "yes please", "Yeah", "haan", "haan ji", "हाँ", "हां", "ہاں", "جی ہاں", "نعم")) {
            assertEquals(yes, SpokenAnswer.YES, spokenAnswer(yes))
        }
        for (no in listOf("no", "No!", "cancel", "stop", "nahi", "नहीं", "نہیں", "لا")) {
            assertEquals(no, SpokenAnswer.NO, spokenAnswer(no))
        }
        for (doubt in listOf("", "yes no", "yesterday", "yes but later", "ok maybe", "call him", "ha ha", "no yes")) {
            assertEquals(doubt, SpokenAnswer.UNCLEAR, spokenAnswer(doubt))
        }
    }

    @Test
    fun theMicrophoneOpensOnlyAfterTheQuestionEnds() {
        ask()

        assertEquals(listOf("Call Ali, number ending 4 2?"), mouth.said)
        assertTrue(voice.state.speaking)
        assertFalse(ears.open)

        mouth.finish()

        assertTrue(ears.open)
        assertTrue(voice.state.listening)
        assertTrue(voice.state.confirming)
    }

    @Test
    fun aYesCountsOnce() {
        ask()
        mouth.finish()

        ears.report(EarEvent.Heard("yes"))
        ears.report(EarEvent.Heard("yes"))

        assertEquals(listOf(SpokenAnswer.YES), answers)
        assertFalse(ears.open)
        assertTrue(heardAsMessage.isEmpty())
        assertEquals(VoiceState(), voice.state)
    }

    @Test
    fun aHalfHeardYesIsNotAYes() {
        ask()
        mouth.finish()

        ears.report(EarEvent.Heard("yes", sure = false))

        assertEquals(listOf(SpokenAnswer.UNCLEAR), answers)
        assertFalse(ears.open)
    }

    @Test
    fun silenceOrTroubleCancelsWithoutASecondTry() {
        ask()
        mouth.finish()

        ears.report(EarEvent.Failed(VoiceProblem.NOT_HEARD))

        assertEquals(listOf(SpokenAnswer.UNCLEAR), answers)
        assertEquals(1, ears.rounds.size)
        assertFalse(ears.open)
    }

    @Test
    fun aQuestionThatCannotBeSpokenIsLeftToTheButtons() {
        ask()

        mouth.finish(MouthEvent.NO_VOICE)

        assertTrue(ears.rounds.isEmpty())
        assertTrue(answers.isEmpty())
        assertEquals(VoiceProblem.NO_VOICE, voice.state.problem)
    }

    @Test
    fun stoppingTheQuestionOrLeavingTheAppGivesNoAnswer() {
        ask()
        voice.stopSpeaking()
        mouth.finish()

        assertTrue(ears.rounds.isEmpty())

        ask()
        mouth.finish()
        voice.leave()
        ears.report(EarEvent.Heard("yes"))

        assertTrue(answers.isEmpty())
        assertFalse(ears.open)
    }

    @Test
    fun cancellingWhileItListensGivesNoAnswer() {
        ask()
        mouth.finish()

        voice.cancel()
        ears.report(EarEvent.Heard("yes"))

        assertTrue(answers.isEmpty())
        assertEquals(VoiceState(), voice.state)
    }

    @Test
    fun wordsSpokenAfterwardsAreAnOrdinaryMessageAgain() {
        ask()
        mouth.finish()
        ears.report(EarEvent.Heard("no"))

        voice.listen(VoiceLanguage.ENGLISH)
        ears.report(EarEvent.Heard("yes"))

        assertEquals(listOf(SpokenAnswer.NO), answers)
        assertEquals(listOf("yes"), heardAsMessage)
    }

    @Test
    fun aHiddenAppAsksNothing() {
        voice.leave()

        ask()

        assertTrue(mouth.said.isEmpty())
    }
}
