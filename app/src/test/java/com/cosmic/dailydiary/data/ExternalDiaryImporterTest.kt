package com.cosmic.dailydiary.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneId
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ExternalDiaryImporterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val utc = ZoneId.of("UTC")

    private fun buildZipBytes(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            entries.forEach { (name, bytes) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
            zos.finish()
        }
        return baos.toByteArray()
    }

    @Test
    fun daylioCsv_handlesBomMultilineQuotesPipeActivitiesAndMoodMapping() {
        val csv = "\uFEFFfull_date,date,weekday,time,mood,activities,note_title,note\r\n" +
            "2026-12-28,Dec 28,Monday,08:30,rad,work | exercise | read books,Morning win,\"Line 1\r\nSaid \"\"hello\"\", cosmos!\"\r\n" +
            "2026-12-29,Dec 29,Tuesday,9:15 PM,great,family | sleep,Evening,Felt calm\r\n" +
            "2026-12-30,Dec 30,Wednesday,12:00,meh,gaming,,Just drifting\r\n" +
            "2026-12-31,Dec 31,Thursday,18:45,bad,work,,Long debug day\r\n" +
            "2027-01-01,Jan 1,Friday,23:10,awful,stress,,\"Terrible\nsleep\"\r\n" +
            "2027-01-02,Jan 2,Saturday,10:00,mystery_mood,walk,,Fallback mood\r\n"

        val (source, records) = ExternalDiaryImporter.parseTextContent(csv, "daylio_export.csv", zoneId = utc)
        assertEquals(ExternalImportSource.DAYLIO, source)
        assertEquals(6, records.size)

        val r0 = records[0]
        assertEquals("2026-12-28", r0.date)
        assertEquals(5, r0.moodLevel)
        assertEquals(listOf("work", "exercise", "read-books"), r0.tags)
        assertEquals("Morning win", r0.title)
        assertEquals("Line 1\nSaid \"hello\", cosmos!", r0.body)
        val e0 = r0.toDiaryEntry()
        assertEquals("Morning win\n\nLine 1\nSaid \"hello\", cosmos!", e0.note)
        assertEquals("work,exercise,read-books", e0.tagsCsv)

        assertEquals(5, records[1].moodLevel)
        assertEquals(3, records[2].moodLevel)
        assertEquals(2, records[3].moodLevel)
        assertEquals(1, records[4].moodLevel)
        assertEquals("Terrible\nsleep", records[4].body)
        assertEquals(3, records[5].moodLevel) // clean fallback
    }

    @Test
    fun dayOneJsonAndZip_parsesEntriesStripsMomentLinksDedupsAndCapsMedia() {
        val json = """
            {
              "metadata": { "version": "1.0" },
              "entries": [
                {
                  "uuid": "ABC123",
                  "creationDate": "2026-12-30T14:30:00Z",
                  "timeZone": "UTC",
                  "text": "Sunset walk![](dayone-moment://P1)\n![](dayone-moment://P2)\n![](dayone-moment://P3)\n![](dayone-moment://P4)\nLoved it!",
                  "tags": ["Nature", "Walks"],
                  "photos": [
                    { "identifier": "P1", "md5": "md5p1", "type": "jpeg" },
                    { "identifier": "P2", "md5": "md5p2", "type": "png" },
                    { "identifier": "P3", "md5": "md5p3", "type": "jpg" },
                    { "identifier": "P4", "md5": "md5p4", "type": "jpg" }
                  ],
                  "audios": [
                    { "identifier": "A1", "md5": "md5a1", "duration": 14.5, "type": "m4a" }
                  ]
                }
              ]
            }
        """.trimIndent()

        // Both P1 (via md5p1) and P1 (via identifier) shouldn't double-attach the same file
        val zipBytes = buildZipBytes(
            mapOf(
                "Journal.json" to json.toByteArray(Charsets.UTF_8),
                "photos/md5p1.jpeg" to byteArrayOf(1, 2, 3),
                "photos/md5p2.png" to byteArrayOf(4, 5, 6),
                "photos/md5p3.jpg" to byteArrayOf(7, 8, 9),
                "photos/md5p4.jpg" to byteArrayOf(10, 11, 12),
                "audios/md5a1.m4a" to byteArrayOf(13, 14, 15)
            )
        )

        val root = tempFolder.newFolder("dayone_stage")
        val staged = ExternalDiaryImporter.stageFromStreamInto(
            stagingRoot = root,
            inputStream = ByteArrayInputStream(zipBytes),
            fileName = "dayone_export.zip",
            zoneId = utc
        )
        try {
            assertEquals(ExternalImportSource.DAY_ONE, staged.preview.detectedSource)
            assertEquals(1, staged.preview.entryCount)
            assertEquals(3, staged.preview.photoCount) // capped at 3 per entry
            assertEquals(1, staged.preview.audioCount)

            val rec = staged.preview.records.single()
            assertEquals("2026-12-30", rec.date)
            assertEquals(listOf("nature", "walks"), rec.tags)
            assertFalse(rec.body.contains("dayone-moment://"))
            assertTrue(rec.body.contains("Sunset walk"))
            assertTrue(rec.body.contains("Loved it!"))
            assertEquals(3, rec.photoRefs.size)
            assertEquals(14_500L, rec.audioDurationMs)
            assertNotNull(rec.audioRef)
        } finally {
            staged.close()
        }
        assertFalse(root.exists())
    }

    @Test
    fun journeyZip_parsesMultipleEntryJsonsMoodSentimentAndLinkedPhotos() {
        val entry1 = """
            {
              "date_journal": 1767096000000,
              "timezone": "UTC",
              "text": "<p>First <b>Journey</b> note</p><p>Second paragraph</p>",
              "type": "html",
              "tags": ["travel", "coffee"],
              "sentiment": 0.85,
              "photos": ["1767096000-a.jpg", "1767096000-b.jpg", "1767096000-c.jpg", "1767096000-d.jpg"]
            }
        """.trimIndent()
        val entry2 = """
            {
              "date_journal": 1767182400,
              "timezone": "UTC",
              "text": "Rough afternoon",
              "tags": ["work"],
              "mood": 2,
              "photos": []
            }
        """.trimIndent()

        val zipBytes = buildZipBytes(
            mapOf(
                "1767096000000-e1.json" to entry1.toByteArray(Charsets.UTF_8),
                "1767182400000-e2.json" to entry2.toByteArray(Charsets.UTF_8),
                "1767096000-a.jpg" to byteArrayOf(1),
                "1767096000-b.jpg" to byteArrayOf(2),
                "1767096000-c.jpg" to byteArrayOf(3),
                "1767096000-d.jpg" to byteArrayOf(4)
            )
        )

        val root = tempFolder.newFolder("journey_stage")
        val staged = ExternalDiaryImporter.stageFromStreamInto(
            stagingRoot = root,
            inputStream = ByteArrayInputStream(zipBytes),
            fileName = "journey.zip",
            zoneId = utc
        )
        try {
            assertEquals(ExternalImportSource.JOURNEY, staged.preview.detectedSource)
            assertEquals(2, staged.preview.entryCount)
            assertEquals(3, staged.preview.photoCount) // capped at 3

            val first = staged.preview.records[0]
            assertEquals(5, first.moodLevel)
            assertEquals("First Journey note\n\nSecond paragraph", first.body)
            assertEquals(listOf("travel", "coffee"), first.tags)

            val second = staged.preview.records[1]
            assertEquals(2, second.moodLevel) // seconds timestamp + explicit mood
            assertEquals("Rough afternoon", second.body)
        } finally {
            staged.close()
        }
    }

    @Test
    fun diariumJson_stripsHtmlPreservingLineBreaksDecodesEntitiesAndMapsRating() {
        val json = """
            [
              {
                "date": "2026-12-29T20:15:00",
                "heading": "Rainy & Cozy",
                "text": "<h1>Summary</h1><script>alert(1)</script><p>Line 1<br/>Line 2 &amp; &quot;tea&quot; &#x2728;</p><ul><li>Read</li><li>Slept</li></ul>",
                "rating": 4,
                "tags": ["Cozy", "Home"]
              },
              {
                "date": "2026-12-30",
                "heading": "Low Energy",
                "text": "<div>Just tired &#39;today&#39;&nbsp;</div>",
                "rating": 1,
                "tags": "rest, health"
              }
            ]
        """.trimIndent()

        val (source, records) = ExternalDiaryImporter.parseTextContent(json, "diarium.json", zoneId = utc)
        assertEquals(ExternalImportSource.DIARIUM, source)
        assertEquals(2, records.size)

        val r0 = records[0]
        assertEquals("2026-12-29", r0.date)
        assertEquals("Rainy & Cozy", r0.title)
        assertEquals(4, r0.moodLevel)
        assertEquals(listOf("cozy", "home"), r0.tags)
        assertFalse(r0.body.contains("<"))
        assertFalse(r0.body.contains("alert"))
        assertTrue(r0.body.contains("Summary"))
        assertTrue(r0.body.contains("Line 1\nLine 2 & \"tea\" ✨"))
        assertTrue(r0.body.contains("• Read\n• Slept"))

        val r1 = records[1]
        assertEquals(1, r1.moodLevel)
        assertEquals("Just tired 'today'", r1.body)
        assertEquals(listOf("rest", "health"), r1.tags)
    }

    @Test
    fun genericCsvAndMarkdownAndPlainText_parseCleanly() {
        val csv = """
            date,title,content,mood,tags
            2026-12-20,Idea,"Ship ""fast"", stay calm",good,"ideas, coding"
            2026-12-21,Rest,Slow Sunday,3,sleep
        """.trimIndent()
        val (csvSource, csvRecords) = ExternalDiaryImporter.parseTextContent(csv, "notes.csv", zoneId = utc)
        assertEquals(ExternalImportSource.GENERIC, csvSource)
        assertEquals(2, csvRecords.size)
        assertEquals("Idea", csvRecords[0].title)
        assertEquals("Ship \"fast\", stay calm", csvRecords[0].body)
        assertEquals(4, csvRecords[0].moodLevel)
        assertEquals(listOf("ideas", "coding"), csvRecords[0].tags)

        val md = """
            ## 2026-12-25 — Winter Morning
            Mood: Rad
            Tags: #family, gratitude
            Time: 09:00

            Hot chocolate and snow #cozy

            ### December 26, 2026
            Mood: Bad
            Delayed train back home.
        """.trimIndent()
        val (mdSource, mdRecords) = ExternalDiaryImporter.parseTextContent(md, "journal.md", zoneId = utc)
        assertEquals(ExternalImportSource.GENERIC, mdSource)
        assertEquals(2, mdRecords.size)
        assertEquals("2026-12-25", mdRecords[0].date)
        assertEquals("Winter Morning", mdRecords[0].title)
        assertEquals(5, mdRecords[0].moodLevel)
        assertTrue("family" in mdRecords[0].tags)
        assertTrue("cozy" in mdRecords[0].tags)
        assertEquals("2026-12-26", mdRecords[1].date)
        assertEquals(2, mdRecords[1].moodLevel)

        val plain = "A quick unheaded thought about stars."
        val (_, plainRecords) = ExternalDiaryImporter.parseTextContent(
            plain,
            "note.txt",
            zoneId = utc,
            fallbackDate = LocalDate.of(2027, 1, 1)
        )
        assertEquals(1, plainRecords.size)
        assertEquals("2027-01-01", plainRecords[0].date)
        assertEquals(plain, plainRecords[0].body)
    }

    @Test
    fun findDuplicateIndices_matchesNormalizedTextAndBlankTimestampWindow() {
        val existing = listOf(
            DiaryEntry(date = "2026-12-30", moodLevel = 4, activitiesCsv = "", prompt = "", note = "Morning   Walk\nDone", createdAt = 1_000_000L),
            DiaryEntry(date = "2026-12-30", moodLevel = 3, activitiesCsv = "", prompt = "", note = "", createdAt = 2_000_000L)
        )
        val incoming = listOf(
            ImportedDiaryRecord(date = "2026-12-30", createdAt = 9_999_999L, body = "morning walk done"), // dup text
            ImportedDiaryRecord(date = "2026-12-30", createdAt = 2_020_000L, body = ""), // dup blank (20s apart)
            ImportedDiaryRecord(date = "2026-12-30", createdAt = 5_000_000L, body = ""), // NOT dup blank (50 min apart)
            ImportedDiaryRecord(date = "2026-12-30", createdAt = 9_999_999L, body = "brand new thought"),
            ImportedDiaryRecord(date = "2026-12-30", createdAt = 9_999_999L, body = "Brand   New Thought") // intra-batch dup
        )

        assertEquals(setOf(0, 1, 4), ExternalDiaryImporter.findDuplicateIndices(incoming, existing))
    }

    @Test(expected = IllegalArgumentException::class)
    fun stageZip_rejectsZipSlipTraversalEntry() {
        val evilZip = buildZipBytes(
            mapOf("../evil.json" to """{"entries":[]}""".toByteArray(Charsets.UTF_8))
        )
        ExternalDiaryImporter.stageFromStreamInto(
            stagingRoot = tempFolder.newFolder("slip"),
            inputStream = ByteArrayInputStream(evilZip),
            fileName = "evil.zip"
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun validateZipEntryPath_rejectsAbsoluteAndBackslashAndDrivePaths() {
        ExternalDiaryImporter.validateZipEntryPath("/etc/passwd")
    }

    @Test
    fun validateZipEntryPath_rejectsWindowsAndNullBytePaths() {
        listOf("photos\\a.jpg", "C:/evil.txt", "good\u0000.jpg", "a/../../b.json").forEach { bad ->
            var threw = false
            try {
                ExternalDiaryImporter.validateZipEntryPath(bad)
            } catch (_: IllegalArgumentException) {
                threw = true
            }
            assertTrue("Expected rejection for path: $bad", threw)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun stageFromStream_rejectsDailyDiaryBackupWithHelpfulMessage() {
        val ddJson = """{"app":"DailyDiary","version":6,"entries":[]}"""
        try {
            ExternalDiaryImporter.stageFromStreamInto(
                stagingRoot = tempFolder.newFolder("dd"),
                inputStream = ByteArrayInputStream(ddJson.toByteArray(Charsets.UTF_8)),
                fileName = "DailyDiary_Backup.json"
            )
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("Restore from Backup"))
            throw e
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun stageFromStream_rejectsCorruptZipExtensionFile() {
        val root = tempFolder.newFolder("corrupt_zip")
        try {
            ExternalDiaryImporter.stageFromStreamInto(
                stagingRoot = root,
                inputStream = ByteArrayInputStream("not really a zip".toByteArray(Charsets.UTF_8)),
                fileName = "fake.zip"
            )
        } finally {
            assertFalse("Staging dir must be cleaned up on failure", root.exists())
        }
    }
}
