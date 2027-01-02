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

    @Test
    fun writeAndImportBackupZipAndEncrypted_roundTripsSixPhotosAndLargeAudioMemo() {
        val srcPhotos = tempFolder.newFolder("multi_src_photos")
        val srcAudio = tempFolder.newFolder("multi_src_audio")

        val photoNames = (1..6).map { "photo_$it.jpg" }
        val photoBytesByName = photoNames.associateWith { name ->
            ByteArray(4096) { i -> ((name.hashCode() + i) and 0xFF).toByte() }
        }
        photoBytesByName.forEach { (name, bytes) ->
            File(srcPhotos, name).writeBytes(bytes)
        }

        // 4 MB deterministic audio payload verifies chunked streaming across buffer boundaries
        val audioBytes = ByteArray(4 * 1024 * 1024) { i -> ((i * 31 + 7) and 0xFF).toByte() }
        File(srcAudio, "long_memo.m4a").writeBytes(audioBytes)

        val entries = listOf(
            DiaryEntry(
                id = 42L,
                date = "2027-01-02",
                moodLevel = 4,
                activitiesCsv = "MUSIC,EXERCISE",
                prompt = "Long session",
                note = "Six photos and a long voice memo",
                createdAt = 1_800_100_000_000L,
                photoPathsCsv = photoNames.joinToString(","),
                tagsCsv = "audio,photos",
                audioMemoPath = "long_memo.m4a",
                audioDurationMs = 7_509_000L
            )
        )
        val json = BackupManager.exportToJson(entries = entries, activities = emptyList(), exportedAt = 99999L)

        // 1. Plain ZIP round-trip
        val zipFile = File(tempFolder.root, "multi_media.zip")
        zipFile.outputStream().use { out ->
            BackupManager.writeBackupZip(
                json = json,
                photoSearchDirs = listOf(srcPhotos),
                audioDir = srcAudio,
                referencedPhotos = photoNames.toSet(),
                referencedAudio = setOf("long_memo.m4a"),
                outputStream = out
            )
        }

        val dstPhotosZip = tempFolder.newFolder("multi_dst_photos_zip")
        val dstAudioZip = tempFolder.newFolder("multi_dst_audio_zip")
        val restoredZip = zipFile.inputStream().use { input ->
            BackupManager.importBackupFromStream(
                inputStream = input,
                targetPhotosDir = dstPhotosZip,
                targetAudioDir = dstAudioZip,
                stagingParentDir = tempFolder.newFolder("multi_stage_zip")
            )
        }
        assertEquals(6, restoredZip.restoredPhotoCount)
        assertEquals(1, restoredZip.restoredAudioCount)
        assertEquals(photoNames, restoredZip.payload.entries.single().photoPaths)
        assertEquals(7_509_000L, restoredZip.payload.entries.single().audioDurationMs)
        photoBytesByName.forEach { (name, expected) ->
            assertArrayEquals(expected, File(dstPhotosZip, name).readBytes())
        }
        assertArrayEquals(audioBytes, File(dstAudioZip, "long_memo.m4a").readBytes())

        // 2. Encrypted .ddbackup round-trip
        val encFile = File(tempFolder.root, "multi_media.ddbackup")
        zipFile.inputStream().use { plainIn ->
            encFile.outputStream().use { encOut ->
                BackupCrypto.encryptStream(
                    plainInput = plainIn,
                    encryptedOutput = encOut,
                    passphrase = "strong-test-passphrase",
                    iterations = 10_000
                )
            }
        }
        val dstPhotosEnc = tempFolder.newFolder("multi_dst_photos_enc")
        val dstAudioEnc = tempFolder.newFolder("multi_dst_audio_enc")
        val restoredEnc = encFile.inputStream().use { input ->
            BackupManager.importBackupFromStream(
                inputStream = input,
                targetPhotosDir = dstPhotosEnc,
                targetAudioDir = dstAudioEnc,
                stagingParentDir = tempFolder.newFolder("multi_stage_enc"),
                passphrase = "strong-test-passphrase"
            )
        }
        assertEquals(6, restoredEnc.restoredPhotoCount)
        assertEquals(1, restoredEnc.restoredAudioCount)
        photoBytesByName.forEach { (name, expected) ->
            assertArrayEquals(expected, File(dstPhotosEnc, name).readBytes())
        }
        assertArrayEquals(audioBytes, File(dstAudioEnc, "long_memo.m4a").readBytes())
    }

    @Test
    fun writeBackupZip_keepsCallerFileOutputStreamOpenForFlushAndSync() {
        val srcPhotos = tempFolder.newFolder("nc_src_photos")
        val srcAudio = tempFolder.newFolder("nc_src_audio")
        val photoBytes = byteArrayOf(11, 22, 33, 44)
        File(srcPhotos, "pic.jpg").writeBytes(photoBytes)
        val json = BackupManager.exportToJson(
            entries = listOf(
                DiaryEntry(
                    id = 1L,
                    date = "2027-01-02",
                    moodLevel = 5,
                    activitiesCsv = "STUDY",
                    prompt = "Keep open",
                    note = "Stream lifecycle regression test",
                    createdAt = 1_800_200_000_000L,
                    photoPathsCsv = "pic.jpg"
                )
            ),
            activities = emptyList()
        )

        val zipFile = File(tempFolder.root, "keep_open.zip")
        java.io.FileOutputStream(zipFile).use { fos ->
            BackupManager.writeBackupZip(
                json = json,
                photoSearchDirs = listOf(srcPhotos),
                audioDir = srcAudio,
                referencedPhotos = setOf("pic.jpg"),
                referencedAudio = emptySet(),
                outputStream = fos
            )
            // Regression guard: ZipOutputStream.use must NOT have closed fos before fd.sync()
            assertTrue("Expected caller FileDescriptor to remain valid before sync()", fos.fd.valid())
            fos.flush()
            fos.fd.sync()
        }

        val restored = zipFile.inputStream().use { input ->
            BackupManager.importBackupFromStream(
                inputStream = input,
                targetPhotosDir = tempFolder.newFolder("nc_dst_photos"),
                targetAudioDir = tempFolder.newFolder("nc_dst_audio"),
                stagingParentDir = tempFolder.newFolder("nc_stage")
            )
        }
        assertEquals(1, restored.restoredPhotoCount)
        assertEquals("Stream lifecycle regression test", restored.payload.entries.single().note)
    }

    @Test
    fun writeShareableBackupArchiveToFile_unencryptedAndEncrypted_completeWithoutSyncFailureAndRestore() {
        val srcPhotos = tempFolder.newFolder("drive_src_photos")
        val srcAudio = tempFolder.newFolder("drive_src_audio")
        val photoBytes = byteArrayOf(5, 10, 15, 20, 25)
        val audioBytes = byteArrayOf(90, 80, 70, 60)
        File(srcPhotos, "sunset.jpg").writeBytes(photoBytes)
        File(srcAudio, "voice.m4a").writeBytes(audioBytes)

        val entry = DiaryEntry(
            id = 99L,
            date = "2027-01-02",
            moodLevel = 5,
            activitiesCsv = "RELAX",
            prompt = "Drive share",
            note = "Saved to Google Drive cleanly",
            createdAt = 1_800_300_000_000L,
            photoPathsCsv = "sunset.jpg",
            audioMemoPath = "voice.m4a",
            audioDurationMs = 9_000L
        )
        val json = BackupManager.exportToJson(entries = listOf(entry), activities = emptyList())
        val sharedDir = tempFolder.newFolder("shared_backups")

        // 1. Exact unencrypted "Save to Google Drive" flow (previously threw SyncFailedException)
        val zipTarget = File(sharedDir, "DailyDiary_Backup_2027-01-02.zip")
        BackupManager.writeShareableBackupArchiveToFile(
            target = zipTarget,
            json = json,
            photoSearchDirs = listOf(srcPhotos),
            audioDir = srcAudio,
            referencedPhotos = setOf("sunset.jpg"),
            referencedAudio = setOf("voice.m4a"),
            passphrase = null,
            stagingDir = sharedDir
        )
        assertTrue(zipTarget.isFile && zipTarget.length() > 0L)
        val dstPhotosZip = tempFolder.newFolder("drive_dst_photos_zip")
        val dstAudioZip = tempFolder.newFolder("drive_dst_audio_zip")
        val restoredZip = zipTarget.inputStream().use { input ->
            BackupManager.importBackupFromStream(
                inputStream = input,
                targetPhotosDir = dstPhotosZip,
                targetAudioDir = dstAudioZip,
                stagingParentDir = tempFolder.newFolder("drive_stage_zip")
            )
        }
        assertEquals(1, restoredZip.restoredPhotoCount)
        assertEquals(1, restoredZip.restoredAudioCount)
        assertArrayEquals(photoBytes, File(dstPhotosZip, "sunset.jpg").readBytes())
        assertArrayEquals(audioBytes, File(dstAudioZip, "voice.m4a").readBytes())

        // 2. Exact password-encrypted "Save to Google Drive" flow
        val encTarget = File(sharedDir, "DailyDiary_Backup_2027-01-02.ddbackup")
        BackupManager.writeShareableBackupArchiveToFile(
            target = encTarget,
            json = json,
            photoSearchDirs = listOf(srcPhotos),
            audioDir = srcAudio,
            referencedPhotos = setOf("sunset.jpg"),
            referencedAudio = setOf("voice.m4a"),
            passphrase = "drive-test-password",
            stagingDir = sharedDir,
            iterations = 10_000
        )
        assertTrue(encTarget.isFile && encTarget.length() > 0L)
        val dstPhotosEnc = tempFolder.newFolder("drive_dst_photos_enc")
        val dstAudioEnc = tempFolder.newFolder("drive_dst_audio_enc")
        val restoredEnc = encTarget.inputStream().use { input ->
            BackupManager.importBackupFromStream(
                inputStream = input,
                targetPhotosDir = dstPhotosEnc,
                targetAudioDir = dstAudioEnc,
                stagingParentDir = tempFolder.newFolder("drive_stage_enc"),
                passphrase = "drive-test-password"
            )
        }
        assertEquals(1, restoredEnc.restoredPhotoCount)
        assertEquals(1, restoredEnc.restoredAudioCount)
        assertArrayEquals(photoBytes, File(dstPhotosEnc, "sunset.jpg").readBytes())
        assertArrayEquals(audioBytes, File(dstAudioEnc, "voice.m4a").readBytes())
    }

    @Test
    fun writeStreamIgnoringSyncFailure_handlesSafSyncRejectionAndPropagatesRealIoErrors() {
        val srcPhotos = tempFolder.newFolder("saf_src_photos")
        val srcAudio = tempFolder.newFolder("saf_src_audio")
        val json = BackupManager.exportToJson(
            entries = listOf(
                DiaryEntry(
                    id = 5L,
                    date = "2027-01-02",
                    moodLevel = 4,
                    activitiesCsv = "WORK",
                    prompt = "SAF",
                    note = "External provider export"
                )
            ),
            activities = emptyList()
        )

        val backing = ByteArrayOutputStream()
        var flushCalls = 0
        var closeCalls = 0
        val syncRejectingStream = object : java.io.OutputStream() {
            override fun write(b: Int) {
                backing.write(b)
            }

            override fun write(b: ByteArray, off: Int, len: Int) {
                backing.write(b, off, len)
            }

            override fun flush() {
                flushCalls++
                throw java.io.SyncFailedException("fsync unsupported by provider")
            }

            override fun close() {
                closeCalls++
                throw java.io.SyncFailedException("close sync unsupported by provider")
            }
        }

        BackupManager.writeStreamIgnoringSyncFailure(syncRejectingStream) { out ->
            BackupManager.writeBackupArchive(
                json = json,
                photoSearchDirs = listOf(srcPhotos),
                audioDir = srcAudio,
                referencedPhotos = emptySet(),
                referencedAudio = emptySet(),
                outputStream = out
            )
        }
        assertTrue("Expected flush() to be attempted", flushCalls >= 1)
        assertEquals(1, closeCalls)

        val restored = BackupManager.importBackupFromStream(
            inputStream = ByteArrayInputStream(backing.toByteArray()),
            targetPhotosDir = tempFolder.newFolder("saf_dst_photos"),
            targetAudioDir = tempFolder.newFolder("saf_dst_audio"),
            stagingParentDir = tempFolder.newFolder("saf_stage")
        )
        assertEquals("External provider export", restored.payload.entries.single().note)

        // Real IOException must still propagate instead of being swallowed
        var realCloseCalled = false
        val failingStream = object : java.io.OutputStream() {
            override fun write(b: Int) {
                throw java.io.IOException("disk full")
            }

            override fun close() {
                realCloseCalled = true
            }
        }
        val err = runCatching {
            BackupManager.writeStreamIgnoringSyncFailure(failingStream) { out ->
                out.write(1)
            }
        }.exceptionOrNull()
        assertTrue(err is java.io.IOException && err !is java.io.SyncFailedException)
        assertTrue(realCloseCalled)
    }
}
