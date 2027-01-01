package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = SignalOrange,
    onPrimary = Color.White,
    primaryContainer = SignalOrangeSoft,
    onPrimaryContainer = SignalOrangeDark,
    secondary = AsphaltCharcoal,
    onSecondary = Color.White,
    secondaryContainer = SoftWarmSurface,
    onSecondaryContainer = AsphaltCharcoal,
    tertiary = EmeraldTrust,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldTrust,
    background = AlabasterCanvas,
    onBackground = AsphaltCharcoal,
    surface = PureSurface,
    onSurface = AsphaltCharcoal,
    surfaceVariant = SoftWarmSurface,
    onSurfaceVariant = CharcoalMuted,
    surfaceContainerLowest = PureSurface,
    surfaceContainerLow = Color(0xFFFBFBF9),
    surfaceContainer = SoftWarmSurface,
    surfaceContainerHigh = Color(0xFFECEAE5),
    surfaceContainerHighest = Color(0xFFE5E2DC),
    outline = SlateOutline,
    outlineVariant = SlateBorderStrong,
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonAlert
)

private val DarkColorScheme = darkColorScheme(
    primary = SignalOrange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4A1608),
    onPrimaryContainer = Color(0xFFFFB4A0),
    secondary = Color(0xFFE2E6E9),
    onSecondary = AsphaltCharcoal,
    secondaryContainer = DarkCardElevated,
    onSecondaryContainer = Color(0xFFE2E6E9),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF003822),
    tertiaryContainer = Color(0xFF064E32),
    onTertiaryContainer = Color(0xFF9EF2CD),
    background = DarkSurface,
    onBackground = Color(0xFFF2F4F6),
    surface = DarkCard,
    onSurface = Color(0xFFF2F4F6),
    surfaceVariant = DarkCardElevated,
    onSurfaceVariant = Color(0xFFA7B1B8),
    surfaceContainerLowest = DarkSurface,
    surfaceContainerLow = Color(0xFF171B1E),
    surfaceContainer = DarkCard,
    surfaceContainerHigh = DarkCardElevated,
    surfaceContainerHighest = Color(0xFF2C343A),
    outline = Color(0xFF2E363C),
    outlineVariant = Color(0xFF3F4850),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5C1519),
    onErrorContainer = Color(0xFFFECACA)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DDeliveryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
