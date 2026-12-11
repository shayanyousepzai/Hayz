package com.projectx.pa.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.projectx.pa.R

// Type for the Mist look (D-058): IBM Plex Sans throughout, light for big titles. Fonts as D-042.
// Fonts are bundled in res/font with their licences in android/licences (SIL OFL 1.1).
// Space Grotesk and IBM Plex Sans are variable fonts, so each weight sets the "wght" axis.

private fun variable(resId: Int, weight: FontWeight) = Font(
    resId = resId,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

/** Only for the "hayz" wordmark at the top of Home (D-058). */
val SpaceGrotesk = FontFamily(
    variable(R.font.space_grotesk, FontWeight.Normal),
    variable(R.font.space_grotesk, FontWeight.Medium),
    variable(R.font.space_grotesk, FontWeight.Bold),
)

/** Everything people read. Big titles use its light weight, which gives the Mist look its thin type (D-058). */
val IbmPlexSans = FontFamily(
    variable(R.font.ibm_plex_sans, FontWeight.Light),
    variable(R.font.ibm_plex_sans, FontWeight.Normal),
    variable(R.font.ibm_plex_sans, FontWeight.Medium),
    variable(R.font.ibm_plex_sans, FontWeight.SemiBold),
    variable(R.font.ibm_plex_sans, FontWeight.Bold),
)

/** The Setup command and code only. Not for labels. */
val IbmPlexMono = FontFamily(Font(R.font.ibm_plex_mono_regular, FontWeight.Normal))

/** Tiny status words only (for example "LISTENING"), never sentences. */
val Silkscreen = FontFamily(Font(R.font.silkscreen_regular, FontWeight.Normal))

private fun style(family: FontFamily, size: Int, lineHeight: Int, weight: FontWeight) =
    TextStyle(fontFamily = family, fontSize = size.sp, lineHeight = lineHeight.sp, fontWeight = weight)

/** Material 3 type scale. Slots the brand does not define keep Material's sizes but use brand faces. */
val BrandTypography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = IbmPlexSans, fontWeight = FontWeight.Light),
        displayMedium = base.displayMedium.copy(fontFamily = IbmPlexSans, fontWeight = FontWeight.Light),
        displaySmall = style(IbmPlexSans, 34, 40, FontWeight.Light),
        headlineLarge = base.headlineLarge.copy(fontFamily = IbmPlexSans, fontWeight = FontWeight.Light),
        headlineMedium = style(IbmPlexSans, 28, 34, FontWeight.Light),
        headlineSmall = style(IbmPlexSans, 22, 28, FontWeight.Normal),
        titleLarge = style(IbmPlexSans, 20, 28, FontWeight.Medium),
        titleMedium = style(IbmPlexSans, 16, 24, FontWeight.SemiBold),
        titleSmall = style(IbmPlexSans, 14, 20, FontWeight.SemiBold),
        bodyLarge = style(IbmPlexSans, 16, 25, FontWeight.Normal),
        bodyMedium = style(IbmPlexSans, 14, 21, FontWeight.Normal),
        bodySmall = style(IbmPlexSans, 12, 17, FontWeight.Normal),
        labelLarge = style(IbmPlexSans, 15, 20, FontWeight.Medium),
        labelMedium = style(IbmPlexSans, 13, 18, FontWeight.Medium),
        labelSmall = style(IbmPlexSans, 11, 16, FontWeight.Medium),
    )
}

/** Brand styles Material 3 has no slot for. */
object BrandTextStyles {
    val mono = style(IbmPlexMono, 13, 18, FontWeight.Normal)
    val pixelAccent = style(Silkscreen, 12, 16, FontWeight.Normal)
}
