package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Sunsshine Academy Signature Brand Palette (Orange, Golden Yellow, Royal Blue)
val SunriseOrange = Color(0xFFFF6B1A)
val SunriseOrangeDark = Color(0xFFD84E06)
val SunriseOrangeLight = Color(0xFFFFEFE6)

val GoldenYellow = Color(0xFFFFB800)
val GoldenAmberSoft = Color(0xFFFFF6D6)
val GoldenAmberDeep = Color(0xFFD97706)

val RoyalBlue = Color(0xFF1E3A8A)
val RoyalBlueBright = Color(0xFF2563EB)
val RoyalBlueDeep = Color(0xFF0F2359)
val RoyalBlueContainer = Color(0xFFE0EAFF)

val SlateBackground = Color(0xFFF5F7FB)
val PureWhite = Color(0xFFFFFFFF)
val SoftGraySurface = Color(0xFFEEF2F8)
val InkPrimary = Color(0xFF0F172A)
val InkSecondary = Color(0xFF475569)
val BorderSubtle = Color(0xFFE2E8F0)

val EmeraldSuccess = Color(0xFF059669)
val EmeraldSoft = Color(0xFFD1FAE5)
val CrimsonAlert = Color(0xFFDC2626)
val CrimsonSoft = Color(0xFFFEE2E2)
val VioletAccent = Color(0xFF7C3AED)
val VioletSoft = Color(0xFFEDE9FE)
val TealLab = Color(0xFF0D9488)
val TealSoft = Color(0xFFCCFBF1)

// Dark mode tokens
val DarkCanvas = Color(0xFF0B1120)
val DarkSurface = Color(0xFF131C31)
val DarkSurfaceElevated = Color(0xFF1E293B)

// Signature Gradients
val SunsshineHeroGradient = Brush.linearGradient(
    colors = listOf(RoyalBlueDeep, RoyalBlue, RoyalBlueBright, SunriseOrange, GoldenYellow)
)

val RoyalBlueCardGradient = Brush.linearGradient(
    colors = listOf(RoyalBlueDeep, RoyalBlue, RoyalBlueBright)
)

val SunriseCtaGradient = Brush.horizontalGradient(
    colors = listOf(SunriseOrange, GoldenYellow)
)

val WarmGoldGradient = Brush.linearGradient(
    colors = listOf(Color(0xFFFF8A00), GoldenYellow, Color(0xFFFFD84D))
)

val GlassSurfaceGradient = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.24f),
        Color.White.copy(alpha = 0.10f)
    )
)
