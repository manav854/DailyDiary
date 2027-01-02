package com.cosmic.dailydiary.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangelogFormatterTest {

    @Test
    fun cleanReleaseNotes_stripsCompareLinksPrAttributionHashesAndCertFooter() {
        val raw = """
            ## What's Changed
            * **Faster sync** by @manav854 in https://github.com/manav854/DailyDiary/pull/12
            - Polished Glass UI (`c17e1c5`)

            **Full Changelog**: https://github.com/manav854/DailyDiary/compare/v1.7.0...v1.8.0

            ---
            Signed with persistent certificate SHA-256: `ECCEC13FB0872BC5EFE083A5F8B5F9E525E6BB3B7B71108FEE872A2E047C11AE`
        """.trimIndent()

        val cleaned = ChangelogFormatter.cleanReleaseNotes(raw)
        assertFalse(cleaned.contains("compare/"))
        assertFalse(cleaned.contains("Full Changelog"))
        assertFalse(cleaned.contains("pull/12"))
        assertFalse(cleaned.contains("c17e1c5"))
        assertFalse(cleaned.contains("ECCEC13F"))
        assertTrue(cleaned.contains("### Changes"))
        assertTrue(cleaned.contains("**Faster sync**"))
        assertTrue(cleaned.contains("Polished Glass UI"))
    }

    @Test
    fun cleanReleaseNotes_fallsBackWhenBlankNullOrOnlyBoilerplate() {
        assertEquals(ChangelogFormatter.DEFAULT_FALLBACK_NOTES, ChangelogFormatter.cleanReleaseNotes(null))
        assertEquals(ChangelogFormatter.DEFAULT_FALLBACK_NOTES, ChangelogFormatter.cleanReleaseNotes(""))
        assertEquals(ChangelogFormatter.DEFAULT_FALLBACK_NOTES, ChangelogFormatter.cleanReleaseNotes("   \n\t  "))
        assertEquals(
            ChangelogFormatter.DEFAULT_FALLBACK_NOTES,
            ChangelogFormatter.cleanReleaseNotes(
                "**Full Changelog**: https://github.com/manav854/DailyDiary/compare/v1.7.0...v1.8.0\nSigned with persistent certificate SHA-256: ABC"
            )
        )
    }

    @Test
    fun parseBlocks_rendersHeadingsBulletsAndParagraphsCleanly() {
        val md = """
            ## Release Highlights
            Intro paragraph here.
            ### New Features
            - **Changelog** inside update dialog
            * Post-update sheet
            • Bullet with dot
        """.trimIndent()

        val blocks = ChangelogFormatter.parseBlocks(md)
        assertEquals(6, blocks.size)
        assertEquals(ChangelogBlock.Heading("Release Highlights", 2), blocks[0])
        assertEquals(ChangelogBlock.Paragraph("Intro paragraph here."), blocks[1])
        assertEquals(ChangelogBlock.Heading("New Features", 3), blocks[2])
        assertEquals(ChangelogBlock.Bullet("**Changelog** inside update dialog"), blocks[3])
        assertEquals(ChangelogBlock.Bullet("Post-update sheet"), blocks[4])
        assertEquals(ChangelogBlock.Bullet("Bullet with dot"), blocks[5])
    }

    @Test
    fun parseBoldSpans_handlesMultipleBoldAndUnclosedMarkersSafely() {
        assertEquals(
            listOf(
                ChangelogSpan("View ", false),
                ChangelogSpan("What's New", true),
                ChangelogSpan(" and ", false),
                ChangelogSpan("APK size", true),
                ChangelogSpan(" now.", false)
            ),
            ChangelogFormatter.parseBoldSpans("View **What's New** and **APK size** now.")
        )

        assertEquals(
            listOf(ChangelogSpan("Plain text with **unclosed bold", false)),
            ChangelogFormatter.parseBoldSpans("Plain text with **unclosed bold")
        )

        assertEquals(
            listOf(ChangelogSpan("Before ", false), ChangelogSpan("after", false)),
            ChangelogFormatter.parseBoldSpans("Before ****after")
        )
    }

    @Test
    fun currentVersionNotes_parsesWithoutEmptyOutput() {
        val blocks = ChangelogFormatter.parseBlocks(ChangelogFormatter.CURRENT_VERSION_NOTES)
        assertTrue(blocks.any { it is ChangelogBlock.Heading })
        assertTrue(blocks.any { it is ChangelogBlock.Bullet })
    }
}
