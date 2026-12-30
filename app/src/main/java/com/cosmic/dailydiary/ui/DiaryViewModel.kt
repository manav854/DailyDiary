package com.cosmic.dailydiary.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cosmic.dailydiary.data.ActivityType
import com.cosmic.dailydiary.data.CosmicPrompts
import com.cosmic.dailydiary.data.DiaryDao
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.Mood
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class TodayUiState(
    val date: LocalDate = LocalDate.now(),
    val selectedMood: Mood? = null,
    val selectedActivities: Set<ActivityType> = emptySet(),
    val prompt: String = CosmicPrompts.promptForDate(LocalDate.now()),
    val note: String = "",
    val existingEntryId: Long = 0L,
    val savedBannerVisible: Boolean = false
)

data class StatsUiState(
    val totalEntries: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val moodCounts: Map<Mood, Int> = Mood.entries.associateWith { 0 },
    val topActivities: List<Pair<ActivityType, Int>> = emptyList()
)

class DiaryViewModel(private val dao: DiaryDao) : ViewModel() {

    private val _todayState = MutableStateFlow(TodayUiState())
    val todayState: StateFlow<TodayUiState> = _todayState.asStateFlow()

    private val _displayedMonth = MutableStateFlow(YearMonth.now())
    val displayedMonth: StateFlow<YearMonth> = _displayedMonth.asStateFlow()

    val entries: StateFlow<List<DiaryEntry>> = dao.observeAllEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stats: StateFlow<StatsUiState> = entries
        .map { list -> computeStats(list) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    init {
        loadEntryForDate(LocalDate.now())
    }

    fun loadEntryForDate(date: LocalDate) {
        viewModelScope.launch {
            val existing = dao.getEntryByDate(date.toString())
            _todayState.value = TodayUiState(
                date = date,
                selectedMood = existing?.mood,
                selectedActivities = existing?.activities?.toSet() ?: emptySet(),
                prompt = existing?.prompt ?: CosmicPrompts.promptForDate(date),
                note = existing?.note ?: "",
                existingEntryId = existing?.id ?: 0L,
                savedBannerVisible = false
            )
        }
    }

    fun selectMood(mood: Mood) {
        _todayState.update { it.copy(selectedMood = mood, savedBannerVisible = false) }
    }

    fun toggleActivity(activity: ActivityType) {
        _todayState.update { state ->
            val updated = state.selectedActivities.toMutableSet()
            if (!updated.add(activity)) {
                updated.remove(activity)
            }
            state.copy(selectedActivities = updated, savedBannerVisible = false)
        }
    }

    fun updateNote(text: String) {
        _todayState.update { it.copy(note = text, savedBannerVisible = false) }
    }

    fun saveTodayEntry() {
        val state = _todayState.value
        val mood = state.selectedMood ?: return
        viewModelScope.launch {
            val entry = DiaryEntry(
                id = state.existingEntryId,
                date = state.date.toString(),
                moodLevel = mood.level,
                activitiesCsv = state.selectedActivities.joinToString(",") { it.name },
                prompt = state.prompt,
                note = state.note.trim(),
                createdAt = System.currentTimeMillis()
            )
            val savedId = dao.upsertEntry(entry)
            _todayState.update {
                it.copy(
                    existingEntryId = if (it.existingEntryId == 0L) savedId else it.existingEntryId,
                    savedBannerVisible = true
                )
            }
        }
    }

    fun dismissSavedBanner() {
        _todayState.update { it.copy(savedBannerVisible = false) }
    }

    fun deleteEntry(entry: DiaryEntry) {
        viewModelScope.launch {
            dao.deleteEntry(entry)
            if (entry.date == _todayState.value.date.toString()) {
                loadEntryForDate(_todayState.value.date)
            }
        }
    }

    fun previousMonth() {
        _displayedMonth.update { it.minusMonths(1) }
    }

    fun nextMonth() {
        _displayedMonth.update { it.plusMonths(1) }
    }

    private fun computeStats(list: List<DiaryEntry>): StatsUiState {
        if (list.isEmpty()) return StatsUiState()

        val dates = list.mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
            .distinct()
            .sortedDescending()

        val today = LocalDate.now()
        var currentStreak = 0
        val start = when {
            dates.contains(today) -> today
            dates.contains(today.minusDays(1)) -> today.minusDays(1)
            else -> null
        }
        if (start != null) {
            var cursor = start
            val dateSet = dates.toSet()
            while (dateSet.contains(cursor)) {
                currentStreak++
                cursor = cursor.minusDays(1)
            }
        }

        val sortedAsc = dates.sorted()
        var longest = 0
        var run = 0
        var prev: LocalDate? = null
        for (d in sortedAsc) {
            run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
            if (run > longest) longest = run
            prev = d
        }

        val moodCounts = Mood.entries.associateWith { mood ->
            list.count { it.moodLevel == mood.level }
        }

        val activityCounts = mutableMapOf<ActivityType, Int>()
        list.forEach { entry ->
            entry.activities.forEach { act ->
                activityCounts[act] = (activityCounts[act] ?: 0) + 1
            }
        }
        val topActivities = activityCounts.entries
            .sortedByDescending { it.value }
            .take(4)
            .map { it.key to it.value }

        return StatsUiState(
            totalEntries = list.size,
            currentStreak = currentStreak,
            longestStreak = longest,
            moodCounts = moodCounts,
            topActivities = topActivities
        )
    }

    companion object {
        fun factory(dao: DiaryDao): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DiaryViewModel(dao) as T
            }
        }
    }
}
