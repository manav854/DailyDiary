package com.cosmic.dailydiary.ui

import android.content.Context
import com.cosmic.dailydiary.data.ActivityCategory
import com.cosmic.dailydiary.data.BackupManager
import com.cosmic.dailydiary.data.DefaultActivities
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.FakeSharedPreferences
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.PreferencesManager
import com.cosmic.dailydiary.data.mockAppContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DiaryViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var prefs: PreferencesManager
    private lateinit var dao: FakeDiaryDao

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = mockAppContext(
            prefs = FakeSharedPreferences(),
            filesDir = tempFolder.newFolder("files"),
            externalDir = tempFolder.newFolder("external"),
            cacheDir = tempFolder.newFolder("cache")
        )
        prefs = PreferencesManager(context)
        prefs.autoBackupEnabled = false
        dao = FakeDiaryDao()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun init_seedsDefaultActivitiesOnceAndMarksFlag() = runTest {
        assertFalse(prefs.defaultActivitiesSeeded)
        DiaryViewModel(dao, prefs, context)
        assertEquals(DefaultActivities.list.size, dao.getActivityCount())
        assertTrue(prefs.defaultActivitiesSeeded)
    }

    @Test
    fun saveAndEditEntry_persistsChangesAndRefusesToResurrectDeletedEntry() = runTest {
        val vm = DiaryViewModel(dao, prefs, context)

        vm.selectMood(Mood.GOOD)
        vm.toggleActivity("SLEEP")
        vm.toggleActivity("SLEEP") // toggle off
        vm.toggleActivity("SLEEP") // toggle back on
        vm.updateNote("  Great day  ")
        vm.saveEntry()

        val saved = dao.getAllEntriesOnce().single()
        assertEquals(Mood.GOOD.level, saved.moodLevel)
        assertEquals("SLEEP", saved.activitiesCsv)
        assertEquals("Great day", saved.note)

        // Edit existing entry on a past date
        val pastEntry = saved.copy(date = "2026-12-20", createdAt = 555L)
        dao.upsertEntry(pastEntry)
        vm.startEditing(pastEntry)
        assertEquals(LocalDate.of(2026, 12, 20), vm.composer.value.date)
        vm.selectMood(Mood.RAD)
        vm.updateNote("Updated past note")
        vm.saveEntry()

        val updated = dao.getEntryById(pastEntry.id)!!
        assertEquals("2026-12-20", updated.date)
        assertEquals(555L, updated.createdAt)
        assertEquals(Mood.RAD.level, updated.moodLevel)
        assertEquals("Updated past note", updated.note)
        assertEquals("Entry updated!", vm.composer.value.savedBannerMessage)

        // Start editing, delete row externally, then try to save -> must not resurrect
        vm.startEditing(updated)
        dao.deleteEntry(updated)
        vm.updateNote("Ghost edit")
        vm.saveEntry()

        assertTrue(dao.getAllEntriesOnce().isEmpty())
        assertNull(vm.composer.value.editingEntryId)
        assertEquals("Entry no longer exists", vm.composer.value.savedBannerMessage)
    }

    @Test
    fun deleteEntryWhileEditing_cancelsEditMode() = runTest {
        val vm = DiaryViewModel(dao, prefs, context)
        val entry = DiaryEntry(id = 10L, date = "2026-12-28", moodLevel = 3, activitiesCsv = "", prompt = "P", note = "Bye", createdAt = 1L)
        dao.upsertEntry(entry)

        vm.startEditing(entry)
        assertEquals(10L, vm.composer.value.editingEntryId)

        vm.deleteEntry(entry)
        assertTrue(dao.getAllEntriesOnce().isEmpty())
        assertNull(vm.composer.value.editingEntryId)
        assertEquals("", vm.composer.value.note)
    }

    @Test
    fun addAndDeleteCustomActivity_generatesUniqueKeysAndCleansComposerSelection() = runTest {
        val vm = DiaryViewModel(dao, prefs, context)
        val initialCount = dao.getActivityCount()

        vm.addCustomActivity("Stargaze", "🔭", ActivityCategory.HOBBIES)
        vm.addCustomActivity("Running", "🏃", ActivityCategory.HEALTH)

        val all = dao.getAllActivitiesOnce()
        assertEquals(initialCount + 2, all.size)
        val added = all.filter { !it.isDefault }
        assertEquals(2, added.size)
        assertNotEquals(added[0].key, added[1].key)
        assertTrue(added[1].sortOrder > added[0].sortOrder)

        val target = added.first()
        vm.toggleActivity(target.key)
        assertTrue(target.key in vm.composer.value.selectedActivityKeys)

        vm.deleteActivity(target)
        assertFalse(target.key in vm.composer.value.selectedActivityKeys)
        assertEquals(initialCount + 1, dao.getActivityCount())
    }

    @Test
    fun importBackupJson_restoringTwiceDoesNotDuplicateEntries() = runTest {
        val vm = DiaryViewModel(dao, prefs, context)
        val json = BackupManager.exportToJson(
            entries = listOf(
                DiaryEntry(id = 1L, date = "2026-12-29", moodLevel = 4, activitiesCsv = "SLEEP", prompt = "P1", note = "First", createdAt = 1000L),
                DiaryEntry(id = 2L, date = "2026-12-30", moodLevel = 5, activitiesCsv = "MUSIC", prompt = "P2", note = "Second", createdAt = 2000L)
            ),
            activities = listOf(
                DefaultActivities.list.first().copy(key = "CUSTOM_A", label = "Astrophotography", isDefault = false, sortOrder = 99)
            ),
            exportedAt = 5000L
        )

        val firstRestore = vm.importBackupJson(json).getOrThrow()
        assertEquals(2 to 1, firstRestore)
        assertEquals(2, dao.getAllEntriesOnce().size)

        val secondRestore = vm.importBackupJson(json).getOrThrow()
        assertEquals(0 to 1, secondRestore)
        assertEquals(2, dao.getAllEntriesOnce().size)
    }

    @Test
    fun refreshCurrentDate_updatesIdleComposerWithoutClobberingActiveDraft() = runTest {
        val vm = DiaryViewModel(dao, prefs, context)
        val nextDay = LocalDate.now().plusDays(1)

        vm.refreshCurrentDate(nextDay)
        assertEquals(nextDay, vm.composer.value.date)

        val dayAfter = nextDay.plusDays(1)
        vm.updateNote("Work in progress")
        vm.refreshCurrentDate(dayAfter)
        assertEquals(nextDay, vm.composer.value.date)
        assertEquals("Work in progress", vm.composer.value.note)
    }
}
