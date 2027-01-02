package com.cosmic.dailydiary.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cosmic.dailydiary.data.ActivityEntity
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.MoodEntity
import com.cosmic.dailydiary.ui.DiaryViewModel
import com.cosmic.dailydiary.ui.components.EntryCard
import com.cosmic.dailydiary.ui.components.GlassCard
import com.cosmic.dailydiary.ui.components.GlassPillSurface
import com.cosmic.dailydiary.ui.components.rememberCurrentDate
import com.cosmic.dailydiary.ui.feedback.FeedbackEvent
import com.cosmic.dailydiary.ui.feedback.LocalFeedbackManager
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import com.cosmic.dailydiary.ui.theme.MoodOnColor
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    displayedMonth: YearMonth,
    selectedDate: LocalDate,
    entries: List<DiaryEntry>,
    activities: List<ActivityEntity>,
    moods: List<MoodEntity> = emptyList(),
    availableTags: List<Pair<String, Int>> = emptyList(),
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onJumpToToday: () -> Unit = {},
    onWriteForDate: (LocalDate) -> Unit = {},
    onEditEntry: (DiaryEntry) -> Unit,
    onDeleteEntry: (DiaryEntry) -> Unit,
    bottomContentPadding: Dp = 116.dp,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val feedback = LocalFeedbackManager.current
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    val today = rememberCurrentDate()

    var searchQuery by remember { mutableStateOf("") }
    var showFilters by remember { mutableStateOf(false) }
    var moodFilterLevel by remember { mutableStateOf<Int?>(null) }
    var activityFilterKey by remember { mutableStateOf<String?>(null) }
    var tagFilter by remember { mutableStateOf<String?>(null) }

    val activityMap = remember(activities) { activities.associateBy { it.key } }
    val moodMap = remember(moods) { moods.associateBy { it.key } }
    val entriesByDate = remember(entries) { entries.groupBy { it.date } }

    val displayResult = remember(
        entries,
        searchQuery,
        moodFilterLevel,
        activityFilterKey,
        tagFilter,
        selectedDate,
        activityMap,
        moodMap
    ) {
        DiaryViewModel.resolveEntriesDisplay(
            entries = entries,
            query = searchQuery,
            moodFilterLevel = moodFilterLevel,
            activityFilterKey = activityFilterKey,
            selectedDate = selectedDate,
            activityMap = activityMap,
            moodMap = moodMap,
            tagFilter = tagFilter
        )
    }

    val activeFilterCount = (if (moodFilterLevel != null) 1 else 0) +
        (if (activityFilterKey != null) 1 else 0) +
        (if (tagFilter != null) 1 else 0)
    val isSearchOrFilterActive = displayResult.isMultiDateSearchActive
    val displayedEntries = displayResult.entries
    val filterActivities = remember(activities) { activities.filter { !it.isArchived } }
    val selectedDateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy") }
    val shortDateFormatter = remember { DateTimeFormatter.ofPattern("MMM d, yyyy") }
    val monthLabel = remember(displayedMonth) {
        "${displayedMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${displayedMonth.year}"
    }
    val isShowingCurrentMonthAndToday =
        displayedMonth == YearMonth.from(today) && selectedDate == today

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("TIMELINE", style = MaterialTheme.typography.labelMedium, color = accent)
                    Text("Entries", style = MaterialTheme.typography.displaySmall, color = palette.textPrimary)
                }
                if (!isShowingCurrentMonthAndToday) {
                    GlassPillSurface(
                        accentTint = accent,
                        onClick = {
                            feedback.play(FeedbackEvent.TAP, view)
                            onJumpToToday()
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Today,
                                contentDescription = "Jump to today",
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Today",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Frosted-Glass Bento Month Calendar (with small mood-colored indicator dots)
        item {
            GlassCard(shape = RoundedCornerShape(26.dp), contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = {
                        feedback.play(FeedbackEvent.TAP, view)
                        onPreviousMonth()
                    }) {
                        Text("‹", fontSize = 26.sp, color = accent, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        feedback.play(FeedbackEvent.TAP, view)
                        onNextMonth()
                    }) {
                        Text("›", fontSize = 26.sp, color = accent, fontWeight = FontWeight.Bold)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach { day ->
                        Text(
                            text = day,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val firstDay = displayedMonth.atDay(1)
                val leadingEmpty = firstDay.dayOfWeek.value - 1
                val daysInMonth = displayedMonth.lengthOfMonth()
                val rows = (leadingEmpty + daysInMonth + 6) / 7

                val colorScheme = MaterialTheme.colorScheme
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (row in 0 until rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            for (col in 0 until 7) {
                                val cellIndex = row * 7 + col
                                val dayNumber = cellIndex - leadingEmpty + 1
                                if (dayNumber in 1..daysInMonth) {
                                    val date = displayedMonth.atDay(dayNumber)
                                    val dayEntries = entriesByDate[date.toString()].orEmpty()
                                    val isToday = date == today
                                    val isSelected = date == selectedDate
                                    val isFuture = date.isAfter(today)
                                    val cellStyle = resolveCalendarDayCellStyle(
                                        isDark = palette.isDark,
                                        primary = colorScheme.primary,
                                        surfaceVariant = colorScheme.surfaceVariant,
                                        onSurface = colorScheme.onSurface,
                                        outlineVariant = colorScheme.outlineVariant,
                                        isSelected = isSelected,
                                        isToday = isToday,
                                        hasEntries = dayEntries.isNotEmpty(),
                                        isFuture = isFuture
                                    )
                                    val dotColors = dayEntries
                                        .take(3)
                                        .map { entry ->
                                            moodMap[entry.customMoodKey]?.let { Color(it.colorHex) }
                                                ?: entry.mood.color
                                        }

                                    val cellShape = RoundedCornerShape(13.dp)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(cellShape)
                                            .background(cellStyle.backgroundColor)
                                            .then(
                                                if (cellStyle.borderWidth > 0.dp) {
                                                    Modifier.border(
                                                        width = cellStyle.borderWidth,
                                                        color = cellStyle.borderColor,
                                                        shape = cellShape
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable {
                                                feedback.play(FeedbackEvent.TAP, view)
                                                onSelectDate(date)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = dayNumber.toString(),
                                                fontSize = 13.sp,
                                                lineHeight = 15.sp,
                                                fontWeight = cellStyle.fontWeight,
                                                color = cellStyle.textColor,
                                                maxLines = 1
                                            )
                                            if (dotColors.isNotEmpty()) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    dotColors.forEach { dotColor ->
                                                        Box(
                                                            modifier = Modifier
                                                                .size(if (dotColors.size == 1) 6.dp else 5.dp)
                                                                .clip(CircleShape)
                                                                .background(dotColor)
                                                        )
                                                    }
                                                }
                                            } else {
                                                Spacer(modifier = Modifier.size(6.dp))
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Mood.entries.forEach { mood ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(mood.color))
                            Text(mood.label, style = MaterialTheme.typography.labelMedium, color = palette.textMuted, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Compact Search & Filter Card (switches to multi-date results only when active)
        item {
            GlassCard(shape = RoundedCornerShape(24.dp), contentPadding = 12.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                "Search all dates, #tags, prompts…",
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = palette.textMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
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
                    GlassPillSurface(
                        shape = RoundedCornerShape(14.dp),
                        accentTint = if (showFilters || activeFilterCount > 0) accent else null,
                        onClick = {
                            feedback.play(FeedbackEvent.TAP, view)
                            showFilters = !showFilters
                        }
                    ) {
                        Box(modifier = Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = "Filter entries",
                                tint = if (showFilters || activeFilterCount > 0) accent else palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            if (activeFilterCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                            }
                        }
                    }
                }

                if (!showFilters && tagFilter != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = true,
                            onClick = { tagFilter = null },
                            label = { Text("#$tagFilter", maxLines = 1) },
                            trailingIcon = {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear tag filter", modifier = Modifier.size(14.dp))
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent,
                                selectedLabelColor = palette.onAccent,
                                selectedTrailingIconColor = palette.onAccent
                            )
                        )
                    }
                }

                AnimatedVisibility(visible = showFilters) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("FILTER BY MOOD", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Mood.entries.forEach { mood ->
                                val selected = moodFilterLevel == mood.level
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        feedback.play(FeedbackEvent.TAP, view)
                                        moodFilterLevel = if (selected) null else mood.level
                                    },
                                    label = { Text(mood.label, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = palette.glassChipFill,
                                        labelColor = palette.textPrimary,
                                        selectedContainerColor = mood.color,
                                        selectedLabelColor = MoodOnColor
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = palette.borderSubtle,
                                        selectedBorderColor = mood.color
                                    )
                                )
                            }
                        }

                        if (availableTags.isNotEmpty()) {
                            Text("FILTER BY #TAG", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                availableTags.forEach { (tag, count) ->
                                    val selected = tagFilter == tag
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            feedback.play(FeedbackEvent.TAP, view)
                                            tagFilter = if (selected) null else tag
                                        },
                                        label = { Text("#$tag · $count", maxLines = 1) },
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

                        Text("FILTER BY ACTIVITY", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            filterActivities.forEach { act ->
                                val selected = activityFilterKey == act.key
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        feedback.play(FeedbackEvent.TAP, view)
                                        activityFilterKey = if (selected) null else act.key
                                    },
                                    label = { Text("${act.emoji} ${act.label}", maxLines = 1) },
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

        // Section Header: strictly Selected Date by default, or Search/Filter Results across all dates
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val heading = if (isSearchOrFilterActive) {
                    "Search Results (${displayedEntries.size})"
                } else if (selectedDate == today) {
                    "Today · ${selectedDate.format(shortDateFormatter)}"
                } else {
                    selectedDate.format(selectedDateFormatter)
                }
                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                if (isSearchOrFilterActive) {
                    GlassPillSurface(
                        onClick = {
                            feedback.play(FeedbackEvent.TAP, view)
                            searchQuery = ""
                            moodFilterLevel = null
                            activityFilterKey = null
                            tagFilter = null
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear filters", tint = palette.textSecondary, modifier = Modifier.size(14.dp))
                            Text("Clear", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                        }
                    }
                } else if (displayedEntries.isNotEmpty()) {
                    GlassPillSurface(accentTint = accent) {
                        Text(
                            text = if (displayedEntries.size == 1) "1 entry" else "${displayedEntries.size} entries",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        if (displayedEntries.isEmpty()) {
            item {
                GlassCard(shape = RoundedCornerShape(24.dp), contentPadding = 24.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isSearchOrFilterActive) {
                            Text(
                                text = "No entries match your search or filters.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Clear filters to return to ${selectedDate.format(shortDateFormatter)}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textMuted,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Text(
                                text = if (selectedDate == today) {
                                    "No entry for today yet."
                                } else {
                                    "No entry for ${selectedDate.format(shortDateFormatter)}."
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Capture a mood, note, photo, or voice memo for this day.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = {
                                    feedback.play(FeedbackEvent.TAP, view)
                                    onWriteForDate(selectedDate)
                                },
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = palette.onAccent
                                ),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EditNote,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Write for this day", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            items(displayedEntries, key = { it.id }) { entry ->
                EntryCard(
                    entry = entry,
                    activityMap = activityMap,
                    moodMap = moodMap,
                    onEdit = onEditEntry,
                    onDelete = onDeleteEntry,
                    showDate = isSearchOrFilterActive,
                    onTagClick = { clicked ->
                        tagFilter = if (tagFilter == clicked) null else clicked
                    }
                )
            }
        }
    }
}

internal data class CalendarDayCellStyle(
    val backgroundColor: Color,
    val borderWidth: Dp,
    val borderColor: Color,
    val textColor: Color,
    val fontWeight: FontWeight
)

/**
 * Resolves frosted-glass Month Calendar cell colors strictly from Material 3 colorScheme tokens
 * so no state ever produces bright-white-on-white, dark-on-dark, or opaque flat-grey tiles.
 */
internal fun resolveCalendarDayCellStyle(
    isDark: Boolean,
    primary: Color,
    surfaceVariant: Color,
    onSurface: Color,
    outlineVariant: Color,
    isSelected: Boolean,
    isToday: Boolean,
    hasEntries: Boolean,
    isFuture: Boolean
): CalendarDayCellStyle {
    val backgroundColor = when {
        isSelected -> primary.copy(alpha = if (isDark) 0.24f else 0.18f)
        hasEntries -> primary.copy(alpha = if (isDark) 0.16f else 0.12f)
        isFuture -> surfaceVariant.copy(alpha = if (isDark) 0.10f else 0.16f)
        else -> surfaceVariant.copy(alpha = if (isDark) 0.22f else 0.34f)
    }
    val borderWidth = when {
        isSelected -> 1.5.dp
        isToday -> 1.25.dp
        hasEntries -> 0.75.dp
        isFuture -> 0.dp
        else -> 0.5.dp
    }
    val borderColor = when {
        isSelected -> primary
        isToday -> primary.copy(alpha = 0.75f)
        hasEntries -> outlineVariant.copy(alpha = if (isDark) 0.35f else 0.45f)
        isFuture -> Color.Transparent
        else -> outlineVariant.copy(alpha = if (isDark) 0.22f else 0.28f)
    }
    val textColor = when {
        isSelected || hasEntries || isToday -> onSurface
        isFuture -> onSurface.copy(alpha = 0.35f)
        else -> onSurface.copy(alpha = 0.78f)
    }
    val fontWeight = when {
        isSelected || hasEntries || isToday -> FontWeight.Bold
        isFuture -> FontWeight.Normal
        else -> FontWeight.Medium
    }
    return CalendarDayCellStyle(
        backgroundColor = backgroundColor,
        borderWidth = borderWidth,
        borderColor = borderColor,
        textColor = textColor,
        fontWeight = fontWeight
    )
}


