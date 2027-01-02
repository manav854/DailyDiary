package com.cosmic.dailydiary.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class MediaFileUtilsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun sanitizeFileName_rejectsTraversalAndInvalidCharacters() {
        assertEquals("photo_123.jpg", MediaFileUtils.sanitizeFileName(" photo_123.jpg "))
        assertEquals("memo_abc.m4a", MediaFileUtils.sanitizeFileName("memo_abc.m4a"))
        assertNull(MediaFileUtils.sanitizeFileName(""))
        assertNull(MediaFileUtils.sanitizeFileName("   "))
        assertNull(MediaFileUtils.sanitizeFileName("."))
        assertNull(MediaFileUtils.sanitizeFileName(".."))
        assertNull(MediaFileUtils.sanitizeFileName("../secret.jpg"))
        assertNull(MediaFileUtils.sanitizeFileName("media/photos/a.jpg"))
        assertNull(MediaFileUtils.sanitizeFileName("dir\\file.m4a"))
        assertNull(MediaFileUtils.sanitizeFileName("a:b.jpg"))
        assertNull(MediaFileUtils.sanitizeFileName("bad\u0000name.jpg"))
    }

    @Test
    fun mergeAttachedPhotos_allowsUnlimitedAppendingDeduplicatesAndSanitizes() {
        val (merged, added) = MediaFileUtils.mergeAttachedPhotos(
            existing = listOf("p1.jpg"),
            incoming = listOf("p1.jpg", "../evil.jpg", "p2.jpg", "p3.jpg", "p4.jpg", "p5.jpg")
        )
        assertEquals(listOf("p1.jpg", "p2.jpg", "p3.jpg", "p4.jpg", "p5.jpg"), merged)
        assertEquals(4, added)

        val extraBatch = (6..15).map { "p$it.jpg" }
        val (expanded, addedExtra) = MediaFileUtils.mergeAttachedPhotos(
            existing = merged,
            incoming = extraBatch + listOf("p3.jpg", "dir/bad.jpg")
        )
        assertEquals(15, expanded.size)
        assertEquals((1..15).map { "p$it.jpg" }, expanded)
        assertEquals(10, addedExtra)
    }

    @Test
    fun resolveAndDeleteFiles_prefersMediaDirAndCleansLegacyDir() {
        val newDir = tempFolder.newFolder("media_photos")
        val legacyDir = tempFolder.newFolder("legacy_photos")

        val sharedLegacy = File(legacyDir, "shared.jpg").apply { writeBytes(byteArrayOf(1, 2)) }
        val sharedNew = File(newDir, "shared.jpg").apply { writeBytes(byteArrayOf(3, 4, 5)) }
        val legacyOnly = File(legacyDir, "old.jpg").apply { writeBytes(byteArrayOf(9)) }
        val keepMe = File(newDir, "keep.jpg").apply { writeBytes(byteArrayOf(7, 7)) }

        val resolvedShared = MediaFileUtils.resolveExistingFile(listOf(newDir, legacyDir), "shared.jpg")
        assertNotNull(resolvedShared)
        assertEquals(sharedNew.absolutePath, resolvedShared!!.absolutePath)

        val resolvedLegacy = MediaFileUtils.resolveExistingFile(listOf(newDir, legacyDir), "old.jpg")
        assertEquals(legacyOnly.absolutePath, resolvedLegacy!!.absolutePath)

        val orphans = MediaFileUtils.findOrphanFiles(
            candidates = listOf("shared.jpg", "old.jpg", "keep.jpg", "../ignored.jpg"),
            stillReferenced = setOf("keep.jpg")
        )
        assertEquals(listOf("shared.jpg", "old.jpg"), orphans)

        val deletedCount = MediaFileUtils.deleteFilesFromDirs(listOf(newDir, legacyDir), orphans)
        assertEquals(3, deletedCount)
        assertTrue(!sharedNew.exists() && !sharedLegacy.exists() && !legacyOnly.exists())
        assertTrue(keepMe.exists())
    }

    @Test
    fun deleteTempFile_removesExistingFileAndHandlesMissingOrNullSafely() {
        val cameraDir = tempFolder.newFolder("camera_cache")
        val captureFile = File(cameraDir, "capture_1.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        assertTrue(PhotoStorageManager.deleteTempFile(captureFile))
        assertTrue(!captureFile.exists())
        assertTrue(!PhotoStorageManager.deleteTempFile(captureFile))
        assertTrue(!PhotoStorageManager.deleteTempFile(null))
    }

    @Test
    fun appendDictatedText_handlesSpacingCleanly() {
        assertEquals("Hello world", MediaFileUtils.appendDictatedText("", "Hello world"))
        assertEquals("Hello world", MediaFileUtils.appendDictatedText("   ", "  Hello world  "))
        assertEquals("Today was great. Felt calm.", MediaFileUtils.appendDictatedText("Today was great.", "Felt calm."))
        assertEquals("Line one\nLine two", MediaFileUtils.appendDictatedText("Line one\n", "Line two"))
        assertEquals("Keep note", MediaFileUtils.appendDictatedText("Keep note", "   "))
    }

    @Test
    fun formatDurationMs_formatsMinutesSecondsAndHours() {
        assertEquals("0:00", MediaFileUtils.formatDurationMs(-50L))
        assertEquals("0:00", MediaFileUtils.formatDurationMs(0L))
        assertEquals("0:01", MediaFileUtils.formatDurationMs(1_000L))
        assertEquals("0:08", MediaFileUtils.formatDurationMs(7_600L))
        assertEquals("1:05", MediaFileUtils.formatDurationMs(65_000L))
        assertEquals("2:00", MediaFileUtils.formatDurationMs(120_000L))
        assertEquals("59:59", MediaFileUtils.formatDurationMs(3_599_000L))
        assertEquals("1:00:00", MediaFileUtils.formatDurationMs(3_600_000L))
        assertEquals("2:05:09", MediaFileUtils.formatDurationMs(7_509_000L))
    }
}
