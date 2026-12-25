package com.atol.meetary.ui.theme

import android.animation.ValueAnimator
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.atol.meetary.data.local.ThemePreference

val LocalEditorialColors = staticCompositionLocalOf { LightEditorialColors }
val LocalReducedMotion = staticCompositionLocalOf { false }

private val LightMaterialColorScheme = lightColorScheme(
    primary = TerracottaLight,
    onPrimary = OnTerracottaLight,
    secondary = SlateInkLight,
    onSecondary = OnSlateInkLight,
    background = PaperLight,
    onBackground = InkLight,
    surface = SheetLight,
    onSurface = InkLight,
    surfaceVariant = SheetTintedLight,
    onSurfaceVariant = InkMutedLight,
    outline = RuleLight,
    outlineVariant = RuleLight,
    error = ErrorLight,
    onError = OnTerracottaLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = ErrorLight
)

private val DarkMaterialColorScheme = darkColorScheme(
    primary = TerracottaDark,
    onPrimary = OnTerracottaDark,
    secondary = SlateInkDark,
    onSecondary = OnSlateInkDark,
    background = PaperDark,
    onBackground = InkDark,
    surface = SheetDark,
    onSurface = InkDark,
    surfaceVariant = SheetTintedDark,
    onSurfaceVariant = InkMutedDark,
    outline = RuleDark,
    outlineVariant = RuleDark,
    error = ErrorDark,
    onError = OnTerracottaDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = ErrorDark
)

@Composable
fun MeetaryTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val editorialColors = if (useDark) DarkEditorialColors else LightEditorialColors
    val materialScheme = if (useDark) DarkMaterialColorScheme else LightMaterialColorScheme
    val reducedMotion = runCatching { !ValueAnimator.areAnimatorsEnabled() }.getOrDefault(false)

    CompositionLocalProvider(
        LocalEditorialColors provides editorialColors,
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = MeetaryTypography,
            shapes = MeetaryShapes,
            content = content
        )
    }
}

object MeetaryThemeTokens {
    val colors: EditorialColors
        @Composable
        @ReadOnlyComposable
        get() = LocalEditorialColors.current

    val reducedMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReducedMotion.current
}
