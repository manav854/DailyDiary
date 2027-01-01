package com.cosmic.dailydiary.data

import androidx.annotation.Keep
import java.io.Closeable
import java.io.File

@Keep
enum class ExternalImportSource(
    val label: String,
    val subtitle: String,
    val supportedExtensions: List<String>
) {
    AUTO(
        label = "Auto-Detect",
        subtitle = "Detect app format automatically",
        supportedExtensions = emptyList()
    ),
    DAYLIO(
        label = "Daylio",
        subtitle = "CSV export (.csv)",
        supportedExtensions = listOf("csv")
    ),
    DAY_ONE(
        label = "Day One",
        subtitle = "JSON or ZIP (.json, .zip)",
        supportedExtensions = listOf("json", "zip")
    ),
    JOURNEY(
        label = "Journey",
        subtitle = "ZIP archive (.zip)",
        supportedExtensions = listOf("zip")
    ),
    DIARIUM(
        label = "Diarium",
        subtitle = "JSON or ZIP (.json, .zip)",
        supportedExtensions = listOf("json", "zip")
    ),
    GENERIC(
        label = "Generic CSV / MD / TXT",
        subtitle = ".csv, .md, .txt",
        supportedExtensions = listOf("csv", "md", "markdown", "txt")
    )
}

@Keep
data class ImportedDiaryRecord(
    val date: String,
    val createdAt: Long,
    val moodLevel: Int = 3,
    val title: String = "",
    val body: String = "",
    val tags: List<String> = emptyList(),
    val photoRefs: List<String> = emptyList(),
    val audioRef: String? = null,
    val audioDurationMs: Long = 0L,
    val sourceLabel: String = ""
) {
    fun combinedNote(): String {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        return when {
            cleanTitle.isEmpty() -> cleanBody
            cleanBody.isEmpty() -> cleanTitle
            cleanBody.startsWith(cleanTitle) -> cleanBody
            else -> "$cleanTitle\n\n$cleanBody"
        }
    }

    fun toDiaryEntry(
        photoPaths: List<String> = emptyList(),
        audioMemoPath: String = "",
        audioDurationMs: Long = 0L
    ): DiaryEntry {
        val noteText = combinedNote()
        val mergedTags = TagUtils.mergeTags(tags, noteText)
        val safeAudio = MediaFileUtils.sanitizeFileName(audioMemoPath) ?: ""
        val safeDuration = if (safeAudio.isEmpty()) 0L else audioDurationMs.coerceAtLeast(0L)
        return DiaryEntry(
            id = 0L,
            date = date,
            moodLevel = moodLevel.coerceIn(1, 5),
            activitiesCsv = "",
            prompt = "",
            note = noteText,
            createdAt = createdAt,
            photoPathsCsv = MediaFileUtils.formatCsvFileNames(
                photoPaths.take(MediaFileUtils.MAX_PHOTOS_PER_ENTRY)
            ),
            customMoodKey = Mood.fromLevel(moodLevel.coerceIn(1, 5)).name,
            templateId = "",
            tagsCsv = TagUtils.formatTagsCsv(mergedTags),
            audioMemoPath = safeAudio,
            audioDurationMs = safeDuration,
            deletedAt = null
        )
    }
}

@Keep
data class ExternalImportPreview(
    val detectedSource: ExternalImportSource,
    val fileName: String,
    val records: List<ImportedDiaryRecord>,
    val earliestDate: String?,
    val latestDate: String?,
    val photoCount: Int,
    val audioCount: Int,
    val duplicateIndices: Set<Int>
) {
    val entryCount: Int get() = records.size
    val duplicateCount: Int get() = duplicateIndices.size
}

@Keep
data class ExternalImportProgress(
    val processed: Int,
    val total: Int,
    val message: String
) {
    val fraction: Float
        get() = if (total <= 0) 0f else (processed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
}

@Keep
data class ExternalImportSummary(
    val source: ExternalImportSource,
    val importedEntries: Int,
    val skippedDuplicates: Int,
    val attachedPhotos: Int,
    val attachedAudio: Int,
    val failedMedia: Int = 0
)

class StagedExternalImport(
    val preview: ExternalImportPreview,
    val stagingRoot: File?,
    val stagedPhotosByRef: Map<String, File> = emptyMap(),
    val stagedAudioByRef: Map<String, File> = emptyMap()
) : Closeable {
    override fun close() {
        stagingRoot?.let { root ->
            runCatching {
                if (root.exists()) {
                    root.deleteRecursively()
                }
            }
        }
    }
}
