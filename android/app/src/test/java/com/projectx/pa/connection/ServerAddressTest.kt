package com.projectx.pa.connection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerAddressTest {

    @Test
    fun theLocalTestingAddressIsAllowed() {
        assertEquals("http://127.0.0.1:8000", parseServerAddress("http://127.0.0.1:8000"))
    }

    @Test
    fun anOnlineAddressMustBeSecure() {
        assertEquals("https://pa.example.com", parseServerAddress("https://pa.example.com"))
        assertNull(parseServerAddress("http://pa.example.com"))
        assertNull(parseServerAddress("http://192.168.1.5:8000"))
        assertNull(parseServerAddress("http://localhost:8000"))
    }

    @Test
    fun spacesAndTrailingSlashesAreTidiedAway() {
        assertEquals("https://pa.example.com:8443/pa", parseServerAddress("  HTTPS://pa.example.com:8443/pa//  "))
    }

    @Test
    fun addressesThatOnlyLookLocalAreRefused() {
        assertNull(parseServerAddress("http://127.0.0.1.example.com"))
        assertNull(parseServerAddress("http://127.0.0.1@example.com"))
        assertNull(parseServerAddress("http://example.com#127.0.0.1"))
    }

    @Test
    fun addressesWithExtrasOrWithoutAServerAreRefused() {
        for (bad in listOf(
            "", "   ", "pa.example.com", "ftp://pa.example.com", "https://", "https:///path",
            "https://user:pass@pa.example.com", "https://pa.example.com?x=1", "https://pa.example.com#x",
            "https://pa example.com", "https://pa.example.com:99999",
        )) {
            assertNull(bad, parseServerAddress(bad))
        }
    }
}
