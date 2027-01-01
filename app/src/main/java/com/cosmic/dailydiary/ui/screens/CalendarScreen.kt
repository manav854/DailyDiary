package com.cosmic.dailydiary.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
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
    selectedDate: LocalDate?,
    entries: List<DiaryEntry>,
    activities: List<ActivityEntity>,
    moods: List<MoodEntity> = emptyList(),
    availableTags: List<Pair<String, Int>> = emptyList(),
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate?) -> Unit,
    onEditEntry: (DiaryEntry) -> Unit,
    onDeleteEntry: (DiaryEntry) -> Unit,
    bottomContentPadding: Dp = 116.dp,
    modifier: Modifier = Modifier
) {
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

    val filteredEntries = remember(
        entries,
        searchQuery,
        moodFilterLevel,
        activityFilterKey,
        tagFilter,
        selectedDate,
        activityMap,
        moodMap
    ) {
        DiaryViewModel.filterEntries(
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
    val hasAnyFilter = searchQuery.isNotBlank() || activeFilterCount > 0 || selectedDate != null
    val filterActivities = remember(activities) { activities.filter { !it.isArchived } }
    val selectedDateFormatter = remember { DateTimeFormatter.ofPattern("MMM d, yyyy") }
    val monthLabel = remember(displayedMonth) {
        "${displayedMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${displayedMonth.year}"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text("TIMELINE", style = MaterialTheme.typography.labelMedium, color = accent)
                Text("Calendar & Entries", style = MaterialTheme.typography.displaySmall, color = palette.textPrimary)
            }
        }

        // Search & Filter Card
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
                                "Search notes, #tags, prompts…",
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
                        onClick = { showFilters = !showFilters }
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
                                    onClick = { moodFilterLevel = if (selected) null else mood.level },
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
                                        onClick = { tagFilter = if (selected) null else tag },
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
                                    onClick = { activityFilterKey = if (selected) null else act.key },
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

        // Monthly color-coded mood calendar
        item {
            GlassCard(contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onPreviousMonth) {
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
                    IconButton(onClick = onNextMonth) {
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
                                    val avgMood = if (dayEntries.isNotEmpty()) {
                                        Mood.fromAverage(dayEntries.map { it.mood.level }.average())
                                    } else null
                                    val isToday = date == today
                                    val isSelected = date == selectedDate

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(avgMood?.color ?: palette.glassChipFill)
                                            .border(
                                                width = when {
                                                    isSelected -> 2.5.dp
                                                    isToday && avgMood == null -> 1.5.dp
                                                    else -> 0.5.dp
                                                },
                                                color = when {
                                                    isSelected -> palette.textPrimary
                                                    isToday && avgMood == null -> accent
                                                    avgMood != null -> Color.White.copy(alpha = 0.35f)
                                                    else -> palette.borderSubtle
                                                },
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { onSelectDate(date) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = dayNumber.toString(),
                                                fontSize = if (dayEntries.size > 1) 11.sp else 13.sp,
                                                lineHeight = if (dayEntries.size > 1) 12.sp else 15.sp,
                                                fontWeight = if (avgMood != null || isToday || isSelected) {
                                                    FontWeight.Bold
                                                } else FontWeight.Normal,
                                                color = when {
                                                    avgMood != null -> MoodOnColor
                                                    isToday -> accent
                                                    else -> palette.textSecondary
                                                },
                                                maxLines = 1
                                            )
                                            if (dayEntries.size > 1) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(MoodOnColor.copy(alpha = 0.85f))
                                                        .padding(horizontal = 4.dp)
                                                ) {
                                                    Text(
                                                        text = "${dayEntries.size}",
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        lineHeight = 9.sp,
                                                        maxLines = 1
                                                    )
                                                }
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
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(mood.color))
                            Text(mood.label, style = MaterialTheme.typography.labelMedium, color = palette.textMuted, maxLines = 1)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedDate != null) {
                        "${selectedDate.format(selectedDateFormatter)} (${filteredEntries.size})"
                    } else if (hasAnyFilter) {
                        "Filtered (${filteredEntries.size})"
                    } else {
                        "All Entries (${filteredEntries.size})"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                if (hasAnyFilter) {
                    GlassPillSurface(
                        onClick = {
                            searchQuery = ""
                            moodFilterLevel = null
                            activityFilterKey = null
                            tagFilter = null
                            onSelectDate(null)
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
                }
            }
        }

        if (filteredEntries.isEmpty()) {
            item {
                GlassCard(contentPadding = 24.dp) {
                    Text(
                        text = if (hasAnyFilter) {
                            "No entries match your search or filters."
                        } else {
                            "No entries yet. Head over to Today and capture your first cosmic moment!"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            items(filteredEntries, key = { it.id }) { entry ->
                EntryCard(
                    entry = entry,
                    activityMap = activityMap,
                    moodMap = moodMap,
                    onEdit = onEditEntry,
                    onDelete = onDeleteEntry,
                    showDate = true,
                    onTagClick = { clicked ->
                        tagFilter = if (tagFilter == clicked) null else clicked
                    }
                )
            }
        }
    }
}
