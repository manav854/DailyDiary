package com.cosmic.dailydiary.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.cosmic.dailydiary.data.AppThemeStyle
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.ThemeMode

// Warm Cream Minimal palette
val CreamBackground = Color(0xFFFBF8F1)
val CreamSurface = Color(0xFFFFFFFF)
val CreamElevated = Color(0xFFF2ECE1)
val CreamEspresso = Color(0xFF231F20)
val CreamSecondaryText = Color(0xFF5C5552)
val CreamMutedText = Color(0xFF6E6560)
val CreamTerracotta = Color(0xFFB05433)
val CreamSage = Color(0xFF6B8F71)
val CreamBorder = Color(0xFFE3DACB)

// Deep AMOLED Dark palette
val AmoledBackground = Color(0xFF000000)
val AmoledCardBase = Color(0xFF16161C)
val AmoledElevated = Color(0xFF22222B)
val SubtleBorder = Color(0xFF2C2C38)

// Vibrant Kurzgesagt-style mood accents
val MoodRadCoral = Color(0xFFFF8C42)
val MoodRadGold = Color(0xFFFFD166)
val MoodGoodMint = Color(0xFF38D39F)
val MoodMehSky = Color(0xFF4EA8DE)
val MoodBadPurple = Color(0xFFA663CC)
val MoodAwfulCrimson = Color(0xFFEF476F)

// Accessible foreground/action colors
val MoodOnColor = Color(0xFF121218)
val DestructiveRed = Color(0xFFC81E4B)
val FlameTextLight = Color(0xFFA8420C)

// Khatabook-style status green
val BackupGreen = Color(0xFF22C55E)
val BackupGreenDark = Color(0xFF116A32)

val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFFB5B5C6)
val TextMuted = Color(0xFF9494AA)

/** OpenType tabular numerals so changing digits in timers, counters, and grids never jitter. */
const val TabularNumerals = "tnum"

/**
 * High-contrast mood foreground color for text and icons placed directly on theme surfaces.
 * Keeps vibrant Kurzgesagt hues in dark themes and deepens them to WCAG AA in light themes.
 */
fun Mood.readableColor(isDark: Boolean): Color = if (isDark) {
    color
} else {
    when (this) {
        Mood.RAD -> Color(0xFFB84D0C)
        Mood.GOOD -> Color(0xFF127857)
        Mood.MEH -> Color(0xFF1B6DA1)
        Mood.BAD -> Color(0xFF783A9D)
        Mood.AWFUL -> Color(0xFFBE214B)
    }
}

/**
 * Ensures arbitrary user-picked mood colors remain readable when used as foreground text or icons
 * on light themes (e.g., Warm Cream Minimal).
 */
fun Color.readableOnTheme(isDark: Boolean): Color {
    if (isDark) return this
    val luminance = 0.2126f * red + 0.7152f * green + 0.0722f * blue
    return if (luminance > 0.34f) {
        val factor = ((luminance - 0.14f) / luminance).coerceIn(0.35f, 0.72f)
        Color(
            red = (red * (1f - factor * 0.65f)).coerceIn(0f, 1f),
            green = (green * (1f - factor * 0.65f)).coerceIn(0f, 1f),
            blue = (blue * (1f - factor * 0.65f)).coerceIn(0f, 1f),
            alpha = alpha
        )
    } else {
        this
    }
}

@Immutable
data class DiaryPalette(
    val isDark: Boolean,
    val style: AppThemeStyle,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassFillStrong: Color,
    val glassChipFill: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val onAccent: Color,
    val secondaryAccent: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbTertiary: Color,
    val orbAlpha: Float,
    val statusGreen: Color,
    val onStatusGreen: Color,
    val statusGreenContainer: Color
)

private val WarmCreamPalette = DiaryPalette(
    isDark = false,
    style = AppThemeStyle.WARM_CREAM,
    background = CreamBackground,
    surface = CreamSurface,
    surfaceElevated = CreamElevated,
    glassFillTop = CreamSurface.copy(alpha = 0.78f),
    glassFillBottom = CreamSurface.copy(alpha = 0.62f),
    glassFillStrong = CreamSurface.copy(alpha = 0.86f),
    glassChipFill = CreamEspresso.copy(alpha = 0.06f),
    glassBorderTop = Color.White.copy(alpha = 0.96f),
    glassBorderBottom = CreamEspresso.copy(alpha = 0.10f),
    borderSubtle = CreamEspresso.copy(alpha = 0.11f),
    textPrimary = CreamEspresso,
    textSecondary = CreamSecondaryText,
    textMuted = CreamMutedText,
    onAccent = Color(0xFFFFFDF8),
    secondaryAccent = CreamSage,
    orbPrimary = Color(0xFFE7B89C), // warm terracotta pastel wash
    orbSecondary = Color(0xFFB7CEB8), // muted sage pastel wash
    orbTertiary = Color(0xFFF3DEC0), // soft golden paper wash
    orbAlpha = 0.48f,
    statusGreen = BackupGreenDark,
    onStatusGreen = Color.White,
    statusGreenContainer = BackupGreen.copy(alpha = 0.15f)
)

private val AmoledDarkPalette = DiaryPalette(
    isDark = true,
    style = AppThemeStyle.AMOLED_DARK,
    background = AmoledBackground,
    surface = AmoledCardBase,
    surfaceElevated = AmoledElevated,
    glassFillTop = AmoledCardBase.copy(alpha = 0.54f),
    glassFillBottom = AmoledCardBase.copy(alpha = 0.36f),
    glassFillStrong = AmoledCardBase.copy(alpha = 0.78f),
    glassChipFill = Color.White.copy(alpha = 0.10f),
    glassBorderTop = Color.White.copy(alpha = 0.34f),
    glassBorderBottom = Color.White.copy(alpha = 0.06f),
    borderSubtle = Color.White.copy(alpha = 0.14f),
    textPrimary = TextPrimary,
    textSecondary = TextSecondary,
    textMuted = TextMuted,
    onAccent = AmoledBackground,
    secondaryAccent = MoodRadCoral,
    orbPrimary = MoodRadCoral,
    orbSecondary = MoodBadPurple,
    orbTertiary = MoodGoodMint,
    orbAlpha = 0.44f,
    statusGreen = BackupGreen,
    onStatusGreen = AmoledBackground,
    statusGreenContainer = BackupGreen.copy(alpha = 0.18f)
)

val LocalAccentColor = compositionLocalOf { MoodRadGold }
val LocalSecondaryAccent = compositionLocalOf { MoodRadCoral }
val LocalDiaryPalette = compositionLocalOf { AmoledDarkPalette }
val LocalIsDarkTheme = compositionLocalOf { true }
val LocalThemeStyle = compositionLocalOf { AppThemeStyle.MATERIAL_YOU }

private fun buildTypography(textPrimary: Color, textSecondary: Color): Typography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 31.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.6).sp,
        color = textPrimary
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
        color = textPrimary
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
        color = textPrimary
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        color = textPrimary
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = textPrimary
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = textSecondary
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp,
        color = textSecondary
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        color = textPrimary
    )
)

@Composable
fun CosmicDiaryTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.MATERIAL_YOU,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    moodAccentColor: Color? = null,
    moodSecondaryColor: Color? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()

    val isDark = when (themeStyle) {
        AppThemeStyle.WARM_CREAM -> false
        AppThemeStyle.AMOLED_DARK -> true
        AppThemeStyle.MATERIAL_YOU -> when (themeMode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }
    }

    val useDynamic = themeStyle == AppThemeStyle.MATERIAL_YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val dynamicScheme: ColorScheme? = if (useDynamic) {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }

    val targetPrimary = when {
        dynamicScheme != null -> dynamicScheme.primary
        !isDark -> CreamTerracotta
        else -> moodAccentColor ?: MoodRadGold
    }
    val targetSecondary = when {
        dynamicScheme != null -> dynamicScheme.secondary
        !isDark -> CreamSage
        else -> moodSecondaryColor ?: MoodRadCoral
    }
    val targetTertiary = when {
        dynamicScheme != null -> dynamicScheme.tertiary
        !isDark -> Color(0xFFD6A85E)
        else -> MoodGoodMint
    }

    val targetBase = when {
        dynamicScheme != null && isDark -> AmoledDarkPalette.copy(
            style = AppThemeStyle.MATERIAL_YOU,
            background = dynamicScheme.background,
            surface = dynamicScheme.surfaceContainer,
            surfaceElevated = dynamicScheme.surfaceContainerHigh,
            glassFillTop = dynamicScheme.surfaceContainerHighest.copy(alpha = 0.56f),
            glassFillBottom = dynamicScheme.surfaceContainer.copy(alpha = 0.34f),
            glassFillStrong = dynamicScheme.surfaceContainerHighest.copy(alpha = 0.80f),
            textPrimary = dynamicScheme.onBackground,
            textSecondary = dynamicScheme.onSurfaceVariant,
            textMuted = dynamicScheme.onSurfaceVariant.copy(alpha = 0.80f),
            onAccent = dynamicScheme.onPrimary,
            secondaryAccent = dynamicScheme.secondary,
            orbPrimary = moodAccentColor ?: dynamicScheme.primary,
            orbSecondary = moodSecondaryColor ?: dynamicScheme.secondary,
            orbTertiary = dynamicScheme.tertiary,
            orbAlpha = 0.40f
        )
        dynamicScheme != null && !isDark -> WarmCreamPalette.copy(
            style = AppThemeStyle.MATERIAL_YOU,
            background = dynamicScheme.background,
            surface = dynamicScheme.surfaceContainerLowest,
            surfaceElevated = dynamicScheme.surfaceContainerHigh,
            glassFillTop = Color.White.copy(alpha = 0.78f),
            glassFillBottom = dynamicScheme.surfaceContainerLowest.copy(alpha = 0.62f),
            glassFillStrong = Color.White.copy(alpha = 0.88f),
            textPrimary = dynamicScheme.onBackground,
            textSecondary = dynamicScheme.onSurfaceVariant,
            textMuted = dynamicScheme.onSurfaceVariant.copy(alpha = 0.80f),
            onAccent = dynamicScheme.onPrimary,
            secondaryAccent = dynamicScheme.secondary,
            orbPrimary = moodAccentColor ?: dynamicScheme.primary,
            orbSecondary = moodSecondaryColor ?: dynamicScheme.secondary,
            orbTertiary = dynamicScheme.tertiary,
            orbAlpha = 0.34f
        )
        !isDark -> WarmCreamPalette.copy(
            style = themeStyle,
            orbPrimary = moodAccentColor ?: CreamTerracotta,
            orbSecondary = moodSecondaryColor ?: CreamSage,
            orbTertiary = Color(0xFFF3DEC0),
            orbAlpha = if (moodAccentColor != null) 0.28f else 0.46f
        )
        else -> AmoledDarkPalette.copy(
            style = themeStyle,
            orbPrimary = moodAccentColor ?: MoodRadCoral,
            orbSecondary = moodSecondaryColor ?: MoodBadPurple,
            orbTertiary = if (moodAccentColor != null) moodAccentColor else MoodGoodMint,
            orbAlpha = 0.44f
        )
    }

    val animSpec = tween<Color>(durationMillis = 460)
    val bg by animateColorAsState(targetBase.background, animSpec, label = "bg")
    val surface by animateColorAsState(targetBase.surface, animSpec, label = "surface")
    val surfaceElevated by animateColorAsState(targetBase.surfaceElevated, animSpec, label = "surfaceEl")
    val glassFillTop by animateColorAsState(targetBase.glassFillTop, animSpec, label = "glassTop")
    val glassFillBottom by animateColorAsState(targetBase.glassFillBottom, animSpec, label = "glassBot")
    val glassFillStrong by animateColorAsState(targetBase.glassFillStrong, animSpec, label = "glassStrong")
    val glassChipFill by animateColorAsState(targetBase.glassChipFill, animSpec, label = "glassChip")
    val glassBorderTop by animateColorAsState(targetBase.glassBorderTop, animSpec, label = "borderTop")
    val glassBorderBottom by animateColorAsState(targetBase.glassBorderBottom, animSpec, label = "borderBot")
    val borderSubtle by animateColorAsState(targetBase.borderSubtle, animSpec, label = "borderSubtle")
    val textPrimary by animateColorAsState(targetBase.textPrimary, animSpec, label = "textPri")
    val textSecondary by animateColorAsState(targetBase.textSecondary, animSpec, label = "textSec")
    val textMuted by animateColorAsState(targetBase.textMuted, animSpec, label = "textMut")
    val onAccent by animateColorAsState(targetBase.onAccent, animSpec, label = "onAccent")
    val primary by animateColorAsState(targetPrimary, animSpec, label = "primary")
    val secondary by animateColorAsState(targetSecondary, animSpec, label = "secondary")
    val tertiary by animateColorAsState(targetTertiary, animSpec, label = "tertiary")
    val statusGreen by animateColorAsState(targetBase.statusGreen, animSpec, label = "statusGreen")
    val onStatusGreen by animateColorAsState(targetBase.onStatusGreen, animSpec, label = "onStatusGreen")
    val statusGreenContainer by animateColorAsState(targetBase.statusGreenContainer, animSpec, label = "statusGreenCont")
    val orbPrimary by animateColorAsState(targetBase.orbPrimary, tween(650), label = "orb1")
    val orbSecondary by animateColorAsState(targetBase.orbSecondary, tween(650), label = "orb2")
    val orbTertiary by animateColorAsState(targetBase.orbTertiary, tween(650), label = "orb3")

    val animatedPalette = targetBase.copy(
        background = bg,
        surface = surface,
        surfaceElevated = surfaceElevated,
        glassFillTop = glassFillTop,
        glassFillBottom = glassFillBottom,
        glassFillStrong = glassFillStrong,
        glassChipFill = glassChipFill,
        glassBorderTop = glassBorderTop,
        glassBorderBottom = glassBorderBottom,
        borderSubtle = borderSubtle,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        textMuted = textMuted,
        onAccent = onAccent,
        secondaryAccent = secondary,
        orbPrimary = orbPrimary,
        orbSecondary = orbSecondary,
        orbTertiary = orbTertiary,
        statusGreen = statusGreen,
        onStatusGreen = onStatusGreen,
        statusGreenContainer = statusGreenContainer
    )

    val colorScheme = (dynamicScheme ?: if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onAccent,
            secondary = secondary,
            onSecondary = onAccent,
            tertiary = tertiary,
            onTertiary = AmoledBackground,
            background = bg,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surfaceElevated,
            onSurfaceVariant = textSecondary,
            outline = borderSubtle
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onAccent,
            secondary = secondary,
            onSecondary = onAccent,
            tertiary = tertiary,
            onTertiary = CreamEspresso,
            background = bg,
            onBackground = textPrimary,
            surface = surface,
            onSurface = textPrimary,
            surfaceVariant = surfaceElevated,
            onSurfaceVariant = textSecondary,
            outline = borderSubtle
        )
    }).copy(
        primary = primary,
        onPrimary = onAccent,
        secondary = secondary,
        onSecondary = dynamicScheme?.onSecondary ?: onAccent,
        tertiary = tertiary,
        onTertiary = dynamicScheme?.onTertiary ?: if (isDark) AmoledBackground else CreamEspresso,
        background = bg,
        surface = surface,
        onBackground = textPrimary,
        onSurface = textPrimary,
        surfaceVariant = surfaceElevated,
        onSurfaceVariant = textSecondary
    )

    CompositionLocalProvider(
        LocalAccentColor provides primary,
        LocalSecondaryAccent provides secondary,
        LocalDiaryPalette provides animatedPalette,
        LocalIsDarkTheme provides isDark,
        LocalThemeStyle provides themeStyle
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildTypography(textPrimary, textSecondary),
            content = content
        )
    }
}
