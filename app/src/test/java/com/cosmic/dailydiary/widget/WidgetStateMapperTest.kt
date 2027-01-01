package com.cosmic.dailydiary.widget

import com.cosmic.dailydiary.data.AppThemeStyle
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.Mood
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WidgetStateMapperTest {

    @Test
    fun buildState_emptyEntries_returnsSafeZeroState() {
        val state = WidgetStateMapper.buildState(
            entries = emptyList(),
            today = LocalDate.of(2027, 1, 1),
            isAppLockEnabled = false,
            themeStyle = AppThemeStyle.AMOLED_DARK
        )

        assertEquals("2027-01-01", state.dateKey)
        assertEquals(0, state.todayEntryCount)
        assertNull(state.latestMoodLevel)
        assertNull(state.latestMoodLabel)
        assertEquals(0, state.currentStreak)
        assertFalse(state.isAppLockEnabled)
        assertEquals(WidgetThemeVariant.AMOLED_DARK, state.themeVariant)
    }

    @Test
    fun buildState_picksLatestMoodTodayComputesStreakAndForwardsPrivacyFlags() {
        val today = LocalDate.of(2027, 1, 3)
        val entries = listOf(
            DiaryEntry(
                id = 1,
                date = "2027-01-03",
                moodLevel = Mood.BAD.level,
                activitiesCsv = "WORK",
                prompt = "SECRET_PROMPT",
                note = "SUPER_SECRET_DIARY_TEXT",
                createdAt = 100L,
                tagsCsv = "secret_tag"
            ),
            DiaryEntry(
                id = 2,
                date = "2027-01-03",
                moodLevel = Mood.RAD.level,
                activitiesCsv = "EXERCISE",
                prompt = "ANOTHER_SECRET",
                note = "PRIVATE_NOTE",
                createdAt = 500L
            ),
            DiaryEntry(id = 3, date = "2027-01-02", moodLevel = Mood.GOOD.level, activitiesCsv = "", prompt = "", note = "Yesterday"),
            DiaryEntry(id = 4, date = "2027-01-01", moodLevel = Mood.MEH.level, activitiesCsv = "", prompt = "", note = "Jan 1"),
            DiaryEntry(id = 5, date = "2026-12-30", moodLevel = Mood.GOOD.level, activitiesCsv = "", prompt = "", note = "Before gap"),
            DiaryEntry(id = 6, date = "2027-01-04", moodLevel = Mood.RAD.level, activitiesCsv = "", prompt = "", note = "Future ignored"),
            DiaryEntry(id = 7, date = "bad-date", moodLevel = Mood.AWFUL.level, activitiesCsv = "", prompt = "", note = "Invalid ignored")
        )

        val state = WidgetStateMapper.buildState(
            entries = entries,
            today = today,
            isAppLockEnabled = true,
            themeStyle = AppThemeStyle.WARM_CREAM
        )

        assertEquals(2, state.todayEntryCount)
        assertEquals(Mood.RAD.level, state.latestMoodLevel)
        assertEquals("Rad", state.latestMoodLabel)
        assertEquals(3, state.currentStreak)
        assertTrue(state.isAppLockEnabled)
        assertEquals(WidgetThemeVariant.WARM_CREAM, state.themeVariant)

        // Structurally verify no private diary text fields exist or leak in string representation
        val serialized = state.toString()
        assertFalse(serialized.contains("SECRET"))
        assertFalse(serialized.contains("PRIVATE_NOTE"))
        assertFalse(serialized.contains("secret_tag"))
        val fieldNames = WidgetUiState::class.java.declaredFields.map { it.name }.toSet()
        assertFalse("note" in fieldNames)
        assertFalse("prompt" in fieldNames)
        assertFalse("tagsCsv" in fieldNames)
        assertFalse("activitiesCsv" in fieldNames)
        assertFalse("photoPathsCsv" in fieldNames)
    }

    @Test
    fun buildState_yesterdayEntryPreservesStreakAndMapsMaterialYouTheme() {
        val today = LocalDate.of(2027, 1, 3)
        val entries = listOf(
            DiaryEntry(id = 1, date = "2027-01-02", moodLevel = Mood.GOOD.level, activitiesCsv = "", prompt = "", note = "Y"),
            DiaryEntry(id = 2, date = "2027-01-01", moodLevel = Mood.GOOD.level, activitiesCsv = "", prompt = "", note = "D-2")
        )
        val state = WidgetStateMapper.buildState(entries, today, isAppLockEnabled = false, themeStyle = AppThemeStyle.MATERIAL_YOU)
        assertEquals(0, state.todayEntryCount)
        assertNull(state.latestMoodLabel)
        assertEquals(2, state.currentStreak)
        assertEquals(WidgetThemeVariant.MATERIAL_YOU, state.themeVariant)
    }
}
