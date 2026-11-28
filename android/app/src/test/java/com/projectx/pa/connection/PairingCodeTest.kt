package com.projectx.pa.connection

import org.junit.Assert.assertEquals
import org.junit.Test

class PairingCodeTest {

    @Test
    fun typedCodesAreCapitalisedAndStrippedOfDashesAndSpaces() {
        assertEquals("ABCD2345", cleanCode(" abcd-23 45 "))
    }

    @Test
    fun onlyLatinLettersAndDigitsAreKept() {
        assertEquals("AB12", cleanCode("a.b_ع1é2"))
    }

    @Test
    fun aCodeStopsAtEightCharacters() {
        assertEquals("ABCDEFGH", cleanCode("ABCDEFGHJK"))
    }
}
