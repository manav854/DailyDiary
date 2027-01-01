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
}
