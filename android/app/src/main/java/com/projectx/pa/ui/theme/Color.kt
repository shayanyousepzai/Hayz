package com.projectx.pa.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// "Ink & Signal" palette. Source of truth: branding/colour-system/tokens.json.
// Contrast results for every pair: branding/colour-system/contrast.md.

/** Every colour the brand defines, including the ones Material 3 has no slot for. */
@Immutable
data class BrandColors(
    val background: Color,
    val surface: Color,
    val text: Color,
    val textMuted: Color,
    val primary: Color,
    val onPrimary: Color,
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

val InkSignalLight = BrandColors(
    background = Color(0xFFF6F6F6),
    surface = Color(0xFFFFFFFF),
    text = Color(0xFF0A0A0B),
    textMuted = Color(0xFF55555E),
    primary = Color(0xFF2B50D8),
    onPrimary = Color(0xFFFFFFFF),
    outline = Color(0xFFC9C9D0),
    success = Color(0xFF17703F),
    warning = Color(0xFF855000),
    error = Color(0xFFB3213A),
    mascot = Color(0xFF0A0A0B),
    mascotDetail = Color(0xFFFFFFFF),
    mascotRim = null,
    mascotMark = Color(0xFF0A0A0B),
    mascotMuted = Color(0xFF85858F),
)

val InkSignalDark = BrandColors(
    background = Color(0xFF101013),
    surface = Color(0xFF1D1D22),
    text = Color(0xFFF1F1F3),
    textMuted = Color(0xFFA9A9B3),
    primary = Color(0xFF9DB4FF),
    onPrimary = Color(0xFF0A1445),
    outline = Color(0xFF3A3A43),
    success = Color(0xFF6FD99A),
    warning = Color(0xFFFFC15C),
    error = Color(0xFFFF8590),
    mascot = Color(0xFF0A0A0B),
    mascotDetail = Color(0xFFFFFFFF),
    mascotRim = Color(0xFFE8E8EC),
    mascotMark = Color(0xFFE8E8EC),
    mascotMuted = Color(0xFF85858F),
)

val LocalBrandColors = staticCompositionLocalOf { InkSignalLight }
