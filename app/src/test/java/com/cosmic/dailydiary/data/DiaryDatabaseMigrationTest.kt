package com.cosmic.dailydiary.data

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.anyString
import org.mockito.Mockito.doAnswer
import org.mockito.Mockito.mock

/**
 * Pure-JVM verification of Room migrations (version numbers and non-destructive SQL).
 * Note: Robolectric SQLite execution is unavailable in this environment due to Maven Central HTTP 429
 * on `nativeruntime-dist-compat:1.0.16`.
 */
class DiaryDatabaseMigrationTest {

    private fun captureStatements(run: (SupportSQLiteDatabase) -> Unit): List<String> {
        val statements = mutableListOf<String>()
        val db = mock(SupportSQLiteDatabase::class.java)
        doAnswer { invocation ->
            statements.add(invocation.getArgument(0))
            null
        }.`when`(db).execSQL(anyString())
        run(db)
        return statements
    }

    @Test
    fun migration3To4_addsTagsCsvNonDestructivelyWithEmptyDefault() {
        assertEquals(3, DiaryDatabase.MIGRATION_3_4.startVersion)
        assertEquals(4, DiaryDatabase.MIGRATION_3_4.endVersion)

        val statements = captureStatements { db ->
            DiaryDatabase.MIGRATION_3_4.migrate(db)
        }
        assertEquals(1, statements.size)
        val sql = statements.single()
        assertEquals(DiaryDatabase.MIGRATION_3_4_SQL, sql)
        assertTrue(sql.contains("ALTER TABLE `diary_entries` ADD COLUMN `tagsCsv` TEXT NOT NULL DEFAULT ''"))
        assertFalse(sql.contains("DROP TABLE", ignoreCase = true))
        assertFalse(sql.contains("DELETE FROM", ignoreCase = true))
    }

    @Test
    fun migration4To5_addsAudioMemoColumnsNonDestructivelyWithDefaults() {
        assertEquals(4, DiaryDatabase.MIGRATION_4_5.startVersion)
        assertEquals(5, DiaryDatabase.MIGRATION_4_5.endVersion)

        val statements = captureStatements { db ->
            DiaryDatabase.MIGRATION_4_5.migrate(db)
        }
        assertEquals(2, statements.size)
        assertEquals(DiaryDatabase.MIGRATION_4_5_AUDIO_PATH_SQL, statements[0])
        assertEquals(DiaryDatabase.MIGRATION_4_5_AUDIO_DURATION_SQL, statements[1])
        assertTrue(statements[0].contains("ALTER TABLE `diary_entries` ADD COLUMN `audioMemoPath` TEXT NOT NULL DEFAULT ''"))
        assertTrue(statements[1].contains("ALTER TABLE `diary_entries` ADD COLUMN `audioDurationMs` INTEGER NOT NULL DEFAULT 0"))
        statements.forEach { sql ->
            assertFalse(sql.contains("DROP TABLE", ignoreCase = true))
            assertFalse(sql.contains("DELETE FROM", ignoreCase = true))
        }
    }

    @Test
    fun migration5To6_addsNullableDeletedAtColumnNonDestructively() {
        assertEquals(5, DiaryDatabase.MIGRATION_5_6.startVersion)
        assertEquals(6, DiaryDatabase.MIGRATION_5_6.endVersion)

        val statements = captureStatements { db ->
            DiaryDatabase.MIGRATION_5_6.migrate(db)
        }
        assertEquals(1, statements.size)
        val sql = statements.single()
        assertEquals(DiaryDatabase.MIGRATION_5_6_SQL, sql)
        assertTrue(sql.contains("ALTER TABLE `diary_entries` ADD COLUMN `deletedAt` INTEGER DEFAULT NULL"))
        assertFalse(sql.contains("DROP TABLE", ignoreCase = true))
        assertFalse(sql.contains("DELETE FROM", ignoreCase = true))
    }

    @Test
    fun allMigrations_chainFromV1ToV6WithoutDestructiveStatements() {
        val migrations = listOf(
            DiaryDatabase.MIGRATION_1_2,
            DiaryDatabase.MIGRATION_2_3,
            DiaryDatabase.MIGRATION_3_4,
            DiaryDatabase.MIGRATION_4_5,
            DiaryDatabase.MIGRATION_5_6
        )
        assertEquals(
            listOf(1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 6),
            migrations.map { it.startVersion to it.endVersion }
        )

        val allSql = captureStatements { db ->
            migrations.forEach { it.migrate(db) }
        }
        assertTrue(allSql.isNotEmpty())
        allSql.forEach { sql ->
            assertFalse("Unexpected DROP TABLE in migration: $sql", sql.contains("DROP TABLE", ignoreCase = true))
            assertFalse("Unexpected DELETE FROM in migration: $sql", sql.contains("DELETE FROM", ignoreCase = true))
        }
    }
}
