package com.projectx.pa.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// "Calm" look (D-039, replaces the Signal glow look): warm paper and ink, flat surfaces, no glow.
// The app follows the phone's light or dark setting. Buttons are ink on paper (paper on ink in dark
// mode), so the black-and-white cat is the only character on screen. Colour is kept for meaning:
// online, warnings, errors and links. Details: branding/screen-designs/DESIGN-LOOK.md.

/** Every colour the brand defines, including the ones Material 3 has no slot for. */
@Immutable
data class BrandColors(
    val background: Color,
    val surface: Color,
    /** A step away from the background: your chat bubbles, quiet buttons, the code box. */
    val surfaceAlt: Color,
    val text: Color,
    val textMuted: Color,
    /** The main button and the send button. Ink in light mode, paper in dark mode. */
    val primary: Color,
    val onPrimary: Color,
    /** Links, focus and small highlights. Never a fill behind text. */
    val accent: Color,
    val outline: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val mascot: Color,
    val mascotDetail: Color,
    /** Pale outline around the black cat. Only drawn on dark backgrounds. */
    val mascotRim: Color?,
    val mascotMark: Color,
    val mascotMuted: Color,
)

val CalmLight = BrandColors(
    background = Color(0xFFF7F6F3),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFEFEDE8),
    text = Color(0xFF1B1A18),
    textMuted = Color(0xFF66625C),
    primary = Color(0xFF1B1A18),
    onPrimary = Color(0xFFFFFFFF),
    accent = Color(0xFF3553C1),
    outline = Color(0xFFE2DFD8),
    success = Color(0xFF2D7A4B),
    warning = Color(0xFF8A5800),
    error = Color(0xFFB3261E),
    mascot = Color(0xFF0A0A0B),
    mascotDetail = Color(0xFFFFFFFF),
    mascotRim = null,
    mascotMark = Color(0xFF1B1A18),
    mascotMuted = Color(0xFF8C8880),
)

val CalmDark = BrandColors(
    background = Color(0xFF161514),
    surface = Color(0xFF1F1E1C),
    surfaceAlt = Color(0xFF2A2926),
    text = Color(0xFFEDEBE7),
    textMuted = Color(0xFFA29E97),
    primary = Color(0xFFEDEBE7),
    onPrimary = Color(0xFF161514),
    accent = Color(0xFF9DB0FF),
    outline = Color(0xFF353330),
    success = Color(0xFF7CC89B),
    warning = Color(0xFFE8B661),
    error = Color(0xFFF2958C),
    mascot = Color(0xFF0A0A0B),
    mascotDetail = Color(0xFFFFFFFF),
    mascotRim = Color(0xFFE8E8EC),
    mascotMark = Color(0xFFE8E8EC),
    mascotMuted = Color(0xFF85827C),
)

val LocalBrandColors = staticCompositionLocalOf { CalmLight }
