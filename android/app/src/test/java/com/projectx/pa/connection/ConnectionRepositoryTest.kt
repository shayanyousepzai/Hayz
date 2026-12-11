package com.projectx.pa.connection

import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.projectx.pa.voice.VoiceLanguage

class ConnectionRepositoryTest {

    private class MemoryStore : ConnectionStore {
        var saved = SavedConnection()
        var broken = false
        override suspend fun read() = saved
        override suspend fun update(change: (SavedConnection) -> SavedConnection) {
            if (broken) throw IOException("disk")
            saved = change(saved)
        }
    }

    /** Stands in for the phone's key store: reversible, and visibly not the plain text. */
    private class ReversingBox : SecretBox {
        override fun seal(secret: String) = "sealed:" + secret.reversed()
        override fun open(sealed: String) =
            if (sealed.startsWith("sealed:")) sealed.removePrefix("sealed:").reversed() else null
    }

    private class PretendServer : ServerApi {
        var answer: PairResult = PairResult.Connected("key-one")
        var reachable = true
        val paired = mutableListOf<Pair<String, String>>()
        val unpaired = mutableListOf<Pair<String, String>>()
        override fun pair(address: String, code: String): PairResult {
            paired += address to code
            return answer
        }
        override fun unpair(address: String, token: String): Boolean {
            unpaired += address to token
            return reachable
        }
        val signedIn = mutableListOf<Pair<String, String>>()
        override fun signIn(address: String, idToken: String): PairResult {
            signedIn += address to idToken
            return answer
        }
    }

    private val store = MemoryStore()
    private val server = PretendServer()
    private val repository = ConnectionRepository(store, ReversingBox(), server)

    private fun <T> run(block: suspend ConnectionRepository.() -> T): T = runBlocking { repository.block() }

    @Test
    fun aNewPhoneIsNotSetUpOrWelcomed() {
        val info = run { info() }

        assertEquals(ConnectionInfo(DEFAULT_SERVER_ADDRESS, setUp = false, welcomed = false), info)
    }

    @Test
    fun theFirstSetUpStoresTheKeyLocked() {
        val result = run { setUp("ABCDEFGH") }

        assertEquals(SetUpResult.Connected(firstTime = true), result)
        assertEquals("sealed:eno-yek", store.saved.sealedToken)
        assertTrue(run { info() }.setUp)
        assertEquals(listOf(DEFAULT_SERVER_ADDRESS to "ABCDEFGH"), server.paired)
    }

    @Test
    fun settingUpAgainIsNotTheFirstTime() {
        run { setUp("ABCDEFGH") }
        run { disconnect() }

        assertEquals(SetUpResult.Connected(firstTime = false), run { setUp("ABCDEFGH") })
    }

    @Test
    fun anIncompleteCodeIsNotSentToTheServer() {
        assertEquals(SetUpResult.BadCode, run { setUp("ABC") })
        assertTrue(server.paired.isEmpty())
    }

    @Test
    fun onlyLettersAndDigitsAreEverSentAsACode() {
        assertEquals(SetUpResult.BadCode, run { setUp("AB\"}{\"CD") })
        assertEquals(SetUpResult.BadCode, run { setUp("abcdefgh") })
        assertTrue(server.paired.isEmpty())
    }

    @Test
    fun aFailedSetUpKeepsTheOldKey() {
        run { setUp("ABCDEFGH") }
        for ((answer, expected) in listOf(
            PairResult.BadCode to SetUpResult.BadCode,
            PairResult.Unreachable to SetUpResult.Unreachable,
            PairResult.Failed to SetUpResult.Failed,
        )) {
            server.answer = answer

            assertEquals(expected, run { setUp("ABCDEFGH") })
            assertEquals("sealed:eno-yek", store.saved.sealedToken)
        }
    }

    @Test
    fun aKeyThatCannotBeSavedIsAFailure() {
        store.broken = true

        assertEquals(SetUpResult.Failed, run { setUp("ABCDEFGH") })
    }

    @Test
    fun aKeyThatCannotBeOpenedCountsAsNotSetUp() {
        store.saved = SavedConnection(sealedToken = "from another phone")

        assertFalse(run { info() }.setUp)
    }

    @Test
    fun disconnectingTellsTheServerAndForgetsTheKey() {
        run { setUp("ABCDEFGH") }

        assertEquals(DisconnectResult.SERVER_TOLD, run { disconnect() })
        assertEquals(listOf(DEFAULT_SERVER_ADDRESS to "key-one"), server.unpaired)
        assertNull(store.saved.sealedToken)
    }

    @Test
    fun disconnectingForgetsTheKeyEvenWhenTheServerCannotBeTold() {
        run { setUp("ABCDEFGH") }
        server.reachable = false

        assertEquals(DisconnectResult.ONLY_FORGOTTEN, run { disconnect() })
        assertNull(store.saved.sealedToken)
    }

    @Test
    fun changingTheAddressDisconnectsFromTheOldServerAndNeverSendsItsKeyToTheNewOne() {
        run { setUp("ABCDEFGH") }

        val change = run { changeAddress("https://pa.example.com/") }

        assertEquals(AddressChange.Changed(DisconnectResult.SERVER_TOLD), change)
        assertEquals(listOf(DEFAULT_SERVER_ADDRESS to "key-one"), server.unpaired)
        assertEquals("https://pa.example.com", store.saved.address)
        assertNull(store.saved.sealedToken)
    }

    @Test
    fun changingTheAddressBeforeSetUpHasNothingToDisconnect() {
        assertEquals(AddressChange.Changed(null), run { changeAddress("https://pa.example.com") })
        assertTrue(server.unpaired.isEmpty())
    }

    @Test
    fun theSameOrABadAddressChangesNothing() {
        run { setUp("ABCDEFGH") }

        assertEquals(AddressChange.Unchanged, run { changeAddress("$DEFAULT_SERVER_ADDRESS/") })
        assertEquals(AddressChange.Invalid, run { changeAddress("http://pa.example.com") })
        assertEquals("sealed:eno-yek", store.saved.sealedToken)
        assertTrue(server.unpaired.isEmpty())
    }

    @Test
    fun theAddressAndKeyAreHandedOverOnlyWhenSetUp() {
        assertNull(run { credentials() })

        run { setUp("ABCDEFGH") }

        assertEquals(Credentials(DEFAULT_SERVER_ADDRESS, "key-one"), run { credentials() })
        assertFalse(run { credentials() }.toString().contains("key-one"))
    }

    @Test
    fun aKeyTheServerRefusesIsForgotten() {
        run { setUp("ABCDEFGH") }

        run { keyRejected("key-one") }

        assertNull(store.saved.sealedToken)
    }

    @Test
    fun aRefusalOfAnOlderKeyDoesNotForgetTheNewOne() {
        run { setUp("ABCDEFGH") }

        run { keyRejected("some earlier key") }

        assertEquals("sealed:eno-yek", store.saved.sealedToken)
    }

    @Test
    fun theWelcomeIsRemembered() {
        run { markWelcomed() }

        assertTrue(run { info() }.welcomed)
    }

    @Test
    fun aiStartsOnAndTheSwitchIsRemembered() {
        assertTrue(run { info() }.aiOn)

        run { setAi(false) }
        assertFalse(run { info() }.aiOn)
        assertFalse(run { aiOn() })

        run { setAi(true) }
        assertTrue(run { aiOn() })
    }

    @Test
    fun theAiNoticeIsAskedOnceAndRemembered() {
        assertFalse(run { info() }.aiNoticeSeen)

        run { acceptAiNotice() }

        assertTrue(run { info() }.aiNoticeSeen)
    }

    @Test
    fun deletingEverythingAsksTheAiNoticeAgain() {
        run { acceptAiNotice() }

        run { forgetEverything() }

        assertFalse(run { info() }.aiNoticeSeen)
    }

    @Test
    fun answersAreReadAloudAndEnglishIsSpokenUntilChanged() {
        val info = run { info() }

        assertTrue(info.readAloud)
        assertEquals(VoiceLanguage.ENGLISH, info.voiceLanguage)
    }

    @Test
    fun theVoiceChoicesAreRemembered() {
        run { setVoiceLanguage(VoiceLanguage.URDU) }
        run { setReadAloud(false) }

        val info = run { info() }

        assertEquals(VoiceLanguage.URDU, info.voiceLanguage)
        assertFalse(info.readAloud)
    }

    @Test
    fun deletingEverythingResetsTheVoiceChoices() {
        run { setVoiceLanguage(VoiceLanguage.HINDI) }
        run { setReadAloud(false) }

        run { forgetEverything() }

        assertTrue(run { info() }.readAloud)
        assertEquals(VoiceLanguage.ENGLISH, run { info() }.voiceLanguage)
    }

    @Test
    fun theServerIsAskedIfItIsThere() {
        val asked = mutableListOf<String>()

        assertEquals(true, run { checkServer { asked += it; true } })
        assertEquals(false, run { checkServer { false } })
        assertEquals(listOf(DEFAULT_SERVER_ADDRESS), asked)
    }

    @Test
    fun withAiOffTheServerIsNotAskedIfItIsThere() {
        run { setAi(false) }
        var asked = false

        assertNull(run { checkServer { asked = true; true } })
        assertFalse(asked)
    }

    @Test
    fun withAiOffSetUpSendsNothing() {
        run { setAi(false) }

        assertEquals(SetUpResult.Failed, run { setUp("ABCDEFGH") })
        assertTrue(server.paired.isEmpty())
    }

    @Test
    fun withAiOffDisconnectingOnlyForgetsTheKey() {
        run { setUp("ABCDEFGH") }
        run { setAi(false) }

        assertEquals(DisconnectResult.ONLY_FORGOTTEN, run { disconnect() })
        assertTrue(server.unpaired.isEmpty())
        assertNull(store.saved.sealedToken)
    }

    @Test
    fun withAiOffChangingTheAddressSendsNothing() {
        run { setUp("ABCDEFGH") }
        run { setAi(false) }

        val change = run { changeAddress("https://pa.example.com") }

        assertEquals(AddressChange.Changed(DisconnectResult.ONLY_FORGOTTEN), change)
        assertTrue(server.unpaired.isEmpty())
        assertFalse(store.saved.aiOn)
    }

    @Test
    fun forgettingEverythingTellsTheServerAndStartsTheSettingsAgain() {
        run { changeAddress("https://pa.example.com") }
        run { setUp("ABCDEFGH") }

        assertEquals(DisconnectResult.SERVER_TOLD, run { forgetEverything() })

        assertEquals(listOf("https://pa.example.com" to "key-one"), server.unpaired)
        // Welcomed stays true, so Setup does not jump onto the screen straight after deleting.
        assertEquals(SavedConnection(welcomed = true), store.saved)
    }

    @Test
    fun forgettingEverythingWhenNotConnectedSendsNothing() {
        run { changeAddress("https://pa.example.com") }

        assertNull(run { forgetEverything() })

        assertTrue(server.unpaired.isEmpty())
        assertEquals(SavedConnection(welcomed = true), store.saved)
    }

    @Test
    fun forgettingEverythingSaysWhenTheServerCouldNotBeTold() {
        run { setUp("ABCDEFGH") }
        server.reachable = false

        assertEquals(DisconnectResult.ONLY_FORGOTTEN, run { forgetEverything() })
        assertNull(store.saved.sealedToken)
    }

    @Test
    fun forgettingEverythingWithAiOffSendsNothingAndLeavesAiOff() {
        run { setUp("ABCDEFGH") }
        run { setAi(false) }

        assertEquals(DisconnectResult.ONLY_FORGOTTEN, run { forgetEverything() })

        assertTrue(server.unpaired.isEmpty())
        assertEquals(SavedConnection(welcomed = true, aiOn = false), store.saved)
    }

    @Test
    fun signingInWithGoogleOrEmailStoresTheKeyLocked() {
        val result = run { signIn("head.body.signature") }

        assertEquals(SetUpResult.Connected(firstTime = true), result)
        assertEquals("sealed:eno-yek", store.saved.sealedToken)
        assertEquals(listOf(DEFAULT_SERVER_ADDRESS to "head.body.signature"), server.signedIn)
    }

    @Test
    fun aRefusedSignInKeepsNoKey() {
        server.answer = PairResult.BadCode

        assertEquals(SetUpResult.BadCode, run { signIn("head.body.signature") })
        assertNull(store.saved.sealedToken)
    }

    @Test
    fun noSignInIsSentWhileAiIsOff() {
        run { setAi(false) }

        assertEquals(SetUpResult.Failed, run { signIn("head.body.signature") })
        assertTrue(server.signedIn.isEmpty())
    }

    @Test
    fun aNewPhoneStartsWithTheOnlineServer() {
        assertTrue(DEFAULT_SERVER_ADDRESS.startsWith("https://"))
    }
}
