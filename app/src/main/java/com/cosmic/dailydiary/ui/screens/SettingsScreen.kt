package com.cosmic.dailydiary.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentResolver
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.view.HapticFeedbackConstants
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cosmic.dailydiary.data.ActivityCategory
import com.cosmic.dailydiary.data.ActivityEntity
import com.cosmic.dailydiary.data.AppThemeStyle
import com.cosmic.dailydiary.data.BackupManager
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.PreferencesManager
import com.cosmic.dailydiary.data.ThemeMode
import com.cosmic.dailydiary.notifications.ReminderScheduler
import com.cosmic.dailydiary.ui.BackupStatus
import com.cosmic.dailydiary.ui.components.AddActivityDialog
import com.cosmic.dailydiary.ui.components.AutoBackupStatusPill
import com.cosmic.dailydiary.ui.components.GlassCard
import com.cosmic.dailydiary.ui.components.GlassPillSurface
import com.cosmic.dailydiary.ui.theme.AmoledBackground
import com.cosmic.dailydiary.ui.theme.CreamBackground
import com.cosmic.dailydiary.ui.theme.CreamTerracotta
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import com.cosmic.dailydiary.ui.theme.MoodRadCoral
import com.cosmic.dailydiary.ui.theme.readableColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.time.LocalDate
import java.util.Locale

private const val MAX_BACKUP_BYTES = 10 * 1024 * 1024 // 10 MB safety cap

private data class SettingsBanner(val message: String, val isError: Boolean = false)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: PreferencesManager,
    activities: List<ActivityEntity>,
    themeStyle: AppThemeStyle,
    themeMode: ThemeMode,
    backupStatus: BackupStatus,
    onThemeStyleChange: (AppThemeStyle) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAutoBackupChange: (Boolean) -> Unit,
    onRunBackupNow: () -> Unit,
    onRestoreLocalBackup: suspend () -> Result<Pair<Int, Int>>,
    onExternalBackupSaved: () -> Unit,
    onAddActivity: (String, String, ActivityCategory) -> Unit,
    onDeleteActivity: (ActivityEntity) -> Unit,
    onExportJson: suspend () -> String,
    onImportJson: suspend (String) -> Result<Pair<Int, Int>>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    val scrollState = rememberScrollState()

    var reminderEnabled by remember { mutableStateOf(preferences.reminderEnabled) }
    var reminderHour by remember { mutableIntStateOf(preferences.reminderHour) }
    var reminderMinute by remember { mutableIntStateOf(preferences.reminderMinute) }
    var showTimeDialog by remember { mutableStateOf(false) }

    var hasNotificationPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var pinEnabled by remember { mutableStateOf(preferences.pinEnabled && preferences.hasPin()) }
    var showSetPinDialog by remember { mutableStateOf(false) }

    var showAddActivityDialog by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<SettingsBanner?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) {
            reminderEnabled = true
            preferences.reminderEnabled = true
            ReminderScheduler.scheduleDaily(context, reminderHour, reminderMinute)
            statusBanner = SettingsBanner("Daily reminder scheduled for ${formatTime(reminderHour, reminderMinute)}")
        } else {
            reminderEnabled = false
            preferences.reminderEnabled = false
            statusBanner = SettingsBanner("Notification permission denied", isError = true)
        }
    }

    // SAF ACTION_CREATE_DOCUMENT — save directly to Google Drive or any folder
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data
        if (uri == null) {
            statusBanner = SettingsBanner("No destination file selected.", isError = true)
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            try {
                val json = onExportJson()
                withContext(Dispatchers.IO) {
                    val stream = try {
                        context.contentResolver.openOutputStream(uri, "wt")
                    } catch (_: FileNotFoundException) {
                        null
                    } ?: context.contentResolver.openOutputStream(uri)
                        ?: throw IOException("Unable to open destination file.")
                    stream.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }
                onExternalBackupSaved()
                val isDrive = uri.authority?.contains("docs", ignoreCase = true) == true
                statusBanner = SettingsBanner(
                    if (isDrive) {
                        "Backup saved to Google Drive!"
                    } else {
                        "Saved to chosen folder. Tip: tap ☰ → Drive or use Send to Drive."
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: SecurityException) {
                statusBanner = SettingsBanner("Backup failed: permission denied for chosen location.", isError = true)
            } catch (e: OutOfMemoryError) {
                statusBanner = SettingsBanner("Backup failed: not enough memory to export.", isError = true)
            } catch (e: IOException) {
                statusBanner = SettingsBanner("Backup failed: ${e.localizedMessage ?: "could not write file."}", isError = true)
            } catch (e: Exception) {
                statusBanner = SettingsBanner("Backup failed: ${e.localizedMessage ?: "unexpected error."}", isError = true)
            }
        }
    }

    // SAF ACTION_OPEN_DOCUMENT — pick JSON backup directly from Google Drive
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data
        if (uri == null) {
            statusBanner = SettingsBanner("No backup file selected.", isError = true)
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    readBackupTextSafely(context.contentResolver, uri)
                }
                if (text.isBlank()) {
                    statusBanner = SettingsBanner("Restore failed: selected file is empty.", isError = true)
                    return@launch
                }
                val (entryCount, activityCount) = onImportJson(text).getOrThrow()
                statusBanner = SettingsBanner(
                    if (entryCount == 0) {
                        "Everything is already up to date! ($activityCount activities synced)"
                    } else {
                        "Restored $entryCount new entries & synced $activityCount activities!"
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: SecurityException) {
                statusBanner = SettingsBanner("Restore failed: permission denied for selected file.", isError = true)
            } catch (_: FileNotFoundException) {
                statusBanner = SettingsBanner("Restore failed: selected file could not be found.", isError = true)
            } catch (_: OutOfMemoryError) {
                statusBanner = SettingsBanner("Restore failed: file is too large for available memory.", isError = true)
            } catch (e: IOException) {
                statusBanner = SettingsBanner("Restore failed: ${e.localizedMessage ?: "could not read file."}", isError = true)
            } catch (e: Exception) {
                statusBanner = SettingsBanner("Restore failed: ${e.localizedMessage ?: "invalid backup JSON."}", isError = true)
            }
        }
    }

    val customActivities = remember(activities) { activities.filter { !it.isDefault } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .statusBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "PREFERENCES",
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
            Text(
                text = "Settings",
                style = MaterialTheme.typography.displaySmall,
                color = palette.textPrimary
            )
            AutoBackupStatusPill(
                status = backupStatus,
                compact = false
            )
        }

        AnimatedVisibility(visible = statusBanner != null) {
            val banner = statusBanner
            val isError = banner?.isError == true
            val bannerAccent = if (isError) Mood.AWFUL.readableColor(palette.isDark) else palette.statusGreen
            val bannerBg = if (isError) {
                Mood.AWFUL.color.copy(alpha = if (palette.isDark) 0.16f else 0.10f)
            } else {
                palette.statusGreenContainer
            }
            Surface(
                color = bannerBg,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, bannerAccent.copy(alpha = 0.5f)),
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
                            imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = bannerAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = banner?.message.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary
                        )
                    }
                    IconButton(
                        onClick = { statusBanner = null },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Full 3-Way Theme Switcher Card
        GlassCard(shape = RoundedCornerShape(28.dp), accentTint = accent) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        "App Theme",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        "Saved automatically · smooth transitions",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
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
                            .background(
                                if (selected) accent.copy(alpha = if (palette.isDark) 0.18f else 0.12f)
                                else palette.glassChipFill
                            )
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) accent else palette.borderSubtle,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onThemeStyleChange(option)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(previewBg)
                                .border(2.dp, previewAccent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = previewAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            )
                            Text(
                                text = option.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = themeStyle == AppThemeStyle.MATERIAL_YOU) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            "WALLPAPER BRIGHTNESS"
                        } else {
                            "BRIGHTNESS (ANDROID 12+ NEEDED FOR DYNAMIC COLORS)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.glassChipFill)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = themeMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) accent else Color.Transparent)
                                    .clickable {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        onThemeModeChange(mode)
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) palette.onAccent else palette.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // Khatabook-style Auto Backup + Google Drive SAF Card
        GlassCard(shape = RoundedCornerShape(28.dp), accentTint = palette.statusGreen) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Google Drive & Auto-Backup",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Android Auto Backup for Room DB + silent local JSON backup on every save",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
                Switch(
                    checked = backupStatus.autoBackupEnabled,
                    onCheckedChange = { enabled ->
                        onAutoBackupChange(enabled)
                        statusBanner = SettingsBanner(
                            if (enabled) {
                                "Auto-Backup enabled & updating..."
                            } else {
                                "Auto-Backup paused"
                            }
                        )
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onStatusGreen,
                        checkedTrackColor = palette.statusGreen,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.glassChipFill
                    )
                )
            }

            if (!backupStatus.lastBackupError.isNullOrBlank()) {
                Text(
                    text = "Last auto-backup error: ${backupStatus.lastBackupError}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Mood.AWFUL.readableColor(palette.isDark)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            onRestoreLocalBackup()
                                .onSuccess { (entryCount, activityCount) ->
                                    statusBanner = SettingsBanner(
                                        if (entryCount == 0) {
                                            "Everything is already up to date!"
                                        } else {
                                            "Restored $entryCount entries & synced $activityCount activities!"
                                        }
                                    )
                                }
                                .onFailure {
                                    statusBanner = SettingsBanner(
                                        it.localizedMessage ?: "No local backup found yet",
                                        isError = true
                                    )
                                }
                        }
                    },
                    enabled = backupStatus.hasLocalBackupFile,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.statusGreen,
                        contentColor = palette.onStatusGreen,
                        disabledContainerColor = palette.glassChipFill,
                        disabledContentColor = palette.textMuted
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Restore Backup",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = {
                        onRunBackupNow()
                        statusBanner = SettingsBanner("Local backup refresh & Google sync queued!")
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = "Back up now",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Google Drive SAF (ACTION_CREATE_DOCUMENT) + direct ACTION_SEND (.json file)
            Button(
                onClick = {
                    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "application/json"
                        putExtra(Intent.EXTRA_TITLE, "DailyDiary_backup_${LocalDate.now()}.json")
                        putExtra(Intent.EXTRA_LOCAL_ONLY, false)
                        putExtra("android.content.extra.SHOW_ADVANCED", true)
                    }
                    try {
                        createDocumentLauncher.launch(intent)
                    } catch (_: ActivityNotFoundException) {
                        statusBanner = SettingsBanner(
                            "No file picker found. Use Send to Drive or Share Backup below.",
                            isError = true
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudUpload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Backup to Google Drive",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            try {
                                val json = onExportJson()
                                val uri = withContext(Dispatchers.IO) {
                                    BackupManager.createShareableBackupUri(context, json)
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, "DailyDiary Backup (${LocalDate.now()})")
                                    putExtra(Intent.EXTRA_TITLE, "DailyDiary_backup_${LocalDate.now()}.json")
                                    clipData = ClipData.newRawUri("DailyDiary Backup", uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                val driveIntent = Intent(sendIntent).apply {
                                    setPackage("com.google.android.apps.docs")
                                }
                                val openedDrive = if (driveIntent.resolveActivity(context.packageManager) != null) {
                                    try {
                                        context.startActivity(driveIntent)
                                        true
                                    } catch (_: ActivityNotFoundException) {
                                        false
                                    }
                                } else {
                                    false
                                }
                                if (!openedDrive) {
                                    val chooser = Intent.createChooser(sendIntent, "Save DailyDiary JSON to Drive")
                                    chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    context.startActivity(chooser)
                                }
                                // Do not call onExternalBackupSaved() here: ACTION_SEND only opens the
                                // target app and does not confirm whether the user actually completed upload.
                                statusBanner = SettingsBanner(
                                    "Choose My Drive & tap Save to finish uploading your backup."
                                )
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: ActivityNotFoundException) {
                                statusBanner = SettingsBanner(
                                    "No app available to upload or share backups.",
                                    isError = true
                                )
                            } catch (e: OutOfMemoryError) {
                                statusBanner = SettingsBanner(
                                    "Could not prepare backup: not enough memory.",
                                    isError = true
                                )
                            } catch (e: Exception) {
                                statusBanner = SettingsBanner(
                                    "Could not open Google Drive: ${e.localizedMessage ?: "unexpected error."}",
                                    isError = true
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudUpload,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Send to Drive",
                        color = palette.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            try {
                                val json = onExportJson()
                                val uri = withContext(Dispatchers.IO) {
                                    BackupManager.createShareableBackupUri(context, json)
                                }
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, "DailyDiary Backup (${LocalDate.now()})")
                                    putExtra(Intent.EXTRA_TITLE, "DailyDiary_backup_${LocalDate.now()}.json")
                                    clipData = ClipData.newRawUri("DailyDiary Backup", uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                val chooser = Intent.createChooser(shareIntent, "Share DailyDiary Backup (.json)")
                                chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                context.startActivity(chooser)
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: ActivityNotFoundException) {
                                statusBanner = SettingsBanner(
                                    "No app available to share backups.",
                                    isError = true
                                )
                            } catch (e: OutOfMemoryError) {
                                statusBanner = SettingsBanner(
                                    "Could not prepare backup: not enough memory.",
                                    isError = true
                                )
                            } catch (e: Exception) {
                                statusBanner = SettingsBanner(
                                    "Share failed: ${e.localizedMessage ?: "unexpected error."}",
                                    isError = true
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Share Backup",
                        color = palette.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                        putExtra(
                            Intent.EXTRA_MIME_TYPES,
                            arrayOf("application/json", "text/plain", "application/octet-stream")
                        )
                        putExtra(Intent.EXTRA_LOCAL_ONLY, false)
                        putExtra("android.content.extra.SHOW_ADVANCED", true)
                    }
                    try {
                        openDocumentLauncher.launch(intent)
                    } catch (_: ActivityNotFoundException) {
                        statusBanner = SettingsBanner(
                            "No file picker found to open backups.",
                            isError = true
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restore,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Restore from Google Drive",
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "Tip: In the file picker tap ☰ → Drive, or use Send to Drive / Share Backup to upload the .json file straight into Google Drive.",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted
            )
        }

        // Daily Reminder Card
        GlassCard {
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
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            "Daily Reminder",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = when {
                                !reminderEnabled -> "Off"
                                !hasNotificationPermission -> "Notification permission off in system settings"
                                else -> "Every day at ${formatTime(reminderHour, reminderMinute)}"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (reminderEnabled && !hasNotificationPermission) {
                                Mood.AWFUL.readableColor(palette.isDark)
                            } else {
                                palette.textSecondary
                            }
                        )
                    }
                }
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                            if (needsPermission) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                hasNotificationPermission = true
                                reminderEnabled = true
                                preferences.reminderEnabled = true
                                ReminderScheduler.scheduleDaily(context, reminderHour, reminderMinute)
                                statusBanner = SettingsBanner(
                                    "Reminder set for ${formatTime(reminderHour, reminderMinute)}"
                                )
                            }
                        } else {
                            reminderEnabled = false
                            preferences.reminderEnabled = false
                            ReminderScheduler.cancel(context)
                            statusBanner = SettingsBanner("Daily reminder turned off")
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = accent,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.glassChipFill
                    )
                )
            }

            if (reminderEnabled) {
                OutlinedButton(
                    onClick = { showTimeDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Change Time (${formatTime(reminderHour, reminderMinute)})",
                        color = palette.textPrimary
                    )
                }
            }
        }

        // PIN Lock Card
        GlassCard {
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
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            "4-Digit PIN Lock",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (pinEnabled) "Protected with hashed PIN" else "Optional privacy lock",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
                Switch(
                    checked = pinEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            showSetPinDialog = true
                        } else {
                            preferences.clearPin()
                            pinEnabled = false
                            statusBanner = SettingsBanner("PIN lock disabled")
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = accent,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.glassChipFill
                    )
                )
            }

            if (pinEnabled) {
                OutlinedButton(
                    onClick = { showSetPinDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Change PIN", color = palette.textPrimary)
                }
            }
        }

        // Custom Activities Manager Card
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Custom Activities",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                GlassPillSurface(
                    accentTint = accent,
                    onClick = { showAddActivityDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (customActivities.isEmpty()) {
                Text(
                    text = "No custom activities yet. Add your own emojis and groups!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    customActivities.forEach { act ->
                        GlassPillSurface(shape = RoundedCornerShape(14.dp)) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${act.emoji} ${act.label}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { onDeleteActivity(act) }
                                        .padding(4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Delete ${act.label}",
                                        tint = Mood.AWFUL.readableColor(palette.isDark),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "DailyDiary v1.1.2 · Glass UI · Auto-Backup",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textMuted,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(vertical = 8.dp)
        )
    }

    if (showAddActivityDialog) {
        AddActivityDialog(
            onDismiss = { showAddActivityDialog = false },
            onAdd = onAddActivity
        )
    }

    if (showTimeDialog) {
        ReminderTimeDialog(
            initialHour = reminderHour.coerceIn(0, 23),
            initialMinute = reminderMinute.coerceIn(0, 59),
            onDismiss = { showTimeDialog = false },
            onConfirm = { h, m ->
                reminderHour = h
                reminderMinute = m
                preferences.reminderHour = h
                preferences.reminderMinute = m
                ReminderScheduler.scheduleDaily(context, h, m)
                showTimeDialog = false
                statusBanner = SettingsBanner("Reminder updated to ${formatTime(h, m)}")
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
                statusBanner = SettingsBanner("4-digit PIN lock enabled!")
            }
        )
    }
}

private fun readBackupTextSafely(contentResolver: ContentResolver, uri: Uri): String {
    // Best-effort metadata size check before opening the stream
    runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    val size = cursor.getLong(sizeIndex)
                    if (size > MAX_BACKUP_BYTES) {
                        throw IOException("Backup file is too large (max 10 MB).")
                    }
                }
            }
        }
    }.onFailure { if (it is IOException) throw it }

    val input = contentResolver.openInputStream(uri)
        ?: throw FileNotFoundException("Unable to open selected file.")

    return input.use { stream ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read <= 0) break
            total += read
            if (total > MAX_BACKUP_BYTES) {
                throw IOException("Backup file is too large (max 10 MB).")
            }
            output.write(buffer, 0, read)
        }
        output.toString(Charsets.UTF_8.name())
    }
}

@Composable
private fun ReminderTimeDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    var hour by remember { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var minute by remember { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text("Reminder Time", style = MaterialTheme.typography.titleLarge) },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TextButton(onClick = { hour = (hour + 1) % 24 }) { Text("▲", fontSize = 20.sp, color = accent) }
                    Text(
                        text = String.format(Locale.getDefault(), "%02d", hour),
                        style = MaterialTheme.typography.displaySmall,
                        color = palette.textPrimary
                    )
                    TextButton(onClick = { hour = (hour + 23) % 24 }) { Text("▼", fontSize = 20.sp, color = accent) }
                }
                Text(":", style = MaterialTheme.typography.displaySmall, color = palette.textMuted)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TextButton(onClick = { minute = (minute + 15) % 60 }) { Text("▲", fontSize = 20.sp, color = accent) }
                    Text(
                        text = String.format(Locale.getDefault(), "%02d", minute),
                        style = MaterialTheme.typography.displaySmall,
                        color = palette.textPrimary
                    )
                    TextButton(onClick = { minute = (minute + 45) % 60 }) { Text("▼", fontSize = 20.sp, color = accent) }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(hour, minute) },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccent)
            ) {
                Text("Save Time")
            }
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
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val valid = pin.length == 4 && pin == confirm

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text("Set 4-Digit PIN", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                    label = { Text("Enter 4 digits") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Next
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedLabelColor = accent,
                        unfocusedLabelColor = palette.textSecondary,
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
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedLabelColor = accent,
                        unfocusedLabelColor = palette.textSecondary,
                        cursorColor = accent,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (confirm.length == 4 && pin != confirm) {
                    Text(
                        text = "PINs do not match",
                        style = MaterialTheme.typography.labelMedium,
                        color = Mood.AWFUL.readableColor(palette.isDark)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(pin) },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccent)
            ) {
                Text("Enable PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = palette.textSecondary) }
        }
    )
}

private fun formatTime(hour24: Int, minute: Int): String {
    val amPm = if (hour24 < 12) "AM" else "PM"
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return String.format(Locale.getDefault(), "%d:%02d %s", hour12, minute, amPm)
}
