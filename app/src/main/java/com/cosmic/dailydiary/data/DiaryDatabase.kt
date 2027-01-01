package com.cosmic.dailydiary.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DiaryEntry::class,
        ActivityEntity::class,
        MoodEntity::class,
        GoalEntity::class,
        ReminderEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class DiaryDatabase : RoomDatabase() {
    abstract fun diaryDao(): DiaryDao

    companion object {
        @Volatile
        private var INSTANCE: DiaryDatabase? = null

        internal const val MIGRATION_3_4_SQL =
            "ALTER TABLE `diary_entries` ADD COLUMN `tagsCsv` TEXT NOT NULL DEFAULT ''"

        internal const val MIGRATION_4_5_AUDIO_PATH_SQL =
            "ALTER TABLE `diary_entries` ADD COLUMN `audioMemoPath` TEXT NOT NULL DEFAULT ''"

        internal const val MIGRATION_4_5_AUDIO_DURATION_SQL =
            "ALTER TABLE `diary_entries` ADD COLUMN `audioDurationMs` INTEGER NOT NULL DEFAULT 0"

        internal const val MIGRATION_5_6_SQL =
            "ALTER TABLE `diary_entries` ADD COLUMN `deletedAt` INTEGER DEFAULT NULL"

        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_activities` (
                        `key` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `emoji` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        PRIMARY KEY(`key`)
                    )
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Extend diary_entries with local photos, custom mood key, and writing template id
                db.execSQL(
                    "ALTER TABLE `diary_entries` ADD COLUMN `photoPathsCsv` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `diary_entries` ADD COLUMN `customMoodKey` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `diary_entries` ADD COLUMN `templateId` TEXT NOT NULL DEFAULT ''"
                )
                // Extend custom_activities with archive support
                db.execSQL(
                    "ALTER TABLE `custom_activities` ADD COLUMN `isArchived` INTEGER NOT NULL DEFAULT 0"
                )
                // Move built-in SLEEP activity to its new dedicated SLEEP group
                db.execSQL(
                    "UPDATE `custom_activities` SET `category` = 'SLEEP' WHERE `key` = 'SLEEP' AND `isDefault` = 1"
                )
                // Custom moods table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_moods` (
                        `key` TEXT NOT NULL,
                        `level` INTEGER NOT NULL,
                        `label` TEXT NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `secondaryColorHex` INTEGER NOT NULL,
                        `cosmicTag` TEXT NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `isArchived` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        PRIMARY KEY(`key`)
                    )
                    """.trimIndent()
                )
                // Goals & habit tracker table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goals` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `activityKey` TEXT NOT NULL,
                        `period` TEXT NOT NULL,
                        `targetCount` INTEGER NOT NULL,
                        `isArchived` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                // Multiple daily reminders table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reminders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `label` TEXT NOT NULL,
                        `hour` INTEGER NOT NULL,
                        `minute` INTEGER NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Non-destructively add optional tagsCsv column for v1.3.0 #tags & search
                db.execSQL(MIGRATION_3_4_SQL)
            }
        }

        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Non-destructively add optional audio memo metadata for v1.5.0 voice memos
                db.execSQL(MIGRATION_4_5_AUDIO_PATH_SQL)
                db.execSQL(MIGRATION_4_5_AUDIO_DURATION_SQL)
            }
        }

        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Non-destructively add nullable deletedAt column for v1.6.0 30-day Trash Bin
                db.execSQL(MIGRATION_5_6_SQL)
            }
        }

        fun getInstance(context: Context): DiaryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DiaryDatabase::class.java,
                    "cosmic_daily_diary.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
