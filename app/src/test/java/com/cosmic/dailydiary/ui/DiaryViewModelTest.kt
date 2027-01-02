package com.cosmic.dailydiary.ui

import android.content.Context
import com.cosmic.dailydiary.data.ActivityCategory
import com.cosmic.dailydiary.data.AppThemeStyle
import com.cosmic.dailydiary.data.BackupManager
import com.cosmic.dailydiary.data.DefaultActivities
import com.cosmic.dailydiary.data.DefaultMoods
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.FakeSharedPreferences
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.MoodEntity
import com.cosmic.dailydiary.data.PreferencesManager
import com.cosmic.dailydiary.data.ThemeMode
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
        DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        assertEquals(DefaultActivities.list.size, dao.getActivityCount())
        assertTrue(prefs.defaultActivitiesSeeded)
    }

    @Test
    fun saveAndEditEntry_persistsChangesAndRefusesToResurrectDeletedEntry() = runTest {
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)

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
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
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
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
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
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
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
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        val nextDay = LocalDate.now().plusDays(1)

        vm.refreshCurrentDate(nextDay)
        assertEquals(nextDay, vm.composer.value.date)

        val dayAfter = nextDay.plusDays(1)
        vm.updateNote("Work in progress")
        vm.refreshCurrentDate(dayAfter)
        assertEquals(nextDay, vm.composer.value.date)
        assertEquals("Work in progress", vm.composer.value.note)
    }

    @Test
    fun init_seedsDefaultMoodsOnce() = runTest {
        assertFalse(prefs.defaultMoodsSeeded)
        DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        assertEquals(5, dao.getMoodCount())
        assertTrue(prefs.defaultMoodsSeeded)
    }

    @Test
    fun customMoodsCrud_preventsArchivingLastMoodAndResetsDeletedSelection() = runTest {
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        val initialMoods = dao.getAllMoodsOnce()
        // Archive first 4, leaving 1 active
        initialMoods.take(4).forEach { vm.setMoodArchived(it, true) }
        assertEquals(1, dao.getAllMoodsOnce().count { !it.isArchived })

        // Trying to archive the last active mood must be blocked
        val lastActive = dao.getAllMoodsOnce().first { !it.isArchived }
        vm.setMoodArchived(lastActive, true)
        assertEquals(1, dao.getAllMoodsOnce().count { !it.isArchived })

        // Save custom mood, select it, delete it -> clears selection
        val custom = com.cosmic.dailydiary.data.MoodEntity(
            key = "MOOD_ZEN",
            level = 4,
            label = "Zen",
            iconKey = "spa",
            colorHex = 0xFF2EC4B6L,
            secondaryColorHex = 0xFF80E5DCL,
            isDefault = false,
            sortOrder = 0
        )
        vm.saveMood(custom)
        val savedCustom = dao.getAllMoodsOnce().first { it.key == "MOOD_ZEN" }
        vm.selectMoodEntity(savedCustom)
        assertEquals("MOOD_ZEN", vm.composer.value.selectedMoodKey)

        vm.deleteMood(savedCustom)
        assertEquals("", vm.composer.value.selectedMoodKey)
        assertNull(vm.composer.value.selectedMood)
        assertTrue(dao.getAllMoodsOnce().none { it.key == "MOOD_ZEN" })
    }

    @Test
    fun updateAndArchiveActivity_persistsChangesAndClearsArchivedSelection() = runTest {
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        val sleep = dao.getAllActivitiesOnce().first { it.key == "SLEEP" }
        vm.toggleActivity(sleep.key)
        assertTrue(sleep.key in vm.composer.value.selectedActivityKeys)

        vm.updateActivity(sleep.copy(label = "  Restful Sleep  ", emoji = "🛌"))
        assertEquals("Restful Sleep", dao.getAllActivitiesOnce().first { it.key == "SLEEP" }.label)

        vm.setActivityArchived(sleep, true)
        assertTrue(dao.getAllActivitiesOnce().first { it.key == "SLEEP" }.isArchived)
        assertFalse(sleep.key in vm.composer.value.selectedActivityKeys)
    }

    @Test
    fun applyTemplate_appendsOrReplacesExistingNoteProperly() = runTest {
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        vm.updateNote("Morning coffee")
        vm.applyTemplate(com.cosmic.dailydiary.data.WritingTemplate.GRATITUDE, replaceExisting = false)
        assertTrue(vm.composer.value.note.startsWith("Morning coffee\n\n1."))
        assertEquals(com.cosmic.dailydiary.data.WritingTemplate.GRATITUDE, vm.composer.value.selectedTemplate)

        vm.applyTemplate(com.cosmic.dailydiary.data.WritingTemplate.NIGHT, replaceExisting = true)
        assertEquals(com.cosmic.dailydiary.data.WritingTemplate.NIGHT.starterText, vm.composer.value.note)
    }

    @Test
    fun computeGoalProgress_handlesDailyAndWeeklyTargetsAndStreaks() {
        val today = LocalDate.of(2026, 12, 30) // Wednesday
        val dailyGoal = com.cosmic.dailydiary.data.GoalEntity(
            id = "G_DAILY",
            title = "Hydrate 2x",
            activityKey = "WATER",
            period = com.cosmic.dailydiary.data.GoalPeriod.DAILY.name,
            targetCount = 2
        )
        val weeklyGoal = com.cosmic.dailydiary.data.GoalEntity(
            id = "G_WEEKLY",
            title = "Run 3 days/week",
            activityKey = "EXERCISE",
            period = com.cosmic.dailydiary.data.GoalPeriod.WEEKLY.name,
            targetCount = 3
        )
        val entries = listOf(
            DiaryEntry(date = "2026-12-30", moodLevel = 4, activitiesCsv = "WATER,EXERCISE", prompt = "", note = "", createdAt = 1),
            DiaryEntry(date = "2026-12-30", moodLevel = 5, activitiesCsv = "WATER", prompt = "", note = "", createdAt = 2),
            DiaryEntry(date = "2026-12-29", moodLevel = 4, activitiesCsv = "WATER,WATER,EXERCISE", prompt = "", note = "", createdAt = 3),
            DiaryEntry(date = "2026-12-28", moodLevel = 4, activitiesCsv = "EXERCISE", prompt = "", note = "", createdAt = 4), // Mon same week
            DiaryEntry(date = "2026-12-23", moodLevel = 4, activitiesCsv = "EXERCISE", prompt = "", note = "", createdAt = 5), // Last week
            DiaryEntry(date = "2026-12-22", moodLevel = 4, activitiesCsv = "EXERCISE", prompt = "", note = "", createdAt = 6),
            DiaryEntry(date = "2026-12-21", moodLevel = 4, activitiesCsv = "EXERCISE", prompt = "", note = "", createdAt = 7)
        )

        val results = DiaryViewModel.computeGoalProgress(listOf(dailyGoal, weeklyGoal), entries, DefaultActivities.list, today)
        val daily = results.first { it.goal.id == "G_DAILY" }
        assertEquals(2, daily.completedCount)
        assertTrue(daily.isCompletedThisPeriod)
        assertTrue(daily.isLoggedToday)
        assertEquals(1, daily.currentStreak) // Dec 29 only had 1 entry containing WATER

        val weekly = results.first { it.goal.id == "G_WEEKLY" }
        assertEquals(3, weekly.completedCount)
        assertTrue(weekly.isCompletedThisPeriod)
        assertEquals(2, weekly.currentStreak) // Current week + previous week both >= 3 distinct days
    }

    @Test
    fun filterEntries_matchesKeywordMoodActivityAndDateFilters() {
        val activities = mapOf(
            "MUSIC" to DefaultActivities.list.first { it.key == "MUSIC" }
        )
        val moods = mapOf(
            "FLOW" to com.cosmic.dailydiary.data.MoodEntity("FLOW", 5, "In Flow", "awesome", 0xFFFF8C42L, 0xFFFFD166L)
        )
        val e1 = DiaryEntry(id = 1, date = "2026-12-30", moodLevel = 5, activitiesCsv = "MUSIC", prompt = "Space?", note = "Jazz night", customMoodKey = "FLOW")
        val e2 = DiaryEntry(id = 2, date = "2026-12-29", moodLevel = 2, activitiesCsv = "WORK", prompt = "Tired?", note = "Bug hunt")

        assertEquals(listOf(e1), DiaryViewModel.filterEntries(listOf(e1, e2), "jazz", null, null, null, activities, moods))
        assertEquals(listOf(e1), DiaryViewModel.filterEntries(listOf(e1, e2), "in flow", null, null, null, activities, moods))
        assertEquals(listOf(e1), DiaryViewModel.filterEntries(listOf(e1, e2), "music", 5, "MUSIC", LocalDate.of(2026, 12, 30), activities, moods))
        assertEquals(listOf(e2), DiaryViewModel.filterEntries(listOf(e1, e2), "bug", 2, null, null, activities, moods))
        assertTrue(DiaryViewModel.filterEntries(listOf(e1, e2), "jazz", 2, null, null, activities, moods).isEmpty())
    }

    @Test
    fun quickLogGoal_togglesActivityAndCreatesCheckInWhenMissing() = runTest {
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        val goal = com.cosmic.dailydiary.data.GoalEntity(
            id = "G1",
            title = "Meditate daily",
            activityKey = "MEDITATE",
            period = com.cosmic.dailydiary.data.GoalPeriod.DAILY.name,
            targetCount = 1
        )
        vm.quickLogGoal(goal)
        val created = dao.getEntriesByDate(LocalDate.now().toString()).single()
        assertTrue("MEDITATE" in created.activityKeys)

        // Second quick-log toggles it off
        vm.quickLogGoal(goal)
        val updated = dao.getEntriesByDate(LocalDate.now().toString()).single()
        assertFalse("MEDITATE" in updated.activityKeys)
    }

    @Test
    fun migrateLegacyReminder_importsEnabledLegacyReminderIntoRoomOnce() = runTest {
        prefs.reminderEnabled = true
        prefs.reminderHour = 8
        prefs.reminderMinute = 45
        DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)

        val reminders = dao.getAllRemindersOnce()
        assertEquals(1, reminders.size)
        assertEquals(8, reminders.single().hour)
        assertEquals(45, reminders.single().minute)
        assertTrue(reminders.single().isEnabled)
        assertTrue(prefs.legacyReminderMigrated)
    }

    @Test
    fun tagsInComposer_mergesInlineHashtagsOnSaveAndRestoresOnEdit() = runTest {
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        vm.selectMood(Mood.RAD)
        vm.addTag("#Gratitude")
        vm.toggleTag("wins")
        vm.toggleTag("wins") // off
        vm.toggleTag("focus") // on
        vm.updateNote("Great morning walk #health and #gratitude!")
        vm.saveEntry()

        val saved = dao.getAllEntriesOnce().single()
        assertEquals("gratitude,focus,health", saved.tagsCsv)
        assertTrue(vm.composer.value.selectedTags.isEmpty())

        vm.startEditing(saved)
        assertEquals(setOf("gratitude", "focus", "health"), vm.composer.value.selectedTags)
        vm.removeTag("focus")
        vm.saveEntry()
        assertEquals("gratitude,health", dao.getEntryById(saved.id)!!.tagsCsv)
    }

    @Test
    fun filterEntries_supportsTagFilterHashQueryAndLegacyInlineHashtags() {
        val e1 = DiaryEntry(
            id = 1,
            date = "2027-01-01",
            moodLevel = 5,
            activitiesCsv = "",
            prompt = "Prompt A",
            note = "Evening walk",
            tagsCsv = "gratitude,walk"
        )
        val e2 = DiaryEntry(
            id = 2,
            date = "2026-12-30",
            moodLevel = 3,
            activitiesCsv = "",
            prompt = "Prompt B",
            note = "Legacy note with #travel and #coffee",
            tagsCsv = ""
        )

        assertEquals(listOf(e1), DiaryViewModel.filterEntries(listOf(e1, e2), "", null, null, null, emptyMap(), emptyMap(), tagFilter = "gratitude"))
        assertEquals(listOf(e2), DiaryViewModel.filterEntries(listOf(e1, e2), "", null, null, null, emptyMap(), emptyMap(), tagFilter = "#TRAVEL"))
        assertEquals(listOf(e2), DiaryViewModel.filterEntries(listOf(e1, e2), "#coffee", null, null, null, emptyMap(), emptyMap()))
        assertEquals(listOf(e1), DiaryViewModel.filterEntries(listOf(e1, e2), "walk", 5, null, null, emptyMap(), emptyMap(), tagFilter = "gratitude"))
        assertTrue(DiaryViewModel.filterEntries(listOf(e1, e2), "", 2, null, null, emptyMap(), emptyMap(), tagFilter = "gratitude").isEmpty())
    }

    @Test
    fun smartReminderSettings_persistSeparatelyFromLegacyReminderPrefs() = runTest {
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        assertFalse(vm.smartReminderEnabled.value)
        assertEquals(21, vm.smartReminderHour.value)
        assertEquals(0, vm.smartReminderMinute.value)

        vm.setSmartReminderTime(20, 15)
        vm.setSmartReminderEnabled(true)

        assertTrue(vm.smartReminderEnabled.value)
        assertTrue(prefs.smartReminderEnabled)
        assertEquals(20, prefs.smartReminderHour)
        assertEquals(15, prefs.smartReminderMinute)
        assertFalse(prefs.reminderEnabled)
    }

    @Test
    fun mediaAttachments_allowUnlimitedPhotosPersistAudioDictationAndCleanUpAudioOrphans() = runTest {
        val audioDir = java.io.File(context.filesDir, "media/audio").apply { mkdirs() }
        val memo1 = java.io.File(audioDir, "memo_1.m4a").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val memo2 = java.io.File(audioDir, "memo_2.m4a").apply { writeBytes(byteArrayOf(4, 5, 6)) }

        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        vm.selectMood(Mood.GOOD)
        vm.updateNote("Started typing.")
        vm.appendDictatedText("Then dictated a thought.")
        vm.addPhotos(listOf("p1.jpg", "p2.jpg", "p3.jpg", "p4.jpg", "p5.jpg", "p1.jpg"))
        vm.setAudioMemo("memo_1.m4a", 12_300L)
        vm.saveEntry()

        val saved = dao.getAllEntriesOnce().single()
        assertEquals("Started typing. Then dictated a thought.", saved.note)
        assertEquals(listOf("p1.jpg", "p2.jpg", "p3.jpg", "p4.jpg", "p5.jpg"), saved.photoPaths)
        assertEquals("memo_1.m4a", saved.audioMemoPath)
        assertEquals(12_300L, saved.audioDurationMs)
        assertTrue(vm.composer.value.attachedPhotos.isEmpty())
        assertEquals("", vm.composer.value.audioMemoPath)
        assertEquals(0L, vm.composer.value.audioDurationMs)

        // Edit entry: replace memo_1 with memo_2 and remove p3 -> memo_1 deleted once saved
        vm.startEditing(saved)
        assertEquals("memo_1.m4a", vm.composer.value.audioMemoPath)
        assertEquals(listOf("p1.jpg", "p2.jpg", "p3.jpg", "p4.jpg", "p5.jpg"), vm.composer.value.attachedPhotos)
        vm.removePhoto("p3.jpg")
        vm.setAudioMemo("memo_2.m4a", 5_400L)
        assertTrue("DB-referenced memo_1 should stay until save or cancel", memo1.exists())
        vm.saveEntry()

        val updated = dao.getEntryById(saved.id)!!
        assertEquals(listOf("p1.jpg", "p2.jpg", "p4.jpg", "p5.jpg"), updated.photoPaths)
        assertEquals("memo_2.m4a", updated.audioMemoPath)
        assertEquals(5_400L, updated.audioDurationMs)
        // Dispatchers.IO runs outside runTest virtual clock; poll briefly for file deletion
        var waited = 0
        while (memo1.exists() && waited < 100) {
            Thread.sleep(10L)
            waited++
        }
        assertFalse(memo1.exists())
        assertTrue(memo2.exists())

        // Soft-delete entry -> moves to Trash, keeps memo_2 intact on disk!
        vm.deleteEntry(updated)
        assertTrue(dao.getAllEntriesOnce().isEmpty())
        assertEquals(1, dao.getTrashedEntriesOnce().size)
        assertTrue(memo2.exists())

        // Restore entry -> back in active list, memo_2 still intact
        vm.restoreFromTrash(dao.getTrashedEntriesOnce().single())
        assertEquals(1, dao.getAllEntriesOnce().size)
        assertTrue(dao.getTrashedEntriesOnce().isEmpty())
        assertTrue(memo2.exists())

        // Permanent delete -> row gone and memo_2 cleaned up
        vm.deleteEntryPermanently(dao.getAllEntriesOnce().single())
        waited = 0
        while (memo2.exists() && waited < 100) {
            Thread.sleep(10L)
            waited++
        }
        assertFalse(memo2.exists())
        assertTrue(dao.getAllEntriesIncludingTrashOnce().isEmpty())
    }

    @Test
    fun trashBin_autoPurgeAndEmptyTrashCleanOnlyExpiredOrTrashedAndKeepActiveMedia() = runTest {
        val audioDir = java.io.File(context.filesDir, "media/audio").apply { mkdirs() }
        val activeMemo = java.io.File(audioDir, "active.m4a").apply { writeBytes(byteArrayOf(1)) }
        val freshTrashMemo = java.io.File(audioDir, "fresh.m4a").apply { writeBytes(byteArrayOf(2)) }
        val expiredTrashMemo = java.io.File(audioDir, "expired.m4a").apply { writeBytes(byteArrayOf(3)) }

        val now = System.currentTimeMillis()
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        dao.insertAllEntries(
            listOf(
                DiaryEntry(date = "2027-01-01", moodLevel = 5, activitiesCsv = "", prompt = "", note = "active", audioMemoPath = "active.m4a", deletedAt = null),
                DiaryEntry(date = "2026-12-20", moodLevel = 3, activitiesCsv = "", prompt = "", note = "fresh", audioMemoPath = "fresh.m4a", deletedAt = now - 5L * com.cosmic.dailydiary.data.TrashUtils.DAY_MS),
                DiaryEntry(date = "2026-11-01", moodLevel = 2, activitiesCsv = "", prompt = "", note = "expired", audioMemoPath = "expired.m4a", deletedAt = now - 31L * com.cosmic.dailydiary.data.TrashUtils.DAY_MS)
            )
        )

        val purged = vm.purgeExpiredTrashInternal(nowMs = now)
        assertEquals(1, purged)
        assertFalse(expiredTrashMemo.exists())
        assertTrue(freshTrashMemo.exists())
        assertTrue(activeMemo.exists())
        assertEquals(listOf("active"), dao.getAllEntriesOnce().map { it.note })
        assertEquals(listOf("fresh"), dao.getTrashedEntriesOnce().map { it.note })

        vm.emptyTrash()
        var waited = 0
        while (freshTrashMemo.exists() && waited < 100) {
            Thread.sleep(10L)
            waited++
        }
        assertFalse(freshTrashMemo.exists())
        assertTrue(activeMemo.exists())
        assertTrue(dao.getTrashedEntriesOnce().isEmpty())
        assertEquals(1, dao.getAllEntriesOnce().size)
    }

    @Test
    fun screenPrivacyToggle_persistsInPreferencesAndStateFlow() = runTest {
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        assertFalse(vm.screenPrivacyEnabled.value)
        assertFalse(prefs.screenPrivacyEnabled)

        vm.setScreenPrivacyEnabled(true)
        assertTrue(vm.screenPrivacyEnabled.value)
        assertTrue(prefs.screenPrivacyEnabled)

        vm.setScreenPrivacyEnabled(false)
        assertFalse(vm.screenPrivacyEnabled.value)
        assertFalse(prefs.screenPrivacyEnabled)
    }

    @Test
    fun externalDiaryImport_mergesWithoutOverwritingAndRespectsSkipDuplicates() = runTest {
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        val existing = DiaryEntry(
            date = "2026-12-30",
            moodLevel = 4,
            activitiesCsv = "SLEEP",
            prompt = "Keep me!",
            note = "Existing diary note",
            createdAt = 100L
        )
        dao.upsertEntry(existing)

        val csv = """
            full_date,date,weekday,time,mood,activities,note_title,note
            2026-12-30,Dec 30,Wednesday,10:00,good,walk,,existing   diary note
            2026-12-31,Dec 31,Thursday,21:00,rad,music | friends,NYE,Countdown fun!
        """.trimIndent()

        val staged1 = vm.stageExternalImport(
            inputStream = java.io.ByteArrayInputStream(csv.toByteArray(Charsets.UTF_8)),
            fileName = "daylio.csv"
        ).getOrThrow()
        try {
            assertEquals(com.cosmic.dailydiary.data.ExternalImportSource.DAYLIO, staged1.preview.detectedSource)
            assertEquals(2, staged1.preview.entryCount)
            assertEquals(1, staged1.preview.duplicateCount)

            val progresses = mutableListOf<Float>()
            val summary = vm.commitExternalImport(staged1, skipDuplicates = true) { p ->
                progresses.add(p.fraction)
            }.getOrThrow()
            assertEquals(1, summary.importedEntries)
            assertEquals(1, summary.skippedDuplicates)
            assertEquals(1f, progresses.last(), 0.001f)
        } finally {
            staged1.close()
        }

        // Existing entry must remain untouched and merged alongside the new NYE entry
        val afterSkip = dao.getAllEntriesOnce()
        assertEquals(2, afterSkip.size)
        assertTrue(afterSkip.any { it.note == "Existing diary note" && it.prompt == "Keep me!" && it.activitiesCsv == "SLEEP" })
        assertTrue(afterSkip.any { it.note == "NYE\n\nCountdown fun!" && it.tagsCsv == "music,friends" })

        // Re-import with skipDuplicates = false -> keeps duplicates (adds 2 more)
        val staged2 = vm.stageExternalImport(
            inputStream = java.io.ByteArrayInputStream(csv.toByteArray(Charsets.UTF_8)),
            fileName = "daylio.csv"
        ).getOrThrow()
        try {
            assertEquals(2, staged2.preview.duplicateCount)
            val summaryKeep = vm.commitExternalImport(staged2, skipDuplicates = false).getOrThrow()
            assertEquals(2, summaryKeep.importedEntries)
            assertEquals(0, summaryKeep.skippedDuplicates)
        } finally {
            staged2.close()
        }
        assertEquals(4, dao.getAllEntriesOnce().size)
    }

    @Test
    fun feedbackToggles_defaultTrueAndPersistInPreferencesAndStateFlows() = runTest {
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        assertTrue(vm.hapticsEnabled.value)
        assertTrue(vm.soundEffectsEnabled.value)
        assertTrue(prefs.hapticsEnabled)
        assertTrue(prefs.soundEffectsEnabled)

        vm.setHapticsEnabled(false)
        vm.setSoundEffectsEnabled(false)
        assertFalse(vm.hapticsEnabled.value)
        assertFalse(vm.soundEffectsEnabled.value)
        assertFalse(prefs.hapticsEnabled)
        assertFalse(prefs.soundEffectsEnabled)

        vm.setHapticsEnabled(true)
        vm.setSoundEffectsEnabled(true)
        assertTrue(vm.hapticsEnabled.value)
        assertTrue(vm.soundEffectsEnabled.value)
    }

    @Test
    fun resetGeneralSettings_preservesPinBiometricsCustomMoodsTrashAndDiaryEntries() = runTest {
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        // Seed diary entry, trashed entry, and custom mood
        val activeEntry = DiaryEntry(
            id = 1L,
            date = LocalDate.now().toString(),
            moodLevel = 5,
            customMoodKey = "MOOD_ZEN",
            activitiesCsv = "STUDY",
            prompt = "Prompt",
            note = "Active note"
        )
        val trashedEntry = DiaryEntry(
            id = 2L,
            date = LocalDate.now().minusDays(2).toString(),
            moodLevel = 2,
            activitiesCsv = "",
            prompt = "",
            note = "Trashed note",
            deletedAt = System.currentTimeMillis()
        )
        dao.upsertEntry(activeEntry)
        dao.upsertEntry(trashedEntry)
        val customMood = MoodEntity(
            key = "MOOD_ZEN",
            level = 4,
            label = "Zen",
            iconKey = "spa",
            colorHex = 0xFF2EC4B6L,
            secondaryColorHex = 0xFF80E5DCL,
            isDefault = false,
            sortOrder = 20
        )
        dao.upsertMood(customMood)

        // Mutate general preferences AND security preferences
        vm.setThemeStyle(AppThemeStyle.AMOLED_DARK)
        vm.setThemeMode(ThemeMode.DARK)
        vm.setScreenPrivacyEnabled(true)
        vm.setHapticsEnabled(false)
        vm.setSoundEffectsEnabled(false)
        vm.setSmartReminderTime(8, 45)
        vm.setSmartReminderEnabled(true)
        vm.setAutoBackupEnabled(false)
        prefs.setPin("5678")
        vm.setBiometricEnabled(true)

        vm.resetGeneralSettings()

        // General preferences restored to defaults
        assertEquals(AppThemeStyle.MATERIAL_YOU, vm.themeStyle.value)
        assertEquals(ThemeMode.SYSTEM, vm.themeMode.value)
        assertFalse(vm.screenPrivacyEnabled.value)
        assertTrue(vm.hapticsEnabled.value)
        assertTrue(vm.soundEffectsEnabled.value)
        assertFalse(vm.smartReminderEnabled.value)
        assertEquals(21, vm.smartReminderHour.value)
        assertEquals(0, vm.smartReminderMinute.value)
        assertTrue(vm.backupStatus.value.autoBackupEnabled)

        // Security, custom moods, trash, and entries remain untouched
        assertTrue(prefs.pinEnabled)
        assertTrue(prefs.verifyPin("5678"))
        assertTrue(vm.biometricEnabled.value)
        assertTrue(prefs.biometricEnabled)
        assertTrue(dao.getAllMoodsOnce().any { it.key == "MOOD_ZEN" && it.label == "Zen" })
        assertEquals(1, dao.getAllEntriesOnce().size)
        assertEquals(1, dao.getTrashedEntriesOnce().size)
    }

    @Test
    fun resetMoods_individualAndAll_restoreDefaultsWithoutBreakingEntriesOrCustomMoods() = runTest {
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        val entryRad = DiaryEntry(
            id = 10L,
            date = "2027-01-01",
            moodLevel = 5,
            customMoodKey = "RAD",
            activitiesCsv = "MUSIC",
            prompt = "",
            note = "Referenced RAD"
        )
        val entryCustom = DiaryEntry(
            id = 11L,
            date = "2027-01-02",
            moodLevel = 4,
            customMoodKey = "MOOD_COZY",
            activitiesCsv = "",
            prompt = "",
            note = "Referenced custom mood"
        )
        dao.upsertEntry(entryRad)
        dao.upsertEntry(entryCustom)

        val customMood = MoodEntity(
            key = "MOOD_COZY",
            level = 4,
            label = "Cozy",
            iconKey = "spa",
            colorHex = 0xFF81B29AL,
            secondaryColorHex = 0xFFB5D4C5L,
            isDefault = false,
            sortOrder = 50
        )
        dao.upsertMood(customMood)

        // Modify two built-in moods (RAD renamed/recolored, GOOD archived/renamed)
        val radDefault = DefaultMoods.defaultForKey("RAD")!!
        val goodDefault = DefaultMoods.defaultForKey("GOOD")!!
        val modifiedRad = radDefault.copy(label = "Epic", colorHex = 0xFF5E60CEL, isArchived = true)
        val modifiedGood = goodDefault.copy(label = "Chill", cosmicTag = "Calm")
        dao.upsertMood(modifiedRad)
        dao.upsertMood(modifiedGood)

        assertTrue(DefaultMoods.isModifiedDefault(modifiedRad))
        assertTrue(DefaultMoods.isModifiedDefault(modifiedGood))
        assertFalse(DefaultMoods.isModifiedDefault(radDefault))
        assertFalse(DefaultMoods.isModifiedDefault(customMood))

        // 1. Individual reset restores only RAD; GOOD stays modified
        vm.resetMoodToDefault("RAD")
        val afterSingle = dao.getAllMoodsOnce().associateBy { it.key }
        assertEquals(radDefault, afterSingle["RAD"])
        assertEquals("Chill", afterSingle["GOOD"]?.label)
        assertEquals("Cozy", afterSingle["MOOD_COZY"]?.label)

        // 2. Full reset restores all built-in moods while preserving custom mood & all entries
        vm.resetAllDefaultMoods()
        val afterAll = dao.getAllMoodsOnce().associateBy { it.key }
        DefaultMoods.list.forEach { expected ->
            assertEquals(expected, afterAll[expected.key])
        }
        assertEquals(customMood, afterAll["MOOD_COZY"])
        assertEquals(listOf(entryCustom, entryRad).map { it.id }.toSet(), dao.getAllEntriesOnce().map { it.id }.toSet())
        assertEquals("RAD", dao.getEntryById(10L)?.customMoodKey)
        assertEquals("MOOD_COZY", dao.getEntryById(11L)?.customMoodKey)
    }

    @Test
    fun calendarSelectionAndEntriesDisplay_defaultToTodaySwitchToMultiDateOnSearchOrFilterAndReturnOnClear() = runTest {
        val today = LocalDate.now()
        val vm = DiaryViewModel(dao, prefs, context, ioDispatcher = testDispatcher)
        assertEquals(today, vm.selectedCalendarDate.value)

        // Tapping the same date stays selected (never clears to null / "all entries")
        val pastDate = today.minusDays(5)
        vm.selectCalendarDate(pastDate)
        assertEquals(pastDate, vm.selectedCalendarDate.value)
        vm.selectCalendarDate(pastDate)
        assertEquals(pastDate, vm.selectedCalendarDate.value)

        // Jump to today restores both date and month
        vm.jumpToToday()
        assertEquals(today, vm.selectedCalendarDate.value)
        assertEquals(java.time.YearMonth.from(today), vm.displayedMonth.value)

        // "Write for this day" opens a fresh composer targeting that past date
        vm.startNewEntryForDate(pastDate)
        assertEquals(pastDate, vm.composer.value.date)
        assertEquals(null, vm.composer.value.editingEntryId)

        // Smart Entries display: single selected date by default vs multi-date during search/filter
        val eToday = DiaryEntry(
            id = 1L,
            date = "2027-01-02",
            moodLevel = 5,
            activitiesCsv = "STUDY",
            prompt = "",
            note = "Morning coffee #focus",
            tagsCsv = "focus"
        )
        val eYesterday = DiaryEntry(
            id = 2L,
            date = "2027-01-01",
            moodLevel = 5,
            activitiesCsv = "MUSIC",
            prompt = "",
            note = "Evening coffee #relax",
            tagsCsv = "relax"
        )
        val eLastWeek = DiaryEntry(
            id = 3L,
            date = "2026-12-26",
            moodLevel = 2,
            activitiesCsv = "WORK",
            prompt = "",
            note = "Busy deadline #focus",
            tagsCsv = "focus"
        )
        val all = listOf(eToday, eYesterday, eLastWeek)
        val selected = LocalDate.of(2027, 1, 2)

        // Default (no search/filter): strictly selected date only
        val defaultResult = DiaryViewModel.resolveEntriesDisplay(
            entries = all,
            query = "",
            moodFilterLevel = null,
            activityFilterKey = null,
            selectedDate = selected,
            activityMap = emptyMap(),
            moodMap = emptyMap()
        )
        assertFalse(defaultResult.isMultiDateSearchActive)
        assertEquals(listOf(eToday), defaultResult.entries)

        // Keyword search: multi-date matches
        val searchResult = DiaryViewModel.resolveEntriesDisplay(
            entries = all,
            query = "coffee",
            moodFilterLevel = null,
            activityFilterKey = null,
            selectedDate = selected,
            activityMap = emptyMap(),
            moodMap = emptyMap()
        )
        assertTrue(searchResult.isMultiDateSearchActive)
        assertEquals(listOf(eToday, eYesterday), searchResult.entries)

        // #tag filter: multi-date matches
        val tagResult = DiaryViewModel.resolveEntriesDisplay(
            entries = all,
            query = "",
            moodFilterLevel = null,
            activityFilterKey = null,
            selectedDate = selected,
            activityMap = emptyMap(),
            moodMap = emptyMap(),
            tagFilter = "focus"
        )
        assertTrue(tagResult.isMultiDateSearchActive)
        assertEquals(listOf(eToday, eLastWeek), tagResult.entries)

        // Mood filter: multi-date matches
        val moodResult = DiaryViewModel.resolveEntriesDisplay(
            entries = all,
            query = "",
            moodFilterLevel = 5,
            activityFilterKey = null,
            selectedDate = selected,
            activityMap = emptyMap(),
            moodMap = emptyMap()
        )
        assertTrue(moodResult.isMultiDateSearchActive)
        assertEquals(listOf(eToday, eYesterday), moodResult.entries)

        // Empty selected date with no filters returns empty list (triggers "Write for this day")
        val emptyDateResult = DiaryViewModel.resolveEntriesDisplay(
            entries = all,
            query = "",
            moodFilterLevel = null,
            activityFilterKey = null,
            selectedDate = LocalDate.of(2026, 12, 20),
            activityMap = emptyMap(),
            moodMap = emptyMap()
        )
        assertFalse(emptyDateResult.isMultiDateSearchActive)
        assertTrue(emptyDateResult.entries.isEmpty())
    }
}
