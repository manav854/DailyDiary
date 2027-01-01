package com.cosmic.dailydiary.data

import java.time.LocalDate

enum class MemoryPeriod(val label: String, val badge: String) {
    ONE_YEAR_AGO("1 year ago", "1Y AGO"),
    ONE_MONTH_AGO("1 month ago", "1M AGO")
}

data class OnThisDayMemory(
    val entry: DiaryEntry,
    val period: MemoryPeriod
)

/**
 * Pure-JVM matcher that finds past diary entries from exactly 1 year ago or 1 month ago.
 */
object OnThisDayHelper {

    fun findMemories(
        entries: List<DiaryEntry>,
        today: LocalDate = LocalDate.now()
    ): List<OnThisDayMemory> {
        if (entries.isEmpty()) return emptyList()

        val oneYearAgoKey = today.minusYears(1).toString()
        val oneMonthAgoKey = today.minusMonths(1).toString()

        val yearMatches = mutableListOf<DiaryEntry>()
        val monthMatches = mutableListOf<DiaryEntry>()

        entries.forEach { entry ->
            val dateKey = entry.date.trim()
            val normalized = runCatching { LocalDate.parse(dateKey).toString() }.getOrNull() ?: return@forEach
            when (normalized) {
                oneYearAgoKey -> yearMatches.add(entry)
                oneMonthAgoKey -> monthMatches.add(entry)
            }
        }

        val sortedYear = yearMatches.sortedByDescending { it.createdAt }
        val sortedMonth = monthMatches.sortedByDescending { it.createdAt }

        return buildList {
            sortedYear.forEach { add(OnThisDayMemory(it, MemoryPeriod.ONE_YEAR_AGO)) }
            sortedMonth.forEach { add(OnThisDayMemory(it, MemoryPeriod.ONE_MONTH_AGO)) }
        }
    }
}
