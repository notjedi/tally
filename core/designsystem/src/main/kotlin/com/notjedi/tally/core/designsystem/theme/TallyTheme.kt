package com.notjedi.tally.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalTallyColors = staticCompositionLocalOf { LightTallyColors }
val LocalTallyTypography = staticCompositionLocalOf { TallyTypography() }

/**
 * Tally's theme. Deliberately no dynamic colour: the brand is paper, ink and one lime accent.
 * Material 3 is mapped underneath so stock M3 components (sheets, dialogs, ripples) still fit.
 */
@Composable
fun TallyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkTallyColors else LightTallyColors
    val typography = TallyTypography()
    CompositionLocalProvider(
        LocalTallyColors provides colors,
        LocalTallyTypography provides typography,
    ) {
        MaterialTheme(
            colorScheme = colors.toMaterial(),
            typography = typography.toMaterial(),
            content = content,
        )
    }
}

object TallyTheme {
    val colors: TallyColors
        @Composable @ReadOnlyComposable get() = LocalTallyColors.current

    val typography: TallyTypography
        @Composable @ReadOnlyComposable get() = LocalTallyTypography.current
}

private fun TallyColors.toMaterial(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = inverseSurface,
        onPrimary = onInverseSurface,
        primaryContainer = accent,
        onPrimaryContainer = onAccent,
        secondary = split,
        onSecondary = onInverseSurface,
        secondaryContainer = splitContainer,
        onSecondaryContainer = splitStrong,
        tertiary = income,
        tertiaryContainer = incomeContainer,
        error = expense,
        errorContainer = expenseContainer,
        background = background,
        onBackground = content,
        surface = background,
        onSurface = content,
        surfaceVariant = surface,
        onSurfaceVariant = contentSecondary,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = background,
        surfaceContainerHighest = border,
        outline = contentTertiary,
        outlineVariant = border,
        inverseSurface = inverseSurface,
        inverseOnSurface = onInverseSurface,
        scrim = scrim,
    )
}

private fun TallyTypography.toMaterial() = Typography(
    displayLarge = amountEntry,
    displayMedium = amountHero,
    displaySmall = amountLarge,
    headlineLarge = titleLarge,
    headlineMedium = amountMedium,
    headlineSmall = titleMedium,
    titleLarge = titleMedium,
    titleMedium = titleSmall,
    titleSmall = bodyStrong,
    bodyLarge = body,
    bodyMedium = bodySmall,
    bodySmall = caption,
    labelLarge = label,
    labelMedium = labelSmall,
    labelSmall = micro,
)
