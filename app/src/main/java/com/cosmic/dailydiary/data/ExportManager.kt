package com.cosmic.dailydiary.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class PdfTextStyle {
    TITLE,
    SUBTITLE,
    DATE_HEADER,
    HEADING,
    BODY,
    META,
    TAG,
    FOOTER
}

/**
 * Thin drawing abstraction so [ExportManager.renderPdfReport] can be driven by Android's
 * [PdfDocument] in production and by a recording test double in pure JVM unit tests.
 */
internal interface PdfJournalRenderer {
    val pageWidth: Float
    val pageHeight: Float
    fun startPage(pageNumber: Int)
    fun finishPage()
    fun drawText(text: String, x: Float, y: Float, style: PdfTextStyle, centered: Boolean = false)
    fun drawRoundedCard(left: Float, top: Float, right: Float, bottom: Float, radius: Float, strokeOnly: Boolean = false)
    fun drawAccentBar(left: Float, top: Float, right: Float, bottom: Float, radius: Float, colorArgb: Int)
    fun drawDivider(left: Float, y: Float, right: Float)
    fun measureTextWidth(text: String, style: PdfTextStyle): Float
}

private class AndroidPdfJournalRenderer(private val pdf: PdfDocument) : PdfJournalRenderer {
    override val pageWidth: Float = 595f
    override val pageHeight: Float = 842f

    private var currentPage: PdfDocument.Page? = null

    private val paints: Map<PdfTextStyle, Paint> = mapOf(
        PdfTextStyle.TITLE to Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#181822")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        },
        PdfTextStyle.SUBTITLE to Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5C5A6B")
            textSize = 10.5f
        },
        PdfTextStyle.DATE_HEADER to Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2E2A3B")
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        },
        PdfTextStyle.HEADING to Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#181822")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        },
        PdfTextStyle.BODY to Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A2A36")
            textSize = 10.5f
        },
        PdfTextStyle.META to Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6A6878")
            textSize = 9.2f
        },
        PdfTextStyle.TAG to Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B05433")
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        },
        PdfTextStyle.FOOTER to Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8C8A9A")
            textSize = 8.5f
        }
    )

    private val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F6F4EF")
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#DED8CC")
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }
    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D8D1C4")
        strokeWidth = 0.8f
    }
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    override fun startPage(pageNumber: Int) {
        currentPage = pdf.startPage(
            PdfDocument.PageInfo.Builder(pageWidth.toInt(), pageHeight.toInt(), pageNumber).create()
        )
    }

    override fun finishPage() {
        currentPage?.let { pdf.finishPage(it) }
        currentPage = null
    }

    override fun drawText(text: String, x: Float, y: Float, style: PdfTextStyle, centered: Boolean) {
        val canvas = currentPage?.canvas ?: return
        val paint = paints.getValue(style)
        paint.textAlign = if (centered) Paint.Align.CENTER else Paint.Align.LEFT
        canvas.drawText(text, x, y, paint)
    }

    override fun drawRoundedCard(left: Float, top: Float, right: Float, bottom: Float, radius: Float, strokeOnly: Boolean) {
        val canvas = currentPage?.canvas ?: return
        val rect = RectF(left, top, right, bottom)
        if (!strokeOnly) {
            canvas.drawRoundRect(rect, radius, radius, cardFillPaint)
        }
        canvas.drawRoundRect(rect, radius, radius, borderPaint)
    }

    override fun drawAccentBar(left: Float, top: Float, right: Float, bottom: Float, radius: Float, colorArgb: Int) {
        val canvas = currentPage?.canvas ?: return
        accentPaint.color = colorArgb
        canvas.drawRoundRect(RectF(left, top, right, bottom), radius, radius, accentPaint)
    }

    override fun drawDivider(left: Float, y: Float, right: Float) {
        val canvas = currentPage?.canvas ?: return
        canvas.drawLine(left, y, right, y, dividerPaint)
    }

    override fun measureTextWidth(text: String, style: PdfTextStyle): Float =
        paints.getValue(style).measureText(text)
}

object ExportManager {

    private const val SHARED_EXPORT_DIR = "shared_exports"
    private const val SHARED_EXPORT_RETENTION_MS = 86_400_000L

    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a")
    private val displayDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")
    private val markdownDateFormatter = DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy")

    /**
     * Writes [bytes] into `cacheDir/shared_exports/[fileName]` and returns a [FileProvider] URI
     * suitable for `Intent.ACTION_SEND` with `FLAG_GRANT_READ_URI_PERMISSION`.
     */
    fun createShareableExportUri(context: Context, fileName: String, bytes: ByteArray): Uri {
        val appContext = context.applicationContext
        val dir = File(appContext.cacheDir, SHARED_EXPORT_DIR)
        if (!dir.exists() && !dir.mkdirs() && !dir.exists()) {
            throw IOException("Failed to create export cache directory")
        }
        val safeName = fileName.replace(Regex("[/\\\\:]"), "_")
        val target = File(dir, safeName)
        val tmp = File(dir, "$safeName.tmp")
        try {
            FileOutputStream(tmp).use { out ->
                out.write(bytes)
                BackupManager.syncFileOutputStreamSafely(out)
            }
            if (!tmp.renameTo(target)) {
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    throw IOException("Failed to finalize export file")
                }
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
        val cutoff = System.currentTimeMillis() - SHARED_EXPORT_RETENTION_MS
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name != target.name && file.lastModified() < cutoff) {
                file.delete()
            }
        }
        return FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            target
        )
    }

    /**
     * Generates a UTF-8 CSV (with BOM for Excel compatibility) using RFC-4180 escaping.
     */
    fun exportToCsv(
        entries: List<DiaryEntry>,
        activities: List<ActivityEntity>,
        moods: List<MoodEntity>
    ): String {
        val activityMap = activities.associateBy { it.key }
        val moodMap = moods.associateBy { it.key }
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM
        sb.append("id,date,time,mood_label,mood_level,activities,template,prompt,note,photo_count,tags\r\n")

        entries.forEach { entry ->
            val time = formatTime(entry.createdAt)
            val resolvedMoodLabel = moodMap[entry.customMoodKey]?.label
                ?: entry.mood.label
            val activityLabels = entry.activityKeys.joinToString("; ") { key ->
                activityMap[key]?.label ?: key
            }
            val tagsText = entry.effectiveTags.joinToString(" ") { "#$it" }
            val row = listOf(
                entry.id.toString(),
                entry.date,
                time,
                resolvedMoodLabel,
                entry.mood.level.toString(),
                activityLabels,
                entry.templateId,
                entry.prompt,
                entry.note,
                entry.photoPaths.size.toString(),
                tagsText
            ).joinToString(",") { escapeCsvField(it) }
            sb.append(row).append("\r\n")
        }
        return sb.toString()
    }

    /**
     * Generates a clean, readable plain Markdown (`.md`) journal export grouped by date headers.
     */
    fun exportToMarkdown(
        entries: List<DiaryEntry>,
        activities: List<ActivityEntity>,
        moods: List<MoodEntity>,
        rangeLabel: String = "All Entries",
        currentStreak: Int = 0,
        longestStreak: Int = 0,
        averageMood: Float = 0f,
        exportedDate: LocalDate = LocalDate.now()
    ): String {
        val activityMap = activities.associateBy { it.key }
        val moodMap = moods.associateBy { it.key }
        val sb = StringBuilder()

        sb.appendLine("# DailyDiary Journal Export")
        sb.appendLine()
        sb.appendLine("- **Range:** $rangeLabel")
        sb.appendLine("- **Exported:** ${exportedDate.format(displayDateFormatter)}")
        sb.appendLine("- **Entries:** ${entries.size}")
        if (entries.isNotEmpty()) {
            val avgLabel = String.format(Locale.ROOT, "%.2f / 5.0", averageMood)
            sb.appendLine("- **Current Streak:** ${currentStreak}d")
            sb.appendLine("- **Best Streak:** ${longestStreak}d")
            sb.appendLine("- **Average Mood:** $avgLabel")
        }
        sb.appendLine()
        sb.appendLine("---")
        sb.appendLine()

        if (entries.isEmpty()) {
            sb.appendLine("*No journal entries found for $rangeLabel.*")
            return sb.toString()
        }

        val grouped = entries.groupBy { it.date.trim() }
        grouped.entries.forEachIndexed { groupIdx, (dateKey, dayEntries) ->
            val formattedDate = runCatching {
                LocalDate.parse(dateKey).format(markdownDateFormatter)
            }.getOrDefault(dateKey)
            sb.appendLine("## $formattedDate")
            sb.appendLine()

            dayEntries.forEachIndexed { entryIdx, entry ->
                val resolvedMood = moodMap[entry.customMoodKey]
                val moodLabel = resolvedMood?.label ?: entry.mood.label
                val formattedTime = formatTime(entry.createdAt)
                val timePart = if (formattedTime.isNotBlank()) " · $formattedTime" else ""
                sb.appendLine("### $moodLabel (${entry.mood.level}/5)$timePart")
                sb.appendLine()

                if (entry.activityKeys.isNotEmpty()) {
                    val activityText = entry.activityKeys.joinToString(", ") { key ->
                        activityMap[key]?.let { "${it.emoji} ${it.label}" } ?: key
                    }
                    sb.appendLine("**Activities:** $activityText")
                }
                val tags = entry.effectiveTags
                if (tags.isNotEmpty()) {
                    sb.appendLine("**Tags:** ${tags.joinToString(" ") { "#$it" }}")
                }
                if (entry.activityKeys.isNotEmpty() || tags.isNotEmpty()) {
                    sb.appendLine()
                }
                if (entry.prompt.isNotBlank()) {
                    entry.prompt.trim().replace("\r\n", "\n").split("\n").forEach { line ->
                        sb.appendLine("> $line")
                    }
                    sb.appendLine()
                }
                if (entry.note.isNotBlank()) {
                    sb.appendLine(entry.note.trim().replace("\r\n", "\n").replace("\r", "\n"))
                    sb.appendLine()
                }
                if (entry.photoPaths.isNotEmpty()) {
                    val label = if (entry.photoPaths.size == 1) "1 photo attached" else "${entry.photoPaths.size} photos attached"
                    sb.appendLine("*$label*")
                    sb.appendLine()
                }
                if (entryIdx < dayEntries.lastIndex || groupIdx < grouped.size - 1) {
                    sb.appendLine("---")
                    sb.appendLine()
                }
            }
        }
        return sb.toString().trimEnd() + "\n"
    }

    internal fun escapeCsvField(raw: String): String {
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n")
        // Neutralize spreadsheet formula triggers (=, +, @, tab) without altering '- ' bullet notes
        val safe = if (normalized.isNotEmpty() && normalized[0] in charArrayOf('=', '+', '@', '\t')) {
            "'$normalized"
        } else {
            normalized
        }
        val needsQuote = safe.contains(',') ||
            safe.contains('"') ||
            safe.contains('\n') ||
            safe.startsWith(' ') ||
            safe.endsWith(' ')
        val escaped = safe.replace("\"", "\"\"")
        return if (needsQuote) "\"$escaped\"" else escaped
    }

    /**
     * Generates a clean, styled multi-page A4 PDF journal report with date headers,
     * mood stripes, activities, `#tags`, prompts, reflections, and safe pagination.
     */
    fun writePdfReport(
        outputStream: OutputStream,
        entries: List<DiaryEntry>,
        activities: List<ActivityEntity>,
        moods: List<MoodEntity>,
        currentStreak: Int,
        longestStreak: Int,
        averageMood: Float,
        rangeLabel: String = "All Entries",
        exportedDate: LocalDate = LocalDate.now()
    ) {
        val pdf = PdfDocument()
        try {
            renderPdfReport(
                renderer = AndroidPdfJournalRenderer(pdf),
                entries = entries,
                activities = activities,
                moods = moods,
                currentStreak = currentStreak,
                longestStreak = longestStreak,
                averageMood = averageMood,
                rangeLabel = rangeLabel,
                exportedDate = exportedDate
            )
            pdf.writeTo(outputStream)
            outputStream.flush()
        } finally {
            pdf.close()
        }
    }

    /**
     * Core PDF pagination and layout engine shared between production [PdfDocument] rendering
     * and pure-JVM unit tests. Returns the total number of pages produced.
     */
    internal fun renderPdfReport(
        renderer: PdfJournalRenderer,
        entries: List<DiaryEntry>,
        activities: List<ActivityEntity>,
        moods: List<MoodEntity>,
        currentStreak: Int,
        longestStreak: Int,
        averageMood: Float,
        rangeLabel: String = "All Entries",
        exportedDate: LocalDate = LocalDate.now()
    ): Int {
        val activityMap = activities.associateBy { it.key }
        val moodMap = moods.associateBy { it.key }

        val pageWidth = renderer.pageWidth
        val pageHeight = renderer.pageHeight
        val margin = 40f
        val contentWidth = pageWidth - margin * 2f
        val pageBottom = pageHeight - 48f

        var pageNumber = 1
        renderer.startPage(pageNumber)
        var y = margin

        fun drawFooter() {
            renderer.drawText(
                "DailyDiary Journal Export · $rangeLabel · Page $pageNumber",
                pageWidth / 2f,
                pageHeight - 22f,
                PdfTextStyle.FOOTER,
                centered = true
            )
        }

        fun startNewPage() {
            drawFooter()
            renderer.finishPage()
            pageNumber++
            renderer.startPage(pageNumber)
            y = margin
        }

        // Cover header on page 1
        renderer.drawText("DailyDiary Journal Report", margin, y + 18f, PdfTextStyle.TITLE)
        y += 28f
        renderer.drawText(
            "$rangeLabel  ·  Exported on ${exportedDate.format(displayDateFormatter)}",
            margin,
            y + 10f,
            PdfTextStyle.SUBTITLE
        )
        y += 26f

        // Summary box
        renderer.drawRoundedCard(margin, y, margin + contentWidth, y + 54f, 10f)
        val avgLabel = if (entries.isEmpty()) "—" else String.format(Locale.ROOT, "%.2f / 5.0", averageMood)
        val colW = contentWidth / 4f
        val stats = listOf(
            "ENTRIES" to entries.size.toString(),
            "CURRENT STREAK" to "${currentStreak}d",
            "BEST STREAK" to "${longestStreak}d",
            "AVG MOOD" to avgLabel
        )
        stats.forEachIndexed { idx, (label, value) ->
            val cx = margin + colW * idx + 14f
            renderer.drawText(label, cx, y + 20f, PdfTextStyle.META)
            renderer.drawText(value, cx, y + 40f, PdfTextStyle.HEADING)
        }
        y += 74f

        if (entries.isEmpty()) {
            renderer.drawText("No journal entries found for $rangeLabel.", margin, y + 16f, PdfTextStyle.BODY)
        } else {
            val grouped = entries.groupBy { it.date.trim() }
            grouped.forEach { (dateKey, dayEntries) ->
                val dateHeader = runCatching {
                    LocalDate.parse(dateKey).format(markdownDateFormatter)
                }.getOrDefault(dateKey)
                val headerText = if (dayEntries.size > 1) {
                    "$dateHeader  ·  ${dayEntries.size} entries"
                } else {
                    dateHeader
                }

                // Keep date header together with at least the start of the first entry card
                if (y + 94f > pageBottom && y > margin + 20f) {
                    startNewPage()
                }

                renderer.drawText(headerText, margin, y + 12f, PdfTextStyle.DATE_HEADER)
                y += 18f
                renderer.drawDivider(margin, y, margin + contentWidth)
                y += 10f

                dayEntries.forEach { entry ->
                    val resolvedMood = moodMap[entry.customMoodKey]
                    val moodLabel = resolvedMood?.label ?: entry.mood.label
                    val moodColorArgb = resolvedMood?.colorHex?.toInt()
                        ?: packArgb(
                            255,
                            (entry.mood.color.red * 255).toInt(),
                            (entry.mood.color.green * 255).toInt(),
                            (entry.mood.color.blue * 255).toInt()
                        )
                    val formattedTime = formatTime(entry.createdAt)
                    val activityText = entry.activityKeys.joinToString(" · ") { key ->
                        activityMap[key]?.let { "${it.emoji} ${it.label}" } ?: key
                    }
                    val tagsText = entry.effectiveTags.joinToString(" ") { "#$it" }
                    val textMaxWidth = contentWidth - 30f

                    val activityLines = if (activityText.isNotBlank()) {
                        wrapText(activityText, textMaxWidth) { renderer.measureTextWidth(it, PdfTextStyle.META) }
                    } else emptyList()
                    val tagsLines = if (tagsText.isNotBlank()) {
                        wrapText(tagsText, textMaxWidth) { renderer.measureTextWidth(it, PdfTextStyle.TAG) }
                    } else emptyList()
                    val promptLines = if (entry.prompt.isNotBlank()) {
                        wrapText(entry.prompt, textMaxWidth) { renderer.measureTextWidth(it, PdfTextStyle.META) }
                    } else emptyList()
                    val noteLines = if (entry.note.isNotBlank()) {
                        wrapText(entry.note, textMaxWidth) { renderer.measureTextWidth(it, PdfTextStyle.BODY) }
                    } else emptyList()

                    var estimatedHeight = 32f
                    if (activityLines.isNotEmpty()) estimatedHeight += activityLines.size * 12f + 4f
                    if (tagsLines.isNotEmpty()) estimatedHeight += tagsLines.size * 12f + 4f
                    if (promptLines.isNotEmpty()) estimatedHeight += promptLines.size * 12f + 4f
                    if (noteLines.isNotEmpty()) estimatedHeight += noteLines.size * 14f + 6f
                    if (entry.photoPaths.isNotEmpty()) estimatedHeight += 15f
                    estimatedHeight += 10f

                    if (y + estimatedHeight > pageBottom && y > margin + 20f) {
                        startNewPage()
                    }

                    val cardStartY = y
                    val tx = margin + 18f
                    var cy = y + 20f

                    val titleText = if (formattedTime.isNotBlank()) {
                        "$moodLabel (${entry.mood.level}/5)  ·  $formattedTime"
                    } else {
                        "$moodLabel (${entry.mood.level}/5)"
                    }

                    // Draw card background up front only if it fits cleanly on a single page
                    val singlePageCard = cardStartY + estimatedHeight <= pageBottom
                    if (singlePageCard) {
                        renderer.drawRoundedCard(margin, cardStartY, margin + contentWidth, cardStartY + estimatedHeight, 8f)
                        renderer.drawAccentBar(margin + 6f, cardStartY + 8f, margin + 10f, cardStartY + estimatedHeight - 8f, 2f, moodColorArgb)
                    } else {
                        val firstSliceBottom = pageBottom - 2f
                        renderer.drawRoundedCard(margin, cardStartY, margin + contentWidth, firstSliceBottom, 8f)
                        renderer.drawAccentBar(margin + 6f, cardStartY + 8f, margin + 10f, firstSliceBottom - 8f, 2f, moodColorArgb)
                    }

                    renderer.drawText(titleText, tx, cy, PdfTextStyle.HEADING)
                    cy += 16f

                    fun ensureLineSpace(lineHeight: Float) {
                        if (cy + lineHeight > pageBottom - 6f) {
                            startNewPage()
                            cy = margin + 16f
                            if (!singlePageCard) {
                                renderer.drawRoundedCard(margin, margin, margin + contentWidth, pageBottom - 2f, 8f)
                                renderer.drawAccentBar(margin + 6f, margin + 8f, margin + 10f, pageBottom - 10f, 2f, moodColorArgb)
                            }
                        }
                    }

                    if (activityLines.isNotEmpty()) {
                        activityLines.forEach { line ->
                            ensureLineSpace(12f)
                            renderer.drawText(line, tx, cy, PdfTextStyle.META)
                            cy += 12f
                        }
                        cy += 4f
                    }
                    if (tagsLines.isNotEmpty()) {
                        tagsLines.forEach { line ->
                            ensureLineSpace(12f)
                            renderer.drawText(line, tx, cy, PdfTextStyle.TAG)
                            cy += 12f
                        }
                        cy += 4f
                    }
                    if (promptLines.isNotEmpty()) {
                        promptLines.forEach { line ->
                            ensureLineSpace(12f)
                            renderer.drawText(line, tx, cy, PdfTextStyle.META)
                            cy += 12f
                        }
                        cy += 4f
                    }
                    if (noteLines.isNotEmpty()) {
                        noteLines.forEach { line ->
                            ensureLineSpace(14f)
                            renderer.drawText(line, tx, cy, PdfTextStyle.BODY)
                            cy += 14f
                        }
                    }
                    if (entry.photoPaths.isNotEmpty()) {
                        ensureLineSpace(14f)
                        val label = if (entry.photoPaths.size == 1) "1 photo attached" else "${entry.photoPaths.size} photos attached"
                        renderer.drawText(label, tx, cy + 3f, PdfTextStyle.META)
                        cy += 14f
                    }

                    y = if (singlePageCard) {
                        cardStartY + estimatedHeight + 12f
                    } else {
                        (cy + 14f).coerceAtMost(pageBottom)
                    }
                }
                y += 6f
            }
        }

        drawFooter()
        renderer.finishPage()
        return pageNumber
    }

    private fun packArgb(a: Int, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    private fun wrapText(text: String, maxWidth: Float, measure: (String) -> Float): List<String> {
        val result = mutableListOf<String>()
        text.replace("\r\n", "\n").replace("\r", "\n").split("\n").forEach { paragraph ->
            if (paragraph.isBlank()) {
                result.add("")
                return@forEach
            }
            val words = paragraph.split(Regex("\\s+"))
            var line = ""
            words.forEach { word ->
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (measure(candidate) <= maxWidth) {
                    line = candidate
                } else {
                    if (line.isNotEmpty()) result.add(line)
                    line = if (measure(word) <= maxWidth) {
                        word
                    } else {
                        // Break extra-long token so it never clips off the page
                        var chunk = ""
                        word.forEach { ch ->
                            if (measure(chunk + ch) <= maxWidth) {
                                chunk += ch
                            } else {
                                if (chunk.isNotEmpty()) result.add(chunk)
                                chunk = ch.toString()
                            }
                        }
                        chunk
                    }
                }
            }
            if (line.isNotEmpty()) result.add(line)
        }
        return result
    }

    private fun formatTime(epochMillis: Long): String {
        if (epochMillis <= 0L) return ""
        return runCatching {
            Instant.ofEpochMilli(epochMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalTime()
                .format(timeFormatter)
        }.getOrDefault("")
    }
}
