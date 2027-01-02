package com.cosmic.dailydiary.ui.components

import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cosmic.dailydiary.BuildConfig
import com.cosmic.dailydiary.data.ChangelogBlock
import com.cosmic.dailydiary.data.ChangelogFormatter
import com.cosmic.dailydiary.data.UpdateChecker
import com.cosmic.dailydiary.data.UpdateInfo
import com.cosmic.dailydiary.ui.feedback.FeedbackEvent
import com.cosmic.dailydiary.ui.feedback.LocalFeedbackManager
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

private sealed interface UpdateDialogState {
    data object Idle : UpdateDialogState
    data class Downloading(
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = -1L
    ) : UpdateDialogState

    data class NeedsInstallPermission(val apkFile: File) : UpdateDialogState
    data class Error(val message: String) : UpdateDialogState
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdateAvailableDialog(
    info: UpdateInfo,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val feedback = LocalFeedbackManager.current
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    val coroutineScope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var state by remember(info.apkDownloadUrl) { mutableStateOf<UpdateDialogState>(UpdateDialogState.Idle) }
    var downloadJob by remember(info.apkDownloadUrl) { mutableStateOf<Job?>(null) }

    DisposableEffect(mainHandler) {
        onDispose {
            downloadJob?.cancel()
            downloadJob = null
            mainHandler.removeCallbacksAndMessages(null)
        }
    }

    fun launchInstaller(apkFile: File) {
        runCatching {
            context.startActivity(UpdateChecker.createInstallIntent(context, apkFile))
        }.onSuccess {
            onDismiss()
        }.onFailure { err ->
            val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                ?: err.message?.takeIf { it.isNotBlank() }
                ?: err.javaClass.simpleName
            feedback.play(FeedbackEvent.ERROR, view)
            state = UpdateDialogState.Error("Could not launch installer: $msg")
        }
    }

    fun handleDownloadedApk(apkFile: File) {
        val canInstall = runCatching { context.packageManager.canRequestPackageInstalls() }
            .getOrDefault(false)
        if (canInstall) {
            launchInstaller(apkFile)
        } else {
            state = UpdateDialogState.NeedsInstallPermission(apkFile)
        }
    }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val currentState = state
        if (currentState is UpdateDialogState.NeedsInstallPermission) {
            val canInstallNow = runCatching { context.packageManager.canRequestPackageInstalls() }
                .getOrDefault(false)
            if (canInstallNow) {
                launchInstaller(currentState.apkFile)
            }
        }
    }

    fun openInBrowser() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(info.apkDownloadUrl))
        runCatching {
            context.startActivity(intent)
        }.onSuccess {
            onDismiss()
        }.onFailure { err ->
            Toast.makeText(
                context,
                "Could not open download link: ${err.localizedMessage ?: err.javaClass.simpleName}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun cancelDownload() {
        val activeJob = downloadJob
        downloadJob = null
        activeJob?.cancel()
        mainHandler.removeCallbacksAndMessages(null)
        state = UpdateDialogState.Idle
    }

    fun startDownload() {
        feedback.play(FeedbackEvent.TAP, view)
        downloadJob?.cancel()
        mainHandler.removeCallbacksAndMessages(null)
        state = UpdateDialogState.Downloading(downloadedBytes = 0L, totalBytes = -1L)

        val lastPostMs = AtomicLong(0L)
        lateinit var newJob: Job
        newJob = coroutineScope.launch(start = CoroutineStart.LAZY) {
            val result = try {
                UpdateChecker.downloadApk(
                    context = context.applicationContext,
                    apkUrl = info.apkDownloadUrl,
                    onProgress = { downloaded, total ->
                        if (newJob.isActive) {
                            val now = SystemClock.elapsedRealtime()
                            val prev = lastPostMs.get()
                            val isFinal = total > 0L && downloaded >= total
                            if (prev == 0L || isFinal || now - prev >= 60L) {
                                if (lastPostMs.compareAndSet(prev, now)) {
                                    mainHandler.post {
                                        if (downloadJob === newJob && state is UpdateDialogState.Downloading) {
                                            state = UpdateDialogState.Downloading(
                                                downloadedBytes = downloaded,
                                                totalBytes = total
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            }

            if (downloadJob !== newJob) return@launch
            downloadJob = null

            result.onSuccess { apkFile ->
                feedback.play(FeedbackEvent.SAVE_CHIME, view)
                handleDownloadedApk(apkFile)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: err.message?.takeIf { it.isNotBlank() }
                    ?: err.javaClass.simpleName
                feedback.play(FeedbackEvent.ERROR, view)
                state = UpdateDialogState.Error(msg)
            }
        }
        downloadJob = newJob
        newJob.start()
    }

    val isDownloading = state is UpdateDialogState.Downloading
    val errorColor = if (palette.isDark) Color(0xFFFF7B9B) else Color(0xFFBE214B)
    val errorContainer = Color(0xFFEF476F).copy(alpha = if (palette.isDark) 0.16f else 0.11f)
    val dialogAccent = if (state is UpdateDialogState.Error) errorColor else accent
    val dialogShape = RoundedCornerShape(28.dp)
    val apkSizeLabel = remember(info.apkSizeBytes) { UpdateChecker.formatApkSize(info.apkSizeBytes) }
    val publishedLabel = remember(info.publishedAt) { UpdateChecker.formatPublishedDate(info.publishedAt) }

    val bgBrush = remember(palette) {
        Brush.verticalGradient(
            colors = listOf(
                palette.surfaceElevated.copy(alpha = if (palette.isDark) 0.94f else 0.98f),
                palette.surface.copy(alpha = if (palette.isDark) 0.92f else 0.96f)
            )
        )
    }
    val borderBrush = remember(palette, dialogAccent) {
        Brush.linearGradient(
            colors = listOf(
                palette.glassBorderTop,
                dialogAccent.copy(alpha = if (palette.isDark) 0.36f else 0.28f),
                palette.glassBorderBottom
            )
        )
    }

    val headerIcon = when (state) {
        is UpdateDialogState.Idle -> Icons.Rounded.SystemUpdate
        is UpdateDialogState.Downloading -> Icons.Rounded.Download
        is UpdateDialogState.NeedsInstallPermission -> Icons.Rounded.Security
        is UpdateDialogState.Error -> Icons.Rounded.ErrorOutline
    }
    val headerTitle = when (state) {
        is UpdateDialogState.Idle -> "Update Available"
        is UpdateDialogState.Downloading -> "Downloading Update"
        is UpdateDialogState.NeedsInstallPermission -> "Install Permission Needed"
        is UpdateDialogState.Error -> "Update Failed"
    }

    Dialog(
        onDismissRequest = {
            if (!isDownloading) {
                onDismiss()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !isDownloading,
            dismissOnClickOutside = !isDownloading
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(dialogShape)
                .background(bgBrush)
                .border(1.dp, borderBrush, dialogShape),
            color = Color.Transparent,
            shape = dialogShape,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(dialogAccent.copy(alpha = 0.20f))
                            .border(1.dp, dialogAccent.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = headerIcon,
                            contentDescription = null,
                            tint = dialogAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} → v${info.versionName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Bento metadata pills (size & published date)
                if (apkSizeLabel.isNotEmpty() || publishedLabel.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (apkSizeLabel.isNotEmpty()) {
                            GlassPillSurface(accentTint = accent) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = apkSizeLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        if (publishedLabel.isNotEmpty()) {
                            GlassPillSurface {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarToday,
                                        contentDescription = null,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = publishedLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                when (val current = state) {
                    is UpdateDialogState.Idle -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "WHAT'S NEW",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                color = palette.glassChipFill,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                            ) {
                                ChangelogContent(
                                    rawMarkdown = info.releaseNotes,
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(14.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    feedback.play(FeedbackEvent.TAP, view)
                                    onDismiss()
                                }
                            ) {
                                Text("Later", color = palette.textSecondary)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { startDownload() },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = palette.onAccent
                                )
                            ) {
                                Text("Update Now", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    is UpdateDialogState.Downloading -> {
                        val hasTotal = current.totalBytes > 0L
                        val fraction = if (hasTotal) {
                            (current.downloadedBytes.coerceAtLeast(0L).toFloat() / current.totalBytes.toFloat())
                                .coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val percentText = if (hasTotal) {
                            val pct = ((current.downloadedBytes.coerceAtLeast(0L).toDouble() / current.totalBytes.toDouble()) * 100.0)
                                .toInt()
                                .coerceIn(0, 100)
                            "$pct%"
                        } else {
                            "Downloading…"
                        }
                        val sizeText = if (hasTotal) {
                            "${formatBytesAsMb(current.downloadedBytes)} / ${formatBytesAsMb(current.totalBytes)}"
                        } else {
                            formatBytesAsMb(current.downloadedBytes)
                        }

                        Surface(
                            color = palette.glassChipFill,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (hasTotal) {
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = accent,
                                        trackColor = palette.borderSubtle,
                                        strokeCap = StrokeCap.Round
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = accent,
                                        trackColor = palette.borderSubtle,
                                        strokeCap = StrokeCap.Round
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = sizeText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = percentText,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (hasTotal) accent else palette.textMuted,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Text(
                                    text = "Please keep DailyDiary open while the update downloads.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textMuted
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { cancelDownload() }) {
                                Text("Cancel", color = palette.textSecondary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    is UpdateDialogState.NeedsInstallPermission -> {
                        Surface(
                            color = palette.glassChipFill,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "The update is downloaded and ready. Android requires permission to \"Install unknown apps\" for DailyDiary before installing this APK. Enable it in Settings, then return here to install automatically.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    runCatching {
                                        unknownSourcesLauncher.launch(
                                            UpdateChecker.createUnknownSourcesIntent(context)
                                        )
                                    }.onFailure { err ->
                                        val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                                            ?: err.message?.takeIf { it.isNotBlank() }
                                            ?: err.javaClass.simpleName
                                        state = UpdateDialogState.Error(
                                            "Could not open install permission settings: $msg"
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = palette.onAccent
                                )
                            ) {
                                Text("Allow & Install", fontWeight = FontWeight.Bold)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { openInBrowser() }) {
                                    Text("Download in Browser", color = palette.textSecondary)
                                }
                                TextButton(onClick = onDismiss) {
                                    Text("Cancel", color = palette.textMuted)
                                }
                            }
                        }
                    }

                    is UpdateDialogState.Error -> {
                        Surface(
                            color = errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, errorColor.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                        ) {
                            Text(
                                text = current.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { startDownload() },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = palette.onAccent
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry", fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = { openInBrowser() },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, palette.borderSubtle)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInBrowser,
                                    contentDescription = null,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Download in Browser",
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = onDismiss) {
                                    Text("Close", color = palette.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatBytesAsMb(bytes: Long): String {
    val mb = bytes.coerceAtLeast(0L) / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}

@Composable
fun UpdateVersionBadge(
    label: String,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    GlassPillSurface(accentTint = accent, modifier = modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ChangelogContent(
    rawMarkdown: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalDiaryPalette.current
    val accent = LocalAccentColor.current
    val blocks = remember(rawMarkdown) { ChangelogFormatter.parseBlocks(rawMarkdown) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEachIndexed { index, block ->
            when (block) {
                is ChangelogBlock.Heading -> {
                    if (index > 0) Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = block.text,
                        style = if (block.level <= 2) {
                            MaterialTheme.typography.titleSmall
                        } else {
                            MaterialTheme.typography.labelLarge
                        },
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
                is ChangelogBlock.Bullet -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Text(
                            text = buildBoldAnnotatedString(block.text),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is ChangelogBlock.Paragraph -> {
                    Text(
                        text = buildBoldAnnotatedString(block.text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

private fun buildBoldAnnotatedString(text: String): AnnotatedString = buildAnnotatedString {
    ChangelogFormatter.parseBoldSpans(text).forEach { span ->
        if (span.isBold) {
            pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
            append(span.text)
            pop()
        } else {
            append(span.text)
        }
    }
}

@Composable
fun WhatsNewDialog(
    versionName: String,
    rawNotes: String,
    onDismiss: () -> Unit
) {
    val view = LocalView.current
    val feedback = LocalFeedbackManager.current
    val palette = LocalDiaryPalette.current
    val accent = LocalAccentColor.current
    val dialogShape = RoundedCornerShape(28.dp)

    val bgBrush = remember(palette) {
        Brush.verticalGradient(
            colors = listOf(
                palette.surfaceElevated.copy(alpha = if (palette.isDark) 0.94f else 0.98f),
                palette.surface.copy(alpha = if (palette.isDark) 0.92f else 0.96f)
            )
        )
    }
    val borderBrush = remember(palette, accent) {
        Brush.linearGradient(
            colors = listOf(
                palette.glassBorderTop,
                accent.copy(alpha = if (palette.isDark) 0.36f else 0.28f),
                palette.glassBorderBottom
            )
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(dialogShape)
                .background(bgBrush)
                .border(1.dp, borderBrush, dialogShape),
            color = Color.Transparent,
            shape = dialogShape,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.20f))
                            .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "What's New",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "DailyDiary v$versionName",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    color = palette.glassChipFill,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                ) {
                    ChangelogContent(
                        rawMarkdown = rawNotes,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    )
                }

                Button(
                    onClick = {
                        feedback.play(FeedbackEvent.TAP, view)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Got it", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
