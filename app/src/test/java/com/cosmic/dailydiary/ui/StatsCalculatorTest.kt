package com.cosmic.dailydiary.ui

import com.cosmic.dailydiary.data.ActivityCategory
import com.cosmic.dailydiary.data.ActivityEntity
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.Mood
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StatsCalculatorTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 30)

    private fun entry(
        date: String,
        moodLevel: Int,
        activitiesCsv: String = "",
        createdAt: Long = 1_000L,
        note: String = ""
    ) = DiaryEntry(
        date = date,
        moodLevel = moodLevel,
        activitiesCsv = activitiesCsv,
        prompt = "Prompt",
        note = note,
        createdAt = createdAt
    )

    @Test
    fun computeStats_emptyList_returnsZeroedState() {
        val stats = DiaryViewModel.computeStats(emptyList(), emptyList(), today)
        assertEquals(0, stats.totalEntries)
        assertEquals(0, stats.totalDaysLogged)
        assertEquals(0, stats.currentStreak)
        assertEquals(0, stats.longestStreak)
        assertEquals(0f, stats.averageMood, 0.0001f)
        assertTrue(stats.dayAverages.isEmpty())
        assertTrue(stats.trend7Days.isEmpty())
        assertTrue(stats.trend30Days.isEmpty())
        assertTrue(stats.topActivities.isEmpty())
        assertTrue(stats.topActivitiesByMood.isEmpty())
        assertEquals(Mood.entries.associateWith { 0 }, stats.moodCounts)
    }

    @Test
    fun computeStats_singleEntryToday_setsStreaksAndMoodStats() {
        val stats = DiaryViewModel.computeStats(
            list = listOf(entry(today.toString(), moodLevel = 5, activitiesCsv = "SLEEP")),
            allActivities = listOf(
                ActivityEntity("SLEEP", "Sleep", "😴", ActivityCategory.HEALTH.name, true, 1)
            ),
            today = today
        )
        assertEquals(1, stats.totalEntries)
        assertEquals(1, stats.totalDaysLogged)
        assertEquals(1, stats.currentStreak)
        assertEquals(1, stats.longestStreak)
        assertEquals(5f, stats.averageMood, 0.0001f)
        assertEquals(1, stats.moodCounts[Mood.RAD])
        assertEquals(0, stats.moodCounts[Mood.GOOD])
        assertEquals(listOf(TrendPoint(today, 5f)), stats.trend7Days)
        assertEquals(listOf(TrendPoint(today, 5f)), stats.trend30Days)
        assertEquals("SLEEP", stats.topActivities.single().activity.key)
        assertEquals(1, stats.topActivities.single().count)
    }

    @Test
    fun computeStats_singleEntryYesterday_countsAsActiveCurrentStreak() {
        val yesterday = today.minusDays(1)
        val stats = DiaryViewModel.computeStats(
            list = listOf(entry(yesterday.toString(), moodLevel = 4)),
            allActivities = emptyList(),
            today = today
        )
        assertEquals(1, stats.currentStreak)
        assertEquals(1, stats.longestStreak)
    }

    @Test
    fun computeStats_gapOfTwoDays_breaksCurrentStreakButKeepsLongest() {
        val entries = listOf(
            entry(today.minusDays(2).toString(), 4),
            entry(today.minusDays(3).toString(), 4),
            entry(today.minusDays(4).toString(), 4),
            entry(today.minusDays(5).toString(), 5)
        )
        val stats = DiaryViewModel.computeStats(entries, emptyList(), today)
        assertEquals(0, stats.currentStreak)
        assertEquals(4, stats.longestStreak)
    }

    @Test
    fun computeStats_consecutiveMultiDayWithDuplicatesUnsortedAndFutureDates() {
        val entries = listOf(
            // Unsorted past run of 4 days ending yesterday
            entry(today.minusDays(2).toString(), 3, createdAt = 2),
            entry(today.minusDays(1).toString(), 5, createdAt = 1),
            entry(today.minusDays(1).toString(), 3, createdAt = 2), // same day duplicate
            entry(today.minusDays(4).toString(), 4, createdAt = 1),
            entry(today.minusDays(3).toString(), 2, createdAt = 1),
            // Earlier longer run of 5 days
            entry(today.minusDays(20).toString(), 5),
            entry(today.minusDays(19).toString(), 5),
            entry(today.minusDays(18).toString(), 5),
            entry(today.minusDays(17).toString(), 5),
            entry(today.minusDays(16).toString(), 5),
            // Future dates must not count toward streaks or trends
            entry(today.plusDays(1).toString(), 5),
            entry(today.plusDays(2).toString(), 5)
        )
        val stats = DiaryViewModel.computeStats(entries, emptyList(), today)
        assertEquals(12, stats.totalEntries)
        assertEquals(11, stats.totalDaysLogged) // future dates still in dayAverages/totalDaysLogged
        assertEquals(4, stats.currentStreak)
        assertEquals(5, stats.longestStreak)
        assertEquals(4f, stats.dayAverages[today.minusDays(1)]!!, 0.0001f)
        assertTrue(stats.trend7Days.none { it.date.isAfter(today) })
        assertTrue(stats.trend30Days.none { it.date.isAfter(today) })
        assertTrue(stats.dayAverages.containsKey(today.plusDays(1)))
    }

    @Test
    fun computeStats_leapYearFeb28ToFeb29ToMar1_isConsecutiveStreak() {
        val leapToday = LocalDate.of(2024, 3, 1)
        val entries = listOf(
            entry("2024-02-28", 3),
            entry("2024-02-29", 4),
            entry("2024-03-01", 5)
        )
        val stats = DiaryViewModel.computeStats(entries, emptyList(), leapToday)
        assertEquals(3, stats.currentStreak)
        assertEquals(3, stats.longestStreak)
    }

    @Test
    fun computeStats_skipsInvalidDatesFromAllMetricsAndNormalizesOutOfRangeMood() {
        val entries = listOf(
            entry("not-a-date", moodLevel = 5, activitiesCsv = "GHOST"),
            entry("2026-02-29", moodLevel = 1, activitiesCsv = "GHOST"), // non-leap year
            entry("   ", moodLevel = 2, activitiesCsv = "GHOST"),
            entry(today.toString(), moodLevel = 99, activitiesCsv = "SLEEP"), // normalized to MEH (3)
            entry(today.toString(), moodLevel = -2, activitiesCsv = "MUSIC")  // normalized to MEH (3)
        )
        val stats = DiaryViewModel.computeStats(entries, emptyList(), today)
        assertEquals(2, stats.totalEntries)
        assertEquals(1, stats.totalDaysLogged)
        assertEquals(3f, stats.averageMood, 0.0001f)
        assertEquals(2, stats.moodCounts[Mood.MEH])
        assertEquals(0, stats.moodCounts[Mood.RAD])
        assertEquals(0, stats.moodCounts[Mood.AWFUL])
        assertFalse(stats.topActivities.any { it.activity.key == "GHOST" })
    }

    @Test
    fun computeStats_trendWindowsRespect7DayAnd30DayInclusiveBoundariesAndSortAsc() {
        val d30Outside = today.minusDays(30)
        val d29Inside = today.minusDays(29)
        val d7Outside = today.minusDays(7)
        val d6Inside = today.minusDays(6)

        val entries = listOf(
            entry(today.toString(), 5),
            entry(d30Outside.toString(), 1),
            entry(d7Outside.toString(), 2),
            entry(d29Inside.toString(), 3),
            entry(d6Inside.toString(), 4),
            entry(today.plusDays(1).toString(), 5)
        )
        val stats = DiaryViewModel.computeStats(entries, emptyList(), today)
        assertEquals(listOf(d6Inside, today), stats.trend7Days.map { it.date })
        assertEquals(listOf(d29Inside, d7Outside, d6Inside, today), stats.trend30Days.map { it.date })
    }

    @Test
    fun computeStats_topActivitiesAndByMood_limitsOrdersTieBreaksAndFallbackLabels() {
        val activities = listOf(
            ActivityEntity("A1", "Alpha", "🅰️", ActivityCategory.HEALTH.name, true, 1),
            ActivityEntity("A2", "Beta", "🅱️", ActivityCategory.HEALTH.name, true, 2),
            ActivityEntity("A3", "Gamma", "🇬", ActivityCategory.WORK.name, true, 3),
            ActivityEntity("A4", "Delta", "🇩", ActivityCategory.SOCIAL.name, true, 4),
            ActivityEntity("A5", "Epsilon", "🇪", ActivityCategory.HOBBIES.name, true, 5),
            ActivityEntity("A6", "Zeta", "🇿", ActivityCategory.HOBBIES.name, true, 6)
        )
        val entries = listOf(
            // A1 appears 3x (RAD), A2 2x (RAD), A3 2x (RAD), deleted key 2x (RAD), A4/A5/A6/A7 1x
            entry(today.toString(), 5, "A1,A2,A3,DELETED_HABIT"),
            entry(today.minusDays(1).toString(), 5, "A1,A2,A3,DELETED_HABIT"),
            entry(today.minusDays(2).toString(), 5, "A1,A4,A5,A6,A7"),
            // Duplicate token in same entry must only count once
            entry(today.minusDays(3).toString(), 2, "A6,A6")
        )
        val stats = DiaryViewModel.computeStats(entries, activities, today)

        // Overall limit is 6: A1(3), then ties at 2 sorted alphabetically by label/key: Beta, Deleted_habit vs Gamma?
        assertEquals(6, stats.topActivities.size)
        assertEquals("A1", stats.topActivities[0].activity.key)
        assertEquals(3, stats.topActivities[0].count)
        assertEquals(listOf("A2", "DELETED_HABIT", "A3", "A6"), stats.topActivities.drop(1).take(4).map { it.activity.key })
        val fallback = stats.topActivities.first { it.activity.key == "DELETED_HABIT" }.activity
        assertEquals("Deleted habit", fallback.label)
        assertEquals("⭐", fallback.emoji)
        assertEquals(ActivityCategory.HOBBIES.name, fallback.category)

        // topActivitiesByMood limited to 3 per mood and omits moods without activities
        val radTop = stats.topActivitiesByMood[Mood.RAD]!!
        assertEquals(3, radTop.size)
        assertEquals(listOf("A1", "A2", "DELETED_HABIT"), radTop.map { it.activity.key })
        val badTop = stats.topActivitiesByMood[Mood.BAD]!!
        assertEquals(listOf("A6" to 1), badTop.map { it.activity.key to it.count })
        assertFalse(stats.topActivitiesByMood.containsKey(Mood.MEH))
    }

    @Test
    fun filterNewEntries_trimsWhitespaceExcludesPromptAndTagsAndAvoidsPipeCollision() {
        val existing = listOf(
            DiaryEntry(date = "2026-12-30", createdAt = 100L, moodLevel = 4, activitiesCsv = "SLEEP", prompt = "Old prompt", note = "a|b"),
            DiaryEntry(date = "2026-12-30", createdAt = 200L, moodLevel = 99, activitiesCsv = "", prompt = "P", note = "Out of range")
        )
        val incoming = listOf(
            // Same logical entry with whitespace, different prompt and activitiesCsv -> duplicate!
            DiaryEntry(date = " 2026-12-30 ", createdAt = 100L, moodLevel = 4, activitiesCsv = "WORK", prompt = "New prompt", note = "  a|b  "),
            // Pipe character inside note with different fields -> NOT a collision
            DiaryEntry(date = "2026-12-30", createdAt = 100L, moodLevel = 4, activitiesCsv = "", prompt = "", note = "a|b|c"),
            // Same out-of-range mood normalized to MEH(3) -> duplicate!
            DiaryEntry(date = "2026-12-30", createdAt = 200L, moodLevel = 3, activitiesCsv = "", prompt = "", note = "Out of range"),
            // Genuine new entry + duplicate within same incoming batch -> keep only first
            DiaryEntry(date = "2026-12-29", createdAt = 300L, moodLevel = 5, activitiesCsv = "MUSIC", prompt = "P", note = "brand new"),
            DiaryEntry(date = "2026-12-29", createdAt = 300L, moodLevel = 5, activitiesCsv = "SLEEP", prompt = "Q", note = "brand new")
        )

        val newEntries = DiaryViewModel.filterNewEntries(existing, incoming)
        assertEquals(listOf("a|b|c", "brand new"), newEntries.map { it.note })
    }

    @Test
    fun computeStats_trendMonthIncludesCurrentMonthAndExcludesPreviousAndFuture() {
        val entries = listOf(
            entry("2026-11-30", 2), // previous month
            entry("2026-12-01", 3), // start of month
            entry("2026-12-15", 4),
            entry("2026-12-30", 5), // today
            entry("2026-12-31", 1)  // future day in same month -> excluded
        )
        val stats = DiaryViewModel.computeStats(entries, emptyList(), today)
        assertEquals(
            listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 30)),
            stats.trendMonth.map { it.date }
        )
    }

    @Test
    fun computeStats_activityCorrelationsAndFrequenciesRankMoodBoostersAndDrainers() {
        val activities = listOf(
            ActivityEntity("RUN", "Running", "🏃", ActivityCategory.HEALTH.name, true, 1),
            ActivityEntity("DOOM", "Doomscroll", "📱", ActivityCategory.HOBBIES.name, false, 2),
            ActivityEntity("MID", "Neutral", "😐", ActivityCategory.WORK.name, false, 3)
        )
        val entries = listOf(
            entry(today.toString(), 5, "RUN"),
            entry(today.minusDays(1).toString(), 5, "RUN"),
            entry(today.minusDays(2).toString(), 3, "MID"),
            entry(today.minusDays(3).toString(), 1, "DOOM"),
            entry(today.minusDays(4).toString(), 2, "DOOM")
        )
        val stats = DiaryViewModel.computeStats(entries, activities, today)
        // Overall average = (5+5+3+1+2)/5 = 3.2
        assertEquals(3.2f, stats.averageMood, 0.0001f)
        assertEquals(3, stats.activityFrequencies.size)

        val boost = stats.positiveCorrelations.single()
        assertEquals("RUN", boost.activity.key)
        assertEquals(2, boost.positiveCount)
        assertEquals(0, boost.negativeCount)
        assertEquals(1.8f, boost.deltaFromAverage, 0.0001f)

        val drain = stats.negativeCorrelations.single()
        assertEquals("DOOM", drain.activity.key)
        assertEquals(2, drain.negativeCount)
        assertEquals(-1.7f, drain.deltaFromAverage, 0.0001f)
    }

    @Test
    fun computeStats_milestonesUnlockAndCapProgressAtTargets() {
        val entries = (0L..9L).map { offset ->
            DiaryEntry(
                date = today.minusDays(offset).toString(),
                moodLevel = 4,
                activitiesCsv = "A1,A2,A3,A4,A5",
                prompt = "P",
                note = "Day $offset",
                createdAt = offset + 1,
                photoPathsCsv = if (offset == 0L) "pic.jpg" else ""
            )
        }
        val stats = DiaryViewModel.computeStats(entries, emptyList(), today, completedGoalsCount = 1)
        val byId = stats.milestones.associateBy { it.id }

        assertTrue(byId.getValue("first_entry").unlocked)
        assertTrue(byId.getValue("streak_7").unlocked)
        assertEquals(7, byId.getValue("streak_7").current)
        assertFalse(byId.getValue("streak_30").unlocked)
        assertEquals(10, byId.getValue("streak_30").current)
        assertTrue(byId.getValue("entries_10").unlocked)
        assertFalse(byId.getValue("entries_50").unlocked)
        assertTrue(byId.getValue("activities_5").unlocked)
        assertTrue(byId.getValue("photo_1").unlocked)
        assertTrue(byId.getValue("goal_1").unlocked)
        assertEquals(1, stats.photoEntryCount)
    }
}
