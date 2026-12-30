package com.cosmic.dailydiary.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DiaryModelsTest {

    @Test
    fun moodFromLevel_mapsAllValidLevelsAndFallsBackToMeh() {
        assertEquals(Mood.AWFUL, Mood.fromLevel(1))
        assertEquals(Mood.BAD, Mood.fromLevel(2))
        assertEquals(Mood.MEH, Mood.fromLevel(3))
        assertEquals(Mood.GOOD, Mood.fromLevel(4))
        assertEquals(Mood.RAD, Mood.fromLevel(5))
        assertEquals(Mood.MEH, Mood.fromLevel(0))
        assertEquals(Mood.MEH, Mood.fromLevel(6))
        assertEquals(Mood.MEH, Mood.fromLevel(-5))
    }

    @Test
    fun moodFromAverage_respectsHalfPointThresholds() {
        assertEquals(Mood.RAD, Mood.fromAverage(5.0))
        assertEquals(Mood.RAD, Mood.fromAverage(4.5))
        assertEquals(Mood.GOOD, Mood.fromAverage(4.49))
        assertEquals(Mood.GOOD, Mood.fromAverage(3.5))
        assertEquals(Mood.MEH, Mood.fromAverage(3.49))
        assertEquals(Mood.MEH, Mood.fromAverage(2.5))
        assertEquals(Mood.BAD, Mood.fromAverage(2.49))
        assertEquals(Mood.BAD, Mood.fromAverage(1.5))
        assertEquals(Mood.AWFUL, Mood.fromAverage(1.49))
        assertEquals(Mood.AWFUL, Mood.fromAverage(1.0))
        assertEquals(Mood.MEH, Mood.fromAverage(Double.NaN))
        assertEquals(Mood.MEH, Mood.fromAverage(Double.POSITIVE_INFINITY))
        assertEquals(Mood.MEH, Mood.fromAverage(Double.NEGATIVE_INFINITY))
    }

    @Test
    fun activityCategoryFromName_isCaseInsensitiveTrimsAndFallsBackToHobbies() {
        assertEquals(ActivityCategory.HEALTH, ActivityCategory.fromName("  health  "))
        assertEquals(ActivityCategory.SOCIAL, ActivityCategory.fromName("SOCIAL"))
        assertEquals(ActivityCategory.WORK, ActivityCategory.fromName("Work"))
        assertEquals(ActivityCategory.HOBBIES, ActivityCategory.fromName("hobbies"))
        assertEquals(ActivityCategory.HOBBIES, ActivityCategory.fromName("UNKNOWN"))
        assertEquals(ActivityCategory.HOBBIES, ActivityCategory.fromName(""))
    }

    @Test
    fun diaryEntryActivityKeys_trimsSkipsBlankAndDeduplicatesTokens() {
        val blank = DiaryEntry(date = "2026-12-30", moodLevel = 4, activitiesCsv = "   ", prompt = "", note = "")
        assertTrue(blank.activityKeys.isEmpty())

        val messy = DiaryEntry(
            date = "2026-12-30",
            moodLevel = 5,
            activitiesCsv = " SLEEP , ,EXERCISE,, SLEEP, CUSTOM_1 , EXERCISE ,",
            prompt = "",
            note = ""
        )
        assertEquals(listOf("SLEEP", "EXERCISE", "CUSTOM_1"), messy.activityKeys)
        assertEquals(Mood.RAD, messy.mood)
    }

    @Test
    fun defaultActivities_haveUniqueKeysAndValidCategories() {
        val keys = DefaultActivities.list.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        assertTrue(DefaultActivities.list.all { it.isDefault && it.label.isNotBlank() && it.emoji.isNotBlank() })
        assertTrue(DefaultActivities.list.all { key ->
            ActivityCategory.entries.any { it.name == key.category }
        })
    }

    @Test
    fun cosmicPrompts_deterministicForDateAndHandlesEpochAndNegativeDays() {
        val date = LocalDate.of(2026, 12, 30)
        assertEquals(CosmicPrompts.promptForDate(date), CosmicPrompts.promptForDate(date))

        val preEpoch = LocalDate.of(1960, 1, 1)
        val prompt = CosmicPrompts.promptForDate(preEpoch)
        assertTrue(prompt in CosmicPrompts.all)

        val excluded = CosmicPrompts.all.first()
        repeat(20) {
            assertNotEquals(excluded, CosmicPrompts.randomPrompt(excluded))
        }
    }
}
