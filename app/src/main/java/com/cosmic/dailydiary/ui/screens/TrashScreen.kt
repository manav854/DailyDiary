package com.cosmic.dailydiary.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.MoodEntity
import com.cosmic.dailydiary.data.MoodIconCatalog
import com.cosmic.dailydiary.data.TrashUtils
import com.cosmic.dailydiary.ui.DiaryViewModel
import com.cosmic.dailydiary.ui.components.GlassCard
import com.cosmic.dailydiary.ui.components.GlassPillSurface
import com.cosmic.dailydiary.ui.components.LocalPhotoThumbnail
import com.cosmic.dailydiary.ui.components.PhotoViewerDialog
import com.cosmic.dailydiary.ui.feedback.FeedbackEvent
import com.cosmic.dailydiary.ui.feedback.LocalFeedbackManager
import com.cosmic.dailydiary.ui.theme.DestructiveRed
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import com.cosmic.dailydiary.ui.theme.MoodAwfulCrimson
import com.cosmic.dailydiary.ui.theme.readableColor
import androidx.compose.ui.platform.LocalView
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun TrashScreen(
    trashedEntries: List<DiaryEntry>,
    moods: List<MoodEntity>,
    onBack: () -> Unit,
    onRestore: (DiaryEntry) -> Unit,
    onDeletePermanently: (DiaryEntry) -> Unit,
    onEmptyTrash: () -> Unit,
    bottomContentPadding: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val feedback = LocalFeedbackManager.current
    val palette = LocalDiaryPalette.current
    val accent = LocalAccentColor.current
    val moodMap = remember(moods) { moods.associateBy { it.key } }
    val dangerColor = if (palette.isDark) MoodAwfulCrimson else DestructiveRed
    val nowMs = remember(trashedEntries) { System.currentTimeMillis() }

    var pendingPermanentDelete by remember { mutableStateOf<DiaryEntry?>(null) }
    var confirmEmptyTrash by remember { mutableStateOf(false) }
    var viewingPhotoState by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    GlassPillSurface(
                        shape = CircleShape,
                        onClick = onBack
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Recently Deleted",
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Entries are removed forever after 30 days",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (trashedEntries.isNotEmpty()) {
                    TextButton(onClick = { confirmEmptyTrash = true }) {
                        Text(
                            text = "Empty",
                            color = dangerColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (trashedEntries.isEmpty()) {
            item {
                GlassCard(shape = RoundedCornerShape(26.dp), contentPadding = 24.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = if (palette.isDark) 0.16f else 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = "Trash Bin is empty",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Deleted entries stay here for 30 days along with their photos and voice memos so you can recover them anytime.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        } else {
            items(trashedEntries, key = { it.id }) { entry ->
                val mood = entry.mood
                val customMood = moodMap[entry.customMoodKey]
                val displayLabel = customMood?.label ?: mood.label
                val displayIcon = customMood?.let { MoodIconCatalog.iconForKey(it.iconKey) } ?: mood.icon
                val baseColor = customMood?.let { Color(it.colorHex) } ?: mood.color
                val moodColor = if (customMood != null) baseColor else mood.readableColor(palette.isDark)
                val deletedAtMs = entry.deletedAt ?: nowMs
                val remainingLabel = TrashUtils.formatDaysRemaining(deletedAtMs, nowMs)
                val displayDate = remember(entry.date) {
                    runCatching {
                        LocalDate.parse(entry.date).format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy"))
                    }.getOrDefault(entry.date)
                }
                val displayTime = remember(entry.createdAt) { DiaryViewModel.formatTimestamp(entry.createdAt) }

                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    accentTint = baseColor,
                    contentPadding = 16.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(baseColor.copy(alpha = if (palette.isDark) 0.22f else 0.14f))
                                    .border(1.dp, baseColor.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = displayIcon,
                                    contentDescription = displayLabel,
                                    tint = if (palette.isDark) baseColor else moodColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = moodColor,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$displayDate · $displayTime",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            color = dangerColor.copy(alpha = if (palette.isDark) 0.18f else 0.12f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.5.dp, dangerColor.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = remainingLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = dangerColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (entry.note.isNotBlank()) {
                        Text(
                            text = entry.note,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = "No written note",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textMuted
                        )
                    }

                    if (entry.photoPaths.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = entry.photoPaths,
                                key = { index, photo -> "${index}_$photo" }
                            ) { index, photo ->
                                LocalPhotoThumbnail(
                                    fileName = photo,
                                    size = 56.dp,
                                    onClick = { viewingPhotoState = entry.photoPaths to index }
                                )
                            }
                        }
                    }

                    if (entry.photoPaths.isNotEmpty() || entry.hasAudioMemo) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (entry.photoPaths.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Image, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = if (entry.photoPaths.size == 1) "1 photo" else "${entry.photoPaths.size} photos",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                            }
                            if (entry.hasAudioMemo) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "Voice memo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                feedback.play(FeedbackEvent.SAVE_CHIME, view)
                                onRestore(entry)
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = palette.onAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { pendingPermanentDelete = entry },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, dangerColor.copy(alpha = 0.55f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = dangerColor, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Delete Forever", color = dangerColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    viewingPhotoState?.let { (files, initialIdx) ->
        PhotoViewerDialog(
            photoFiles = files,
            initialIndex = initialIdx,
            onDismiss = { viewingPhotoState = null }
        )
    }

    pendingPermanentDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingPermanentDelete = null },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Delete permanently?", fontWeight = FontWeight.Bold) },
            text = { Text("This entry and any unshared attached photos or voice memos will be permanently erased and cannot be recovered.") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingPermanentDelete = null
                        feedback.play(FeedbackEvent.DELETE, view)
                        onDeletePermanently(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DestructiveRed, contentColor = Color.White)
                ) {
                    Text("Delete Forever")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPermanentDelete = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    if (confirmEmptyTrash) {
        AlertDialog(
            onDismissRequest = { confirmEmptyTrash = false },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Empty Trash Bin?", fontWeight = FontWeight.Bold) },
            text = { Text("All ${trashedEntries.size} deleted entries and their attached photos/voice memos will be permanently removed.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmEmptyTrash = false
                        feedback.play(FeedbackEvent.DELETE, view)
                        onEmptyTrash()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DestructiveRed, contentColor = Color.White)
                ) {
                    Text("Empty Trash")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmptyTrash = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}
