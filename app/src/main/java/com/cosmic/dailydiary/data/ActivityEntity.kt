package com.cosmic.dailydiary.data

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.PrimaryKey

@Keep
@Entity(tableName = "custom_activities")
data class ActivityEntity(
    @PrimaryKey
    val key: String,
    val label: String,
    val emoji: String,
    /** ActivityCategory name: HEALTH, SLEEP, SOCIAL, WORK, HOBBIES, CHORES */
    val category: String,
    val isDefault: Boolean = false,
    val sortOrder: Int = 100,
    val isArchived: Boolean = false
) {
    val categoryEnum: ActivityCategory
        get() = ActivityCategory.fromName(category)
}
