package com.cosmic.dailydiary.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

class BackupCryptoTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun encryptAndDecryptStream_roundTripsWithDdbk1HeaderAndUniqueSaltIv() {
        val plaintext = "Secret journal payload with Unicode ✨🚀 and lots of data!".repeat(250).toByteArray(Charsets.UTF_8)
        val out1 = ByteArrayOutputStream()
        val out2 = ByteArrayOutputStream()

        // Use 10k iterations inside unit test to keep JVM test runtime fast while exercising full PBKDF2+AES-GCM path
        BackupCrypto.encryptStream(ByteArrayInputStream(plaintext), out1, "correct-horse-battery", iterations = 10_000)
        BackupCrypto.encryptStream(ByteArrayInputStream(plaintext), out2, "correct-horse-battery", iterations = 10_000)

        val enc1 = out1.toByteArray()
        val enc2 = out2.toByteArray()

        assertTrue(BackupCrypto.isEncryptedBytes(enc1))
        assertEquals("DDBK1", enc1.copyOfRange(0, 5).toString(Charsets.US_ASCII))
        assertFalse("Fresh random salt & IV must make identical inputs encrypt differently", enc1.contentEquals(enc2))
        assertEquals(BackupFileFormat.ENCRYPTED_DDBK1, BackupCrypto.peekFormat(BufferedInputStream(ByteArrayInputStream(enc1))))

        val decOut = ByteArrayOutputStream()
        BackupCrypto.decryptStream(ByteArrayInputStream(enc1), decOut, "correct-horse-battery")
        assertArrayEquals(plaintext, decOut.toByteArray())
    }

    @Test(expected = WrongBackupPasswordException::class)
    fun decryptStream_wrongPassword_throwsWrongBackupPasswordException() {
        val out = ByteArrayOutputStream()
        BackupCrypto.encryptStream(ByteArrayInputStream("top-secret".toByteArray()), out, "right-password", iterations = 10_000)
        BackupCrypto.decryptStream(ByteArrayInputStream(out.toByteArray()), ByteArrayOutputStream(), "wrong-password")
    }

    @Test(expected = WrongBackupPasswordException::class)
    fun decryptStream_tamperedCiphertext_throwsWrongBackupPasswordException() {
        val out = ByteArrayOutputStream()
        BackupCrypto.encryptStream(ByteArrayInputStream("integrity-test".toByteArray()), out, "passphrase123", iterations = 10_000)
        val enc = out.toByteArray()
        enc[enc.lastIndex] = (enc[enc.lastIndex].toInt() xor 0xFF).toByte()
        BackupCrypto.decryptStream(ByteArrayInputStream(enc), ByteArrayOutputStream(), "passphrase123")
    }

    @Test(expected = WrongBackupPasswordException::class)
    fun decryptStream_tamperedHeaderAad_throwsWrongBackupPasswordException() {
        val out = ByteArrayOutputStream()
        BackupCrypto.encryptStream(ByteArrayInputStream("aad-test".toByteArray()), out, "passphrase123", iterations = 10_000)
        val enc = out.toByteArray()
        // Flip a byte inside the salt (authenticated via AAD)
        enc[12] = (enc[12].toInt() xor 0x01).toByte()
        BackupCrypto.decryptStream(ByteArrayInputStream(enc), ByteArrayOutputStream(), "passphrase123")
    }

    @Test
    fun encryptedZipBackup_roundTripsEntriesMediaAndDeletedAt() {
        val srcPhotos = tempFolder.newFolder("src_photos")
        val srcAudio = tempFolder.newFolder("src_audio")
        val dstPhotos = tempFolder.newFolder("dst_photos")
        val dstAudio = tempFolder.newFolder("dst_audio")
        val staging = tempFolder.newFolder("staging")

        val photoBytes = byteArrayOf(11, 22, 33, 44)
        val audioBytes = byteArrayOf(55, 66, 77)
        File(srcPhotos, "pic.jpg").writeBytes(photoBytes)
        File(srcAudio, "memo.m4a").writeBytes(audioBytes)

        val trashedTs = 1_790_000_000_000L
        val entries = listOf(
            DiaryEntry(
                date = "2027-01-01",
                moodLevel = 5,
                activitiesCsv = "SLEEP",
                prompt = "Private prompt",
                note = "Active encrypted note",
                photoPathsCsv = "pic.jpg",
                audioMemoPath = "memo.m4a",
                audioDurationMs = 9_100L,
                deletedAt = null
            ),
            DiaryEntry(
                date = "2026-12-20",
                moodLevel = 2,
                activitiesCsv = "",
                prompt = "Deleted prompt",
                note = "Trashed note preserved",
                deletedAt = trashedTs
            )
        )
        val json = BackupManager.exportToJson(entries = entries, activities = emptyList(), exportedAt = 1234L)
        val encOut = ByteArrayOutputStream()
        BackupManager.writeBackupArchive(
            json = json,
            photoSearchDirs = listOf(srcPhotos),
            audioDir = srcAudio,
            referencedPhotos = setOf("pic.jpg"),
            referencedAudio = setOf("memo.m4a"),
            outputStream = encOut,
            passphrase = "vault-password",
            stagingDir = staging,
            iterations = 10_000
        )
        val encBytes = encOut.toByteArray()
        assertTrue(BackupCrypto.isEncryptedBytes(encBytes))

        // Without password -> throws WrongBackupPasswordException
        val noPassAttempt = runCatching {
            BackupManager.importBackupFromStream(ByteArrayInputStream(encBytes), dstPhotos, dstAudio, staging, passphrase = null)
        }
        assertTrue(noPassAttempt.exceptionOrNull() is WrongBackupPasswordException)

        // Wrong password -> throws WrongBackupPasswordException and leaves target dirs clean
        val badPassAttempt = runCatching {
            BackupManager.importBackupFromStream(ByteArrayInputStream(encBytes), dstPhotos, dstAudio, staging, passphrase = "nope")
        }
        assertTrue(badPassAttempt.exceptionOrNull() is WrongBackupPasswordException)
        assertTrue(dstPhotos.listFiles().isNullOrEmpty())
        assertTrue(dstAudio.listFiles().isNullOrEmpty())

        // Right password -> decrypts ZIP, restores media & trashed deletedAt cleanly
        val restored = BackupManager.importBackupFromStream(
            inputStream = ByteArrayInputStream(encBytes),
            targetPhotosDir = dstPhotos,
            targetAudioDir = dstAudio,
            stagingParentDir = staging,
            passphrase = "vault-password"
        )
        assertEquals(1, restored.restoredPhotoCount)
        assertEquals(1, restored.restoredAudioCount)
        assertArrayEquals(photoBytes, File(dstPhotos, "pic.jpg").readBytes())
        assertArrayEquals(audioBytes, File(dstAudio, "memo.m4a").readBytes())
        assertEquals(2, restored.payload.entries.size)
        val byNote = restored.payload.entries.associateBy { it.note }
        assertEquals(null, byNote["Active encrypted note"]?.deletedAt)
        assertEquals(trashedTs, byNote["Trashed note preserved"]?.deletedAt)
        assertTrue(staging.listFiles().isNullOrEmpty())
    }

    @Test
    fun peekFormat_distinguishesEncryptedZipAndJson() {
        val enc = ByteArrayOutputStream().apply {
            BackupCrypto.encryptStream(ByteArrayInputStream("x".toByteArray()), this, "abcd", iterations = 10_000)
        }.toByteArray()
        assertEquals(BackupFileFormat.ENCRYPTED_DDBK1, BackupCrypto.peekFormat(BufferedInputStream(ByteArrayInputStream(enc))))

        val zip = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00)
        assertEquals(BackupFileFormat.ZIP, BackupCrypto.peekFormat(BufferedInputStream(ByteArrayInputStream(zip))))

        val json = """{"entries":[]}""".toByteArray(Charsets.UTF_8)
        assertEquals(BackupFileFormat.JSON, BackupCrypto.peekFormat(BufferedInputStream(ByteArrayInputStream(json))))
    }
}
