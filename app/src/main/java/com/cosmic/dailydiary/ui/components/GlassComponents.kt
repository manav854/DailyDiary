package com.cosmic.dailydiary.ui.components

import android.os.Build
import com.cosmic.dailydiary.ui.feedback.FeedbackEvent
import com.cosmic.dailydiary.ui.feedback.LocalFeedbackManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cosmic.dailydiary.data.AppThemeStyle
import com.cosmic.dailydiary.ui.BackupStatus
import com.cosmic.dailydiary.ui.theme.FlameTextLight
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import com.cosmic.dailydiary.ui.theme.MoodRadCoral
import com.cosmic.dailydiary.ui.theme.MoodRadGold
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.Date
import java.util.Locale

/**
 * Full-screen Dynamic Mood Aura background with slowly drifting blurred color orbs.
 * Renders subtle pastel washes in Warm Cream Minimal and vibrant glows in Deep AMOLED Dark.
 * Uses GPU-accelerated RenderEffect blur (Modifier.blur) on Android 12+ for silky 120Hz performance.
 */
@Composable
fun GlassAmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalDiaryPalette.current
    val orb1 = palette.orbPrimary
    val orb2 = palette.orbSecondary
    val orb3 = palette.orbTertiary
    val orbAlpha = palette.orbAlpha

    val infinite = rememberInfiniteTransition(label = "moodAuraOrbs")
    val drift by infinite.animateFloat(
        initialValue = -16f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10_000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraDrift"
    )
    val driftAlt by infinite.animateFloat(
        initialValue = 14f,
        targetValue = -14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 13_000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraDriftAlt"
    )

    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(radius = 84.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RectangleShape)
            .background(palette.background)
    ) {
        // Soft blurred ambient orbs layer behind UI
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(blurModifier)
        ) {
            Box(
                modifier = Modifier
                    .size(340.dp)
                    .offset(x = (-80).dp, y = (-55).dp)
                    .graphicsLayer {
                        translationX = drift.dp.toPx()
                        translationY = (driftAlt * 0.5f).dp.toPx()
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(orb1.copy(alpha = orbAlpha), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .size(300.dp)
                    .align(Alignment.CenterEnd)
                    .offset(x = 95.dp, y = (-60).dp)
                    .graphicsLayer {
                        translationX = driftAlt.dp.toPx()
                        translationY = (drift * 0.7f).dp.toPx()
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(orb2.copy(alpha = orbAlpha * 0.88f), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .size(330.dp)
                    .align(Alignment.BottomStart)
                    .offset(x = (-70).dp, y = 80.dp)
                    .graphicsLayer {
                        translationX = (driftAlt * 0.6f).dp.toPx()
                        translationY = (drift * 0.5f).dp.toPx()
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(orb3.copy(alpha = orbAlpha * 0.82f), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .size(230.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = 55.dp, y = 50.dp)
                    .graphicsLayer {
                        translationX = (drift * 0.5f).dp.toPx()
                        translationY = (-driftAlt * 0.4f).dp.toPx()
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(orb1.copy(alpha = orbAlpha * 0.62f), Color.Transparent)
                        )
                    )
            )
        }

        // Crisp unblurred foreground
        content()
    }
}

/**
 * Reusable GPU-only spring press-scale modifier (~0.97f on press, snappy release).
 * Runs inside `graphicsLayer` with zero relayout for smooth 120Hz/144Hz response.
 */
@Composable
fun Modifier.bouncyPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Shared polished empty state card with soft circular icon badge, supportive copy,
 * and an optional primary action button.
 */
@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    tint: Color = LocalAccentColor.current,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    onAction: (() -> Unit)? = null,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalDiaryPalette.current
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(if (compact) 22.dp else 26.dp),
        contentPadding = if (compact) 18.dp else 24.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 11.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 46.dp else 60.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = if (palette.isDark) 0.16f else 0.12f))
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                tint.copy(alpha = if (palette.isDark) 0.45f else 0.35f),
                                tint.copy(alpha = 0.10f)
                            )
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(if (compact) 22.dp else 28.dp)
                )
            }
            Text(
                text = title,
                style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                val btnInteraction = remember { MutableInteractionSource() }
                Spacer(modifier = Modifier.height(2.dp))
                Button(
                    onClick = onAction,
                    interactionSource = btnInteraction,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tint,
                        contentColor = palette.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
                    modifier = Modifier.bouncyPressScale(btnInteraction)
                ) {
                    if (actionIcon != null) {
                        Icon(
                            imageVector = actionIcon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(actionLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Apple Frosted Glass Bento Card (24dp–28dp rounded corners, translucent glass fill,
 * and delicate 1dp vertical specular gradient border tuned for dark and light themes).
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    accentTint: Color? = null,
    contentPadding: Dp = 18.dp,
    animateSize: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalDiaryPalette.current

    val fillBrush = remember(palette, accentTint) {
        if (accentTint != null) {
            Brush.verticalGradient(
                colors = listOf(
                    accentTint.copy(alpha = if (palette.isDark) 0.14f else 0.08f),
                    palette.glassFillTop,
                    palette.glassFillBottom
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    palette.glassFillTop,
                    palette.glassFillBottom
                )
            )
        }
    }

    val borderBrush = remember(palette, accentTint) {
        val topEdge = if (palette.isDark) {
            palette.glassBorderTop.copy(alpha = 0.36f)
        } else {
            Color.White.copy(alpha = 0.94f)
        }
        val midEdge = accentTint?.copy(alpha = if (palette.isDark) 0.24f else 0.22f)
            ?: palette.glassBorderTop.copy(alpha = if (palette.isDark) 0.14f else 0.42f)
        val bottomEdge = if (palette.isDark) {
            palette.glassBorderBottom.copy(alpha = 0.08f)
        } else {
            palette.borderSubtle.copy(alpha = 0.16f)
        }
        Brush.verticalGradient(
            colors = listOf(
                topEdge,
                midEdge,
                bottomEdge
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (animateSize) {
                    Modifier.animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

/**
 * Compact frosted glass pill/container for badges, theme switchers, and chips.
 */
@Composable
fun GlassPillSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(50),
    accentTint: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalDiaryPalette.current
    val bgBrush = if (accentTint != null) {
        Brush.verticalGradient(
            listOf(
                accentTint.copy(alpha = if (palette.isDark) 0.24f else 0.16f),
                accentTint.copy(alpha = if (palette.isDark) 0.12f else 0.09f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                palette.glassFillTop,
                palette.glassFillBottom
            )
        )
    }
    val borderBrush = Brush.verticalGradient(
        listOf(
            palette.glassBorderTop.copy(alpha = if (accentTint != null) 0.48f else 0.70f),
            (accentTint ?: palette.glassBorderBottom).copy(alpha = if (palette.isDark) 0.14f else 0.20f)
        )
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier.bouncyPressScale(interactionSource, pressedScale = 0.96f)
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(bgBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Quick-toggle Theme Switcher Pill for the Home header (Cream / AMOLED / Dynamic).
 */
@Composable
fun ThemeSwitcherPill(
    themeStyle: AppThemeStyle,
    onCycle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val feedback = LocalFeedbackManager.current
    val palette = LocalDiaryPalette.current
    val accent = LocalAccentColor.current

    GlassPillSurface(
        modifier = modifier,
        accentTint = accent,
        onClick = {
            feedback.play(FeedbackEvent.TAP, view)
            onCycle()
        }
    ) {
        AnimatedContent(
            targetState = themeStyle,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
            label = "themePillContent"
        ) { style ->
            val icon = when (style) {
                AppThemeStyle.WARM_CREAM -> Icons.Rounded.LightMode
                AppThemeStyle.AMOLED_DARK -> Icons.Rounded.DarkMode
                AppThemeStyle.MATERIAL_YOU -> Icons.Rounded.AutoAwesome
            }
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = "Switch theme",
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = style.shortLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Glowing Streak Flame pill for the expressive Home Hero header.
 */
@Composable
fun StreakFlamePill(
    streakDays: Int,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalDiaryPalette.current
    val flameColor = when {
        streakDays <= 0 -> palette.textMuted
        palette.isDark -> MoodRadCoral
        else -> FlameTextLight
    }
    val bgBrush = if (streakDays > 0) {
        Brush.linearGradient(
            listOf(
                MoodRadCoral.copy(alpha = if (palette.isDark) 0.28f else 0.20f),
                MoodRadGold.copy(alpha = if (palette.isDark) 0.18f else 0.14f)
            )
        )
    } else {
        Brush.linearGradient(listOf(palette.glassChipFill, palette.glassChipFill))
    }
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier.bouncyPressScale(interactionSource, pressedScale = 0.96f)
                } else {
                    Modifier
                }
            )
            .clip(RoundedCornerShape(50))
            .background(bgBrush)
            .border(
                width = 1.dp,
                color = if (streakDays > 0) flameColor.copy(alpha = 0.45f) else palette.borderSubtle,
                shape = RoundedCornerShape(50)
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = null,
                tint = flameColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (streakDays == 1) "1 day streak" else "$streakDays day streak",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = com.cosmic.dailydiary.ui.theme.TabularNumerals
                ),
                color = if (streakDays > 0) flameColor else palette.textSecondary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

data class FloatingNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

/**
 * Floating Frosted Glass Pill Dock with glowing active icon halos and smooth spring motion.
 */
@Composable
fun GlassFloatingNavBar(
    items: List<FloatingNavItem>,
    selectedRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val feedback = LocalFeedbackManager.current
    val palette = LocalDiaryPalette.current
    val accent = LocalAccentColor.current
    val pillShape = RoundedCornerShape(34.dp)

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            palette.glassBorderTop,
            accent.copy(alpha = if (palette.isDark) 0.28f else 0.22f),
            palette.glassBorderBottom
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .systemGestureExclusion()
                .shadow(
                    elevation = if (palette.isDark) 20.dp else 14.dp,
                    shape = pillShape,
                    ambientColor = if (palette.isDark) Color.Black else accent.copy(alpha = 0.22f),
                    spotColor = if (palette.isDark) accent.copy(alpha = 0.16f) else accent.copy(alpha = 0.20f)
                )
                .clip(pillShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (palette.isDark) palette.glassFillTop.copy(alpha = 0.62f) else palette.glassFillStrong,
                            palette.glassFillStrong
                        )
                    )
                )
                .border(1.dp, borderBrush, pillShape)
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val currentOnSelect by rememberUpdatedState(onSelect)
            items.forEach { item ->
                key(item.route) {
                    val selected = item.route == selectedRoute
                    val scale by animateFloatAsState(
                        targetValue = if (selected) 1.06f else 0.94f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "dockScale_${item.route}"
                    )
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) accent.copy(alpha = if (palette.isDark) 0.24f else 0.18f) else Color.Transparent,
                        animationSpec = tween(250),
                        label = "dockBg_${item.route}"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (selected) accent else palette.textMuted,
                        animationSpec = tween(220),
                        label = "dockTint_${item.route}"
                    )

                    val interactionSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(26.dp))
                            .semantics { this.selected = selected }
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab
                            ) {
                                feedback.play(FeedbackEvent.TAP, view)
                                currentOnSelect(item.route)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        // Active pill background sits strictly behind the clickable content
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .zIndex(0f)
                                .padding(vertical = 5.dp, horizontal = 2.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(pillBg)
                        )
                        Column(
                            modifier = Modifier
                                .zIndex(1f)
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .scale(scale),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (selected) {
                                    // Subtle glowing halo behind the active icon
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.radialGradient(
                                                    listOf(
                                                        accent.copy(alpha = if (palette.isDark) 0.55f else 0.30f),
                                                        Color.Transparent
                                                    )
                                                )
                                            )
                                    )
                                }
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = iconTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = item.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) palette.textPrimary else palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Khatabook-style green status pill showing live auto-backup state and timestamp.
 */
@Composable
fun AutoBackupStatusPill(
    status: BackupStatus,
    onClick: (() -> Unit)? = null,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalDiaryPalette.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(status.autoBackupEnabled, status.lastBackupTimestamp) {
        if (!status.autoBackupEnabled || status.lastBackupTimestamp <= 0L) return@LaunchedEffect
        nowMillis = System.currentTimeMillis()
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val isActive = status.autoBackupEnabled
    val hasError = isActive && !status.lastBackupError.isNullOrBlank()
    val pillColor = when {
        hasError -> if (palette.isDark) Color(0xFFFF7B9B) else Color(0xFFBE214B)
        isActive -> palette.statusGreen
        else -> palette.textMuted
    }
    val containerColor = when {
        hasError -> Color(0xFFEF476F).copy(alpha = if (palette.isDark) 0.18f else 0.12f)
        isActive -> palette.statusGreenContainer
        else -> palette.glassChipFill
    }

    val text = when {
        !isActive -> "Auto-Backup Off"
        hasError -> if (compact) "Backup Issue" else "Auto-Backup Issue • Tap Retry"
        status.lastBackupTimestamp <= 0L -> if (compact) {
            "Auto-Backup On"
        } else {
            "Auto-Backup On • Ready"
        }
        else -> {
            val rel = formatRelativeBackupTime(status.lastBackupTimestamp, nowMillis)
            if (compact) {
                "Auto-Backup On • $rel"
            } else {
                "Auto-Backup On • $rel (${status.lastBackupEntryCount} saved)"
            }
        }
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        color = containerColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, pillColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (isActive && !hasError) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = pillColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = pillColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatRelativeBackupTime(timestamp: Long, now: Long): String {
    val diffSec = ((now - timestamp).coerceAtLeast(0L)) / 1000L
    return when {
        diffSec < 60 -> "Saved just now"
        diffSec < 3600 -> "Saved ${diffSec / 60}m ago"
        diffSec < 86_400 -> "Saved ${diffSec / 3600}h ago"
        else -> {
            val formatter = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
            "Saved ${formatter.format(Date(timestamp))}"
        }
    }
}

/**
 * Returns the current [LocalDate], refreshing on lifecycle resume and after midnight.
 */
@Composable
fun rememberCurrentDate(): LocalDate {
    var today by remember { mutableStateOf(LocalDate.now()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                today = LocalDate.now()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(today) {
        val now = ZonedDateTime.now()
        val nextMidnight = today.plusDays(1).atStartOfDay(now.zone)
        val millisUntilMidnight = (Duration.between(now, nextMidnight).toMillis() + 500L)
            .coerceIn(1_000L, 86_401_000L)
        delay(millisUntilMidnight)
        today = LocalDate.now()
    }

    return today
}

/**
 * Returns the current hour (0..23), refreshing on lifecycle resume and at the top of each hour.
 */
@Composable
fun rememberCurrentHour(): Int {
    var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hour = LocalTime.now().hour
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(hour) {
        val now = LocalTime.now()
        val millisToNextHour = (((59 - now.minute) * 60L + (60 - now.second)) * 1_000L + 500L)
            .coerceIn(1_000L, 3_601_000L)
        delay(millisToNextHour)
        hour = LocalTime.now().hour
    }

    return hour
}
