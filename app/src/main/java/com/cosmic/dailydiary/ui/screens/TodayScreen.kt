package com.cosmic.dailydiary.ui.screens

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cosmic.dailydiary.data.ActivityCategory
import com.cosmic.dailydiary.data.ActivityEntity
import com.cosmic.dailydiary.data.AppThemeStyle
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.ui.BackupStatus
import com.cosmic.dailydiary.ui.ComposerState
import com.cosmic.dailydiary.ui.DiaryViewModel
import com.cosmic.dailydiary.ui.components.AddActivityDialog
import com.cosmic.dailydiary.ui.components.AutoBackupStatusPill
import com.cosmic.dailydiary.ui.components.EntryCard
import com.cosmic.dailydiary.ui.components.GlassCard
import com.cosmic.dailydiary.ui.components.GlassPillSurface
import com.cosmic.dailydiary.ui.components.StreakFlamePill
import com.cosmic.dailydiary.ui.components.ThemeSwitcherPill
import com.cosmic.dailydiary.ui.components.rememberCurrentDate
import com.cosmic.dailydiary.ui.components.rememberCurrentHour
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import com.cosmic.dailydiary.ui.theme.MoodOnColor
import com.cosmic.dailydiary.ui.theme.readableColor
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    state: ComposerState,
    activities: List<ActivityEntity>,
    todayEntries: List<DiaryEntry>,
    currentStreak: Int,
    themeStyle: AppThemeStyle,
    backupStatus: BackupStatus,
    onCycleTheme: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenBackupSettings: () -> Unit,
    onSelectMood: (Mood) -> Unit,
    onToggleActivity: (String) -> Unit,
    onAddActivity: (String, String, ActivityCategory) -> Unit,
    onNoteChange: (String) -> Unit,
    onShufflePrompt: () -> Unit,
    onSave: () -> Unit,
    onEditEntry: (DiaryEntry) -> Unit,
    onDeleteEntry: (DiaryEntry) -> Unit,
    onCancelEdit: () -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 116.dp
) {
    val view = LocalView.current
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    val scrollState = rememberScrollState()
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEEE · MMM d") }
    var showAddActivityDialog by remember { mutableStateOf(false) }
    var shuffleRotationTarget by remember { mutableFloatStateOf(0f) }
    val shuffleRotation by animateFloatAsState(
        targetValue = shuffleRotationTarget,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "shuffleRotate"
    )
    val activityMap = remember(activities) { activities.associateBy { it.key } }
    val groupedActivities = remember(activities) {
        ActivityCategory.entries.mapNotNull { category ->
            val items = activities.filter { it.categoryEnum == category }
            if (items.isEmpty()) null else category to items
        }
    }

    val currentDate = rememberCurrentDate()
    val currentHour = rememberCurrentHour()
    val greeting = when (currentHour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Late night log"
    }

    BackHandler(enabled = state.editingEntryId != null) {
        onCancelEdit()
    }

    LaunchedEffect(state.editingEntryId) {
        if (state.editingEntryId != null) {
            scrollState.animateScrollTo(0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .statusBarsPadding()
            .imePadding()
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Expressive Editorial Hero Header + Quick Theme Switcher Pill
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = state.date.format(dateFormatter).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                ThemeSwitcherPill(
                    themeStyle = themeStyle,
                    onCycle = onCycleTheme
                )
            }

            Text(
                text = if (state.editingEntryId != null) {
                    "Edit this moment"
                } else if (state.date == currentDate) {
                    greeting
                } else {
                    "Log a moment"
                },
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 34.sp,
                    lineHeight = 38.sp
                ),
                color = palette.textPrimary
            )

            // Status Badges Row: Glowing Streak Flame + Khatabook-style Auto-Backup On pill
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StreakFlamePill(
                    streakDays = currentStreak,
                    onClick = onOpenStats
                )
                AutoBackupStatusPill(
                    status = backupStatus,
                    onClick = onOpenBackupSettings,
                    compact = true
                )
            }
        }

        // Edit mode banner
        AnimatedVisibility(visible = state.editingEntryId != null) {
            GlassPillSurface(
                shape = RoundedCornerShape(18.dp),
                accentTint = accent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Editing entry from ${DiaryViewModel.formatTimestamp(state.createdAt)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 4.dp)
                    )
                    TextButton(onClick = onCancelEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancel", color = palette.textPrimary)
                    }
                }
            }
        }

        // Interactive Mood Orb Picker Bento Card
        GlassCard(
            shape = RoundedCornerShape(28.dp),
            accentTint = state.selectedMood?.color ?: accent,
            contentPadding = 16.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = "How are you feeling?",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = state.selectedMood?.let { "Vibe: ${it.cosmicTag}" }
                            ?: "Tap an orb to shift the aura",
                        style = MaterialTheme.typography.bodyMedium,
                        color = state.selectedMood?.readableColor(palette.isDark) ?: palette.textMuted
                    )
                }
                state.selectedMood?.let { selected ->
                    GlassPillSurface(accentTint = selected.color) {
                        Text(
                            text = selected.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = selected.readableColor(palette.isDark),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Mood.entries.forEach { mood ->
                    val isSelected = state.selectedMood == mood
                    val moodFg = mood.readableColor(palette.isDark)
                    val scale by animateFloatAsState(
                        targetValue = if (isSelected) 1.10f else 0.94f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "moodOrbScale_${mood.name}"
                    )
                    val orbBg by animateColorAsState(
                        targetValue = if (isSelected) mood.color else mood.color.copy(
                            alpha = if (palette.isDark) 0.18f else 0.14f
                        ),
                        animationSpec = tween(260),
                        label = "moodOrbBg_${mood.name}"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) MoodOnColor else moodFg,
                        animationSpec = tween(240),
                        label = "moodOrbIcon_${mood.name}"
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .scale(scale)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onSelectMood(mood)
                            }
                            .padding(vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .then(
                                    if (isSelected) {
                                        Modifier.shadow(
                                            elevation = 12.dp,
                                            shape = CircleShape,
                                            ambientColor = mood.color,
                                            spotColor = mood.color
                                        )
                                    } else Modifier
                                )
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) {
                                        Brush.radialGradient(
                                            listOf(mood.secondaryColor, mood.color)
                                        )
                                    } else {
                                        Brush.radialGradient(
                                            listOf(orbBg.copy(alpha = orbBg.alpha * 1.3f), orbBg)
                                        )
                                    }
                                )
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    brush = Brush.linearGradient(
                                        listOf(
                                            if (isSelected) Color.White.copy(alpha = 0.85f) else palette.glassBorderTop,
                                            mood.color.copy(alpha = if (isSelected) 0.9f else 0.35f)
                                        )
                                    ),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = mood.icon,
                                contentDescription = mood.label,
                                tint = iconTint,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = mood.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) moodFg else palette.textSecondary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Asymmetric Bento Strip: Today's Snapshot + Quick Prompt Shuffle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = 14.dp
            ) {
                Text(
                    text = "TODAY",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted
                )
                Text(
                    text = "${todayEntries.size}",
                    style = MaterialTheme.typography.displaySmall,
                    color = accent
                )
                Text(
                    text = if (todayEntries.size == 1) "moment logged" else "moments logged",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }

            GlassCard(
                modifier = Modifier
                    .weight(1.35f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(24.dp),
                accentTint = accent,
                contentPadding = 14.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DAILY SPARK",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp)
                    )
                    GlassPillSurface(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            shuffleRotationTarget += 180f
                            onShufflePrompt()
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle prompt",
                                tint = accent,
                                modifier = Modifier
                                    .size(13.dp)
                                    .rotate(shuffleRotation)
                            )
                            Text(
                                text = "Shuffle",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                AnimatedContent(
                    targetState = state.prompt,
                    transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                    label = "promptCrossfade"
                ) { promptText ->
                    Text(
                        text = promptText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Reflection Input Bento Card
        GlassCard(shape = RoundedCornerShape(26.dp), contentPadding = 16.dp) {
            Text(
                text = "Your reflection",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            OutlinedTextField(
                value = state.note,
                onValueChange = onNoteChange,
                placeholder = {
                    Text(
                        text = "Capture a thought, gratitude, or tiny cosmic observation...",
                        color = palette.textMuted
                    )
                },
                minLines = 3,
                maxLines = 8,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = palette.borderSubtle,
                    focusedContainerColor = palette.glassChipFill,
                    unfocusedContainerColor = palette.glassChipFill,
                    cursorColor = accent,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Grouped Activities Glass Bento Card
        GlassCard(shape = RoundedCornerShape(26.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = "What filled your day?",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (state.selectedActivityKeys.isEmpty()) {
                            "Tag activities to spot mood patterns"
                        } else {
                            "${state.selectedActivityKeys.size} selected"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.selectedActivityKeys.isEmpty()) palette.textMuted else accent
                    )
                }
                GlassPillSurface(
                    accentTint = accent,
                    onClick = { showAddActivityDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add custom activity",
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Custom",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            groupedActivities.forEach { (category, categoryItems) ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${category.emoji}  ${category.label.uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categoryItems.forEach { activity ->
                            val selected = activity.key in state.selectedActivityKeys
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onToggleActivity(activity.key)
                                },
                                label = {
                                    Text(
                                        text = "${activity.emoji} ${activity.label}",
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = palette.glassChipFill,
                                    labelColor = palette.textPrimary,
                                    selectedContainerColor = accent,
                                    selectedLabelColor = palette.onAccent
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = palette.borderSubtle,
                                    selectedBorderColor = accent
                                )
                            )
                        }
                    }
                }
            }
        }

        // Save Moment Button
        Button(
            onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onSave()
            },
            enabled = state.selectedMood != null,
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = palette.onAccent,
                disabledContainerColor = palette.glassChipFill,
                disabledContentColor = palette.textMuted
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Rounded.RocketLaunch,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (state.editingEntryId != null) "Update Moment" else "Save Moment",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (state.selectedMood != null) palette.onAccent else palette.textMuted
            )
        }

        AnimatedVisibility(
            visible = state.savedBannerMessage != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val message = state.savedBannerMessage.orEmpty()
            val isErrorBanner = message.contains("failed", ignoreCase = true) ||
                message.contains("no longer exists", ignoreCase = true)
            val bannerAccent = if (isErrorBanner) Mood.AWFUL.readableColor(palette.isDark) else palette.statusGreen
            val bannerBg = if (isErrorBanner) {
                Mood.AWFUL.color.copy(alpha = if (palette.isDark) 0.16f else 0.10f)
            } else {
                palette.statusGreenContainer
            }
            Surface(
                color = bannerBg,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, bannerAccent.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isErrorBanner) Icons.Rounded.Close else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = bannerAccent
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                }
            }
        }

        if (todayEntries.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Today's Moments",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                GlassPillSurface(accentTint = accent) {
                    Text(
                        text = "${todayEntries.size} logged",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            todayEntries.forEach { entry ->
                EntryCard(
                    entry = entry,
                    activityMap = activityMap,
                    onEdit = onEditEntry,
                    onDelete = onDeleteEntry,
                    showDate = false
                )
            }
        }
    }

    if (showAddActivityDialog) {
        AddActivityDialog(
            onDismiss = { showAddActivityDialog = false },
            onAdd = onAddActivity
        )
    }
}
