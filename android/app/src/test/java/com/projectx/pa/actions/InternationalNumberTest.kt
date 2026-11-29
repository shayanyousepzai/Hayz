package com.projectx.pa.actions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** WhatsApp wants a number with its country code, digits only. */
class InternationalNumberTest {

    private val none: (String) -> String? = { null }

    @Test
    fun aNumberWrittenWithItsCountryCodeIsUsedAsWritten() {
        assertEquals("15550104210", internationalDigits("+1 (555) 010-4210", none))
        assertEquals("919876543210", internationalDigits(" +91 98765 43210 ", none))
    }

    @Test
    fun aLocalNumberGetsItsCountryCodeFromThePhone() {
        assertEquals("919876543210", internationalDigits("098765 43210") { "+919876543210" })
    }

    @Test
    fun aNumberThatCannotBeCompletedIsNotGuessed() {
        assertNull(internationalDigits("43210", none))
        assertNull(internationalDigits("+", none))
    }
}
