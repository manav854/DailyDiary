package com.cosmic.dailydiary.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TagUtilsTest {

    @Test
    fun normalizeTag_stripsHashLowercasesAndRejectsBlank() {
        assertEquals("gratitude", TagUtils.normalizeTag("  #Gratitude  "))
        assertEquals("deep-work", TagUtils.normalizeTag("Deep Work"))
        assertEquals("2027_goals", TagUtils.normalizeTag("##2027_Goals!"))
        assertEquals(24, TagUtils.normalizeTag("a".repeat(40))!!.length)
        assertNull(TagUtils.normalizeTag(""))
        assertNull(TagUtils.normalizeTag("###"))
        assertNull(TagUtils.normalizeTag("   !@# "))
    }

    @Test
    fun extractHashtagsFromText_parsesValidTagsAndIgnoresUrlsHeadingsAndEntities() {
        val note = """
            ## Daily Heading
            Visited https://example.com/page#section today!
            Ref &#123; should be ignored.
            Loved #Travel, (#family), and #Mindful-Living! Also #travel again.
        """.trimIndent()

        val extracted = TagUtils.extractHashtagsFromText(note)
        assertEquals(listOf("travel", "family", "mindful-living"), extracted)
    }

    @Test
    fun mergeAndFormatTagsCsv_deduplicatesAndPreservesOrder() {
        val merged = TagUtils.mergeTags(
            explicitTags = listOf("#Gratitude", "wins", "WINS"),
            noteText = "Great talk with #family and #wins!"
        )
        assertEquals(listOf("gratitude", "wins", "family"), merged)
        assertEquals("gratitude,wins,family", TagUtils.formatTagsCsv(merged))
        assertEquals(listOf("gratitude", "wins", "family"), TagUtils.parseTagsCsv("Gratitude, , #wins, family"))
        assertTrue(TagUtils.parseTagsCsv("   ").isEmpty())
    }

    @Test
    fun collectTagCounts_mergesStoredAndLegacyInlineTagsSortedByFrequency() {
        val entries = listOf(
            DiaryEntry(date = "2026-12-30", moodLevel = 5, activitiesCsv = "", prompt = "", note = "Saw #sunset", tagsCsv = "travel,sunset"),
            DiaryEntry(date = "2026-12-29", moodLevel = 4, activitiesCsv = "", prompt = "", note = "Fun #travel #coffee", tagsCsv = ""),
            DiaryEntry(date = "2026-12-28", moodLevel = 3, activitiesCsv = "", prompt = "", note = "Alpha", tagsCsv = "alpha")
        )

        val counts = TagUtils.collectTagCounts(entries)
        assertEquals(
            listOf("travel" to 2, "alpha" to 1, "coffee" to 1, "sunset" to 1),
            counts
        )
    }
}
