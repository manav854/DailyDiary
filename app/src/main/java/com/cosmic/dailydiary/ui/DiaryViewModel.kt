package com.cosmic.dailydiary.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import android.net.Uri
import com.cosmic.dailydiary.data.ActivityCategory
import com.cosmic.dailydiary.data.ActivityEntity
import com.cosmic.dailydiary.data.AppThemeStyle
import com.cosmic.dailydiary.data.AudioMemoManager
import com.cosmic.dailydiary.data.BackupManager
import com.cosmic.dailydiary.data.BackupRestoreBundle
import com.cosmic.dailydiary.data.CosmicPrompts
import com.cosmic.dailydiary.data.DefaultActivities
import com.cosmic.dailydiary.data.DefaultMoods
import com.cosmic.dailydiary.data.DiaryDao
import com.cosmic.dailydiary.data.DiaryDatabase
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.ExportDateRange
import com.cosmic.dailydiary.data.ExportManager
import com.cosmic.dailydiary.data.ExportRangeHelper
import com.cosmic.dailydiary.data.ExternalDiaryImporter
import com.cosmic.dailydiary.data.ExternalImportPreview
import com.cosmic.dailydiary.data.ExternalImportProgress
import com.cosmic.dailydiary.data.ExternalImportSource
import com.cosmic.dailydiary.data.ExternalImportSummary
import com.cosmic.dailydiary.data.GoalEntity
import com.cosmic.dailydiary.data.GoalPeriod
import com.cosmic.dailydiary.data.MediaFileUtils
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.MoodEntity
import com.cosmic.dailydiary.data.OnThisDayHelper
import com.cosmic.dailydiary.data.OnThisDayMemory
import com.cosmic.dailydiary.data.PhotoStorageManager
import com.cosmic.dailydiary.data.PreferencesManager
import com.cosmic.dailydiary.data.ReminderEntity
import com.cosmic.dailydiary.data.StagedExternalImport
import com.cosmic.dailydiary.data.TagUtils
import com.cosmic.dailydiary.data.ThemeMode
import com.cosmic.dailydiary.data.TrashCleanupHelper
import com.cosmic.dailydiary.data.WritingTemplate
import com.cosmic.dailydiary.data.WidgetThemeMode
import com.cosmic.dailydiary.notifications.ReminderScheduler
import com.cosmic.dailydiary.notifications.SmartReminderScheduler
import com.cosmic.dailydiary.ui.screens.QuickCaptureDraft
import com.cosmic.dailydiary.widget.DailyDiaryWidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

data class ComposerState(
    val editingEntryId: Long? = null,
    val date: LocalDate = LocalDate.now(),
    val createdAt: Long = System.currentTimeMillis(),
    val selectedMood: Mood? = null,
    val selectedMoodKey: String = "",
    val selectedActivityKeys: Set<String> = emptySet(),
    val selectedTags: Set<String> = emptySet(),
    val selectedTemplate: WritingTemplate = WritingTemplate.KURZGESAGT,
    val prompt: String = CosmicPrompts.promptForDate(LocalDate.now()),
    val note: String = "",
    val attachedPhotos: List<String> = emptyList(),
    val audioMemoPath: String = "",
    val audioDurationMs: Long = 0L,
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

data class ActivityCorrelation(
    val activity: ActivityEntity,
    val totalEntries: Int,
    val positiveCount: Int,
    val neutralCount: Int,
    val negativeCount: Int,
    val averageMood: Float,
    /** Difference between this activity's average mood and overall average mood */
    val deltaFromAverage: Float
)

data class MilestoneBadge(
    val id: String,
    val title: String,
    val description: String,
    val emoji: String,
    val current: Int,
    val target: Int,
    val unlocked: Boolean
)

data class GoalProgress(
    val goal: GoalEntity,
    val activity: ActivityEntity?,
    val completedCount: Int,
    val isCompletedThisPeriod: Boolean,
    val isLoggedToday: Boolean,
    val currentStreak: Int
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
    val trendMonth: List<TrendPoint> = emptyList(),
    val topActivities: List<ActivityInsight> = emptyList(),
    val activityFrequencies: List<ActivityInsight> = emptyList(),
    val topActivitiesByMood: Map<Mood, List<ActivityInsight>> = emptyMap(),
    val positiveCorrelations: List<ActivityCorrelation> = emptyList(),
    val negativeCorrelations: List<ActivityCorrelation> = emptyList(),
    val milestones: List<MilestoneBadge> = emptyList(),
    val photoEntryCount: Int = 0
)

class DiaryViewModel(
    private val dao: DiaryDao,
    private val preferences: PreferencesManager,
    private val appContext: Context,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { block -> block() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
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

    private val _selectedCalendarDate = MutableStateFlow(initialToday)
    val selectedCalendarDate: StateFlow<LocalDate> = _selectedCalendarDate.asStateFlow()

    private val _themeStyle = MutableStateFlow(preferences.themeStyle)
    val themeStyle: StateFlow<AppThemeStyle> = _themeStyle.asStateFlow()

    private val _themeMode = MutableStateFlow(preferences.themeMode)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _widgetThemeMode = MutableStateFlow(preferences.widgetThemeMode)
    val widgetThemeMode: StateFlow<WidgetThemeMode> = _widgetThemeMode.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(preferences.biometricEnabled)
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    private val _screenPrivacyEnabled = MutableStateFlow(preferences.screenPrivacyEnabled)
    val screenPrivacyEnabled: StateFlow<Boolean> = _screenPrivacyEnabled.asStateFlow()

    private val _hapticsEnabled = MutableStateFlow(preferences.hapticsEnabled)
    val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled.asStateFlow()

    private val _soundEffectsEnabled = MutableStateFlow(preferences.soundEffectsEnabled)
    val soundEffectsEnabled: StateFlow<Boolean> = _soundEffectsEnabled.asStateFlow()

    private val _smartReminderEnabled = MutableStateFlow(preferences.smartReminderEnabled)
    val smartReminderEnabled: StateFlow<Boolean> = _smartReminderEnabled.asStateFlow()

    private val _smartReminderHour = MutableStateFlow(preferences.smartReminderHour)
    val smartReminderHour: StateFlow<Int> = _smartReminderHour.asStateFlow()

    private val _smartReminderMinute = MutableStateFlow(preferences.smartReminderMinute)
    val smartReminderMinute: StateFlow<Int> = _smartReminderMinute.asStateFlow()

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

    val trashedEntries: StateFlow<List<DiaryEntry>> = dao.observeTrashedEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activities: StateFlow<List<ActivityEntity>> = dao.observeAllActivities()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val moods: StateFlow<List<MoodEntity>> = dao.observeAllMoods()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val goals: StateFlow<List<GoalEntity>> = dao.observeAllGoals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = dao.observeAllReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val onThisDayMemories: StateFlow<List<OnThisDayMemory>> = combine(
        entries,
        _currentDate
    ) { entryList, today ->
        OnThisDayHelper.findMemories(entryList, today)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val availableTags: StateFlow<List<Pair<String, Int>>> = entries
        .map { entryList -> TagUtils.collectTagCounts(entryList) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val goalProgressList: StateFlow<List<GoalProgress>> = combine(
        goals,
        entries,
        activities,
        _currentDate
    ) { goalList, entryList, activityList, today ->
        computeGoalProgress(goalList, entryList, activityList, today)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stats: StateFlow<StatsUiState> = combine(
        entries,
        activities,
        goalProgressList,
        _currentDate
    ) { entryList, activityList, goalProgress, today ->
        val completedGoalsCount = goalProgress.count { it.isCompletedThisPeriod || it.currentStreak > 0 }
        computeStats(entryList, activityList, today, completedGoalsCount)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    init {
        viewModelScope.launch {
            ensureDefaultDataSeeded()
            migrateLegacyReminderIfNeeded()
            withContext(ioDispatcher) {
                BackupManager.cleanupStalePendingRestores(appContext)
                ExternalDiaryImporter.cleanupStaleStagingDirs(appContext)
                PhotoStorageManager.cleanupCameraCache(appContext)
                runCatching { purgeExpiredTrashInternal(System.currentTimeMillis()) }
            }
            if (preferences.smartReminderEnabled) {
                runCatching {
                    SmartReminderScheduler.scheduleDaily(
                        appContext,
                        preferences.smartReminderHour,
                        preferences.smartReminderMinute
                    )
                }
            }
            if (preferences.autoBackupEnabled && !BackupManager.hasLocalAutoBackup(appContext)) {
                val existingEntries = dao.getAllEntriesIncludingTrashOnce()
                if (existingEntries.isNotEmpty()) {
                    performAutoBackupInternal()
                }
            }
        }
    }

    fun setScreenPrivacyEnabled(enabled: Boolean) {
        preferences.screenPrivacyEnabled = enabled
        _screenPrivacyEnabled.value = enabled
    }

    fun setHapticsEnabled(enabled: Boolean) {
        preferences.hapticsEnabled = enabled
        _hapticsEnabled.value = enabled
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        preferences.soundEffectsEnabled = enabled
        _soundEffectsEnabled.value = enabled
    }

    private suspend fun ensureDefaultDataSeeded() {
        seedMutex.withLock {
            if (!preferences.defaultActivitiesSeeded) {
                dao.insertActivitiesIgnore(DefaultActivities.list)
                preferences.defaultActivitiesSeeded = true
            } else {
                // Ensure newly added v1.2 default groups (Sleep/Chores) exist for upgrading v1.1 users
                dao.insertActivitiesIgnore(DefaultActivities.list)
            }
            if (!preferences.defaultMoodsSeeded || dao.getMoodCount() == 0) {
                dao.insertMoodsIgnore(DefaultMoods.list)
                preferences.defaultMoodsSeeded = true
            }
        }
    }

    private suspend fun migrateLegacyReminderIfNeeded() {
        if (preferences.legacyReminderMigrated) return
        val existing = dao.getAllRemindersOnce()
        if (existing.isEmpty() && preferences.reminderEnabled) {
            val id = dao.upsertReminder(
                ReminderEntity(
                    label = "Daily Check-in",
                    hour = preferences.reminderHour,
                    minute = preferences.reminderMinute,
                    isEnabled = true
                )
            )
            ReminderScheduler.cancelLegacy(appContext)
            ReminderScheduler.scheduleReminder(
                appContext,
                ReminderEntity(
                    id = id,
                    label = "Daily Check-in",
                    hour = preferences.reminderHour,
                    minute = preferences.reminderMinute,
                    isEnabled = true
                )
            )
        }
        preferences.legacyReminderMigrated = true
    }

    fun refreshCurrentDate(today: LocalDate = LocalDate.now()) {
        val previousToday = _currentDate.value
        if (today == previousToday) return
        _currentDate.value = today
        if (_selectedCalendarDate.value == previousToday) {
            _selectedCalendarDate.value = today
            if (_displayedMonth.value == YearMonth.from(previousToday)) {
                _displayedMonth.value = YearMonth.from(today)
            }
        }
        _composer.update { state ->
            val isUntouchedIdleDraft = state.editingEntryId == null &&
                state.date == previousToday &&
                state.note.isEmpty() &&
                state.selectedActivityKeys.isEmpty() &&
                state.selectedTags.isEmpty() &&
                state.attachedPhotos.isEmpty() &&
                state.audioMemoPath.isEmpty()
            if (isUntouchedIdleDraft) {
                state.copy(
                    date = today,
                    createdAt = System.currentTimeMillis(),
                    prompt = if (state.selectedTemplate == WritingTemplate.KURZGESAGT) {
                        CosmicPrompts.promptForDate(today)
                    } else {
                        state.prompt
                    }
                )
            } else {
                state
            }
        }
    }

    /**
     * Resets only general preferences (theme, appearance, smart reminder + WorkManager,
     * haptics, sound effects, Screen Privacy, auto-backup toggle) back to defaults.
     * Leaves App Lock/PIN, Biometrics, Custom Moods, Trash, and all diary entries/media untouched.
     */
    fun resetGeneralSettings() {
        preferences.resetGeneralSettings()
        _themeStyle.value = preferences.themeStyle
        _themeMode.value = preferences.themeMode
        _widgetThemeMode.value = preferences.widgetThemeMode
        _screenPrivacyEnabled.value = preferences.screenPrivacyEnabled
        _hapticsEnabled.value = preferences.hapticsEnabled
        _soundEffectsEnabled.value = preferences.soundEffectsEnabled
        _smartReminderEnabled.value = preferences.smartReminderEnabled
        _smartReminderHour.value = preferences.smartReminderHour
        _smartReminderMinute.value = preferences.smartReminderMinute
        _backupStatus.update {
            it.copy(
                autoBackupEnabled = preferences.autoBackupEnabled,
                lastBackupError = null
            )
        }
        runCatching {
            SmartReminderScheduler.cancel(appContext)
        }
        refreshWidget()
    }

    fun setThemeStyle(style: AppThemeStyle) {
        preferences.themeStyle = style
        _themeStyle.value = style
        refreshWidget()
    }

    fun cycleThemeStyle() {
        setThemeStyle(_themeStyle.value.next())
    }

    fun setThemeMode(mode: ThemeMode) {
        preferences.themeMode = mode
        _themeMode.value = mode
        refreshWidget()
    }

    fun setWidgetThemeMode(mode: WidgetThemeMode) {
        preferences.widgetThemeMode = mode
        _widgetThemeMode.value = mode
        refreshWidget()
    }

    fun setBiometricEnabled(enabled: Boolean) {
        preferences.biometricEnabled = enabled
        _biometricEnabled.value = enabled
        refreshWidget()
    }

    fun refreshWidget() {
        viewModelScope.launch {
            DailyDiaryWidgetUpdater.updateAll(appContext)
        }
    }

    fun setSmartReminderEnabled(enabled: Boolean) {
        preferences.smartReminderEnabled = enabled
        _smartReminderEnabled.value = enabled
        runCatching {
            if (enabled) {
                SmartReminderScheduler.scheduleDaily(
                    appContext,
                    _smartReminderHour.value,
                    _smartReminderMinute.value
                )
            } else {
                SmartReminderScheduler.cancel(appContext)
            }
        }
    }

    fun setSmartReminderTime(hour: Int, minute: Int) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        preferences.smartReminderHour = safeHour
        preferences.smartReminderMinute = safeMinute
        _smartReminderHour.value = safeHour
        _smartReminderMinute.value = safeMinute
        if (_smartReminderEnabled.value) {
            runCatching {
                SmartReminderScheduler.scheduleDaily(appContext, safeHour, safeMinute)
            }
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        preferences.autoBackupEnabled = enabled
        _backupStatus.update { it.copy(autoBackupEnabled = enabled, lastBackupError = null) }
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
        withContext(ioDispatcher) {
            runCatching {
                val allEntries = dao.getAllEntriesIncludingTrashOnce()
                val activeCount = allEntries.count { !it.isTrashed }
                val allActivities = dao.getAllActivitiesOnce()
                val allMoods = dao.getAllMoodsOnce()
                val allGoals = dao.getAllGoalsOnce()
                val allReminders = dao.getAllRemindersOnce()
                val now = System.currentTimeMillis()
                BackupManager.saveLocalAutoBackup(
                    context = appContext,
                    entries = allEntries,
                    activities = allActivities,
                    timestamp = now,
                    moods = allMoods,
                    goals = allGoals,
                    reminders = allReminders
                )
                preferences.lastBackupTimestamp = now
                preferences.lastBackupEntryCount = activeCount
                _backupStatus.value = BackupStatus(
                    autoBackupEnabled = preferences.autoBackupEnabled,
                    lastBackupTimestamp = now,
                    lastBackupEntryCount = activeCount,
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

    // ---- Composer ----

    fun selectMood(mood: Mood) {
        _composer.update {
            it.copy(
                selectedMood = mood,
                selectedMoodKey = mood.name,
                savedBannerMessage = null
            )
        }
    }

    fun selectMoodEntity(moodEntity: MoodEntity) {
        _composer.update {
            it.copy(
                selectedMood = Mood.fromLevel(moodEntity.level),
                selectedMoodKey = moodEntity.key,
                savedBannerMessage = null
            )
        }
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

    fun addTag(rawTag: String) {
        val normalized = TagUtils.normalizeTag(rawTag) ?: return
        _composer.update { state ->
            state.copy(
                selectedTags = state.selectedTags + normalized,
                savedBannerMessage = null
            )
        }
    }

    fun removeTag(tag: String) {
        val normalized = TagUtils.normalizeTag(tag) ?: return
        _composer.update { state ->
            state.copy(
                selectedTags = state.selectedTags - normalized,
                savedBannerMessage = null
            )
        }
    }

    fun toggleTag(rawTag: String) {
        val normalized = TagUtils.normalizeTag(rawTag) ?: return
        _composer.update { state ->
            val next = state.selectedTags.toMutableSet()
            if (!next.add(normalized)) {
                next.remove(normalized)
            }
            state.copy(selectedTags = next, savedBannerMessage = null)
        }
    }

    fun applyTemplate(template: WritingTemplate, replaceExisting: Boolean = false) {
        _composer.update { state ->
            val newPrompt = when (template) {
                WritingTemplate.KURZGESAGT -> CosmicPrompts.promptForDate(state.date)
                else -> template.promptText
            }
            val newNote = when {
                template == WritingTemplate.KURZGESAGT && !replaceExisting -> state.note
                template == WritingTemplate.KURZGESAGT && replaceExisting -> ""
                state.note.isBlank() || replaceExisting -> template.starterText
                else -> "${state.note.trimEnd()}\n\n${template.starterText}"
            }
            state.copy(
                selectedTemplate = template,
                prompt = newPrompt,
                note = newNote,
                savedBannerMessage = null
            )
        }
    }

    fun updateNote(text: String) {
        _composer.update { it.copy(note = text, savedBannerMessage = null) }
    }

    fun appendDictatedText(dictated: String) {
        val cleaned = dictated.trim()
        if (cleaned.isEmpty()) return
        _composer.update { state ->
            state.copy(
                note = MediaFileUtils.appendDictatedText(state.note, cleaned),
                savedBannerMessage = null
            )
        }
    }

    fun shufflePrompt() {
        _composer.update { state ->
            state.copy(
                selectedTemplate = WritingTemplate.KURZGESAGT,
                prompt = CosmicPrompts.randomPrompt(excluding = state.prompt),
                savedBannerMessage = null
            )
        }
    }

    fun addPhoto(fileName: String) {
        addPhotos(listOf(fileName))
    }

    fun addPhotos(fileNames: List<String>) {
        if (fileNames.isEmpty()) return
        _composer.update { state ->
            val (merged, _) = MediaFileUtils.mergeAttachedPhotos(
                existing = state.attachedPhotos,
                incoming = fileNames
            )
            if (merged == state.attachedPhotos) {
                state
            } else {
                state.copy(attachedPhotos = merged, savedBannerMessage = null)
            }
        }
    }

    fun removePhoto(fileName: String) {
        _composer.update { state ->
            state.copy(
                attachedPhotos = state.attachedPhotos - fileName,
                savedBannerMessage = null
            )
        }
        viewModelScope.launch(ioDispatcher) {
            cleanupOrphanPhotoIfUnused(fileName)
        }
    }

    fun setAudioMemo(fileName: String, durationMs: Long) {
        val safe = MediaFileUtils.sanitizeFileName(fileName) ?: return
        val previous = _composer.value.audioMemoPath
        _composer.update { state ->
            state.copy(
                audioMemoPath = safe,
                audioDurationMs = durationMs.coerceAtLeast(0L),
                savedBannerMessage = null
            )
        }
        if (previous.isNotEmpty() && previous != safe) {
            viewModelScope.launch(ioDispatcher) {
                cleanupOrphanAudioIfUnused(previous)
            }
        }
    }

    fun removeAudioMemo() {
        val previous = _composer.value.audioMemoPath
        if (previous.isEmpty()) return
        _composer.update { state ->
            state.copy(
                audioMemoPath = "",
                audioDurationMs = 0L,
                savedBannerMessage = null
            )
        }
        viewModelScope.launch(ioDispatcher) {
            cleanupOrphanAudioIfUnused(previous)
        }
    }

    fun saveEntry() {
        if (!savingInProgress.compareAndSet(false, true)) return
        val state = _composer.value
        val mood = state.selectedMood
        if (mood == null) {
            savingInProgress.set(false)
            return
        }
        viewModelScope.launch {
            try {
                val isEditing = state.editingEntryId != null
                var previousPhotos = emptyList<String>()
                var previousAudio: String? = null
                if (isEditing) {
                    val existing = dao.getEntryById(state.editingEntryId!!)
                    if (existing == null) {
                        _composer.update {
                            it.copy(
                                editingEntryId = null,
                                savedBannerMessage = "Entry no longer exists"
                            )
                        }
                        return@launch
                    }
                    previousPhotos = existing.photoPaths
                    previousAudio = existing.audioFileName
                }
                val now = System.currentTimeMillis()
                val trimmedNote = state.note.trim()
                val mergedTagsCsv = TagUtils.formatTagsCsv(
                    TagUtils.mergeTags(state.selectedTags, trimmedNote)
                )
                val safePhotoCsv = MediaFileUtils.formatCsvFileNames(state.attachedPhotos)
                val safeAudioPath = MediaFileUtils.sanitizeFileName(state.audioMemoPath) ?: ""
                val safeAudioDuration = if (safeAudioPath.isEmpty()) 0L else state.audioDurationMs.coerceAtLeast(0L)
                val entry = DiaryEntry(
                    id = state.editingEntryId ?: 0L,
                    date = state.date.toString(),
                    moodLevel = mood.level,
                    activitiesCsv = state.selectedActivityKeys.joinToString(","),
                    prompt = state.prompt,
                    note = trimmedNote,
                    createdAt = if (isEditing) state.createdAt else now,
                    photoPathsCsv = safePhotoCsv,
                    customMoodKey = state.selectedMoodKey.ifBlank { mood.name },
                    templateId = state.selectedTemplate.name,
                    tagsCsv = mergedTagsCsv,
                    audioMemoPath = safeAudioPath,
                    audioDurationMs = safeAudioDuration
                )
                runCatching {
                    dao.upsertEntry(entry)
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    _composer.update {
                        it.copy(savedBannerMessage = "Save failed: ${error.localizedMessage ?: "database error"}")
                    }
                    return@launch
                }

                // Clean up any photos/audio removed while editing this entry
                val removedPhotos = previousPhotos.filter { it !in entry.photoPaths }
                val removedAudio = previousAudio?.takeIf { it != entry.audioFileName }
                if (removedPhotos.isNotEmpty() || removedAudio != null) {
                    withContext(ioDispatcher) {
                        removedPhotos.forEach { cleanupOrphanPhotoIfUnused(it) }
                        if (removedAudio != null) cleanupOrphanAudioIfUnused(removedAudio)
                    }
                }

                val backupResult = if (preferences.autoBackupEnabled) {
                    performAutoBackupInternal()
                } else {
                    null
                }
                val savedMessage = when {
                    isEditing && backupResult?.isFailure == true -> "Entry updated (auto-backup failed)"
                    isEditing && backupResult?.isSuccess == true -> "Entry updated & backed up!"
                    isEditing -> "Entry updated!"
                    backupResult?.isFailure == true -> "Saved at ${formatTimestamp(now)} (auto-backup failed)"
                    else -> "Saved at ${formatTimestamp(now)} ✨"
                }

                val today = LocalDate.now()
                _currentDate.value = today
                _composer.update { current ->
                    val stillSameDraft = current.editingEntryId == state.editingEntryId &&
                        current.createdAt == state.createdAt &&
                        current.note == state.note &&
                        current.selectedActivityKeys == state.selectedActivityKeys &&
                        current.selectedTags == state.selectedTags &&
                        current.attachedPhotos == state.attachedPhotos &&
                        current.audioMemoPath == state.audioMemoPath
                    if (stillSameDraft) {
                        ComposerState(
                            date = today,
                            createdAt = System.currentTimeMillis(),
                            selectedMood = mood,
                            selectedMoodKey = state.selectedMoodKey.ifBlank { mood.name },
                            selectedActivityKeys = emptySet(),
                            selectedTags = emptySet(),
                            selectedTemplate = WritingTemplate.KURZGESAGT,
                            prompt = CosmicPrompts.promptForDate(today),
                            note = "",
                            attachedPhotos = emptyList(),
                            audioMemoPath = "",
                            audioDurationMs = 0L,
                            savedBannerMessage = savedMessage
                        )
                    } else {
                        current.copy(savedBannerMessage = savedMessage)
                    }
                }
                refreshWidget()
            } finally {
                savingInProgress.set(false)
            }
        }
    }

    /**
     * Strictly insert-only save for Quick Capture (including locked Write-Only mode).
     * Never reads existing entries and never mutates the full app's composer draft.
     */
    suspend fun saveQuickCaptureEntry(draft: QuickCaptureDraft): Result<Long> = withContext(ioDispatcher) {
        try {
            val safeMoodLevel = draft.selectedMoodLevel.coerceIn(1, 5)
            val safeMoodKey = draft.selectedMoodKey.trim().ifBlank { Mood.fromLevel(safeMoodLevel).name }
            val trimmedNote = draft.note.trim()
            val mergedTagsCsv = TagUtils.formatTagsCsv(TagUtils.mergeTags(emptySet(), trimmedNote))
            val safePhotoCsv = MediaFileUtils.formatCsvFileNames(draft.attachedPhotos)
            val safeAudioPath = MediaFileUtils.sanitizeFileName(draft.audioMemoPath) ?: ""
            val safeAudioDuration = if (safeAudioPath.isEmpty()) 0L else draft.audioDurationMs.coerceAtLeast(0L)
            val now = System.currentTimeMillis()
            val entry = DiaryEntry(
                id = 0L,
                date = draft.date.toString(),
                moodLevel = safeMoodLevel,
                activitiesCsv = "",
                prompt = "Quick Capture",
                note = trimmedNote,
                createdAt = now,
                photoPathsCsv = safePhotoCsv,
                customMoodKey = safeMoodKey,
                templateId = "",
                tagsCsv = mergedTagsCsv,
                audioMemoPath = safeAudioPath,
                audioDurationMs = safeAudioDuration
            )
            val id = dao.upsertEntry(entry)
            refreshWidget()
            if (preferences.autoBackupEnabled) {
                triggerSilentAutoBackup()
            }
            Result.success(id)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun startEditing(entry: DiaryEntry) {
        val parsedDate = runCatching { LocalDate.parse(entry.date.trim()) }.getOrDefault(LocalDate.now())
        _composer.value = ComposerState(
            editingEntryId = entry.id,
            date = parsedDate,
            createdAt = entry.createdAt,
            selectedMood = entry.mood,
            selectedMoodKey = entry.customMoodKey.ifBlank { entry.mood.name },
            selectedActivityKeys = entry.activityKeys.toSet(),
            selectedTags = entry.tags.toSet(),
            selectedTemplate = WritingTemplate.fromName(entry.templateId),
            prompt = entry.prompt.ifBlank { CosmicPrompts.promptForDate(parsedDate) },
            note = entry.note,
            attachedPhotos = entry.photoPaths,
            audioMemoPath = entry.audioFileName ?: "",
            audioDurationMs = if (entry.hasAudioMemo) entry.audioDurationMs else 0L,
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

    /** Opens a fresh composer targeting [date] (used by "Write for this day" in Entries). */
    fun startNewEntryForDate(date: LocalDate) {
        val now = System.currentTimeMillis()
        val createdAt = if (date == _currentDate.value) {
            now
        } else {
            date.atTime(LocalTime.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }
        _composer.value = ComposerState(
            date = date,
            createdAt = createdAt,
            prompt = CosmicPrompts.promptForDate(date)
        )
    }

    fun deleteEntry(entry: DiaryEntry) {
        viewModelScope.launch {
            // Soft-delete into the 30-day Trash Bin; keep photos and audio memos intact on disk
            dao.softDeleteEntry(entry.id, System.currentTimeMillis())
            if (_composer.value.editingEntryId == entry.id) {
                cancelEditing()
            }
            triggerSilentAutoBackup()
            refreshWidget()
        }
    }

    fun restoreFromTrash(entry: DiaryEntry) {
        viewModelScope.launch {
            dao.restoreEntry(entry.id)
            triggerSilentAutoBackup()
            refreshWidget()
        }
    }

    fun deleteEntryPermanently(entry: DiaryEntry) {
        viewModelScope.launch {
            dao.deleteEntry(entry)
            if (_composer.value.editingEntryId == entry.id) {
                cancelEditing()
            }
            val audioFile = entry.audioFileName
            if (entry.photoPaths.isNotEmpty() || audioFile != null) {
                withContext(ioDispatcher) {
                    entry.photoPaths.forEach { cleanupOrphanPhotoIfUnused(it) }
                    if (audioFile != null) cleanupOrphanAudioIfUnused(audioFile)
                }
            }
            triggerSilentAutoBackup()
            refreshWidget()
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val trashed = dao.getTrashedEntriesOnce()
            if (trashed.isEmpty()) return@launch
            val candidatePhotos = trashed.flatMap { it.photoPaths }.toSet()
            val candidateAudio = trashed.mapNotNull { it.audioFileName }.toSet()
            dao.emptyTrash()
            if (candidatePhotos.isNotEmpty() || candidateAudio.isNotEmpty()) {
                withContext(ioDispatcher) {
                    candidatePhotos.forEach { cleanupOrphanPhotoIfUnused(it) }
                    candidateAudio.forEach { cleanupOrphanAudioIfUnused(it) }
                }
            }
            triggerSilentAutoBackup()
            refreshWidget()
        }
    }

    suspend fun purgeExpiredTrashInternal(nowMs: Long = System.currentTimeMillis()): Int {
        val state = _composer.value
        val purged = TrashCleanupHelper.purgeExpired(
            context = appContext,
            dao = dao,
            nowMs = nowMs,
            composerPhotos = state.attachedPhotos.toSet(),
            composerAudio = state.audioMemoPath
        )
        if (purged > 0) {
            triggerSilentAutoBackup()
            refreshWidget()
        }
        return purged
    }

    private suspend fun cleanupOrphanPhotoIfUnused(fileName: String) {
        val stillReferencedInDb = dao.getAllEntriesIncludingTrashOnce().any { fileName in it.photoPaths }
        val inComposer = fileName in _composer.value.attachedPhotos
        if (!stillReferencedInDb && !inComposer) {
            runCatching {
                PhotoStorageManager.deletePhotoFiles(appContext, listOf(fileName))
            }
        }
    }

    private suspend fun cleanupOrphanAudioIfUnused(fileName: String) {
        val stillReferencedInDb = dao.getAllEntriesIncludingTrashOnce().any { it.audioFileName == fileName }
        val inComposer = _composer.value.audioMemoPath == fileName
        if (!stillReferencedInDb && !inComposer) {
            runCatching {
                AudioMemoManager.deleteAudioFiles(appContext, listOf(fileName))
            }
        }
    }

    // ---- Custom Moods CRUD ----

    fun saveMood(moodEntity: MoodEntity) {
        val cleanLabel = moodEntity.label.trim()
        if (cleanLabel.isEmpty()) return
        val key = moodEntity.key.trim().ifEmpty {
            "MOOD_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        }
        viewModelScope.launch {
            val nextSort = if (moodEntity.sortOrder > 0) {
                moodEntity.sortOrder
            } else {
                (dao.getAllMoodsOnce().maxOfOrNull { it.sortOrder } ?: 10) + 1
            }
            dao.upsertMood(
                moodEntity.copy(
                    key = key,
                    level = moodEntity.level.coerceIn(1, 5),
                    label = cleanLabel,
                    cosmicTag = moodEntity.cosmicTag.trim(),
                    sortOrder = nextSort
                )
            )
            triggerSilentAutoBackup()
            refreshWidget()
        }
    }

    fun setMoodArchived(moodEntity: MoodEntity, archived: Boolean) {
        viewModelScope.launch {
            if (archived) {
                val activeCount = dao.getAllMoodsOnce().count { !it.isArchived }
                if (activeCount <= 1) return@launch // Keep at least 1 active mood
            }
            dao.upsertMood(moodEntity.copy(isArchived = archived))
            triggerSilentAutoBackup()
            refreshWidget()
        }
    }

    fun deleteMood(moodEntity: MoodEntity) {
        if (moodEntity.isDefault) return
        viewModelScope.launch {
            dao.deleteMoodByKey(moodEntity.key)
            if (_composer.value.selectedMoodKey == moodEntity.key) {
                _composer.update { it.copy(selectedMood = null, selectedMoodKey = "") }
            }
            triggerSilentAutoBackup()
            refreshWidget()
        }
    }

    /** Restores a single built-in mood to its original name, color, icon, and visibility without touching entries. */
    fun resetMoodToDefault(key: String) {
        val defaultMood = DefaultMoods.defaultForKey(key) ?: return
        viewModelScope.launch {
            dao.upsertMood(defaultMood)
            if (_composer.value.selectedMoodKey == defaultMood.key) {
                _composer.update { it.copy(selectedMood = Mood.fromLevel(defaultMood.level)) }
            }
            triggerSilentAutoBackup()
            refreshWidget()
        }
    }

    /** Restores all 5 built-in moods to their defaults while keeping custom moods and diary entries untouched. */
    fun resetAllDefaultMoods() {
        viewModelScope.launch {
            dao.replaceMoods(DefaultMoods.list)
            val currentKey = _composer.value.selectedMoodKey
            DefaultMoods.defaultForKey(currentKey)?.let { restored ->
                _composer.update { it.copy(selectedMood = Mood.fromLevel(restored.level)) }
            }
            triggerSilentAutoBackup()
            refreshWidget()
        }
    }

    // ---- Activities CRUD & Archive ----

    fun addCustomActivity(label: String, emoji: String, category: ActivityCategory) {
        val cleanLabel = label.trim()
        if (cleanLabel.isEmpty()) return
        val cleanEmoji = emoji.trim().ifEmpty { "⭐" }
        val key = "CUSTOM_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        viewModelScope.launch {
            val nextSort = (dao.getAllActivitiesOnce().maxOfOrNull { it.sortOrder } ?: 100) + 1
            dao.upsertActivity(
                ActivityEntity(
                    key = key,
                    label = cleanLabel,
                    emoji = cleanEmoji,
                    category = category.name,
                    isDefault = false,
                    sortOrder = nextSort,
                    isArchived = false
                )
            )
            triggerSilentAutoBackup()
        }
    }

    fun updateActivity(activity: ActivityEntity) {
        val cleanLabel = activity.label.trim()
        if (cleanLabel.isEmpty()) return
        viewModelScope.launch {
            dao.upsertActivity(
                activity.copy(
                    label = cleanLabel,
                    emoji = activity.emoji.trim().ifEmpty { "⭐" }
                )
            )
            triggerSilentAutoBackup()
        }
    }

    fun setActivityArchived(activity: ActivityEntity, archived: Boolean) {
        viewModelScope.launch {
            dao.upsertActivity(activity.copy(isArchived = archived))
            if (archived) {
                _composer.update { state ->
                    state.copy(selectedActivityKeys = state.selectedActivityKeys - activity.key)
                }
            }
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

    // ---- Goals & Habits ----

    fun addGoal(title: String, activityKey: String, period: GoalPeriod, targetCount: Int) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || activityKey.isBlank()) return
        val id = "GOAL_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        viewModelScope.launch {
            dao.upsertGoal(
                GoalEntity(
                    id = id,
                    title = cleanTitle,
                    activityKey = activityKey,
                    period = period.name,
                    targetCount = targetCount.coerceIn(1, if (period == GoalPeriod.DAILY) 10 else 14)
                )
            )
            triggerSilentAutoBackup()
        }
    }

    fun updateGoal(goal: GoalEntity) {
        val cleanTitle = goal.title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            dao.upsertGoal(
                goal.copy(
                    title = cleanTitle,
                    targetCount = goal.targetCount.coerceIn(1, if (goal.periodEnum == GoalPeriod.DAILY) 10 else 14)
                )
            )
            triggerSilentAutoBackup()
        }
    }

    fun setGoalArchived(goal: GoalEntity, archived: Boolean) {
        viewModelScope.launch {
            dao.upsertGoal(goal.copy(isArchived = archived))
            triggerSilentAutoBackup()
        }
    }

    fun deleteGoal(goal: GoalEntity) {
        viewModelScope.launch {
            dao.deleteGoalById(goal.id)
            triggerSilentAutoBackup()
        }
    }

    /**
     * Quick-logs a goal's linked activity for today: attaches it to today's newest entry,
     * or creates a lightweight Good check-in entry if none exists yet today.
     */
    fun quickLogGoal(goal: GoalEntity) {
        viewModelScope.launch {
            val today = LocalDate.now()
            val todayStr = today.toString()
            val existingToday = dao.getEntriesByDate(todayStr).firstOrNull()
            if (existingToday != null) {
                if (goal.activityKey in existingToday.activityKeys) {
                    // Toggle off if already logged on today's latest entry
                    val updatedKeys = existingToday.activityKeys - goal.activityKey
                    dao.upsertEntry(existingToday.copy(activitiesCsv = updatedKeys.joinToString(",")))
                } else {
                    val updatedKeys = existingToday.activityKeys + goal.activityKey
                    dao.upsertEntry(existingToday.copy(activitiesCsv = updatedKeys.joinToString(",")))
                }
            } else {
                dao.upsertEntry(
                    DiaryEntry(
                        date = todayStr,
                        moodLevel = Mood.GOOD.level,
                        activitiesCsv = goal.activityKey,
                        prompt = "Goal Check-in",
                        note = "Completed goal: ${goal.title}",
                        createdAt = System.currentTimeMillis(),
                        customMoodKey = Mood.GOOD.name
                    )
                )
            }
            triggerSilentAutoBackup()
            refreshWidget()
        }
    }

    // ---- Multiple Reminders ----

    fun addReminder(label: String, hour: Int, minute: Int) {
        val cleanLabel = label.trim().ifEmpty { "Daily Check-in" }
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        viewModelScope.launch {
            val id = dao.upsertReminder(
                ReminderEntity(
                    label = cleanLabel,
                    hour = safeHour,
                    minute = safeMinute,
                    isEnabled = true
                )
            )
            ReminderScheduler.scheduleReminder(
                appContext,
                ReminderEntity(id = id, label = cleanLabel, hour = safeHour, minute = safeMinute, isEnabled = true)
            )
            triggerSilentAutoBackup()
        }
    }

    fun updateReminder(reminder: ReminderEntity) {
        val updated = reminder.copy(
            label = reminder.label.trim().ifEmpty { "Daily Check-in" },
            hour = reminder.hour.coerceIn(0, 23),
            minute = reminder.minute.coerceIn(0, 59)
        )
        viewModelScope.launch {
            dao.upsertReminder(updated)
            if (updated.isEnabled) {
                ReminderScheduler.scheduleReminder(appContext, updated)
            } else {
                ReminderScheduler.cancelReminder(appContext, updated.id)
            }
            triggerSilentAutoBackup()
        }
    }

    fun toggleReminder(reminder: ReminderEntity, enabled: Boolean) {
        updateReminder(reminder.copy(isEnabled = enabled))
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            ReminderScheduler.cancelReminder(appContext, reminder.id)
            dao.deleteReminderById(reminder.id)
            triggerSilentAutoBackup()
        }
    }

    // ---- Calendar navigation ----

    fun previousMonth() {
        _displayedMonth.update { it.minusMonths(1) }
    }

    fun nextMonth() {
        _displayedMonth.update { it.plusMonths(1) }
    }

    fun selectCalendarDate(date: LocalDate) {
        _selectedCalendarDate.value = date
        val targetMonth = YearMonth.from(date)
        if (_displayedMonth.value != targetMonth) {
            _displayedMonth.value = targetMonth
        }
    }

    fun jumpToToday() {
        val today = _currentDate.value
        _displayedMonth.value = YearMonth.from(today)
        _selectedCalendarDate.value = today
    }

    // ---- Backup & Export ----

    suspend fun exportBackupJson(): String {
        val allEntries = dao.getAllEntriesIncludingTrashOnce()
        val allActivities = dao.getAllActivitiesOnce()
        val allMoods = dao.getAllMoodsOnce()
        val allGoals = dao.getAllGoalsOnce()
        val allReminders = dao.getAllRemindersOnce()
        return withContext(Dispatchers.Default) {
            BackupManager.exportToJson(
                entries = allEntries,
                activities = allActivities,
                moods = allMoods,
                goals = allGoals,
                reminders = allReminders
            )
        }
    }

    suspend fun writeBackupZip(outputStream: OutputStream, passphrase: String? = null) {
        val allEntries = dao.getAllEntriesIncludingTrashOnce()
        val allActivities = dao.getAllActivitiesOnce()
        val allMoods = dao.getAllMoodsOnce()
        val allGoals = dao.getAllGoalsOnce()
        val allReminders = dao.getAllRemindersOnce()
        withContext(ioDispatcher) {
            BackupManager.writeBackupArchive(
                context = appContext,
                entries = allEntries,
                activities = allActivities,
                outputStream = outputStream,
                moods = allMoods,
                goals = allGoals,
                reminders = allReminders,
                passphrase = passphrase
            )
        }
    }

    suspend fun createShareableBackupZipUri(passphrase: String? = null): Pair<Uri, String> {
        val allEntries = dao.getAllEntriesIncludingTrashOnce()
        val allActivities = dao.getAllActivitiesOnce()
        val allMoods = dao.getAllMoodsOnce()
        val allGoals = dao.getAllGoalsOnce()
        val allReminders = dao.getAllRemindersOnce()
        return withContext(ioDispatcher) {
            BackupManager.createShareableBackupZipUri(
                context = appContext,
                entries = allEntries,
                activities = allActivities,
                moods = allMoods,
                goals = allGoals,
                reminders = allReminders,
                passphrase = passphrase
            )
        }
    }

    suspend fun exportCsv(): String {
        val allEntries = dao.getAllEntriesOnce()
        val allActivities = dao.getAllActivitiesOnce()
        val allMoods = dao.getAllMoodsOnce()
        return withContext(Dispatchers.Default) {
            ExportManager.exportToCsv(allEntries, allActivities, allMoods)
        }
    }

    suspend fun exportMarkdown(range: ExportDateRange = ExportDateRange.All): String {
        val allEntries = dao.getAllEntriesOnce()
        val filtered = ExportRangeHelper.filterEntries(allEntries, range)
        val allActivities = dao.getAllActivitiesOnce()
        val allMoods = dao.getAllMoodsOnce()
        val computed = computeStats(filtered, allActivities, _currentDate.value)
        val rangeLabel = ExportRangeHelper.describe(range)
        return withContext(Dispatchers.Default) {
            ExportManager.exportToMarkdown(
                entries = filtered,
                activities = allActivities,
                moods = allMoods,
                rangeLabel = rangeLabel,
                currentStreak = computed.currentStreak,
                longestStreak = computed.longestStreak,
                averageMood = computed.averageMood,
                exportedDate = _currentDate.value
            )
        }
    }

    suspend fun writePdfReport(outputStream: OutputStream, range: ExportDateRange = ExportDateRange.All) {
        val allEntries = dao.getAllEntriesOnce()
        val filtered = ExportRangeHelper.filterEntries(allEntries, range)
        val allActivities = dao.getAllActivitiesOnce()
        val allMoods = dao.getAllMoodsOnce()
        val computed = computeStats(filtered, allActivities, _currentDate.value)
        val rangeLabel = ExportRangeHelper.describe(range)
        withContext(ioDispatcher) {
            ExportManager.writePdfReport(
                outputStream = outputStream,
                entries = filtered,
                activities = allActivities,
                moods = allMoods,
                currentStreak = computed.currentStreak,
                longestStreak = computed.longestStreak,
                averageMood = computed.averageMood,
                rangeLabel = rangeLabel,
                exportedDate = _currentDate.value
            )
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
                    lastBackupEntryCount = count,
                    lastBackupError = null
                )
            }
        }
    }

    suspend fun restoreFromLocalAutoBackup(): Result<Pair<Int, Int>> {
        val json = withContext(ioDispatcher) {
            BackupManager.readLocalAutoBackup(appContext)
        } ?: return Result.failure(IllegalStateException("No local auto-backup found yet"))
        return importBackupJson(json)
    }

    data class RestoreSummary(
        val insertedEntryCount: Int,
        val activityCount: Int,
        val restoredPhotoCount: Int = 0,
        val restoredAudioCount: Int = 0
    )

    suspend fun importBackupFromStream(
        inputStream: InputStream,
        passphrase: String? = null
    ): Result<RestoreSummary> = runCatching {
        val bundle = withContext(ioDispatcher) {
            BackupManager.importBackupFromStream(appContext, inputStream, passphrase = passphrase)
        }
        try {
            val outcome = applyRestoreBundle(bundle)
            RestoreSummary(
                insertedEntryCount = outcome.insertedEntryCount,
                activityCount = outcome.activityCount,
                restoredPhotoCount = outcome.bundle.restoredPhotoCount,
                restoredAudioCount = outcome.bundle.restoredAudioCount
            )
        } catch (e: Exception) {
            bundle.newlyCreatedMediaFiles.forEach { file ->
                runCatching { if (file.exists()) file.delete() }
            }
            throw e
        }
    }.onFailure { error ->
        if (error is CancellationException) throw error
    }

    suspend fun importBackupJson(json: String): Result<Pair<Int, Int>> = runCatching {
        val payload = withContext(Dispatchers.Default) {
            BackupManager.importFromJson(json)
        }
        val result = applyRestoreBundle(BackupRestoreBundle(payload = payload))
        result.insertedEntryCount to result.activityCount
    }.onFailure { error ->
        if (error is CancellationException) throw error
    }

    suspend fun stageExternalImport(
        inputStream: InputStream,
        fileName: String,
        requestedSource: ExternalImportSource = ExternalImportSource.AUTO
    ): Result<StagedExternalImport> = runCatching {
        withContext(ioDispatcher) {
            val existing = dao.getAllEntriesIncludingTrashOnce()
            ExternalDiaryImporter.stageFromStream(
                context = appContext,
                inputStream = inputStream,
                fileName = fileName,
                requestedSource = requestedSource,
                existingEntries = existing
            )
        }
    }.onFailure { error ->
        if (error is CancellationException) throw error
    }

    suspend fun commitExternalImport(
        staged: StagedExternalImport,
        skipDuplicates: Boolean = true,
        onProgress: (ExternalImportProgress) -> Unit = {}
    ): Result<ExternalImportSummary> = runCatching {
        withContext(ioDispatcher) {
            val preview = staged.preview
            val records = preview.records
            val existing = dao.getAllEntriesIncludingTrashOnce()
            val duplicateIndices = ExternalDiaryImporter.findDuplicateIndices(records, existing)
            val totalToProcess = if (skipDuplicates) {
                (records.size - duplicateIndices.size).coerceAtLeast(0)
            } else {
                records.size
            }

            val entriesToInsert = mutableListOf<DiaryEntry>()
            val newlyCreatedMedia = mutableListOf<java.io.File>()
            var skippedCount = 0
            var attachedPhotos = 0
            var attachedAudio = 0
            var failedMedia = 0
            var processed = 0

            try {
                records.forEachIndexed { index, record ->
                    if (skipDuplicates && index in duplicateIndices) {
                        skippedCount++
                        return@forEachIndexed
                    }

                    val savedPhotoNames = mutableListOf<String>()
                    record.photoRefs.forEach { ref ->
                        val stagedFile = staged.stagedPhotosByRef[ref] ?: return@forEach
                        val photoRes = PhotoStorageManager.saveCompressedPhotoFromFile(appContext, stagedFile)
                        photoRes.onSuccess { fileName ->
                            savedPhotoNames.add(fileName)
                            newlyCreatedMedia.add(java.io.File(PhotoStorageManager.getPhotosDir(appContext), fileName))
                            attachedPhotos++
                        }.onFailure {
                            failedMedia++
                        }
                    }

                    var savedAudioName = ""
                    var savedAudioDuration = record.audioDurationMs
                    record.audioRef?.let { ref ->
                        val stagedAudio = staged.stagedAudioByRef[ref] ?: return@let
                        val ext = stagedAudio.extension.ifBlank { "m4a" }
                        val audioRes = AudioMemoManager.saveImportedAudioFile(
                            context = appContext,
                            sourceFile = stagedAudio,
                            extensionHint = ext,
                            fallbackDurationMs = record.audioDurationMs
                        )
                        audioRes.onSuccess { memo ->
                            savedAudioName = memo.fileName
                            savedAudioDuration = memo.durationMs
                            newlyCreatedMedia.add(java.io.File(AudioMemoManager.getAudioDir(appContext), memo.fileName))
                            attachedAudio++
                        }.onFailure {
                            failedMedia++
                        }
                    }

                    entriesToInsert.add(
                        record.toDiaryEntry(
                            photoPaths = savedPhotoNames,
                            audioMemoPath = savedAudioName,
                            audioDurationMs = savedAudioDuration
                        )
                    )
                    processed++
                    onProgress(
                        ExternalImportProgress(
                            processed = processed,
                            total = totalToProcess.coerceAtLeast(1),
                            message = if (record.photoRefs.isNotEmpty()) {
                                "Importing entries & compressing photos…"
                            } else {
                                "Importing entries…"
                            }
                        )
                    )
                }

                // Merge-only: never wipes or replaces existing entries
                if (entriesToInsert.isNotEmpty()) {
                    runInTransaction {
                        dao.insertAllEntries(entriesToInsert)
                    }
                }
            } catch (e: Exception) {
                newlyCreatedMedia.forEach { file ->
                    runCatching { if (file.exists()) file.delete() }
                }
                throw e
            }

            if (preferences.autoBackupEnabled && entriesToInsert.isNotEmpty()) {
                performAutoBackupInternal()
            }
            refreshWidget()

            ExternalImportSummary(
                source = preview.detectedSource,
                importedEntries = entriesToInsert.size,
                skippedDuplicates = skippedCount,
                attachedPhotos = attachedPhotos,
                attachedAudio = attachedAudio,
                failedMedia = failedMedia
            )
        }
    }.onFailure { error ->
        if (error is CancellationException) throw error
    }

    private suspend fun applyRestoreBundle(bundle: BackupRestoreBundle): RestoreOutcome {
        val payload = bundle.payload
        ensureDefaultDataSeeded()
        var insertedEntryCount = 0
        val remindersToSchedule = mutableListOf<ReminderEntity>()

        runInTransaction {
            if (payload.moods.isNotEmpty()) {
                dao.replaceMoods(payload.moods)
            }
            if (payload.activities.isNotEmpty()) {
                dao.replaceActivities(payload.activities)
            }
            if (payload.goals.isNotEmpty()) {
                dao.replaceGoals(payload.goals)
            }
            if (payload.reminders.isNotEmpty()) {
                val existingRems = dao.getAllRemindersOnce()
                    .map { "${it.label}|${it.hour}|${it.minute}" }
                    .toHashSet()
                payload.reminders
                    .filter { existingRems.add("${it.label}|${it.hour}|${it.minute}") }
                    .forEach { rem ->
                        val id = dao.upsertReminder(rem)
                        if (rem.isEnabled) {
                            remindersToSchedule.add(rem.copy(id = id))
                        }
                    }
            }
            val existingEntries = dao.getAllEntriesIncludingTrashOnce()
            val newEntries = filterNewEntries(existingEntries, payload.entries)
            if (newEntries.isNotEmpty()) {
                dao.insertAllEntries(newEntries)
                insertedEntryCount = newEntries.size
            }
        }

        // Schedule reminder alarms outside the DB transaction so alarm permission limits never fail restore
        remindersToSchedule.forEach { reminder ->
            runCatching {
                ReminderScheduler.scheduleReminder(appContext, reminder)
            }
        }

        if (preferences.autoBackupEnabled) {
            performAutoBackupInternal()
        }
        refreshWidget()
        return RestoreOutcome(
            bundle = bundle.copy(payload = payload),
            insertedEntryCount = insertedEntryCount,
            activityCount = payload.activities.size
        )
    }

    private data class RestoreOutcome(
        val bundle: BackupRestoreBundle,
        val insertedEntryCount: Int,
        val activityCount: Int
    ) {
        val payload get() = bundle.payload
        val restoredEntryCountPair: Pair<Int, Int> get() = insertedEntryCount to activityCount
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

        internal data class EntriesDisplayResult(
            val entries: List<DiaryEntry>,
            val isMultiDateSearchActive: Boolean
        )

        /**
         * Resolves entries shown on the Entries screen:
         * - When no search query or mood/#tag/activity filter is active, strictly returns entries
         *   for [selectedDate] only (never dumping the full history list).
         * - When any search query or filter is active, searches across all dates and returns
         *   matching entries; clearing them immediately restores single-date view.
         */
        internal fun resolveEntriesDisplay(
            entries: List<DiaryEntry>,
            query: String,
            moodFilterLevel: Int?,
            activityFilterKey: String?,
            selectedDate: LocalDate,
            activityMap: Map<String, ActivityEntity>,
            moodMap: Map<String, MoodEntity>,
            tagFilter: String? = null
        ): EntriesDisplayResult {
            val isMultiDateSearchActive = query.isNotBlank() ||
                moodFilterLevel != null ||
                activityFilterKey != null ||
                !tagFilter.isNullOrBlank()
            val matched = filterEntries(
                entries = entries,
                query = query,
                moodFilterLevel = moodFilterLevel,
                activityFilterKey = activityFilterKey,
                selectedDate = if (isMultiDateSearchActive) null else selectedDate,
                activityMap = activityMap,
                moodMap = moodMap,
                tagFilter = tagFilter
            )
            return EntriesDisplayResult(
                entries = matched,
                isMultiDateSearchActive = isMultiDateSearchActive
            )
        }

        internal fun filterEntries(
            entries: List<DiaryEntry>,
            query: String,
            moodFilterLevel: Int?,
            activityFilterKey: String?,
            selectedDate: LocalDate?,
            activityMap: Map<String, ActivityEntity>,
            moodMap: Map<String, MoodEntity>,
            tagFilter: String? = null
        ): List<DiaryEntry> {
            val needle = query.trim().lowercase(Locale.ROOT)
            val normalizedQueryTag = if (needle.startsWith("#")) TagUtils.normalizeTag(needle) else null
            val normalizedTagFilter = tagFilter?.let { TagUtils.normalizeTag(it) }
            val dateStr = selectedDate?.toString()
            return entries.filter { entry ->
                if (dateStr != null && entry.date != dateStr) return@filter false
                if (moodFilterLevel != null && entry.mood.level != moodFilterLevel) return@filter false
                if (activityFilterKey != null && activityFilterKey !in entry.activityKeys) return@filter false
                val entryTags = if (normalizedTagFilter != null || needle.isNotEmpty()) {
                    entry.effectiveTags
                } else {
                    emptyList()
                }
                if (normalizedTagFilter != null && normalizedTagFilter !in entryTags) return@filter false
                if (needle.isNotEmpty()) {
                    val moodLabel = (moodMap[entry.customMoodKey]?.label ?: entry.mood.label)
                        .lowercase(Locale.ROOT)
                    val activityText = entry.activityKeys.joinToString(" ") { key ->
                        activityMap[key]?.label ?: key
                    }.lowercase(Locale.ROOT)
                    val matchesTag = if (normalizedQueryTag != null) {
                        entryTags.any { it.contains(normalizedQueryTag) }
                    } else {
                        entryTags.any { it.contains(needle) }
                    }
                    val matches = entry.note.lowercase(Locale.ROOT).contains(needle) ||
                        entry.prompt.lowercase(Locale.ROOT).contains(needle) ||
                        moodLabel.contains(needle) ||
                        activityText.contains(needle) ||
                        matchesTag
                    if (!matches) return@filter false
                }
                true
            }
        }

        internal fun computeGoalProgress(
            goals: List<GoalEntity>,
            entries: List<DiaryEntry>,
            activities: List<ActivityEntity>,
            today: LocalDate = LocalDate.now()
        ): List<GoalProgress> {
            if (goals.isEmpty()) return emptyList()
            val activityMap = activities.associateBy { it.key }
            val parsedEntries = entries.mapNotNull { entry ->
                val d = runCatching { LocalDate.parse(entry.date.trim()) }.getOrNull() ?: return@mapNotNull null
                d to entry
            }
            val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val currentWeekEnd = currentWeekStart.plusDays(6)

            return goals.map { goal ->
                val matchingEntries = parsedEntries.filter { (_, entry) ->
                    goal.activityKey in entry.activityKeys
                }
                val matchingDates = matchingEntries.map { it.first }.distinct().toHashSet()
                val loggedToday = today in matchingDates

                val completedThisPeriod = when (goal.periodEnum) {
                    GoalPeriod.DAILY -> matchingEntries.count { it.first == today }
                    GoalPeriod.WEEKLY -> matchingDates.count { d ->
                        !d.isBefore(currentWeekStart) && !d.isAfter(currentWeekEnd)
                    }
                }
                val target = goal.targetCount.coerceAtLeast(1)
                val isCompleted = completedThisPeriod >= target

                val streak = when (goal.periodEnum) {
                    GoalPeriod.DAILY -> {
                        val dailyCounts = matchingEntries.groupingBy { it.first }.eachCount()
                        var s = 0
                        val start = when {
                            (dailyCounts[today] ?: 0) >= target -> today
                            (dailyCounts[today.minusDays(1)] ?: 0) >= target -> today.minusDays(1)
                            else -> null
                        }
                        if (start != null) {
                            var cursor: LocalDate = start
                            while ((dailyCounts[cursor] ?: 0) >= target) {
                                s++
                                cursor = cursor.minusDays(1)
                            }
                        }
                        s
                    }
                    GoalPeriod.WEEKLY -> {
                        val weekCounts = matchingDates
                            .groupBy { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
                            .mapValues { it.value.size }
                        var s = 0
                        val startWeek = when {
                            (weekCounts[currentWeekStart] ?: 0) >= target -> currentWeekStart
                            (weekCounts[currentWeekStart.minusWeeks(1)] ?: 0) >= target -> currentWeekStart.minusWeeks(1)
                            else -> null
                        }
                        if (startWeek != null) {
                            var cursor: LocalDate = startWeek
                            while ((weekCounts[cursor] ?: 0) >= target) {
                                s++
                                cursor = cursor.minusWeeks(1)
                            }
                        }
                        s
                    }
                }

                GoalProgress(
                    goal = goal,
                    activity = activityMap[goal.activityKey],
                    completedCount = completedThisPeriod,
                    isCompletedThisPeriod = isCompleted,
                    isLoggedToday = loggedToday,
                    currentStreak = streak
                )
            }
        }

        internal fun computeStats(
            list: List<DiaryEntry>,
            allActivities: List<ActivityEntity>,
            today: LocalDate = LocalDate.now(),
            completedGoalsCount: Int = 0
        ): StatsUiState {
            if (list.isEmpty()) {
                return StatsUiState(
                    milestones = computeMilestones(0, 0, 0, 0, completedGoalsCount)
                )
            }

            val activityMap = allActivities.associateBy { it.key }
            val parsedEntries = list.mapNotNull { entry ->
                val d = runCatching { LocalDate.parse(entry.date.trim()) }.getOrNull() ?: return@mapNotNull null
                d to entry
            }
            if (parsedEntries.isEmpty()) {
                return StatsUiState(
                    milestones = computeMilestones(0, 0, 0, 0, completedGoalsCount)
                )
            }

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
            val thisMonth = YearMonth.from(today)
            val trendMonth = buildTrend(dayAverages, thisMonth.atDay(1), today)

            val overallActivityCounts = mutableMapOf<String, Int>()
            val perMoodCounts = mutableMapOf<Mood, MutableMap<String, Int>>()
            val activityMoodLevels = mutableMapOf<String, MutableList<Int>>()

            validEntries.forEach { entry ->
                val level = entry.mood.level
                val moodMap = perMoodCounts.getOrPut(entry.mood) { mutableMapOf() }
                entry.activityKeys.forEach { key ->
                    overallActivityCounts[key] = (overallActivityCounts[key] ?: 0) + 1
                    moodMap[key] = (moodMap[key] ?: 0) + 1
                    activityMoodLevels.getOrPut(key) { mutableListOf() }.add(level)
                }
            }

            fun resolveEntity(key: String): ActivityEntity =
                activityMap[key] ?: ActivityEntity(
                    key = key,
                    label = key.replace('_', ' ')
                        .lowercase(Locale.ROOT)
                        .replaceFirstChar { ch ->
                            if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
                        },
                    emoji = "⭐",
                    category = ActivityCategory.HOBBIES.name
                )

            fun resolveInsight(counts: Map<String, Int>, limit: Int): List<ActivityInsight> =
                counts.entries
                    .sortedWith(
                        compareByDescending<Map.Entry<String, Int>> { it.value }
                            .thenBy {
                                activityMap[it.key]?.label?.lowercase(Locale.ROOT)
                                    ?: it.key.lowercase(Locale.ROOT)
                            }
                    )
                    .map { (key, count) -> ActivityInsight(resolveEntity(key), count) }
                    .take(limit)

            val topActivities = resolveInsight(overallActivityCounts, 6)
            val activityFrequencies = resolveInsight(overallActivityCounts, 20)
            val topByMood = Mood.entries.associateWith { mood ->
                val map = perMoodCounts[mood] ?: emptyMap()
                resolveInsight(map, 3)
            }.filterValues { it.isNotEmpty() }

            val allCorrelations = activityMoodLevels.entries.map { (key, levels) ->
                val pos = levels.count { it >= 4 }
                val neu = levels.count { it == 3 }
                val neg = levels.count { it <= 2 }
                val avg = levels.average().toFloat()
                ActivityCorrelation(
                    activity = resolveEntity(key),
                    totalEntries = levels.size,
                    positiveCount = pos,
                    neutralCount = neu,
                    negativeCount = neg,
                    averageMood = avg,
                    deltaFromAverage = avg - overallAverage
                )
            }
            val positiveCorrelations = allCorrelations
                .filter { it.deltaFromAverage >= 0f && it.positiveCount > 0 }
                .sortedWith(
                    compareByDescending<ActivityCorrelation> { it.deltaFromAverage }
                        .thenByDescending { it.positiveCount }
                )
                .take(5)
            val negativeCorrelations = allCorrelations
                .filter { it.deltaFromAverage < 0f && it.negativeCount > 0 }
                .sortedWith(
                    compareBy<ActivityCorrelation> { it.deltaFromAverage }
                        .thenByDescending { it.negativeCount }
                )
                .take(5)

            val photoEntryCount = validEntries.count { it.photoPaths.isNotEmpty() }
            val milestones = computeMilestones(
                totalEntries = validEntries.size,
                bestStreak = maxOf(currentStreak, longest),
                uniqueActivities = overallActivityCounts.size,
                photoEntries = photoEntryCount,
                completedGoals = completedGoalsCount
            )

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
                trendMonth = trendMonth,
                topActivities = topActivities,
                activityFrequencies = activityFrequencies,
                topActivitiesByMood = topByMood,
                positiveCorrelations = positiveCorrelations,
                negativeCorrelations = negativeCorrelations,
                milestones = milestones,
                photoEntryCount = photoEntryCount
            )
        }

        private fun computeMilestones(
            totalEntries: Int,
            bestStreak: Int,
            uniqueActivities: Int,
            photoEntries: Int,
            completedGoals: Int
        ): List<MilestoneBadge> = listOf(
            MilestoneBadge("first_entry", "First Spark", "Log your first entry", "✨", totalEntries.coerceAtMost(1), 1, totalEntries >= 1),
            MilestoneBadge("streak_7", "7-Day Orbit", "Maintain a 7-day streak", "🔥", bestStreak.coerceAtMost(7), 7, bestStreak >= 7),
            MilestoneBadge("streak_30", "Lunar Cycle", "Maintain a 30-day streak", "🌕", bestStreak.coerceAtMost(30), 30, bestStreak >= 30),
            MilestoneBadge("entries_10", "Stargazer", "Write 10 journal entries", "🔭", totalEntries.coerceAtMost(10), 10, totalEntries >= 10),
            MilestoneBadge("entries_50", "Cosmic Chronicler", "Write 50 journal entries", "🪐", totalEntries.coerceAtMost(50), 50, totalEntries >= 50),
            MilestoneBadge("entries_100", "Supernova Author", "Write 100 journal entries", "🌟", totalEntries.coerceAtMost(100), 100, totalEntries >= 100),
            MilestoneBadge("activities_5", "Self-Aware", "Tag 5 different activities", "🧭", uniqueActivities.coerceAtMost(5), 5, uniqueActivities >= 5),
            MilestoneBadge("photo_1", "Visual Memory", "Attach a photo to an entry", "📸", photoEntries.coerceAtMost(1), 1, photoEntries >= 1),
            MilestoneBadge("goal_1", "Habit Builder", "Complete a daily/weekly goal", "🎯", completedGoals.coerceAtMost(1), 1, completedGoals >= 1)
        )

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
            database: DiaryDatabase,
            preferences: PreferencesManager,
            appContext: Context
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DiaryViewModel(
                    dao = database.diaryDao(),
                    preferences = preferences,
                    appContext = appContext.applicationContext,
                    runInTransaction = { block -> database.withTransaction { block() } }
                ) as T
            }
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
