package com.cosmic.dailydiary.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.cosmic.dailydiary.data.AudioMemoManager
import com.cosmic.dailydiary.data.DefaultMoods
import com.cosmic.dailydiary.data.MediaFileUtils
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.MoodEntity
import com.cosmic.dailydiary.data.MoodIconCatalog
import com.cosmic.dailydiary.data.PhotoStorageManager
import com.cosmic.dailydiary.ui.components.GlassAmbientBackground
import com.cosmic.dailydiary.ui.components.GlassCard
import com.cosmic.dailydiary.ui.components.bouncyPressScale
import com.cosmic.dailydiary.ui.feedback.FeedbackEvent
import com.cosmic.dailydiary.ui.feedback.LocalFeedbackManager
import com.cosmic.dailydiary.ui.theme.DestructiveRed
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import com.cosmic.dailydiary.ui.theme.MoodOnColor
import com.cosmic.dailydiary.ui.theme.TabularNumerals
import com.cosmic.dailydiary.widget.QuickCaptureMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Isolated blank draft model for Quick Capture so locked mode can never load or display
 * any existing diary entry, photo, audio memo, prompt history, or timeline state.
 */
data class QuickCaptureDraft(
    val date: LocalDate = LocalDate.now(),
    val selectedMoodKey: String = "",
    val selectedMoodLevel: Int = Mood.GOOD.level,
    val note: String = "",
    val attachedPhotos: List<String> = emptyList(),
    val audioMemoPath: String = "",
    val audioDurationMs: Long = 0L
) {
    val isCompletelyBlank: Boolean
        get() = note.isEmpty() && attachedPhotos.isEmpty() && audioMemoPath.isEmpty() && audioDurationMs == 0L
}

/**
 * Zero-friction, strictly isolated Write-Only Quick Capture Composer launched from the
 * Quick Capture Dock or Quick Mood Bar widgets.
 *
 * When [isLockedWriteOnly] is true, it NEVER displays existing entries, photos, audio,
 * bottom navigation, timeline, search, or settings — and tapping "Open Full App" routes
 * directly into the PIN/Biometric lock gate.
 */
@Composable
fun QuickCaptureScreen(
    mode: QuickCaptureMode,
    launchNonce: Int,
    isLockedWriteOnly: Boolean,
    moods: List<MoodEntity>,
    onSave: suspend (QuickCaptureDraft) -> Result<Long>,
    onOpenFullApp: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val feedback = LocalFeedbackManager.current
    val palette = LocalDiaryPalette.current
    val accent = LocalAccentColor.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    val activeMoods = remember(moods) {
        moods.filter { !it.isArchived }
            .sortedWith(compareBy<MoodEntity> { it.sortOrder }.thenByDescending { it.level })
            .ifEmpty { DefaultMoods.list }
    }

    // Strictly blank draft state — never reads or loads existing entries from Room
    var selectedMoodKey by rememberSaveable(launchNonce) { mutableStateOf("") }
    var note by rememberSaveable(launchNonce) { mutableStateOf("") }
    var attachedPhotos by rememberSaveable(launchNonce) { mutableStateOf<List<String>>(emptyList()) }
    var audioMemoPath by rememberSaveable(launchNonce) { mutableStateOf("") }
    var audioDurationMs by rememberSaveable(launchNonce) { mutableLongStateOf(0L) }

    val selectedMoodEntity = remember(activeMoods, selectedMoodKey) {
        activeMoods.firstOrNull { it.key == selectedMoodKey }
            ?: activeMoods.firstOrNull { it.level == Mood.GOOD.level }
            ?: activeMoods.first()
    }

    var isSaving by remember { mutableStateOf(false) }
    var isSavingPhoto by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }
    var inlineError by remember { mutableStateOf<String?>(null) }
    var pendingCameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    var didAutoTriggerForNonce by rememberSaveable(launchNonce) { mutableStateOf(false) }
    val memoRecorder = remember(context) { AudioMemoManager.MemoRecorder(context) }

    fun cleanupUnsavedDraftMedia() {
        runCatching { memoRecorder.cancel() }
        isRecording = false
        view.keepScreenOn = false
        pendingCameraPath?.let { PhotoStorageManager.deleteTempFile(File(it)) }
        pendingCameraPath = null
        if (attachedPhotos.isNotEmpty()) {
            PhotoStorageManager.deletePhotoFiles(context, attachedPhotos)
        }
        if (audioMemoPath.isNotBlank()) {
            AudioMemoManager.deleteAudioFiles(context, listOf(audioMemoPath))
        }
    }

    fun startVoiceRecordingNow() {
        if (isRecording) return
        inlineError = null
        feedback.play(FeedbackEvent.RECORD_START, view)
        memoRecorder.start()
            .onSuccess {
                isRecording = true
                recordingElapsedMs = 0L
            }
            .onFailure { err ->
                feedback.play(FeedbackEvent.ERROR, view)
                inlineError = err.localizedMessage ?: "Could not start voice recording."
            }
    }

    fun stopVoiceRecordingNow() {
        if (!isRecording) return
        memoRecorder.stop()
            .onSuccess { recorded ->
                if (audioMemoPath.isNotBlank() && audioMemoPath != recorded.fileName) {
                    AudioMemoManager.deleteAudioFiles(context, listOf(audioMemoPath))
                }
                audioMemoPath = recorded.fileName
                audioDurationMs = recorded.durationMs
                isRecording = false
                recordingElapsedMs = 0L
                feedback.play(FeedbackEvent.RECORD_STOP, view)
            }
            .onFailure { err ->
                isRecording = false
                recordingElapsedMs = 0L
                feedback.play(FeedbackEvent.ERROR, view)
                inlineError = err.localizedMessage ?: "Recording stopped unexpectedly."
            }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecordingNow()
        } else {
            feedback.play(FeedbackEvent.ERROR, view)
            inlineError = "Microphone permission is required for voice memos."
        }
    }

    fun requestOrStartVoiceRecording() {
        if (isRecording) {
            stopVoiceRecordingNow()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startVoiceRecordingNow()
        } else {
            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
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
                inlineError = null
                note = if (note.isBlank()) spoken else "${note.trimEnd()} $spoken"
                feedback.play(FeedbackEvent.TAP, view)
            }
        }
    }

    fun launchDictation() {
        inlineError = null
        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your quick note…")
        }
        runCatching {
            speechDictationLauncher.launch(speechIntent)
        }.onFailure {
            feedback.play(FeedbackEvent.ERROR, view)
            inlineError = "Speech dictation is not available on this device."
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
            isSavingPhoto = true
            try {
                PhotoStorageManager.saveCompressedPhotoFromFile(context, tempFile)
                    .onSuccess { savedName ->
                        inlineError = null
                        attachedPhotos = attachedPhotos + savedName
                        feedback.play(FeedbackEvent.SAVE_CHIME, view)
                    }
                    .onFailure { err ->
                        feedback.play(FeedbackEvent.ERROR, view)
                        inlineError = err.localizedMessage ?: "Could not save captured photo."
                    }
            } finally {
                PhotoStorageManager.deleteTempFile(tempFile)
                isSavingPhoto = false
            }
        }
    }

    fun launchCamera() {
        inlineError = null
        val target = runCatching {
            PhotoStorageManager.createCameraCaptureTarget(context)
        }.getOrElse { err ->
            feedback.play(FeedbackEvent.ERROR, view)
            inlineError = err.localizedMessage ?: "Could not prepare camera capture."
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
            inlineError = "No camera app available on this device."
        }
    }

    LaunchedEffect(isRecording) {
        view.keepScreenOn = isRecording
        if (isRecording) {
            val startedAt = System.currentTimeMillis()
            while (isRecording) {
                recordingElapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
                delay(250L)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            view.keepScreenOn = false
            if (isRecording) {
                runCatching { memoRecorder.cancel() }
            }
        }
    }

    LaunchedEffect(launchNonce, mode) {
        if (!didAutoTriggerForNonce) {
            didAutoTriggerForNonce = true
            when (mode) {
                QuickCaptureMode.WRITE -> runCatching { focusRequester.requestFocus() }
                QuickCaptureMode.DICTATE -> launchDictation()
                QuickCaptureMode.VOICE -> requestOrStartVoiceRecording()
                QuickCaptureMode.CAMERA -> launchCamera()
            }
        }
    }

    BackHandler {
        if (!isSaving) {
            cleanupUnsavedDraftMedia()
            onClose()
        }
    }

    val dateLabel = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
    }
    val moodColor = Color(selectedMoodEntity.colorHex)

    GlassAmbientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar: title + privacy pill + close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dateLabel.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                    Text(
                        text = "Quick Capture",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                }
                IconButton(
                    onClick = {
                        if (!isSaving) {
                            feedback.play(FeedbackEvent.TAP, view)
                            cleanupUnsavedDraftMedia()
                            onClose()
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close quick capture",
                        tint = palette.textSecondary
                    )
                }
            }

            if (isLockedWriteOnly) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = if (palette.isDark) 0.16f else 0.12f),
                    border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Write-Only mode · Existing entries stay hidden",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary
                        )
                    }
                }
            }

            // Mood Selector Card
            GlassCard(shape = RoundedCornerShape(24.dp), contentPadding = 14.dp) {
                Text(
                    text = "HOW ARE YOU RIGHT NOW?",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activeMoods.forEach { entity ->
                        val isSelected = entity.key == selectedMoodEntity.key
                        val chipColor = Color(entity.colorHex)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) chipColor.copy(alpha = if (palette.isDark) 0.28f else 0.20f) else palette.glassChipFill,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 0.75.dp,
                                color = if (isSelected) chipColor else palette.borderSubtle
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    feedback.play(FeedbackEvent.TAP, view)
                                    selectedMoodKey = entity.key
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = MoodIconCatalog.iconForKey(entity.iconKey),
                                    contentDescription = entity.label,
                                    tint = if (isSelected) chipColor else palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = entity.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Blank Note Composer + Quick Media Buttons
            GlassCard(shape = RoundedCornerShape(24.dp), contentPadding = 16.dp) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = {
                        Text(
                            "Capture a quick thought…",
                            color = palette.textMuted
                        )
                    },
                    minLines = 5,
                    maxLines = 10,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = moodColor,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedContainerColor = palette.glassChipFill,
                        unfocusedContainerColor = palette.glassChipFill,
                        cursorColor = moodColor,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionPill(
                        label = "Dictate",
                        icon = Icons.Rounded.RecordVoiceOver,
                        active = false,
                        accent = accent,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            feedback.play(FeedbackEvent.TAP, view)
                            launchDictation()
                        }
                    )
                    QuickActionPill(
                        label = if (isRecording) {
                            MediaFileUtils.formatDurationMs(recordingElapsedMs)
                        } else {
                            "Voice"
                        },
                        icon = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        active = isRecording,
                        accent = if (isRecording) DestructiveRed else accent,
                        modifier = Modifier.weight(1f),
                        onClick = { requestOrStartVoiceRecording() }
                    )
                    QuickActionPill(
                        label = if (isSavingPhoto) "Saving…" else "Camera",
                        icon = Icons.Rounded.CameraAlt,
                        active = isSavingPhoto,
                        accent = accent,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            feedback.play(FeedbackEvent.TAP, view)
                            launchCamera()
                        }
                    )
                }

                if (inlineError != null) {
                    Text(
                        text = inlineError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = DestructiveRed
                    )
                }

                if (attachedPhotos.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(attachedPhotos, key = { it }) { fileName ->
                            QuickCapturePhotoThumb(
                                fileName = fileName,
                                onRemove = {
                                    feedback.play(FeedbackEvent.DELETE, view)
                                    attachedPhotos = attachedPhotos - fileName
                                    PhotoStorageManager.deletePhotoFiles(context, listOf(fileName))
                                }
                            )
                        }
                    }
                }

                if (audioMemoPath.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.glassChipFill,
                        border = BorderStroke(0.75.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Voice memo · ${MediaFileUtils.formatDurationMs(audioDurationMs)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFeatureSettings = TabularNumerals
                                    ),
                                    color = palette.textPrimary
                                )
                            }
                            IconButton(
                                onClick = {
                                    feedback.play(FeedbackEvent.DELETE, view)
                                    AudioMemoManager.deleteAudioFiles(context, listOf(audioMemoPath))
                                    audioMemoPath = ""
                                    audioDurationMs = 0L
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove voice memo",
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Primary Save button
            val saveInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = {
                    if (isSaving) return@Button
                    if (isRecording) {
                        stopVoiceRecordingNow()
                    }
                    isSaving = true
                    inlineError = null
                    scope.launch {
                        val draft = QuickCaptureDraft(
                            date = LocalDate.now(),
                            selectedMoodKey = selectedMoodEntity.key,
                            selectedMoodLevel = selectedMoodEntity.level,
                            note = note.trim(),
                            attachedPhotos = attachedPhotos,
                            audioMemoPath = audioMemoPath,
                            audioDurationMs = audioDurationMs
                        )
                        val result = onSave(draft)
                        isSaving = false
                        result.onSuccess {
                            feedback.play(FeedbackEvent.SAVE_CHIME, view)
                            Toast.makeText(context, "Entry saved!", Toast.LENGTH_SHORT).show()
                            onClose()
                        }.onFailure { err ->
                            feedback.play(FeedbackEvent.ERROR, view)
                            inlineError = err.localizedMessage ?: "Could not save entry."
                        }
                    }
                },
                enabled = !isSaving && !isSavingPhoto,
                interactionSource = saveInteraction,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = moodColor,
                    contentColor = MoodOnColor
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .bouncyPressScale(saveInteraction)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MoodOnColor,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Entry", fontWeight = FontWeight.Bold)
                }
            }

            // Explicit button to unlock (or open) full app
            OutlinedButton(
                onClick = {
                    if (!isSaving) {
                        feedback.play(FeedbackEvent.TAP, view)
                        cleanupUnsavedDraftMedia()
                        onOpenFullApp()
                    }
                },
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (isLockedWriteOnly) Icons.Rounded.Lock else Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isLockedWriteOnly) "Open Full App (Unlock)" else "Open Full App",
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalDiaryPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) accent.copy(alpha = 0.22f) else palette.glassChipFill,
        border = BorderStroke(1.dp, if (active) accent else palette.borderSubtle),
        modifier = modifier
            .bouncyPressScale(interactionSource, pressedScale = 0.96f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = if (active) accent else palette.textSecondary, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = TabularNumerals
                ),
                color = palette.textPrimary,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickCapturePhotoThumb(
    fileName: String,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, fileName) {
        value = PhotoStorageManager.loadBitmap(context, fileName, maxSizePx = 280)
    }
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .border(0.75.dp, LocalDiaryPalette.current.borderSubtle, RoundedCornerShape(14.dp))
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = "Captured photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.65f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove photo",
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}
