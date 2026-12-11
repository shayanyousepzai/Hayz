package com.projectx.pa.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechTextTest {

    @Test
    fun englishLettersAreReadInIndianEnglishWhateverWasChosen() {
        for (chosen in VoiceLanguage.entries) {
            assertEquals("en-IN", speechTagFor("Kal subah 6 baje alarm lagaun?", chosen))
        }
    }

    @Test
    fun hindiLettersAreReadInHindi() {
        assertEquals("hi-IN", speechTagFor("अभी छह बजे हैं", VoiceLanguage.ENGLISH))
    }

    @Test
    fun urduIsToldApartFromArabicByItsLetters() {
        assertEquals("ur-IN", speechTagFor("ابھی چھ بجے ہیں", VoiceLanguage.ENGLISH))
        assertEquals("ar-SA", speechTagFor("الساعة السادسة الآن", VoiceLanguage.ENGLISH))
    }

    @Test
    fun arabicLettersWithNoClueFollowTheChosenLanguage() {
        assertEquals("ur-IN", speechTagFor("سلام", VoiceLanguage.URDU))
        assertEquals("ar-SA", speechTagFor("سلام", VoiceLanguage.ARABIC))
    }

    @Test
    fun theScriptUsedMostWins() {
        assertEquals("hi-IN", speechTagFor("आपका OTP यहाँ नहीं है, ठीक है", VoiceLanguage.ENGLISH))
        assertEquals("en-IN", speechTagFor("The Hindi word for water is पानी.", VoiceLanguage.HINDI))
    }

    @Test
    fun textWithNoLettersFollowsTheChosenLanguage() {
        assertEquals("hi-IN", speechTagFor("6:30", VoiceLanguage.HINDI))
    }

    @Test
    fun formattingMarksAreNotReadOut() {
        assertEquals(
            "Shopping: milk and eggs",
            readable("## Shopping:\n* **milk** and `eggs`"),
        )
        assertEquals("5 * 3 is 15", readable("5 * 3 is 15"))
    }

    @Test
    fun linksAreReadAsTheirWordsOrAsALink() {
        assertEquals("See the guide for steps.", readable("See [the guide](https://example.com/guide) for steps."))
        assertEquals("Open a link to pay.", readable("Open https://example.com/pay?x=1 to pay."))
        assertEquals("It is at a link today", readable("It is at www.example.com today"))
    }

    @Test
    fun emojiAreNotReadOut() {
        assertEquals("Done! Timer set for 5 minutes.", readable("Done! \u23F0 Timer set for 5 minutes. \uD83D\uDE0A"))
        assertEquals("Nice work", readable("Nice work \uD83D\uDC4D\uD83C\uDFFD"))
        assertEquals("Hello", readable("\uD83D\uDC68\u200D\uD83D\uDCBB Hello"))
    }

    @Test
    fun hindiUrduAndArabicLettersAreKept() {
        assertEquals("अभी छह बजे हैं", readable("अभी छह बजे हैं"))
        assertEquals("ابھی چھ بجے ہیں", readable("ابھی چھ بجے ہیں"))
    }

    @Test
    fun aLongAnswerIsCutIntoPartsAtSentenceEnds() {
        val text = "One two three. Four five six. Seven eight nine."

        val parts = speechParts(text, 20)

        assertEquals(listOf("One two three.", "Four five six.", "Seven eight nine."), parts)
    }

    @Test
    fun aSentenceTooLongForOnePartIsStillReadInFull() {
        val parts = speechParts("abcdefghij".repeat(5), 12)

        assertTrue(parts.all { it.length <= 12 })
        assertEquals("abcdefghij".repeat(5), parts.joinToString(""))
    }

    @Test
    fun aSavedLanguageComesBackAndAnUnknownOneBecomesEnglish() {
        assertEquals(VoiceLanguage.URDU, VoiceLanguage.of("URDU"))
        assertEquals(VoiceLanguage.ENGLISH, VoiceLanguage.of("KLINGON"))
        assertEquals(VoiceLanguage.ENGLISH, VoiceLanguage.of(null))
    }
}
