package com.projectx.pa.ui.cat

import com.projectx.pa.ui.theme.MASCOT_FRAME_PX
import com.projectx.pa.ui.theme.MASCOT_MIN_ANIMATED_DP
import com.projectx.pa.ui.theme.MascotState
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/** The frame after [frame], or null when a pose that plays only once has finished. */
fun MascotState.frameAfter(frame: Int): Int? = when {
    frame + 1 < frameCount -> frame + 1
    loops -> 0
    else -> null
}

/**
 * The size of Home's cat for the height left between the top bar and the message box. With the
 * keyboard open, or the phone sideways, a smaller cat keeps the greeting and buttons in view.
 */
fun homeCatDp(roomDp: Float): Int = if (roomDp >= 480f) 176 else MASCOT_MIN_ANIMATED_DP

/**
 * How many screen pixels wide to draw the cat. The brand allows only whole multiples of the art's
 * 44 pixels: the largest that fits [targetPx], but never smaller than [minPx].
 */
fun catPixelSize(targetPx: Float, minPx: Float): Int {
    val fits = floor(targetPx / MASCOT_FRAME_PX).toInt()
    val smallest = ceil(minPx / MASCOT_FRAME_PX).toInt()
    return max(fits, max(smallest, 1)) * MASCOT_FRAME_PX
}
