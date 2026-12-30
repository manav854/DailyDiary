package com.cosmic.dailydiary.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cosmic.dailydiary.data.ActivityCategory
import com.cosmic.dailydiary.data.ActivityEntity
import com.cosmic.dailydiary.data.BackupManager
import com.cosmic.dailydiary.data.CosmicPrompts
import com.cosmic.dailydiary.data.DefaultActivities
import com.cosmic.dailydiary.data.DiaryDao
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.AppThemeStyle
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.PreferencesManager
import com.cosmic.dailydiary.data.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

data class ComposerState(
    val editingEntryId: Long? = null,
    val date: LocalDate = LocalDate.now(),
    val createdAt: Long = System.currentTimeMillis(),
    val selectedMood: Mood? = null,
    val selectedActivityKeys: Set<String> = emptySet(),
    val prompt: String = CosmicPrompts.promptForDate(LocalDate.now()),
    val note: String = "",
    val savedBannerMessage: String? = null
)

data class BackupStatus(
    val autoBackupEnabled: Boolean = true,
    val lastBackupTimestamp: Long = 0L,
    val lastBackupEntryCount: Int = 0,
    val hasLocalBackupFile: Boolean = false,
    val lastBackupError: String? = null
)

data class TrendPoint(
    val date: LocalDate,
    val averageMood: Float
)

data class ActivityInsight(
    val activity: ActivityEntity,
    val count: Int
)

data class StatsUiState(
    val totalEntries: Int = 0,
    val totalDaysLogged: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val averageMood: Float = 0f,
    val moodCounts: Map<Mood, Int> = Mood.entries.associateWith { 0 },
    val dayAverages: Map<LocalDate, Float> = emptyMap(),
    val trend7Days: List<TrendPoint> = emptyList(),
    val trend30Days: List<TrendPoint> = emptyList(),
    val topActivities: List<ActivityInsight> = emptyList(),
    val topActivitiesByMood: Map<Mood, List<ActivityInsight>> = emptyMap()
)

class DiaryViewModel(
    private val dao: DiaryDao,
    private val preferences: PreferencesManager,
    private val appContext: Context
) : ViewModel() {

    private val seedMutex = Mutex()
    private val backupMutex = Mutex()
    private val savingInProgress = AtomicBoolean(false)

    private val initialToday = LocalDate.now()
    private val _currentDate = MutableStateFlow(initialToday)

    private val _composer = MutableStateFlow(
        ComposerState(
            date = initialToday,
            prompt = CosmicPrompts.promptForDate(initialToday)
        )
    )
    val composer: StateFlow<ComposerState> = _composer.asStateFlow()

    private val _displayedMonth = MutableStateFlow(YearMonth.from(initialToday))
    val displayedMonth: StateFlow<YearMonth> = _displayedMonth.asStateFlow()

    private val _selectedCalendarDate = MutableStateFlow<LocalDate?>(null)
    val selectedCalendarDate: StateFlow<LocalDate?> = _selectedCalendarDate.asStateFlow()

    private val _themeStyle = MutableStateFlow(preferences.themeStyle)
    val themeStyle: StateFlow<AppThemeStyle> = _themeStyle.asStateFlow()

    private val _themeMode = MutableStateFlow(preferences.themeMode)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _backupStatus = MutableStateFlow(
        BackupStatus(
            autoBackupEnabled = preferences.autoBackupEnabled,
            lastBackupTimestamp = preferences.lastBackupTimestamp,
            lastBackupEntryCount = preferences.lastBackupEntryCount,
            hasLocalBackupFile = BackupManager.hasLocalAutoBackup(appContext)
        )
    )
    val backupStatus: StateFlow<BackupStatus> = _backupStatus.asStateFlow()

    val entries: StateFlow<List<DiaryEntry>> = dao.observeAllEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activities: StateFlow<List<ActivityEntity>> = dao.observeAllActivities()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stats: StateFlow<StatsUiState> = combine(entries, activities, _currentDate) { entryList, activityList, today ->
        computeStats(entryList, activityList, today)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    init {
        viewModelScope.launch {
            ensureDefaultActivitiesSeeded()
            // Bootstrap a local backup file on upgrade if entries exist and no snapshot is present yet
            if (preferences.autoBackupEnabled && !BackupManager.hasLocalAutoBackup(appContext)) {
                val existingEntries = dao.getAllEntriesOnce()
                if (existingEntries.isNotEmpty()) {
                    performAutoBackupInternal()
                }
            }
        }
    }

    fun refreshCurrentDate(today: LocalDate = LocalDate.now()) {
        if (_currentDate.value == today) return
        _currentDate.value = today
        _composer.update { state ->
            if (state.editingEntryId == null &&
                state.date != today &&
                state.note.isBlank() &&
                state.selectedActivityKeys.isEmpty()
            ) {
                state.copy(
                    date = today,
                    createdAt = System.currentTimeMillis(),
                    prompt = CosmicPrompts.promptForDate(today)
                )
            } else {
                state
            }
        }
    }

    private suspend fun ensureDefaultActivitiesSeeded() {
        seedMutex.withLock {
            if (!preferences.defaultActivitiesSeeded) {
                val result = runCatching {
                    dao.insertActivitiesIgnore(DefaultActivities.list)
                }
                result.onSuccess {
                    preferences.defaultActivitiesSeeded = true
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                }
            }
        }
    }

    fun setThemeStyle(style: AppThemeStyle) {
        preferences.themeStyle = style
        _themeStyle.value = style
    }

    fun cycleThemeStyle() {
        val next = _themeStyle.value.next()
        setThemeStyle(next)
    }

    fun setThemeMode(mode: ThemeMode) {
        preferences.themeMode = mode
        _themeMode.value = mode
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        preferences.autoBackupEnabled = enabled
        _backupStatus.update { it.copy(autoBackupEnabled = enabled, lastBackupError = if (enabled) it.lastBackupError else null) }
        if (enabled) {
            viewModelScope.launch { performAutoBackupInternal() }
        }
    }

    fun runManualAutoBackup() {
        viewModelScope.launch {
            performAutoBackupInternal()
        }
    }

    private suspend fun performAutoBackupInternal(): Result<Unit> = backupMutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                val allEntries = dao.getAllEntriesOnce()
                val allActivities = dao.getAllActivitiesOnce()
                val now = System.currentTimeMillis()
                BackupManager.saveLocalAutoBackup(appContext, allEntries, allActivities, now)
                preferences.lastBackupTimestamp = now
                preferences.lastBackupEntryCount = allEntries.size
                _backupStatus.value = BackupStatus(
                    autoBackupEnabled = preferences.autoBackupEnabled,
                    lastBackupTimestamp = now,
                    lastBackupEntryCount = allEntries.size,
                    hasLocalBackupFile = true,
                    lastBackupError = null
                )
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _backupStatus.update {
                    it.copy(
                        hasLocalBackupFile = BackupManager.hasLocalAutoBackup(appContext),
                        lastBackupError = error.localizedMessage ?: "Auto-backup failed"
                    )
                }
            }
        }
    }

    private fun triggerSilentAutoBackup() {
        if (!preferences.autoBackupEnabled) return
        viewModelScope.launch {
            performAutoBackupInternal()
        }
    }

    fun selectMood(mood: Mood) {
        _composer.update { it.copy(selectedMood = mood, savedBannerMessage = null) }
    }

    fun toggleActivity(key: String) {
        _composer.update { state ->
            val next = state.selectedActivityKeys.toMutableSet()
            if (!next.add(key)) {
                next.remove(key)
            }
            state.copy(selectedActivityKeys = next, savedBannerMessage = null)
        }
    }

    fun updateNote(text: String) {
        _composer.update { it.copy(note = text, savedBannerMessage = null) }
    }

    fun shufflePrompt() {
        _composer.update { state ->
            state.copy(
                prompt = CosmicPrompts.randomPrompt(excluding = state.prompt),
                savedBannerMessage = null
            )
        }
    }

    fun saveEntry() {
        val state = _composer.value
        val mood = state.selectedMood ?: return
        if (!savingInProgress.compareAndSet(false, true)) return

        viewModelScope.launch {
            try {
                val editingId = state.editingEntryId
                val isEditing = editingId != null
                if (editingId != null && dao.getEntryById(editingId) == null) {
                    val today = LocalDate.now()
                    _currentDate.value = today
                    _composer.value = ComposerState(
                        date = today,
                        createdAt = System.currentTimeMillis(),
                        prompt = CosmicPrompts.promptForDate(today),
                        savedBannerMessage = "Entry no longer exists"
                    )
                    return@launch
                }

                val now = System.currentTimeMillis()
                val entry = DiaryEntry(
                    id = editingId ?: 0L,
                    date = state.date.toString(),
                    moodLevel = mood.level,
                    activitiesCsv = state.selectedActivityKeys
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .joinToString(","),
                    prompt = state.prompt,
                    note = state.note.trim(),
                    createdAt = if (isEditing) state.createdAt else now
                )
                val saveResult = runCatching { dao.upsertEntry(entry) }
                val saveError = saveResult.exceptionOrNull()
                if (saveError != null) {
                    if (saveError is CancellationException) throw saveError
                    _composer.update {
                        it.copy(savedBannerMessage = "Save failed: ${saveError.localizedMessage ?: "database error"}")
                    }
                    return@launch
                }

                val backupResult = if (preferences.autoBackupEnabled) {
                    performAutoBackupInternal()
                } else {
                    null
                }
                val banner = when {
                    isEditing && backupResult?.isSuccess == true -> "Entry updated & backed up!"
                    isEditing && backupResult?.isFailure == true -> "Entry updated (auto-backup failed)"
                    isEditing -> "Entry updated!"
                    backupResult?.isFailure == true -> "Saved at ${formatTimestamp(now)} (auto-backup failed)"
                    else -> "Saved at ${formatTimestamp(now)} ✨"
                }

                val today = LocalDate.now()
                _currentDate.value = today
                val current = _composer.value
                val composerUnchanged = current.editingEntryId == state.editingEntryId &&
                    current.createdAt == state.createdAt &&
                    current.date == state.date &&
                    current.selectedMood == state.selectedMood &&
                    current.selectedActivityKeys == state.selectedActivityKeys &&
                    current.prompt == state.prompt &&
                    current.note == state.note
                if (composerUnchanged) {
                    _composer.value = ComposerState(
                        date = today,
                        createdAt = System.currentTimeMillis(),
                        selectedMood = mood,
                        selectedActivityKeys = emptySet(),
                        prompt = CosmicPrompts.promptForDate(today),
                        note = "",
                        savedBannerMessage = banner
                    )
                }
            } finally {
                savingInProgress.set(false)
            }
        }
    }

    fun startEditing(entry: DiaryEntry) {
        val parsedDate = runCatching { LocalDate.parse(entry.date) }.getOrDefault(LocalDate.now())
        _composer.value = ComposerState(
            editingEntryId = entry.id,
            date = parsedDate,
            createdAt = entry.createdAt,
            selectedMood = entry.mood,
            selectedActivityKeys = entry.activityKeys.toSet(),
            prompt = entry.prompt.ifBlank { CosmicPrompts.promptForDate(parsedDate) },
            note = entry.note,
            savedBannerMessage = null
        )
    }

    fun cancelEditing() {
        val today = LocalDate.now()
        _currentDate.value = today
        _composer.value = ComposerState(
            date = today,
            createdAt = System.currentTimeMillis(),
            prompt = CosmicPrompts.promptForDate(today)
        )
    }

    fun deleteEntry(entry: DiaryEntry) {
        viewModelScope.launch {
            dao.deleteEntry(entry)
            if (_composer.value.editingEntryId == entry.id) {
                cancelEditing()
            }
            triggerSilentAutoBackup()
        }
    }

    fun addCustomActivity(label: String, emoji: String, category: ActivityCategory) {
        val cleanLabel = label.trim()
        if (cleanLabel.isEmpty()) return
        val cleanEmoji = emoji.trim().ifEmpty { "⭐" }
        val key = "CUSTOM_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        viewModelScope.launch {
            val nextSort = (dao.getAllActivitiesOnce().maxOfOrNull { it.sortOrder } ?: 100) + 1
            dao.upsertActivity(
                ActivityEntity(
                    key = key,
                    label = cleanLabel,
                    emoji = cleanEmoji,
                    category = category.name,
                    isDefault = false,
                    sortOrder = nextSort
                )
            )
            triggerSilentAutoBackup()
        }
    }

    fun deleteActivity(activity: ActivityEntity) {
        viewModelScope.launch {
            dao.deleteActivityByKey(activity.key)
            _composer.update { state ->
                state.copy(selectedActivityKeys = state.selectedActivityKeys - activity.key)
            }
            triggerSilentAutoBackup()
        }
    }

    fun previousMonth() {
        _displayedMonth.update { it.minusMonths(1) }
    }

    fun nextMonth() {
        _displayedMonth.update { it.plusMonths(1) }
    }

    fun selectCalendarDate(date: LocalDate?) {
        _selectedCalendarDate.update { current -> if (current == date) null else date }
    }

    suspend fun exportBackupJson(): String {
        val allEntries = dao.getAllEntriesOnce()
        val allActivities = dao.getAllActivitiesOnce()
        return withContext(Dispatchers.Default) {
            BackupManager.exportToJson(allEntries, allActivities)
        }
    }

    fun recordExternalBackupSaved() {
        viewModelScope.launch {
            val count = dao.getAllEntriesOnce().size
            val now = System.currentTimeMillis()
            preferences.lastBackupTimestamp = now
            preferences.lastBackupEntryCount = count
            _backupStatus.update {
                it.copy(
                    lastBackupTimestamp = now,
                    lastBackupEntryCount = count
                )
            }
        }
    }

    suspend fun restoreFromLocalAutoBackup(): Result<Pair<Int, Int>> {
        val json = withContext(Dispatchers.IO) {
            BackupManager.readLocalAutoBackup(appContext)
        } ?: return Result.failure(IllegalStateException("No local auto-backup found yet"))
        return importBackupJson(json)
    }

    suspend fun importBackupJson(json: String): Result<Pair<Int, Int>> = runCatching {
        val payload = withContext(Dispatchers.Default) {
            BackupManager.importFromJson(json)
        }
        ensureDefaultActivitiesSeeded()
        if (payload.activities.isNotEmpty()) {
            dao.insertActivitiesIgnore(payload.activities)
        }
        val existingEntries = dao.getAllEntriesOnce()
        val newEntries = filterNewEntries(existingEntries, payload.entries)
        if (newEntries.isNotEmpty()) {
            dao.insertAllEntries(newEntries)
        }
        if (preferences.autoBackupEnabled) {
            performAutoBackupInternal()
        }
        newEntries.size to payload.activities.size
    }.onFailure { error ->
        if (error is CancellationException) throw error
    }

    companion object {
        private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a")

        internal data class EntryDedupKey(
            val date: String,
            val createdAt: Long,
            val moodLevel: Int,
            val note: String
        )

        internal fun entryDedupKey(entry: DiaryEntry): EntryDedupKey = EntryDedupKey(
            date = entry.date.trim(),
            createdAt = entry.createdAt,
            moodLevel = entry.mood.level,
            note = entry.note.trim()
        )

        internal fun filterNewEntries(
            existing: List<DiaryEntry>,
            incoming: List<DiaryEntry>
        ): List<DiaryEntry> {
            val existingKeys = existing.mapTo(HashSet(existing.size)) { entryDedupKey(it) }
            return incoming.filter { entry -> existingKeys.add(entryDedupKey(entry)) }
        }

        internal fun computeStats(
            list: List<DiaryEntry>,
            allActivities: List<ActivityEntity>,
            today: LocalDate = LocalDate.now()
        ): StatsUiState {
            if (list.isEmpty()) return StatsUiState()

            val activityMap = allActivities.associateBy { it.key }
            val parsedEntries = list.mapNotNull { entry ->
                val d = runCatching { LocalDate.parse(entry.date.trim()) }.getOrNull() ?: return@mapNotNull null
                d to entry
            }
            if (parsedEntries.isEmpty()) return StatsUiState()

            val validEntries = parsedEntries.map { it.second }
            val byDate = parsedEntries.groupBy({ it.first }, { it.second })
            val dayAverages: Map<LocalDate, Float> = byDate.mapValues { (_, dayEntries) ->
                dayEntries.map { it.mood.level }.average().toFloat()
            }

            val streakEligibleDates = dayAverages.keys.filter { !it.isAfter(today) }.toHashSet()
            var currentStreak = 0
            val start = when {
                streakEligibleDates.contains(today) -> today
                streakEligibleDates.contains(today.minusDays(1)) -> today.minusDays(1)
                else -> null
            }
            if (start != null) {
                var cursor: LocalDate = start
                while (streakEligibleDates.contains(cursor)) {
                    currentStreak++
                    cursor = cursor.minusDays(1)
                }
            }

            val sortedAsc = streakEligibleDates.sorted()
            var longest = 0
            var run = 0
            var prev: LocalDate? = null
            for (d in sortedAsc) {
                run = if (prev?.plusDays(1) == d) run + 1 else 1
                if (run > longest) longest = run
                prev = d
            }

            val moodCounts = Mood.entries.associateWith { mood ->
                validEntries.count { it.mood == mood }
            }
            val overallAverage = validEntries.map { it.mood.level }.average().toFloat()

            val trend7 = buildTrend(dayAverages, today.minusDays(6), today)
            val trend30 = buildTrend(dayAverages, today.minusDays(29), today)

            val overallActivityCounts = mutableMapOf<String, Int>()
            val perMoodCounts = mutableMapOf<Mood, MutableMap<String, Int>>()

            validEntries.forEach { entry ->
                val moodMap = perMoodCounts.getOrPut(entry.mood) { mutableMapOf() }
                entry.activityKeys.forEach { key ->
                    overallActivityCounts[key] = (overallActivityCounts[key] ?: 0) + 1
                    moodMap[key] = (moodMap[key] ?: 0) + 1
                }
            }

            fun resolveInsight(counts: Map<String, Int>, limit: Int): List<ActivityInsight> =
                counts.entries
                    .sortedWith(
                        compareByDescending<Map.Entry<String, Int>> { it.value }
                            .thenBy {
                                activityMap[it.key]?.label?.lowercase(Locale.ROOT)
                                    ?: it.key.lowercase(Locale.ROOT)
                            }
                    )
                    .map { (key, count) ->
                        val entity = activityMap[key] ?: ActivityEntity(
                            key = key,
                            label = key.replace('_', ' ')
                                .lowercase(Locale.ROOT)
                                .replaceFirstChar { ch ->
                                    if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
                                },
                            emoji = "⭐",
                            category = ActivityCategory.HOBBIES.name
                        )
                        ActivityInsight(entity, count)
                    }
                    .take(limit)

            val topActivities = resolveInsight(overallActivityCounts, 6)
            val topByMood = Mood.entries.associateWith { mood ->
                val map = perMoodCounts[mood] ?: emptyMap()
                resolveInsight(map, 3)
            }.filterValues { it.isNotEmpty() }

            return StatsUiState(
                totalEntries = validEntries.size,
                totalDaysLogged = dayAverages.size,
                currentStreak = currentStreak,
                longestStreak = longest,
                averageMood = overallAverage,
                moodCounts = moodCounts,
                dayAverages = dayAverages,
                trend7Days = trend7,
                trend30Days = trend30,
                topActivities = topActivities,
                topActivitiesByMood = topByMood
            )
        }

        private fun buildTrend(
            dayAverages: Map<LocalDate, Float>,
            from: LocalDate,
            to: LocalDate
        ): List<TrendPoint> {
            return dayAverages.entries
                .filter { !it.key.isBefore(from) && !it.key.isAfter(to) }
                .sortedBy { it.key }
                .map { TrendPoint(it.key, it.value) }
        }

        fun formatTimestamp(epochMillis: Long): String {
            return runCatching {
                Instant.ofEpochMilli(epochMillis)
                    .atZone(ZoneId.systemDefault())
                    .toLocalTime()
                    .format(timeFormatter)
            }.getOrDefault(LocalTime.now().format(timeFormatter))
        }

        fun factory(
            dao: DiaryDao,
            preferences: PreferencesManager,
            appContext: Context
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DiaryViewModel(dao, preferences, appContext.applicationContext) as T
            }
        }
    }
}
