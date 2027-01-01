package com.cosmic.dailydiary.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OnThisDayHelperTest {

    @Test
    fun findMemories_ordersYearAgoBeforeMonthAgoAndNewestFirstWithinDate() {
        val today = LocalDate.of(2027, 1, 1)
        val yearEarly = DiaryEntry(id = 1, date = "2026-01-01", moodLevel = 4, activitiesCsv = "", prompt = "", note = "Year morning", createdAt = 100L)
        val yearLate = DiaryEntry(id = 2, date = "2026-01-01", moodLevel = 5, activitiesCsv = "", prompt = "", note = "Year night", createdAt = 500L)
        val monthMatch = DiaryEntry(id = 3, date = "2026-12-01", moodLevel = 3, activitiesCsv = "", prompt = "", note = "Month ago", createdAt = 200L)
        val unrelated = DiaryEntry(id = 4, date = "2026-12-31", moodLevel = 4, activitiesCsv = "", prompt = "", note = "Yesterday", createdAt = 900L)
        val invalid = DiaryEntry(id = 5, date = "not-a-date", moodLevel = 2, activitiesCsv = "", prompt = "", note = "Broken", createdAt = 300L)

        val memories = OnThisDayHelper.findMemories(
            entries = listOf(monthMatch, yearEarly, unrelated, invalid, yearLate),
            today = today
        )

        assertEquals(listOf(2L, 1L, 3L), memories.map { it.entry.id })
        assertEquals(
            listOf(MemoryPeriod.ONE_YEAR_AGO, MemoryPeriod.ONE_YEAR_AGO, MemoryPeriod.ONE_MONTH_AGO),
            memories.map { it.period }
        )
    }

    @Test
    fun findMemories_handlesLeapYearAndMonthEndClamping() {
        val feb28Entry = DiaryEntry(id = 10, date = "2023-02-28", moodLevel = 4, activitiesCsv = "", prompt = "", note = "Leap clamp")
        val leapMemories = OnThisDayHelper.findMemories(listOf(feb28Entry), today = LocalDate.of(2024, 2, 29))
        assertEquals(listOf(10L), leapMemories.map { it.entry.id })
        assertEquals(MemoryPeriod.ONE_YEAR_AGO, leapMemories.single().period)

        val monthEndEntry = DiaryEntry(id = 11, date = "2026-02-28", moodLevel = 5, activitiesCsv = "", prompt = "", note = "End of Feb")
        val monthEndMemories = OnThisDayHelper.findMemories(listOf(monthEndEntry), today = LocalDate.of(2026, 3, 31))
        assertEquals(listOf(11L), monthEndMemories.map { it.entry.id })
        assertEquals(MemoryPeriod.ONE_MONTH_AGO, monthEndMemories.single().period)
    }

    @Test
    fun findMemories_returnsEmptyWhenNoMatchesExist() {
        val today = LocalDate.of(2027, 1, 1)
        val other = DiaryEntry(id = 1, date = "2026-12-25", moodLevel = 4, activitiesCsv = "", prompt = "", note = "Holiday")
        assertTrue(OnThisDayHelper.findMemories(emptyList(), today).isEmpty())
        assertTrue(OnThisDayHelper.findMemories(listOf(other), today).isEmpty())
    }
}
