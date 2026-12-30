package com.cosmic.dailydiary.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "diary_entries")
data class DiaryEntry(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    /** ISO-8601 date string (yyyy-MM-dd); multiple entries per day allowed */
    val date: String,
    /** 1 = Awful, 2 = Bad, 3 = Meh, 4 = Good, 5 = Rad */
    val moodLevel: Int,
    /** Comma-separated ActivityEntity keys (compatible with v1 enum names) */
    val activitiesCsv: String,
    val prompt: String,
    val note: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    val mood: Mood
        get() = Mood.fromLevel(moodLevel)

    val activityKeys: List<String>
        get() = if (activitiesCsv.isBlank()) {
            emptyList()
        } else {
            activitiesCsv.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }
}
