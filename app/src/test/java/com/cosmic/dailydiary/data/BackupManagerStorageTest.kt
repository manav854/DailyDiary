package com.cosmic.dailydiary.data

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Pure JVM storage tests for [BackupManager] auto-backup atomic writes and fallback reads.
 * (`createShareableBackupUri` requires Android's `FileProvider` XML runtime, which needs
 * Robolectric or instrumented `androidTest`; Robolectric's `nativeruntime-dist-compat:1.0.16`
 * hit Maven Central HTTP 429 per-IP download limits in this environment.)
 */
class BackupManagerStorageTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var filesDir: File
    private lateinit var externalDir: File
    private lateinit var cacheDir: File
    private lateinit var context: Context

    @Before
    fun setUp() {
        filesDir = tempFolder.newFolder("files")
        externalDir = tempFolder.newFolder("external")
        cacheDir = tempFolder.newFolder("cache")
        context = mockAppContext(filesDir = filesDir, externalDir = externalDir, cacheDir = cacheDir)
    }

    @Test
    fun localAutoBackup_savesAtomicallyAndReadsBackWithoutStaleTempFiles() {
        assertFalse(BackupManager.hasLocalAutoBackup(context))
        assertNull(BackupManager.readLocalAutoBackup(context))

        val entries = listOf(
            DiaryEntry(date = "2026-12-30", moodLevel = 5, activitiesCsv = "SLEEP", prompt = "P", note = "Atomic write", createdAt = 999L)
        )
        val activities = listOf(
            ActivityEntity(key = "SLEEP", label = "Sleep", emoji = "😴", category = "HEALTH", isDefault = true, sortOrder = 1)
        )

        val file = BackupManager.saveLocalAutoBackup(context, entries, activities, timestamp = 123456L)
        assertTrue(file.exists())
        assertTrue(BackupManager.hasLocalAutoBackup(context))
        assertFalse(File(file.parentFile, "${file.name}.tmp").exists())
        assertFalse(File(file.parentFile, "${file.name}.bak").exists())

        val json = BackupManager.readLocalAutoBackup(context)
        assertNotNull(json)
        val imported = BackupManager.importFromJson(json!!)
        assertEquals(123456L, imported.exportedAt)
        assertEquals(entries.map { it.copy(id = 0L) }, imported.entries)
        assertEquals(activities, imported.activities)
    }

    @Test
    fun readLocalAutoBackup_fallsBackToExternalCopyWhenInternalMissing() {
        val extBackupsDir = File(externalDir, "backups").apply { mkdirs() }
        val sampleJson = BackupManager.exportToJson(
            entries = listOf(DiaryEntry(date = "2026-12-28", moodLevel = 4, activitiesCsv = "", prompt = "", note = "ext", createdAt = 5L)),
            activities = emptyList(),
            exportedAt = 55L
        )
        File(extBackupsDir, "dailydiary_auto_backup.json").writeText(sampleJson, Charsets.UTF_8)

        assertTrue(BackupManager.hasLocalAutoBackup(context))
        assertEquals(sampleJson, BackupManager.readLocalAutoBackup(context))
    }

    @Test
    fun saveLocalAutoBackup_overwritesExistingSnapshotCleanly() {
        val first = listOf(DiaryEntry(date = "2026-12-29", moodLevel = 2, activitiesCsv = "", prompt = "", note = "v1", createdAt = 1L))
        val second = listOf(DiaryEntry(date = "2026-12-30", moodLevel = 5, activitiesCsv = "MUSIC", prompt = "", note = "v2", createdAt = 2L))

        val file = BackupManager.saveLocalAutoBackup(context, first, emptyList(), timestamp = 10L)
        BackupManager.saveLocalAutoBackup(context, second, emptyList(), timestamp = 20L)

        assertFalse(File(file.parentFile, "${file.name}.tmp").exists())
        assertFalse(File(file.parentFile, "${file.name}.bak").exists())
        val restored = BackupManager.importFromJson(BackupManager.readLocalAutoBackup(context)!!)
        assertEquals(20L, restored.exportedAt)
        assertEquals(listOf("v2"), restored.entries.map { it.note })
    }
}
