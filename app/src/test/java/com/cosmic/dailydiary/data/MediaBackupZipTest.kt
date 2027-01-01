package com.cosmic.dailydiary.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class MediaBackupZipTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun writeAndImportBackupZip_roundTripsJsonNewPhotosLegacyPhotosAndAudioMemo() {
        val srcPhotos = tempFolder.newFolder("src_media_photos")
        val srcLegacyPhotos = tempFolder.newFolder("src_legacy_photos")
        val srcAudio = tempFolder.newFolder("src_media_audio")

        val p1Bytes = byteArrayOf(1, 2, 3, 4, 5)
        val p2Bytes = byteArrayOf(10, 20, 30)
        val audioBytes = byteArrayOf(9, 8, 7, 6, 5, 4)

        File(srcPhotos, "p1.jpg").writeBytes(p1Bytes)
        File(srcLegacyPhotos, "legacy_p2.jpg").writeBytes(p2Bytes)
        File(srcPhotos, "unreferenced.jpg").writeBytes(byteArrayOf(99))
        File(srcAudio, "memo1.m4a").writeBytes(audioBytes)

        val entries = listOf(
            DiaryEntry(
                id = 7L,
                date = "2027-01-01",
                moodLevel = 5,
                activitiesCsv = "MUSIC",
                prompt = "What made today bright?",
                note = "Recorded a song reflection #music",
                createdAt = 1_800_000_000_000L,
                photoPathsCsv = "p1.jpg,legacy_p2.jpg",
                tagsCsv = "music",
                audioMemoPath = "memo1.m4a",
                audioDurationMs = 14_500L
            )
        )
        val json = BackupManager.exportToJson(entries = entries, activities = emptyList(), exportedAt = 12345L)
        val zipOut = ByteArrayOutputStream()
        BackupManager.writeBackupZip(
            json = json,
            photoSearchDirs = listOf(srcPhotos, srcLegacyPhotos),
            audioDir = srcAudio,
            referencedPhotos = setOf("p1.jpg", "legacy_p2.jpg"),
            referencedAudio = setOf("memo1.m4a"),
            outputStream = zipOut
        )

        val zipBytes = zipOut.toByteArray()
        val entryNames = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entryNames.add(entry.name)
                zis.closeEntry()
            }
        }
        assertEquals(
            setOf("backup.json", "media/photos/p1.jpg", "media/photos/legacy_p2.jpg", "media/audio/memo1.m4a"),
            entryNames.toSet()
        )
        assertFalse("media/photos/unreferenced.jpg" in entryNames)

        val dstPhotos = tempFolder.newFolder("dst_media_photos")
        val dstAudio = tempFolder.newFolder("dst_media_audio")
        val staging = tempFolder.newFolder("staging")

        val restored = BackupManager.importBackupFromStream(
            inputStream = ByteArrayInputStream(zipBytes),
            targetPhotosDir = dstPhotos,
            targetAudioDir = dstAudio,
            stagingParentDir = staging
        )
        assertEquals(2, restored.restoredPhotoCount)
        assertEquals(1, restored.restoredAudioCount)
        assertEquals(3, restored.newlyCreatedMediaFiles.size)
        assertArrayEquals(p1Bytes, File(dstPhotos, "p1.jpg").readBytes())
        assertArrayEquals(p2Bytes, File(dstPhotos, "legacy_p2.jpg").readBytes())
        assertArrayEquals(audioBytes, File(dstAudio, "memo1.m4a").readBytes())
        val restoredEntry = restored.payload.entries.single()
        assertEquals("p1.jpg,legacy_p2.jpg", restoredEntry.photoPathsCsv)
        assertEquals("memo1.m4a", restoredEntry.audioMemoPath)
        assertEquals(14_500L, restoredEntry.audioDurationMs)
        assertTrue(staging.listFiles().isNullOrEmpty())
    }

    @Test
    fun importBackupFromStream_autoDetectsLegacyV14PlainJson() {
        val legacyJson = """
            {
              "app": "DailyDiary",
              "version": 4,
              "exportedAt": 1767000000000,
              "entries": [
                {
                  "date": "2026-12-30",
                  "moodLevel": 4,
                  "activitiesCsv": "SLEEP",
                  "prompt": "Reflect",
                  "note": "Legacy v1.4 entry",
                  "createdAt": 1767000000000,
                  "photoPathsCsv": "old_pic.jpg",
                  "tagsCsv": "calm"
                }
              ]
            }
        """.trimIndent()

        val dstPhotos = tempFolder.newFolder("legacy_dst_photos")
        val dstAudio = tempFolder.newFolder("legacy_dst_audio")
        val restored = BackupManager.importBackupFromStream(
            inputStream = ByteArrayInputStream(legacyJson.toByteArray(Charsets.UTF_8)),
            targetPhotosDir = dstPhotos,
            targetAudioDir = dstAudio
        )
        assertEquals(0, restored.restoredPhotoCount)
        assertEquals(0, restored.restoredAudioCount)
        assertTrue(restored.newlyCreatedMediaFiles.isEmpty())
        val entry = restored.payload.entries.single()
        assertEquals("old_pic.jpg", entry.photoPathsCsv)
        assertEquals("", entry.audioMemoPath)
        assertEquals(0L, entry.audioDurationMs)
    }

    @Test
    fun importBackupZip_rejectsZipSlipAndLeavesTargetDirsClean() {
        val zipOut = ByteArrayOutputStream()
        ZipOutputStream(zipOut).use { zos ->
            zos.putNextEntry(ZipEntry("backup.json"))
            zos.write("""{"entries":[{"date":"2027-01-01","moodLevel":5}]}""".toByteArray(Charsets.UTF_8))
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("media/photos/../evil.jpg"))
            zos.write(byteArrayOf(1, 2, 3))
            zos.closeEntry()
        }

        val dstPhotos = tempFolder.newFolder("safe_photos")
        val dstAudio = tempFolder.newFolder("safe_audio")
        val staging = tempFolder.newFolder("safe_staging")
        val failed = runCatching {
            BackupManager.importBackupFromStream(
                inputStream = ByteArrayInputStream(zipOut.toByteArray()),
                targetPhotosDir = dstPhotos,
                targetAudioDir = dstAudio,
                stagingParentDir = staging
            )
        }
        assertTrue(failed.isFailure)
        assertTrue(failed.exceptionOrNull() is IllegalArgumentException)
        assertTrue(dstPhotos.listFiles().isNullOrEmpty())
        assertTrue(dstAudio.listFiles().isNullOrEmpty())
        assertTrue(staging.listFiles().isNullOrEmpty())
    }

    @Test
    fun importBackupZip_skipsUnreferencedMediaAndDoesNotOverwriteExistingFile() {
        val dstPhotos = tempFolder.newFolder("nodup_photos")
        val dstAudio = tempFolder.newFolder("nodup_audio")
        val existingBytes = byteArrayOf(7, 7, 7)
        File(dstPhotos, "existing.jpg").writeBytes(existingBytes)

        val zipOut = ByteArrayOutputStream()
        ZipOutputStream(zipOut).use { zos ->
            val json = BackupManager.exportToJson(
                entries = listOf(
                    DiaryEntry(
                        date = "2027-01-01",
                        moodLevel = 3,
                        activitiesCsv = "",
                        prompt = "",
                        note = "hi",
                        photoPathsCsv = "existing.jpg"
                    )
                ),
                activities = emptyList()
            )
            zos.putNextEntry(ZipEntry("backup.json"))
            zos.write(json.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("media/photos/existing.jpg"))
            zos.write(byteArrayOf(9, 9, 9))
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("media/photos/stray.jpg"))
            zos.write(byteArrayOf(1, 2, 3))
            zos.closeEntry()
        }

        val restored = BackupManager.importBackupFromStream(
            inputStream = ByteArrayInputStream(zipOut.toByteArray()),
            targetPhotosDir = dstPhotos,
            targetAudioDir = dstAudio
        )
        assertEquals(0, restored.restoredPhotoCount)
        assertArrayEquals(existingBytes, File(dstPhotos, "existing.jpg").readBytes())
        assertFalse(File(dstPhotos, "stray.jpg").exists())
    }

    @Test(expected = IllegalArgumentException::class)
    fun importBackupZip_missingJson_throwsIllegalArgument() {
        val zipOut = ByteArrayOutputStream()
        ZipOutputStream(zipOut).use { zos ->
            zos.putNextEntry(ZipEntry("media/photos/p1.jpg"))
            zos.write(byteArrayOf(1, 2))
            zos.closeEntry()
        }
        BackupManager.importBackupFromStream(
            inputStream = ByteArrayInputStream(zipOut.toByteArray()),
            targetPhotosDir = tempFolder.newFolder("miss_photos"),
            targetAudioDir = tempFolder.newFolder("miss_audio")
        )
    }
}
