package com.cosmic.dailydiary.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DiaryDao {
    @Query("SELECT * FROM diary_entries ORDER BY date DESC, createdAt DESC")
    fun observeAllEntries(): Flow<List<DiaryEntry>>

    @Query("SELECT * FROM diary_entries ORDER BY date DESC, createdAt DESC")
    suspend fun getAllEntriesOnce(): List<DiaryEntry>

    @Query("SELECT * FROM diary_entries WHERE date = :date ORDER BY createdAt DESC")
    suspend fun getEntriesByDate(date: String): List<DiaryEntry>

    @Query("SELECT * FROM diary_entries WHERE id = :id LIMIT 1")
    suspend fun getEntryById(id: Long): DiaryEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: DiaryEntry): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllEntries(entries: List<DiaryEntry>)

    @Delete
    suspend fun deleteEntry(entry: DiaryEntry)

    @Query("SELECT * FROM custom_activities ORDER BY sortOrder ASC, label ASC")
    fun observeAllActivities(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM custom_activities ORDER BY sortOrder ASC, label ASC")
    suspend fun getAllActivitiesOnce(): List<ActivityEntity>

    @Query("SELECT COUNT(*) FROM custom_activities")
    suspend fun getActivityCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActivity(activity: ActivityEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertActivitiesIgnore(activities: List<ActivityEntity>)

    @Query("DELETE FROM custom_activities WHERE `key` = :key")
    suspend fun deleteActivityByKey(key: String)
}
