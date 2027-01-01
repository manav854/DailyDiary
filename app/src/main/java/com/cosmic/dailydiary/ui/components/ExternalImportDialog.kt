package com.cosmic.dailydiary.ui.components

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoveToInbox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cosmic.dailydiary.data.ExternalImportProgress
import com.cosmic.dailydiary.data.ExternalImportSource
import com.cosmic.dailydiary.data.ExternalImportSummary
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.StagedExternalImport
import com.cosmic.dailydiary.ui.feedback.FeedbackEvent
import com.cosmic.dailydiary.ui.feedback.LocalFeedbackManager
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import com.cosmic.dailydiary.ui.theme.readableColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private sealed interface ImportStep {
    data object PickSource : ImportStep
    data object Inspecting : ImportStep
    data class Preview(val staged: StagedExternalImport) : ImportStep
    data class Importing(val staged: StagedExternalImport, val progress: ExternalImportProgress) : ImportStep
    data class Done(val summary: ExternalImportSummary) : ImportStep
}

@Composable
fun ExternalImportDialog(
    onStageImport: suspend (InputStream, String, ExternalImportSource) -> Result<StagedExternalImport>,
    onCommitImport: suspend (StagedExternalImport, Boolean, (ExternalImportProgress) -> Unit) -> Result<ExternalImportSummary>,
    onDismiss: () -> Unit,
    onCompleted: (ExternalImportSummary) -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val feedback = LocalFeedbackManager.current
    val scope = rememberCoroutineScope()
    val palette = LocalDiaryPalette.current
    val accent = LocalAccentColor.current

    var selectedSource by remember { mutableStateOf(ExternalImportSource.AUTO) }
    var skipDuplicates by remember { mutableStateOf(true) }
    var step by remember { mutableStateOf<ImportStep>(ImportStep.PickSource) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var activeStaged by remember { mutableStateOf<StagedExternalImport?>(null) }

    fun releaseStaged() {
        val current = activeStaged
        activeStaged = null
        current?.close()
    }

    DisposableEffect(Unit) {
        onDispose {
            releaseStaged()
        }
    }

    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        errorMessage = null
        releaseStaged()
        step = ImportStep.Inspecting
        scope.launch {
            val displayName = withContext(Dispatchers.IO) { queryDisplayName(context, uri) }
            val result = runCatching {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IOException("Unable to open selected file")
                input.use { stream ->
                    onStageImport(stream, displayName, selectedSource).getOrThrow()
                }
            }
            result.onSuccess { staged ->
                activeStaged = staged
                step = ImportStep.Preview(staged)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                feedback.play(FeedbackEvent.ERROR, view)
                errorMessage = err.localizedMessage ?: "Could not read selected file."
                step = ImportStep.PickSource
            }
        }
    }

    val isBusy = step is ImportStep.Inspecting || step is ImportStep.Importing

    Dialog(
        onDismissRequest = {
            if (!isBusy) {
                releaseStaged()
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = palette.glassFillStrong,
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        palette.glassBorderTop,
                        accent.copy(alpha = 0.35f),
                        palette.glassBorderBottom
                    )
                )
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .heightIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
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
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.MoveToInbox,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Import from Other Apps",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Safe merge — keeps existing entries",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                    if (!isBusy) {
                        IconButton(
                            onClick = {
                                releaseStaged()
                                onDismiss()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = palette.textSecondary
                            )
                        }
                    }
                }

                // Error banner
                errorMessage?.let { msg ->
                    val errColor = Mood.AWFUL.readableColor(palette.isDark)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = errColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, errColor.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = errColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary
                            )
                        }
                    }
                }

                when (val current = step) {
                    ImportStep.PickSource -> {
                        Text(
                            text = "Select Source Format",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textSecondary
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExternalImportSource.entries.forEach { source ->
                                val selected = source == selectedSource
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) accent.copy(alpha = 0.14f) else palette.glassChipFill,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) accent.copy(alpha = 0.7f) else palette.borderSubtle
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            selectedSource = source
                                            errorMessage = null
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = source.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = palette.textPrimary
                                            )
                                            Text(
                                                text = source.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary
                                            )
                                        }
                                        if (source == ExternalImportSource.AUTO) {
                                            Icon(
                                                Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = if (selected) accent else palette.textMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else if (selected) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    releaseStaged()
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel", color = palette.textPrimary)
                            }
                            Button(
                                onClick = {
                                    runCatching {
                                        openFileLauncher.launch(
                                            arrayOf(
                                                "text/csv",
                                                "text/comma-separated-values",
                                                "application/json",
                                                "application/zip",
                                                "text/markdown",
                                                "text/plain",
                                                "application/octet-stream",
                                                "*/*"
                                            )
                                        )
                                    }.onFailure { err ->
                                        errorMessage = err.localizedMessage ?: "Could not open file picker."
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = palette.onAccent
                                ),
                                modifier = Modifier.weight(1.4f)
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Choose File", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    ImportStep.Inspecting -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            LinearProgressIndicator(
                                color = accent,
                                trackColor = palette.glassChipFill,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                            Text(
                                text = "Inspecting archive & checking duplicates…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    }

                    is ImportStep.Preview -> {
                        val preview = current.staged.preview
                        val toImportCount = if (skipDuplicates) {
                            (preview.entryCount - preview.duplicateCount).coerceAtLeast(0)
                        } else {
                            preview.entryCount
                        }

                        // Detected format pill
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassPillSurface(accentTint = accent) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Detected: ${preview.detectedSource.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary
                                    )
                                }
                            }
                            if (preview.fileName.isNotBlank()) {
                                Text(
                                    text = preview.fileName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // 2x2 Bento stats grid
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BentoStatTile(
                                icon = Icons.Rounded.Description,
                                label = "Entries",
                                value = "${preview.entryCount}",
                                tint = accent,
                                modifier = Modifier.weight(1f)
                            )
                            BentoStatTile(
                                icon = Icons.Rounded.CalendarMonth,
                                label = "Date Range",
                                value = formatDateRangeCompact(preview.earliestDate, preview.latestDate),
                                tint = Mood.GOOD.readableColor(palette.isDark),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val mediaSummary = buildString {
                                append("${preview.photoCount} photo")
                                if (preview.photoCount != 1) append("s")
                                if (preview.audioCount > 0) {
                                    append(" · ${preview.audioCount} audio")
                                }
                            }
                            BentoStatTile(
                                icon = if (preview.audioCount > 0 && preview.photoCount == 0) Icons.Rounded.GraphicEq else Icons.Rounded.Image,
                                label = "Media Found",
                                value = mediaSummary,
                                tint = Mood.MEH.readableColor(palette.isDark),
                                modifier = Modifier.weight(1f)
                            )
                            BentoStatTile(
                                icon = Icons.Rounded.ContentCopy,
                                label = "Duplicates",
                                value = "${preview.duplicateCount}",
                                tint = if (preview.duplicateCount > 0) Mood.RAD.readableColor(palette.isDark) else palette.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Duplicate skip toggle
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = palette.glassChipFill,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "Skip duplicate entries",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = if (preview.duplicateCount == 0) {
                                            "No duplicates detected against your diary"
                                        } else if (skipDuplicates) {
                                            "Will import $toImportCount and skip ${preview.duplicateCount}"
                                        } else {
                                            "Will import all ${preview.entryCount} entries including duplicates"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                                Switch(
                                    checked = skipDuplicates,
                                    onCheckedChange = { skipDuplicates = it },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = palette.onAccent,
                                        checkedTrackColor = accent,
                                        uncheckedThumbColor = palette.textSecondary,
                                        uncheckedTrackColor = palette.glassFillStrong
                                    )
                                )
                            }
                        }

                        Text(
                            text = "Importing merges entries into your existing diary — nothing will be overwritten or deleted.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.statusGreen
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    releaseStaged()
                                    errorMessage = null
                                    step = ImportStep.PickSource
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Back", color = palette.textPrimary)
                            }
                            Button(
                                onClick = {
                                    val staged = current.staged
                                    errorMessage = null
                                    step = ImportStep.Importing(
                                        staged = staged,
                                        progress = ExternalImportProgress(0, toImportCount.coerceAtLeast(1), "Starting import…")
                                    )
                                    scope.launch {
                                        val res = onCommitImport(staged, skipDuplicates) { prog ->
                                            scope.launch {
                                                if (step is ImportStep.Importing) {
                                                    step = ImportStep.Importing(staged, prog)
                                                }
                                            }
                                        }
                                        res.onSuccess { summary ->
                                            releaseStaged()
                                            feedback.play(FeedbackEvent.SAVE_CHIME, view)
                                            step = ImportStep.Done(summary)
                                            onCompleted(summary)
                                        }.onFailure { err ->
                                            if (err is CancellationException) throw err
                                            feedback.play(FeedbackEvent.ERROR, view)
                                            errorMessage = err.localizedMessage ?: "Import failed."
                                            step = ImportStep.Preview(staged)
                                        }
                                    }
                                },
                                enabled = toImportCount > 0,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = palette.onAccent,
                                    disabledContainerColor = palette.glassChipFill,
                                    disabledContentColor = palette.textMuted
                                ),
                                modifier = Modifier.weight(1.4f)
                            ) {
                                Text(
                                    text = if (toImportCount == 0) "Nothing to Import" else "Import $toImportCount",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    is ImportStep.Importing -> {
                        val prog = current.progress
                        val pct = (prog.fraction * 100f).toInt().coerceIn(0, 100)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = prog.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }
                            LinearProgressIndicator(
                                progress = { prog.fraction },
                                color = accent,
                                trackColor = palette.glassChipFill,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                            )
                            Text(
                                text = "${prog.processed} of ${prog.total} processed",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }

                    is ImportStep.Done -> {
                        val summary = current.summary
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(palette.statusGreen.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.statusGreen,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                text = "Import Complete!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Source: ${summary.source.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BentoStatTile(
                                    icon = Icons.Rounded.Description,
                                    label = "Imported",
                                    value = "${summary.importedEntries}",
                                    tint = palette.statusGreen,
                                    modifier = Modifier.weight(1f)
                                )
                                BentoStatTile(
                                    icon = Icons.Rounded.ContentCopy,
                                    label = "Skipped",
                                    value = "${summary.skippedDuplicates}",
                                    tint = Mood.RAD.readableColor(palette.isDark),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            val mediaText = buildString {
                                append("${summary.attachedPhotos} photo")
                                if (summary.attachedPhotos != 1) append("s")
                                if (summary.attachedAudio > 0) {
                                    append(" · ${summary.attachedAudio} audio")
                                }
                            }
                            BentoStatTile(
                                icon = Icons.Rounded.Image,
                                label = "Media Attached",
                                value = mediaText,
                                tint = Mood.MEH.readableColor(palette.isDark),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (summary.failedMedia > 0) {
                                Text(
                                    text = "${summary.failedMedia} media file(s) could not be decoded and were skipped.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            Button(
                                onClick = {
                                    releaseStaged()
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = palette.onAccent
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Done", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalDiaryPalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.glassChipFill,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatDateRangeCompact(earliest: String?, latest: String?): String {
    if (earliest.isNullOrBlank()) return "—"
    val fmt = DateTimeFormatter.ofPattern("MMM d, yy")
    val startText = runCatching { LocalDate.parse(earliest).format(fmt) }.getOrDefault(earliest)
    if (latest.isNullOrBlank() || latest == earliest) return startText
    val endText = runCatching { LocalDate.parse(latest).format(fmt) }.getOrDefault(latest)
    return "$startText – $endText"
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String {
    val queried = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    }.getOrNull()
    return queried?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: "export"
}
