package com.cosmic.dailydiary.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DiaryDao {
    // Active entries (excludes soft-deleted Trash entries)
    @Query("SELECT * FROM diary_entries WHERE deletedAt IS NULL ORDER BY date DESC, createdAt DESC")
    fun observeAllEntries(): Flow<List<DiaryEntry>>

    @Query("SELECT * FROM diary_entries WHERE deletedAt IS NULL ORDER BY date DESC, createdAt DESC")
    suspend fun getAllEntriesOnce(): List<DiaryEntry>

    @Query("SELECT * FROM diary_entries WHERE date = :date AND deletedAt IS NULL ORDER BY createdAt DESC")
    suspend fun getEntriesByDate(date: String): List<DiaryEntry>

    // Trash Bin & full-table queries (backups & orphan media reference checks)
    @Query("SELECT * FROM diary_entries WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, createdAt DESC")
    fun observeTrashedEntries(): Flow<List<DiaryEntry>>

    @Query("SELECT * FROM diary_entries WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, createdAt DESC")
    suspend fun getTrashedEntriesOnce(): List<DiaryEntry>

    @Query("SELECT * FROM diary_entries ORDER BY date DESC, createdAt DESC")
    suspend fun getAllEntriesIncludingTrashOnce(): List<DiaryEntry>

    @Query("SELECT * FROM diary_entries WHERE id = :id LIMIT 1")
    suspend fun getEntryById(id: Long): DiaryEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: DiaryEntry): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllEntries(entries: List<DiaryEntry>)

    @Query("UPDATE diary_entries SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteEntry(id: Long, deletedAt: Long)

    @Query("UPDATE diary_entries SET deletedAt = NULL WHERE id = :id")
    suspend fun restoreEntry(id: Long)

    @Query("DELETE FROM diary_entries WHERE deletedAt IS NOT NULL")
    suspend fun emptyTrash()

    @Delete
    suspend fun deleteEntry(entry: DiaryEntry)

    // Activities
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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replaceActivities(activities: List<ActivityEntity>)

    @Query("DELETE FROM custom_activities WHERE `key` = :key")
    suspend fun deleteActivityByKey(key: String)

    // Custom Moods
    @Query("SELECT * FROM custom_moods ORDER BY sortOrder ASC, level DESC, label ASC")
    fun observeAllMoods(): Flow<List<MoodEntity>>

    @Query("SELECT * FROM custom_moods ORDER BY sortOrder ASC, level DESC, label ASC")
    suspend fun getAllMoodsOnce(): List<MoodEntity>

    @Query("SELECT COUNT(*) FROM custom_moods")
    suspend fun getMoodCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMood(mood: MoodEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMoodsIgnore(moods: List<MoodEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replaceMoods(moods: List<MoodEntity>)

    @Query("DELETE FROM custom_moods WHERE `key` = :key")
    suspend fun deleteMoodByKey(key: String)

    // Goals & Habits
    @Query("SELECT * FROM goals ORDER BY isArchived ASC, createdAt ASC")
    fun observeAllGoals(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals ORDER BY isArchived ASC, createdAt ASC")
    suspend fun getAllGoalsOnce(): List<GoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: GoalEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGoalsIgnore(goals: List<GoalEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replaceGoals(goals: List<GoalEntity>)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteGoalById(id: String)

    // Multiple Reminders
    @Query("SELECT * FROM reminders ORDER BY hour ASC, minute ASC, id ASC")
    fun observeAllReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY hour ASC, minute ASC, id ASC")
    suspend fun getAllRemindersOnce(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(reminder: ReminderEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRemindersIgnore(reminders: List<ReminderEntity>)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminderById(id: Long)
}
