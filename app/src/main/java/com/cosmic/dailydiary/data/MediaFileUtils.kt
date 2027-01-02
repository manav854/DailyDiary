package com.cosmic.dailydiary.data

import java.io.File
import java.util.Locale

/**
 * Pure-JVM helpers for validating relative media filenames, formatting audio durations,
 * appending dictated speech text, and cleaning up orphaned media files safely.
 */
object MediaFileUtils {
    const val MIN_VALID_AUDIO_DURATION_MS = 500L

    const val MEDIA_ROOT_DIR = "media"
    const val PHOTOS_SUBDIR = "media/photos"
    const val LEGACY_PHOTOS_SUBDIR = "photos"
    const val AUDIO_SUBDIR = "media/audio"

    /**
     * Returns a safe single-segment relative filename, or null if the input could traverse directories
     * or contains invalid path characters.
     */
    fun sanitizeFileName(raw: String?): String? {
        if (raw == null) return null
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 180) return null
        if (trimmed == "." || trimmed == "..") return null
        if (trimmed.contains('/') || trimmed.contains('\\') || trimmed.contains("..")) return null
        if (trimmed.any { it.code < 0x20 || it == '\u007F' || it == ':' }) return null
        return trimmed
    }

    fun parseCsvFileNames(csv: String): List<String> {
        if (csv.isBlank()) return emptyList()
        return csv.split(",")
            .mapNotNull { sanitizeFileName(it) }
            .distinct()
    }

    fun formatCsvFileNames(names: Collection<String>): String =
        names.mapNotNull { sanitizeFileName(it) }
            .distinct()
            .joinToString(",")

    /**
     * Merges newly picked or captured photo filenames into [existing], sanitizing and deduplicating.
     * Supports unlimited photos by default (`maxPhotos = Int.MAX_VALUE`).
     * Returns the updated list and how many newly picked filenames were actually added.
     */
    fun mergeAttachedPhotos(
        existing: List<String>,
        incoming: List<String>,
        maxPhotos: Int = Int.MAX_VALUE
    ): Pair<List<String>, Int> {
        val current = existing.mapNotNull { sanitizeFileName(it) }.distinct().toMutableList()
        val startCount = current.size
        if (startCount >= maxPhotos) return current to 0
        for (raw in incoming) {
            if (current.size >= maxPhotos) break
            val safe = sanitizeFileName(raw) ?: continue
            if (safe !in current) {
                current.add(safe)
            }
        }
        return current to (current.size - startCount)
    }

    /**
     * Resolves a relative media filename against prioritized directories (e.g. `filesDir/media/photos`
     * before legacy `filesDir/photos`), returning the first existing non-empty regular file.
     */
    fun resolveExistingFile(dirs: List<File>, fileName: String): File? {
        val safeName = sanitizeFileName(fileName) ?: return null
        for (dir in dirs) {
            val candidate = File(dir, safeName)
            if (candidate.isFile && candidate.length() > 0L) {
                return candidate
            }
        }
        return null
    }

    /**
     * Deletes [fileNames] from each directory in [dirs], ignoring invalid traversal paths.
     */
    fun deleteFilesFromDirs(dirs: List<File>, fileNames: Collection<String>): Int {
        var deletedCount = 0
        val safeNames = fileNames.mapNotNull { sanitizeFileName(it) }.distinct()
        for (name in safeNames) {
            for (dir in dirs) {
                val file = File(dir, name)
                if (file.isFile && runCatching { file.delete() }.getOrDefault(false)) {
                    deletedCount++
                }
            }
        }
        return deletedCount
    }

    /**
     * Computes which filenames in [candidates] are no longer referenced anywhere in [stillReferenced].
     */
    fun findOrphanFiles(candidates: Collection<String>, stillReferenced: Set<String>): List<String> =
        candidates.mapNotNull { sanitizeFileName(it) }
            .distinct()
            .filter { it !in stillReferenced }

    /**
     * Appends recognized speech text onto an existing note with clean spacing.
     */
    fun appendDictatedText(existingNote: String, dictatedText: String): String {
        val spoken = dictatedText.trim()
        if (spoken.isEmpty()) return existingNote
        if (existingNote.isBlank()) return spoken
        return if (existingNote.last().isWhitespace()) {
            existingNote + spoken
        } else {
            "$existingNote $spoken"
        }
    }

    /**
     * Formats milliseconds as `m:ss` (e.g. `0:07`, `1:42`, `59:59`), switching to
     * `H:MM:SS` once >= 60 minutes (e.g. `1:00:00`, `2:05:09`).
     */
    fun formatDurationMs(durationMs: Long): String {
        val safeMs = durationMs.coerceAtLeast(0L)
        val totalSeconds = (safeMs + 499L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
        }
    }
}
