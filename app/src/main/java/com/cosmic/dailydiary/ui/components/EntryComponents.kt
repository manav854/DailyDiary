package com.cosmic.dailydiary.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.media.MediaPlayer
import com.cosmic.dailydiary.data.ActivityCategory
import com.cosmic.dailydiary.data.ActivityEntity
import com.cosmic.dailydiary.data.AudioMemoManager
import com.cosmic.dailydiary.data.DefaultActivities
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.MediaFileUtils
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.MoodEntity
import com.cosmic.dailydiary.data.MoodIconCatalog
import com.cosmic.dailydiary.data.PhotoStorageManager
import com.cosmic.dailydiary.ui.DiaryViewModel
import com.cosmic.dailydiary.ui.feedback.FeedbackEvent
import com.cosmic.dailydiary.ui.feedback.LocalFeedbackManager
import com.cosmic.dailydiary.ui.theme.DestructiveRed
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import com.cosmic.dailydiary.ui.theme.MoodAwfulCrimson
import com.cosmic.dailydiary.ui.theme.readableColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun LocalPhotoThumbnail(
    fileName: String,
    size: Dp = 76.dp,
    onClick: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalDiaryPalette.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = fileName) {
        value = PhotoStorageManager.loadBitmap(context, fileName, maxSizePx = 360)
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.glassChipFill)
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = "Entry photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Image,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier.size(24.dp)
            )
        }

        if (onRemove != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove photo",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun AudioMemoPlayerCard(
    fileName: String,
    durationMsHint: Long = 0L,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var mediaPlayer by remember(fileName) { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember(fileName) { mutableStateOf(false) }
    var positionMs by remember(fileName) { mutableLongStateOf(0L) }
    var totalDurationMs by remember(fileName) { mutableLongStateOf(durationMsHint.coerceAtLeast(0L)) }
    var errorText by remember(fileName) { mutableStateOf<String?>(null) }
    var isUserScrubbing by remember(fileName) { mutableStateOf(false) }
    var scrubPositionMs by remember(fileName) { mutableLongStateOf(0L) }

    val audioFile = remember(fileName, context) {
        AudioMemoManager.resolveAudioFile(context, fileName)
    }

    val pauseCallback = remember(fileName) {
        {
            runCatching {
                mediaPlayer?.takeIf { it.isPlaying }?.pause()
            }
            isPlaying = false
        }
    }

    fun releasePlayer() {
        AudioMemoManager.releasePlaybackClaim(pauseCallback)
        mediaPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        mediaPlayer = null
        isPlaying = false
    }

    DisposableEffect(fileName, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                pauseCallback()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            releasePlayer()
        }
    }

    LaunchedEffect(isPlaying, mediaPlayer, isUserScrubbing) {
        while (isPlaying) {
            val mp = mediaPlayer ?: break
            if (!isUserScrubbing) {
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(positionMs)
                positionMs = pos.coerceAtLeast(0L)
            }
            delay(150L)
        }
    }

    fun togglePlayPause() {
        if (audioFile == null) {
            errorText = "Audio memo file unavailable"
            return
        }
        errorText = null
        if (isPlaying) {
            pauseCallback()
            return
        }
        runCatching {
            AudioMemoManager.claimPlayback(pauseCallback)
            val player = mediaPlayer ?: AudioMemoManager.createPreparedPlayer(audioFile).apply {
                setOnCompletionListener { mp ->
                    isPlaying = false
                    positionMs = 0L
                    runCatching { mp.seekTo(0) }
                    AudioMemoManager.releasePlaybackClaim(pauseCallback)
                }
                setOnErrorListener { _, _, _ ->
                    errorText = "Playback failed"
                    releasePlayer()
                    true
                }
            }.also { created ->
                mediaPlayer = created
                val dur = runCatching { created.duration.toLong() }.getOrDefault(0L)
                if (dur > 0L) totalDurationMs = dur
            }
            if (positionMs >= totalDurationMs && totalDurationMs > 0L) {
                player.seekTo(0)
                positionMs = 0L
            }
            player.start()
            isPlaying = true
        }.onFailure { err ->
            errorText = err.localizedMessage ?: "Unable to play audio memo"
            releasePlayer()
        }
    }

    val effectiveDuration = totalDurationMs.coerceAtLeast(1L)
    val displayedPosition = if (isUserScrubbing) scrubPositionMs else positionMs

    Surface(
        color = palette.glassChipFill,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (isPlaying) accent.copy(alpha = 0.55f) else palette.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (palette.isDark) 0.22f else 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.65f), CircleShape)
                        .clickable { togglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause voice memo" else "Play voice memo",
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Voice memo",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "${MediaFileUtils.formatDurationMs(displayedPosition)} / ${MediaFileUtils.formatDurationMs(totalDurationMs)}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = com.cosmic.dailydiary.ui.theme.TabularNumerals
                            ),
                            color = palette.textSecondary,
                            maxLines = 1
                        )
                    }

                    Slider(
                        value = displayedPosition.toFloat().coerceIn(0f, effectiveDuration.toFloat()),
                        onValueChange = { value ->
                            isUserScrubbing = true
                            scrubPositionMs = value.toLong()
                        },
                        onValueChangeFinished = {
                            val target = scrubPositionMs.coerceIn(0L, effectiveDuration)
                            positionMs = target
                            runCatching {
                                mediaPlayer?.seekTo(target.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt())
                            }
                            isUserScrubbing = false
                        },
                        valueRange = 0f..effectiveDuration.toFloat(),
                        enabled = audioFile != null,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = palette.borderSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    )
                }

                if (onRemove != null) {
                    IconButton(
                        onClick = {
                            releasePlayer()
                            onRemove()
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove voice memo",
                            tint = if (palette.isDark) MoodAwfulCrimson else DestructiveRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            errorText?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (palette.isDark) MoodAwfulCrimson else DestructiveRed
                )
            } ?: if (audioFile == null) {
                Text(
                    text = "Audio file missing from device storage",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            } else Unit
        }
    }
}

@Composable
fun PhotoViewerDialog(
    fileName: String,
    onDismiss: () -> Unit
) {
    PhotoViewerDialog(
        photoFiles = listOf(fileName),
        initialIndex = 0,
        onDismiss = onDismiss
    )
}

@Composable
fun PhotoViewerDialog(
    photoFiles: List<String>,
    initialIndex: Int = 0,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val safeFiles = remember(photoFiles) { photoFiles.filter { it.isNotBlank() } }
    if (safeFiles.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val startPage = initialIndex.coerceIn(0, safeFiles.lastIndex)
    val pagerState = rememberPagerState(initialPage = startPage, pageCount = { safeFiles.size })

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f)),
            contentAlignment = Alignment.Center
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val fileName = safeFiles[page]
                val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = fileName) {
                    value = PhotoStorageManager.loadBitmap(context, fileName, maxSizePx = 1600)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    val loaded = bitmap
                    if (loaded != null) {
                        Image(
                            bitmap = loaded,
                            contentDescription = "Attached photo ${page + 1} of ${safeFiles.size}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 72.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    } else {
                        Text("Photo unavailable", color = Color.White)
                    }
                }
            }

            if (safeFiles.size > 1) {
                Surface(
                    color = Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(24.dp)
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1} / ${safeFiles.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                if (pagerState.currentPage > 0) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 12.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous photo",
                            tint = Color.White
                        )
                    }
                }

                if (pagerState.currentPage < safeFiles.lastIndex) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(safeFiles.lastIndex))
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 12.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Next photo",
                            tint = Color.White
                        )
                    }
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(24.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = Color.White
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EntryCard(
    entry: DiaryEntry,
    activityMap: Map<String, ActivityEntity>,
    onEdit: (DiaryEntry) -> Unit,
    onDelete: (DiaryEntry) -> Unit,
    moodMap: Map<String, MoodEntity> = emptyMap(),
    showDate: Boolean = true,
    onTagClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val mood = entry.mood
    val customMood = moodMap[entry.customMoodKey]
    val view = LocalView.current
    val feedback = LocalFeedbackManager.current
    val palette = LocalDiaryPalette.current
    val accent = LocalAccentColor.current
    var confirmDelete by remember { mutableStateOf(false) }
    var viewingPhotoIndex by remember { mutableStateOf<Int?>(null) }

    val displayMoodLabel = customMood?.label ?: mood.label
    val displayMoodTag = customMood?.cosmicTag?.takeIf { it.isNotBlank() } ?: mood.cosmicTag
    val displayMoodIcon = customMood?.let { MoodIconCatalog.iconForKey(it.iconKey) } ?: mood.icon
    val baseMoodColor = customMood?.let { Color(it.colorHex) } ?: mood.color
    val moodColor = if (customMood != null) baseMoodColor else mood.readableColor(palette.isDark)
    val deleteTint = if (palette.isDark) MoodAwfulCrimson else DestructiveRed

    val displayDate = remember(entry.date) {
        runCatching {
            LocalDate.parse(entry.date).format(DateTimeFormatter.ofPattern("EEE, MMM d"))
        }.getOrDefault(entry.date)
    }
    val displayTime = remember(entry.createdAt) {
        DiaryViewModel.formatTimestamp(entry.createdAt)
    }

    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        accentTint = baseMoodColor,
        contentPadding = 16.dp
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
                        .background(baseMoodColor.copy(alpha = if (palette.isDark) 0.22f else 0.16f))
                        .border(1.5.dp, baseMoodColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = displayMoodIcon,
                        contentDescription = displayMoodLabel,
                        tint = if (palette.isDark) baseMoodColor else moodColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = displayMoodLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = moodColor,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (displayMoodTag.isNotBlank()) {
                            Text(
                                text = "• $displayMoodTag",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (showDate) {
                            Text(
                                text = "$displayDate ·",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = displayTime,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onEdit(entry) },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit entry",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete entry",
                        tint = deleteTint,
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
                    val label = act?.label ?: key.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
                    Surface(
                        color = palette.glassChipFill,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.5.dp, palette.borderSubtle)
                    ) {
                        Text(
                            text = "$emoji $label",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        if (entry.photoPaths.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (entry.photoPaths.size > 1) {
                    Surface(
                        color = palette.glassChipFill,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.5.dp, palette.borderSubtle)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${entry.photoPaths.size} photos",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = entry.photoPaths,
                        key = { index, fileName -> "${index}_$fileName" }
                    ) { index, fileName ->
                        LocalPhotoThumbnail(
                            fileName = fileName,
                            size = 76.dp,
                            onClick = { viewingPhotoIndex = index }
                        )
                    }
                }
            }
        }

        entry.audioFileName?.let { audioFile ->
            AudioMemoPlayerCard(
                fileName = audioFile,
                durationMsHint = entry.audioDurationMs
            )
        }

        if (entry.note.isNotBlank()) {
            if (entry.prompt.isNotBlank()) {
                Text(
                    text = entry.prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = entry.note,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary
            )
        }

        val entryTags = remember(entry.tagsCsv, entry.note) { entry.effectiveTags }
        if (entryTags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                entryTags.forEach { tag ->
                    Surface(
                        color = accent.copy(alpha = if (palette.isDark) 0.16f else 0.12f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.42f)),
                        modifier = if (onTagClick != null) {
                            Modifier.clip(RoundedCornerShape(50)).clickable { onTagClick(tag) }
                        } else Modifier
                    ) {
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }

    viewingPhotoIndex?.let { index ->
        PhotoViewerDialog(
            photoFiles = entry.photoPaths,
            initialIndex = index,
            onDismiss = { viewingPhotoIndex = null }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Move entry to Trash?", fontWeight = FontWeight.Bold) },
            text = { Text("This moment from $displayDate at $displayTime will move to Recently Deleted for 30 days along with its photos and voice memo.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        feedback.play(FeedbackEvent.DELETE, view)
                        onDelete(entry)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DestructiveRed,
                        contentColor = Color.White
                    )
                ) {
                    Text("Move to Trash")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
fun AddActivityDialog(
    onDismiss: () -> Unit,
    onAdd: (label: String, emoji: String, category: ActivityCategory) -> Unit
) {
    ActivityEditorDialog(
        existing = null,
        onDismiss = onDismiss,
        onSave = { label, emoji, category -> onAdd(label, emoji, category) }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityEditorDialog(
    existing: ActivityEntity?,
    onDismiss: () -> Unit,
    onSave: (label: String, emoji: String, category: ActivityCategory) -> Unit
) {
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    var name by remember(existing) { mutableStateOf(existing?.label ?: "") }
    var selectedEmoji by remember(existing) { mutableStateOf(existing?.emoji ?: "⭐") }
    var selectedCategory by remember(existing) {
        mutableStateOf(existing?.categoryEnum ?: ActivityCategory.HOBBIES)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Text(
                text = if (existing == null) "New Activity" else "Edit Activity",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surfaceElevated)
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
                            unfocusedBorderColor = palette.borderSubtle,
                            focusedContainerColor = palette.surfaceElevated,
                            unfocusedContainerColor = palette.surfaceElevated,
                            cursorColor = accent,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedLabelColor = accent,
                            unfocusedLabelColor = palette.textSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "GROUP",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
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
                            label = { Text("${cat.emoji} ${cat.label}", maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = palette.surfaceElevated,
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

                Text(
                    text = "PICK AN ICON",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 38.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.height(152.dp)
                ) {
                    items(DefaultActivities.emojiChoices) { emoji ->
                        val isChosen = emoji == selectedEmoji
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isChosen) accent.copy(alpha = 0.25f) else palette.surfaceElevated
                                )
                                .border(
                                    width = if (isChosen) 1.5.dp else 0.dp,
                                    color = if (isChosen) accent else Color.Transparent,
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
                    onSave(name.trim(), selectedEmoji, selectedCategory)
                    onDismiss()
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = palette.onAccent
                )
            ) {
                Text(if (existing == null) "Add Activity" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodEditorDialog(
    existing: MoodEntity?,
    onDismiss: () -> Unit,
    onSave: (MoodEntity) -> Unit
) {
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    var label by remember(existing) { mutableStateOf(existing?.label ?: "") }
    var tag by remember(existing) { mutableStateOf(existing?.cosmicTag ?: "") }
    var level by remember(existing) { mutableIntStateOf(existing?.level ?: 4) }
    var iconKey by remember(existing) { mutableStateOf(existing?.iconKey ?: "awesome") }
    var colorHex by remember(existing) { mutableLongStateOf(existing?.colorHex ?: 0xFFFF8C42L) }
    var secondaryHex by remember(existing) { mutableLongStateOf(existing?.secondaryColorHex ?: 0xFFFFD166L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Text(
                text = if (existing == null) "New Custom Mood" else "Edit Mood",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Color(colorHex).copy(alpha = 0.22f))
                            .border(2.dp, Color(colorHex), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = MoodIconCatalog.iconForKey(iconKey),
                            contentDescription = null,
                            tint = Color(colorHex),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    OutlinedTextField(
                        value = label,
                        onValueChange = { if (it.length <= 16) label = it },
                        label = { Text("Mood name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = palette.borderSubtle,
                            focusedContainerColor = palette.surfaceElevated,
                            unfocusedContainerColor = palette.surfaceElevated,
                            cursorColor = accent,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = tag,
                    onValueChange = { if (it.length <= 24) tag = it },
                    label = { Text("Cosmic tagline (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedContainerColor = palette.surfaceElevated,
                        unfocusedContainerColor = palette.surfaceElevated,
                        cursorColor = accent,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("MOOD SCORE (1 = LOW, 5 = HIGH)", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..5).forEach { score ->
                        val selected = level == score
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) Color(colorHex) else palette.surfaceElevated)
                                .clickable { level = score }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = score.toString(),
                                color = if (selected) Color(0xFF121218) else palette.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text("COLOR", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MoodIconCatalog.colorSwatches.forEach { (primary, secondary) ->
                        val selected = colorHex == primary
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(primary))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) palette.textPrimary else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable {
                                    colorHex = primary
                                    secondaryHex = secondary
                                }
                        )
                    }
                }

                Text("ICON", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MoodIconCatalog.entries.forEach { (key, vec) ->
                        val selected = iconKey == key
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) Color(colorHex).copy(alpha = 0.25f) else palette.surfaceElevated)
                                .border(
                                    width = if (selected) 1.5.dp else 0.dp,
                                    color = if (selected) Color(colorHex) else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { iconKey = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = vec,
                                contentDescription = key,
                                tint = if (selected) Color(colorHex) else palette.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val entity = (existing ?: MoodEntity(
                        key = "",
                        level = level,
                        label = label.trim(),
                        iconKey = iconKey,
                        colorHex = colorHex,
                        secondaryColorHex = secondaryHex,
                        cosmicTag = tag.trim(),
                        isDefault = false,
                        isArchived = false,
                        sortOrder = 0
                    )).copy(
                        level = level,
                        label = label.trim(),
                        iconKey = iconKey,
                        colorHex = colorHex,
                        secondaryColorHex = secondaryHex,
                        cosmicTag = tag.trim()
                    )
                    onSave(entity)
                    onDismiss()
                },
                enabled = label.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = palette.onAccent
                )
            ) {
                Text(if (existing == null) "Add Mood" else "Save Mood")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EntryDetailDialog(
    entry: DiaryEntry,
    activityMap: Map<String, ActivityEntity>,
    moodMap: Map<String, MoodEntity> = emptyMap(),
    periodBadge: String? = null,
    onEdit: (DiaryEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalDiaryPalette.current
    val accent = LocalAccentColor.current
    var viewingPhotoIndex by remember { mutableStateOf<Int?>(null) }

    val mood = entry.mood
    val customMood = moodMap[entry.customMoodKey]
    val displayMoodLabel = customMood?.label ?: mood.label
    val displayMoodTag = customMood?.cosmicTag?.takeIf { it.isNotBlank() } ?: mood.cosmicTag
    val displayMoodIcon = customMood?.let { MoodIconCatalog.iconForKey(it.iconKey) } ?: mood.icon
    val baseMoodColor = customMood?.let { Color(it.colorHex) } ?: mood.color
    val moodColor = if (customMood != null) baseMoodColor else mood.readableColor(palette.isDark)

    val displayDate = remember(entry.date) {
        runCatching {
            LocalDate.parse(entry.date).format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy"))
        }.getOrDefault(entry.date)
    }
    val displayTime = remember(entry.createdAt) { DiaryViewModel.formatTimestamp(entry.createdAt) }
    val entryTags = remember(entry.tagsCsv, entry.note) { entry.effectiveTags }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                periodBadge?.let { badge ->
                    GlassPillSurface(accentTint = baseMoodColor) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelMedium,
                            color = moodColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(baseMoodColor.copy(alpha = if (palette.isDark) 0.22f else 0.16f))
                            .border(1.5.dp, baseMoodColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = displayMoodIcon,
                            contentDescription = displayMoodLabel,
                            tint = if (palette.isDark) baseMoodColor else moodColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (displayMoodTag.isNotBlank()) "$displayMoodLabel • $displayMoodTag" else displayMoodLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = moodColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$displayDate · $displayTime",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (entry.prompt.isNotBlank()) {
                    Text(
                        text = entry.prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
                if (entry.note.isNotBlank()) {
                    Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary
                    )
                } else {
                    Text(
                        text = "No written reflection for this moment.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
                if (entry.activityKeys.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        entry.activityKeys.forEach { key ->
                            val act = activityMap[key]
                            val emoji = act?.emoji ?: "⭐"
                            val label = act?.label ?: key.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
                            Surface(
                                color = palette.glassChipFill,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.5.dp, palette.borderSubtle)
                            ) {
                                Text(
                                    text = "$emoji $label",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                if (entryTags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        entryTags.forEach { tag ->
                            Surface(
                                color = accent.copy(alpha = if (palette.isDark) 0.16f else 0.12f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.75.dp, accent.copy(alpha = 0.42f))
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                if (entry.photoPaths.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (entry.photoPaths.size > 1) {
                            Surface(
                                color = palette.glassChipFill,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.5.dp, palette.borderSubtle)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Image,
                                        contentDescription = null,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${entry.photoPaths.size} photos",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = entry.photoPaths,
                                key = { index, fileName -> "${index}_$fileName" }
                            ) { index, fileName ->
                                LocalPhotoThumbnail(
                                    fileName = fileName,
                                    size = 76.dp,
                                    onClick = { viewingPhotoIndex = index }
                                )
                            }
                        }
                    }
                }
                entry.audioFileName?.let { audioFile ->
                    AudioMemoPlayerCard(
                        fileName = audioFile,
                        durationMsHint = entry.audioDurationMs
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onEdit(entry)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = palette.onAccent
                )
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Edit Entry")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = palette.textSecondary)
            }
        }
    )

    viewingPhotoIndex?.let { index ->
        PhotoViewerDialog(
            photoFiles = entry.photoPaths,
            initialIndex = index,
            onDismiss = { viewingPhotoIndex = null }
        )
    }
}
