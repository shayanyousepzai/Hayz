package com.projectx.pa.ui.cat

import com.projectx.pa.R
import com.projectx.pa.chat.ChatFailure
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
    fun theCatThinksWhileWaitingForAReplyWhateverElseIsTrue() {
        assertEquals(
            CatMood(MascotState.THINKING, R.string.cat_thinking),
            catMood(HealthState.OFFLINE, resting = true, thinking = true, failure = ChatFailure.Other),
        )
    }

    @Test
    fun aFailedMessageShowsTheErrorCatWithWhatFailed() {
        for ((failure, words) in listOf(
            ChatFailure.Unreachable to R.string.cat_unreachable,
            ChatFailure.AiNotAnswering to R.string.cat_ai_not_answering,
            ChatFailure.Quota to R.string.cat_quota,
            ChatFailure.Blocked to R.string.cat_blocked,
            ChatFailure.TooMany(5) to R.string.cat_too_many,
            ChatFailure.NotSetUp to R.string.cat_not_set_up,
            ChatFailure.Other to R.string.cat_failed,
            ChatFailure.AiOff to R.string.cat_failed,
        )) {
            assertEquals(
                CatMood(MascotState.ERROR, words),
                catMood(HealthState.OFFLINE, resting = true, failure = failure),
            )
        }
    }

    @Test
    fun withAiOffTheCatSleepsWhateverElseIsTrue() {
        assertEquals(
            CatMood(MascotState.SLEEPING, R.string.cat_sleeping),
            catMood(HealthState.OFFLINE, resting = false, thinking = true, failure = ChatFailure.Other, aiOff = true),
        )
    }

    @Test
    fun keepingAMessageOnThePhoneIsNotAnError() {
        assertEquals(
            CatMood(MascotState.IDLE, R.string.cat_ready),
            catMood(HealthState.ONLINE, resting = false, failure = ChatFailure.KeptOnPhone),
        )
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

    @Test
    fun theCatListensWhileTheMicrophoneIsOpenWhateverElseIsTrue() {
        assertEquals(
            CatMood(MascotState.LISTENING, R.string.cat_listening),
            catMood(HealthState.OFFLINE, resting = true, failure = ChatFailure.Other, listening = true),
        )
    }

    @Test
    fun theCatSpeaksWhileAnAnswerIsReadAloud() {
        assertEquals(
            CatMood(MascotState.SPEAKING, R.string.cat_speaking),
            catMood(HealthState.ONLINE, resting = true, speaking = true),
        )
    }
}
