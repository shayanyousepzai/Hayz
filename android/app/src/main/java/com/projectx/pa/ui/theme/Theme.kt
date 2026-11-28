package com.projectx.pa.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

// No dynamic (wallpaper) colour: the cat is black and white and one blue marks what you can tap.

private fun BrandColors.toColorScheme(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        background = background,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = surface,
        onSurfaceVariant = textMuted,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surface,
        surfaceContainerHighest = surface,
        outline = outline,
        outlineVariant = outline,
        error = error,
        onError = if (dark) background else surface,
    )
}

/** Wrap every screen in this. Follows the phone's light or dark setting unless told otherwise. */
@Composable
fun PaTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkTheme) InkSignalDark else InkSignalLight
    CompositionLocalProvider(LocalBrandColors provides colors) {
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
