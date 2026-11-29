package com.projectx.pa.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// "Glass" look (D-048, replaces the Calm look): see-through panes over soft light. White glass in light
// mode, black glass in dark mode; the app follows the phone's setting. The voice orb carries the colour.
// Details: branding/screen-designs/DESIGN-LOOK.md.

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
    /** Soft light behind the glass. */
    val glows: List<Color>,
    val text: Color,
    val textMuted: Color,
    /** The main button and the send button. Indigo, lighter in dark mode. */
    val primary: Color,
    val onPrimary: Color,
    /** Links and small highlights. Never a fill behind text. */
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

val GlassLight = BrandColors(
    background = Color(0xFFECEDF7),
    surface = Color(0x99FFFFFF),
    surfaceAlt = Color(0x336C63E0),
    solid = Color(0xFFF9F9FE),
    edge = Color(0xFFFFFFFF),
    edgeFaint = Color(0x386E6AA8),
    glows = listOf(Color(0x8CB4A6FF), Color(0x7399C8FF), Color(0x66F4C2E4)),
    text = Color(0xFF16162B),
    textMuted = Color(0xFF54546E),
    primary = Color(0xFF4F46D8),
    onPrimary = Color(0xFFFFFFFF),
    accent = Color(0xFF4F46D8),
    outline = Color(0x406E6AA8),
    success = Color(0xFF1F7345),
    warning = Color(0xFF7F5000),
    error = Color(0xFFB3261E),
    mascot = Color(0xFF0A0A0B),
    mascotDetail = Color(0xFFFFFFFF),
    mascotRim = null,
    mascotMark = Color(0xFF16162B),
    mascotMuted = Color(0xFF8A88A0),
)

val GlassDark = BrandColors(
    background = Color(0xFF030305),
    surface = Color(0x14FFFFFF),
    surfaceAlt = Color(0x388B7CFF),
    solid = Color(0xFF16161D),
    edge = Color(0x4DFFFFFF),
    edgeFaint = Color(0x12FFFFFF),
    glows = listOf(Color(0x4D5B3FD6), Color(0x38206FD1), Color(0x2EA8358F)),
    text = Color(0xFFF1F1F8),
    textMuted = Color(0xFFA9A9BD),
    primary = Color(0xFFB7B2FF),
    onPrimary = Color(0xFF14122E),
    accent = Color(0xFFB7B2FF),
    outline = Color(0x33FFFFFF),
    success = Color(0xFF7CD6A2),
    warning = Color(0xFFF0BE6A),
    error = Color(0xFFFF9A91),
    mascot = Color(0xFF0A0A0B),
    mascotDetail = Color(0xFFFFFFFF),
    mascotRim = Color(0xFFE8E8EC),
    mascotMark = Color(0xFFE8E8EC),
    mascotMuted = Color(0xFF85849A),
)

val LocalBrandColors = staticCompositionLocalOf { GlassLight }
