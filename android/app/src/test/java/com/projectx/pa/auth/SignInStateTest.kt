package com.projectx.pa.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SignInStateTest {

    @Test
    fun emailsAreCheckedRoughlyOnThePhone() {
        assertTrue(looksLikeEmail("person@example.com"))
        assertTrue(looksLikeEmail("  person@example.co.in "))
        for (bad in listOf("", "person", "person@", "@example.com", "person@example", "a b@example.com")) {
            assertFalse(bad, looksLikeEmail(bad))
        }
    }

    @Test
    fun everyFirebaseAnswerHasAMessage() {
        assertEquals(SignInProgress.VERIFY_EMAIL, AuthOutcome.VerifyEmail("a@b.co").toProgress())
        assertEquals(SignInProgress.WRONG_DETAILS, AuthOutcome.WrongDetails.toProgress())
        assertEquals(SignInProgress.NOT_SET_UP, AuthOutcome.NotSetUp.toProgress())
    }

    @Test
    fun onlyFinishedSignInsAreDone() {
        assertTrue(SignInState(SignInProgress.DONE).done)
        assertTrue(SignInState(SignInProgress.DONE_FIRST).done)
        assertFalse(SignInState(SignInProgress.VERIFY_EMAIL).done)
    }

    @Test
    fun theProofIsNeverPrinted() {
        assertFalse(AuthOutcome.Proof("secret.token.here").toString().contains("secret"))
    }
}
