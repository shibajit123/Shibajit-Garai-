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

private val SunsshineDarkColorScheme = darkColorScheme(
    primary = SunriseOrange,
    onPrimary = PureWhite,
    primaryContainer = RoyalBlue,
    onPrimaryContainer = PureWhite,
    secondary = GoldenYellow,
    onSecondary = InkPrimary,
    secondaryContainer = Color(0xFF3B2A08),
    onSecondaryContainer = GoldenAmberSoft,
    tertiary = RoyalBlueBright,
    onTertiary = PureWhite,
    tertiaryContainer = RoyalBlueDeep,
    onTertiaryContainer = RoyalBlueContainer,
    background = DarkCanvas,
    onBackground = PureWhite,
    surface = DarkSurface,
    onSurface = PureWhite,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF334155),
    error = CrimsonAlert,
    onError = PureWhite,
)

private val SunsshineLightColorScheme = lightColorScheme(
    primary = RoyalBlue,
    onPrimary = PureWhite,
    primaryContainer = RoyalBlueContainer,
    onPrimaryContainer = RoyalBlueDeep,
    secondary = SunriseOrange,
    onSecondary = PureWhite,
    secondaryContainer = SunriseOrangeLight,
    onSecondaryContainer = SunriseOrangeDark,
    tertiary = GoldenYellow,
    onTertiary = InkPrimary,
    tertiaryContainer = GoldenAmberSoft,
    onTertiaryContainer = GoldenAmberDeep,
    background = SlateBackground,
    onBackground = InkPrimary,
    surface = PureWhite,
    onSurface = InkPrimary,
    surfaceVariant = SoftGraySurface,
    onSurfaceVariant = InkSecondary,
    outline = BorderSubtle,
    error = CrimsonAlert,
    onError = PureWhite,
)

val SunsshineShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun SunsshineAcademyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) SunsshineDarkColorScheme else SunsshineLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = SunsshineShapes,
        content = content,
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    @Suppress("UNUSED_PARAMETER") dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    SunsshineAcademyTheme(darkTheme = darkTheme, content = content)
}
