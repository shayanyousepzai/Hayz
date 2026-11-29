package com.projectx.pa.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

// No dynamic (wallpaper) colour: the glass look has its own colours.

private fun BrandColors.toColorScheme(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        background = background,
        onBackground = text,
        surface = solid,
        onSurface = text,
        surfaceVariant = solid,
        onSurfaceVariant = textMuted,
        surfaceContainerLowest = solid,
        surfaceContainerLow = solid,
        surfaceContainer = solid,
        surfaceContainerHigh = solid,
        surfaceContainerHighest = solid,
        secondary = accent,
        tertiary = accent,
        // Material's own defaults for these are purple.
        primaryContainer = solid,
        onPrimaryContainer = text,
        secondaryContainer = solid,
        onSecondaryContainer = text,
        tertiaryContainer = solid,
        onTertiaryContainer = text,
        onSecondary = onPrimary,
        onTertiary = onPrimary,
        inversePrimary = onPrimary,
        inverseSurface = text,
        inverseOnSurface = background,
        surfaceTint = solid,
        surfaceBright = solid,
        surfaceDim = background,
        errorContainer = solid,
        onErrorContainer = error,
        outline = outline,
        outlineVariant = outline,
        error = error,
        onError = if (dark) background else solid,
    )
}

/**
 * Wrap every screen in this. It follows the phone's light or dark setting.
 *
 * Screens are laid out left to right even on a phone set to Urdu or Arabic: their words are English,
 * and mirroring them moves the full stops and scrambles the Setup command. What a person or the AI
 * wrote still reads in its own direction (TextDirection.Content). Revisit when screens are translated.
 */
@Composable
fun PaTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkTheme) GlassDark else GlassLight
    CompositionLocalProvider(
        LocalBrandColors provides colors,
        LocalLayoutDirection provides LayoutDirection.Ltr,
    ) {
        MaterialTheme(
            colorScheme = colors.toColorScheme(darkTheme),
            typography = BrandTypography,
            content = content,
        )
    }
}

/** Brand colours Material has no slot for: `BrandTheme.colors.success`, `BrandTheme.colors.mascotRim`. */
object BrandTheme {
    val colors: BrandColors
        @Composable @ReadOnlyComposable
        get() = LocalBrandColors.current
}
