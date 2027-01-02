package com.cosmic.dailydiary.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoveToInbox
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cosmic.dailydiary.BuildConfig
import com.cosmic.dailydiary.data.ActivityCategory
import com.cosmic.dailydiary.data.ActivityEntity
import com.cosmic.dailydiary.data.AppThemeStyle
import com.cosmic.dailydiary.data.BackupCrypto
import com.cosmic.dailydiary.data.BackupFileFormat
import com.cosmic.dailydiary.data.BackupManager
import com.cosmic.dailydiary.data.BugReportHelper
import com.cosmic.dailydiary.data.ChangelogFormatter
import com.cosmic.dailydiary.data.DefaultMoods
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.ExportDateRange
import com.cosmic.dailydiary.data.ExportFormat
import com.cosmic.dailydiary.data.ExportManager
import com.cosmic.dailydiary.data.ExportRangeHelper
import com.cosmic.dailydiary.data.ExternalImportProgress
import com.cosmic.dailydiary.data.ExternalImportSource
import com.cosmic.dailydiary.data.ExternalImportSummary
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.MoodEntity
import com.cosmic.dailydiary.data.MoodIconCatalog
import com.cosmic.dailydiary.data.PreferencesManager
import com.cosmic.dailydiary.data.ReminderEntity
import com.cosmic.dailydiary.data.StagedExternalImport
import com.cosmic.dailydiary.data.ThemeMode
import com.cosmic.dailydiary.data.WidgetThemeMode
import com.cosmic.dailydiary.data.UpdateCheckResult
import com.cosmic.dailydiary.data.UpdateChecker
import com.cosmic.dailydiary.data.UpdateInfo
import com.cosmic.dailydiary.data.WrongBackupPasswordException
import com.cosmic.dailydiary.security.BiometricHelper
import com.cosmic.dailydiary.ui.BackupStatus
import com.cosmic.dailydiary.ui.DiaryViewModel
import com.cosmic.dailydiary.ui.components.ActivityEditorDialog
import com.cosmic.dailydiary.ui.components.AddActivityDialog
import com.cosmic.dailydiary.ui.components.AutoBackupStatusPill
import com.cosmic.dailydiary.ui.components.ExternalImportDialog
import com.cosmic.dailydiary.ui.components.GlassCard
import com.cosmic.dailydiary.ui.components.GlassPillSurface
import com.cosmic.dailydiary.ui.components.MoodEditorDialog
import com.cosmic.dailydiary.ui.components.UpdateAvailableDialog
import com.cosmic.dailydiary.ui.components.WhatsNewDialog
import com.cosmic.dailydiary.ui.feedback.FeedbackEvent
import com.cosmic.dailydiary.ui.feedback.LocalFeedbackManager
import com.cosmic.dailydiary.ui.theme.AmoledBackground
import com.cosmic.dailydiary.ui.theme.CreamBackground
import com.cosmic.dailydiary.ui.theme.CreamTerracotta
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import com.cosmic.dailydiary.ui.theme.MoodAwfulCrimson
import com.cosmic.dailydiary.ui.theme.MoodRadCoral
import com.cosmic.dailydiary.ui.theme.readableColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MAX_RESTORE_BYTES = 10 * 1024 * 1024L

private data class SettingsBanner(
    val message: String,
    val isError: Boolean = false
)

private data class BackupErrorInfo(
    val title: String,
    val description: String,
    val detail: String
)

private enum class ExportRangeKind(val label: String) {
    ALL("All"),
    MONTH("Month"),
    CUSTOM("Custom")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: PreferencesManager,
    entries: List<DiaryEntry> = emptyList(),
    moods: List<MoodEntity>,
    activities: List<ActivityEntity>,
    reminders: List<ReminderEntity>,
    smartReminderEnabled: Boolean = false,
    smartReminderHour: Int = 21,
    smartReminderMinute: Int = 0,
    themeStyle: AppThemeStyle,
    themeMode: ThemeMode,
    widgetThemeMode: WidgetThemeMode = WidgetThemeMode.MATCH_APP,
    biometricEnabled: Boolean,
    screenPrivacyEnabled: Boolean = false,
    hapticsEnabled: Boolean = true,
    soundEffectsEnabled: Boolean = true,
    trashedCount: Int = 0,
    backupStatus: BackupStatus,
    onThemeStyleChange: (AppThemeStyle) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onWidgetThemeModeChange: (WidgetThemeMode) -> Unit = {},
    onBiometricChange: (Boolean) -> Unit,
    onScreenPrivacyChange: (Boolean) -> Unit = {},
    onHapticsChange: (Boolean) -> Unit = {},
    onSoundEffectsChange: (Boolean) -> Unit = {},
    onResetGeneralSettings: () -> Unit = {},
    onOpenTrash: () -> Unit = {},
    onRefreshWidget: () -> Unit = {},
    onSmartReminderEnabledChange: (Boolean) -> Unit = {},
    onSmartReminderTimeChange: (Int, Int) -> Unit = { _, _ -> },
    onAutoBackupChange: (Boolean) -> Unit,
    onRunBackupNow: () -> Unit,
    onRestoreLocalBackup: suspend () -> Result<Pair<Int, Int>>,
    onExternalBackupSaved: () -> Unit,
    onSaveMood: (MoodEntity) -> Unit,
    onSetMoodArchived: (MoodEntity, Boolean) -> Unit,
    onDeleteMood: (MoodEntity) -> Unit,
    onResetMood: (String) -> Unit = {},
    onResetAllDefaultMoods: () -> Unit = {},
    onAddActivity: (String, String, ActivityCategory) -> Unit,
    onUpdateActivity: (ActivityEntity) -> Unit,
    onSetActivityArchived: (ActivityEntity, Boolean) -> Unit,
    onDeleteActivity: (ActivityEntity) -> Unit,
    onAddReminder: (String, Int, Int) -> Unit,
    onUpdateReminder: (ReminderEntity) -> Unit,
    onToggleReminder: (ReminderEntity, Boolean) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    onExportJson: suspend () -> String,
    onWriteBackupZip: suspend (OutputStream, String?) -> Unit = { _, _ -> },
    onCreateBackupZipShareUri: suspend (String?) -> Pair<Uri, String> = { throw IllegalStateException("Backup export unavailable") },
    onImportJson: suspend (String) -> Result<Pair<Int, Int>>,
    onImportBackupStream: suspend (InputStream, String?) -> Result<DiaryViewModel.RestoreSummary> = { stream, _ ->
        val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        onImportJson(text).map { (entriesCount, actsCount) ->
            DiaryViewModel.RestoreSummary(entriesCount, actsCount)
        }
    },
    onStageExternalImport: suspend (InputStream, String, ExternalImportSource) -> Result<StagedExternalImport> = { _, _, _ ->
        Result.failure(IllegalStateException("External import unavailable"))
    },
    onCommitExternalImport: suspend (StagedExternalImport, Boolean, (ExternalImportProgress) -> Unit) -> Result<ExternalImportSummary> = { _, _, _ ->
        Result.failure(IllegalStateException("External import unavailable"))
    },
    onExportCsv: suspend () -> String,
    onExportMarkdown: suspend (ExportDateRange) -> String = { "" },
    onWritePdf: suspend (OutputStream, ExportDateRange) -> Unit,
    bottomContentPadding: Dp = 116.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val feedback = LocalFeedbackManager.current
    val scope = rememberCoroutineScope()
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    val scrollState = rememberScrollState()
    val lifecycleOwner = LocalLifecycleOwner.current

    val biometricAvailable = remember(context) { BiometricHelper.canAuthenticate(context) }

    var hasNotifPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }
    var pendingEnableSmartReminder by remember { mutableStateOf(false) }
    var showNotifPermissionHint by remember { mutableStateOf(false) }
    var showSmartTimePicker by remember { mutableStateOf(false) }

    var showExportEntriesDialog by remember { mutableStateOf(false) }
    var pendingExportRange by remember { mutableStateOf<ExportDateRange>(ExportDateRange.All) }
    var showExternalImportDialog by remember { mutableStateOf(false) }

    var showExportPasswordDialog by remember { mutableStateOf(false) }
    var exportIsDriveShare by remember { mutableStateOf(true) }
    var pendingExportPassphrase by remember { mutableStateOf<String?>(null) }
    var pendingEncryptedRestoreFile by remember { mutableStateOf<File?>(null) }
    var encryptedRestoreError by remember { mutableStateOf<String?>(null) }
    var isUnlockingBackup by remember { mutableStateOf(false) }

    var pinEnabled by remember { mutableStateOf(preferences.pinEnabled && preferences.hasPin()) }
    var showSetPinDialog by remember { mutableStateOf(false) }

    var showAddReminderDialog by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<ReminderEntity?>(null) }

    var showAddMoodDialog by remember { mutableStateOf(false) }
    var editingMood by remember { mutableStateOf<MoodEntity?>(null) }
    var showResetAllMoodsDialog by remember { mutableStateOf(false) }
    var showResetSettingsDialog by remember { mutableStateOf(false) }

    var showAddActivityDialog by remember { mutableStateOf(false) }
    var editingActivity by remember { mutableStateOf<ActivityEntity?>(null) }
    var showArchivedActivities by remember { mutableStateOf(false) }
    var collapsedGroups by remember { mutableStateOf<Set<ActivityCategory>>(emptySet()) }

    var banner by remember { mutableStateOf<SettingsBanner?>(null) }
    var backupErrorInfo by remember { mutableStateOf<BackupErrorInfo?>(null) }

    var isCheckingUpdates by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf<String?>(null) }
    var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var showWhatsNewDialog by remember { mutableStateOf(false) }

    fun showFeedback(message: String, isError: Boolean = false) {
        if (isError) {
            feedback.play(FeedbackEvent.ERROR, view)
        }
        banner = SettingsBanner(message, isError = isError)
        Toast.makeText(
            context,
            message,
            if (isError) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
        ).show()
    }

    fun showRestoreSuccess(summary: DiaryViewModel.RestoreSummary) {
        feedback.play(FeedbackEvent.SAVE_CHIME, view)
        val parts = mutableListOf(
            "${summary.insertedEntryCount} new entries",
            "${summary.activityCount} activities"
        )
        if (summary.restoredPhotoCount > 0) {
            parts.add("${summary.restoredPhotoCount} photos")
        }
        if (summary.restoredAudioCount > 0) {
            parts.add("${summary.restoredAudioCount} audio memos")
        }
        showFeedback("Restored ${parts.joinToString(", ")}!")
    }

    fun clearPendingEncryptedRestore() {
        val stale = pendingEncryptedRestoreFile
        pendingEncryptedRestoreFile = null
        encryptedRestoreError = null
        isUnlockingBackup = false
        if (stale != null) {
            runCatching { if (stale.exists()) stale.delete() }
        }
    }

    fun showDetailedError(title: String, prefix: String, error: Throwable) {
        feedback.play(FeedbackEvent.ERROR, view)
        banner = SettingsBanner(friendlyError(prefix, error), isError = true)
        backupErrorInfo = BackupErrorInfo(
            title = title,
            description = "$prefix. Exact error details:",
            detail = formatDetailedError(error)
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingEncryptedRestoreFile?.let { file ->
                runCatching { if (file.exists()) file.delete() }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                if (hasNotifPermission) {
                    showNotifPermissionHint = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            showNotifPermissionHint = false
            if (pendingEnableSmartReminder) {
                pendingEnableSmartReminder = false
                onSmartReminderEnabledChange(true)
                showFeedback("Smart reminder enabled for ${formatTime(smartReminderHour, smartReminderMinute)}!")
            } else {
                showFeedback("Notification permission granted!")
            }
        } else {
            pendingEnableSmartReminder = false
            showNotifPermissionHint = true
            showFeedback("Notification permission is required for daily reminders.", isError = true)
        }
    }

    fun writeBackupToDestination(uri: Uri, passphrase: String?) {
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val stream = runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                        ?: context.contentResolver.openOutputStream(uri)
                        ?: throw IOException("Unable to open destination file")
                    BackupManager.writeStreamIgnoringSyncFailure(stream) { out ->
                        onWriteBackupZip(out, passphrase)
                    }
                }
            }.onSuccess {
                onExternalBackupSaved()
                feedback.play(FeedbackEvent.SAVE_CHIME, view)
                val isDrive = uri.authority?.contains("docs", ignoreCase = true) == true
                val label = if (!passphrase.isNullOrEmpty()) "Encrypted backup (.ddbackup)" else "ZIP backup (with media)"
                showFeedback(
                    if (isDrive) "$label saved to Google Drive!"
                    else "$label exported successfully!"
                )
            }.onFailure { err ->
                if (err is CancellationException) throw err
                showDetailedError("Export Failed", "Could not export backup", err)
            }
        }
    }

    // SAF Unencrypted ZIP Backup Export
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val passphrase = pendingExportPassphrase
        pendingExportPassphrase = null
        if (uri != null) {
            writeBackupToDestination(uri, passphrase)
        }
    }

    // SAF Encrypted DDBACKUP Export
    val createEncryptedDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val passphrase = pendingExportPassphrase
        pendingExportPassphrase = null
        if (uri != null) {
            writeBackupToDestination(uri, passphrase)
        }
    }

    // SAF Restore (auto-detects v1.6+ encrypted .ddbackup, v1.5+ .zip, and legacy v1.1-v1.4 plain .json)
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: throw IOException("Unable to open selected backup file")
                    input.use { raw ->
                        val buffered = BufferedInputStream(raw, 16 * 1024)
                        val format = BackupCrypto.peekFormat(buffered)
                        if (format == BackupFileFormat.ENCRYPTED_DDBK1) {
                            val dir = BackupManager.getPendingRestoreDir(context)
                            val staged = File(dir, "pending_${UUID.randomUUID().toString().take(8)}.ddbackup")
                            FileOutputStream(staged).use { out ->
                                buffered.copyTo(out)
                                out.flush()
                            }
                            staged to null
                        } else {
                            val summary = onImportBackupStream(buffered, null).getOrThrow()
                            null to summary
                        }
                    }
                }
            }.onSuccess { (stagedEncrypted, summary) ->
                if (stagedEncrypted != null) {
                    clearPendingEncryptedRestore()
                    pendingEncryptedRestoreFile = stagedEncrypted
                } else if (summary != null) {
                    showRestoreSuccess(summary)
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                showDetailedError("Restore Failed", "Could not restore your backup", err)
            }
        }
    }

    // SAF CSV Export (ActivityResultContracts.CreateDocument)
    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val csv = onExportCsv()
                withContext(Dispatchers.IO) {
                    val stream = runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                        ?: context.contentResolver.openOutputStream(uri)
                        ?: throw IOException("Unable to open destination file")
                    BackupManager.writeStreamIgnoringSyncFailure(stream) { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    }
                }
            }.onSuccess {
                feedback.play(FeedbackEvent.SAVE_CHIME, view)
                showFeedback("CSV exported successfully!")
            }.onFailure { err ->
                if (err is CancellationException) throw err
                showDetailedError("CSV Export Failed", "Could not export CSV file", err)
            }
        }
    }

    // SAF Markdown Export (ActivityResultContracts.CreateDocument)
    val exportMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val selectedRange = pendingExportRange
        scope.launch {
            runCatching {
                val md = onExportMarkdown(selectedRange)
                withContext(Dispatchers.IO) {
                    val stream = runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                        ?: context.contentResolver.openOutputStream(uri)
                        ?: throw IOException("Unable to open destination file")
                    BackupManager.writeStreamIgnoringSyncFailure(stream) { out ->
                        out.write(md.toByteArray(Charsets.UTF_8))
                    }
                }
            }.onSuccess {
                feedback.play(FeedbackEvent.SAVE_CHIME, view)
                showFeedback("Markdown journal exported (${ExportRangeHelper.describe(selectedRange)})!")
            }.onFailure { err ->
                if (err is CancellationException) throw err
                showDetailedError("Markdown Export Failed", "Could not export Markdown file", err)
            }
        }
    }

    // SAF PDF Export (ActivityResultContracts.CreateDocument)
    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val selectedRange = pendingExportRange
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: throw IOException("Unable to open destination file")
                    BackupManager.writeStreamIgnoringSyncFailure(stream) { out ->
                        onWritePdf(out, selectedRange)
                    }
                }
            }.onSuccess {
                feedback.play(FeedbackEvent.SAVE_CHIME, view)
                showFeedback("PDF journal exported (${ExportRangeHelper.describe(selectedRange)})!")
            }.onFailure { err ->
                if (err is CancellationException) throw err
                showDetailedError("PDF Export Failed", "Could not export PDF report", err)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .statusBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("PREFERENCES", style = MaterialTheme.typography.labelMedium, color = accent)
            Text("Settings", style = MaterialTheme.typography.displaySmall, color = palette.textPrimary)
            AutoBackupStatusPill(status = backupStatus, compact = false)
        }

        AnimatedVisibility(visible = banner != null) {
            banner?.let { active ->
                val bColor = if (active.isError) Mood.AWFUL.readableColor(palette.isDark) else palette.statusGreen
                val bBg = if (active.isError) Mood.AWFUL.color.copy(alpha = 0.16f) else palette.statusGreenContainer
                Surface(
                    color = bBg,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, bColor.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (active.isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = bColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(active.message, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        }
                        IconButton(onClick = { banner = null }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = palette.textMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // 1. 3-Way Theme Switcher Card
        GlassCard(shape = RoundedCornerShape(28.dp), accentTint = accent) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(accent.copy(alpha = 0.20f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text("App Theme", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text("Saved automatically · smooth transitions", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppThemeStyle.entries.forEach { option ->
                    val selected = themeStyle == option
                    val (previewBg, previewAccent, icon) = when (option) {
                        AppThemeStyle.WARM_CREAM -> Triple(CreamBackground, CreamTerracotta, Icons.Rounded.LightMode)
                        AppThemeStyle.AMOLED_DARK -> Triple(AmoledBackground, MoodRadCoral, Icons.Rounded.DarkMode)
                        AppThemeStyle.MATERIAL_YOU -> Triple(palette.surfaceElevated, accent, Icons.Rounded.AutoAwesome)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) accent.copy(alpha = if (palette.isDark) 0.18f else 0.12f) else palette.glassChipFill)
                            .border(if (selected) 1.5.dp else 1.dp, if (selected) accent else palette.borderSubtle, RoundedCornerShape(18.dp))
                            .clickable { onThemeStyleChange(option) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(modifier = Modifier.size(38.dp).clip(CircleShape).background(previewBg).border(2.dp, previewAccent, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = null, tint = previewAccent, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(option.displayName, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold)
                            Text(option.subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        }
                        if (selected) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = accent, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            AnimatedVisibility(visible = themeStyle == AppThemeStyle.MATERIAL_YOU) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "WALLPAPER BRIGHTNESS" else "BRIGHTNESS (ANDROID 12+ NEEDED FOR DYNAMIC COLORS)",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted
                    )
                    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palette.glassChipFill).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = themeMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) accent else Color.Transparent)
                                    .clickable { onThemeModeChange(mode) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(mode.label, style = MaterialTheme.typography.labelLarge, color = if (selected) palette.onAccent else palette.textSecondary, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }

        // 1a. Home Screen Widgets & Widget Theme
        GlassCard(shape = RoundedCornerShape(26.dp)) {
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
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text("Home Screen Widgets", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        Text(
                            text = "4 privacy-safe Bento widgets · instant refresh",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        "WIDGET THEME"
                    } else {
                        "WIDGET THEME (ANDROID 12+ NEEDED FOR WALLPAPER COLORS)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted
                )
                WidgetThemeMode.entries.forEach { mode ->
                    val selected = widgetThemeMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) accent.copy(alpha = if (palette.isDark) 0.18f else 0.12f) else palette.glassChipFill)
                            .border(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) accent else palette.borderSubtle,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                feedback.play(FeedbackEvent.TAP, view)
                                onWidgetThemeModeChange(mode)
                                banner = SettingsBanner("Widget theme set to ${mode.label}")
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (mode == WidgetThemeMode.MATERIAL_YOU) Icons.Rounded.AutoAwesome else Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = if (selected) accent else palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            )
                            Text(
                                text = mode.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        if (selected) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.glassChipFill,
                border = BorderStroke(0.75.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Included widgets (add from your launcher):",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted
                    )
                    Text(
                        text = "• Quick Mood Bar (4×1) · Quick Capture Dock (4×1 / 2×1)\n• Streak & 7-Day Moods (4×1) · Month Mini-Calendar (2×2 / 4×2)",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    feedback.play(FeedbackEvent.TAP, view)
                    onRefreshWidget()
                    banner = SettingsBanner("All home screen widgets refreshed")
                },
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Sync, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Refresh All Widgets", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
            }
        }

        // 1b. Haptic Feedback & Procedural Sound Effects
        GlassCard(shape = RoundedCornerShape(26.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Vibration, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text("Feel & Sound", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text("Subtle tactile haptics and soft UI sounds", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    Icon(
                        Icons.Rounded.Vibration,
                        contentDescription = null,
                        tint = if (hapticsEnabled) accent else palette.textMuted,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text("Haptic Feedback", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text("Gentle motor ticks on moods, tags, and actions", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    }
                }
                Switch(
                    checked = hapticsEnabled,
                    onCheckedChange = { enabled ->
                        onHapticsChange(enabled)
                        if (enabled) {
                            feedback.previewHaptics(view)
                        }
                        banner = SettingsBanner(if (enabled) "Haptic feedback enabled" else "Haptic feedback off")
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = accent,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.glassChipFill
                    )
                )
            }

            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    Icon(
                        Icons.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = if (soundEffectsEnabled) accent else palette.textMuted,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text("Sound Effects", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text("Soft warm clicks & chimes · Mutes in Silent/Vibrate", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    }
                }
                Switch(
                    checked = soundEffectsEnabled,
                    onCheckedChange = { enabled ->
                        onSoundEffectsChange(enabled)
                        if (enabled) {
                            feedback.previewSound()
                        }
                        banner = SettingsBanner(if (enabled) "Sound effects enabled" else "Sound effects off")
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = accent,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.glassChipFill
                    )
                )
            }
        }

        // 2. App Lock: Biometric + 4-Digit PIN
        GlassCard(shape = RoundedCornerShape(26.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text("Privacy & App Lock", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text("Keep your journal private on launch", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                }
            }

            // Biometric toggle
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = if (biometricAvailable) accent else palette.textMuted, modifier = Modifier.size(22.dp))
                    Column {
                        Text("Biometric Unlock", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(
                            text = if (biometricAvailable) "Fingerprint or Face Unlock" else "No biometric hardware enrolled",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
                Switch(
                    checked = biometricEnabled && biometricAvailable,
                    enabled = biometricAvailable,
                    onCheckedChange = { enabled ->
                        onBiometricChange(enabled)
                        banner = SettingsBanner(if (enabled) "Biometric unlock enabled!" else "Biometric unlock disabled")
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = accent, uncheckedThumbColor = palette.textSecondary, uncheckedTrackColor = palette.glassChipFill)
                )
            }

            // PIN Lock toggle
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("4-Digit PIN Lock", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    Text(if (pinEnabled) "Protected with salted PBKDF2 PIN" else "Optional fallback passcode", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                }
                Switch(
                    checked = pinEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            showSetPinDialog = true
                        } else {
                            preferences.clearPin()
                            pinEnabled = false
                            onRefreshWidget()
                            banner = SettingsBanner("PIN lock disabled")
                        }
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = accent, uncheckedThumbColor = palette.textSecondary, uncheckedTrackColor = palette.glassChipFill)
                )
            }

            if (pinEnabled) {
                OutlinedButton(
                    onClick = { showSetPinDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Change PIN", color = palette.textPrimary) }
            }

            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

            // Screen Privacy (FLAG_SECURE) toggle
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = if (screenPrivacyEnabled) accent else palette.textMuted, modifier = Modifier.size(22.dp))
                    Column {
                        Text("Screen Privacy", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text("Blocks screenshots & hides Recent Apps preview", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    }
                }
                Switch(
                    checked = screenPrivacyEnabled,
                    onCheckedChange = { enabled ->
                        onScreenPrivacyChange(enabled)
                        banner = SettingsBanner(
                            if (enabled) "Screen privacy enabled (FLAG_SECURE on)"
                            else "Screen privacy disabled"
                        )
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = accent, uncheckedThumbColor = palette.textSecondary, uncheckedTrackColor = palette.glassChipFill)
                )
            }

            // 30-Day Recently Deleted Trash Bin row
            Surface(
                color = palette.glassChipFill,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.75.dp, palette.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenTrash)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Recently Deleted",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "30-day Trash Bin & media recovery",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (trashedCount > 0) {
                            Surface(
                                color = accent.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "$trashedCount",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open Recently Deleted",
                            tint = palette.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 3. Smart Daily Reminder (WorkManager) + Extra Custom Reminders
        GlassCard(shape = RoundedCornerShape(26.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text("Daily Reminders", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                        Text(
                            text = if (smartReminderEnabled) "Smart check-in at ${formatTime(smartReminderHour, smartReminderMinute)}" else "Gentle nudges if you haven't logged",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Primary: Smart Daily Reminder (WorkManager — skips silently if logged today)
            Surface(
                color = if (smartReminderEnabled) accent.copy(alpha = if (palette.isDark) 0.12f else 0.08f) else palette.glassChipFill,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (smartReminderEnabled) accent.copy(alpha = 0.45f) else palette.borderSubtle
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Smart Daily Reminder",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = accent.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "SMART",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Skips silently if today's entry is already logged · WorkManager",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Switch(
                            checked = smartReminderEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    pendingEnableSmartReminder = true
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onSmartReminderEnabledChange(enabled)
                                    showFeedback(
                                        if (enabled) "Smart reminder set for ${formatTime(smartReminderHour, smartReminderMinute)}"
                                        else "Smart daily reminder paused"
                                    )
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onAccent,
                                checkedTrackColor = accent,
                                uncheckedThumbColor = palette.textSecondary,
                                uncheckedTrackColor = palette.surfaceElevated
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        GlassPillSurface(
                            shape = RoundedCornerShape(14.dp),
                            accentTint = accent,
                            onClick = { showSmartTimePicker = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = "Change reminder time",
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = formatTime(smartReminderHour, smartReminderMinute),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "· Change",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent
                                )
                            }
                        }
                    }

                    if (showNotifPermissionHint && !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Notifications blocked in system settings.",
                                style = MaterialTheme.typography.labelMedium,
                                color = Mood.AWFUL.readableColor(palette.isDark),
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            TextButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                    runCatching { context.startActivity(intent) }
                                }
                            ) {
                                Text("Open Settings", color = accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.borderSubtle, thickness = 0.75.dp)

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "ADDITIONAL REMINDERS (${reminders.count { it.isEnabled }} active)",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted
                )
                GlassPillSurface(
                    accentTint = accent,
                    onClick = {
                        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            showAddReminderDialog = true
                        }
                    }
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add reminder", tint = accent, modifier = Modifier.size(16.dp))
                        Text("Add", style = MaterialTheme.typography.labelMedium, color = accent)
                    }
                }
            }

            if (reminders.isEmpty()) {
                Text("No extra reminders scheduled. Add morning or afternoon nudges if you like!", style = MaterialTheme.typography.bodyMedium, color = palette.textMuted)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    reminders.forEach { reminder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.glassChipFill)
                                .border(1.dp, palette.borderSubtle, RoundedCornerShape(16.dp))
                                .clickable { editingReminder = reminder }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(formatTime(reminder.hour, reminder.minute), style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, fontWeight = FontWeight.Bold)
                                Text(reminder.label, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = reminder.isEnabled,
                                    onCheckedChange = { enabled ->
                                        if (enabled && !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            onToggleReminder(reminder, enabled)
                                        }
                                    },
                                    colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = accent, uncheckedThumbColor = palette.textSecondary, uncheckedTrackColor = palette.surfaceElevated)
                                )
                                IconButton(onClick = { onDeleteReminder(reminder) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete reminder", tint = Mood.AWFUL.readableColor(palette.isDark), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Backup, Google Drive, PDF & CSV Export
        GlassCard(shape = RoundedCornerShape(28.dp), accentTint = palette.statusGreen) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Backup & Export", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text("Google Drive JSON, auto-backup, PDF & CSV", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                }
                Switch(
                    checked = backupStatus.autoBackupEnabled,
                    onCheckedChange = { enabled ->
                        onAutoBackupChange(enabled)
                        banner = SettingsBanner(if (enabled) "Auto-Backup enabled!" else "Auto-Backup paused")
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = palette.onStatusGreen, checkedTrackColor = palette.statusGreen, uncheckedThumbColor = palette.textSecondary, uncheckedTrackColor = palette.glassChipFill)
                )
            }

            backupStatus.lastBackupError?.let { err ->
                Text("Last auto-backup error: $err", style = MaterialTheme.typography.labelMedium, color = Mood.AWFUL.readableColor(palette.isDark))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            onRestoreLocalBackup()
                                .onSuccess { (entryCount, activityCount) ->
                                    feedback.play(FeedbackEvent.SAVE_CHIME, view)
                                    showFeedback(
                                        if (entryCount == 0) "Everything is already up to date!"
                                        else "Restored $entryCount entries & $activityCount activities!"
                                    )
                                }
                                .onFailure { err ->
                                    if (err is CancellationException) throw err
                                    showDetailedError("Restore Failed", "Could not restore local backup", err)
                                }
                        }
                    },
                    enabled = backupStatus.hasLocalBackupFile,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.statusGreen, contentColor = palette.onStatusGreen, disabledContainerColor = palette.glassChipFill, disabledContentColor = palette.textMuted),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore Local Snapshot", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        onRunBackupNow()
                        showFeedback("Refreshing local backup & queuing Google sync…")
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle)
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = "Back up now", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                }
            }

            // Primary: Save to Google Drive (plain .zip or AES-256-GCM .ddbackup) via FileProvider + Android Share Sheet
            Button(
                onClick = {
                    exportIsDriveShare = true
                    showExportPasswordDialog = true
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save to Google Drive", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            // Secondary: SAF Export (.zip or encrypted .ddbackup) & Restore (.ddbackup / .zip / legacy .json)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        exportIsDriveShare = false
                        showExportPasswordDialog = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export Backup", color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = {
                        runCatching {
                            openDocumentLauncher.launch(
                                arrayOf("application/zip", "application/json", "application/octet-stream", "*/*")
                            )
                        }.onFailure { err ->
                            showDetailedError("Restore Failed", "Could not open file picker", err)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore from Backup", color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Export Entries (PDF / Markdown by range) & CSV Export Row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { showExportEntriesDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                    modifier = Modifier.weight(1.25f)
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Export Entries", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = {
                        runCatching { exportCsvLauncher.launch("DailyDiary_export_${LocalDate.now()}.csv") }
                            .onFailure { err -> showDetailedError("CSV Export Failed", "Could not open file picker", err) }
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.weight(0.9f)
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Export CSV", color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Distinct from Restore from Backup: safe merge importer for other diary apps
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = accent.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showExternalImportDialog = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.MoveToInbox,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Import from Other Apps",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Daylio, Day One, Journey, Diarium, CSV/MD",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = "Open importer",
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // 5. Customizable Moods Manager
        GlassCard(shape = RoundedCornerShape(26.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Custom Moods", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text("Rename, recolor, add or archive moods", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                }
                GlassPillSurface(accentTint = accent, onClick = { showAddMoodDialog = true }) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add mood", tint = accent, modifier = Modifier.size(16.dp))
                        Text("Add", style = MaterialTheme.typography.labelMedium, color = accent)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                moods.forEach { moodEntity ->
                    val moodColor = Color(moodEntity.colorHex)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.glassChipFill)
                            .border(1.dp, if (moodEntity.isArchived) palette.borderSubtle else moodColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .clickable { editingMood = moodEntity }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(moodColor.copy(alpha = 0.22f)).border(1.5.dp, moodColor, CircleShape), contentAlignment = Alignment.Center) {
                                Icon(MoodIconCatalog.iconForKey(moodEntity.iconKey), contentDescription = null, tint = moodColor, modifier = Modifier.size(19.dp))
                            }
                            Column {
                                Text(
                                    text = if (moodEntity.isArchived) "${moodEntity.label} (Archived)" else moodEntity.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (moodEntity.isArchived) palette.textMuted else palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text("Score ${moodEntity.level}/5 ${if (moodEntity.cosmicTag.isNotBlank()) "· ${moodEntity.cosmicTag}" else ""}", style = MaterialTheme.typography.labelMedium, color = palette.textMuted, maxLines = 1)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (DefaultMoods.isModifiedDefault(moodEntity)) {
                                IconButton(
                                    onClick = {
                                        feedback.play(FeedbackEvent.TAP, view)
                                        onResetMood(moodEntity.key)
                                        val originalLabel = DefaultMoods.defaultForKey(moodEntity.key)?.label ?: moodEntity.label
                                        showFeedback("Restored \"$originalLabel\" to default")
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RestartAlt,
                                        contentDescription = "Reset mood to default",
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(onClick = { editingMood = moodEntity }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit mood", tint = palette.textSecondary, modifier = Modifier.size(17.dp))
                            }
                            IconButton(onClick = { onSetMoodArchived(moodEntity, !moodEntity.isArchived) }, modifier = Modifier.size(34.dp)) {
                                Icon(if (moodEntity.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, contentDescription = if (moodEntity.isArchived) "Unarchive" else "Archive", tint = palette.textSecondary, modifier = Modifier.size(17.dp))
                            }
                            if (!moodEntity.isDefault) {
                                IconButton(onClick = { onDeleteMood(moodEntity) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete mood", tint = Mood.AWFUL.readableColor(palette.isDark), modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    feedback.play(FeedbackEvent.TAP, view)
                    showResetAllMoodsDialog = true
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Reset All Moods to Default", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
            }
        }

        // 6. Grouped Activities Manager (Add / Edit / Archive / Delete)
        GlassCard(shape = RoundedCornerShape(26.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Activities & Groups", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text("Tap any chip to edit, archive, or delete", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                }
                GlassPillSurface(accentTint = accent, onClick = { showAddActivityDialog = true }) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add activity", tint = accent, modifier = Modifier.size(16.dp))
                        Text("Add", style = MaterialTheme.typography.labelMedium, color = accent)
                    }
                }
            }

            val visibleActivities = remember(activities, showArchivedActivities) {
                if (showArchivedActivities) activities else activities.filter { !it.isArchived }
            }
            val archivedCount = remember(activities) { activities.count { it.isArchived } }
            if (archivedCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Show archived ($archivedCount)", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                    Switch(
                        checked = showArchivedActivities,
                        onCheckedChange = { showArchivedActivities = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = accent, uncheckedThumbColor = palette.textSecondary, uncheckedTrackColor = palette.glassChipFill)
                    )
                }
            }

            ActivityCategory.entries.forEach { category ->
                val groupItems = visibleActivities.filter { it.categoryEnum == category }
                if (groupItems.isEmpty()) return@forEach
                val collapsed = category in collapsedGroups
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                collapsedGroups = if (collapsed) collapsedGroups - category else collapsedGroups + category
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${category.emoji} ${category.label.uppercase()} (${groupItems.size})", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                        Icon(if (collapsed) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                    }
                    AnimatedVisibility(visible = !collapsed) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            groupItems.forEach { act ->
                                GlassPillSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    onClick = { editingActivity = act }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = "${act.emoji} ${act.label}${if (act.isArchived) " (off)" else ""}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (act.isArchived) palette.textMuted else palette.textPrimary,
                                            maxLines = 1
                                        )
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit ${act.label}", tint = palette.textMuted, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. Updates & Report a Bug
        GlassCard(shape = RoundedCornerShape(26.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        feedback.play(FeedbackEvent.TAP, view)
                        showWhatsNewDialog = true
                    }
                    .padding(vertical = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("App Updates", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Tap for What's New",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                GlassPillSurface(accentTint = accent) {
                    Text(
                        text = "Notes",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    if (isCheckingUpdates) return@OutlinedButton
                    isCheckingUpdates = true
                    updateStatusText = "Checking…"
                    scope.launch {
                        try {
                            when (val result = UpdateChecker.checkForUpdates(BuildConfig.VERSION_NAME)) {
                                is UpdateCheckResult.UpdateAvailable -> {
                                    feedback.play(FeedbackEvent.SAVE_CHIME, view)
                                    updateStatusText = "Update available: v${result.info.versionName}"
                                    availableUpdate = result.info
                                }
                                is UpdateCheckResult.UpToDate -> {
                                    updateStatusText = "You're up to date!"
                                }
                                is UpdateCheckResult.Error -> {
                                    updateStatusText = null
                                    showFeedback(result.message, isError = true)
                                }
                            }
                        } catch (ce: CancellationException) {
                            updateStatusText = null
                            throw ce
                        } catch (e: Exception) {
                            updateStatusText = null
                            showFeedback(friendlyError("Update check failed", e), isError = true)
                        } finally {
                            isCheckingUpdates = false
                        }
                    }
                },
                enabled = !isCheckingUpdates,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isCheckingUpdates) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Checking…", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Check for Updates", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                }
            }

            AnimatedVisibility(visible = !isCheckingUpdates && updateStatusText != null) {
                updateStatusText?.let { status ->
                    Text(
                        text = status,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (status == "You're up to date!") palette.statusGreen else accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.size(2.dp))

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MoodRadCoral.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BugReport,
                        contentDescription = null,
                        tint = Mood.RAD.readableColor(palette.isDark),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Report a Bug", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text(
                        text = "Opens GitHub Issues with your app, Android & device info pre-filled",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    val issueUrl = BugReportHelper.buildIssueUrl(
                        versionName = BuildConfig.VERSION_NAME,
                        versionCode = BuildConfig.VERSION_CODE.toLong(),
                        androidVersion = Build.VERSION.RELEASE ?: "Unknown",
                        manufacturer = Build.MANUFACTURER ?: "",
                        model = Build.MODEL ?: ""
                    )
                    val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(issueUrl))
                    runCatching {
                        context.startActivity(browserIntent)
                    }.onFailure { err ->
                        showFeedback(friendlyError("Could not open browser", err), isError = true)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Report a Bug on GitHub", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
            }
        }

        // Reset Preferences Card (never touches App Lock, Custom Moods, Trash, or diary data)
        GlassCard(shape = RoundedCornerShape(26.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (palette.isDark) 0.2f else 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Reset Settings to Default", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    Text(
                        text = "Resets theme, reminders, haptics, sound effects, Screen Privacy, and auto-backup toggle only",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    feedback.play(FeedbackEvent.TAP, view)
                    showResetSettingsDialog = true
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Reset Settings to Default", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
            }
        }

        Text(
            text = "DailyDiary v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Glass UI · Auto-Backup",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textMuted,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    feedback.play(FeedbackEvent.TAP, view)
                    showWhatsNewDialog = true
                }
                .padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }

    if (showResetSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showResetSettingsDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Reset settings to default?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Theme, appearance mode, smart daily reminder toggle/time, haptics, sound effects, Screen Privacy, and auto-backup toggle will return to their defaults.\n\nApp Lock/PIN, Biometrics, Custom Moods, Trash, and all diary entries & media will stay completely untouched."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetSettingsDialog = false
                        onResetGeneralSettings()
                        feedback.play(FeedbackEvent.SAVE_CHIME, view)
                        showFeedback("Settings reset to default")
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = palette.onAccent
                    )
                ) {
                    Text("Reset Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetSettingsDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    if (showResetAllMoodsDialog) {
        AlertDialog(
            onDismissRequest = { showResetAllMoodsDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Reset all moods to default?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Restores the 5 built-in moods (Rad, Good, Meh, Bad, Awful) to their original names, colors, icons, and visibility.\n\nYour custom moods and all existing diary entries will not be deleted or changed."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetAllMoodsDialog = false
                        onResetAllDefaultMoods()
                        feedback.play(FeedbackEvent.SAVE_CHIME, view)
                        showFeedback("Built-in moods restored to default")
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = palette.onAccent
                    )
                ) {
                    Text("Reset Moods")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetAllMoodsDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    if (showAddMoodDialog) {
        MoodEditorDialog(existing = null, onDismiss = { showAddMoodDialog = false }, onSave = onSaveMood)
    }
    editingMood?.let { m ->
        MoodEditorDialog(existing = m, onDismiss = { editingMood = null }, onSave = onSaveMood)
    }

    if (showAddActivityDialog) {
        AddActivityDialog(onDismiss = { showAddActivityDialog = false }, onAdd = onAddActivity)
    }
    editingActivity?.let { act ->
        ActivityManageDialog(
            activity = act,
            onDismiss = { editingActivity = null },
            onSave = { updated -> onUpdateActivity(updated) },
            onToggleArchive = {
                onSetActivityArchived(act, !act.isArchived)
                editingActivity = null
            },
            onDelete = {
                onDeleteActivity(act)
                editingActivity = null
            }
        )
    }

    if (showSmartTimePicker) {
        SmartReminderTimePickerDialog(
            initialHour = smartReminderHour,
            initialMinute = smartReminderMinute,
            onDismiss = { showSmartTimePicker = false },
            onConfirm = { h, m ->
                onSmartReminderTimeChange(h, m)
                showSmartTimePicker = false
                showFeedback(
                    if (smartReminderEnabled) "Smart reminder rescheduled for ${formatTime(h, m)}"
                    else "Reminder time saved for ${formatTime(h, m)}"
                )
            }
        )
    }

    if (showAddReminderDialog) {
        ReminderEditorDialog(
            existing = null,
            onDismiss = { showAddReminderDialog = false },
            onSave = { label, h, m ->
                onAddReminder(label, h, m)
                banner = SettingsBanner("Reminder \"$label\" set for ${formatTime(h, m)}")
            }
        )
    }
    editingReminder?.let { rem ->
        ReminderEditorDialog(
            existing = rem,
            onDismiss = { editingReminder = null },
            onSave = { label, h, m ->
                onUpdateReminder(rem.copy(label = label, hour = h, minute = m))
                banner = SettingsBanner("Updated \"$label\" to ${formatTime(h, m)}")
            }
        )
    }

    if (showExportPasswordDialog) {
        BackupExportPasswordDialog(
            isDriveShare = exportIsDriveShare,
            onDismiss = { showExportPasswordDialog = false },
            onConfirm = { passphrase ->
                showExportPasswordDialog = false
                if (exportIsDriveShare) {
                    scope.launch {
                        runCatching {
                            val (uri, backupFileName) = onCreateBackupZipShareUri(passphrase)
                            val mime = if (!passphrase.isNullOrEmpty()) "application/octet-stream" else "application/zip"
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = mime
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, "DailyDiary Backup (${LocalDate.now()})")
                                putExtra(Intent.EXTRA_TITLE, backupFileName)
                                clipData = ClipData.newRawUri("DailyDiary Backup", uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            val chooser = Intent.createChooser(sendIntent, "Save $backupFileName to Google Drive").apply {
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(chooser)
                        }.onSuccess {
                            val desc = if (!passphrase.isNullOrEmpty()) "encrypted .ddbackup" else "ZIP backup"
                            showFeedback("Tap \"Drive\" in the Share Sheet and choose a folder to save your $desc.")
                        }.onFailure { err ->
                            if (err is CancellationException) throw err
                            showDetailedError("Export Failed", "Could not share backup to Google Drive", err)
                        }
                    }
                } else {
                    pendingExportPassphrase = passphrase
                    runCatching {
                        if (!passphrase.isNullOrEmpty()) {
                            createEncryptedDocumentLauncher.launch("DailyDiary_Backup_${LocalDate.now()}.ddbackup")
                        } else {
                            createDocumentLauncher.launch("DailyDiary_Backup_${LocalDate.now()}.zip")
                        }
                    }.onFailure { err ->
                        pendingExportPassphrase = null
                        showDetailedError("Export Failed", "Could not open file picker", err)
                    }
                }
            }
        )
    }

    pendingEncryptedRestoreFile?.let { encFile ->
        UnlockEncryptedBackupDialog(
            errorMessage = encryptedRestoreError,
            isUnlocking = isUnlockingBackup,
            onDismiss = { clearPendingEncryptedRestore() },
            onUnlock = { passphrase ->
                if (isUnlockingBackup) return@UnlockEncryptedBackupDialog
                isUnlockingBackup = true
                encryptedRestoreError = null
                scope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            encFile.inputStream().use { input ->
                                onImportBackupStream(input, passphrase).getOrThrow()
                            }
                        }
                    }.onSuccess { summary ->
                        clearPendingEncryptedRestore()
                        showRestoreSuccess(summary)
                    }.onFailure { err ->
                        if (err is CancellationException) throw err
                        isUnlockingBackup = false
                        if (err is WrongBackupPasswordException) {
                            feedback.play(FeedbackEvent.ERROR, view)
                            encryptedRestoreError = err.message ?: "Incorrect password — please try again."
                        } else {
                            clearPendingEncryptedRestore()
                            showDetailedError("Restore Failed", "Could not restore your encrypted backup", err)
                        }
                    }
                }
            }
        )
    }

    if (showExternalImportDialog) {
        ExternalImportDialog(
            onStageImport = onStageExternalImport,
            onCommitImport = onCommitExternalImport,
            onDismiss = { showExternalImportDialog = false },
            onCompleted = { summary ->
                val parts = mutableListOf("${summary.importedEntries} imported")
                if (summary.skippedDuplicates > 0) parts.add("${summary.skippedDuplicates} skipped")
                if (summary.attachedPhotos > 0) parts.add("${summary.attachedPhotos} photos")
                if (summary.attachedAudio > 0) parts.add("${summary.attachedAudio} audio")
                showFeedback("Imported from ${summary.source.label}: ${parts.joinToString(", ")}")
            }
        )
    }

    if (showExportEntriesDialog) {
        ExportEntriesDialog(
            entries = entries,
            onDismiss = { showExportEntriesDialog = false },
            onSaveFile = { format, range ->
                showExportEntriesDialog = false
                pendingExportRange = range
                val fileName = ExportRangeHelper.suggestedFilename(range, format)
                runCatching {
                    when (format) {
                        ExportFormat.PDF -> exportPdfLauncher.launch(fileName)
                        ExportFormat.MARKDOWN -> exportMarkdownLauncher.launch(fileName)
                    }
                }.onFailure { err ->
                    showDetailedError("Export Failed", "Could not open file picker", err)
                }
            },
            onShareFile = { format, range ->
                showExportEntriesDialog = false
                val fileName = ExportRangeHelper.suggestedFilename(range, format)
                val rangeLabel = ExportRangeHelper.describe(range)
                scope.launch {
                    runCatching {
                        val bytes = when (format) {
                            ExportFormat.PDF -> {
                                val buffer = ByteArrayOutputStream()
                                onWritePdf(buffer, range)
                                buffer.toByteArray()
                            }
                            ExportFormat.MARKDOWN -> {
                                onExportMarkdown(range).toByteArray(Charsets.UTF_8)
                            }
                        }
                        val uri = withContext(Dispatchers.IO) {
                            ExportManager.createShareableExportUri(context, fileName, bytes)
                        }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = format.mimeType
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, "DailyDiary ${format.label} ($rangeLabel)")
                            putExtra(Intent.EXTRA_TITLE, fileName)
                            clipData = ClipData.newRawUri(fileName, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        val chooser = Intent.createChooser(sendIntent, "Share $fileName").apply {
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(chooser)
                    }.onSuccess {
                        showFeedback("Sharing ${format.label} ($rangeLabel)…")
                    }.onFailure { err ->
                        if (err is CancellationException) throw err
                        showDetailedError("Share Export Failed", "Could not share ${format.label}", err)
                    }
                }
            }
        )
    }

    if (showSetPinDialog) {
        SetPinDialog(
            onDismiss = { showSetPinDialog = false },
            onSave = { newPin ->
                preferences.setPin(newPin)
                pinEnabled = true
                showSetPinDialog = false
                onRefreshWidget()
                banner = SettingsBanner("4-digit PIN lock enabled!")
            }
        )
    }

    backupErrorInfo?.let { errorInfo ->
        RestoreErrorDialog(
            title = errorInfo.title,
            description = errorInfo.description,
            detail = errorInfo.detail,
            onCopy = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("DailyDiary Error", errorInfo.detail))
                Toast.makeText(context, "Error copied to clipboard", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { backupErrorInfo = null }
        )
    }

    availableUpdate?.let { info ->
        UpdateAvailableDialog(
            info = info,
            onDismiss = { availableUpdate = null }
        )
    }

    if (showWhatsNewDialog) {
        WhatsNewDialog(
            versionName = BuildConfig.VERSION_NAME,
            rawNotes = ChangelogFormatter.CURRENT_VERSION_NOTES,
            onDismiss = { showWhatsNewDialog = false }
        )
    }
}

@Composable
private fun ActivityManageDialog(
    activity: ActivityEntity,
    onDismiss: () -> Unit,
    onSave: (ActivityEntity) -> Unit,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalDiaryPalette.current
    var showEditor by remember { mutableStateOf(false) }

    if (showEditor) {
        ActivityEditorDialog(
            existing = activity,
            onDismiss = onDismiss,
            onSave = { label, emoji, cat ->
                onSave(activity.copy(label = label, emoji = emoji, category = cat.name))
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text("${activity.emoji} ${activity.label}", fontWeight = FontWeight.Bold) },
        text = { Text("Group: ${activity.categoryEnum.label}\nChoose what you'd like to do with this activity.") },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onToggleArchive) {
                    Text(if (activity.isArchived) "Unarchive" else "Archive", color = palette.textPrimary)
                }
                Button(onClick = { showEditor = true }) { Text("Edit") }
            }
        },
        dismissButton = {
            Row {
                if (!activity.isDefault) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = Mood.AWFUL.readableColor(palette.isDark))
                    }
                }
                TextButton(onClick = onDismiss) { Text("Close", color = palette.textSecondary) }
            }
        }
    )
}

@Composable
private fun ReminderEditorDialog(
    existing: ReminderEntity?,
    onDismiss: () -> Unit,
    onSave: (label: String, hour: Int, minute: Int) -> Unit
) {
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    var label by remember(existing) { mutableStateOf(existing?.label ?: "Daily Check-in") }
    var hour by remember(existing) { mutableIntStateOf((existing?.hour ?: 21).coerceIn(0, 23)) }
    var minute by remember(existing) { mutableIntStateOf((existing?.minute ?: 0).coerceIn(0, 59)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        title = { Text(if (existing == null) "New Reminder" else "Edit Reminder", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { if (it.length <= 32) label = it },
                    label = { Text("Reminder label") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedContainerColor = palette.surfaceElevated,
                        unfocusedContainerColor = palette.surfaceElevated,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        TextButton(onClick = { hour = (hour + 1) % 24 }) { Text("▲", fontSize = 20.sp, color = accent) }
                        Text(String.format(Locale.getDefault(), "%02d", hour), style = MaterialTheme.typography.displaySmall, color = palette.textPrimary)
                        TextButton(onClick = { hour = (hour + 23) % 24 }) { Text("▼", fontSize = 20.sp, color = accent) }
                    }
                    Text(":", style = MaterialTheme.typography.displaySmall, color = palette.textMuted)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        TextButton(onClick = { minute = (minute + 5) % 60 }) { Text("▲", fontSize = 20.sp, color = accent) }
                        Text(String.format(Locale.getDefault(), "%02d", minute), style = MaterialTheme.typography.displaySmall, color = palette.textPrimary)
                        TextButton(onClick = { minute = (minute + 55) % 60 }) { Text("▼", fontSize = 20.sp, color = accent) }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(label.trim().ifEmpty { "Daily Check-in" }, hour, minute)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccent)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = palette.textSecondary) }
        }
    )
}

@Composable
private fun SetPinDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    val errorColor = Mood.AWFUL.readableColor(palette.isDark)
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val valid = pin.length == 4 && pin == confirm

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        title = { Text("Set 4-Digit PIN", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                    label = { Text("Enter 4 digits") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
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
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirm = it },
                    label = { Text("Confirm 4 digits") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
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
                if (confirm.length == 4 && pin != confirm) {
                    Text("PINs do not match", style = MaterialTheme.typography.labelMedium, color = errorColor)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(pin) },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccent)
            ) { Text("Enable PIN") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = palette.textSecondary) }
        }
    )
}

@Composable
private fun RestoreErrorDialog(
    title: String,
    description: String,
    detail: String,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    val errorColor = Mood.AWFUL.readableColor(palette.isDark)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = errorColor,
                    modifier = Modifier.size(24.dp)
                )
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Surface(
                    color = palette.glassChipFill,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Mood.AWFUL.color.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                ) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = palette.textPrimary,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onCopy,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = palette.onAccent
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Error", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = palette.textSecondary)
            }
        }
    )
}

private suspend fun readBackupTextSafely(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val reportedSize = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else -1L
            } else -1L
        } ?: -1L
    }.getOrDefault(-1L)

    if (reportedSize > MAX_RESTORE_BYTES) {
        throw IllegalArgumentException("Backup file is too large (max 10 MB).")
    }

    val rawText = resolver.openInputStream(uri)
        ?.bufferedReader(Charsets.UTF_8)
        ?.use { it.readText() }
        ?: throw FileNotFoundException("Unable to open the selected file.")

    val text = rawText.removePrefix("\uFEFF")
    if (text.length > MAX_RESTORE_BYTES) {
        throw IllegalArgumentException("Backup file is too large (max 10 MB).")
    }
    if (text.isBlank()) throw IllegalArgumentException("Selected backup file is empty.")
    text
}

private fun formatDetailedError(error: Throwable): String {
    val base = "${error.javaClass.name}: ${error.localizedMessage ?: error.message ?: "No error message"}"
    val cause = error.cause
    return if (cause != null && cause !== error) {
        "$base\nCaused by: ${cause.javaClass.name}: ${cause.localizedMessage ?: cause.message ?: "No error message"}"
    } else {
        base
    }
}

private fun friendlyError(prefix: String, error: Throwable): String {
    val detail = when (error) {
        is SecurityException -> "Permission denied for that file."
        is FileNotFoundException -> "Selected file could not be found."
        is OutOfMemoryError -> "File is too large to process."
        is IOException -> error.localizedMessage ?: "Storage read/write error."
        is IllegalArgumentException -> error.localizedMessage ?: "Invalid backup JSON."
        else -> error.localizedMessage ?: "Unexpected error."
    }
    return "$prefix: $detail"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartReminderTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour.coerceIn(0, 23),
        initialMinute = initialMinute.coerceIn(0, 59),
        is24Hour = false
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        title = { Text("Smart Reminder Time", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Only notifies you if today's entry hasn't been logged yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
                TimePicker(
                    state = timePickerState,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = palette.surfaceElevated,
                        clockDialSelectedContentColor = palette.onAccent,
                        clockDialUnselectedContentColor = palette.textPrimary,
                        selectorColor = accent,
                        containerColor = palette.surface,
                        periodSelectorBorderColor = palette.borderSubtle,
                        periodSelectorSelectedContainerColor = accent.copy(alpha = 0.22f),
                        periodSelectorUnselectedContainerColor = palette.surfaceElevated,
                        periodSelectorSelectedContentColor = accent,
                        periodSelectorUnselectedContentColor = palette.textSecondary,
                        timeSelectorSelectedContainerColor = accent.copy(alpha = 0.22f),
                        timeSelectorUnselectedContainerColor = palette.surfaceElevated,
                        timeSelectorSelectedContentColor = accent,
                        timeSelectorUnselectedContentColor = palette.textPrimary
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(timePickerState.hour, timePickerState.minute) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = palette.onAccent
                )
            ) {
                Text("Save Time", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportEntriesDialog(
    entries: List<DiaryEntry>,
    onDismiss: () -> Unit,
    onSaveFile: (ExportFormat, ExportDateRange) -> Unit,
    onShareFile: (ExportFormat, ExportDateRange) -> Unit
) {
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current

    var format by remember { mutableStateOf(ExportFormat.PDF) }
    var rangeKind by remember { mutableStateOf(ExportRangeKind.MONTH) }
    var selectedMonth by remember { mutableStateOf(YearMonth.now()) }
    var customStart by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var customEnd by remember { mutableStateOf(LocalDate.now()) }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()) }

    val activeRange = when (rangeKind) {
        ExportRangeKind.ALL -> ExportDateRange.All
        ExportRangeKind.MONTH -> ExportDateRange.Month(selectedMonth)
        ExportRangeKind.CUSTOM -> ExportDateRange.Custom(customStart, customEnd)
    }
    val rangeValid = ExportRangeHelper.isValid(activeRange)
    val matchedCount = remember(entries, activeRange) {
        ExportRangeHelper.filterEntries(entries, activeRange).size
    }
    val canExport = rangeValid && matchedCount > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileDownload,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
                Text("Export Entries", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("FORMAT", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.glassChipFill)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ExportFormat.entries.forEach { option ->
                        val selected = format == option
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) accent else Color.Transparent)
                                .clickable { format = option }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (option == ExportFormat.PDF) Icons.Rounded.PictureAsPdf else Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = if (selected) palette.onAccent else palette.textSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (option == ExportFormat.PDF) "PDF" else "Markdown",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) palette.onAccent else palette.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Text("DATE RANGE", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.glassChipFill)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ExportRangeKind.entries.forEach { kind ->
                        val selected = rangeKind == kind
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) accent else Color.Transparent)
                                .clickable { rangeKind = kind }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = kind.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) palette.onAccent else palette.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }

                when (rangeKind) {
                    ExportRangeKind.ALL -> {
                        Text(
                            text = "Includes all saved entries across your entire journal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    ExportRangeKind.MONTH -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.surfaceElevated)
                                .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(onClick = { selectedMonth = selectedMonth.minusMonths(1) }) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month", tint = accent)
                            }
                            Text(
                                text = selectedMonth.format(monthFormatter),
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { selectedMonth = selectedMonth.plusMonths(1) }) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month", tint = accent)
                            }
                        }
                    }
                    ExportRangeKind.CUSTOM -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.surfaceElevated)
                                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                    .clickable { pickingStartDate = true }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Text("FROM", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                Text(
                                    text = customStart.format(dateFormatter),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.surfaceElevated)
                                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                    .clickable { pickingEndDate = true }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Text("TO", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                Text(
                                    text = customEnd.format(dateFormatter),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                val summaryColor = when {
                    !rangeValid -> Mood.AWFUL.readableColor(palette.isDark)
                    matchedCount == 0 -> palette.textMuted
                    else -> palette.statusGreen
                }
                Text(
                    text = when {
                        !rangeValid -> "Start date must be on or before end date."
                        matchedCount == 0 -> "No entries match ${ExportRangeHelper.describe(activeRange)}."
                        matchedCount == 1 -> "1 entry ready to export (${format.extension.uppercase(Locale.ROOT)})."
                        else -> "$matchedCount entries ready to export (${format.extension.uppercase(Locale.ROOT)})."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = summaryColor,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onShareFile(format, activeRange) },
                        enabled = canExport,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Share", maxLines = 1)
                    }
                    Button(
                        onClick = { onSaveFile(format, activeRange) },
                        enabled = canExport,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = palette.onAccent,
                            disabledContainerColor = palette.glassChipFill,
                            disabledContentColor = palette.textMuted
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Save File", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = palette.textSecondary)
            }
        }
    )

    if (pickingStartDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = customStart.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickingStartDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { ms ->
                            customStart = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        pickingStartDate = false
                    }
                ) { Text("OK", color = accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartDate = false }) { Text("Cancel", color = palette.textSecondary) }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (pickingEndDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = customEnd.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickingEndDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { ms ->
                            customEnd = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        pickingEndDate = false
                    }
                ) { Text("OK", color = accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pickingEndDate = false }) { Text("Cancel", color = palette.textSecondary) }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun BackupExportPasswordDialog(
    isDriveShare: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (passphrase: String?) -> Unit
) {
    val palette = LocalDiaryPalette.current
    val accent = LocalAccentColor.current
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val hasPassword = password.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Text(
                text = if (isDriveShare) "Save Backup to Drive" else "Export Backup File",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Leave blank to export a standard .zip backup (with photos & voice memos), or enter a passphrase to encrypt it with AES-256-GCM as .ddbackup.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorText = null
                    },
                    label = { Text("Optional password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password",
                                tint = palette.textSecondary
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (hasPassword) {
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            errorText = null
                        },
                        label = { Text("Confirm password") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = palette.borderSubtle,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Keep this password safe — encrypted backups cannot be recovered without it.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
                errorText?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = Mood.AWFUL.readableColor(palette.isDark)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (password.isEmpty()) {
                        onConfirm(null)
                    } else if (password.length < 4) {
                        errorText = "Use at least 4 characters (or leave blank for unencrypted ZIP)."
                    } else if (password != confirmPassword) {
                        errorText = "Passwords do not match."
                    } else {
                        onConfirm(password)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccent)
            ) {
                Text(if (hasPassword) "Encrypt & Export" else "Export ZIP", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}

@Composable
private fun UnlockEncryptedBackupDialog(
    errorMessage: String?,
    isUnlocking: Boolean,
    onDismiss: () -> Unit,
    onUnlock: (String) -> Unit
) {
    val palette = LocalDiaryPalette.current
    val accent = LocalAccentColor.current
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isUnlocking) onDismiss() },
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text("Encrypted Backup", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter the password used to encrypt this DailyDiary backup (.ddbackup).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Backup password") },
                    singleLine = true,
                    enabled = !isUnlocking,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password",
                                tint = palette.textSecondary
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (isUnlocking) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                        Text("Decrypting & restoring…", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    }
                }
                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = Mood.AWFUL.readableColor(palette.isDark)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onUnlock(password) },
                enabled = password.isNotEmpty() && !isUnlocking,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccent)
            ) {
                Text("Unlock & Restore", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isUnlocking) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}

private fun formatTime(hour24: Int, minute: Int): String {
    val safeH = hour24.coerceIn(0, 23)
    val safeM = minute.coerceIn(0, 59)
    val amPm = if (safeH < 12) "AM" else "PM"
    val hour12 = when {
        safeH == 0 -> 12
        safeH > 12 -> safeH - 12
        else -> safeH
    }
    return String.format(Locale.getDefault(), "%d:%02d %s", hour12, safeM, amPm)
}
