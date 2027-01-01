package com.cosmic.dailydiary.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrashUtilsTest {

    @Test
    fun isExpired_respectsExact30DayRetentionBoundary() {
        val now = 1_800_000_000_000L
        val deleted29DaysAgo = now - (29L * TrashUtils.DAY_MS)
        val deletedJustUnder30 = now - TrashUtils.TRASH_RETENTION_MS + 1L
        val deletedExactly30 = now - TrashUtils.TRASH_RETENTION_MS
        val deleted35DaysAgo = now - (35L * TrashUtils.DAY_MS)

        assertFalse(TrashUtils.isExpired(null, now))
        assertFalse(TrashUtils.isExpired(deleted29DaysAgo, now))
        assertFalse(TrashUtils.isExpired(deletedJustUnder30, now))
        assertTrue(TrashUtils.isExpired(deletedExactly30, now))
        assertTrue(TrashUtils.isExpired(deleted35DaysAgo, now))
    }

    @Test
    fun daysRemainingAndFormatting_roundsUpAndClampsCleanly() {
        val now = 1_800_000_000_000L
        assertEquals(30, TrashUtils.daysRemaining(now, now))
        assertEquals("30 days left", TrashUtils.formatDaysRemaining(now, now))

        assertEquals(30, TrashUtils.daysRemaining(now - 60_000L, now))
        assertEquals(1, TrashUtils.daysRemaining(now - (29L * TrashUtils.DAY_MS) - 10_000L, now))
        assertEquals("1 day left", TrashUtils.formatDaysRemaining(now - (29L * TrashUtils.DAY_MS) - 10_000L, now))

        assertEquals(0, TrashUtils.daysRemaining(now - TrashUtils.TRASH_RETENTION_MS, now))
        assertEquals("Expires today", TrashUtils.formatDaysRemaining(now - TrashUtils.TRASH_RETENTION_MS, now))
        assertEquals(0, TrashUtils.daysRemaining(now - (90L * TrashUtils.DAY_MS), now))
    }

    @Test
    fun findExpiredEntries_excludesActiveAndFreshTrash() {
        val now = 1_800_000_000_000L
        val active = DiaryEntry(id = 1, date = "2027-01-01", moodLevel = 5, activitiesCsv = "", prompt = "", note = "active", deletedAt = null)
        val freshTrash = DiaryEntry(id = 2, date = "2027-01-01", moodLevel = 3, activitiesCsv = "", prompt = "", note = "fresh", deletedAt = now - 2L * TrashUtils.DAY_MS)
        val expiredTrash = DiaryEntry(id = 3, date = "2026-11-01", moodLevel = 2, activitiesCsv = "", prompt = "", note = "old", deletedAt = now - 31L * TrashUtils.DAY_MS)

        val expired = TrashUtils.findExpiredEntries(listOf(active, freshTrash, expiredTrash), now)
        assertEquals(listOf(3L), expired.map { it.id })
    }
}
