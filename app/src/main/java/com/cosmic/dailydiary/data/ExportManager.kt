package com.cosmic.dailydiary.data

import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ExportManager {

    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a")
    private val displayDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")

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
     * Generates a clean, styled multi-page A4 PDF journal report using Android's PdfDocument.
     */
    fun writePdfReport(
        outputStream: OutputStream,
        entries: List<DiaryEntry>,
        activities: List<ActivityEntity>,
        moods: List<MoodEntity>,
        currentStreak: Int,
        longestStreak: Int,
        averageMood: Float
    ) {
        val activityMap = activities.associateBy { it.key }
        val moodMap = moods.associateBy { it.key }

        val pageWidth = 595 // A4 width at 72 dpi
        val pageHeight = 842 // A4 height at 72 dpi
        val margin = 40f
        val contentWidth = pageWidth - margin * 2f

        val pdf = PdfDocument()
        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = margin

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#181822")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5C5A6B")
            textSize = 11f
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#181822")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A2A36")
            textSize = 10.5f
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6A6878")
            textSize = 9.5f
        }
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F3EE")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DED8CC")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        fun drawFooter() {
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8C8A9A")
                textSize = 8.5f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(
                "DailyDiary Journal Export · Page $pageNumber",
                pageWidth / 2f,
                pageHeight - 20f,
                footerPaint
            )
        }

        fun startNewPage() {
            drawFooter()
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = margin
        }

        // Cover header on page 1
        canvas.drawText("DailyDiary Journal Report", margin, y + 18f, titlePaint)
        y += 28f
        canvas.drawText(
            "Exported on ${LocalDate.now().format(displayDateFormatter)}",
            margin,
            y + 10f,
            subtitlePaint
        )
        y += 26f

        // Summary box
        val summaryRect = RectF(margin, y, margin + contentWidth, y + 54f)
        canvas.drawRoundRect(summaryRect, 10f, 10f, cardFillPaint)
        canvas.drawRoundRect(summaryRect, 10f, 10f, borderPaint)

        val avgLabel = if (entries.isEmpty()) "—" else String.format(Locale.getDefault(), "%.2f / 5.0", averageMood)
        val colW = contentWidth / 4f
        val stats = listOf(
            "ENTRIES" to entries.size.toString(),
            "CURRENT STREAK" to "${currentStreak}d",
            "BEST STREAK" to "${longestStreak}d",
            "AVG MOOD" to avgLabel
        )
        stats.forEachIndexed { idx, (label, value) ->
            val cx = margin + colW * idx + 14f
            canvas.drawText(label, cx, y + 20f, metaPaint)
            canvas.drawText(value, cx, y + 40f, headingPaint)
        }
        y += 72f

        if (entries.isEmpty()) {
            canvas.drawText("No journal entries recorded yet.", margin, y + 16f, bodyPaint)
        } else {
            entries.forEach { entry ->
                val resolvedMood = moodMap[entry.customMoodKey]
                val moodLabel = resolvedMood?.label ?: entry.mood.label
                val moodColorInt = resolvedMood?.colorHex?.toInt()
                    ?: android.graphics.Color.rgb(
                        (entry.mood.color.red * 255).toInt(),
                        (entry.mood.color.green * 255).toInt(),
                        (entry.mood.color.blue * 255).toInt()
                    )
                val formattedDate = runCatching {
                    LocalDate.parse(entry.date).format(displayDateFormatter)
                }.getOrDefault(entry.date)
                val formattedTime = formatTime(entry.createdAt)
                val activityText = entry.activityKeys.joinToString(" · ") { key ->
                    activityMap[key]?.let { "${it.emoji} ${it.label}" } ?: key
                }

                val promptLines = if (entry.prompt.isNotBlank()) {
                    wrapText(entry.prompt, metaPaint, contentWidth - 28f)
                } else emptyList()
                val noteLines = if (entry.note.isNotBlank()) {
                    wrapText(entry.note, bodyPaint, contentWidth - 28f)
                } else emptyList()

                var cardHeight = 36f
                if (activityText.isNotBlank()) cardHeight += 16f
                if (promptLines.isNotEmpty()) cardHeight += promptLines.size * 12f + 6f
                if (noteLines.isNotEmpty()) cardHeight += noteLines.size * 14f + 6f
                if (entry.photoPaths.isNotEmpty()) cardHeight += 14f
                cardHeight += 10f

                // Ensure card fits on current page; if huge note exceeds a page, split safely
                if (y + cardHeight > pageHeight - 46f && y > margin + 20f) {
                    startNewPage()
                }

                val drawHeight = cardHeight.coerceAtMost(pageHeight - margin - 46f)
                val cardRect = RectF(margin, y, margin + contentWidth, y + drawHeight)
                canvas.drawRoundRect(cardRect, 8f, 8f, cardFillPaint)
                canvas.drawRoundRect(cardRect, 8f, 8f, borderPaint)

                // Mood color stripe
                accentPaint.color = moodColorInt
                canvas.drawRoundRect(
                    RectF(margin + 6f, y + 8f, margin + 10f, y + (drawHeight - 8f).coerceAtLeast(18f)),
                    2f,
                    2f,
                    accentPaint
                )

                var cy = y + 20f
                val tx = margin + 18f
                canvas.drawText(
                    "$moodLabel (${entry.mood.level}/5)  ·  $formattedDate at $formattedTime",
                    tx,
                    cy,
                    headingPaint
                )
                cy += 16f

                if (activityText.isNotBlank()) {
                    val actLines = wrapText(activityText, metaPaint, contentWidth - 28f)
                    canvas.drawText(actLines.firstOrNull().orEmpty(), tx, cy, metaPaint)
                    cy += 14f
                }

                if (promptLines.isNotEmpty()) {
                    promptLines.forEach { line ->
                        if (cy < pageHeight - 54f) {
                            canvas.drawText(line, tx, cy, metaPaint)
                            cy += 12f
                        }
                    }
                    cy += 4f
                }

                if (noteLines.isNotEmpty()) {
                    noteLines.forEach { line ->
                        if (cy > pageHeight - 54f) {
                            startNewPage()
                            cy = y + 16f
                        }
                        canvas.drawText(line, tx, cy, bodyPaint)
                        cy += 14f
                    }
                }

                if (entry.photoPaths.isNotEmpty() && cy < pageHeight - 50f) {
                    val label = if (entry.photoPaths.size == 1) "1 photo attached" else "${entry.photoPaths.size} photos attached"
                    canvas.drawText("📎 $label", tx, cy + 4f, metaPaint)
                }

                y += drawHeight + 12f
            }
        }

        drawFooter()
        pdf.finishPage(page)

        try {
            pdf.writeTo(outputStream)
            outputStream.flush()
        } finally {
            pdf.close()
        }
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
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
                if (paint.measureText(candidate) <= maxWidth) {
                    line = candidate
                } else {
                    if (line.isNotEmpty()) result.add(line)
                    line = if (paint.measureText(word) <= maxWidth) {
                        word
                    } else {
                        // Break extra-long token so it never clips off the page
                        var chunk = ""
                        word.forEach { ch ->
                            if (paint.measureText(chunk + ch) <= maxWidth) {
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
        return runCatching {
            Instant.ofEpochMilli(epochMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalTime()
                .format(timeFormatter)
        }.getOrDefault("")
    }
}
