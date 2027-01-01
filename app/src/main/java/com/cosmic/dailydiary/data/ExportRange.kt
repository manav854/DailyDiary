package com.cosmic.dailydiary.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface ExportDateRange {
    data object All : ExportDateRange
    data class Month(val yearMonth: YearMonth) : ExportDateRange
    data class Custom(val start: LocalDate, val end: LocalDate) : ExportDateRange
}

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    PDF("PDF Journal", "pdf", "application/pdf"),
    MARKDOWN("Markdown (.md)", "md", "text/markdown")
}

object ExportRangeHelper {
    private val monthLabelFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

    fun isValid(range: ExportDateRange): Boolean = when (range) {
        is ExportDateRange.All -> true
        is ExportDateRange.Month -> true
        is ExportDateRange.Custom -> !range.start.isAfter(range.end)
    }

    /**
     * Filters [entries] to those matching [range] inclusively, safely skipping invalid date strings.
     * Inverted custom ranges (`start > end`) return an empty list.
     */
    fun filterEntries(entries: List<DiaryEntry>, range: ExportDateRange): List<DiaryEntry> {
        if (entries.isEmpty()) return emptyList()
        return when (range) {
            is ExportDateRange.All -> entries
            is ExportDateRange.Month -> {
                val target = range.yearMonth
                entries.filter { entry ->
                    val d = parseDateOrNull(entry.date) ?: return@filter false
                    YearMonth.from(d) == target
                }
            }
            is ExportDateRange.Custom -> {
                if (range.start.isAfter(range.end)) return emptyList()
                entries.filter { entry ->
                    val d = parseDateOrNull(entry.date) ?: return@filter false
                    !d.isBefore(range.start) && !d.isAfter(range.end)
                }
            }
        }
    }

    fun describe(range: ExportDateRange): String = when (range) {
        is ExportDateRange.All -> "All Entries"
        is ExportDateRange.Month -> range.yearMonth.format(monthLabelFormatter)
        is ExportDateRange.Custom -> {
            if (range.start == range.end) {
                range.start.format(shortDateFormatter)
            } else {
                "${range.start.format(shortDateFormatter)} – ${range.end.format(shortDateFormatter)}"
            }
        }
    }

    fun suggestedFilename(
        range: ExportDateRange,
        format: ExportFormat,
        today: LocalDate = LocalDate.now()
    ): String {
        val suffix = when (range) {
            is ExportDateRange.All -> "all_$today"
            is ExportDateRange.Month -> range.yearMonth.toString()
            is ExportDateRange.Custom -> "${range.start}_to_${range.end}"
        }
        return "DailyDiary_${suffix}.${format.extension}"
    }

    private fun parseDateOrNull(raw: String): LocalDate? =
        runCatching { LocalDate.parse(raw.trim()) }.getOrNull()
}
