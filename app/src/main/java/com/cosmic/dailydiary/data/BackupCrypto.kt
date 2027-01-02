package com.cosmic.dailydiary.data

import androidx.annotation.Keep
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Keep
enum class BackupFileFormat {
    ENCRYPTED_DDBK1,
    ZIP,
    JSON
}

@Keep
class WrongBackupPasswordException(
    message: String = "Incorrect backup password or file was modified.",
    cause: Throwable? = null
) : IllegalArgumentException(message, cause)

/**
 * Pure-JVM backup encryption using built-in `javax.crypto`:
 * - Magic header: `DDBK1` (5 ASCII bytes)
 * - Format byte: `1`
 * - Big-endian Int: PBKDF2 iteration count (default 100,000)
 * - 16-byte random salt (`PBKDF2WithHmacSHA256`, 256-bit key)
 * - 12-byte random IV (`AES/GCM/NoPadding`, 128-bit auth tag)
 * - Ciphertext + 16-byte GCM authentication tag
 */
object BackupCrypto {
    val MAGIC_HEADER: ByteArray = "DDBK1".toByteArray(Charsets.US_ASCII)
    const val FORMAT_VERSION: Int = 1
    const val DEFAULT_ITERATIONS: Int = 100_000
    private const val MIN_ITERATIONS: Int = 10_000
    private const val MAX_ITERATIONS: Int = 1_000_000
    private const val KEY_LENGTH_BITS: Int = 256
    private const val SALT_BYTES: Int = 16
    private const val IV_BYTES: Int = 12
    private const val GCM_TAG_BITS: Int = 128
    private const val IO_BUFFER_BYTES: Int = 16 * 1024
    private val secureRandom = SecureRandom()

    fun peekFormat(buffered: BufferedInputStream): BackupFileFormat {
        buffered.mark(8)
        val header = ByteArray(5)
        var read = 0
        while (read < header.size) {
            val n = buffered.read(header, read, header.size - read)
            if (n <= 0) break
            read += n
        }
        buffered.reset()

        if (read >= 5 && MAGIC_HEADER.indices.all { header[it] == MAGIC_HEADER[it] }) {
            return BackupFileFormat.ENCRYPTED_DDBK1
        }
        if (read >= 4 &&
            header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            (
                (header[2] == 0x03.toByte() && header[3] == 0x04.toByte()) ||
                    (header[2] == 0x05.toByte() && header[3] == 0x06.toByte()) ||
                    (header[2] == 0x07.toByte() && header[3] == 0x08.toByte())
                )
        ) {
            return BackupFileFormat.ZIP
        }
        return BackupFileFormat.JSON
    }

    fun isEncryptedBytes(bytes: ByteArray): Boolean =
        bytes.size >= MAGIC_HEADER.size &&
            MAGIC_HEADER.indices.all { bytes[it] == MAGIC_HEADER[it] }

    /**
     * Encrypts [plainInput] into [encryptedOutput] with explicit chunked `Cipher.update`/`doFinal`
     * calls so GCM tag errors are never swallowed across Android versions.
     */
    fun encryptStream(
        plainInput: InputStream,
        encryptedOutput: OutputStream,
        passphrase: String,
        iterations: Int = DEFAULT_ITERATIONS
    ) {
        require(passphrase.isNotEmpty()) { "Backup passphrase cannot be empty" }
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) { "Unsupported PBKDF2 iteration count: $iterations" }

        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val keyBytes = deriveKeyBytes(passphrase, salt, iterations)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))

            val headerOut = DataOutputStream(encryptedOutput)
            headerOut.write(MAGIC_HEADER)
            headerOut.writeByte(FORMAT_VERSION)
            headerOut.writeInt(iterations)
            headerOut.write(salt)
            headerOut.write(iv)
            // Authenticate header bytes as AAD so tampering with header fails GCM verification
            cipher.updateAAD(buildAad(iterations, salt, iv))

            val buffer = ByteArray(IO_BUFFER_BYTES)
            while (true) {
                val read = plainInput.read(buffer)
                if (read == -1) break
                val encryptedChunk = cipher.update(buffer, 0, read)
                if (encryptedChunk != null && encryptedChunk.isNotEmpty()) {
                    headerOut.write(encryptedChunk)
                }
            }
            val finalChunk = cipher.doFinal()
            if (finalChunk != null && finalChunk.isNotEmpty()) {
                headerOut.write(finalChunk)
            }
            try {
                headerOut.flush()
            } catch (_: java.io.SyncFailedException) {
                // External SAF providers may reject fsync() during flush().
            }
        } finally {
            Arrays.fill(keyBytes, 0.toByte())
        }
    }

    /**
     * Decrypts a `DDBK1` encrypted backup stream into [plainOutput].
     * Throws [WrongBackupPasswordException] on wrong password or authentication tag mismatch.
     */
    fun decryptStream(
        encryptedInput: InputStream,
        plainOutput: OutputStream,
        passphrase: String
    ) {
        if (passphrase.isEmpty()) {
            throw WrongBackupPasswordException("Please enter the backup password.")
        }
        val dataIn = DataInputStream(encryptedInput)
        val magic = ByteArray(MAGIC_HEADER.size)
        try {
            dataIn.readFully(magic)
        } catch (e: EOFException) {
            throw IllegalArgumentException("Encrypted backup header is incomplete.", e)
        }
        if (!magic.contentEquals(MAGIC_HEADER)) {
            throw IllegalArgumentException("File is not a valid encrypted DailyDiary backup (missing DDBK1 header).")
        }

        val version = dataIn.readUnsignedByte()
        if (version != FORMAT_VERSION) {
            throw IllegalArgumentException("Unsupported encrypted backup version: $version")
        }
        val iterations = dataIn.readInt()
        if (iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
            throw IllegalArgumentException("Invalid key derivation parameters in encrypted backup.")
        }
        val salt = ByteArray(SALT_BYTES)
        val iv = ByteArray(IV_BYTES)
        try {
            dataIn.readFully(salt)
            dataIn.readFully(iv)
        } catch (e: EOFException) {
            throw IllegalArgumentException("Encrypted backup header is truncated.", e)
        }

        val keyBytes = deriveKeyBytes(passphrase, salt, iterations)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(buildAad(iterations, salt, iv))

            val buffer = ByteArray(IO_BUFFER_BYTES)
            while (true) {
                val read = dataIn.read(buffer)
                if (read == -1) break
                val plainChunk = cipher.update(buffer, 0, read)
                if (plainChunk != null && plainChunk.isNotEmpty()) {
                    plainOutput.write(plainChunk)
                }
            }
            val finalPlain = cipher.doFinal()
            if (finalPlain != null && finalPlain.isNotEmpty()) {
                plainOutput.write(finalPlain)
            }
            plainOutput.flush()
        } catch (e: AEADBadTagException) {
            throw WrongBackupPasswordException(cause = e)
        } catch (e: GeneralSecurityException) {
            throw IllegalArgumentException("Failed to decrypt backup: ${e.localizedMessage ?: e.javaClass.simpleName}", e)
        } finally {
            Arrays.fill(keyBytes, 0.toByte())
        }
    }

    /**
     * Decrypts [encryptedFile] to a temporary plaintext file, deleting it immediately if decryption fails.
     */
    fun decryptFileToTemp(
        encryptedFile: File,
        tempPlainOutputFile: File,
        passphrase: String
    ): File {
        try {
            encryptedFile.inputStream().use { input ->
                FileOutputStream(tempPlainOutputFile).use { output ->
                    decryptStream(input, output, passphrase)
                }
            }
            return tempPlainOutputFile
        } catch (e: Exception) {
            runCatching { if (tempPlainOutputFile.exists()) tempPlainOutputFile.delete() }
            throw e
        }
    }

    private fun buildAad(iterations: Int, salt: ByteArray, iv: ByteArray): ByteArray {
        val out = java.io.ByteArrayOutputStream(MAGIC_HEADER.size + 1 + 4 + salt.size + iv.size)
        DataOutputStream(out).use { dos ->
            dos.write(MAGIC_HEADER)
            dos.writeByte(FORMAT_VERSION)
            dos.writeInt(iterations)
            dos.write(salt)
            dos.write(iv)
        }
        return out.toByteArray()
    }

    private fun deriveKeyBytes(passphrase: String, salt: ByteArray, iterations: Int): ByteArray {
        val chars = passphrase.toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            Arrays.fill(chars, '\u0000')
        }
    }
}
