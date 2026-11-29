package com.projectx.pa.contacts

import org.junit.Assert.assertEquals
import org.junit.Test

class ContactMatchTest {

    private val ali = Contact("Ali Khan", "+91 98765 43210", "Mobile")
    private val alia = Contact("Alia Shah", "+91 99999 00011", "Mobile")
    private val mum = Contact("Mum", "9876501234", "Mobile")
    private val mumWork = Contact("Mum", "0194 245 0000", "Work")
    private val sana = Contact("Sana Ali", "+91 90000 00077", null)
    private val urdu = Contact("امی", "+91 90000 00088", null)
    private val all = listOf(ali, alia, mum, mumWork, sana, urdu)

    private fun find(name: String, among: List<Contact> = all) = matchContacts(name, among)

    @Test
    fun aFullNameFindsThatPersonWhateverTheCapitalsAndSpaces() {
        assertEquals(listOf(ali), find("  ali   khan "))
    }

    @Test
    fun aWholeWordFindsEveryoneWithThatWordAndNotLongerOnes() {
        assertEquals(listOf(ali, sana), find("Ali"))
    }

    @Test
    fun theStartOfAWordIsTriedOnlyWhenNoWholeWordFits() {
        assertEquals(listOf(alia), find("Alia"))
        assertEquals(listOf(alia), find("Sha"))
    }

    @Test
    fun someoneNamedExactlyThatComesBeforeLongerNames() {
        val justAli = Contact("Ali", "+91 90000 00001", null)

        assertEquals(listOf(justAli), find("ali", all + justAli))
    }

    @Test
    fun everyNumberOfAPersonIsOffered() {
        assertEquals(listOf(mum, mumWork), find("mum"))
    }

    @Test
    fun theSameNumberWrittenTwoWaysIsOfferedOnce() {
        val again = Contact("Mum", "+91 98765 01234", "Mobile")

        assertEquals(listOf(mum), find("mum", listOf(mum, again)))
    }

    @Test
    fun namesInOtherScriptsMatch() {
        assertEquals(listOf(urdu), find("امی"))
    }

    @Test
    fun nobodyIsGuessed() {
        assertEquals(emptyList<Contact>(), find("Bilal"))
        assertEquals(emptyList<Contact>(), find("  ?! "))
        // Part of the middle of a word is not a match.
        assertEquals(emptyList<Contact>(), find("han"))
    }

    @Test
    fun theEndOfANumberIsItsLastTwoDigits() {
        assertEquals("10", numberEnding("+91 98765 43210"))
        assertEquals("34", numberEnding("(987) 650-1234"))
        assertEquals("7", numberEnding("7"))
    }
}
