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
        assertEquals(ActivityCategory.SLEEP, ActivityCategory.fromName("Sleep"))
        assertEquals(ActivityCategory.SOCIAL, ActivityCategory.fromName("SOCIAL"))
        assertEquals(ActivityCategory.WORK, ActivityCategory.fromName("Work"))
        assertEquals(ActivityCategory.HOBBIES, ActivityCategory.fromName("hobbies"))
        assertEquals(ActivityCategory.CHORES, ActivityCategory.fromName("  chores "))
        assertEquals(ActivityCategory.HOBBIES, ActivityCategory.fromName("UNKNOWN"))
        assertEquals(ActivityCategory.HOBBIES, ActivityCategory.fromName(""))
    }

    @Test
    fun diaryEntryActivityKeysAndPhotoPaths_trimSkipBlankAndDeduplicate() {
        val blank = DiaryEntry(date = "2026-12-30", moodLevel = 4, activitiesCsv = "   ", prompt = "", note = "", photoPathsCsv = "  , ")
        assertTrue(blank.activityKeys.isEmpty())
        assertTrue(blank.photoPaths.isEmpty())

        val messy = DiaryEntry(
            date = "2026-12-30",
            moodLevel = 5,
            activitiesCsv = " SLEEP , ,EXERCISE,, SLEEP, CUSTOM_1 , EXERCISE ,",
            prompt = "",
            note = "",
            photoPathsCsv = " a.jpg , , b.jpg , a.jpg "
        )
        assertEquals(listOf("SLEEP", "EXERCISE", "CUSTOM_1"), messy.activityKeys)
        assertEquals(listOf("a.jpg", "b.jpg"), messy.photoPaths)
        assertEquals(Mood.RAD, messy.mood)
    }

    @Test
    fun defaultMoodsAndIcons_areUniqueAndMapped() {
        val keys = DefaultMoods.list.map { it.key }
        assertEquals(5, keys.size)
        assertEquals(keys.size, keys.toSet().size)
        assertTrue(DefaultMoods.list.all { it.isDefault && it.level in 1..5 && it.label.isNotBlank() })
        assertTrue(MoodIconCatalog.entries.size >= 15)
        assertTrue(MoodIconCatalog.colorSwatches.size >= 10)
        // Unknown key falls back safely to neutral icon
        assertEquals(MoodIconCatalog.iconForKey("neutral"), MoodIconCatalog.iconForKey("non_existent_icon"))
    }

    @Test
    fun writingTemplateFromName_resolvesCaseInsensitivelyAndFallsBackToKurzgesagt() {
        assertEquals(WritingTemplate.GRATITUDE, WritingTemplate.fromName(" gratitude "))
        assertEquals(WritingTemplate.MORNING, WritingTemplate.fromName("MORNING"))
        assertEquals(WritingTemplate.NIGHT, WritingTemplate.fromName("Night"))
        assertEquals(WritingTemplate.KURZGESAGT, WritingTemplate.fromName("unknown"))
        assertEquals(WritingTemplate.KURZGESAGT, WritingTemplate.fromName(null))
        assertTrue(WritingTemplate.GRATITUDE.starterText.isNotBlank())
        assertTrue(WritingTemplate.MORNING.starterText.isNotBlank())
        assertTrue(WritingTemplate.NIGHT.starterText.isNotBlank())
    }

    @Test
    fun defaultActivities_haveUniqueKeysAndValidCategories() {
        val keys = DefaultActivities.list.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        assertEquals(24, keys.size)
        assertTrue(DefaultActivities.list.all { it.isDefault && it.label.isNotBlank() && it.emoji.isNotBlank() })
        assertTrue(DefaultActivities.list.all { key ->
            ActivityCategory.entries.any { it.name == key.category }
        })
        assertTrue(DefaultActivities.list.any { it.category == ActivityCategory.SLEEP.name && it.key == "SLEEP" })
        assertTrue(DefaultActivities.list.any { it.category == ActivityCategory.CHORES.name })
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
