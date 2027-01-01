package com.cosmic.dailydiary.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportManagerTest {

    @Test
    fun escapeCsvField_quotesSpecialCharsEscapesQuotesAndNeutralizesFormulas() {
        assertEquals("plain", ExportManager.escapeCsvField("plain"))
        assertEquals("\"hello, world\"", ExportManager.escapeCsvField("hello, world"))
        assertEquals("\"say \"\"hi\"\"\"", ExportManager.escapeCsvField("say \"hi\""))
        assertEquals("\"line1\nline2\"", ExportManager.escapeCsvField("line1\nline2"))
        assertEquals("\" padded\"", ExportManager.escapeCsvField(" padded"))
        assertEquals("'=SUM(A1:A2)", ExportManager.escapeCsvField("=SUM(A1:A2)"))
        assertEquals("'+cmd", ExportManager.escapeCsvField("+cmd"))
        assertEquals("'@HYPERLINK", ExportManager.escapeCsvField("@HYPERLINK"))
        assertEquals("'\ttab", ExportManager.escapeCsvField("\ttab"))
        // Diary bullet notes starting with '-' are preserved untouched
        assertEquals("- Morning walk", ExportManager.escapeCsvField("- Morning walk"))
    }

    @Test
    fun exportToCsv_includesBomHeadersResolvedMoodActivitiesAndPhotoCount() {
        val activities = listOf(
            ActivityEntity(key = "RUN", label = "Morning Run", emoji = "🏃", category = ActivityCategory.HEALTH.name),
            ActivityEntity(key = "TEA", label = "Matcha Tea", emoji = "🍵", category = ActivityCategory.HOBBIES.name)
        )
        val moods = listOf(
            MoodEntity(
                key = "MOOD_FLOW",
                level = 5,
                label = "In Flow",
                iconKey = "awesome",
                colorHex = 0xFFFF8C42L,
                secondaryColorHex = 0xFFFFD166L
            )
        )
        val entries = listOf(
            DiaryEntry(
                id = 7L,
                date = "2026-12-30",
                moodLevel = 5,
                activitiesCsv = "RUN,TEA,UNKNOWN",
                prompt = "What sparked curiosity?",
                note = "Felt \"great\", saw birds\nand stretched.",
                createdAt = 1_767_090_000_000L,
                photoPathsCsv = "p1.jpg,p2.jpg",
                customMoodKey = "MOOD_FLOW",
                templateId = WritingTemplate.GRATITUDE.name,
                tagsCsv = "morning,wins"
            )
        )

        val csv = ExportManager.exportToCsv(entries, activities, moods)
        assertTrue(csv.startsWith("\uFEFF"))
        val lines = csv.removePrefix("\uFEFF").split("\r\n")
        assertEquals(
            "id,date,time,mood_label,mood_level,activities,template,prompt,note,photo_count,tags",
            lines[0]
        )
        assertTrue(lines[1].startsWith("7,2026-12-30,"))
        assertTrue(lines[1].contains(",In Flow,5,Morning Run; Matcha Tea; UNKNOWN,GRATITUDE,What sparked curiosity?,"))
        assertTrue(lines[1].contains("\"Felt \"\"great\"\", saw birds\nand stretched.\""))
        assertTrue(lines[1].endsWith(",2,#morning #wins"))
        assertFalse(lines[1].contains("p1.jpg"))
    }

    @Test
    fun exportToCsv_emptyEntries_outputsBomAndHeaderOnly() {
        val csv = ExportManager.exportToCsv(emptyList(), emptyList(), emptyList())
        assertEquals(
            "\uFEFFid,date,time,mood_label,mood_level,activities,template,prompt,note,photo_count,tags\r\n",
            csv
        )
    }

    @Test
    fun exportToMarkdown_formatsHeaderStatsDateGroupsMoodActivitiesTagsPromptNoteAndPhotos() {
        val activities = listOf(
            ActivityEntity(key = "RUN", label = "Morning Run", emoji = "🏃", category = ActivityCategory.HEALTH.name)
        )
        val moods = listOf(
            MoodEntity("MOOD_FLOW", 5, "In Flow", "awesome", 0xFFFF8C42L, 0xFFFFD166L)
        )
        val entries = listOf(
            DiaryEntry(
                id = 1,
                date = "2027-01-01",
                moodLevel = 5,
                activitiesCsv = "RUN",
                prompt = "New year spark?",
                note = "Started the year with a crisp run #goals",
                createdAt = 1_767_260_000_000L,
                photoPathsCsv = "sunrise.jpg",
                customMoodKey = "MOOD_FLOW",
                tagsCsv = "goals,gratitude"
            ),
            DiaryEntry(
                id = 2,
                date = "2027-01-01",
                moodLevel = 4,
                activitiesCsv = "",
                prompt = "",
                note = "Quiet afternoon tea.",
                createdAt = 1_767_270_000_000L,
                tagsCsv = "calm"
            )
        )

        val md = ExportManager.exportToMarkdown(
            entries = entries,
            activities = activities,
            moods = moods,
            rangeLabel = "January 2027",
            currentStreak = 4,
            longestStreak = 12,
            averageMood = 4.5f,
            exportedDate = java.time.LocalDate.of(2027, 1, 2)
        )

        assertTrue(md.contains("# DailyDiary Journal Export"))
        assertTrue(md.contains("- **Range:** January 2027"))
        assertTrue(md.contains("- **Entries:** 2"))
        assertTrue(md.contains("- **Average Mood:** 4.50 / 5.0"))
        assertTrue(md.contains("## Friday, Jan 1, 2027"))
        assertTrue(md.contains("### In Flow (5/5)"))
        assertTrue(md.contains("**Activities:** 🏃 Morning Run"))
        assertTrue(md.contains("**Tags:** #goals #gratitude"))
        assertTrue(md.contains("> New year spark?"))
        assertTrue(md.contains("Started the year with a crisp run #goals"))
        assertTrue(md.contains("*1 photo attached*"))
        assertTrue(md.contains("### Good (4/5)"))
        assertTrue(md.contains("**Tags:** #calm"))
        assertTrue(md.contains("---"))
    }

    @Test
    fun exportToMarkdown_emptyEntries_outputsClearEmptyMessage() {
        val md = ExportManager.exportToMarkdown(
            entries = emptyList(),
            activities = emptyList(),
            moods = emptyList(),
            rangeLabel = "February 2026",
            exportedDate = java.time.LocalDate.of(2027, 1, 1)
        )
        assertTrue(md.contains("- **Entries:** 0"))
        assertTrue(md.contains("*No journal entries found for February 2026.*"))
    }

    @Test
    fun renderPdfReport_drawsDateHeadersMoodTagsNotesAndPaginatesAcrossMultiplePages() {
        val recorder = RecordingPdfRenderer()
        val entries = (1..14).map { idx ->
            val day = ((idx - 1) / 2) + 1
            DiaryEntry(
                id = idx.toLong(),
                date = String.format(java.util.Locale.ROOT, "2027-01-%02d", day),
                moodLevel = if (idx % 2 == 0) 5 else 4,
                activitiesCsv = "WORK",
                prompt = "Daily reflection prompt #$idx",
                note = "Long reflection line for entry $idx " + "stardust ".repeat(18),
                createdAt = 1_767_260_000_000L + idx * 1000L,
                tagsCsv = if (idx == 1) "gratitude,focus" else "daily"
            )
        }

        val pageCount = ExportManager.renderPdfReport(
            renderer = recorder,
            entries = entries,
            activities = listOf(ActivityEntity("WORK", "Work", "💼", ActivityCategory.WORK.name)),
            moods = emptyList(),
            currentStreak = 7,
            longestStreak = 14,
            averageMood = 4.5f,
            rangeLabel = "January 2027",
            exportedDate = java.time.LocalDate.of(2027, 1, 10)
        )

        assertTrue("Expected multi-page PDF for 14 long entries, got $pageCount", pageCount >= 2)
        assertEquals(pageCount, recorder.pagesStarted)
        assertEquals(pageCount, recorder.pagesFinished)

        val drawnTexts = recorder.texts.map { it.text }
        assertTrue(drawnTexts.any { it.contains("DailyDiary Journal Report") })
        assertTrue(drawnTexts.any { it.contains("January 2027") })
        assertTrue(drawnTexts.any { it.contains("Friday, Jan 1, 2027") })
        assertTrue(drawnTexts.any { it.contains("2 entries") })
        assertTrue(drawnTexts.any { it.contains("#gratitude #focus") })
        assertTrue(drawnTexts.any { it.contains("Good (4/5)") })
        assertTrue(drawnTexts.any { it.contains("Rad (5/5)") })
        assertTrue(drawnTexts.any { it.contains("Page 1") })
        assertTrue(drawnTexts.any { it.contains("Page $pageCount") })
        assertTrue("Expected card borders to be drawn", recorder.cardsDrawn >= entries.size)
        assertTrue("Expected date dividers to be drawn", recorder.dividersDrawn >= 1)
    }

    private data class DrawnText(val text: String, val x: Float, val y: Float, val style: PdfTextStyle)

    private class RecordingPdfRenderer : PdfJournalRenderer {
        override val pageWidth: Float = 595f
        override val pageHeight: Float = 842f
        var pagesStarted = 0
        var pagesFinished = 0
        var cardsDrawn = 0
        var dividersDrawn = 0
        val texts = mutableListOf<DrawnText>()

        override fun startPage(pageNumber: Int) { pagesStarted++ }
        override fun finishPage() { pagesFinished++ }
        override fun drawText(text: String, x: Float, y: Float, style: PdfTextStyle, centered: Boolean) {
            texts.add(DrawnText(text, x, y, style))
        }
        override fun drawRoundedCard(left: Float, top: Float, right: Float, bottom: Float, radius: Float, strokeOnly: Boolean) {
            cardsDrawn++
        }
        override fun drawAccentBar(left: Float, top: Float, right: Float, bottom: Float, radius: Float, colorArgb: Int) {}
        override fun drawDivider(left: Float, y: Float, right: Float) { dividersDrawn++ }
        override fun measureTextWidth(text: String, style: PdfTextStyle): Float = text.length * 5.6f
    }
}
