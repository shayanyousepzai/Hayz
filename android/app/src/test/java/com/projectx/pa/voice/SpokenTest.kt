package com.projectx.pa.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenTest {

    @Test
    fun spokenWordsInAnEmptyBoxAreSentAtOnce() {
        assertEquals(Spoken("what is the time", send = true), takeSpoken("  ", "what is the time"))
    }

    @Test
    fun spokenWordsNeverThrowAwayWhatWasBeingTyped() {
        assertEquals(Spoken("tell Ali I am late", send = false), takeSpoken("tell Ali ", "I am late"))
    }
}
