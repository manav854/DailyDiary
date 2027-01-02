package com.cosmic.dailydiary.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import com.cosmic.dailydiary.ui.feedback.FeedbackEvent
import com.cosmic.dailydiary.ui.feedback.FeedbackPolicy
import com.cosmic.dailydiary.ui.feedback.LocalFeedbackManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cosmic.dailydiary.data.ActivityCategory
import com.cosmic.dailydiary.data.ActivityEntity
import com.cosmic.dailydiary.data.AppThemeStyle
import com.cosmic.dailydiary.data.AudioMemoManager
import com.cosmic.dailydiary.data.DefaultMoods
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.MediaFileUtils
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.MoodEntity
import com.cosmic.dailydiary.data.MoodIconCatalog
import com.cosmic.dailydiary.data.OnThisDayMemory
import com.cosmic.dailydiary.data.PhotoStorageManager
import com.cosmic.dailydiary.data.TagUtils
import com.cosmic.dailydiary.data.WritingTemplate
import com.cosmic.dailydiary.ui.ActivityPickerExpansionState
import com.cosmic.dailydiary.ui.BackupStatus
import com.cosmic.dailydiary.ui.ComposerState
import com.cosmic.dailydiary.ui.DiaryViewModel
import com.cosmic.dailydiary.ui.components.AddActivityDialog
import com.cosmic.dailydiary.ui.components.AudioMemoPlayerCard
import com.cosmic.dailydiary.ui.components.AutoBackupStatusPill
import com.cosmic.dailydiary.ui.components.EntryCard
import com.cosmic.dailydiary.ui.components.EntryDetailDialog
import com.cosmic.dailydiary.ui.components.GlassCard
import com.cosmic.dailydiary.ui.components.GlassPillSurface
import com.cosmic.dailydiary.ui.components.LocalPhotoThumbnail
import com.cosmic.dailydiary.ui.components.PhotoViewerDialog
import com.cosmic.dailydiary.ui.components.StreakFlamePill
import com.cosmic.dailydiary.ui.components.ThemeSwitcherPill
import com.cosmic.dailydiary.ui.components.bouncyPressScale
import com.cosmic.dailydiary.ui.components.rememberCurrentDate
import com.cosmic.dailydiary.ui.components.rememberCurrentHour
import com.cosmic.dailydiary.ui.theme.DestructiveRed
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import com.cosmic.dailydiary.ui.theme.MoodAwfulCrimson
import com.cosmic.dailydiary.ui.theme.MoodOnColor
import com.cosmic.dailydiary.ui.theme.TabularNumerals
import com.cosmic.dailydiary.ui.theme.readableColor
import com.cosmic.dailydiary.ui.theme.readableOnTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    onAppendDictation: (String) -> Unit = {},
    onAddPhoto: (String) -> Unit,
    onAddPhotos: (List<String>) -> Unit = { list -> list.forEach(onAddPhoto) },
    onRemovePhoto: (String) -> Unit,
    onSetAudioMemo: (String, Long) -> Unit = { _, _ -> },
    onRemoveAudioMemo: () -> Unit = {},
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
    val feedback = LocalFeedbackManager.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    val scrollState = rememberScrollState()
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEEE · MMM d") }
    val memoryDateFormatter = remember { DateTimeFormatter.ofPattern("MMM d, yyyy") }
    val today = rememberCurrentDate()
    val currentHour = rememberCurrentHour()

    var showAddActivityDialog by remember { mutableStateOf(false) }
    var showPhotoSourceDialog by remember { mutableStateOf(false) }
    var pendingCameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingTemplate by remember { mutableStateOf<WritingTemplate?>(null) }
    var viewingPhotoIndex by remember { mutableStateOf<Int?>(null) }
    var viewingMemory by remember { mutableStateOf<OnThisDayMemory?>(null) }
    var memoryIndex by remember { mutableIntStateOf(0) }
    var showTagInput by remember { mutableStateOf(false) }
    var tagInputText by remember { mutableStateOf("") }
    var photoError by remember { mutableStateOf<String?>(null) }
    var mediaError by remember { mutableStateOf<String?>(null) }
    var isSavingPhotos by remember { mutableStateOf(false) }
    var isRecordingAudio by remember { mutableStateOf(false) }
    var isStartingRecording by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }
    var recordingStartedAtMs by remember { mutableLongStateOf(0L) }
    var activityPickerState by remember { mutableStateOf(ActivityPickerExpansionState()) }
    var shuffleRotationTarget by remember { mutableFloatStateOf(0f) }
    val shuffleRotation by animateFloatAsState(
        targetValue = shuffleRotationTarget,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "shuffleRotate"
    )

    val memoRecorder = remember(context) { AudioMemoManager.MemoRecorder(context) }

    fun finishAudioRecording(discard: Boolean = false) {
        if (!isRecordingAudio) return
        isRecordingAudio = false
        recordingElapsedMs = 0L
        recordingStartedAtMs = 0L
        if (discard) {
            memoRecorder.cancel()
            feedback.play(FeedbackEvent.DELETE, view)
            return
        }
        memoRecorder.stop()
            .onSuccess { recorded ->
                mediaError = null
                feedback.play(FeedbackEvent.RECORD_STOP, view)
                onSetAudioMemo(recorded.fileName, recorded.durationMs)
            }
            .onFailure { err ->
                feedback.play(FeedbackEvent.ERROR, view)
                mediaError = err.localizedMessage ?: "Could not save audio memo"
            }
    }

    fun startAudioRecordingNow() {
        if (isRecordingAudio || isStartingRecording) return
        isStartingRecording = true
        mediaError = null
        val guardDelayMs = FeedbackPolicy.recordStartGuardDelayMs(
            willPlaySound = feedback.willPlaySoundNow(),
            willPlayHaptic = feedback.hapticsEnabled
        )
        // Finish RECORD_START sound before MediaRecorder.start() so it never leaks into the audio memo
        feedback.play(FeedbackEvent.RECORD_START, view)
        scope.launch {
            try {
                if (guardDelayMs > 0L) {
                    delay(guardDelayMs)
                }
                memoRecorder.start().onSuccess {
                    recordingStartedAtMs = System.currentTimeMillis()
                    recordingElapsedMs = 0L
                    isRecordingAudio = true
                }.onFailure { err ->
                    isRecordingAudio = false
                    feedback.play(FeedbackEvent.ERROR, view)
                    mediaError = err.localizedMessage ?: "Microphone recording failed"
                }
            } finally {
                isStartingRecording = false
            }
        }
    }

    // Keep the screen awake strictly while actively recording long voice memos
    DisposableEffect(isRecordingAudio, view) {
        view.keepScreenOn = isRecordingAudio
        onDispose {
            view.keepScreenOn = false
        }
    }

    DisposableEffect(lifecycleOwner, memoRecorder) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && isRecordingAudio) {
                finishAudioRecording(discard = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (isRecordingAudio) {
                memoRecorder.cancel()
                isRecordingAudio = false
            }
        }
    }

    LaunchedEffect(isRecordingAudio, recordingStartedAtMs) {
        while (isRecordingAudio) {
            recordingElapsedMs = (System.currentTimeMillis() - recordingStartedAtMs).coerceAtLeast(0L)
            delay(200L)
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startAudioRecordingNow()
        } else {
            mediaError = "Microphone permission is required to record voice memos."
        }
    }

    val speechDictationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                mediaError = null
                onAppendDictation(spoken)
            }
        }
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val path = pendingCameraPath
        pendingCameraPath = null
        val tempFile = path?.let { File(it) }
        if (!success || tempFile == null) {
            PhotoStorageManager.deleteTempFile(tempFile)
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            isSavingPhotos = true
            try {
                PhotoStorageManager.saveCompressedPhotoFromFile(context, tempFile)
                    .onSuccess { savedName ->
                        photoError = null
                        onAddPhoto(savedName)
                        feedback.play(FeedbackEvent.SAVE_CHIME, view)
                    }
                    .onFailure { err ->
                        feedback.play(FeedbackEvent.ERROR, view)
                        photoError = err.localizedMessage ?: "Could not save captured photo"
                    }
            } finally {
                PhotoStorageManager.deleteTempFile(tempFile)
                isSavingPhotos = false
            }
        }
    }

    fun launchCameraCapture() {
        photoError = null
        val target = runCatching {
            PhotoStorageManager.createCameraCaptureTarget(context)
        }.getOrElse { err ->
            feedback.play(FeedbackEvent.ERROR, view)
            photoError = err.localizedMessage ?: "Could not prepare camera capture."
            return
        }
        val (tempFile, tempUri) = target
        pendingCameraPath = tempFile.absolutePath
        runCatching {
            cameraCaptureLauncher.launch(tempUri)
        }.onFailure {
            pendingCameraPath = null
            PhotoStorageManager.deleteTempFile(tempFile)
            feedback.play(FeedbackEvent.ERROR, view)
            photoError = "No camera app available on this device."
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isSavingPhotos = true
            try {
                val savedNames = mutableListOf<String>()
                var lastErr: String? = null
                uris.forEach { uri ->
                    PhotoStorageManager.saveCompressedPhoto(context, uri)
                        .onSuccess { savedNames.add(it) }
                        .onFailure { err -> lastErr = err.localizedMessage ?: "Could not attach photo" }
                }
                if (savedNames.isNotEmpty()) {
                    onAddPhotos(savedNames)
                    feedback.play(FeedbackEvent.SAVE_CHIME, view)
                } else if (lastErr != null) {
                    feedback.play(FeedbackEvent.ERROR, view)
                }
                photoError = lastErr
            } finally {
                isSavingPhotos = false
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
        activityPickerState = activityPickerState.resetCollapsed()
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

    var lastBannerPlayed by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.savedBannerMessage) {
        val msg = state.savedBannerMessage
        if (msg == null) {
            lastBannerPlayed = null
        } else if (msg != lastBannerPlayed) {
            lastBannerPlayed = msg
            feedback.play(
                if (isSaveBannerError) FeedbackEvent.ERROR else FeedbackEvent.SAVE_CHIME,
                view
            )
        }
    }

    val ambientWashColor by animateColorAsState(
        targetValue = selectedMoodBaseColor ?: accent,
        animationSpec = tween(durationMillis = 520),
        label = "todayAmbientWash"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Soft, understated ambient mood wash fading smoothly behind the hero header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ambientWashColor.copy(alpha = if (palette.isDark) 0.17f else 0.11f),
                            ambientWashColor.copy(alpha = if (palette.isDark) 0.05f else 0.03f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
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

        // Edit mode or past-date logging banner
        AnimatedVisibility(visible = state.editingEntryId != null || state.date != today) {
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
                        text = if (state.editingEntryId != null) {
                            "Editing entry from ${DiaryViewModel.formatTimestamp(state.createdAt)}"
                        } else {
                            "Writing for ${state.date.format(dateFormatter)}"
                        },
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
                        Text(
                            text = if (state.editingEntryId != null) "Cancel" else "Today",
                            color = palette.textPrimary
                        )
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

                    val orbInteraction = remember { MutableInteractionSource() }
                    val itemModifier = (if (useScrollRow) Modifier.width(60.dp) else Modifier.weight(1f))
                        .scale(scale)
                        .bouncyPressScale(orbInteraction, pressedScale = 0.94f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(interactionSource = orbInteraction, indication = null) {
                            feedback.play(FeedbackEvent.TAP, view)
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
                            feedback.play(FeedbackEvent.TAP, view)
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

        // Reflection Input + Writing Templates + #Tags + Media Card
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
                if (state.attachedPhotos.isNotEmpty() || state.audioMemoPath.isNotEmpty()) {
                    val summaryText = buildList {
                        if (state.attachedPhotos.isNotEmpty()) {
                            add("${state.attachedPhotos.size} ${if (state.attachedPhotos.size == 1) "photo" else "photos"}")
                        }
                        if (state.audioMemoPath.isNotEmpty()) {
                            add("1 memo")
                        }
                    }.joinToString(" · ")
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted,
                        maxLines = 1
                    )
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
                            feedback.play(FeedbackEvent.TAP, view)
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
                                feedback.play(FeedbackEvent.TAP, view)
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

            mediaError?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = Mood.AWFUL.readableColor(palette.isDark)
                )
            }

            // Cohesive Bento media toolbar: Photos (Camera or Gallery, unlimited), Dictation, Audio Memo
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassPillSurface(
                    onClick = {
                        if (isSavingPhotos) return@GlassPillSurface
                        feedback.play(FeedbackEvent.TAP, view)
                        photoError = null
                        showPhotoSourceDialog = true
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Add photos",
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                isSavingPhotos -> "Saving…"
                                state.attachedPhotos.isEmpty() -> "Photos"
                                else -> "Photos (${state.attachedPhotos.size})"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                GlassPillSurface(
                    onClick = {
                        feedback.play(FeedbackEvent.TAP, view)
                        mediaError = null
                        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                            )
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your reflection…")
                        }
                        runCatching {
                            speechDictationLauncher.launch(speechIntent)
                        }.onFailure {
                            mediaError = "Voice dictation service is unavailable on this device."
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Dictate text",
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Dictate",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                val recColor = if (palette.isDark) MoodAwfulCrimson else DestructiveRed
                GlassPillSurface(
                    accentTint = if (isRecordingAudio) recColor else null,
                    onClick = {
                        if (isRecordingAudio) {
                            finishAudioRecording(discard = false)
                        } else if (!isStartingRecording) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                startAudioRecordingNow()
                            } else {
                                recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isRecordingAudio) Icons.Rounded.Stop else Icons.Rounded.GraphicEq,
                            contentDescription = if (isRecordingAudio) "Stop recording" else "Record voice memo",
                            tint = if (isRecordingAudio) recColor else accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                isRecordingAudio -> "Stop ${MediaFileUtils.formatDurationMs(recordingElapsedMs)}"
                                state.audioMemoPath.isNotEmpty() -> "Re-record"
                                else -> "Voice memo"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = TabularNumerals
                            ),
                            color = if (isRecordingAudio) recColor else palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            if (isRecordingAudio) {
                val pulseTransition = rememberInfiniteTransition(label = "recPulse")
                val dotAlpha by pulseTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 0.25f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 600),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "recDotAlpha"
                )
                val recColor = if (palette.isDark) MoodAwfulCrimson else DestructiveRed
                Surface(
                    color = recColor.copy(alpha = if (palette.isDark) 0.16f else 0.10f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, recColor.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .alpha(dotAlpha)
                                    .clip(CircleShape)
                                    .background(recColor)
                            )
                            Text(
                                text = "Recording · ${MediaFileUtils.formatDurationMs(recordingElapsedMs)}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFeatureSettings = TabularNumerals
                                ),
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(
                                onClick = { finishAudioRecording(discard = true) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Cancel", color = palette.textSecondary, fontWeight = FontWeight.Medium)
                            }
                            TextButton(
                                onClick = { finishAudioRecording(discard = false) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Save", color = recColor, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (state.audioMemoPath.isNotEmpty() && !isRecordingAudio) {
                AudioMemoPlayerCard(
                    fileName = state.audioMemoPath,
                    durationMsHint = state.audioDurationMs,
                    onRemove = onRemoveAudioMemo
                )
            }

            if (state.attachedPhotos.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = state.attachedPhotos,
                        key = { index, fileName -> "${index}_$fileName" }
                    ) { index, fileName ->
                        LocalPhotoThumbnail(
                            fileName = fileName,
                            size = 76.dp,
                            onClick = { viewingPhotoIndex = index },
                            onRemove = { onRemovePhoto(fileName) }
                        )
                    }
                }
            }
        }

        // Collapsible Grouped Activities Bento Card (section and groups start collapsed by default)
        val selectedActivitiesPreview = remember(state.selectedActivityKeys, activityMap) {
            state.selectedActivityKeys.map { key ->
                val act = activityMap[key]
                val emoji = act?.emoji ?: "⭐"
                val label = act?.label ?: key.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
                key to "$emoji $label"
            }
        }
        val sectionChevronRotation by animateFloatAsState(
            targetValue = if (activityPickerState.isSectionExpanded) 180f else 0f,
            animationSpec = tween(durationMillis = 220),
            label = "activitiesSectionChevron"
        )
        GlassCard(shape = RoundedCornerShape(26.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        feedback.play(FeedbackEvent.TAP, view)
                        activityPickerState = activityPickerState.toggleSection()
                    }
                    .padding(vertical = 2.dp),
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
                        text = when {
                            activityPickerState.isSectionExpanded -> "Tap group headers to expand"
                            state.selectedActivityKeys.isEmpty() -> "Tap to pick activities"
                            else -> "Tap to edit selected activities"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.selectedActivityKeys.isNotEmpty()) {
                        Surface(
                            color = accent.copy(alpha = if (palette.isDark) 0.22f else 0.14f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "${state.selectedActivityKeys.size} selected",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (activityPickerState.isSectionExpanded) {
                            "Collapse activities"
                        } else {
                            "Expand activities"
                        },
                        tint = palette.textMuted,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(sectionChevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = !activityPickerState.isSectionExpanded && selectedActivitiesPreview.isNotEmpty(),
                enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(180)),
                exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(animationSpec = tween(140))
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    selectedActivitiesPreview.forEach { (_, chipText) ->
                        Surface(
                            color = accent.copy(alpha = if (palette.isDark) 0.16f else 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.75.dp, accent.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = chipText,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = activityPickerState.isSectionExpanded,
                enter = expandVertically(animationSpec = tween(240)) + fadeIn(animationSpec = tween(200)),
                exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(animationSpec = tween(150))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "GROUPS",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted,
                            fontWeight = FontWeight.Bold
                        )
                        GlassPillSurface(
                            accentTint = accent,
                            onClick = {
                                feedback.play(FeedbackEvent.TAP, view)
                                showAddActivityDialog = true
                            }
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
                        val isGroupExpanded = activityPickerState.isCategoryExpanded(category)
                        val selectedItemsInGroup = categoryItems.filter { it.key in state.selectedActivityKeys }
                        val groupChevronRotation by animateFloatAsState(
                            targetValue = if (isGroupExpanded) 180f else 0f,
                            animationSpec = tween(durationMillis = 200),
                            label = "activityGroupChevron_${category.name}"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        feedback.play(FeedbackEvent.TAP, view)
                                        activityPickerState = activityPickerState.toggleCategory(category)
                                    }
                                    .padding(vertical = 6.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "${category.emoji}  ${category.label.uppercase()}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selectedItemsInGroup.isNotEmpty()) palette.textPrimary else palette.textMuted,
                                        fontWeight = if (selectedItemsInGroup.isNotEmpty()) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (selectedItemsInGroup.isNotEmpty()) {
                                        Surface(
                                            color = accent.copy(alpha = if (palette.isDark) 0.2f else 0.14f),
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(0.5.dp, accent.copy(alpha = 0.4f))
                                        ) {
                                            Text(
                                                text = "${selectedItemsInGroup.size} selected",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = accent,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = if (isGroupExpanded) {
                                        "Collapse ${category.label}"
                                    } else {
                                        "Expand ${category.label}"
                                    },
                                    tint = palette.textMuted,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .rotate(groupChevronRotation)
                                )
                            }

                            AnimatedVisibility(
                                visible = !isGroupExpanded && selectedItemsInGroup.isNotEmpty(),
                                enter = expandVertically(animationSpec = tween(200)) + fadeIn(animationSpec = tween(160)),
                                exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(120))
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    selectedItemsInGroup.forEach { activity ->
                                        Surface(
                                            color = accent.copy(alpha = if (palette.isDark) 0.16f else 0.12f),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(0.75.dp, accent.copy(alpha = 0.4f))
                                        ) {
                                            Text(
                                                text = "${activity.emoji} ${activity.label}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.textPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = isGroupExpanded,
                                enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(180)),
                                exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(140))
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    categoryItems.forEach { activity ->
                                        val selected = activity.key in state.selectedActivityKeys
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                feedback.play(FeedbackEvent.TAP, view)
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
            }
        }

        // Save Moment Button
        val saveInteraction = remember { MutableInteractionSource() }
        Button(
            onClick = {
                onSave()
            },
            enabled = state.selectedMood != null,
            interactionSource = saveInteraction,
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = palette.onAccent,
                disabledContainerColor = palette.glassChipFill,
                disabledContentColor = palette.textMuted
            ),
            modifier = Modifier
                .fillMaxWidth()
                .bouncyPressScale(saveInteraction)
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
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = TabularNumerals
                        ),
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

    viewingPhotoIndex?.let { index ->
        PhotoViewerDialog(
            photoFiles = state.attachedPhotos,
            initialIndex = index,
            onDismiss = { viewingPhotoIndex = null }
        )
    }

    if (showPhotoSourceDialog) {
        Dialog(onDismissRequest = { showPhotoSourceDialog = false }) {
            GlassCard(
                shape = RoundedCornerShape(28.dp),
                contentPadding = 20.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Add Photos",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Capture a moment or pick as many photos as you like.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }

                    GlassPillSurface(
                        shape = RoundedCornerShape(20.dp),
                        accentTint = accent,
                        onClick = {
                            feedback.play(FeedbackEvent.TAP, view)
                            showPhotoSourceDialog = false
                            launchCameraCapture()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = if (palette.isDark) 0.22f else 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoCamera,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Take Photo",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Open camera — no camera permission needed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }

                    GlassPillSurface(
                        shape = RoundedCornerShape(20.dp),
                        onClick = {
                            feedback.play(FeedbackEvent.TAP, view)
                            showPhotoSourceDialog = false
                            runCatching {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }.onFailure {
                                feedback.play(FeedbackEvent.ERROR, view)
                                photoError = "Photo picker unavailable on this device"
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(palette.glassChipFill),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Choose from Gallery",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Select one or multiple photos to append",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showPhotoSourceDialog = false }) {
                            Text("Cancel", color = palette.textSecondary)
                        }
                    }
                }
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
