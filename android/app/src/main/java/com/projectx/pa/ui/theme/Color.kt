package com.projectx.pa.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// "Mist" look (D-058): a dark, smoky screen with a grey-green haze from the top and a thin beam of
// light, frosted panes, white pill buttons and a pale lime highlight. Dark is the main look; the light
// one is the same idea in daylight. No purple. Details: branding/screen-designs/DESIGN-LOOK.md.

/** Every colour the brand defines, including the ones Material 3 has no slot for. */
@Immutable
data class BrandColors(
    val background: Color,
    /** See-through glass: cards, buttons and bubbles. */
    val surface: Color,
    /** A step away from the background: your chat bubbles, quiet fills. */
    val surfaceAlt: Color,
    /** Not see-through: dialogs and menus. */
    val solid: Color,
    /** The lit edge of a glass pane, and its shaded side. */
    val edge: Color,
    val edgeFaint: Color,
    /** The haze behind the panes: the top haze in three steps, a low glow, then the warm and cool ends of the beam. */
    val glows: List<Color>,
    /** The sheen of a pane from top to bottom ([surface] is its lowest part), and the light around it. */
    val glassTop: Color,
    val glassLow: Color,
    val glow: Color,
    val text: Color,
    val textMuted: Color,
    /** The main button: a white pill in dark mode, near-black in light mode. */
    val primary: Color,
    val onPrimary: Color,
    /** The pale lime highlight: a few words, links and small marks. Never a fill behind text. */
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

val MistLight = BrandColors(
    background = Color(0xFFE6EAE7),
    surface = Color(0x80FFFFFF),
    surfaceAlt = Color(0x1F3E4943),
    solid = Color(0xFFFFFFFF),
    edge = Color(0xFFFFFFFF),
    edgeFaint = Color(0x40708078),
    glows = listOf(
        Color(0xFFFFFFFF), Color(0xFFCAD5CE), Color(0x00E6EAE7),
        Color(0x33C9DA8A), Color(0x66FFCF6B), Color(0x6680CCE6),
    ),
    text = Color(0xFF121413),
    textMuted = Color(0xFF525A55),
    primary = Color(0xFF121413),
    onPrimary = Color(0xFFFFFFFF),
    accent = Color(0xFF4E5C0E),
    outline = Color(0x26000000),
    success = Color(0xFF1F7345),
    warning = Color(0xFF7F5000),
    error = Color(0xFFB3261E),
    mascot = Color(0xFF0A0A0B),
    mascotDetail = Color(0xFFFFFFFF),
    mascotRim = null,
    mascotMark = Color(0xFF121413),
    mascotMuted = Color(0xFF8A908C),
    glassTop = Color(0xD9FFFFFF),
    glassLow = Color(0x66FFFFFF),
    glow = Color(0x80FFFFFF),
)

val MistDark = BrandColors(
    background = Color(0xFF0D0F0E),
    surface = Color(0x14FFFFFF),
    surfaceAlt = Color(0x24FFFFFF),
    solid = Color(0xFF1A1E1C),
    edge = Color(0x40FFFFFF),
    edgeFaint = Color(0x14FFFFFF),
    glows = listOf(
        Color(0xFF7E9186), Color(0xFF3E4943), Color(0x001B1F1D),
        Color(0x1FB8D4A0), Color(0x8CFFD678), Color(0x8C8CDCF0),
    ),
    text = Color(0xFFF1F4F2),
    textMuted = Color(0xFFA3ABA6),
    primary = Color(0xFFF7F8F6),
    onPrimary = Color(0xFF0D0F0E),
    accent = Color(0xFFE3F0A0),
    outline = Color(0x29FFFFFF),
    success = Color(0xFF8FDCA8),
    warning = Color(0xFFF0C46A),
    error = Color(0xFFFF9A91),
    mascot = Color(0xFF0A0A0B),
    mascotDetail = Color(0xFFFFFFFF),
    mascotRim = Color(0xFFE4E8E5),
    mascotMark = Color(0xFFE4E8E5),
    mascotMuted = Color(0xFF858B87),
    glassTop = Color(0x4796AAA0),
    glassLow = Color(0x1FFFFFFF),
    glow = Color(0x14E6F5EB),
)

val LocalBrandColors = staticCompositionLocalOf { MistDark }
