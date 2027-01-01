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
    fun allMigrations_chainFromV1ToV4WithoutDestructiveStatements() {
        val migrations = listOf(
            DiaryDatabase.MIGRATION_1_2,
            DiaryDatabase.MIGRATION_2_3,
            DiaryDatabase.MIGRATION_3_4
        )
        assertEquals(listOf(1 to 2, 2 to 3, 3 to 4), migrations.map { it.startVersion to it.endVersion })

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
