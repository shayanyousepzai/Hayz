package com.projectx.pa.connection

import com.projectx.pa.health.HealthState
import org.junit.Assert.assertEquals
import org.junit.Test

class LinkStatusTest {

    @Test
    fun aPhoneThatIsNotSetUpSaysSoWhateverTheServerDoes() {
        for (health in HealthState.entries) {
            assertEquals(LinkStatus.SETUP_NEEDED, linkStatus(setUp = false, health = health))
        }
    }

    @Test
    fun withAiOffTheLabelSaysSoWhateverElseIsTrue() {
        for (health in HealthState.entries) {
            for (setUp in listOf(true, false)) {
                assertEquals(LinkStatus.AI_OFF, linkStatus(setUp, health, aiOn = false))
            }
        }
    }

    @Test
    fun aSetUpPhoneShowsWhetherTheServerAnswers() {
        assertEquals(LinkStatus.ONLINE, linkStatus(true, HealthState.ONLINE))
        assertEquals(LinkStatus.OFFLINE, linkStatus(true, HealthState.OFFLINE))
        assertEquals(LinkStatus.CHECKING, linkStatus(true, HealthState.CHECKING))
        assertEquals(LinkStatus.NOT_CHECKED, linkStatus(true, HealthState.NOT_CHECKED))
    }
}
