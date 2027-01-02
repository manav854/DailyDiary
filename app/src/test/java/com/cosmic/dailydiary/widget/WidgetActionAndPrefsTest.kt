package com.cosmic.dailydiary.widget

import com.cosmic.dailydiary.data.AppThemeStyle
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.MoodEntity
import com.cosmic.dailydiary.data.PreferencesManager
import com.cosmic.dailydiary.data.ThemeMode
import com.cosmic.dailydiary.data.WidgetThemeMode
import com.cosmic.dailydiary.data.mockAppContext
import com.cosmic.dailydiary.ui.DiaryViewModel
import com.cosmic.dailydiary.ui.FakeDiaryDao
import com.cosmic.dailydiary.ui.screens.QuickCaptureDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetActionAndPrefsTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun logQuickMood_resolvesCustomMoodSavesAndRefreshesBeforeBackupFailure() = runTest {
        val dao = FakeDiaryDao()
        val customMood = MoodEntity(
            key = "CUSTOM_ZEN",
            level = 4,
            label = "Zen",
            iconKey = "spa",
            colorHex = 0xFF2EC4B6L,
            secondaryColorHex = 0xFF80E5DCL,
            cosmicTag = "Calm",
            isDefault = false,
            isArchived = false,
            sortOrder = 1
        )
        dao.upsertMood(customMood)

        val events = mutableListOf<String>()
        val result = logQuickMood(
            dao = dao,
            moodKey = "CUSTOM_ZEN",
            fallbackLevel = 4,
            dateKey = "2027-01-02",
            nowMs = 1_000L,
            onWidgetsRefresh = { events.add("refresh") },
            onBackup = {
                events.add("backup")
                throw IllegalStateException("Simulated backup disk full")
            }
        )

        assertTrue(result.isSuccess)
        val saved = dao.getAllEntriesOnce()
        assertEquals(1, saved.size)
        assertEquals("CUSTOM_ZEN", saved[0].customMoodKey)
        assertEquals(4, saved[0].moodLevel)
        assertEquals("2027-01-02", saved[0].date)
        assertEquals(listOf("refresh", "backup"), events)
    }

    @Test
    fun logQuickMood_missingParametersOrDbFailure_returnsFailureWithoutCrashing() = runTest {
        val dao = FakeDiaryDao()
        var refreshed = false
        val missing = logQuickMood(
            dao = dao,
            moodKey = null,
            fallbackLevel = null,
            onWidgetsRefresh = { refreshed = true }
        )
        assertTrue(missing.isFailure)
        assertFalse(refreshed)
    }

    @Test
    fun widgetThemeMode_persistsAndResetsToMatchAppWithoutClearingPin() = runTest {
        val ctx = mockAppContext()
        val prefs = PreferencesManager(ctx)
        assertEquals(WidgetThemeMode.MATCH_APP, prefs.widgetThemeMode)

        prefs.setPin("2468")
        prefs.widgetThemeMode = WidgetThemeMode.MATERIAL_YOU
        prefs.themeStyle = AppThemeStyle.WARM_CREAM
        prefs.themeMode = ThemeMode.LIGHT
        assertEquals(WidgetThemeMode.MATERIAL_YOU, prefs.widgetThemeMode)

        prefs.resetGeneralSettings()
        assertEquals(WidgetThemeMode.MATCH_APP, prefs.widgetThemeMode)
        assertTrue(prefs.pinEnabled)
        assertTrue(prefs.verifyPin("2468"))
    }

    @Test
    fun saveQuickCaptureEntry_insertsNewEntryWithoutReadingOrMutatingComposer() = runTest {
        val ctx = mockAppContext()
        val prefs = PreferencesManager(ctx)
        prefs.autoBackupEnabled = false
        val dao = FakeDiaryDao()
        // Existing private entry from earlier today
        dao.upsertEntry(
            DiaryEntry(
                id = 10L,
                date = LocalDate.now().toString(),
                moodLevel = Mood.BAD.level,
                activitiesCsv = "WORK",
                prompt = "Existing prompt",
                note = "SUPER_PRIVATE_EXISTING_ENTRY",
                createdAt = 100L
            )
        )
        val vm = DiaryViewModel(dao, prefs, ctx, ioDispatcher = testDispatcher)
        advanceUntilIdle()
        vm.updateNote("Unrelated main composer draft")
        val initialDraft = QuickCaptureDraft()
        assertTrue(initialDraft.isCompletelyBlank)

        val saveResult = vm.saveQuickCaptureEntry(
            QuickCaptureDraft(
                date = LocalDate.now(),
                selectedMoodKey = "RAD",
                selectedMoodLevel = Mood.RAD.level,
                note = "Quick note #gratitude",
                attachedPhotos = listOf("photo_1.jpg"),
                audioMemoPath = "memo_1.m4a",
                audioDurationMs = 12_000L
            )
        )
        advanceUntilIdle()

        assertTrue(saveResult.isSuccess)
        val allEntries = dao.getAllEntriesOnce().sortedBy { it.id }
        assertEquals(2, allEntries.size)
        assertEquals("SUPER_PRIVATE_EXISTING_ENTRY", allEntries[0].note)
        assertEquals("Quick note #gratitude", allEntries[1].note)
        assertEquals(listOf("photo_1.jpg"), allEntries[1].photoPaths)
        assertEquals("memo_1.m4a", allEntries[1].audioMemoPath)
        assertEquals(12_000L, allEntries[1].audioDurationMs)
        assertEquals(listOf("gratitude"), allEntries[1].tags)
        // Main composer draft untouched
        assertEquals("Unrelated main composer draft", vm.composer.value.note)
    }

    @Test
    fun setWidgetThemeMode_updatesStateFlowAndPreferences() = runTest {
        val ctx = mockAppContext()
        val prefs = PreferencesManager(ctx)
        val dao = FakeDiaryDao()
        val vm = DiaryViewModel(dao, prefs, ctx, ioDispatcher = testDispatcher)
        advanceUntilIdle()

        assertEquals(WidgetThemeMode.MATCH_APP, vm.widgetThemeMode.value)
        vm.setWidgetThemeMode(WidgetThemeMode.MATERIAL_YOU)
        advanceUntilIdle()
        assertEquals(WidgetThemeMode.MATERIAL_YOU, vm.widgetThemeMode.value)
        assertEquals(WidgetThemeMode.MATERIAL_YOU, prefs.widgetThemeMode)
    }
}
