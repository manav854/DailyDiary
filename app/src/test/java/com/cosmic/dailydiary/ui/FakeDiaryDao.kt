package com.cosmic.dailydiary.ui

import com.cosmic.dailydiary.data.ActivityEntity
import com.cosmic.dailydiary.data.DiaryDao
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.GoalEntity
import com.cosmic.dailydiary.data.MoodEntity
import com.cosmic.dailydiary.data.ReminderEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeDiaryDao : DiaryDao {
    private var nextId = 1L
    private var nextReminderId = 1L
    private val entriesFlow = MutableStateFlow<List<DiaryEntry>>(emptyList())
    private val activitiesFlow = MutableStateFlow<List<ActivityEntity>>(emptyList())
    private val moodsFlow = MutableStateFlow<List<MoodEntity>>(emptyList())
    private val goalsFlow = MutableStateFlow<List<GoalEntity>>(emptyList())
    private val remindersFlow = MutableStateFlow<List<ReminderEntity>>(emptyList())

    private fun sortedEntries(list: List<DiaryEntry>): List<DiaryEntry> =
        list.sortedWith(compareByDescending<DiaryEntry> { it.date }.thenByDescending { it.createdAt })

    private fun sortedActivities(list: List<ActivityEntity>): List<ActivityEntity> =
        list.sortedWith(compareBy<ActivityEntity> { it.sortOrder }.thenBy { it.label })

    private fun sortedMoods(list: List<MoodEntity>): List<MoodEntity> =
        list.sortedWith(
            compareBy<MoodEntity> { it.sortOrder }
                .thenByDescending { it.level }
                .thenBy { it.label }
        )

    private fun sortedGoals(list: List<GoalEntity>): List<GoalEntity> =
        list.sortedWith(compareBy<GoalEntity> { it.isArchived }.thenBy { it.createdAt })

    private fun sortedReminders(list: List<ReminderEntity>): List<ReminderEntity> =
        list.sortedWith(compareBy<ReminderEntity> { it.hour }.thenBy { it.minute }.thenBy { it.id })

    private fun sortedTrashed(list: List<DiaryEntry>): List<DiaryEntry> =
        list.sortedWith(compareByDescending<DiaryEntry> { it.deletedAt ?: 0L }.thenByDescending { it.createdAt })

    override fun observeAllEntries(): Flow<List<DiaryEntry>> =
        entriesFlow.map { list -> sortedEntries(list.filter { it.deletedAt == null }) }

    override suspend fun getAllEntriesOnce(): List<DiaryEntry> =
        sortedEntries(entriesFlow.value.filter { it.deletedAt == null })

    override suspend fun getEntriesByDate(date: String): List<DiaryEntry> =
        sortedEntries(entriesFlow.value.filter { it.date == date && it.deletedAt == null })

    override fun observeTrashedEntries(): Flow<List<DiaryEntry>> =
        entriesFlow.map { list -> sortedTrashed(list.filter { it.deletedAt != null }) }

    override suspend fun getTrashedEntriesOnce(): List<DiaryEntry> =
        sortedTrashed(entriesFlow.value.filter { it.deletedAt != null })

    override suspend fun getAllEntriesIncludingTrashOnce(): List<DiaryEntry> =
        sortedEntries(entriesFlow.value)

    override suspend fun getEntryById(id: Long): DiaryEntry? =
        entriesFlow.value.firstOrNull { it.id == id }

    override suspend fun upsertEntry(entry: DiaryEntry): Long {
        val current = entriesFlow.value.toMutableList()
        val assigned = if (entry.id == 0L) {
            val id = nextId++
            entry.copy(id = id)
        } else {
            current.removeAll { it.id == entry.id }
            if (entry.id >= nextId) nextId = entry.id + 1
            entry
        }
        current.add(assigned)
        entriesFlow.value = current
        return assigned.id
    }

    override suspend fun insertAllEntries(entries: List<DiaryEntry>) {
        entries.forEach { upsertEntry(it) }
    }

    override suspend fun softDeleteEntry(id: Long, deletedAt: Long) {
        entriesFlow.value = entriesFlow.value.map { entry ->
            if (entry.id == id) entry.copy(deletedAt = deletedAt) else entry
        }
    }

    override suspend fun restoreEntry(id: Long) {
        entriesFlow.value = entriesFlow.value.map { entry ->
            if (entry.id == id) entry.copy(deletedAt = null) else entry
        }
    }

    override suspend fun emptyTrash() {
        entriesFlow.value = entriesFlow.value.filter { it.deletedAt == null }
    }

    override suspend fun deleteEntry(entry: DiaryEntry) {
        entriesFlow.value = entriesFlow.value.filterNot { it.id == entry.id }
    }

    override fun observeAllActivities(): Flow<List<ActivityEntity>> =
        activitiesFlow.map(::sortedActivities)

    override suspend fun getAllActivitiesOnce(): List<ActivityEntity> =
        sortedActivities(activitiesFlow.value)

    override suspend fun getActivityCount(): Int =
        activitiesFlow.value.size

    override suspend fun upsertActivity(activity: ActivityEntity) {
        val current = activitiesFlow.value.toMutableList()
        current.removeAll { it.key == activity.key }
        current.add(activity)
        activitiesFlow.value = current
    }

    override suspend fun insertActivitiesIgnore(activities: List<ActivityEntity>) {
        val current = activitiesFlow.value.toMutableList()
        val existingKeys = current.map { it.key }.toMutableSet()
        activities.forEach { activity ->
            if (existingKeys.add(activity.key)) {
                current.add(activity)
            }
        }
        activitiesFlow.value = current
    }

    override suspend fun replaceActivities(activities: List<ActivityEntity>) {
        activities.forEach { upsertActivity(it) }
    }

    override suspend fun deleteActivityByKey(key: String) {
        activitiesFlow.value = activitiesFlow.value.filterNot { it.key == key }
    }

    // Custom Moods
    override fun observeAllMoods(): Flow<List<MoodEntity>> =
        moodsFlow.map(::sortedMoods)

    override suspend fun getAllMoodsOnce(): List<MoodEntity> =
        sortedMoods(moodsFlow.value)

    override suspend fun getMoodCount(): Int =
        moodsFlow.value.size

    override suspend fun upsertMood(mood: MoodEntity) {
        val current = moodsFlow.value.toMutableList()
        current.removeAll { it.key == mood.key }
        current.add(mood)
        moodsFlow.value = current
    }

    override suspend fun insertMoodsIgnore(moods: List<MoodEntity>) {
        val current = moodsFlow.value.toMutableList()
        val existingKeys = current.map { it.key }.toMutableSet()
        moods.forEach { mood ->
            if (existingKeys.add(mood.key)) {
                current.add(mood)
            }
        }
        moodsFlow.value = current
    }

    override suspend fun replaceMoods(moods: List<MoodEntity>) {
        moods.forEach { upsertMood(it) }
    }

    override suspend fun deleteMoodByKey(key: String) {
        moodsFlow.value = moodsFlow.value.filterNot { it.key == key }
    }

    // Goals & Habits
    override fun observeAllGoals(): Flow<List<GoalEntity>> =
        goalsFlow.map(::sortedGoals)

    override suspend fun getAllGoalsOnce(): List<GoalEntity> =
        sortedGoals(goalsFlow.value)

    override suspend fun upsertGoal(goal: GoalEntity) {
        val current = goalsFlow.value.toMutableList()
        current.removeAll { it.id == goal.id }
        current.add(goal)
        goalsFlow.value = current
    }

    override suspend fun insertGoalsIgnore(goals: List<GoalEntity>) {
        val current = goalsFlow.value.toMutableList()
        val existingIds = current.map { it.id }.toMutableSet()
        goals.forEach { goal ->
            if (existingIds.add(goal.id)) {
                current.add(goal)
            }
        }
        goalsFlow.value = current
    }

    override suspend fun replaceGoals(goals: List<GoalEntity>) {
        goals.forEach { upsertGoal(it) }
    }

    override suspend fun deleteGoalById(id: String) {
        goalsFlow.value = goalsFlow.value.filterNot { it.id == id }
    }

    // Multiple Reminders
    override fun observeAllReminders(): Flow<List<ReminderEntity>> =
        remindersFlow.map(::sortedReminders)

    override suspend fun getAllRemindersOnce(): List<ReminderEntity> =
        sortedReminders(remindersFlow.value)

    override suspend fun upsertReminder(reminder: ReminderEntity): Long {
        val current = remindersFlow.value.toMutableList()
        val assigned = if (reminder.id == 0L) {
            val id = nextReminderId++
            reminder.copy(id = id)
        } else {
            current.removeAll { it.id == reminder.id }
            if (reminder.id >= nextReminderId) nextReminderId = reminder.id + 1
            reminder
        }
        current.add(assigned)
        remindersFlow.value = current
        return assigned.id
    }

    override suspend fun insertRemindersIgnore(reminders: List<ReminderEntity>) {
        val current = remindersFlow.value.toMutableList()
        val existingIds = current.map { it.id }.toMutableSet()
        reminders.forEach { reminder ->
            if (reminder.id == 0L || existingIds.add(reminder.id)) {
                val id = if (reminder.id == 0L) nextReminderId++ else reminder.id
                if (id >= nextReminderId) nextReminderId = id + 1
                existingIds.add(id)
                current.add(reminder.copy(id = id))
            }
        }
        remindersFlow.value = current
    }

    override suspend fun deleteReminderById(id: Long) {
        remindersFlow.value = remindersFlow.value.filterNot { it.id == id }
    }
}
