package com.cosmic.dailydiary.data

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.PrimaryKey

@Keep
@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val activityKey: String,
    /** "DAILY" or "WEEKLY" */
    val period: String,
    val targetCount: Int,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    val periodEnum: GoalPeriod
        get() = GoalPeriod.fromName(period)
}

@Keep
enum class GoalPeriod(val label: String, val shortUnit: String) {
    DAILY("Daily", "today"),
    WEEKLY("Weekly", "this week");

    companion object {
        fun fromName(name: String?): GoalPeriod =
            entries.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) } ?: WEEKLY
    }
}
