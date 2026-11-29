package com.projectx.pa.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// "Glass" look (D-048, D-051): see-through panes over soft light. White glass in light
// mode, black glass in dark mode; the app follows the phone's setting. No purple: white, grey and a touch of ice blue.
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
    /** The main button and the send button. Graphite in light mode, white in dark mode. */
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
    background = Color(0xFFEEF0F2),
    surface = Color(0x99FFFFFF),
    surfaceAlt = Color(0x14000000),
    solid = Color(0xFFFFFFFF),
    edge = Color(0xFFFFFFFF),
    edgeFaint = Color(0x1F000000),
    glows = listOf(Color(0xFFFFFFFF), Color(0x99C3D5E2), Color(0xB3D5D9DC)),
    text = Color(0xFF141416),
    textMuted = Color(0xFF57585C),
    primary = Color(0xFF1C1C1E),
    onPrimary = Color(0xFFFFFFFF),
    accent = Color(0xFF1C1C1E),
    outline = Color(0x33000000),
    success = Color(0xFF1F7345),
    warning = Color(0xFF7F5000),
    error = Color(0xFFB3261E),
    mascot = Color(0xFF0A0A0B),
    mascotDetail = Color(0xFFFFFFFF),
    mascotRim = null,
    mascotMark = Color(0xFF141416),
    mascotMuted = Color(0xFF8C8D91),
)

val GlassDark = BrandColors(
    background = Color(0xFF000000),
    surface = Color(0x14FFFFFF),
    surfaceAlt = Color(0x26FFFFFF),
    solid = Color(0xFF161618),
    edge = Color(0x4DFFFFFF),
    edgeFaint = Color(0x12FFFFFF),
    glows = listOf(Color(0x24FFFFFF), Color(0x1F8FB4CC), Color(0x14FFFFFF)),
    text = Color(0xFFF4F4F5),
    textMuted = Color(0xFFA6A7AB),
    primary = Color(0xFFF4F4F5),
    onPrimary = Color(0xFF141416),
    accent = Color(0xFFF4F4F5),
    outline = Color(0x33FFFFFF),
    success = Color(0xFF7CD6A2),
    warning = Color(0xFFF0BE6A),
    error = Color(0xFFFF9A91),
    mascot = Color(0xFF0A0A0B),
    mascotDetail = Color(0xFFFFFFFF),
    mascotRim = Color(0xFFE8E8EC),
    mascotMark = Color(0xFFE8E8EC),
    mascotMuted = Color(0xFF85868A),
)

val LocalBrandColors = staticCompositionLocalOf { GlassLight }
