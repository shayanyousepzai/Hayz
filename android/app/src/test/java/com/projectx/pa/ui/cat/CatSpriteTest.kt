package com.projectx.pa.ui.cat

import com.projectx.pa.ui.theme.MascotState
import java.io.File
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CatSpriteTest {

    @Test
    fun aRepeatingPoseGoesBackToItsFirstFrame() {
        assertEquals(1, MascotState.IDLE.frameAfter(0))
        assertEquals(0, MascotState.IDLE.frameAfter(MascotState.IDLE.frameCount - 1))
    }

    @Test
    fun aPoseThatPlaysOnceStopsOnItsLastFrame() {
        assertEquals(1, MascotState.EXCITED.frameAfter(0))
        assertNull(MascotState.EXCITED.frameAfter(MascotState.EXCITED.frameCount - 1))
    }

    @Test
    fun theCatIsTheLargestWholeMultipleOfTheArtThatFits() {
        assertEquals(440, catPixelSize(targetPx = 462f, minPx = 231f))
        assertEquals(440, catPixelSize(targetPx = 440f, minPx = 231f))
    }

    @Test
    fun theCatNeverGoesBelowTheSmallestSizeTheBrandAllows() {
        // 231 px is 88 dp on a 420 dpi phone; the next whole multiple of 44 is 264.
        assertEquals(264, catPixelSize(targetPx = 231f, minPx = 231f))
        assertEquals(264, catPixelSize(targetPx = 100f, minPx = 231f))
    }

    @Test
    fun theHomeCatIsLargeWhenThereIsRoom() {
        assertEquals(176, homeCatDp(roomDp = 600f))
        assertEquals(176, homeCatDp(roomDp = 480f))
    }

    @Test
    fun theHomeCatShrinksSoTheButtonsStayInViewAboveTheKeyboard() {
        assertEquals(88, homeCatDp(roomDp = 479f))
        assertEquals(88, homeCatDp(roomDp = 381f))
    }

    @Test
    fun theHomeCatStepsAsideWhenThereIsAlmostNoRoom() {
        // Sideways with very large text, the greeting and buttons come first.
        assertEquals(88, homeCatDp(roomDp = 240f))
        assertEquals(0, homeCatDp(roomDp = 239f))
    }

    // The two tests below guard the copied brand facts against drifting from `branding/`.

    @Test
    fun timingsMatchTheBrandAnimationFiles() {
        for (state in MascotState.entries) {
            val json = File("../../branding/mascot/${state.key}/animation.json").readText()
            val durations = Regex(""""durationsMs"\s*:\s*\[([^\]]*)]""").find(json)!!.groupValues[1]
                .split(",").map { it.trim().toInt() }

            assertEquals(state.key, durations, state.durationsMs)
            assertEquals(state.key, "${state.loops}", Regex(""""loop"\s*:\s*(\w+)""").find(json)!!.groupValues[1])
            assertEquals(
                state.key,
                "${state.restFrame}",
                Regex(""""restFrame"\s*:\s*(\d+)""").find(json)!!.groupValues[1],
            )
        }
    }

    @Test
    fun everyPoseHasFiveLayersWithOneSquarePerFrame() {
        for (state in MascotState.entries) {
            for (layer in listOf("rim", "cat", "detail", "marks", "muted")) {
                val name = "cat_${state.key}_$layer.png"
                // A PNG states its width and height in bytes 16 to 23.
                val size = ByteBuffer.wrap(File("src/main/res/drawable-nodpi/$name").readBytes(), 16, 8)

                assertEquals("$name width", 44 * state.frameCount, size.int)
                assertEquals("$name height", 44, size.int)
            }
        }
    }
}
