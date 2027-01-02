package com.cosmic.dailydiary.widget

import com.cosmic.dailydiary.data.AppThemeStyle
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.MoodEntity
import com.cosmic.dailydiary.data.ThemeMode
import com.cosmic.dailydiary.data.WidgetThemeMode
import com.cosmic.dailydiary.ui.DiaryTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
        assertEquals(5, state.moodOptions.size)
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

    @Test
    fun resolveThemeVariant_respectsWidgetThemeModeAndPreAndroid12Fallback() {
        assertEquals(
            WidgetThemeVariant.WARM_CREAM,
            WidgetStateMapper.resolveThemeVariant(WidgetThemeMode.MATCH_APP, AppThemeStyle.WARM_CREAM, ThemeMode.DARK, true, 34)
        )
        assertEquals(
            WidgetThemeVariant.AMOLED_DARK,
            WidgetStateMapper.resolveThemeVariant(WidgetThemeMode.MATCH_APP, AppThemeStyle.AMOLED_DARK, ThemeMode.LIGHT, false, 34)
        )
        assertEquals(
            WidgetThemeVariant.MATERIAL_YOU,
            WidgetStateMapper.resolveThemeVariant(WidgetThemeMode.MATERIAL_YOU, AppThemeStyle.AMOLED_DARK, ThemeMode.DARK, true, 31)
        )
        // Older Android falls back cleanly to app dark/light Bento colors
        assertEquals(
            WidgetThemeVariant.AMOLED_DARK,
            WidgetStateMapper.resolveThemeVariant(WidgetThemeMode.MATERIAL_YOU, AppThemeStyle.AMOLED_DARK, ThemeMode.DARK, true, 30)
        )
        assertEquals(
            WidgetThemeVariant.WARM_CREAM,
            WidgetStateMapper.resolveThemeVariant(WidgetThemeMode.MATERIAL_YOU, AppThemeStyle.WARM_CREAM, ThemeMode.LIGHT, false, 29)
        )
        assertEquals(
            WidgetThemeVariant.WARM_CREAM,
            WidgetStateMapper.resolveThemeVariant(WidgetThemeMode.MATCH_APP, AppThemeStyle.MATERIAL_YOU, ThemeMode.LIGHT, true, 29)
        )
    }

    @Test
    fun resolveActiveMoodOptions_usesCustomMoodsSkipsArchivedAndCapsAt5() {
        val customMoods = listOf(
            MoodEntity("CUSTOM_1", 5, "Energized", "fire", 0xFFFF5500L, 0xFFFFAA00L, "Spark", false, false, 1),
            MoodEntity("ARCHIVED", 4, "Hidden", "cloud", 0xFF112233L, 0xFF334455L, "", false, true, 2),
            MoodEntity("CUSTOM_2", 4, "Calm", "spa", 0xFF00AA88L, 0xFF55CCAAL, "", false, false, 3),
            MoodEntity("CUSTOM_3", 3, "Neutral", "neutral", 0xFF4EA8DEL, 0xFF8CCCF2L, "", true, false, 4),
            MoodEntity("CUSTOM_4", 2, "Low", "dissatisfied", 0xFFA663CCL, 0xFFC99AE4L, "", true, false, 5),
            MoodEntity("CUSTOM_5", 1, "Rough", "very_dissatisfied", 0xFFEF476FL, 0xFFFF7B9BL, "", true, false, 6),
            MoodEntity("EXTRA_6", 1, "Overflow", "cloud", 0xFF888888L, 0xFFAAAAAAAL, "", false, false, 7)
        )
        val options = WidgetStateMapper.resolveActiveMoodOptions(customMoods)
        assertEquals(5, options.size)
        assertEquals("Energized", options[0].label)
        assertEquals("🔥", options[0].emoji)
        assertEquals(0xFFFF5500L, options[0].colorHex)
        assertFalse(options.any { it.key == "ARCHIVED" })
        assertFalse(options.any { it.key == "EXTRA_6" })
    }

    @Test
    fun buildStreakStripState_computesMonToSunDotsCustomColorsAndZeroLeakage() {
        // 2027-01-02 is Saturday; Mon = 2026-12-28, Sun = 2027-01-03
        val today = LocalDate.of(2027, 1, 2)
        val customMood = MoodEntity("CUSTOM_HAPPY", 5, "Spark", "awesome", 0xFF123456L, 0xFF654321L, "", false, false, 1)
        val entries = listOf(
            DiaryEntry(1, "2026-12-31", Mood.GOOD.level, "", "SECRET_PROMPT", "SECRET_TEXT", 100L, customMoodKey = "GOOD"),
            DiaryEntry(2, "2027-01-01", Mood.MEH.level, "", "", "NOTE", 100L),
            DiaryEntry(3, "2027-01-02", Mood.RAD.level, "", "", "OLDER", 100L, customMoodKey = "RAD"),
            DiaryEntry(4, "2027-01-02", Mood.RAD.level, "", "", "NEWEST", 900L, customMoodKey = "CUSTOM_HAPPY"),
            DiaryEntry(5, "2027-01-02", Mood.AWFUL.level, "", "", "TRASHED", 1200L, deletedAt = 1500L)
        )
        val state = WidgetStateMapper.buildStreakStripState(
            entries = entries,
            today = today,
            isAppLockEnabled = true,
            moods = listOf(customMood)
        )
        assertEquals(3, state.currentStreak)
        assertTrue(state.loggedToday)
        assertEquals(7, state.days.size)
        assertEquals("2026-12-28", state.days.first().dateKey)
        assertEquals("2027-01-03", state.days.last().dateKey)
        assertTrue(state.days[5].isToday)
        assertEquals(0xFF123456L, state.days[5].moodColorHex) // custom mood wins, trashed ignored
        assertTrue(state.days[6].isFuture)
        assertNull(state.days[6].moodColorHex)
        assertFalse(state.toString().contains("SECRET"))
    }

    @Test
    fun buildMiniCalendarState_generatesAlignedMonthGridIgnoringTrashAndLeakingNoText() {
        val today = LocalDate.of(2027, 2, 14) // Feb 2027 starts Monday (0 leading blanks), 28 days = 4 full rows
        val entries = listOf(
            DiaryEntry(1, "2027-02-01", Mood.RAD.level, "", "PRIVATE_PROMPT", "PRIVATE_BODY", 100L),
            DiaryEntry(2, "2027-02-14", Mood.GOOD.level, "", "", "VALENTINE", 200L),
            DiaryEntry(3, "2027-02-15", Mood.BAD.level, "", "", "TRASHED", 300L, deletedAt = 500L)
        )
        val state = WidgetStateMapper.buildMiniCalendarState(entries = entries, today = today)
        assertEquals("2027-02", state.yearMonth)
        assertEquals(28, state.cells.size)
        assertEquals(2, state.entryDaysThisMonth)
        val feb1 = state.cells.first { it.dayNumber == 1 }
        assertTrue(feb1.hasEntry)
        assertNotNull(feb1.moodColorHex)
        val feb14 = state.cells.first { it.dayNumber == 14 }
        assertTrue(feb14.isToday)
        assertTrue(feb14.hasEntry)
        val feb15 = state.cells.first { it.dayNumber == 15 }
        assertTrue(feb15.isFuture)
        assertFalse(feb15.hasEntry)
        assertFalse(state.toString().contains("PRIVATE"))
    }

    @Test
    fun resolveWidgetLaunch_routesQuickCaptureToWriteOnlyWhenLockedAndLocksOtherWidgets() {
        // All 4 Quick Capture shortcuts bypass unlock via WriteOnlyCapture when locked
        QuickCaptureMode.entries.forEach { mode ->
            val lockedDest = WidgetStateMapper.resolveWidgetLaunch(
                action = mode.action,
                hasOpenTodayExtra = false,
                isAppLocked = true
            )
            assertEquals(WidgetLaunchDestination.QuickCapture(mode, writeOnlyLocked = true), lockedDest)

            val unlockedDest = WidgetStateMapper.resolveWidgetLaunch(
                action = mode.action,
                hasOpenTodayExtra = false,
                isAppLocked = false
            )
            assertEquals(WidgetLaunchDestination.QuickCapture(mode, writeOnlyLocked = false), unlockedDest)
        }

        // Calendar, Streak, Today, and normal launcher icon ALWAYS route through full app (lock gate!)
        assertEquals(
            WidgetLaunchDestination.OpenFullApp(DiaryTab.CALENDAR),
            WidgetStateMapper.resolveWidgetLaunch(WidgetStateMapper.ACTION_OPEN_ENTRIES, false, isAppLocked = true)
        )
        assertEquals(
            WidgetLaunchDestination.OpenFullApp(DiaryTab.STATS),
            WidgetStateMapper.resolveWidgetLaunch(WidgetStateMapper.ACTION_OPEN_STATS, false, isAppLocked = true)
        )
        assertEquals(
            WidgetLaunchDestination.OpenFullApp(DiaryTab.TODAY),
            WidgetStateMapper.resolveWidgetLaunch(WidgetStateMapper.ACTION_OPEN_TODAY, false, isAppLocked = true)
        )
        assertEquals(
            WidgetLaunchDestination.OpenFullApp(DiaryTab.TODAY),
            WidgetStateMapper.resolveWidgetLaunch(null, hasOpenTodayExtra = true, isAppLocked = true)
        )
        assertEquals(
            WidgetLaunchDestination.OpenFullApp(null),
            WidgetStateMapper.resolveWidgetLaunch(null, hasOpenTodayExtra = false, isAppLocked = true)
        )
    }
}
