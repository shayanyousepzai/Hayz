package com.projectx.pa.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.projectx.pa.R

// Type set A, "Grotesk & Plex". Source of truth: branding/typography/type-tokens.json.
// Fonts are bundled in res/font with their licences in android/licences (SIL OFL 1.1).
// Space Grotesk and IBM Plex Sans are variable fonts, so each weight sets the "wght" axis.

private fun variable(resId: Int, weight: FontWeight) = Font(
    resId = resId,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

/** Display and heading face: greetings, screen and card titles. */
val SpaceGrotesk = FontFamily(
    variable(R.font.space_grotesk, FontWeight.Normal),
    variable(R.font.space_grotesk, FontWeight.Bold),
)

/** Body and label face: everything people read, buttons, tabs, settings. */
val IbmPlexSans = FontFamily(
    variable(R.font.ibm_plex_sans, FontWeight.Normal),
    variable(R.font.ibm_plex_sans, FontWeight.SemiBold),
    variable(R.font.ibm_plex_sans, FontWeight.Bold),
)

/** Commands, times, technical detail. */
val IbmPlexMono = FontFamily(Font(R.font.ibm_plex_mono_regular, FontWeight.Normal))

/** Tiny status words only (for example "LISTENING"), never sentences. */
val Silkscreen = FontFamily(Font(R.font.silkscreen_regular, FontWeight.Normal))

private fun style(family: FontFamily, size: Int, lineHeight: Int, weight: FontWeight) =
    TextStyle(fontFamily = family, fontSize = size.sp, lineHeight = lineHeight.sp, fontWeight = weight)

/** Material 3 type scale. Slots the brand does not define keep Material's sizes but use brand faces. */
val BrandTypography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
        displayMedium = base.displayMedium.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
        displaySmall = style(SpaceGrotesk, 36, 44, FontWeight.Bold),
        headlineLarge = base.headlineLarge.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
        headlineSmall = style(SpaceGrotesk, 24, 32, FontWeight.Bold),
        titleLarge = base.titleLarge.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
        titleMedium = style(SpaceGrotesk, 16, 24, FontWeight.Bold),
        titleSmall = base.titleSmall.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
        bodyLarge = style(IbmPlexSans, 16, 24, FontWeight.Normal),
        bodyMedium = style(IbmPlexSans, 14, 20, FontWeight.Normal),
        bodySmall = base.bodySmall.copy(fontFamily = IbmPlexSans),
        labelLarge = style(IbmPlexSans, 14, 20, FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontFamily = IbmPlexSans, fontWeight = FontWeight.SemiBold),
        labelSmall = style(IbmPlexSans, 11, 16, FontWeight.SemiBold),
    )
}

/** Brand styles Material 3 has no slot for. */
object BrandTextStyles {
    val mono = style(IbmPlexMono, 13, 18, FontWeight.Normal)
    val pixelAccent = style(Silkscreen, 12, 16, FontWeight.Normal)
}
