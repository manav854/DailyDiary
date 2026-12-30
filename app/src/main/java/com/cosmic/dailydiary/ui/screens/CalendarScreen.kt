package com.cosmic.dailydiary.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.ui.theme.CosmicCardElevated
import com.cosmic.dailydiary.ui.theme.CosmicCardSurface
import com.cosmic.dailydiary.ui.theme.CosmicDeepNavy
import com.cosmic.dailydiary.ui.theme.CosmicGold
import com.cosmic.dailydiary.ui.theme.CosmicOutline
import com.cosmic.dailydiary.ui.theme.CosmicTextPrimary
import com.cosmic.dailydiary.ui.theme.CosmicTextSecondary
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun CalendarScreen(
    displayedMonth: YearMonth,
    entries: List<DiaryEntry>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDeleteEntry: (DiaryEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val entriesByDate = entries.associateBy { it.date }
    val monthLabel = "${displayedMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${displayedMonth.year}"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Mood Calendar",
                style = MaterialTheme.typography.headlineMedium
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CosmicCardSurface),
                border = BorderStroke(1.dp, CosmicOutline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = onPreviousMonth) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronLeft,
                                contentDescription = "Previous month",
                                tint = CosmicGold
                            )
                        }
                        Text(
                            text = monthLabel,
                            style = MaterialTheme.typography.titleLarge
                        )
                        IconButton(onClick = onNextMonth) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Next month",
                                tint = CosmicGold
                            )
                        }
                    }

                    // Weekday headers
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEach { day ->
                            Text(
                                text = day,
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    val firstDay = displayedMonth.atDay(1)
                    val leadingEmpty = firstDay.dayOfWeek.value - 1 // Monday = 0
                    val daysInMonth = displayedMonth.lengthOfMonth()
                    val totalCells = leadingEmpty + daysInMonth
                    val rows = (totalCells + 6) / 7
                    val today = LocalDate.now()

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
                                        val entry = entriesByDate[date.toString()]
                                        val bgColor = entry?.mood?.color ?: CosmicCardElevated
                                        val textColor = if (entry != null) CosmicDeepNavy else CosmicTextSecondary
                                        val isToday = date == today

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(CircleShape)
                                                .background(bgColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = dayNumber.toString(),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (entry != null || isToday) FontWeight.Bold else FontWeight.Normal,
                                                color = if (entry == null && isToday) CosmicGold else textColor
                                            )
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Recent Entries (${entries.size})",
                style = MaterialTheme.typography.titleLarge
            )
        }

        if (entries.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = CosmicCardSurface),
                    border = BorderStroke(1.dp, CosmicOutline)
                ) {
                    Text(
                        text = "No entries yet. Head over to Today and log your first cosmic moment!",
                        style = MaterialTheme.typography.bodyLarge,
                        color = CosmicTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    )
                }
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                EntryCard(entry = entry, onDelete = { onDeleteEntry(entry) })
            }
        }

        item {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryCard(
    entry: DiaryEntry,
    onDelete: () -> Unit
) {
    val mood = entry.mood
    val displayDate = runCatching {
        LocalDate.parse(entry.date).format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy"))
    }.getOrDefault(entry.date)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CosmicCardSurface),
        border = BorderStroke(1.dp, mood.color.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(mood.color),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = mood.icon,
                            contentDescription = mood.label,
                            tint = CosmicDeepNavy,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "${mood.label} • ${mood.cosmicTag}",
                            style = MaterialTheme.typography.titleMedium,
                            color = mood.color
                        )
                        Text(
                            text = displayDate,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete entry",
                        tint = CosmicTextSecondary
                    )
                }
            }

            if (entry.activities.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    entry.activities.forEach { activity ->
                        Surface(
                            color = CosmicCardElevated,
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = activity.icon,
                                    contentDescription = null,
                                    tint = CosmicTextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = activity.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CosmicTextPrimary
                                )
                            }
                        }
                    }
                }
            }

            if (entry.note.isNotBlank()) {
                Text(
                    text = entry.note,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}
