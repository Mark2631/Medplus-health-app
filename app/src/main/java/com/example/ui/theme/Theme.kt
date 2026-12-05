package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MedPlusLightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = TealOnPrimary,
    primaryContainer = TealPrimaryContainer,
    onPrimaryContainer = TealOnPrimaryContainer,
    secondary = TerracottaSecondary,
    onSecondary = TerracottaOnSecondary,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = TerracottaOnContainer,
    tertiary = SageTertiary,
    onTertiary = SageOnTertiary,
    tertiaryContainer = SageContainer,
    onTertiaryContainer = SageOnContainer,
    background = IvoryBackground,
    onBackground = SlateInk,
    surface = IvorySurface,
    onSurface = SlateInk,
    surfaceVariant = IvorySurfaceVariant,
    onSurfaceVariant = SlateInkMuted,
    outline = IvoryOutline,
    outlineVariant = IvoryOutlineVariant,
    error = ClinicalError,
    errorContainer = ClinicalErrorContainer,
    onErrorContainer = ClinicalOnErrorContainer
)

private val MedPlusDarkColorScheme = darkColorScheme(
    primary = TealDarkPrimary,
    onPrimary = TealDarkOnPrimary,
    primaryContainer = TealDarkPrimaryContainer,
    onPrimaryContainer = TealDarkOnPrimaryContainer,
    secondary = TerracottaDarkSecondary,
    onSecondary = TerracottaDarkOnSecondary,
    secondaryContainer = TerracottaDarkContainer,
    onSecondaryContainer = TerracottaDarkOnContainer,
    tertiary = SageDarkTertiary,
    onTertiary = SageDarkOnTertiary,
    tertiaryContainer = SageDarkContainer,
    onTertiaryContainer = SageDarkOnContainer,
    background = SlateDarkBackground,
    onBackground = SlateDarkInk,
    surface = SlateDarkSurface,
    onSurface = SlateDarkInk,
    surfaceVariant = SlateDarkSurfaceVariant,
    onSurfaceVariant = SlateDarkInkMuted,
    outline = SlateDarkOutline,
    outlineVariant = SlateDarkSurfaceVariant
)

val MedPlusShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MedPlusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MedPlusDarkColorScheme else MedPlusLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = MedPlusTypography,
        shapes = MedPlusShapes,
        content = content
    )
}
