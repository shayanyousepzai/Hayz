package com.projectx.pa.wake

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Hey Z" (D-040, D-057). */
class WakePhraseTest {

    @Test
    fun theKeywordFileInTheAppMatchesTheWakePhrase() {
        assertEquals(wakeKeywords(), File("src/main/assets/wake/keywords.txt").readText())
    }

    @Test
    fun heyZeeAndHeyZedBothWake() {
        assertEquals(listOf("HH EY1 Z IY1 @HEY_Z", "HH EY1 Z EH1 D @HEY_Z"), wakeKeywords().trim().lines())
    }

    @Test
    fun theBuildChecksEverySoundOfThePhrase() {
        // The build refuses a model that does not know one of these sounds (fetchWakeModel).
        val build = File("build.gradle.kts").readText()
        val listed = Regex("""sounds = setOf\(([^)]*)\)""").find(build)!!.groupValues[1]
            .split(',').map { it.trim().trim('"') }.toSet()
        assertEquals(WAKE_SOUND_UNITS, listed)
    }

    @Test
    fun onlyTheWakePhraseWakes() {
        assertTrue(isNewWake(WAKE_KEYWORD, nowMs = 10_000, lastWakeMs = null))
        assertFalse(isNewWake("LIGHT_UP", nowMs = 10_000, lastWakeMs = null))
        assertFalse(isNewWake("", nowMs = 10_000, lastWakeMs = null))
    }

    @Test
    fun aSecondHitStraightAfterIsTheSameWake() {
        assertFalse(isNewWake(WAKE_KEYWORD, nowMs = 10_500, lastWakeMs = 10_000))
        assertTrue(isNewWake(WAKE_KEYWORD, nowMs = 10_000 + WAKE_GAP_MS, lastWakeMs = 10_000))
    }

    @Test
    fun spottingNeedsHandsFreeOnAndTheMicrophoneAllowed() {
        assertTrue(shouldSpot(handsFreeOn = true, micAllowed = true, hayzUsingMic = false))
        assertFalse(shouldSpot(handsFreeOn = false, micAllowed = true, hayzUsingMic = false))
        assertFalse(shouldSpot(handsFreeOn = true, micAllowed = false, hayzUsingMic = false))
    }

    @Test
    fun spottingPausesWhileHayzListensOrTalks() {
        assertFalse(shouldSpot(handsFreeOn = true, micAllowed = true, hayzUsingMic = true))
    }
}
