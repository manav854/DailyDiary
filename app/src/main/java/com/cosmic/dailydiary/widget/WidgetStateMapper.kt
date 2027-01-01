package com.cosmic.dailydiary.widget

import com.cosmic.dailydiary.data.AppThemeStyle
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.Mood
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class WidgetThemeVariant {
    WARM_CREAM,
    AMOLED_DARK,
    MATERIAL_YOU
}

data class WidgetMoodOption(
    val level: Int,
    val label: String,
    val emoji: String
)

/**
 * Privacy-safe projection rendered on the home screen widget.
 * Intentionally excludes note, prompt, tags, activities, and photos so private
 * journal text can never leak onto the home screen.
 */
data class WidgetUiState(
    val dateKey: String,
    val displayDate: String,
    val todayEntryCount: Int,
    val latestMoodLevel: Int?,
    val latestMoodLabel: String?,
    val currentStreak: Int,
    val isAppLockEnabled: Boolean,
    val themeVariant: WidgetThemeVariant
)

object WidgetStateMapper {
    private val headerDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

    val quickMoodOptions: List<WidgetMoodOption> = listOf(
        WidgetMoodOption(Mood.RAD.level, "Rad", "🤩"),
        WidgetMoodOption(Mood.GOOD.level, "Good", "😊"),
        WidgetMoodOption(Mood.MEH.level, "Meh", "😐"),
        WidgetMoodOption(Mood.BAD.level, "Bad", "😔"),
        WidgetMoodOption(Mood.AWFUL.level, "Awful", "😢")
    )

    fun mapThemeVariant(style: AppThemeStyle): WidgetThemeVariant = when (style) {
        AppThemeStyle.WARM_CREAM -> WidgetThemeVariant.WARM_CREAM
        AppThemeStyle.AMOLED_DARK -> WidgetThemeVariant.AMOLED_DARK
        AppThemeStyle.MATERIAL_YOU -> WidgetThemeVariant.MATERIAL_YOU
    }

    fun buildState(
        entries: List<DiaryEntry>,
        today: LocalDate = LocalDate.now(),
        isAppLockEnabled: Boolean = false,
        themeStyle: AppThemeStyle = AppThemeStyle.AMOLED_DARK
    ): WidgetUiState {
        val todayKey = today.toString()
        val parsedDates = entries.mapNotNull { entry ->
            runCatching { LocalDate.parse(entry.date.trim()) }.getOrNull()
        }
        val streakDates = parsedDates.filter { !it.isAfter(today) }.toHashSet()
        val currentStreak = computeCurrentStreak(streakDates, today)

        val todayEntries = entries
            .filter { entry ->
                val parsed = runCatching { LocalDate.parse(entry.date.trim()).toString() }.getOrNull()
                parsed == todayKey
            }
            .sortedByDescending { it.createdAt }

        val latestMood = todayEntries.firstOrNull()?.mood

        return WidgetUiState(
            dateKey = todayKey,
            displayDate = today.format(headerDateFormatter),
            todayEntryCount = todayEntries.size,
            latestMoodLevel = latestMood?.level,
            latestMoodLabel = latestMood?.label,
            currentStreak = currentStreak,
            isAppLockEnabled = isAppLockEnabled,
            themeVariant = mapThemeVariant(themeStyle)
        )
    }

    private fun computeCurrentStreak(dates: Set<LocalDate>, today: LocalDate): Int {
        val start = when {
            today in dates -> today
            today.minusDays(1) in dates -> today.minusDays(1)
            else -> return 0
        }
        var streak = 0
        var cursor = start
        while (cursor in dates) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }
}
