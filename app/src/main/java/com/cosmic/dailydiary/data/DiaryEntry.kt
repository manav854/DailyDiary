package com.cosmic.dailydiary.data

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.PrimaryKey

@Keep
@Entity(tableName = "diary_entries")
data class DiaryEntry(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    /** ISO-8601 date string (yyyy-MM-dd); multiple entries per day allowed */
    val date: String,
    /** 1 = Awful, 2 = Bad, 3 = Meh, 4 = Good, 5 = Rad (numeric score for charts/correlations) */
    val moodLevel: Int,
    /** Comma-separated ActivityEntity keys (compatible with v1 enum names) */
    val activitiesCsv: String,
    val prompt: String,
    val note: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** Comma-separated local relative filenames under filesDir/photos/ */
    val photoPathsCsv: String = "",
    /** Optional MoodEntity.key for custom moods; empty falls back to Mood.fromLevel(moodLevel) */
    val customMoodKey: String = "",
    /** Optional WritingTemplate.name used when composing */
    val templateId: String = "",
    /** Comma-separated normalized tag names (without leading '#') */
    val tagsCsv: String = ""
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

    val photoPaths: List<String>
        get() = if (photoPathsCsv.isBlank()) {
            emptyList()
        } else {
            photoPathsCsv.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }

    val tags: List<String>
        get() = TagUtils.parseTagsCsv(tagsCsv)

    /** Stored tags merged with any `#hashtags` found inline in [note] (covers restored legacy entries). */
    val effectiveTags: List<String>
        get() = TagUtils.mergeTags(tags, note)
}
