package com.cosmic.dailydiary.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cosmic.dailydiary.data.ActivityCategory
import com.cosmic.dailydiary.data.ActivityEntity
import com.cosmic.dailydiary.data.DefaultActivities
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.ui.DiaryViewModel
import com.cosmic.dailydiary.ui.theme.AmoledBackground
import com.cosmic.dailydiary.ui.theme.CardElevated
import com.cosmic.dailydiary.ui.theme.CardSurface
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.MoodAwfulCrimson
import com.cosmic.dailydiary.ui.theme.SubtleBorder
import com.cosmic.dailydiary.ui.theme.TextMuted
import com.cosmic.dailydiary.ui.theme.TextPrimary
import com.cosmic.dailydiary.ui.theme.TextSecondary
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EntryCard(
    entry: DiaryEntry,
    activityMap: Map<String, ActivityEntity>,
    onEdit: (DiaryEntry) -> Unit,
    onDelete: (DiaryEntry) -> Unit,
    showDate: Boolean = true,
    modifier: Modifier = Modifier
) {
    val mood = entry.mood
    var confirmDelete by remember { mutableStateOf(false) }

    val displayDate = runCatching {
        LocalDate.parse(entry.date).format(DateTimeFormatter.ofPattern("EEE, MMM d"))
    }.getOrDefault(entry.date)
    val displayTime = DiaryViewModel.formatTimestamp(entry.createdAt)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        border = BorderStroke(1.dp, mood.color.copy(alpha = 0.35f))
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
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(mood.color.copy(alpha = 0.18f))
                            .border(1.5.dp, mood.color, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = mood.icon,
                            contentDescription = mood.label,
                            tint = mood.color,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = mood.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = mood.color,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "• ${mood.cosmicTag}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextMuted
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (showDate) {
                                Text(
                                    text = "$displayDate ·",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.AccessTime,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = displayTime,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onEdit(entry) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit entry",
                            tint = TextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete entry",
                            tint = MoodAwfulCrimson.copy(alpha = 0.8f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            if (entry.activityKeys.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    entry.activityKeys.forEach { key ->
                        val act = activityMap[key]
                        val emoji = act?.emoji ?: "⭐"
                        val label = act?.label ?: key.lowercase().replaceFirstChar { it.uppercase() }
                        Surface(
                            color = CardElevated,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.5.dp, SubtleBorder)
                        ) {
                            Text(
                                text = "$emoji $label",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            if (entry.note.isNotBlank()) {
                if (entry.prompt.isNotBlank()) {
                    Text(
                        text = entry.prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = entry.note,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = CardSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Delete this entry?", fontWeight = FontWeight.Bold) },
            text = { Text("This moment from $displayDate at $displayTime will be permanently removed.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete(entry)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MoodAwfulCrimson,
                        contentColor = TextPrimary
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddActivityDialog(
    onDismiss: () -> Unit,
    onAdd: (label: String, emoji: String, category: ActivityCategory) -> Unit
) {
    val accent = LocalAccentColor.current
    var name by remember { mutableStateOf("") }
    var selectedEmoji by remember { mutableStateOf("⭐") }
    var selectedCategory by remember { mutableStateOf(ActivityCategory.HOBBIES) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text(
                text = "New Custom Activity",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(CardElevated)
                            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = selectedEmoji, fontSize = 24.sp)
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 20) name = it },
                        label = { Text("Activity name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = SubtleBorder,
                            focusedContainerColor = CardElevated,
                            unfocusedContainerColor = CardElevated,
                            cursorColor = accent,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedLabelColor = accent,
                            unfocusedLabelColor = TextSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "GROUP",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ActivityCategory.entries.forEach { cat ->
                        val selected = selectedCategory == cat
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCategory = cat },
                            label = { Text("${cat.emoji} ${cat.label}") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CardElevated,
                                labelColor = TextPrimary,
                                selectedContainerColor = accent,
                                selectedLabelColor = AmoledBackground
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = SubtleBorder,
                                selectedBorderColor = accent
                            )
                        )
                    }
                }

                Text(
                    text = "PICK AN ICON",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(8),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.height(140.dp)
                ) {
                    items(DefaultActivities.emojiChoices) { emoji ->
                        val isChosen = emoji == selectedEmoji
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isChosen) accent.copy(alpha = 0.25f) else CardElevated)
                                .border(
                                    width = if (isChosen) 1.5.dp else 0.dp,
                                    color = if (isChosen) accent else CardElevated,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { selectedEmoji = emoji },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 18.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(name, selectedEmoji, selectedCategory)
                    onDismiss()
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = AmoledBackground
                )
            ) {
                Text("Add Activity")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
