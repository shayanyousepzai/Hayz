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

/** Below this height a screen shows its words and buttons without the cat above them. */
const val MIN_ROOM_FOR_CAT_DP = 240f

/**
 * The size of Home's cat for the height left between the top bar and the message box, or 0 for none.
 * With the keyboard open, or the phone sideways, a smaller cat keeps the greeting and buttons in
 * view, and with almost no room it steps aside.
 */
fun homeCatDp(roomDp: Float): Int = when {
    roomDp >= 480f -> 176
    roomDp >= MIN_ROOM_FOR_CAT_DP -> MASCOT_MIN_ANIMATED_DP
    else -> 0
}

/**
 * How many screen pixels wide to draw the cat. The brand allows only whole multiples of the art's
 * 44 pixels: the largest that fits [targetPx], but never smaller than [minPx].
 */
fun catPixelSize(targetPx: Float, minPx: Float): Int {
    val fits = floor(targetPx / MASCOT_FRAME_PX).toInt()
    val smallest = ceil(minPx / MASCOT_FRAME_PX).toInt()
    return max(fits, max(smallest, 1)) * MASCOT_FRAME_PX
}
