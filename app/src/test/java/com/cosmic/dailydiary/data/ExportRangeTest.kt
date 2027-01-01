package com.cosmic.dailydiary.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ExportRangeTest {

    private val entries = listOf(
        DiaryEntry(id = 1, date = "2026-12-31", moodLevel = 4, activitiesCsv = "", prompt = "", note = "NYE"),
        DiaryEntry(id = 2, date = "2027-01-01", moodLevel = 5, activitiesCsv = "", prompt = "", note = "Jan 1"),
        DiaryEntry(id = 3, date = "2027-01-15", moodLevel = 3, activitiesCsv = "", prompt = "", note = "Jan 15"),
        DiaryEntry(id = 4, date = "2027-01-31", moodLevel = 4, activitiesCsv = "", prompt = "", note = "Jan 31"),
        DiaryEntry(id = 5, date = "2027-02-01", moodLevel = 5, activitiesCsv = "", prompt = "", note = "Feb 1"),
        DiaryEntry(id = 6, date = "not-a-date", moodLevel = 2, activitiesCsv = "", prompt = "", note = "Invalid")
    )

    @Test
    fun filterEntries_allReturnsInputUnchanged() {
        assertEquals(entries, ExportRangeHelper.filterEntries(entries, ExportDateRange.All))
    }

    @Test
    fun filterEntries_monthMatchesOnlyTargetYearMonthAndSkipsInvalidDates() {
        val jan = ExportRangeHelper.filterEntries(entries, ExportDateRange.Month(YearMonth.of(2027, 1)))
        assertEquals(listOf(2L, 3L, 4L), jan.map { it.id })

        val dec = ExportRangeHelper.filterEntries(entries, ExportDateRange.Month(YearMonth.of(2026, 12)))
        assertEquals(listOf(1L), dec.map { it.id })

        assertTrue(ExportRangeHelper.filterEntries(entries, ExportDateRange.Month(YearMonth.of(2025, 6))).isEmpty())
    }

    @Test
    fun filterEntries_customRangeIsInclusiveAndRejectsInvertedBounds() {
        val range = ExportDateRange.Custom(
            start = LocalDate.of(2026, 12, 31),
            end = LocalDate.of(2027, 1, 15)
        )
        assertTrue(ExportRangeHelper.isValid(range))
        assertEquals(listOf(1L, 2L, 3L), ExportRangeHelper.filterEntries(entries, range).map { it.id })

        val singleDay = ExportDateRange.Custom(
            start = LocalDate.of(2027, 1, 15),
            end = LocalDate.of(2027, 1, 15)
        )
        assertTrue(ExportRangeHelper.isValid(singleDay))
        assertEquals(listOf(3L), ExportRangeHelper.filterEntries(entries, singleDay).map { it.id })

        val inverted = ExportDateRange.Custom(
            start = LocalDate.of(2027, 2, 1),
            end = LocalDate.of(2027, 1, 1)
        )
        assertFalse(ExportRangeHelper.isValid(inverted))
        assertTrue(ExportRangeHelper.filterEntries(entries, inverted).isEmpty())
    }

    @Test
    fun suggestedFilenameAndDescribe_formatCleanly() {
        val today = LocalDate.of(2027, 1, 1)
        assertEquals(
            "DailyDiary_all_2027-01-01.pdf",
            ExportRangeHelper.suggestedFilename(ExportDateRange.All, ExportFormat.PDF, today)
        )
        assertEquals(
            "DailyDiary_2027-01.md",
            ExportRangeHelper.suggestedFilename(ExportDateRange.Month(YearMonth.of(2027, 1)), ExportFormat.MARKDOWN, today)
        )
        assertEquals(
            "DailyDiary_2026-12-01_to_2026-12-31.pdf",
            ExportRangeHelper.suggestedFilename(
                ExportDateRange.Custom(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)),
                ExportFormat.PDF,
                today
            )
        )
        assertEquals("All Entries", ExportRangeHelper.describe(ExportDateRange.All))
    }
}
