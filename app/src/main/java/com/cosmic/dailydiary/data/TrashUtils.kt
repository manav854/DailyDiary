package com.cosmic.dailydiary.data

import java.util.concurrent.TimeUnit

/**
 * Pure-JVM helpers for the 30-day Trash Bin (soft-delete retention and countdown formatting).
 */
object TrashUtils {
    const val TRASH_RETENTION_DAYS = 30L
    val DAY_MS: Long = TimeUnit.DAYS.toMillis(1L)
    val TRASH_RETENTION_MS: Long = TimeUnit.DAYS.toMillis(TRASH_RETENTION_DAYS)

    fun isExpired(deletedAtMs: Long?, nowMs: Long): Boolean {
        if (deletedAtMs == null) return false
        return nowMs - deletedAtMs >= TRASH_RETENTION_MS
    }

    fun isExpired(entry: DiaryEntry, nowMs: Long): Boolean =
        isExpired(entry.deletedAt, nowMs)

    fun findExpiredEntries(entries: List<DiaryEntry>, nowMs: Long): List<DiaryEntry> =
        entries.filter { isExpired(it, nowMs) }

    /**
     * Returns whole days remaining (rounded up) before automatic permanent deletion, clamped to [0, 30].
     */
    fun daysRemaining(deletedAtMs: Long, nowMs: Long): Int {
        val elapsed = (nowMs - deletedAtMs).coerceAtLeast(0L)
        val remaining = TRASH_RETENTION_MS - elapsed
        if (remaining <= 0L) return 0
        val wholeDays = (remaining + DAY_MS - 1L) / DAY_MS
        return wholeDays.toInt().coerceIn(0, TRASH_RETENTION_DAYS.toInt())
    }

    fun formatDaysRemaining(deletedAtMs: Long, nowMs: Long): String {
        val days = daysRemaining(deletedAtMs, nowMs)
        return when (days) {
            0 -> "Expires today"
            1 -> "1 day left"
            else -> "$days days left"
        }
    }
}
