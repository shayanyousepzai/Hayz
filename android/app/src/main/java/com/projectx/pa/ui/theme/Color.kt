package com.projectx.pa.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// "Signal" palette (chosen final 2026-11-28): dark-first, electric blue with cyan glow.
// Light mode is a derived fallback. Source of truth: branding/colour-system/tokens.json.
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
    /** Cyan glow used for halos, rings and highlights. Decoration, not body text. */
    val accentGlow: Color,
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

val SignalLight = BrandColors(
    background = Color(0xFFF6F6F6),
    surface = Color(0xFFFFFFFF),
    text = Color(0xFF0A0A0B),
    textMuted = Color(0xFF55555E),
    primary = Color(0xFF2B50D8),
    onPrimary = Color(0xFFFFFFFF),
    accentGlow = Color(0xFF006B8F),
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

val SignalDark = BrandColors(
    background = Color(0xFF07080C),
    surface = Color(0xFF11131A),
    text = Color(0xFFEEF0F6),
    textMuted = Color(0xFF8D93A6),
    primary = Color(0xFF7C9CFF),
    onPrimary = Color(0xFF0A1445),
    accentGlow = Color(0xFF38E1FF),
    outline = Color(0xFF5A6280),
    success = Color(0xFF6FD99A),
    warning = Color(0xFFFFC15C),
    error = Color(0xFFFF8590),
    mascot = Color(0xFF0A0A0B),
    mascotDetail = Color(0xFFFFFFFF),
    mascotRim = Color(0xFFE8E8EC),
    mascotMark = Color(0xFFE8E8EC),
    mascotMuted = Color(0xFF85858F),
)

val LocalBrandColors = staticCompositionLocalOf { SignalLight }
