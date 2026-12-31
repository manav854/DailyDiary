package com.cosmic.dailydiary.data

import com.cosmic.dailydiary.ui.FakeDiaryDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Contract tests covering [DiaryDao] semantics against the faithful in-memory [FakeDiaryDao].
 * Note: In-memory Room/SQLite execution and `DiaryDatabase.MIGRATION_1_2` verification require
 * Robolectric or instrumented `androidTest`, because Maven Central returned HTTP 429
 * ("per-IP download limit for this file") for `org.robolectric:nativeruntime-dist-compat:1.0.16`.
 */
class DiaryDaoTest {

    private lateinit var dao: DiaryDao

    @Before
    fun setUp() {
        dao = FakeDiaryDao()
    }

    @Test
    fun upsertAndQueryEntries_ordersMultiplePerDayByDateDescThenCreatedAtDesc() = runTest {
        val oldEntryId = dao.upsertEntry(
            DiaryEntry(date = "2026-12-28", moodLevel = 3, activitiesCsv = "WORK", prompt = "P1", note = "old", createdAt = 100L)
        )
        val sameDayEarlyId = dao.upsertEntry(
            DiaryEntry(date = "2026-12-30", moodLevel = 2, activitiesCsv = "SLEEP", prompt = "P2", note = "morning", createdAt = 200L)
        )
        val sameDayLateId = dao.upsertEntry(
            DiaryEntry(date = "2026-12-30", moodLevel = 5, activitiesCsv = "EXERCISE", prompt = "P3", note = "evening", createdAt = 500L)
        )
        assertTrue(oldEntryId > 0 && sameDayEarlyId > 0 && sameDayLateId > 0)

        val allOnce = dao.getAllEntriesOnce()
        assertEquals(listOf("evening", "morning", "old"), allOnce.map { it.note })

        val observed = dao.observeAllEntries().first()
        assertEquals(allOnce, observed)

        val byDate = dao.getEntriesByDate("2026-12-30")
        assertEquals(listOf("evening", "morning"), byDate.map { it.note })
    }

    @Test
    fun upsertExistingId_updatesRowWithoutDuplicating() = runTest {
        val id = dao.upsertEntry(
            DiaryEntry(date = "2026-12-29", moodLevel = 2, activitiesCsv = "WORK", prompt = "P", note = "initial", createdAt = 1000L)
        )
        dao.upsertEntry(
            DiaryEntry(id = id, date = "2026-12-29", moodLevel = 5, activitiesCsv = "WORK,MUSIC", prompt = "P", note = "edited", createdAt = 1000L)
        )

        val entries = dao.getAllEntriesOnce()
        assertEquals(1, entries.size)
        assertEquals(id, entries.first().id)
        assertEquals(5, entries.first().moodLevel)
        assertEquals("edited", entries.first().note)
        assertEquals("WORK,MUSIC", entries.first().activitiesCsv)
    }

    @Test
    fun getEntryById_returnsMatchingEntryOrNullWhenMissing() = runTest {
        val id = dao.upsertEntry(
            DiaryEntry(date = "2026-12-30", moodLevel = 4, activitiesCsv = "MUSIC", prompt = "P", note = "find me", createdAt = 42L)
        )
        assertEquals("find me", dao.getEntryById(id)?.note)
        assertNull(dao.getEntryById(id + 999L))
    }

    @Test
    fun insertAllAndDeleteEntry_persistsAndRemovesTargetedRow() = runTest {
        dao.insertAllEntries(
            listOf(
                DiaryEntry(date = "2026-12-27", moodLevel = 4, activitiesCsv = "READING", prompt = "P1", note = "keep", createdAt = 10L),
                DiaryEntry(date = "2026-12-28", moodLevel = 1, activitiesCsv = "MEETING", prompt = "P2", note = "remove", createdAt = 20L)
            )
        )
        val initial = dao.getAllEntriesOnce()
        assertEquals(2, initial.size)

        val toDelete = initial.first { it.note == "remove" }
        dao.deleteEntry(toDelete)

        val remaining = dao.getAllEntriesOnce()
        assertEquals(listOf("keep"), remaining.map { it.note })
    }

    @Test
    fun customActivities_insertIgnoreUpsertSortAndDelete() = runTest {
        assertEquals(0, dao.getActivityCount())

        val defaults = listOf(
            ActivityEntity(key = "B", label = "Biking", emoji = "🚴", category = "HEALTH", isDefault = true, sortOrder = 2),
            ActivityEntity(key = "A", label = "Art", emoji = "🎨", category = "HOBBIES", isDefault = true, sortOrder = 1)
        )
        dao.insertActivitiesIgnore(defaults)
        assertEquals(2, dao.getActivityCount())

        // IGNORE keeps existing row untouched on duplicate key
        dao.insertActivitiesIgnore(
            listOf(
                ActivityEntity(key = "A", label = "Overwritten", emoji = "X", category = "WORK", isDefault = false, sortOrder = 99),
                ActivityEntity(key = "C", label = "Chess", emoji = "♟️", category = "HOBBIES", isDefault = false, sortOrder = 2)
            )
        )
        assertEquals(3, dao.getActivityCount())
        val ordered = dao.observeAllActivities().first()
        assertEquals(listOf("A", "B", "C"), ordered.map { it.key }) // sortOrder ASC, label ASC
        assertEquals("Art", ordered.first().label)

        // REPLACE updates existing row
        dao.upsertActivity(
            ActivityEntity(key = "A", label = "Painting", emoji = "🖌️", category = "HOBBIES", isDefault = true, sortOrder = 1)
        )
        assertEquals("Painting", dao.getAllActivitiesOnce().first { it.key == "A" }.label)

        dao.deleteActivityByKey("B")
        assertEquals(listOf("A", "C"), dao.getAllActivitiesOnce().map { it.key })
        assertEquals(2, dao.getActivityCount())
    }

    @Test
    fun customMoodsGoalsAndReminders_crudAndOrdering() = runTest {
        // Moods sorted by sortOrder ASC, level DESC, label ASC
        dao.insertMoodsIgnore(
            listOf(
                MoodEntity("M2", 3, "Calm", "spa", 0xFF4EA8DEL, 0xFF8CCCF2L, sortOrder = 2),
                MoodEntity("M1", 5, "Peak", "awesome", 0xFFFF8C42L, 0xFFFFD166L, sortOrder = 1)
            )
        )
        assertEquals(2, dao.getMoodCount())
        assertEquals(listOf("M1", "M2"), dao.observeAllMoods().first().map { it.key })
        dao.deleteMoodByKey("M2")
        assertEquals(1, dao.getMoodCount())

        // Goals sorted by isArchived ASC, createdAt ASC
        dao.insertGoalsIgnore(
            listOf(
                GoalEntity("G_ARCH", "Old", "WORK", GoalPeriod.DAILY.name, 1, isArchived = true, createdAt = 1L),
                GoalEntity("G_NEW", "New", "SLEEP", GoalPeriod.WEEKLY.name, 5, isArchived = false, createdAt = 10L),
                GoalEntity("G_FIRST", "First", "EXERCISE", GoalPeriod.WEEKLY.name, 3, isArchived = false, createdAt = 5L)
            )
        )
        assertEquals(listOf("G_FIRST", "G_NEW", "G_ARCH"), dao.observeAllGoals().first().map { it.id })
        dao.deleteGoalById("G_ARCH")
        assertEquals(2, dao.getAllGoalsOnce().size)

        // Reminders sorted by hour ASC, minute ASC, id ASC
        val lateId = dao.upsertReminder(ReminderEntity(label = "Night", hour = 22, minute = 0))
        val earlyId = dao.upsertReminder(ReminderEntity(label = "Morning", hour = 7, minute = 30))
        assertTrue(lateId > 0 && earlyId > 0)
        assertEquals(listOf("Morning", "Night"), dao.observeAllReminders().first().map { it.label })
        dao.deleteReminderById(lateId)
        assertEquals(listOf("Morning"), dao.getAllRemindersOnce().map { it.label })
    }
}
