package com.projectx.pa.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceQualityTest {

    @Test
    fun theListenerWaitsThroughAShortPause() {
        val settings = listenSettings(VoiceLanguage.ENGLISH)

        assertTrue(settings.silenceMs >= 1_500)
        assertTrue(settings.maybeDoneMs <= settings.silenceMs)
        assertTrue(settings.guesses > 1)
    }

    @Test
    fun theListenerMaySwitchToYourOtherLanguagesButNotRepeatTheChosenOne() {
        val urdu = listenSettings(VoiceLanguage.URDU)
        assertEquals(listOf("en-IN", "hi-IN", "ar-SA"), urdu.alsoListenFor)

        // Hinglish and English share one listener, so neither lists it again.
        assertFalse("en-IN" in listenSettings(VoiceLanguage.HINGLISH).alsoListenFor)
    }

    @Test
    fun theWakePhraseAndNameAreExpectedButNoPrivateWords() {
        val hints = listenSettings(VoiceLanguage.ENGLISH).hints
        assertTrue("Hayz" in hints)
        assertTrue("hey z" in hints)
        assertFalse(hints.any { it.isBlank() })
    }

    @Test
    fun theBestReadingIsUsed() {
        assertEquals("call mum", finalWords(listOf("  call mum ", "call mom"), "call"))
    }

    @Test
    fun withNoReadingTheLastShownWordsAreKept() {
        assertEquals("remind me at six", finalWords(emptyList(), " remind me at six "))
        assertEquals("remind me at six", finalWords(listOf("", " "), "remind me at six"))
        assertEquals("remind me at six", finalWords(null, "remind me at six"))
        assertEquals("", finalWords(null, ""))
    }

    private fun voice(
        name: String,
        tag: String = "en-IN",
        quality: Int = 300,
        delay: Int = 300,
        internet: Boolean = false,
        installed: Boolean = true,
    ) = VoiceChoice(name, tag, quality, delay, internet, installed)

    @Test
    fun theBestInstalledVoiceForTheLanguageIsPicked() {
        val voices = listOf(
            voice("plain", quality = 300),
            voice("clear", quality = 400),
            voice("finest-online", quality = 500, internet = true),
            voice("finest-not-downloaded", quality = 500, installed = false),
        )

        assertEquals("clear", bestVoice(voices, "en-IN")?.name)
    }

    @Test
    fun betweenEqualVoicesTheQuickerOneWins() {
        val voices = listOf(voice("slow", delay = 400), voice("quick", delay = 200))

        assertEquals("quick", bestVoice(voices, "en-IN")?.name)
    }

    @Test
    fun theExactRegionComesBeforeAnotherRegion() {
        val voices = listOf(voice("us", tag = "en-US", quality = 500), voice("india", tag = "en-IN", quality = 300))

        assertEquals("india", bestVoice(voices, "en-IN")?.name)
    }

    @Test
    fun anotherRegionIsUsedWhenTheExactOneIsMissing() {
        val voices = listOf(voice("saudi", tag = "ar-SA"), voice("egypt", tag = "ar-EG", quality = 400))

        assertEquals("egypt", bestVoice(voices, "ar-AE")?.name)
    }

    @Test
    fun noSuitableVoiceKeepsThePhonesUsualOne() {
        assertNull(bestVoice(listOf(voice("hindi", tag = "hi-IN")), "ur-IN"))
        assertNull(bestVoice(listOf(voice("online", internet = true)), "en-IN"))
        assertNull(bestVoice(emptyList(), "en-IN"))
    }
}
