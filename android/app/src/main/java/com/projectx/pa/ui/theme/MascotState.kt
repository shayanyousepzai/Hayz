package com.projectx.pa.ui.theme

// The ten approved cat states (D-003). Timings copied from branding/mascot/<state>/animation.json.
// Each state has five tintable layers in res/drawable-nodpi, named cat_<state>_<layer>.png:
//   cat (body, tint BrandColors.mascot), detail (eyes, mascotDetail), marks (status marks, mascotMark),
//   muted (faint marks, mascotMuted), rim (outline, mascotRim; draw only in dark mode).
// Each layer is a horizontal strip of 44 x 44 px frames.
// Rules: scale by whole numbers with nearest-neighbour sampling, never smooth, rotate or stretch.
// Show the animated cat at 88 dp or larger. Change state with a hard cut. When the phone's
// remove-animations setting is on, show restFrame only. The cat never carries information alone:
// always show matching text too.
// The layers are drawn by ui/cat/Cat.kt; this file only records the brand's facts.

const val MASCOT_FRAME_PX = 44
const val MASCOT_MIN_ANIMATED_DP = 88

enum class MascotState(
    val key: String,
    val durationsMs: List<Int>,
    val loops: Boolean,
    val restFrame: Int,
) {
    IDLE("idle", durationsMs = listOf(900, 700, 900, 120, 400), loops = true, restFrame = 0),
    LISTENING("listening", durationsMs = listOf(180, 180, 260), loops = true, restFrame = 0),
    THINKING("thinking", durationsMs = listOf(300, 300, 450), loops = true, restFrame = 0),
    SPEAKING("speaking", durationsMs = listOf(130, 130, 160, 130), loops = true, restFrame = 0),
    SUCCESS("success", durationsMs = listOf(140, 140, 260, 600), loops = false, restFrame = 3),
    ERROR("error", durationsMs = listOf(250, 900, 120, 900), loops = false, restFrame = 3),
    SLEEPING("sleeping", durationsMs = listOf(600, 600, 600, 800), loops = true, restFrame = 0),
    EXCITED("excited", durationsMs = listOf(160, 220, 160, 220), loops = false, restFrame = 3),
    WORKING("working", durationsMs = listOf(500, 300, 500, 120), loops = true, restFrame = 0),
    OFFLINE("offline", durationsMs = listOf(1200, 700, 300), loops = true, restFrame = 0),
    ;

    val frameCount: Int get() = durationsMs.size
}
