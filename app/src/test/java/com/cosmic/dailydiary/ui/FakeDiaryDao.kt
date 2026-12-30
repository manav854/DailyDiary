package com.cosmic.dailydiary.ui

import com.cosmic.dailydiary.data.ActivityEntity
import com.cosmic.dailydiary.data.DiaryDao
import com.cosmic.dailydiary.data.DiaryEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeDiaryDao : DiaryDao {
    private var nextId = 1L
    private val entriesFlow = MutableStateFlow<List<DiaryEntry>>(emptyList())
    private val activitiesFlow = MutableStateFlow<List<ActivityEntity>>(emptyList())

    private fun sortedEntries(list: List<DiaryEntry>): List<DiaryEntry> =
        list.sortedWith(compareByDescending<DiaryEntry> { it.date }.thenByDescending { it.createdAt })

    private fun sortedActivities(list: List<ActivityEntity>): List<ActivityEntity> =
        list.sortedWith(compareBy<ActivityEntity> { it.sortOrder }.thenBy { it.label })

    override fun observeAllEntries(): Flow<List<DiaryEntry>> =
        entriesFlow.map(::sortedEntries)

    override suspend fun getAllEntriesOnce(): List<DiaryEntry> =
        sortedEntries(entriesFlow.value)

    override suspend fun getEntriesByDate(date: String): List<DiaryEntry> =
        sortedEntries(entriesFlow.value.filter { it.date == date })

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

    override suspend fun deleteActivityByKey(key: String) {
        activitiesFlow.value = activitiesFlow.value.filterNot { it.key == key }
    }
}
