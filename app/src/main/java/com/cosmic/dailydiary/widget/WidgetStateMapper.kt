package com.cosmic.dailydiary.widget

import androidx.annotation.Keep
import com.cosmic.dailydiary.data.AppThemeStyle
import com.cosmic.dailydiary.data.DefaultMoods
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.MoodEntity
import com.cosmic.dailydiary.data.ThemeMode
import com.cosmic.dailydiary.data.WidgetThemeMode
import com.cosmic.dailydiary.ui.DiaryTab
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

enum class WidgetThemeVariant {
    WARM_CREAM,
    AMOLED_DARK,
    MATERIAL_YOU
}

@Keep
enum class QuickCaptureMode(val action: String, val label: String, val emoji: String) {
    WRITE("com.cosmic.dailydiary.action.QUICK_WRITE", "Write", "✏️"),
    DICTATE("com.cosmic.dailydiary.action.QUICK_DICTATE", "Dictate", "🎙️"),
    VOICE("com.cosmic.dailydiary.action.QUICK_VOICE", "Voice", "🎧"),
    CAMERA("com.cosmic.dailydiary.action.QUICK_CAMERA", "Camera", "📷");

    companion object {
        fun fromAction(action: String?): QuickCaptureMode? =
            entries.firstOrNull { it.action == action }
    }
}

sealed class WidgetLaunchDestination {
    data class QuickCapture(
        val mode: QuickCaptureMode,
        val writeOnlyLocked: Boolean
    ) : WidgetLaunchDestination()

    data class OpenFullApp(val targetTab: DiaryTab?) : WidgetLaunchDestination()
}

data class WidgetMoodOption(
    val level: Int,
    val label: String,
    val emoji: String,
    val key: String = Mood.fromLevel(level).name,
    val colorHex: Long = DefaultMoods.defaultForKey(Mood.fromLevel(level).name)?.colorHex ?: 0xFF4EA8DEL
)

/**
 * Privacy-safe projection rendered on the Quick Mood Bar widget.
 * Intentionally excludes note, prompt, tags, activities, and photos so private
 * journal text can never leak onto the home screen.
 */
data class WidgetUiState(
    val dateKey: String,
    val displayDate: String,
    val todayEntryCount: Int,
    val latestMoodLevel: Int?,
    val latestMoodLabel: String?,
    val latestMoodKey: String? = null,
    val latestMoodEmoji: String? = null,
    val latestMoodColorHex: Long? = null,
    val moodOptions: List<WidgetMoodOption> = WidgetStateMapper.quickMoodOptions,
    val currentStreak: Int,
    val isAppLockEnabled: Boolean,
    val themeVariant: WidgetThemeVariant
)

data class WidgetWeekDayDot(
    val dateKey: String,
    val dayLabel: String,
    val isToday: Boolean,
    val isFuture: Boolean,
    val moodLevel: Int?,
    val moodColorHex: Long?
)

/** Privacy-safe projection for the Streak & 7-Day Mood Strip widget. */
data class WidgetStreakStripState(
    val currentStreak: Int,
    val loggedToday: Boolean,
    val days: List<WidgetWeekDayDot>,
    val isAppLockEnabled: Boolean,
    val themeVariant: WidgetThemeVariant
)

data class WidgetCalendarCell(
    val dayNumber: Int?,
    val dateKey: String?,
    val isToday: Boolean,
    val isFuture: Boolean,
    val hasEntry: Boolean,
    val moodColorHex: Long?
)

/** Privacy-safe projection for the Month Mini-Calendar widget. */
data class WidgetMiniCalendarState(
    val monthLabel: String,
    val yearMonth: String,
    val cells: List<WidgetCalendarCell>,
    val entryDaysThisMonth: Int,
    val currentStreak: Int,
    val isAppLockEnabled: Boolean,
    val themeVariant: WidgetThemeVariant
)

object WidgetStateMapper {
    const val ACTION_OPEN_TODAY = "com.cosmic.dailydiary.action.OPEN_TODAY"
    const val ACTION_OPEN_ENTRIES = "com.cosmic.dailydiary.action.OPEN_ENTRIES"
    const val ACTION_OPEN_STATS = "com.cosmic.dailydiary.action.OPEN_STATS"

    private val headerDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    private val monthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())

    val quickMoodOptions: List<WidgetMoodOption> = listOf(
        WidgetMoodOption(Mood.RAD.level, "Rad", "🤩", "RAD", 0xFFFF8C42L),
        WidgetMoodOption(Mood.GOOD.level, "Good", "😊", "GOOD", 0xFF38D39FL),
        WidgetMoodOption(Mood.MEH.level, "Meh", "😐", "MEH", 0xFF4EA8DEL),
        WidgetMoodOption(Mood.BAD.level, "Bad", "😔", "BAD", 0xFFA663CCL),
        WidgetMoodOption(Mood.AWFUL.level, "Awful", "😢", "AWFUL", 0xFFEF476FL)
    )

    fun mapThemeVariant(style: AppThemeStyle): WidgetThemeVariant = when (style) {
        AppThemeStyle.WARM_CREAM -> WidgetThemeVariant.WARM_CREAM
        AppThemeStyle.AMOLED_DARK -> WidgetThemeVariant.AMOLED_DARK
        AppThemeStyle.MATERIAL_YOU -> WidgetThemeVariant.MATERIAL_YOU
    }

    /**
     * Resolves the effective widget theme from the user's explicit Widget Theme preference,
     * falling back cleanly to the app's light/dark Bento theme on pre-Android 12 devices.
     */
    fun resolveThemeVariant(
        widgetThemeMode: WidgetThemeMode,
        appThemeStyle: AppThemeStyle,
        appThemeMode: ThemeMode = ThemeMode.SYSTEM,
        isSystemDark: Boolean = true,
        sdkInt: Int = 31
    ): WidgetThemeVariant {
        val supportsDynamic = sdkInt >= 31
        val appIsLight = when (appThemeStyle) {
            AppThemeStyle.WARM_CREAM -> true
            AppThemeStyle.AMOLED_DARK -> false
            AppThemeStyle.MATERIAL_YOU -> when (appThemeMode) {
                ThemeMode.LIGHT -> true
                ThemeMode.DARK -> false
                ThemeMode.SYSTEM -> !isSystemDark
            }
        }
        val appFallback = if (appIsLight) WidgetThemeVariant.WARM_CREAM else WidgetThemeVariant.AMOLED_DARK
        return when (widgetThemeMode) {
            WidgetThemeMode.MATERIAL_YOU -> if (supportsDynamic) WidgetThemeVariant.MATERIAL_YOU else appFallback
            WidgetThemeMode.MATCH_APP -> when (appThemeStyle) {
                AppThemeStyle.WARM_CREAM -> WidgetThemeVariant.WARM_CREAM
                AppThemeStyle.AMOLED_DARK -> WidgetThemeVariant.AMOLED_DARK
                AppThemeStyle.MATERIAL_YOU -> if (supportsDynamic) WidgetThemeVariant.MATERIAL_YOU else appFallback
            }
        }
    }

    fun emojiForIconKey(iconKey: String, level: Int): String = when (iconKey.trim().lowercase(Locale.ROOT)) {
        "very_satisfied" -> "🤩"
        "satisfied" -> "😊"
        "neutral" -> "😐"
        "dissatisfied" -> "😔"
        "very_dissatisfied" -> "😢"
        "mood" -> "🙂"
        "mood_bad" -> "😕"
        "awesome" -> "✨"
        "sunny" -> "☀️"
        "favorite" -> "💖"
        "fire" -> "🔥"
        "bolt" -> "⚡"
        "spa" -> "🌿"
        "bedtime" -> "🌙"
        "cloud" -> "☁️"
        else -> quickMoodOptions.firstOrNull { it.level == level.coerceIn(1, 5) }?.emoji ?: "😐"
    }

    fun resolveActiveMoodOptions(moods: List<MoodEntity>, maxCount: Int = 5): List<WidgetMoodOption> {
        val active = moods
            .filter { !it.isArchived }
            .sortedWith(compareBy<MoodEntity> { it.sortOrder }.thenByDescending { it.level })
            .take(maxCount)
        if (active.isEmpty()) return quickMoodOptions.take(maxCount)
        return active.map { entity ->
            WidgetMoodOption(
                level = entity.level.coerceIn(1, 5),
                label = entity.label.trim().ifEmpty { Mood.fromLevel(entity.level).label },
                emoji = emojiForIconKey(entity.iconKey, entity.level),
                key = entity.key,
                colorHex = entity.colorHex
            )
        }
    }

    fun resolveWidgetLaunch(
        action: String?,
        hasOpenTodayExtra: Boolean,
        isAppLocked: Boolean
    ): WidgetLaunchDestination {
        val captureMode = QuickCaptureMode.fromAction(action)
        if (captureMode != null) {
            return WidgetLaunchDestination.QuickCapture(
                mode = captureMode,
                writeOnlyLocked = isAppLocked
            )
        }
        return when (action) {
            ACTION_OPEN_ENTRIES -> WidgetLaunchDestination.OpenFullApp(DiaryTab.CALENDAR)
            ACTION_OPEN_STATS -> WidgetLaunchDestination.OpenFullApp(DiaryTab.STATS)
            ACTION_OPEN_TODAY -> WidgetLaunchDestination.OpenFullApp(DiaryTab.TODAY)
            else -> if (hasOpenTodayExtra) {
                WidgetLaunchDestination.OpenFullApp(DiaryTab.TODAY)
            } else {
                WidgetLaunchDestination.OpenFullApp(null)
            }
        }
    }

    fun buildState(
        entries: List<DiaryEntry>,
        today: LocalDate = LocalDate.now(),
        isAppLockEnabled: Boolean = false,
        themeStyle: AppThemeStyle = AppThemeStyle.AMOLED_DARK,
        moods: List<MoodEntity> = emptyList(),
        widgetThemeMode: WidgetThemeMode? = null,
        appThemeMode: ThemeMode = ThemeMode.SYSTEM,
        isSystemDark: Boolean = true,
        sdkInt: Int = 31
    ): WidgetUiState {
        val activeMoods = resolveActiveMoodOptions(moods)
        val moodMap = moods.associateBy { it.key }
        val todayKey = today.toString()
        val streakDates = validNonFutureDates(entries, today)
        val currentStreak = computeCurrentStreak(streakDates, today)

        val todayEntries = entries
            .filter { parseEntryDate(it)?.toString() == todayKey }
            .sortedByDescending { it.createdAt }

        val latestEntry = todayEntries.firstOrNull()
        val resolvedMoodEntity = latestEntry?.let { entry ->
            moodMap[entry.customMoodKey] ?: moods.firstOrNull { it.level == entry.moodLevel }
        }
        val latestMood = latestEntry?.mood
        val latestColorHex = resolvedMoodEntity?.colorHex
            ?: latestMood?.let { m -> DefaultMoods.defaultForKey(m.name)?.colorHex }
        val latestEmoji = resolvedMoodEntity?.let { emojiForIconKey(it.iconKey, it.level) }
            ?: latestMood?.let { m -> quickMoodOptions.firstOrNull { it.level == m.level }?.emoji }

        val resolvedVariant = if (widgetThemeMode != null) {
            resolveThemeVariant(widgetThemeMode, themeStyle, appThemeMode, isSystemDark, sdkInt)
        } else {
            mapThemeVariant(themeStyle)
        }

        return WidgetUiState(
            dateKey = todayKey,
            displayDate = today.format(headerDateFormatter),
            todayEntryCount = todayEntries.size,
            latestMoodLevel = latestEntry?.moodLevel,
            latestMoodLabel = resolvedMoodEntity?.label?.takeIf { it.isNotBlank() } ?: latestMood?.label,
            latestMoodKey = resolvedMoodEntity?.key ?: latestEntry?.customMoodKey?.takeIf { it.isNotBlank() } ?: latestMood?.name,
            latestMoodEmoji = latestEmoji,
            latestMoodColorHex = latestColorHex,
            moodOptions = activeMoods,
            currentStreak = currentStreak,
            isAppLockEnabled = isAppLockEnabled,
            themeVariant = resolvedVariant
        )
    }

    fun buildStreakStripState(
        entries: List<DiaryEntry>,
        today: LocalDate = LocalDate.now(),
        isAppLockEnabled: Boolean = false,
        themeStyle: AppThemeStyle = AppThemeStyle.AMOLED_DARK,
        moods: List<MoodEntity> = emptyList(),
        widgetThemeMode: WidgetThemeMode = WidgetThemeMode.MATCH_APP,
        appThemeMode: ThemeMode = ThemeMode.SYSTEM,
        isSystemDark: Boolean = true,
        sdkInt: Int = 31
    ): WidgetStreakStripState {
        val moodMap = moods.associateBy { it.key }
        val activeByDate = groupLatestEntryByDate(entries)
        val streakDates = validNonFutureDates(entries, today)
        val currentStreak = computeCurrentStreak(streakDates, today)
        val monday = today.with(DayOfWeek.MONDAY)

        val days = (0L..6L).map { offset ->
            val date = monday.plusDays(offset)
            val entry = activeByDate[date]
            val moodColor = entry?.let { resolveEntryMoodColorHex(it, moodMap) }
            WidgetWeekDayDot(
                dateKey = date.toString(),
                dayLabel = date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                isToday = date == today,
                isFuture = date.isAfter(today),
                moodLevel = entry?.moodLevel,
                moodColorHex = moodColor
            )
        }

        return WidgetStreakStripState(
            currentStreak = currentStreak,
            loggedToday = today in activeByDate,
            days = days,
            isAppLockEnabled = isAppLockEnabled,
            themeVariant = resolveThemeVariant(widgetThemeMode, themeStyle, appThemeMode, isSystemDark, sdkInt)
        )
    }

    fun buildMiniCalendarState(
        entries: List<DiaryEntry>,
        today: LocalDate = LocalDate.now(),
        isAppLockEnabled: Boolean = false,
        themeStyle: AppThemeStyle = AppThemeStyle.AMOLED_DARK,
        moods: List<MoodEntity> = emptyList(),
        widgetThemeMode: WidgetThemeMode = WidgetThemeMode.MATCH_APP,
        appThemeMode: ThemeMode = ThemeMode.SYSTEM,
        isSystemDark: Boolean = true,
        sdkInt: Int = 31
    ): WidgetMiniCalendarState {
        val moodMap = moods.associateBy { it.key }
        val activeByDate = groupLatestEntryByDate(entries)
        val streakDates = validNonFutureDates(entries, today)
        val currentStreak = computeCurrentStreak(streakDates, today)
        val ym = YearMonth.from(today)
        val firstDay = ym.atDay(1)
        val leadingEmpty = firstDay.dayOfWeek.value - 1
        val daysInMonth = ym.lengthOfMonth()
        val totalRows = (leadingEmpty + daysInMonth + 6) / 7
        val totalSlots = totalRows * 7

        var loggedDaysCount = 0
        val cells = (0 until totalSlots).map { idx ->
            val dayNum = idx - leadingEmpty + 1
            if (dayNum in 1..daysInMonth) {
                val date = ym.atDay(dayNum)
                val entry = activeByDate[date]
                if (entry != null) loggedDaysCount++
                WidgetCalendarCell(
                    dayNumber = dayNum,
                    dateKey = date.toString(),
                    isToday = date == today,
                    isFuture = date.isAfter(today),
                    hasEntry = entry != null,
                    moodColorHex = entry?.let { resolveEntryMoodColorHex(it, moodMap) }
                )
            } else {
                WidgetCalendarCell(
                    dayNumber = null,
                    dateKey = null,
                    isToday = false,
                    isFuture = false,
                    hasEntry = false,
                    moodColorHex = null
                )
            }
        }

        return WidgetMiniCalendarState(
            monthLabel = ym.format(monthFormatter),
            yearMonth = ym.toString(),
            cells = cells,
            entryDaysThisMonth = loggedDaysCount,
            currentStreak = currentStreak,
            isAppLockEnabled = isAppLockEnabled,
            themeVariant = resolveThemeVariant(widgetThemeMode, themeStyle, appThemeMode, isSystemDark, sdkInt)
        )
    }

    private fun resolveEntryMoodColorHex(entry: DiaryEntry, moodMap: Map<String, MoodEntity>): Long {
        val custom = moodMap[entry.customMoodKey]
        if (custom != null) return custom.colorHex
        val defaultMood = DefaultMoods.defaultForKey(Mood.fromLevel(entry.moodLevel).name)
        return defaultMood?.colorHex ?: 0xFF4EA8DEL
    }

    private fun groupLatestEntryByDate(entries: List<DiaryEntry>): Map<LocalDate, DiaryEntry> {
        val result = mutableMapOf<LocalDate, DiaryEntry>()
        for (entry in entries) {
            if (entry.isTrashed) continue
            val parsed = parseEntryDate(entry) ?: continue
            val existing = result[parsed]
            if (existing == null || entry.createdAt >= existing.createdAt) {
                result[parsed] = entry
            }
        }
        return result
    }

    private fun validNonFutureDates(entries: List<DiaryEntry>, today: LocalDate): Set<LocalDate> =
        entries.asSequence()
            .filter { !it.isTrashed }
            .mapNotNull { parseEntryDate(it) }
            .filter { !it.isAfter(today) }
            .toHashSet()

    private fun parseEntryDate(entry: DiaryEntry): LocalDate? =
        runCatching { LocalDate.parse(entry.date.trim()) }.getOrNull()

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
