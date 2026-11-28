package com.projectx.pa.ui.cat

import com.projectx.pa.R
import com.projectx.pa.connection.SetupProgress
import com.projectx.pa.health.HealthState
import com.projectx.pa.ui.theme.MascotState
import org.junit.Assert.assertEquals
import org.junit.Test

class CatMoodTest {

    @Test
    fun waitingCatIsReady() {
        assertEquals(CatMood(MascotState.IDLE, R.string.cat_ready), catMood(HealthState.ONLINE, resting = false))
    }

    @Test
    fun catIsNotOfflineBeforeACheckSaysSo() {
        for (state in listOf(HealthState.NOT_CHECKED, HealthState.CHECKING)) {
            assertEquals(MascotState.IDLE, catMood(state, resting = false).pose)
        }
    }

    @Test
    fun unreachableServerShowsTheOfflineCat() {
        assertEquals(CatMood(MascotState.OFFLINE, R.string.cat_offline), catMood(HealthState.OFFLINE, resting = false))
    }

    @Test
    fun untouchedCatSleeps() {
        assertEquals(CatMood(MascotState.SLEEPING, R.string.cat_sleeping), catMood(HealthState.ONLINE, resting = true))
    }

    @Test
    fun offlineWinsOverSleeping() {
        assertEquals(MascotState.OFFLINE, catMood(HealthState.OFFLINE, resting = true).pose)
    }

    @Test
    fun theFirstSetUpExcitesTheCat() {
        assertEquals(CatMood(MascotState.EXCITED, R.string.cat_all_set), setupMood(SetupProgress.CONNECTED_FIRST))
        assertEquals(CatMood(MascotState.IDLE, R.string.cat_all_set), setupMood(SetupProgress.CONNECTED))
    }

    @Test
    fun aFailedSetUpShowsTheErrorCatWithWhatFailed() {
        assertEquals(CatMood(MascotState.ERROR, R.string.cat_bad_code), setupMood(SetupProgress.BAD_CODE))
        assertEquals(CatMood(MascotState.ERROR, R.string.cat_unreachable), setupMood(SetupProgress.UNREACHABLE))
        assertEquals(CatMood(MascotState.ERROR, R.string.cat_failed), setupMood(SetupProgress.FAILED))
    }

    @Test
    fun theSetUpCatWaitsOrShowsItIsConnecting() {
        assertEquals(CatMood(MascotState.IDLE, R.string.cat_ready), setupMood(SetupProgress.WAITING))
        assertEquals(CatMood(MascotState.IDLE, R.string.cat_connecting), setupMood(SetupProgress.CONNECTING))
    }

    @Test
    fun theCatRestsAfterTwoMinutes() {
        assertEquals(120_000L, REST_AFTER_MS)
    }
}
