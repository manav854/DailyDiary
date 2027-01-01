package com.cosmic.dailydiary.ui.screens

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cosmic.dailydiary.data.ActivityCategory
import com.cosmic.dailydiary.data.ActivityEntity
import com.cosmic.dailydiary.data.AppThemeStyle
import com.cosmic.dailydiary.data.DefaultMoods
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.MoodEntity
import com.cosmic.dailydiary.data.MoodIconCatalog
import com.cosmic.dailydiary.data.OnThisDayMemory
import com.cosmic.dailydiary.data.PhotoStorageManager
import com.cosmic.dailydiary.data.TagUtils
import com.cosmic.dailydiary.data.WritingTemplate
import com.cosmic.dailydiary.ui.BackupStatus
import com.cosmic.dailydiary.ui.ComposerState
import com.cosmic.dailydiary.ui.DiaryViewModel
import com.cosmic.dailydiary.ui.components.AddActivityDialog
import com.cosmic.dailydiary.ui.components.AutoBackupStatusPill
import com.cosmic.dailydiary.ui.components.EntryCard
import com.cosmic.dailydiary.ui.components.EntryDetailDialog
import com.cosmic.dailydiary.ui.components.GlassCard
import com.cosmic.dailydiary.ui.components.GlassPillSurface
import com.cosmic.dailydiary.ui.components.LocalPhotoThumbnail
import com.cosmic.dailydiary.ui.components.PhotoViewerDialog
import com.cosmic.dailydiary.ui.components.StreakFlamePill
import com.cosmic.dailydiary.ui.components.ThemeSwitcherPill
import com.cosmic.dailydiary.ui.components.rememberCurrentDate
import com.cosmic.dailydiary.ui.components.rememberCurrentHour
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import com.cosmic.dailydiary.ui.theme.MoodOnColor
import com.cosmic.dailydiary.ui.theme.readableColor
import com.cosmic.dailydiary.ui.theme.readableOnTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    state: ComposerState,
    moods: List<MoodEntity>,
    activities: List<ActivityEntity>,
    todayEntries: List<DiaryEntry>,
    onThisDayMemories: List<OnThisDayMemory> = emptyList(),
    availableTags: List<Pair<String, Int>> = emptyList(),
    currentStreak: Int,
    themeStyle: AppThemeStyle,
    backupStatus: BackupStatus,
    onCycleTheme: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenBackupSettings: () -> Unit,
    onSelectMoodEntity: (MoodEntity) -> Unit,
    onToggleActivity: (String) -> Unit,
    onAddActivity: (String, String, ActivityCategory) -> Unit,
    onAddTag: (String) -> Unit = {},
    onRemoveTag: (String) -> Unit = {},
    onToggleTag: (String) -> Unit = {},
    onApplyTemplate: (WritingTemplate, Boolean) -> Unit,
    onNoteChange: (String) -> Unit,
    onAddPhoto: (String) -> Unit,
    onRemovePhoto: (String) -> Unit,
    onShufflePrompt: () -> Unit,
    onSave: () -> Unit,
    onEditEntry: (DiaryEntry) -> Unit,
    onDeleteEntry: (DiaryEntry) -> Unit,
    onCancelEdit: () -> Unit,
    bottomContentPadding: Dp = 116.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    val scrollState = rememberScrollState()
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEEE · MMM d") }
    val memoryDateFormatter = remember { DateTimeFormatter.ofPattern("MMM d, yyyy") }
    val today = rememberCurrentDate()
    val currentHour = rememberCurrentHour()

    var showAddActivityDialog by remember { mutableStateOf(false) }
    var pendingTemplate by remember { mutableStateOf<WritingTemplate?>(null) }
    var viewingPhoto by remember { mutableStateOf<String?>(null) }
    var viewingMemory by remember { mutableStateOf<OnThisDayMemory?>(null) }
    var memoryIndex by remember { mutableIntStateOf(0) }
    var showTagInput by remember { mutableStateOf(false) }
    var tagInputText by remember { mutableStateOf("") }
    var photoError by remember { mutableStateOf<String?>(null) }
    var collapsedCategories by remember { mutableStateOf<Set<ActivityCategory>>(emptySet()) }
    var shuffleRotationTarget by remember { mutableFloatStateOf(0f) }
    val shuffleRotation by animateFloatAsState(
        targetValue = shuffleRotationTarget,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "shuffleRotate"
    )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                PhotoStorageManager.saveCompressedPhoto(context, uri)
                    .onSuccess { fileName ->
                        photoError = null
                        onAddPhoto(fileName)
                    }
                    .onFailure { err ->
                        photoError = err.localizedMessage ?: "Could not attach photo"
                    }
            }
        }
    }

    val activeMoods = remember(moods) {
        moods.filter { !it.isArchived }.ifEmpty { DefaultMoods.list }
    }
    val moodMap = remember(moods) { moods.associateBy { it.key } }
    val activeMoodEntity = remember(state.selectedMoodKey, state.selectedMood, moods) {
        moodMap[state.selectedMoodKey]
            ?: activeMoods.firstOrNull { it.level == state.selectedMood?.level }
    }

    val activityMap = remember(activities) { activities.associateBy { it.key } }
    val groupedActivities = remember(activities) {
        val visible = activities.filter { !it.isArchived }
        ActivityCategory.entries.mapNotNull { category ->
            val items = visible.filter { it.categoryEnum == category }
            if (items.isEmpty()) null else category to items
        }
    }

    BackHandler(enabled = state.editingEntryId != null) {
        onCancelEdit()
    }

    LaunchedEffect(state.editingEntryId) {
        if (state.editingEntryId != null) {
            scrollState.animateScrollTo(0)
        }
    }

    val greeting = when (currentHour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Late night log"
    }

    val selectedMoodBaseColor = activeMoodEntity?.let { Color(it.colorHex) } ?: state.selectedMood?.color
    val selectedMoodReadableColor = activeMoodEntity?.let {
        Color(it.colorHex).readableOnTheme(palette.isDark)
    } ?: state.selectedMood?.readableColor(palette.isDark)
    val isSaveBannerError = state.savedBannerMessage?.let {
        it.contains("failed", ignoreCase = true) || it.contains("no longer exists", ignoreCase = true)
    } == true

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .statusBarsPadding()
            .imePadding()
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Header + Quick Theme Switcher Pill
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
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                ThemeSwitcherPill(
                    themeStyle = themeStyle,
                    onCycle = onCycleTheme
                )
            }

            Text(
                text = if (state.editingEntryId != null) {
                    "Edit this moment"
                } else if (state.date == today) {
                    greeting
                } else {
                    "Log a moment"
                },
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 34.sp,
                    lineHeight = 38.sp
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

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
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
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

        // Interactive Custom Mood Orb Picker Bento Card
        GlassCard(
            shape = RoundedCornerShape(28.dp),
            accentTint = selectedMoodBaseColor ?: accent,
            contentPadding = 16.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "How are you feeling?",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeMoodEntity?.cosmicTag?.takeIf { it.isNotBlank() }?.let { "Vibe: $it" }
                            ?: "Tap an orb to shift the aura",
                        style = MaterialTheme.typography.bodyMedium,
                        color = selectedMoodReadableColor ?: palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                activeMoodEntity?.let { selected ->
                    val badgeColor = Color(selected.colorHex)
                    GlassPillSurface(accentTint = badgeColor) {
                        Text(
                            text = selected.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = badgeColor,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            val useScrollRow = activeMoods.size > 5
            val moodRowModifier = if (useScrollRow) {
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 4.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            }

            Row(
                modifier = moodRowModifier,
                horizontalArrangement = if (useScrollRow) {
                    Arrangement.spacedBy(10.dp)
                } else {
                    Arrangement.SpaceBetween
                }
            ) {
                activeMoods.forEach { moodEntity ->
                    val moodColor = Color(moodEntity.colorHex)
                    val moodSecondary = Color(moodEntity.secondaryColorHex)
                    val moodIcon = MoodIconCatalog.iconForKey(moodEntity.iconKey)
                    val isSelected = state.selectedMoodKey == moodEntity.key ||
                        (state.selectedMoodKey.isBlank() && state.selectedMood?.level == moodEntity.level)
                    val scale by animateFloatAsState(
                        targetValue = if (isSelected) 1.10f else 0.94f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "moodOrbScale_${moodEntity.key}"
                    )
                    val orbBg by animateColorAsState(
                        targetValue = if (isSelected) moodColor else moodColor.copy(
                            alpha = if (palette.isDark) 0.18f else 0.14f
                        ),
                        animationSpec = tween(260),
                        label = "moodOrbBg_${moodEntity.key}"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) MoodOnColor else moodColor,
                        animationSpec = tween(240),
                        label = "moodOrbIcon_${moodEntity.key}"
                    )

                    val itemModifier = (if (useScrollRow) Modifier.width(60.dp) else Modifier.weight(1f))
                        .scale(scale)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onSelectMoodEntity(moodEntity)
                        }
                        .padding(vertical = 4.dp, horizontal = 2.dp)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = itemModifier
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .then(
                                    if (isSelected) {
                                        Modifier.shadow(
                                            elevation = 12.dp,
                                            shape = CircleShape,
                                            ambientColor = moodColor,
                                            spotColor = moodColor
                                        )
                                    } else Modifier
                                )
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) {
                                        Brush.radialGradient(listOf(moodSecondary, moodColor))
                                    } else {
                                        Brush.radialGradient(
                                            listOf(orbBg.copy(alpha = (orbBg.alpha * 1.3f).coerceAtMost(1f)), orbBg)
                                        )
                                    }
                                )
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    brush = Brush.linearGradient(
                                        listOf(
                                            if (isSelected) Color.White.copy(alpha = 0.85f) else palette.glassBorderTop,
                                            moodColor.copy(alpha = if (isSelected) 0.9f else 0.35f)
                                        )
                                    ),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = moodIcon,
                                contentDescription = moodEntity.label,
                                tint = iconTint,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = moodEntity.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) moodColor else palette.textSecondary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Asymmetric Bento Strip: Today's Count + Daily Spark / Prompt
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(
                modifier = Modifier
                    .weight(0.82f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = 14.dp
            ) {
                Text("TODAY", style = MaterialTheme.typography.labelMedium, color = palette.textMuted, maxLines = 1)
                Text("${todayEntries.size}", style = MaterialTheme.typography.displaySmall, color = accent)
                Text(
                    text = if (todayEntries.size == 1) "moment logged" else "moments logged",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 2
                )
            }

            GlassCard(
                modifier = Modifier
                    .weight(1.38f)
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
                        text = if (state.selectedTemplate == WritingTemplate.KURZGESAGT) {
                            "DAILY SPARK"
                        } else {
                            state.selectedTemplate.label.uppercase()
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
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
                                modifier = Modifier.size(13.dp).rotate(shuffleRotation)
                            )
                            Text(
                                text = "Shuffle",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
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

        // "On This Day" Bento Card (1 year ago / 1 month ago memories)
        if (onThisDayMemories.isNotEmpty()) {
            val safeIndex = memoryIndex.coerceIn(0, onThisDayMemories.lastIndex)
            val activeMemory = onThisDayMemories[safeIndex]
            val memoryEntry = activeMemory.entry
            val memoryCustomMood = moodMap[memoryEntry.customMoodKey]
            val memoryBaseColor = memoryCustomMood?.let { Color(it.colorHex) } ?: memoryEntry.mood.color
            val memoryMoodColor = if (memoryCustomMood != null) {
                memoryBaseColor.readableOnTheme(palette.isDark)
            } else {
                memoryEntry.mood.readableColor(palette.isDark)
            }
            val memoryMoodIcon = memoryCustomMood?.let { MoodIconCatalog.iconForKey(it.iconKey) } ?: memoryEntry.mood.icon
            val memoryDateLabel = remember(memoryEntry.date) {
                runCatching {
                    LocalDate.parse(memoryEntry.date).format(memoryDateFormatter)
                }.getOrDefault(memoryEntry.date)
            }
            val memoryTags = remember(memoryEntry.tagsCsv, memoryEntry.note) { memoryEntry.effectiveTags }

            GlassCard(
                modifier = Modifier.clickable { viewingMemory = activeMemory },
                shape = RoundedCornerShape(26.dp),
                accentTint = memoryBaseColor,
                contentPadding = 16.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(memoryBaseColor.copy(alpha = if (palette.isDark) 0.22f else 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = memoryMoodColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "ON THIS DAY",
                                style = MaterialTheme.typography.labelMedium,
                                color = memoryMoodColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${activeMemory.period.label} · $memoryDateLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GlassPillSurface(accentTint = memoryBaseColor) {
                            Text(
                                text = activeMemory.period.badge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = memoryMoodColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (onThisDayMemories.size > 1) {
                            IconButton(
                                onClick = {
                                    memoryIndex = if (safeIndex == 0) onThisDayMemories.lastIndex else safeIndex - 1
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ChevronLeft,
                                    contentDescription = "Previous memory",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "${safeIndex + 1}/${onThisDayMemories.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted
                            )
                            IconButton(
                                onClick = {
                                    memoryIndex = (safeIndex + 1) % onThisDayMemories.size
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = "Next memory",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(memoryBaseColor.copy(alpha = if (palette.isDark) 0.18f else 0.14f))
                            .border(1.dp, memoryBaseColor.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = memoryMoodIcon,
                            contentDescription = memoryCustomMood?.label ?: memoryEntry.mood.label,
                            tint = memoryMoodColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = memoryEntry.note.ifBlank { memoryEntry.prompt.ifBlank { "Tap to revisit this memory." } },
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        memoryTags.take(3).forEach { tag ->
                            Surface(
                                color = accent.copy(alpha = if (palette.isDark) 0.14f else 0.10f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.5.dp, accent.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Tap to open ›",
                        style = MaterialTheme.typography.labelMedium,
                        color = memoryMoodColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Reflection Input + Writing Templates + #Tags + Photo Attachments Card
        GlassCard(shape = RoundedCornerShape(26.dp), contentPadding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Your reflection",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                GlassPillSurface(
                    onClick = {
                        if (state.attachedPhotos.size >= 4) {
                            photoError = "Maximum 4 photos per entry"
                        } else {
                            runCatching {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }.onFailure {
                                photoError = "Photo picker unavailable on this device"
                            }
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Attach photo",
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (state.attachedPhotos.isEmpty()) "Photo" else "${state.attachedPhotos.size}/4",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Writing Templates selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WritingTemplate.entries.forEach { template ->
                    val selected = state.selectedTemplate == template
                    FilterChip(
                        selected = selected,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            if (template == WritingTemplate.KURZGESAGT || state.note.isBlank()) {
                                onApplyTemplate(template, false)
                            } else {
                                pendingTemplate = template
                            }
                        },
                        label = {
                            Text(
                                text = "${template.emoji} ${template.label}",
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        },
                        shape = RoundedCornerShape(50),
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

            OutlinedTextField(
                value = state.note,
                onValueChange = onNoteChange,
                placeholder = {
                    Text(
                        text = "Capture a thought, gratitude, or add #tags inline...",
                        color = palette.textMuted
                    )
                },
                minLines = 3,
                maxLines = 9,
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

            // Quick #Tags selector & auto-parsed hashtag preview
            val inlineTags = remember(state.note) { TagUtils.extractHashtagsFromText(state.note) }
            val mergedTagPreview = remember(state.selectedTags, inlineTags) {
                (state.selectedTags + inlineTags).distinct()
            }
            val suggestedTags = remember(availableTags, mergedTagPreview) {
                (availableTags.map { it.first } + TagUtils.defaultSuggestions)
                    .distinct()
                    .take(12)
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tag,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (mergedTagPreview.isEmpty()) "TAGS" else "TAGS (${mergedTagPreview.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted
                        )
                    }
                    GlassPillSurface(
                        accentTint = if (showTagInput) accent else null,
                        onClick = { showTagInput = !showTagInput }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (showTagInput) Icons.Rounded.Close else Icons.Rounded.Add,
                                contentDescription = if (showTagInput) "Close tag input" else "Add tag",
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (showTagInput) "Done" else "Tag",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showTagInput) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = tagInputText,
                            onValueChange = { if (it.length <= TagUtils.MAX_TAG_LENGTH + 1) tagInputText = it },
                            placeholder = { Text("Add tag (e.g. gratitude)", color = palette.textMuted) },
                            prefix = { Text("#", color = accent, fontWeight = FontWeight.Bold) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    onAddTag(tagInputText)
                                    tagInputText = ""
                                }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent,
                                unfocusedBorderColor = palette.borderSubtle,
                                focusedContainerColor = palette.glassChipFill,
                                unfocusedContainerColor = palette.glassChipFill,
                                cursorColor = accent,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onAddTag(tagInputText)
                                tagInputText = ""
                            },
                            enabled = TagUtils.normalizeTag(tagInputText) != null,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = palette.onAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text("Add", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (mergedTagPreview.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        mergedTagPreview.forEach { tag ->
                            val isExplicit = tag in state.selectedTags
                            Surface(
                                color = accent.copy(alpha = if (palette.isDark) 0.22f else 0.14f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                                modifier = if (isExplicit) {
                                    Modifier.clip(RoundedCornerShape(50)).clickable { onRemoveTag(tag) }
                                } else Modifier
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (isExplicit) "#$tag" else "#$tag · auto",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accent,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                    if (isExplicit) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove #$tag",
                                            tint = accent,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    suggestedTags.forEach { suggestion ->
                        val selected = suggestion in mergedTagPreview
                        FilterChip(
                            selected = selected,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onToggleTag(suggestion)
                            },
                            label = {
                                Text(
                                    text = "#$suggestion",
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = palette.glassChipFill,
                                labelColor = palette.textSecondary,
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

            photoError?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = Mood.AWFUL.readableColor(palette.isDark)
                )
            }

            if (state.attachedPhotos.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.attachedPhotos.forEach { fileName ->
                        LocalPhotoThumbnail(
                            fileName = fileName,
                            size = 76.dp,
                            onClick = { viewingPhoto = fileName },
                            onRemove = { onRemovePhoto(fileName) }
                        )
                    }
                }
            }
        }

        // Collapsible Grouped Activities Bento Card
        GlassCard(shape = RoundedCornerShape(26.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "What filled your day?",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.selectedActivityKeys.isEmpty()) {
                            "Tap group headers to fold or expand"
                        } else {
                            "${state.selectedActivityKeys.size} selected"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.selectedActivityKeys.isEmpty()) palette.textMuted else accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                            color = accent
                        )
                    }
                }
            }

            groupedActivities.forEach { (category, categoryItems) ->
                val isCollapsed = category in collapsedCategories
                val selectedInGroup = categoryItems.count { it.key in state.selectedActivityKeys }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                collapsedCategories = if (isCollapsed) {
                                    collapsedCategories - category
                                } else {
                                    collapsedCategories + category
                                }
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${category.emoji}  ${category.label.uppercase()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted
                            )
                            if (selectedInGroup > 0) {
                                Surface(
                                    color = accent.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "$selectedInGroup",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = if (isCollapsed) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                            contentDescription = if (isCollapsed) "Expand" else "Collapse",
                            tint = palette.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    AnimatedVisibility(visible = !isCollapsed) {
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
                                            maxLines = 1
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
            Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(20.dp))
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
            val bannerAccent = if (isSaveBannerError) Mood.AWFUL.readableColor(palette.isDark) else palette.statusGreen
            val bannerBg = if (isSaveBannerError) Mood.AWFUL.color.copy(alpha = 0.16f) else palette.statusGreenContainer
            Surface(
                color = bannerBg,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, bannerAccent.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isSaveBannerError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = bannerAccent
                    )
                    Text(
                        text = state.savedBannerMessage.orEmpty(),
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
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                GlassPillSurface(accentTint = accent) {
                    Text(
                        text = "${todayEntries.size} logged",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            todayEntries.forEach { entry ->
                EntryCard(
                    entry = entry,
                    activityMap = activityMap,
                    moodMap = moodMap,
                    onEdit = onEditEntry,
                    onDelete = onDeleteEntry,
                    showDate = false
                )
            }
        }
    }

    pendingTemplate?.let { template ->
        AlertDialog(
            onDismissRequest = { pendingTemplate = null },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Apply ${template.emoji} ${template.label}?", fontWeight = FontWeight.Bold) },
            text = { Text("Would you like to append this template below your current text or replace it?") },
            confirmButton = {
                Button(
                    onClick = {
                        onApplyTemplate(template, false)
                        pendingTemplate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccent)
                ) {
                    Text("Append")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            onApplyTemplate(template, true)
                            pendingTemplate = null
                        }
                    ) { Text("Replace", color = Mood.AWFUL.readableColor(palette.isDark)) }
                    TextButton(onClick = { pendingTemplate = null }) {
                        Text("Cancel", color = palette.textSecondary)
                    }
                }
            }
        )
    }

    viewingMemory?.let { memory ->
        EntryDetailDialog(
            entry = memory.entry,
            activityMap = activityMap,
            moodMap = moodMap,
            periodBadge = "${memory.period.badge} · ${memory.period.label.uppercase()}",
            onEdit = onEditEntry,
            onDismiss = { viewingMemory = null }
        )
    }

    viewingPhoto?.let { file ->
        PhotoViewerDialog(fileName = file, onDismiss = { viewingPhoto = null })
    }

    if (showAddActivityDialog) {
        AddActivityDialog(
            onDismiss = { showAddActivityDialog = false },
            onAdd = onAddActivity
        )
    }
}
