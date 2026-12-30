package com.cosmic.dailydiary.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cosmic.dailydiary.data.ActivityEntity
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.Mood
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
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate?) -> Unit,
    onEditEntry: (DiaryEntry) -> Unit,
    onDeleteEntry: (DiaryEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    val today = rememberCurrentDate()
    val activityMap = remember(activities) { activities.associateBy { it.key } }
    val entriesByDate = remember(entries) { entries.groupBy { it.date } }
    val filteredEntries = remember(entries, selectedDate) {
        if (selectedDate == null) entries else entries.filter { it.date == selectedDate.toString() }
    }
    val monthLabel = remember(displayedMonth) {
        "${displayedMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${displayedMonth.year}"
    }
    val selectedDateFormatter = remember { DateTimeFormatter.ofPattern("MMM d, yyyy") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "TIMELINE",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
                Text(
                    text = "Mood Calendar",
                    style = MaterialTheme.typography.displaySmall,
                    color = palette.textPrimary
                )
            }
        }

        item {
            GlassCard(contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onPreviousMonth) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous month",
                            tint = accent
                        )
                    }
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onNextMonth) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Next month",
                            tint = accent
                        )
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
                val totalCells = leadingEmpty + daysInMonth
                val rows = (totalCells + 6) / 7

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (row in 0 until rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (col in 0 until 7) {
                                val cellIndex = row * 7 + col
                                val dayNumber = cellIndex - leadingEmpty + 1
                                if (dayNumber in 1..daysInMonth) {
                                    val date = displayedMonth.atDay(dayNumber)
                                    val dayEntries = entriesByDate[date.toString()].orEmpty()
                                    val avgMood = if (dayEntries.isNotEmpty()) {
                                        Mood.fromAverage(dayEntries.map { it.moodLevel }.average())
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
                                                fontSize = 12.sp,
                                                lineHeight = 13.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                fontWeight = if (avgMood != null || isToday || isSelected) {
                                                    FontWeight.Bold
                                                } else FontWeight.Normal,
                                                color = when {
                                                    avgMood != null -> MoodOnColor
                                                    isToday -> accent
                                                    else -> palette.textSecondary
                                                }
                                            )
                                            if (dayEntries.size > 1) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(top = 1.dp)
                                                        .clip(CircleShape)
                                                        .background(MoodOnColor.copy(alpha = 0.85f))
                                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                                ) {
                                                    Text(
                                                        text = "${dayEntries.size}",
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        lineHeight = 9.sp,
                                                        maxLines = 1,
                                                        softWrap = false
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

                // Compact mood legend (wraps gracefully on narrow screens / large fonts)
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Mood.entries.forEach { mood ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(mood.color)
                            )
                            Text(
                                text = mood.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted,
                                maxLines = 1,
                                softWrap = false
                            )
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
                        selectedDate.format(selectedDateFormatter) + " (${filteredEntries.size})"
                    } else {
                        "All Entries (${filteredEntries.size})"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                if (selectedDate != null) {
                    GlassPillSurface(onClick = { onSelectDate(null) }) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear filter",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Show all",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        if (filteredEntries.isEmpty()) {
            item {
                GlassCard(contentPadding = 24.dp) {
                    Text(
                        text = if (selectedDate != null) {
                            "No moments logged on this day yet."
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
                    onEdit = onEditEntry,
                    onDelete = onDeleteEntry,
                    showDate = true
                )
            }
        }
    }
}
