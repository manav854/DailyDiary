package com.cosmic.dailydiary.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_activities")
data class ActivityEntity(
    @PrimaryKey
    val key: String,
    val label: String,
    val emoji: String,
    /** ActivityCategory name: HEALTH, SOCIAL, WORK, HOBBIES */
    val category: String,
    val isDefault: Boolean = false,
    val sortOrder: Int = 100
) {
    val categoryEnum: ActivityCategory
        get() = ActivityCategory.fromName(category)
}
