package com.cosmic.dailydiary.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val CosmicDeepNavy = Color(0xFF0B1026)
val CosmicCardSurface = Color(0xFF151E3D)
val CosmicCardElevated = Color(0xFF1E2952)
val CosmicNavBar = Color(0xFF121936)
val CosmicOutline = Color(0xFF2B3A6E)

val CosmicGold = Color(0xFFFFD166)
val CosmicCoral = Color(0xFFFF7B54)
val CosmicTeal = Color(0xFF4CE0B3)
val CosmicSky = Color(0xFF8ECAE6)
val CosmicPink = Color(0xFFFF5D8F)
val CosmicTextPrimary = Color(0xFFF6F7FB)
val CosmicTextSecondary = Color(0xFFB3BEE0)

private val CosmicDarkColorScheme = darkColorScheme(
    primary = CosmicGold,
    onPrimary = CosmicDeepNavy,
    secondary = CosmicTeal,
    onSecondary = CosmicDeepNavy,
    tertiary = CosmicCoral,
    onTertiary = CosmicDeepNavy,
    background = CosmicDeepNavy,
    onBackground = CosmicTextPrimary,
    surface = CosmicCardSurface,
    onSurface = CosmicTextPrimary,
    surfaceVariant = CosmicCardElevated,
    onSurfaceVariant = CosmicTextSecondary,
    outline = CosmicOutline
)

private val CosmicTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        color = CosmicTextPrimary
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        color = CosmicTextPrimary
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = CosmicTextPrimary
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = CosmicTextPrimary
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = CosmicTextSecondary
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = CosmicTextSecondary
    )
)

@Composable
fun CosmicDiaryTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CosmicDarkColorScheme,
        typography = CosmicTypography,
        content = content
    )
}
