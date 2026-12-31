package com.cosmic.dailydiary.data

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.PrimaryKey

@Keep
@Entity(tableName = "custom_moods")
data class MoodEntity(
    @PrimaryKey
    val key: String,
    /** Numeric score 1..5 used for charts, averages, and correlations */
    val level: Int,
    val label: String,
    /** Maps to an icon in MoodIconCatalog */
    val iconKey: String,
    /** ARGB color hex e.g. 0xFFFF8C42 */
    val colorHex: Long,
    /** Secondary gradient ARGB color hex */
    val secondaryColorHex: Long,
    val cosmicTag: String = "",
    val isDefault: Boolean = false,
    val isArchived: Boolean = false,
    val sortOrder: Int = 100
)
