package com.cosmic.dailydiary.data

import android.content.Context

/**
 * Shared cleanup routine to permanently purge trashed entries older than 30 days
 * and delete any photo/audio media files no longer referenced by any active or trashed entry.
 */
object TrashCleanupHelper {
    suspend fun purgeExpired(
        context: Context,
        dao: DiaryDao,
        nowMs: Long = System.currentTimeMillis(),
        composerPhotos: Set<String> = emptySet(),
        composerAudio: String? = null
    ): Int {
        val trashed = dao.getTrashedEntriesOnce()
        val expired = TrashUtils.findExpiredEntries(trashed, nowMs)
        if (expired.isEmpty()) return 0

        val candidatePhotos = expired.flatMap { it.photoPaths }.toSet()
        val candidateAudio = expired.mapNotNull { it.audioFileName }.toSet()

        expired.forEach { dao.deleteEntry(it) }

        if (candidatePhotos.isNotEmpty() || candidateAudio.isNotEmpty()) {
            val remainingAll = dao.getAllEntriesIncludingTrashOnce()
            val stillReferencedPhotos = buildSet {
                remainingAll.forEach { addAll(it.photoPaths) }
                addAll(composerPhotos)
            }
            val stillReferencedAudio = buildSet {
                remainingAll.mapNotNullTo(this) { it.audioFileName }
                if (!composerAudio.isNullOrBlank()) {
                    MediaFileUtils.sanitizeFileName(composerAudio)?.let(::add)
                }
            }
            val orphanPhotos = MediaFileUtils.findOrphanFiles(candidatePhotos, stillReferencedPhotos)
            val orphanAudio = MediaFileUtils.findOrphanFiles(candidateAudio, stillReferencedAudio)
            if (orphanPhotos.isNotEmpty()) {
                runCatching { PhotoStorageManager.deletePhotoFiles(context, orphanPhotos) }
            }
            if (orphanAudio.isNotEmpty()) {
                runCatching { AudioMemoManager.deleteAudioFiles(context, orphanAudio) }
            }
        }
        return expired.size
    }
}
