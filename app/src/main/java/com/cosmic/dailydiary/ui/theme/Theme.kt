package com.cosmic.dailydiary.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Rich AMOLED dark charcoal palette (warm neutral, zero all-blue tint)
val AmoledBackground = Color(0xFF121218)
val CardSurface = Color(0xFF1E1E28)
val CardElevated = Color(0xFF282835)
val NavBarSurface = Color(0xFF17171F)
val SubtleBorder = Color(0xFF333345)

// Vibrant Kurzgesagt-style mood accents
val MoodRadCoral = Color(0xFFFF8C42)
val MoodRadGold = Color(0xFFFFD166)
val MoodGoodMint = Color(0xFF38D39F)
val MoodMehSky = Color(0xFF4EA8DE)
val MoodBadPurple = Color(0xFFA663CC)
val MoodAwfulCrimson = Color(0xFFEF476F)

val TextPrimary = Color(0xFFF5F4F8)
val TextSecondary = Color(0xFFA7A6B8)
val TextMuted = Color(0xFF747387)

val LocalAccentColor = compositionLocalOf { MoodRadGold }
val LocalSecondaryAccent = compositionLocalOf { MoodRadCoral }

private val CosmicTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
        color = TextPrimary
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
        color = TextPrimary
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        color = TextPrimary
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = TextPrimary
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = TextPrimary
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = TextSecondary
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.4.sp,
        color = TextSecondary
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        color = TextPrimary
    )
)

@Composable
fun CosmicDiaryTheme(
    accentColor: Color = MoodRadGold,
    secondaryAccent: Color = MoodRadCoral,
    content: @Composable () -> Unit
) {
    val animatedPrimary by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(durationMillis = 420),
        label = "themePrimary"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = secondaryAccent,
        animationSpec = tween(durationMillis = 420),
        label = "themeSecondary"
    )

    val colorScheme = darkColorScheme(
        primary = animatedPrimary,
        onPrimary = AmoledBackground,
        secondary = animatedSecondary,
        onSecondary = AmoledBackground,
        tertiary = MoodGoodMint,
        onTertiary = AmoledBackground,
        background = AmoledBackground,
        onBackground = TextPrimary,
        surface = CardSurface,
        onSurface = TextPrimary,
        surfaceVariant = CardElevated,
        onSurfaceVariant = TextSecondary,
        outline = SubtleBorder
    )

    CompositionLocalProvider(
        LocalAccentColor provides animatedPrimary,
        LocalSecondaryAccent provides animatedSecondary
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CosmicTypography,
            content = content
        )
    }
}
